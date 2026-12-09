package com.drdisagree.teledrive.core.files

object MimeTypes {

    const val GENERIC = "application/octet-stream"

    fun fromFileName(fileName: String): String {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        if (extension.isEmpty()) return GENERIC
        return platformMimeTypeFromExtension(extension) ?: when (extension) {
            "mkv" -> "video/x-matroska"
            "flac" -> "audio/flac"
            "opus" -> "audio/opus"
            "7z" -> "application/x-7z-compressed"
            "rar" -> "application/vnd.rar"
            "md" -> "text/markdown"
            "json" -> "application/json"
            "yml", "yaml" -> "application/yaml"
            "heic" -> "image/heic"
            "heif" -> "image/heif"
            "apk" -> "application/vnd.android.package-archive"
            "epub" -> "application/epub+zip"
            "fb2" -> "application/x-fictionbook+xml"
            "cbz" -> "application/x-cbz"
            "cbr" -> "application/x-cbr"
            "cbt" -> "application/x-cbt"
            "cb7" -> "application/x-cb7"
            "mobi" -> "application/x-mobipocket-ebook"
            "djvu" -> "image/vnd.djvu"
            "djv" -> "image/vnd.djvu"
            "xps" -> "application/oxps"
            "chm" -> "application/vnd.ms-htmlhelp"
            else -> GENERIC
        }
    }

    fun isImage(mimeType: String): Boolean = mimeType.startsWith("image/")

    fun isVideo(mimeType: String): Boolean = mimeType.startsWith("video/")

    fun isAudio(mimeType: String): Boolean = mimeType.startsWith("audio/")

    fun isPdf(mimeType: String): Boolean = mimeType == "application/pdf"

    fun isMarkdown(mimeType: String): Boolean = mimeType == "text/markdown"

    fun isApk(mimeType: String, fileName: String? = null): Boolean =
        mimeType == "application/vnd.android.package-archive" ||
                fileName?.lowercase()?.endsWith(".apk") == true

    fun isText(mimeType: String): Boolean =
        mimeType.startsWith("text/") ||
                mimeType == "application/json" ||
                mimeType == "application/xml" ||
                mimeType == "application/yaml"

    fun isEpub(mimeType: String): Boolean = mimeType == "application/epub+zip"

    fun isFb2(mimeType: String): Boolean = mimeType == "application/x-fictionbook+xml"

    fun isComic(mimeType: String): Boolean = mimeType in setOf(
        "application/x-cbz",
        "application/x-cbr",
        "application/x-cbt",
        "application/x-cb7"
    )

    /** Engine-less (for now) document mimes: MOBI, CHM, DjVu, XPS. */
    fun isEngineLessDocument(mimeType: String): Boolean = mimeType in setOf(
        "application/x-mobipocket-ebook",
        "application/vnd.ms-htmlhelp",
        "image/vnd.djvu",
        "application/oxps",
        "application/vnd.ms-xpsdocument"
    )

    /** Any document-family mime (PDF included), judged from the mime alone. */
    fun isDocument(mimeType: String): Boolean =
        isPdf(mimeType) || isEpub(mimeType) || isFb2(mimeType) ||
                isComic(mimeType) || isEngineLessDocument(mimeType)

    /**
     * The document kind for a file, or null when it is not in the document
     * family. The file-name extension wins when the mime is generic
     * (Telegram files often carry octet-stream), so the extension is
     * checked first, then the mime.
     */
    fun documentKindOf(mimeType: String, fileName: String?): DocumentKind? {
        val extension = fileName?.substringAfterLast('.', "")?.lowercase().orEmpty()
        when (extension) {
            "epub" -> return DocumentKind.EPUB
            "fb2" -> return DocumentKind.FB2
            "cbz" -> return DocumentKind.CBZ
            "cbr" -> return DocumentKind.CBR
            "cbt" -> return DocumentKind.CBT
            "cb7" -> return DocumentKind.CB7
            "mobi" -> return DocumentKind.MOBI
            "chm" -> return DocumentKind.CHM
            "djvu", "djv" -> return DocumentKind.DJVU
            "xps" -> return DocumentKind.XPS
        }
        return when (mimeType) {
            "application/epub+zip" -> DocumentKind.EPUB
            "application/x-fictionbook+xml" -> DocumentKind.FB2
            "application/x-cbz" -> DocumentKind.CBZ
            "application/x-cbr" -> DocumentKind.CBR
            "application/x-cbt" -> DocumentKind.CBT
            "application/x-cb7" -> DocumentKind.CB7
            "application/x-mobipocket-ebook" -> DocumentKind.MOBI
            "application/vnd.ms-htmlhelp" -> DocumentKind.CHM
            "image/vnd.djvu" -> DocumentKind.DJVU
            "application/oxps", "application/vnd.ms-xpsdocument" -> DocumentKind.XPS
            else -> null
        }
    }

    fun isArchive(mimeType: String): Boolean = mimeType in setOf(
        "application/zip",
        "application/x-7z-compressed",
        "application/vnd.rar",
        "application/x-tar",
        "application/gzip"
    )
}

/** The document family (spec Part 8.1), shared by routing and viewers. */
enum class DocumentKind { EPUB, FB2, CBZ, CBR, CBT, CB7, MOBI, CHM, DJVU, XPS }
