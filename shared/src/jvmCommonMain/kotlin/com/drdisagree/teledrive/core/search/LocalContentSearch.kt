package com.drdisagree.teledrive.core.search

import com.drdisagree.teledrive.domain.model.DriveFile
import java.io.File

/**
 * The `content:` half of search (spec §3.2), over the files this device
 * already holds: a file can only be content-searched when a local copy
 * exists and its format carries readable text. Cloud-only files are
 * NOT matched — the search surface says so beside the token — and join
 * the results once they are downloaded like any other local copy.
 *
 * Office/PDF text extraction does not exist in the catalogue yet, so
 * the covered set is the text-bearing formats below; that boundary is
 * deliberate and documented rather than silently partial.
 */
object LocalContentSearch {

    private val TEXT_EXTENSIONS = setOf(
        "txt", "md", "markdown", "log", "json", "xml", "csv", "tsv",
        "lrc", "srt", "vtt", "ass", "html", "htm", "properties", "ini",
        "yaml", "yml", "toml"
    )

    private const val MAX_FILE_BYTES = 8L * 1024 * 1024
    private const val MAX_SCANNED_CHARS = 2_000_000

    fun isSearchable(file: DriveFile): Boolean {
        if (file.sizeBytes > MAX_FILE_BYTES) return false
        return file.extension.lowercase() in TEXT_EXTENSIONS ||
                file.mimeType.startsWith("text/")
    }

    /** True when every term appears in the file's local copy (case-insensitive). */
    fun matches(file: DriveFile, terms: List<String>): Boolean {
        if (terms.isEmpty()) return true
        val path = file.localPath ?: return false
        if (!isSearchable(file)) return false
        val local = File(path)
        if (!local.isFile) return false
        val text = runCatching {
            local.bufferedReader().use { reader ->
                val buffer = CharArray(MAX_SCANNED_CHARS)
                val read = reader.read(buffer)
                if (read <= 0) "" else String(buffer, 0, read)
            }
        }.getOrNull() ?: return false
        return terms.all { term -> text.contains(term, ignoreCase = true) }
    }
}
