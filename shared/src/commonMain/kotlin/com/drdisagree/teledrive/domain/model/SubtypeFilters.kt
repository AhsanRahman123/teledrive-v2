package com.drdisagree.teledrive.domain.model

/**
 * One file-type filter inside a category section (field test #20:
 * APKs, PDF/HTML inside Documents, zip inside Archives…). A subtype
 * is a named set of extensions; the section query matches any of
 * them. Labels are plain type names the user recognises, not MIME
 * strings.
 */
data class SubtypeFilter(
    val id: String,
    val label: String,
    val extensions: List<String>
)

object SubtypeFilters {

    private val byCategory: Map<FileCategory, List<SubtypeFilter>> = mapOf(
        FileCategory.IMAGE to listOf(
            SubtypeFilter("jpg", "JPG", listOf("jpg", "jpeg")),
            SubtypeFilter("png", "PNG", listOf("png")),
            SubtypeFilter("gif", "GIF", listOf("gif")),
            SubtypeFilter("webp", "WebP", listOf("webp")),
            SubtypeFilter("svg", "SVG", listOf("svg")),
            SubtypeFilter("heic", "HEIC", listOf("heic", "heif"))
        ),
        FileCategory.VIDEO to listOf(
            SubtypeFilter("mp4", "MP4", listOf("mp4", "m4v")),
            SubtypeFilter("mkv", "MKV", listOf("mkv")),
            SubtypeFilter("webm", "WebM", listOf("webm")),
            SubtypeFilter("mov", "MOV", listOf("mov")),
            SubtypeFilter("avi", "AVI", listOf("avi"))
        ),
        FileCategory.AUDIO to listOf(
            SubtypeFilter("mp3", "MP3", listOf("mp3")),
            SubtypeFilter("flac", "FLAC", listOf("flac")),
            SubtypeFilter("m4a", "M4A", listOf("m4a", "aac")),
            SubtypeFilter("ogg", "OGG", listOf("ogg", "opus")),
            SubtypeFilter("wav", "WAV", listOf("wav"))
        ),
        FileCategory.DOCUMENT to listOf(
            SubtypeFilter("pdf", "PDF", listOf("pdf")),
            SubtypeFilter("html", "HTML", listOf("html", "htm")),
            SubtypeFilter("txt", "Text", listOf("txt", "md")),
            SubtypeFilter("doc", "Word", listOf("doc", "docx", "odt")),
            SubtypeFilter("sheet", "Spreadsheet", listOf("xls", "xlsx", "csv", "ods")),
            SubtypeFilter("slides", "Slides", listOf("ppt", "pptx", "odp")),
            SubtypeFilter("epub", "EPUB", listOf("epub"))
        ),
        FileCategory.ARCHIVE to listOf(
            SubtypeFilter("zip", "ZIP", listOf("zip")),
            SubtypeFilter("7z", "7z", listOf("7z")),
            SubtypeFilter("rar", "RAR", listOf("rar")),
            SubtypeFilter("tar", "TAR", listOf("tar", "gz", "tgz", "bz2", "xz"))
        ),
        FileCategory.OTHER to listOf(
            SubtypeFilter("apk", "APK", listOf("apk", "xapk", "apks")),
            SubtypeFilter("exe", "Programs", listOf("exe", "msi", "dmg", "appimage")),
            SubtypeFilter("iso", "ISO", listOf("iso", "img"))
        )
    )

    fun forCategory(category: FileCategory): List<SubtypeFilter> =
        byCategory[category].orEmpty()
}
