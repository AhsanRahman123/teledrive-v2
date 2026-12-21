package com.drdisagree.teledrive.core.files

import com.drdisagree.teledrive.domain.model.FileCategory

/**
 * Every file type gets its own distinct icon + type label
 * everywhere (2.1.10): video, audio, image, PDF, archive,
 * HTML, text, document, spreadsheet, presentation, code,
 * subtitle, font, APK/program — the generic document icon
 * is only for truly unknown types. One mapping shared by
 * archive entries, files list/grid, search, trash, picker,
 * queue, gallery/collections/recent/downloads placeholders,
 * so no surface can fork its own icon choice.
 */
enum class FileIconFamily {
    VIDEO,
    AUDIO,
    IMAGE,
    PDF,
    ARCHIVE,
    HTML,
    TEXT,
    DOCUMENT,
    SPREADSHEET,
    PRESENTATION,
    CODE,
    SUBTITLE,
    FONT,
    APK,
    PROGRAM,
    UNKNOWN
}

private val VIDEO_EXTENSIONS = setOf(
    "mp4", "mkv", "avi", "mov", "webm", "wmv", "flv", "m4v",
    "mpg", "mpeg", "3gp", "m2ts", "vob", "ogv", "rmvb"
)
private val AUDIO_EXTENSIONS = setOf(
    "mp3", "flac", "wav", "ogg", "oga", "m4a", "aac", "opus",
    "wma", "aiff", "alac", "mid", "midi", "amr", "ape", "dsf"
)
private val IMAGE_EXTENSIONS = setOf(
    "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "ico",
    "tif", "tiff", "heic", "heif", "avif", "psd", "raw", "dng"
)
private val ARCHIVE_EXTENSIONS = setOf(
    "zip", "7z", "rar", "tar", "gz", "tgz", "bz2", "xz", "zst",
    "lz4", "cab", "iso", "img", "dmg", "deb", "rpm", "jar",
    "war"
)
private val HTML_EXTENSIONS = setOf("html", "htm", "xhtml", "mhtml", "hta")
private val TEXT_EXTENSIONS = setOf(
    "txt", "md", "markdown", "log", "rtf", "text", "nfo"
)
private val DOCUMENT_EXTENSIONS = setOf(
    "doc", "docx", "odt", "pages", "wpd", "tex", "djvu", "xps",
    "epub", "cbz", "cbr"
)
private val SPREADSHEET_EXTENSIONS = setOf(
    "xls", "xlsx", "xlsm", "ods", "numbers", "tsv", "csv"
)
private val PRESENTATION_EXTENSIONS = setOf(
    "ppt", "pptx", "odp", "key", "pps", "ppsx"
)
private val CODE_EXTENSIONS = setOf(
    "kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "c",
    "h", "cpp", "cc", "hpp", "cs", "go", "rs", "rb", "php",
    "swift", "sh", "bash", "zsh", "ps1", "json", "xml",
    "yml", "yaml", "toml", "ini", "cfg", "conf", "sql", "css",
    "scss", "less", "vue", "dart", "lua", "pl", "r", "scala",
    "hs", "ex", "erl", "clj", "gradle", "properties", "env"
)
private val SUBTITLE_EXTENSIONS = setOf(
    "srt", "ass", "ssa", "vtt", "sub", "sbv", "ttml", "dfxp", "lrc"
)
private val FONT_EXTENSIONS = setOf(
    "ttf", "otf", "woff", "woff2", "eot", "fon", "fnt"
)
private val APK_EXTENSIONS = setOf("apk", "xapk", "apks", "apkm", "aab")
private val PROGRAM_EXTENSIONS = setOf(
    "exe", "msi", "bat", "cmd", "com", "scr", "appimage", "run", "bin", "dll",
    "so", "dylib", "sys", "drv", "ocx", "cpl"
)

/**
 * Family for one file: extension first (the name is what he
 * sees), then mime, then the coarse category. A known type
 * never lands in [FileIconFamily.UNKNOWN].
 */
