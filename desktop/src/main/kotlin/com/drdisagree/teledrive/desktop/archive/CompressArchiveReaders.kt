package com.drdisagree.teledrive.desktop.archive

import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZMethod
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream

/** Encryption on a 7z entry is a property of its content methods (AES coder). */
internal fun SevenZArchiveEntry.isEncryptedEntry(): Boolean =
    contentMethods?.any { it.method == SevenZMethod.AES256SHA256 } == true

/**
 * 7z via Commons Compress — the path P7 proved for archives the 2016
 * binding cannot read: header-encrypted 7z (binding: UNSUPPORTEDMETHOD)
 * and content-encrypted 7z, both with a password.
 *
 * SevenZFile is a forward-only reader, so the listing is parsed once at
 * open (and the handle closed), and each [extract] opens a fresh handle
 * and walks to its entry. Entries before the target inside a solid block
 * are decoded and discarded — that is the format's honest cost, surfaced
 * by progress simply taking the time it takes (spec §9.1).
 */
internal class SevenZCompressReader private constructor(
    private val handleFactory: () -> SevenZFile,
    private val password: String?,
    override val entries: List<ArchiveEntryInfo>
) : ArchiveReader {

    override val format: ArchiveFormat = ArchiveFormat.SEVEN_ZIP

    // Password 7z re-walks the archive per entry; land each entry
    // once and copy from there on repeats (2.1.12).
    private val extractOnce = ArchiveExtractOnceCache()

    override fun extract(
        entryPath: String,
        dest: File,
        guard: ArchiveGuard,
        onProgress: (written: Long, total: Long) -> Unit
    ) {
        val wanted = normalizeArchiveEntryPath(entryPath)
        val listed = entries.firstOrNull { it.path == wanted }
        val cached = listed != null && !listed.isDirectory &&
            extractOnce.extract(
                wanted, listed.sizeBytes, dest, guard, onProgress
            ) { part -> extractRaw(wanted, part, guard, onProgress) }
        if (!cached) extractRaw(wanted, dest, guard, onProgress)
    }

    private fun extractRaw(
        entryPath: String,
        dest: File,
        guard: ArchiveGuard,
        onProgress: (written: Long, total: Long) -> Unit
    ) {
        var found = false
        try {
            newHandle().use { sevenZ ->
                while (true) {
                    val entry = sevenZ.nextEntry ?: break
                    guard.check()
                    if (normalizeArchiveEntryPath(entry.name) != entryPath) {
                        if (!entry.isDirectory) skipFully(sevenZ, entry.size, guard)
                        continue
                    }
                    found = true
                    if (entry.isDirectory) break
                    dest.parentFile?.mkdirs()
                    val total = entry.size
                    dest.outputStream().buffered().use { raw ->
                        val output = guard.wrap(raw)
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var written = 0L
                        var remaining = total
                        while (remaining > 0) {
                            val count = sevenZ.read(
                                buffer, 0, minOf(buffer.size.toLong(), remaining).toInt()
                            )
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            written += count
                            remaining -= count
                            onProgress(written, total)
                        }
                    }
                    onProgress(total, total)
                    break
                }
            }
        } catch (failure: IOException) {
            // Never delete dest: callers extract into a .part and
            // own its cleanup; a pre-existing dest is not ours.
            if (failure is ArchiveAbortedException) throw failure
            throw mapExtractFailure(failure)
        }
        if (!found) throw CorruptArchiveException("Entry not found in archive: $entryPath")
    }

    private fun newHandle(): SevenZFile = handleFactory()

    private fun skipFully(input: SevenZFile, size: Long, guard: ArchiveGuard) {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var remaining = size
        while (remaining > 0) {
            guard.check()
            val count = input.read(buffer, 0, minOf(buffer.size.toLong(), remaining).toInt())
            if (count < 0) break
            remaining -= count
        }
    }

    override fun close() {
        extractOnce.close()
    }

    companion object {
        fun open(file: File, password: String?, guard: ArchiveGuard): SevenZCompressReader =
            openWith({ builder(password).setFile(file).get() }, password, guard)

        /**
         * The same reader over a seekable channel — the ranged online
         * path. Each handle gets a fresh channel from [channelFactory]
         * over the shared ranged source, so listing reads the header
         * ranges only and an entry open fetches its own ranges.
         */
        fun openChannel(
            channelFactory: () -> java.nio.channels.SeekableByteChannel,
            password: String?,
            guard: ArchiveGuard
        ): SevenZCompressReader =
            openWith(
                { builder(password).setSeekableByteChannel(channelFactory()).get() },
                password,
                guard
            )

        private fun builder(password: String?): SevenZFile.Builder =
            if (password != null) {
                SevenZFile.Builder().setPassword(password.toCharArray())
            } else {
                SevenZFile.Builder()
            }

        private fun openWith(
            handleFactory: () -> SevenZFile,
            password: String?,
            guard: ArchiveGuard
        ): SevenZCompressReader {
            guard.check()
            val entries = mutableListOf<ArchiveEntryInfo>()
            try {
                handleFactory().use { sevenZ ->
                    while (true) {
                        val entry = sevenZ.nextEntry ?: break
                        guard.check()
                        entries += ArchiveEntryInfo(
                            path = normalizeArchiveEntryPath(entry.name),
                            sizeBytes = entry.size,
                            // Commons Compress does not expose a per-entry
                            // packed size for 7z; in a solid archive it is
                            // not a per-entry number anyway. -1 = unknown,
                            // never the unpacked size dressed as packed.
                            compressedBytes = -1L,
                            isDirectory = entry.isDirectory ||
                                archiveEntryNameIsDirectory(entry.name),
                            modifiedAtMillis = runCatching { entry.lastModifiedDate?.time }
                                .getOrNull(),
                            encrypted = entry.isEncryptedEntry()
                        )
                    }
                }
            } catch (failure: IOException) {
                throw mapOpenFailure(password, failure)
            }
            return SevenZCompressReader(handleFactory, password, entries)
        }

        private fun mapOpenFailure(password: String?, failure: IOException): Exception = when {
            failure.message?.contains("password", ignoreCase = true) == true ||
                failure.message?.contains("encrypted", ignoreCase = true) == true ->
                if (password == null) PasswordRequiredException() else WrongPasswordException()

            // A wrong password on a header-encrypted archive surfaces as a
            // generic "cannot read" from the header decode; with a password
            // supplied, that is the wrong-password signal.
            password != null -> WrongPasswordException()
            else -> CorruptArchiveException("This 7z archive could not be read", failure)
        }

        /** Cheap check used to tell "encrypted" apart from "corrupt". */
        fun looksEncrypted(file: File): Boolean = runCatching {
            SevenZFile.Builder().setFile(file).get().use { sevenZ ->
                generateSequence { sevenZ.nextEntry }.any { it.isEncryptedEntry() }
            }
        }.getOrDefault(false)
    }

    private fun mapExtractFailure(failure: IOException): Exception = when {
        failure.message?.contains("password", ignoreCase = true) == true ||
            failure.message?.contains("MAC", ignoreCase = true) == true ||
            failure.message?.contains("checksum", ignoreCase = true) == true ->
            WrongPasswordException()

        else -> CorruptArchiveException("The entry could not be extracted", failure)
    }
}

