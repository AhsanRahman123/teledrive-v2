package com.drdisagree.teledrive.desktop.archive

import com.drdisagree.teledrive.core.media.MediaByteSource
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.zip.Inflater
import java.util.zip.InflaterOutputStream

/**
 * Browses a ZIP that still lives on Telegram without downloading it
 * whole (parity 188): the end-of-central-directory record sits at the
 * tail, so one ranged read of the last bytes plus one of the central
 * directory gives the full listing; opening an entry ranged-reads
 * only that entry's local header and compressed bytes and inflates
 * them here. The byte source is the same seekable ranged stream the
 * media players use, so parted/encrypted files work through it too.
 *
 * Honest limits: stored/deflate entries only, and encrypted entries
 * (traditional or AES) cannot be opened this way — they report as
 * password-protected and the whole-file download path remains.
 */
class RemoteZipReader(private val source: MediaByteSource) : AutoCloseable {

    private data class CentralEntry(
        val info: ArchiveEntryInfo,
        val method: Int,
        val localHeaderOffset: Long
    )

    private var entriesByPath: Map<String, CentralEntry> = emptyMap()

    suspend fun list(): List<ArchiveEntryInfo> {
        val size = source.size()
        if (size < EOCD_MIN_SIZE) throw CorruptArchiveException("This ZIP is too small to read")
        val tailLength = minOf(size, MAX_TAIL_BYTES.toLong()).toInt()
        val tail = readFully(size - tailLength, tailLength)
        val eocdAt = findEocd(tail)
            ?: throw CorruptArchiveException("This ZIP has no central directory")
        var entryCount = u16(tail, eocdAt + 10).toLong()
        var directorySize = u32(tail, eocdAt + 12)
        var directoryOffset = u32(tail, eocdAt + 16)
        if (entryCount == 0xFFFFL || directorySize == 0xFFFFFFFFL ||
            directoryOffset == 0xFFFFFFFFL
        ) {
            // ZIP64: the locator sits just before the EOCD and points
            // at the ZIP64 end record with the real 64-bit values.
            val locatorAt = eocdAt - ZIP64_LOCATOR_SIZE
            if (locatorAt < 0 || u32(tail, locatorAt) != ZIP64_LOCATOR_SIGNATURE) {
                throw CorruptArchiveException("This ZIP64 archive is missing its locator")
            }
            val recordOffset = u64(tail, locatorAt + 8)
            val record = readFully(recordOffset, ZIP64_RECORD_MIN_SIZE)
            if (u32(record, 0) != ZIP64_RECORD_SIGNATURE) {
                throw CorruptArchiveException("This ZIP64 archive is corrupt")
            }
            entryCount = u64(record, 32)
            directorySize = u64(record, 40)
            directoryOffset = u64(record, 48)
        }
        if (directoryOffset < 0 || directorySize < 0 ||
            directoryOffset + directorySize > size
        ) {
            throw CorruptArchiveException("This ZIP's central directory is out of range")
        }
        val directory = readFully(directoryOffset, directorySize.toInt())
        val parsed = parseCentralDirectory(directory, entryCount)
        entriesByPath = parsed.associateBy { it.info.path }
        return parsed.map { it.info }
    }