fun fileIconFamily(
    name: String,
    mimeType: String,
    category: FileCategory
): FileIconFamily {
    when (FileKind.extensionOf(name)) {
        in VIDEO_EXTENSIONS -> return FileIconFamily.VIDEO
        in AUDIO_EXTENSIONS -> return FileIconFamily.AUDIO
        in IMAGE_EXTENSIONS -> return FileIconFamily.IMAGE
        "pdf" -> return FileIconFamily.PDF
        in ARCHIVE_EXTENSIONS -> return FileIconFamily.ARCHIVE
        in HTML_EXTENSIONS -> return FileIconFamily.HTML
        in SPREADSHEET_EXTENSIONS -> return FileIconFamily.SPREADSHEET
        in PRESENTATION_EXTENSIONS -> return FileIconFamily.PRESENTATION
        in DOCUMENT_EXTENSIONS -> return FileIconFamily.DOCUMENT
        in SUBTITLE_EXTENSIONS -> return FileIconFamily.SUBTITLE
        in FONT_EXTENSIONS -> return FileIconFamily.FONT
        in APK_EXTENSIONS -> return FileIconFamily.APK
        in PROGRAM_EXTENSIONS -> return FileIconFamily.PROGRAM
        in CODE_EXTENSIONS -> return FileIconFamily.CODE
        in TEXT_EXTENSIONS -> return FileIconFamily.TEXT
    }
    val mime = mimeType.lowercase().substringBefore(';').trim()
    return when {
        mime == "application/pdf" -> FileIconFamily.PDF
        MimeTypes.isApk(mime, name) -> FileIconFamily.APK
        mime == "text/html" -> FileIconFamily.HTML
        mime.startsWith("video/") -> FileIconFamily.VIDEO
        mime.startsWith("audio/") -> FileIconFamily.AUDIO
        mime.startsWith("image/") -> FileIconFamily.IMAGE
        mime.startsWith("font/") ||
            mime.contains("font") -> FileIconFamily.FONT
        mime.contains("spreadsheet") || mime.contains("excel") ->
            FileIconFamily.SPREADSHEET
        mime.contains("presentation") || mime.contains("powerpoint") ->
            FileIconFamily.PRESENTATION
        mime.contains("zip") || mime.contains("compressed") ||
            mime.contains("archive") || mime.contains("rar") ||
            mime.contains("7z") -> FileIconFamily.ARCHIVE
        mime == "text/plain" || mime == "text/markdown" ->
            FileIconFamily.TEXT
        mime.startsWith("text/") -> FileIconFamily.CODE
        category == FileCategory.VIDEO -> FileIconFamily.VIDEO
        category == FileCategory.AUDIO -> FileIconFamily.AUDIO
        category == FileCategory.IMAGE -> FileIconFamily.IMAGE
        category == FileCategory.ARCHIVE -> FileIconFamily.ARCHIVE
        category == FileCategory.DOCUMENT -> FileIconFamily.DOCUMENT
        else -> FileIconFamily.UNKNOWN
    }
}

/**
 * Type-label fit on the icon: font size so the whole label
 * (up to 8 chars) fits inside [tileDp] with padding, never
 * clipped or ellipsised at small sizes. Bold label glyphs
 * average ~0.62em wide; the badge adds 8dp horizontal
 * padding. No font floor (G7): a 6sp floor broke the fit
 * guarantee for 8-char labels on 28-44dp tiles — the badge
 * ellipsised. The label shrinks to fit, whole, always.
 */
fun fileTypeLabelFontSizeSp(label: String, tileDp: Float): Float {
    val base = (tileDp * 0.16f).coerceIn(7f, 11f)
    val chars = label.length.coerceAtLeast(1)
    val available = (tileDp - 10f).coerceAtLeast(12f)
    val fit = available / (chars * 0.62f)
    return minOf(base, fit)
}

/** Estimated badge width for [label] at [fontSizeSp], in dp. */
fun fileTypeLabelWidthDp(label: String, fontSizeSp: Float): Float =
    label.length * fontSizeSp * 0.62f + 8f

/**
 * Display name for stored names carrying percent-encoding
 * (live F11: "%%24bijoy" / "%24bijoy" for "$24bijoy" from
 * Telegram metadata double-encoding). Decodes %%XX and %XX
 * hex escapes to their character; a % not followed by two
 * hex digits stays literal, so "100% done" is untouched.
 * Display only — stored names and paths never change.
 */
fun decodePercentEncodedName(name: String): String {
    if (!name.contains('%')) return name
    val out = StringBuilder(name.length)
    var i = 0
    while (i < name.length) {
        val c = name[i]
        if (c == '%') {
            // %%XX (double-encoded) first, then %XX.
            val doubleHex = name.getOrNull(i + 1) == '%' &&
                isHex(name.getOrNull(i + 2)) &&
                isHex(name.getOrNull(i + 3))
            val singleHex = isHex(name.getOrNull(i + 1)) &&
                isHex(name.getOrNull(i + 2))
            when {
                doubleHex -> {
                    out.append(
                        name.substring(i + 2, i + 4)
                            .toInt(16).toChar()
                    )
                    i += 4
                }
                singleHex -> {
                    out.append(
                        name.substring(i + 1, i + 3)
                            .toInt(16).toChar()
                    )
                    i += 3
                }
                else -> {
                    out.append(c)
                    i++
                }
            }
        } else {
            out.append(c)
            i++
        }
    }
    return out.toString()
}

private fun isHex(c: Char?): Boolean =
    c != null && (c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F')
