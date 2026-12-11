package com.drdisagree.teledrive.presentation.preview

import org.jetbrains.compose.resources.StringResource
import com.drdisagree.teledrive.core.files.DocumentKind
import com.drdisagree.teledrive.core.media.MediaPart

/** Alias so the document family is reachable from the preview package too. */
typealias PreviewDocumentKind = DocumentKind

sealed interface PreviewContent {

    data object Loading : PreviewContent

    /**
     * [finishing] is the named stage after the bytes land and before
     * the viewer opens (copy/decrypt/cache, then render): the UI shows
     * an indeterminate bar and the true counts, never a percent pinned
     * at 99/100 while work remains (honest-progress rule; the 16.7 MB
     * bookmarks.html pin in the 2.1.0 field test).
     */
    data class DownloadProgress(
        val transferred: Long,
        val total: Long,
        val finishing: Boolean = false
    ) : PreviewContent

    /** [model] is a file path or a ByteArray, both renderable by Coil. */
    data class Image(val model: Any) : PreviewContent

    data class LocalMedia(val path: String, val isAudio: Boolean) : PreviewContent

    data class StreamedMedia(
        val remoteFileId: String,
        val isAudio: Boolean,
        val parts: List<MediaPart> = emptyList(),
        val encrypted: Boolean = false
    ) : PreviewContent

    data class Pdf(val path: String) : PreviewContent

    data class Document(val path: String, val kind: DocumentKind) : PreviewContent

    data class PlainText(val text: String, val truncated: Boolean) : PreviewContent

    /** A real HTML page on disk, rendered by a browser engine (desktop),
     *  never flattened to text and never truncated to a text cap. */
    data class HtmlDocument(val path: String) : PreviewContent

    data class Archive(val entries: List<ArchiveEntry>, val format: String) : PreviewContent

    /** An APK: its true icon (adaptive layers composited on desktop)
     *  plus the basic facts its manifest declares. Any field may be
     *  missing on a stripped or unusual package. */
    data class Apk(
        val iconBytes: ByteArray?,
        val label: String?,
        val packageName: String?,
        val versionName: String?,
        val versionCode: Long?,
        val minSdk: Int?,
        val targetSdk: Int?,
        val permissions: List<String> = emptyList(),
        val sizeBytes: Long = 0L
    ) : PreviewContent {
        override fun equals(other: Any?): Boolean =
            other is Apk && label == other.label && packageName == other.packageName &&
                versionName == other.versionName && versionCode == other.versionCode &&
                minSdk == other.minSdk && targetSdk == other.targetSdk &&
                iconBytes.contentEquals(other.iconBytes)

        override fun hashCode(): Int {
            var result = iconBytes.contentHashCode()
            result = 31 * result + (packageName?.hashCode() ?: 0)
            result = 31 * result + (versionCode?.hashCode() ?: 0)
            return result
        }
    }

    data class RequiresDownload(val sizeBytes: Long) : PreviewContent

    data class Unsupported(val reasonRes: StringResource) : PreviewContent

    data class Failed(val messageRes: StringResource) : PreviewContent
}