    /**
     * Extracts one entry to [destination], fetching only its bytes.
     * [guard] is checked per fetched chunk, so an abort (a user
     * entry open preempting thumbnail work, a cancel, the open
     * deadline) stops the fetch instead of running to the end;
     * [onProgress] reports true decompressed bytes written.
     */
    suspend fun extract(
        path: String,
        destination: File,
        guard: ArchiveGuard = ArchiveGuard(),
        onProgress: (written: Long, total: Long) -> Unit = { _, _ -> }
    ) {
        val entry = entriesByPath[normalizeArchiveEntryPath(path)]
            ?: throw CorruptArchiveException("Entry not in this archive: $path")
        if (entry.info.encrypted) throw PasswordRequiredException()
        if (entry.method != METHOD_STORED && entry.method != METHOD_DEFLATED) {
            throw UnsupportedArchiveException(
                "This entry uses a compression method that cannot be read online"
            )
        }
        val header = readFully(entry.localHeaderOffset, LOCAL_HEADER_SIZE)
        if (u32(header, 0) != LOCAL_HEADER_SIGNATURE) {
            throw CorruptArchiveException("This entry's local header is corrupt")
        }
        val nameLength = u16(header, 26)
        val extraLength = u16(header, 28)
        var position = entry.localHeaderOffset + LOCAL_HEADER_SIZE + nameLength + extraLength
        var remaining = entry.info.compressedBytes
        destination.parentFile?.mkdirs()
        var written = 0L
        FileOutputStream(destination).use { fileOut ->
            val counting = object : java.io.FilterOutputStream(fileOut) {
                override fun write(b: ByteArray, off: Int, len: Int) {
                    super.write(b, off, len)
                    written += len
                }

                override fun write(b: Int) {
                    super.write(b)
                    written += 1
                }
            }
            val out = if (entry.method == METHOD_DEFLATED) {
                InflaterOutputStream(counting, Inflater(true))
            } else {
                counting
            }
            out.use { stream ->
                while (remaining > 0) {
                    guard.check()
                    val chunk = minOf(remaining, READ_CHUNK.toLong()).toInt()
                    val bytes = readFully(position, chunk)
                    if (bytes.isEmpty()) {
                        throw CorruptArchiveException("This entry ended early")
                    }
                    stream.write(bytes)
                    position += bytes.size
                    remaining -= bytes.size
                    onProgress(
                        minOf(written, entry.info.sizeBytes),
                        entry.info.sizeBytes
                    )
                }
            }
        }
        onProgress(entry.info.sizeBytes, entry.info.sizeBytes)
        if (destination.length() != entry.info.sizeBytes) {
            throw CorruptArchiveException("This entry did not unpack to its listed size")
        }
    }

    override fun close() {
        runCatching { source.close() }
    }

    private fun parseCentralDirectory(
        directory: ByteArray,
        expectedCount: Long
    ): List<CentralEntry> {
        val result = mutableListOf<CentralEntry>()
        var at = 0
        while (at + CENTRAL_HEADER_SIZE <= directory.size &&
            result.size.toLong() < expectedCount
        ) {
            if (u32(directory, at) != CENTRAL_SIGNATURE) break
            val flags = u16(directory, at + 8)
            val method = u16(directory, at + 10)
            val dosTime = u16(directory, at + 12)
            val dosDate = u16(directory, at + 14)
            var compressed = u32(directory, at + 20)
            var uncompressed = u32(directory, at + 24)
            val nameLength = u16(directory, at + 28)
            val extraLength = u16(directory, at + 30)
            val commentLength = u16(directory, at + 32)
            var localOffset = u32(directory, at + 42)
            val nameAt = at + CENTRAL_HEADER_SIZE
            if (nameAt + nameLength + extraLength + commentLength > directory.size) break
            val rawName = String(
                directory, nameAt, nameLength,
                if (flags and FLAG_UTF8 != 0) Charsets.UTF_8 else Charsets.ISO_8859_1
            )
            val name = normalizeArchiveEntryPath(rawName)
            // ZIP64 extra field carries whichever values overflowed,
            // in uncompressed, compressed, offset order.
            var extraAt = nameAt + nameLength
            val extraEnd = extraAt + extraLength
            while (extraAt + 4 <= extraEnd) {
                val tag = u16(directory, extraAt)
                val length = u16(directory, extraAt + 2)
                if (tag == EXTRA_ZIP64) {
                    var valueAt = extraAt + 4
                    if (uncompressed == 0xFFFFFFFFL) {
                        uncompressed = u64(directory, valueAt); valueAt += 8
                    }
                    if (compressed == 0xFFFFFFFFL) {
                        compressed = u64(directory, valueAt); valueAt += 8
                    }
                    if (localOffset == 0xFFFFFFFFL) {
                        localOffset = u64(directory, valueAt)
                    }
                }
                extraAt += 4 + length
            }
            val isDirectory = archiveEntryNameIsDirectory(rawName)
            result += CentralEntry(
                info = ArchiveEntryInfo(
                    path = name,
                    sizeBytes = uncompressed,
                    compressedBytes = compressed,
                    isDirectory = isDirectory,
                    modifiedAtMillis = dosToMillis(dosDate, dosTime),
                    encrypted = flags and FLAG_ENCRYPTED != 0
                ),
                method = method,
                localHeaderOffset = localOffset
            )
            at = nameAt + nameLength + extraLength + commentLength
        }
        if (result.isEmpty() && expectedCount > 0) {
            throw CorruptArchiveException("This ZIP's central directory could not be read")
        }
        return result
    }