/**
 * TAR in both its forms: a plain .tar (random access is unnecessary — the
 * reader scans), and the compressed family (.tar.gz/.xz/.bz2/.zst) opened
 * **two-stage** as P7 requires: decompressor stream first, tar stream over
 * it. Listings are parsed once at open; an extract re-opens and re-scans
 * to its entry, which for a stream format is the only honest way.
 */
internal class TarArchiveReader private constructor(
    private val streamFactory: () -> InputStream,
    override val format: ArchiveFormat,
    override val entries: List<ArchiveEntryInfo>
) : ArchiveReader {

    // A stream tar re-scans from the start per entry; land each
    // entry once and copy from there on repeats (2.1.12).
    private val extractOnce = ArchiveExtractOnceCache()

    override fun extract(
        entryPath: String,
        dest: File,
        guard: ArchiveGuard,
        onProgress: (written: Long, total: Long) -> Unit
    ) {
        val wanted = normalizeArchiveEntryPath(entryPath)
        val listed = entries.firstOrNull { it.path == wanted }
        val cached = listed != null && !listed.isDirectory &&
            extractOnce.extract(
                wanted, listed.sizeBytes, dest, guard, onProgress
            ) { part -> extractRaw(wanted, part, guard, onProgress) }
        if (!cached) extractRaw(wanted, dest, guard, onProgress)
    }

    private fun extractRaw(
        entryPath: String,
        dest: File,
        guard: ArchiveGuard,
        onProgress: (written: Long, total: Long) -> Unit
    ) {
        var found = false
        try {
            openTarStream().use { tar ->
                while (true) {
                    val entry = tar.nextEntry ?: break
                    guard.check()
                    if (normalizeArchiveEntryPath(entry.name) != entryPath) continue
                    found = true
                    if (entry.isDirectory) break
                    dest.parentFile?.mkdirs()
                    val total = entry.size
                    dest.outputStream().buffered().use { raw ->
                        val output = guard.wrap(raw)
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var written = 0L
                        var remaining = total
                        while (remaining > 0) {
                            val count = tar.read(
                                buffer, 0, minOf(buffer.size.toLong(), remaining).toInt()
                            )
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            written += count
                            remaining -= count
                            onProgress(written, total)
                        }
                    }
                    onProgress(total, total)
                    break
                }
            }
        } catch (failure: IOException) {
            if (failure is ArchiveAbortedException) throw failure
            throw CorruptArchiveException("The entry could not be extracted: $entryPath", failure)
        }
        if (!found) throw CorruptArchiveException("Entry not found in archive: $entryPath")
    }

    private fun openTarStream(): TarArchiveInputStream {
        val raw: InputStream = BufferedInputStream(streamFactory())
        val staged: InputStream = when (format) {
            ArchiveFormat.TAR -> raw
            ArchiveFormat.TAR_GZ ->
                org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream(raw)

            ArchiveFormat.TAR_XZ ->
                org.apache.commons.compress.compressors.xz.XZCompressorInputStream(raw)

            ArchiveFormat.TAR_BZ2 ->
                org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream(raw)

            ArchiveFormat.TAR_ZST ->
                org.apache.commons.compress.compressors.zstandard.ZstdCompressorInputStream(raw)

            else -> {
                raw.close()
                throw UnsupportedArchiveException("Not a tar archive")
            }
        }
        return TarArchiveInputStream(staged)
    }

    override fun close() {
        extractOnce.close()
    }

    companion object {
        fun openPlain(file: File, guard: ArchiveGuard): TarArchiveReader =
            open({ file.inputStream() }, ArchiveFormat.TAR, guard)

        fun openCompressed(file: File, format: ArchiveFormat, guard: ArchiveGuard): TarArchiveReader =
            open({ file.inputStream() }, format, guard)

        /**
         * The same reader over a ranged stream factory — the online
         * path. A plain tar skips entry data by seeking; a compressed
         * tar decompresses from the start (the format's honest cost),
         * but neither is downloaded to a temp copy first.
         */
        fun openStream(
            streamFactory: () -> InputStream,
            format: ArchiveFormat,
            guard: ArchiveGuard
        ): TarArchiveReader = open(streamFactory, format, guard)

        private fun open(
            streamFactory: () -> InputStream,
            format: ArchiveFormat,
            guard: ArchiveGuard
        ): TarArchiveReader {
            guard.check()
            val probe = TarArchiveReader(streamFactory, format, emptyList())
            val entries = mutableListOf<ArchiveEntryInfo>()
            try {
                probe.openTarStream().use { tar ->
                    while (true) {
                        val entry = tar.nextEntry ?: break
                        guard.check()
                        entries += ArchiveEntryInfo(
                            path = normalizeArchiveEntryPath(entry.name),
                            sizeBytes = entry.size,
                            // Tar stores entries uncompressed inside a
                            // possibly-compressed stream: no true
                            // per-entry packed size exists. -1 unknown.
                            compressedBytes = -1L,
                            isDirectory = entry.isDirectory ||
                                archiveEntryNameIsDirectory(entry.name),
                            modifiedAtMillis = runCatching { entry.modTime.time }.getOrNull(),
                            encrypted = false
                        )
                        // TarArchiveInputStream skips the entry's data on
                        // the next getNextEntry call by itself.
                    }
                }
            } catch (failure: IOException) {
                throw CorruptArchiveException("This archive could not be read", failure)
            }
            return TarArchiveReader(streamFactory, format, entries)
        }
    }
}
