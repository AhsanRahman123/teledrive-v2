package com.drdisagree.teledrive.desktop.archive

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import net.sf.sevenzipjbinding.ArchiveFormat as BindingFormat
import net.sf.sevenzipjbinding.ExtractAskMode
import net.sf.sevenzipjbinding.ExtractOperationResult
import net.sf.sevenzipjbinding.IArchiveExtractCallback
import net.sf.sevenzipjbinding.IArchiveOpenCallback
import net.sf.sevenzipjbinding.ICryptoGetTextPassword
import net.sf.sevenzipjbinding.IInArchive
import net.sf.sevenzipjbinding.IInStream
import net.sf.sevenzipjbinding.ISequentialOutStream
import net.sf.sevenzipjbinding.PropID
import net.sf.sevenzipjbinding.SevenZip
import net.sf.sevenzipjbinding.SevenZipException
import net.sf.sevenzipjbinding.impl.RandomAccessFileInStream

/**
 * A stream spanning a split archive's volume files (.001, .002, ...) —
 * the hand-written multi-volume stream P7 proved split support with.
 * Volumes are concatenated logically; seeks land in whichever volume
 * holds the offset.
 */
internal class MultiVolumeStream(private val volumes: List<File>) : IInStream {

    private val starts: List<Long>
    private val total: Long
    private var position: Long = 0
    private var current: RandomAccessFile? = null
    private var currentIndex: Int = -1

    init {
        require(volumes.isNotEmpty()) { "A split archive needs at least one volume" }
        val offsets = mutableListOf<Long>()
        var acc = 0L
        for (volume in volumes) {
            offsets += acc
            acc += volume.length()
        }
        starts = offsets
        total = acc
    }

    override fun seek(offset: Long, seekOrigin: Int): Long {
        val target = when (seekOrigin) {
            IInStream.SEEK_SET -> offset
            IInStream.SEEK_CUR -> position + offset
            IInStream.SEEK_END -> total + offset
            else -> throw SevenZipException("Bad seek origin: $seekOrigin")
        }
        position = target.coerceIn(0, total)
        return position
    }

    override fun read(data: ByteArray): Int {
        if (position >= total) return 0
        var index = volumes.size - 1
        while (index > 0 && starts[index] > position) index--
        try {
            if (index != currentIndex) {
                current?.close()
                current = RandomAccessFile(volumes[index], "r")
                currentIndex = index
            }
            val raf = current ?: return 0
            raf.seek(position - starts[index])
            val available = starts[index] + volumes[index].length() - position
            val want = minOf(data.size.toLong(), available).toInt()
            val read = raf.read(data, 0, want)
            if (read < 0) return 0
            position += read
            return read
        } catch (failure: IOException) {
            throw SevenZipException(failure)
        }
    }

    override fun close() {
        runCatching { current?.close() }
        current = null
        currentIndex = -1
    }
}

/**
 * ZIP/7z/RAR/TAR and split volumes through SevenZipJBinding — P7's engine
 * for everything unencrypted. Uses the low-level API (not the simple
 * interface) so extraction writes through the [ArchiveGuard] stream: a
 * cancel or the deadline aborts even a deep solid-block read mid-entry.
 */