    private fun findEocd(tail: ByteArray): Int? {
        var at = tail.size - EOCD_MIN_SIZE
        while (at >= 0) {
            if (u32(tail, at) == EOCD_SIGNATURE) {
                val commentLength = u16(tail, at + 20)
                if (at + EOCD_MIN_SIZE + commentLength == tail.size) return at
            }
            at--
        }
        return null
    }

    /** Reads exactly [count] bytes, looping over short source reads. */
    private suspend fun readFully(position: Long, count: Int): ByteArray {
        if (count <= 0) return ByteArray(0)
        val buffer = ByteArray(count)
        var read = 0
        while (read < count) {
            val chunk = source.read(position + read, count - read)
            if (chunk.isEmpty()) break
            System.arraycopy(chunk, 0, buffer, read, minOf(chunk.size, count - read))
            read += chunk.size
        }
        return if (read == count) buffer else buffer.copyOf(read)
    }

    private fun dosToMillis(date: Int, time: Int): Long? {
        if (date == 0) return null
        val calendar = Calendar.getInstance()
        calendar.set(
            ((date shr 9) and 0x7F) + 1980,
            ((date shr 5) and 0x0F) - 1,
            date and 0x1F,
            (time shr 11) and 0x1F,
            (time shr 5) and 0x3F,
            (time and 0x1F) * 2
        )
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private fun u16(bytes: ByteArray, at: Int): Int =
        if (at < 0 || at + 2 > bytes.size) 0
        else (bytes[at].toInt() and 0xFF) or ((bytes[at + 1].toInt() and 0xFF) shl 8)

    private fun u32(bytes: ByteArray, at: Int): Long =
        if (at < 0 || at + 4 > bytes.size) 0L
        else (bytes[at].toLong() and 0xFF) or
            ((bytes[at + 1].toLong() and 0xFF) shl 8) or
            ((bytes[at + 2].toLong() and 0xFF) shl 16) or
            ((bytes[at + 3].toLong() and 0xFF) shl 24)

    private fun u64(bytes: ByteArray, at: Int): Long =
        u32(bytes, at) or (u32(bytes, at + 4) shl 32)

    private companion object {
        const val EOCD_SIGNATURE = 0x06054b50L
        const val ZIP64_LOCATOR_SIGNATURE = 0x07064b50L
        const val ZIP64_RECORD_SIGNATURE = 0x06064b50L
        const val CENTRAL_SIGNATURE = 0x02014b50L
        const val LOCAL_HEADER_SIGNATURE = 0x04034b50L
        const val EOCD_MIN_SIZE = 22
        const val ZIP64_LOCATOR_SIZE = 20
        const val ZIP64_RECORD_MIN_SIZE = 56
        const val CENTRAL_HEADER_SIZE = 46
        const val LOCAL_HEADER_SIZE = 30
        const val MAX_TAIL_BYTES = 65_557 + EOCD_MIN_SIZE
        const val READ_CHUNK = 256 * 1024
        const val METHOD_STORED = 0
        const val METHOD_DEFLATED = 8
        const val FLAG_ENCRYPTED = 0x0001
        const val FLAG_UTF8 = 0x0800
        const val EXTRA_ZIP64 = 0x0001
    }
}
