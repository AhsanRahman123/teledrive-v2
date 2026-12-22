package com.drdisagree.teledrive.desktop.archive

import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * Permanent on-disk archive index cache (his words: "fetch once,
 * cache permanently... They will retire when I'm going to go to
 * settings and then clear those cache").
 *
 * The listing of an archive whose index was fetched once is stored
 * beside its extracted entries, inside the app cache area — so
 * re-opening, going back, or Esc from an entry shows the listing
 * instantly instead of re-reading the index over the wire, and
 * clearing the app cache in Settings is what retires it. The
 * reader still opens in the background for entry bytes; the
 * listing never waits for it.
 *
 * One small text file per archive: a header line (format, archive
 * size it was read from) and one line per entry. A size mismatch
 * or any parse failure is a cache miss, never a wrong listing.
 */
object ArchiveIndexDiskCache {

    private const val FILE_NAME = "index-cache.txt"

    /**
     * Per-archive cache folder name. SHA-256 of the file id, not
     * hashCode: with a permanent index cache, a 32-bit collision
     * would show another archive's listing forever.
     */
    fun cacheDirName(fileId: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(fileId.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    private const val VERSION = "v1"

    data class CachedIndex(
        val format: ArchiveFormat,
        val entries: List<ArchiveEntryInfo>
    )

    fun read(dir: File, archiveSizeBytes: Long): CachedIndex? {
        val file = File(dir, FILE_NAME)
        if (!file.isFile) return null
        return runCatching {
            val lines = file.readLines(Charsets.UTF_8)
            if (lines.isEmpty()) return null
            val header = lines.first().split('\t')
            if (header.size != 3 || header[0] != VERSION) return null
            val format = ArchiveFormat.valueOf(header[1])
            val size = header[2].toLong()
            if (archiveSizeBytes > 0L && size > 0L && size != archiveSizeBytes) {
                return null
            }
            val entries = lines.drop(1).filter { it.isNotEmpty() }.map { line ->
                val parts = line.split('\t')
                require(parts.size == 6) { "bad index cache line" }
                ArchiveEntryInfo(
                    path = URLDecoder.decode(parts[0], Charsets.UTF_8)
                        .let { raw ->
                            // Keep the directory trailing slash the
                            // normaliser strips, so a cached listing
                            // round-trips exactly.
                            val normalised = normalizeArchiveEntryPath(raw)
                            if (archiveEntryNameIsDirectory(raw) &&
                                normalised.isNotEmpty()
                            ) {
                                "$normalised/"
                            } else {
                                normalised
                            }
                        },
                    sizeBytes = parts[1].toLong(),
                    compressedBytes = parts[2].toLong(),
                    isDirectory = parts[3] == "1",
                    encrypted = parts[4] == "1",
                    modifiedAtMillis = parts[5].toLong().takeIf { it >= 0L }
                )
            }
            CachedIndex(format, entries)
        }.getOrNull()
    }

    fun write(
        dir: File,
        format: ArchiveFormat,
        archiveSizeBytes: Long,
        entries: List<ArchiveEntryInfo>
    ) {
        runCatching {
            dir.mkdirs()
            val target = File(dir, FILE_NAME)
            val part = File(dir, "$FILE_NAME.part")
            part.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write("$VERSION\t${format.name}\t$archiveSizeBytes")
                writer.newLine()
                for (entry in entries) {
                    writer.write(
                        listOf(
                            URLEncoder.encode(entry.path, Charsets.UTF_8),
                            entry.sizeBytes.toString(),
                            entry.compressedBytes.toString(),
                            if (entry.isDirectory) "1" else "0",
                            if (entry.encrypted) "1" else "0",
                            (entry.modifiedAtMillis ?: -1L).toString()
                        ).joinToString("\t")
                    )
                    writer.newLine()
                }
            }
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
        }
    }
}
