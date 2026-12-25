package com.drdisagree.teledrive.core.files

object MimeTypes {

    const val GENERIC = "application/octet-stream"

    fun fromFileName(fileName: String): String {
        val lowerName = fileName.lowercase()
        // Compound archive names first: the last extension alone
        // (.gz/.xz/.bz2/.zst) would lose the tar inside.
        when {
            lowerName.endsWith(".tar.gz") || lowerName.endsWith(".tgz") ->
                return "application/x-compressed-tar"
            lowerName.endsWith(".tar.xz") || lowerName.endsWith(".txz") ->
                return "application/x-xz-compressed-tar"
            lowerName.endsWith(".tar.bz2") || lowerName.endsWith(".tbz2") ||
                lowerName.endsWith(".tbz") -> return "application/x-bzip-compressed-tar"
            lowerName.endsWith(".tar.zst") -> return "application/x-zstd-compressed-tar"
        }
        val extension = fileName.substringAfterLast('.', "").lowercase()
        if (extension.isEmpty()) return GENERIC
        // The explicit table wins over the platform map: the desktop
        // map (URLConnection) misses or mislabels several media types
        // (webp, avif, m4a, ts, srt, log...), and an archive entry's
        // viewer routing is judged from this name alone.
        return when (extension) {
            // Images
            "jpg", "jpeg", "jfif" -> "image/jpeg"
            "png" -> "image/png"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "avif" -> "image/avif"
            "bmp" -> "image/bmp"
            "svg" -> "image/svg+xml"
            "tif", "tiff" -> "image/tiff"
            "ico" -> "image/x-icon"
            "heic" -> "image/heic"
            "heif" -> "image/heif"
            "jxl" -> "image/jxl"
            // Video
            "mp4", "m4v" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "wmv" -> "video/x-ms-wmv"
            "flv" -> "video/x-flv"
            "mpg", "mpeg" -> "video/mpeg"
            "3gp" -> "video/3gpp"
            "3g2" -> "video/3gpp2"
            "ts", "mts", "m2ts" -> "video/mp2t"
            "vob" -> "video/x-ms-vob"
            "ogv" -> "video/ogg"
            "rm", "rmvb" -> "video/vnd.rn-realvideo"
            "asf" -> "video/x-ms-asf"
            // Audio
            "mp3" -> "audio/mpeg"
            "flac" -> "audio/flac"
            "opus" -> "audio/opus"
            "ogg", "oga" -> "audio/ogg"
            "m4a", "m4b" -> "audio/mp4"
            "aac" -> "audio/aac"
            "wav" -> "audio/wav"
            "wma" -> "audio/x-ms-wma"
            "aif", "aiff" -> "audio/aiff"
            "ape" -> "audio/x-ape"
            "mka" -> "audio/x-matroska"
            "mid", "midi" -> "audio/midi"
            "amr" -> "audio/amr"
            // Text / documents
            "txt", "log", "ini", "cfg", "conf", "nfo" -> "text/plain"
            "md", "markdown" -> "text/markdown"
            "html", "htm" -> "text/html"
            "css" -> "text/css"
            "csv" -> "text/csv"
            "srt" -> "text/plain"
            "vtt" -> "text/vtt"
            "xml" -> "application/xml"
            "json" -> "application/json"
            "yml", "yaml" -> "application/yaml"
            "pdf" -> "application/pdf"
            "epub" -> "application/epub+zip"
            "fb2" -> "application/x-fictionbook+xml"
            "cbz" -> "application/x-cbz"
            "cbr" -> "application/x-cbr"
            "cbt" -> "application/x-cbt"
            "cb7" -> "application/x-cb7"
            "mobi" -> "application/x-mobipocket-ebook"
            "djvu", "djv" -> "image/vnd.djvu"
            "xps" -> "application/oxps"
            "chm" -> "application/vnd.ms-htmlhelp"
            // Archives
            "zip" -> "application/zip"
            "7z" -> "application/x-7z-compressed"
            "rar" -> "application/vnd.rar"
            "tar" -> "application/x-tar"
            "gz" -> "application/gzip"
            "bz2" -> "application/x-bzip2"
            "xz" -> "application/x-xz"
            "zst" -> "application/zstd"
            "iso" -> "application/x-iso9660-image"
            "apk" -> "application/vnd.android.package-archive"
            else -> platformMimeTypeFromExtension(extension) ?: GENERIC
        }
    }

    fun isImage(mimeType: String): Boolean = mimeType.startsWith("image/")

    fun isVideo(mimeType: String): Boolean = mimeType.startsWith("video/")

    /**
     * A movie uploaded as a document carries a generic mime; the name is
     * the only honest signal left (#17, the grey Doraemon tile).
     */
    fun isVideo(mimeType: String, fileName: String?): Boolean =
        isVideo(mimeType) ||
            (fileName != null && fromFileName(fileName).startsWith("video/"))

    fun isAudio(mimeType: String): Boolean = mimeType.startsWith("audio/")

    /**
     * The MIME an audio stream must be served under (2.1.19):
     * a song routed as audio by category/extension whose stored
     * MIME is generic (application/octet-stream from Telegram)
     * must still reach the stream server as audio — the
     * 2026-12-24 exact-length/main-reader audio behaviour is
     * MIME-gated, so a generic label silently disabled it and
     * most such songs never started. Stored audio MIME wins;
     * otherwise the name decides; a name that decides nothing
     * still serves as audio because the caller already knows
     * the content is a song.
     */
    fun audioMimeType(fileName: String, storedMimeType: String): String {
        if (isAudio(storedMimeType)) return storedMimeType
        val fromName = fromFileName(fileName)
        return if (isAudio(fromName)) fromName else "audio/mpeg"
    }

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
        "application/x-zip-compressed",
        "application/x-7z-compressed",
        "application/vnd.rar",
        "application/x-rar-compressed",
        "application/x-tar",
        "application/gzip",
        "application/x-gzip",
        "application/x-bzip2",
        "application/x-xz",
        "application/zstd",
        "application/x-compressed-tar",
        "application/x-xz-compressed-tar",
        "application/x-bzip-compressed-tar",
        "application/x-zstd-compressed-tar"
    )
}

/** The document family (spec Part 8.1), shared by routing and viewers. */
enum class DocumentKind { EPUB, FB2, CBZ, CBR, CBT, CB7, MOBI, CHM, DJVU, XPS }
