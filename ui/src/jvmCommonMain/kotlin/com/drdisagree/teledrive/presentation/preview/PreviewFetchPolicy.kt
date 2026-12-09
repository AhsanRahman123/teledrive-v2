package com.drdisagree.teledrive.presentation.preview

import com.drdisagree.teledrive.core.files.MimeTypes

/**
 * How far a preview surface may go to fetch a cloud file on its own
 * (spec Part 4: the fetch policy is a property of the surface, not a
 * global constant).
 *
 * [DEFAULT] is exactly the behaviour the full-screen preview destination
 * has always had: media streams only when the stream-before-download
 * preference is on, and only small image/text/APK files (<= 10 MB) are
 * fetched on open. DirectLook passes an extended policy — media always
 * streams, archives may be fetched for their listing, and the auto-fetch
 * cap is larger — because Space-preview is judged on being instant from
 * Telegram. Android never passes a policy, so its behaviour is unchanged.
 */
data class PreviewFetchPolicy(
    val autoFetchLimitBytes: Long = DEFAULT_AUTO_FETCH_LIMIT_BYTES,
    val streamMediaWithoutPreference: Boolean = false,
    val autoFetchArchives: Boolean = false
) {
    companion object {
        val DEFAULT = PreviewFetchPolicy()
        const val DEFAULT_AUTO_FETCH_LIMIT_BYTES: Long = 10L * 1024 * 1024
    }
}

/** Media streams when the user preference allows it or the surface's policy demands it. */
internal fun shouldStreamMedia(streamBeforeDownload: Boolean, policy: PreviewFetchPolicy): Boolean =
    streamBeforeDownload || policy.streamMediaWithoutPreference

/** Whether a cloud file of this type/size may be fetched to the preview cache unasked. */
internal fun isAutoFetchable(
    mimeType: String,
    fileName: String?,
    sizeBytes: Long,
    policy: PreviewFetchPolicy
): Boolean {
    if (sizeBytes > policy.autoFetchLimitBytes) return false
    // Documents are fetched whole on open (spec Part 8.5): PDF plus the
    // whole document family, still size-gated by the policy cap above.
    // documentKindOf checks the file-name extension first, so a document
    // Telegram labelled octet-stream is still fetched; isDocument covers
    // the mime-alone case (and PDF).
    return MimeTypes.isImage(mimeType) ||
            MimeTypes.isText(mimeType) ||
            MimeTypes.isApk(mimeType, fileName) ||
            MimeTypes.isDocument(mimeType) ||
            MimeTypes.documentKindOf(mimeType, fileName) != null ||
            (policy.autoFetchArchives && MimeTypes.isArchive(mimeType))
}
