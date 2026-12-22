package com.drdisagree.teledrive.desktop.archive

import java.io.File
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.exception.ZipException
import net.lingala.zip4j.model.FileHeader

/**
 * ZIP via zip4j — the engine P7 proved for AES-256 encrypted ZIPs (the 2016
 * binding reports WRONG_PASSWORD for them even with the right password).
 * Unencrypted ZIPs take the same path: zip4j is already the app's ZIP
 * library, and its central-directory listing is the one-parse open §9.1 asks
 * for.
 */
internal class Zip4jArchiveReader private constructor(
    private val zip: ZipFile,
    private val password: String?,
    override val entries: List<ArchiveEntryInfo>,
    private val headers: Map<String, FileHeader>
) : ArchiveReader {

    override val format: ArchiveFormat = ArchiveFormat.ZIP

    override fun extract(
        entryPath: String,
        dest: File,
        guard: ArchiveGuard,
        onProgress: (written: Long, total: Long) -> Unit
    ) {
        val header = headers[normalizeArchiveEntryPath(entryPath)]
            ?: throw CorruptArchiveException("Entry not found in archive: $entryPath")
        if (header.isEncrypted && password == null) {
            throw PasswordRequiredException()
        }
        dest.parentFile?.mkdirs()
        val total = header.uncompressedSize
        try {
            zip.getInputStream(header).use { input ->
                dest.outputStream().buffered().use { raw ->
                    val output = guard.wrap(raw)
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var written = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        written += count
                        onProgress(written, total)
                    }
                }
            }
        } catch (failure: ZipException) {
            // Never delete dest: callers extract into a .part.
            throw mapZipFailure(header, failure)
        } catch (failure: Exception) {
            if (failure is ArchiveAbortedException) {
                throw failure
            }
            throw CorruptArchiveException("The entry could not be extracted: $entryPath", failure)
        }
        onProgress(total, total)
    }

    private fun mapZipFailure(header: FileHeader, failure: ZipException): Exception {
        val message = failure.message.orEmpty()
        return when {
            header.isEncrypted && (
                message.contains("password", ignoreCase = true) ||
                    message.contains("MAC", ignoreCase = true) ||
                    message.contains("check bytes", ignoreCase = true) ||
                    failure.type == ZipException.Type.WRONG_PASSWORD
                ) -> WrongPasswordException()

            failure.type == ZipException.Type.WRONG_PASSWORD -> WrongPasswordException()
            else -> CorruptArchiveException("The entry could not be extracted", failure)
        }
    }

    override fun close() {
        runCatching { zip.close() }
    }

    companion object {
        fun open(file: File, password: String?, guard: ArchiveGuard): Zip4jArchiveReader {
            guard.check()
            val zip = if (password != null) ZipFile(file, password.toCharArray()) else ZipFile(file)
            val headers = try {
                zip.fileHeaders
            } catch (failure: ZipException) {
                runCatching { zip.close() }
                throw CorruptArchiveException("This ZIP archive could not be read", failure)
            }
            guard.check()
            val entries = headers.map { header ->
                ArchiveEntryInfo(
                    path = normalizeArchiveEntryPath(header.fileName),
                    sizeBytes = header.uncompressedSize,
                    compressedBytes = header.compressedSize,
                    isDirectory = header.isDirectory ||
                        archiveEntryNameIsDirectory(header.fileName),
                    modifiedAtMillis = header.lastModifiedTimeEpoch.takeIf { it > 0 },
                    encrypted = header.isEncrypted
                )
            }
            return Zip4jArchiveReader(
                zip = zip,
                password = password,
                entries = entries,
                headers = headers.associateBy { normalizeArchiveEntryPath(it.fileName) }
            )
        }
    }
}
