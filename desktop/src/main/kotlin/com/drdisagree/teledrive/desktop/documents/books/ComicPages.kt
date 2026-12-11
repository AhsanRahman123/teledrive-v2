package com.drdisagree.teledrive.desktop.documents.books

/**
 * Comic archive page ordering: image entries only, in natural order
 * (page2 before page10). Pure, so the ordering is unit-testable.
 *
 * Page detection (2.1.2, field-test B11 — a 1.1 MB CBZ reported "no
 * readable pages"): real-world chapters nest pages in a folder, mix
 * modern extensions (AVIF/JFIF/TIFF/HEIC/JXL), vary casing, use
 * backslash separators, and sometimes ship extensionless pages. So
 * detection is three layers: a broad extension set, junk exclusion
 * (__MACOSX resource forks, .DS_Store, ComicInfo and friends are
 * never pages), and — for entries with no known extension — a
 * magic-byte sniff of the extracted head ([hasImageMagic]) over
 * [isSniffCandidate] entries. A listing failure is NOT "no pages";
 * the viewer reports those separately.
 */
object ComicPages {

    val IMAGE_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "bmp",
        "avif", "jfif", "pjpeg", "pjp", "tif", "tiff",
        "heic", "heif", "jxl", "svg"
    )

    /** Extensions that are definitely not a page image. */
    private val NON_IMAGE_EXTENSIONS = setOf(
        "xml", "txt", "nfo", "json", "opf", "html", "htm", "css",
        "js", "md", "url", "ini", "db", "sfv", "cbz", "cbr", "cbt",
        "cb7", "zip", "rar", "7z", "tar", "pdf", "epub"
    )

    /** Normalised leaf name: backslashes become separators, junk trimmed. */
    private fun leafOf(name: String): String =
        name.replace('\\', '/').substringAfterLast('/').trim()

    private fun extensionOf(name: String): String =
        leafOf(name).trimEnd('.', ' ').substringAfterLast('.', "").lowercase()

    /** macOS/Windows archive junk that must never become a page. */
    fun isJunkEntry(name: String): Boolean {
        val normalised = name.replace('\\', '/')
        val leaf = leafOf(name)
        return normalised.split('/').any { it == "__MACOSX" } ||
            leaf.startsWith("._") ||
            leaf.equals(".DS_Store", ignoreCase = true) ||
            leaf.equals("Thumbs.db", ignoreCase = true) ||
            leaf.equals("desktop.ini", ignoreCase = true)
    }

    fun isImageEntry(name: String): Boolean {
        if (name.endsWith("/") || name.endsWith("\\")) return false
        if (isJunkEntry(name)) return false
        return extensionOf(name) in IMAGE_EXTENSIONS
    }

    /**
     * An entry that might be a page despite its name (no extension or
     * an unknown one): worth extracting and sniffing when the named
     * pages alone do not cover the chapter. Known non-images and
     * junk are never candidates.
     */
    fun isSniffCandidate(name: String): Boolean {
        if (name.endsWith("/") || name.endsWith("\\")) return false
        if (isJunkEntry(name)) return false
        if (isImageEntry(name)) return false
        val leaf = leafOf(name)
        if (leaf.isEmpty() || leaf.startsWith(".")) return false
        return extensionOf(name) !in NON_IMAGE_EXTENSIONS
    }

    /** True when [head] starts with a known image signature. */
    fun hasImageMagic(head: ByteArray): Boolean {
        if (head.size < 3) return false
        fun bytesAt(offset: Int, vararg bytes: Int): Boolean =
            head.size >= offset + bytes.size &&
                bytes.indices.all { head[offset + it] == bytes[it].toByte() }
        fun asciiAt(offset: Int, text: String): Boolean =
            head.size >= offset + text.length &&
                text.indices.all { head[offset + it] == text[it].code.toByte() }
        return when {
            // JPEG
            bytesAt(0, 0xFF, 0xD8, 0xFF) -> true
            // PNG
            bytesAt(0, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) -> true
            // GIF
            asciiAt(0, "GIF87a") || asciiAt(0, "GIF89a") -> true
            // WebP
            asciiAt(0, "RIFF") && asciiAt(8, "WEBP") -> true
            // BMP
            asciiAt(0, "BM") -> true
            // TIFF (both byte orders)
            bytesAt(0, 0x49, 0x49, 0x2A, 0x00) ||
                bytesAt(0, 0x4D, 0x4D, 0x00, 0x2A) -> true
            // AVIF / HEIC / HEIF: ISO-BMFF ftyp brand
            asciiAt(4, "ftyp") && (
                asciiAt(8, "avif") || asciiAt(8, "avis") ||
                    asciiAt(8, "heic") || asciiAt(8, "heix") ||
                    asciiAt(8, "hevc") || asciiAt(8, "mif1") ||
                    asciiAt(8, "msf1")
                ) -> true
            // JPEG XL (codestream or container)
            bytesAt(0, 0xFF, 0x0A) ||
                bytesAt(0, 0x00, 0x00, 0x00, 0x0C, 0x4A, 0x58, 0x4C, 0x20) -> true
            else -> false
        }
    }

    /**
     * A comparable natural-sort key: digit runs are zero-padded so they
     * compare numerically, text runs compare case-insensitively.
     */
    fun naturalSortKey(rawName: String): String {
        // Backslash separators sort as folder separators, so a
        // Windows-packed chapter keeps page order.
        val name = rawName.replace('\\', '/')
        val parts = mutableListOf<String>()
        var index = 0
        while (index < name.length) {
            if (name[index].isDigit()) {
                var end = index
                while (end < name.length && name[end].isDigit()) end++
                parts += "0" + name.substring(index, end).padStart(12, '0')
                index = end
            } else {
                var end = index
                while (end < name.length && !name[end].isDigit()) end++
                parts += "1" + name.substring(index, end).lowercase()
                index = end
            }
        }
        return parts.joinToString("")
    }

    /** The image entries of [names], filtered and naturally sorted. */
    fun sortedEntries(names: List<String>): List<String> =
        names.filter(::isImageEntry)
            .sortedWith(compareBy({ naturalSortKey(it) }, { it.lowercase() }))

    /** Sniff candidates of [names], naturally sorted. */
    fun sortedCandidates(names: List<String>): List<String> =
        names.filter(::isSniffCandidate)
            .sortedWith(compareBy({ naturalSortKey(it) }, { it.lowercase() }))

    /** [names] merged into one natural page order. */
    fun mergeSorted(names: Collection<String>): List<String> =
        names.distinct()
            .sortedWith(compareBy({ naturalSortKey(it) }, { it.lowercase() }))
}