internal class SevenZipBindingReader private constructor(
    private val archive: IInArchive,
    private val stream: IInStream,
    override val format: ArchiveFormat,
    override val entries: List<ArchiveEntryInfo>,
    private val indexByPath: Map<String, Int>,
    private val password: String?
) : ArchiveReader {

    override fun extract(
        entryPath: String,
        dest: File,
        guard: ArchiveGuard,
        onProgress: (written: Long, total: Long) -> Unit
    ) {
        val wanted = normalizeArchiveEntryPath(entryPath)
        val index = indexByPath[wanted]
            ?: throw CorruptArchiveException("Entry not found in archive: $entryPath")
        val info = entries.firstOrNull { it.path == wanted }
        if (info?.encrypted == true && password == null) throw PasswordRequiredException()
        dest.parentFile?.mkdirs()
        val total = info?.sizeBytes ?: 0L
        var failure: Exception? = null
        var written = 0L
        var openOut: java.io.OutputStream? = null
        val callback = object : IArchiveExtractCallback, ICryptoGetTextPassword {
            override fun getStream(
                index: Int,
                extractAskMode: ExtractAskMode
            ): ISequentialOutStream? {
                if (extractAskMode != ExtractAskMode.EXTRACT) return null
                val out = dest.outputStream().buffered()
                openOut = out
                val guarded = guard.wrap(out)
                return ISequentialOutStream { data ->
                    guarded.write(data)
                    written += data.size
                    onProgress(written, total)
                    data.size
                }
            }

            override fun prepareOperation(extractAskMode: ExtractAskMode) = Unit
            override fun setOperationResult(result: ExtractOperationResult) {
                runCatching { openOut?.close() }
                openOut = null
                if (result != ExtractOperationResult.OK) {
                    failure = when {
                        result == ExtractOperationResult.UNSUPPORTEDMETHOD ->
                            UnsupportedArchiveException(
                                "This entry uses a compression method the archive engine cannot read"
                            )

                        // The 16.02 binding has no WRONG_PASSWORD result: a
                        // bad password on an encrypted entry surfaces as
                        // DATAERROR from the crypto stream.
                        result == ExtractOperationResult.DATAERROR &&
                            info?.encrypted == true && password != null ->
                            WrongPasswordException()

                        else -> CorruptArchiveException(
                            "The entry could not be extracted ($result)"
                        )
                    }
                }
            }

            override fun setTotal(total: Long) = Unit
            override fun setCompleted(complete: Long) = Unit
            override fun cryptoGetTextPassword(): String =
                password ?: throw SevenZipException("Password required")
        }
        try {
            archive.extract(intArrayOf(index), false, callback)
        } catch (aborted: ArchiveAbortedException) {
            runCatching { openOut?.close() }
            throw aborted
        } catch (failure2: SevenZipException) {
            runCatching { openOut?.close() }
            // The binding wraps exceptions thrown inside callbacks; a guard
            // abort arrives buried in the cause chain.
            val abort = generateSequence(failure2 as Throwable) { it.cause }
                .filterIsInstance<ArchiveAbortedException>()
                .firstOrNull()
            if (abort != null) throw abort
            if (failure == null) {
                failure = if (failure2.message?.contains("password", ignoreCase = true) == true) {
                    if (password == null) PasswordRequiredException() else WrongPasswordException()
                } else {
                    CorruptArchiveException("The entry could not be extracted", failure2)
                }
            }
        }
        failure?.let {
            throw it
        }
        onProgress(total, total)
    }

    override fun close() {
        runCatching { archive.close() }
        runCatching { stream.close() }
    }

    companion object {
        fun open(
            file: File,
            format: ArchiveFormat,
            password: String?,
            guard: ArchiveGuard
        ): SevenZipBindingReader {
            val raf = RandomAccessFile(file, "r")
            return open(RandomAccessFileInStream(raf), format, password, guard, format)
        }

        fun open(
            stream: IInStream,
            innerFormat: ArchiveFormat,
            password: String?,
            guard: ArchiveGuard,
            reportedFormat: ArchiveFormat
        ): SevenZipBindingReader {
            guard.check()
            val openCallback = password?.let {
                object : IArchiveOpenCallback, ICryptoGetTextPassword {
                    override fun setTotal(files: Long?, bytes: Long?) = Unit
                    override fun setCompleted(files: Long?, bytes: Long?) = Unit
                    override fun cryptoGetTextPassword(): String = it
                }
            }
            val archive = try {
                SevenZip.openInArchive(
                    innerFormat.toBindingFormat(),
                    stream,
                    openCallback
                )
            } catch (failure: SevenZipException) {
                runCatching { stream.close() }
                throw mapOpenFailure(password, failure)
            }
            try {
                val count = archive.numberOfItems
                val entries = ArrayList<ArchiveEntryInfo>(count)
                val indexByPath = HashMap<String, Int>(count)
                for (i in 0 until count) {
                    guard.check()
                    val rawPath = (archive.getProperty(i, PropID.PATH) as? String)
                        ?: ""
                    val path = normalizeArchiveEntryPath(rawPath)
                    val isDirectory = (archive.getProperty(i, PropID.IS_FOLDER) as? Boolean) == true ||
                        archiveEntryNameIsDirectory(rawPath)
                    entries += ArchiveEntryInfo(
                        path = path,
                        sizeBytes = (archive.getProperty(i, PropID.SIZE) as? Number)?.toLong() ?: 0L,
                        // No packed size reported = unknown (-1),
                        // not zero dressed as a measurement.
                        compressedBytes = (archive.getProperty(i, PropID.PACKED_SIZE) as? Number)
                            ?.toLong() ?: -1L,
                        isDirectory = isDirectory,
                        modifiedAtMillis = (archive.getProperty(i, PropID.LAST_MODIFICATION_TIME)
                            as? java.util.Date)?.time,
                        encrypted = archive.getProperty(i, PropID.ENCRYPTED) as? Boolean ?: false
                    )
                    indexByPath[path] = i
                }
                return SevenZipBindingReader(
                    archive, stream, reportedFormat, entries, indexByPath, password
                )
            } catch (failure: Exception) {
                runCatching { archive.close() }
                runCatching { stream.close() }
                if (failure is ArchiveAbortedException) throw failure
                throw CorruptArchiveException("This archive could not be read", failure)
            }
        }

        private fun ArchiveFormat.toBindingFormat(): BindingFormat = when (this) {
            ArchiveFormat.ZIP -> BindingFormat.ZIP
            ArchiveFormat.SEVEN_ZIP -> BindingFormat.SEVEN_ZIP
            ArchiveFormat.RAR -> BindingFormat.RAR
            ArchiveFormat.TAR -> BindingFormat.TAR
            else -> throw UnsupportedArchiveException("The archive engine cannot open $label")
        }

        private fun mapOpenFailure(password: String?, failure: SevenZipException): Exception {
            val message = failure.message.orEmpty()
            return when {
                message.contains("password", ignoreCase = true) ||
                    message.contains("Can't find", ignoreCase = true) && password != null ->
                    if (password == null) PasswordRequiredException() else WrongPasswordException()

                message.contains("Unsupported", ignoreCase = true) ->
                    UnsupportedArchiveException("This archive uses a method the engine cannot read")

                else -> CorruptArchiveException("This archive could not be read", failure)
            }
        }
    }
}
