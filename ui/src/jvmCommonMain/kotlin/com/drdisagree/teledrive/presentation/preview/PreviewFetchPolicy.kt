package com.drdisagree.teledrive.presentation.preview

import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.core.telegram.TelegramClient

/**
 * How far a preview surface may go to fetch a cloud file on its own.
 *
 * [DEFAULT] is the historical full-screen preview behaviour (Android):
 * media streams only with the preference, small viewable files fetch.
 *
 * [DESKTOP_VIEWER] is Pranto's 2.1.0 order for PC: opening a file IS the
 * request — a 15 MB image, a 101 MB archive or a 16.7 MB HTML page opens
 * directly, with true progress while it arrives, never a
 * "Download to view" wall. Archives are deferred to the desktop archive
 * browser, which lists ZIPs over ranged reads and streams other formats
 * (7z/RAR/tar...) to a temp copy with honest progress, instead of the
 * resolver downloading them blind. Media still streams, never downloads.
 */
data class PreviewFetchPolicy(
    val autoFetchLimitBytes: Long = DEFAULT_AUTO_FETCH_LIMIT_BYTES,
    val streamMediaWithoutPreference: Boolean = false,
    val autoFetchArchives: Boolean = false,
    /** No size wall: any viewable type opens directly, however big. */
    val openDirectly: Boolean = false,
    /** Archives belong to the surface's own browser (ranged/streamed). */
    val deferArchivesToSurface: Boolean = false,
    /**
     * TDLib priority for the fetch. The opened file is what the user
     * is waiting on, so the desktop viewer fetches at preview
     * priority, above queued downloads and far above background
     * thumbnail generation; neighbour prefetch copies this policy
     * with background priority so warming the next photo never
     * starves the one on screen.
     */
    val downloadPriority: Int = TelegramClient.PRIORITY_NORMAL
) {
    companion object {
        val DEFAULT = PreviewFetchPolicy()
        val DESKTOP_VIEWER = PreviewFetchPolicy(
            autoFetchLimitBytes = Long.MAX_VALUE,
            autoFetchArchives = true,
            openDirectly = true,
            deferArchivesToSurface = true,
            downloadPriority = TelegramClient.PRIORITY_PREVIEW
        )
        const val DEFAULT_AUTO_FETCH_LIMIT_BYTES: Long = 10L * 1024 * 1024
    }
}

/** Media streams when the user preference allows it or the surface's policy demands it. */
internal fun shouldStreamMedia(streamBeforeDownload: Boolean, policy: PreviewFetchPolicy): Boolean =
    streamBeforeDownload || policy.streamMediaWithoutPreference

private val ARCHIVE_EXTENSIONS = listOf(
    ".zip", ".7z", ".rar", ".tar", ".tgz", ".txz", ".tbz", ".tbz2",
    ".tar.gz", ".tar.xz", ".tar.bz2", ".tar.zst", ".gz", ".bz2", ".xz", ".zst"
)

/** Archive by mime OR by name — Telegram mislabels 7z/RAR as octet-stream often. */
internal fun isArchiveFile(mimeType: String, fileName: String?): Boolean =
    MimeTypes.isArchive(mimeType) ||
        ARCHIVE_EXTENSIONS.any { fileName?.lowercase()?.endsWith(it) == true }

/** Whether a cloud file of this type/size may be fetched to the preview cache unasked. */
internal fun isAutoFetchable(
    mimeType: String,
    fileName: String?,
    sizeBytes: Long,
    policy: PreviewFetchPolicy
): Boolean {
    val archive = isArchiveFile(mimeType, fileName) &&
        MimeTypes.documentKindOf(mimeType, fileName) == null
    if (archive && policy.deferArchivesToSurface) return false
    // Comics (CBZ/CBR/CBT/CB7 are archives in disguise) and APKs (a
    // zip whose manifest/icon sit in a few entries) also belong to
    // the surface's ranged reader: fetching a 314 MB APK whole just
    // to show its icon is the failure this policy exists to prevent.
    if (policy.deferArchivesToSurface) {
        val kind = MimeTypes.documentKindOf(mimeType, fileName)
        if (kind == com.drdisagree.teledrive.core.files.DocumentKind.CBZ ||
            kind == com.drdisagree.teledrive.core.files.DocumentKind.CBR ||
            kind == com.drdisagree.teledrive.core.files.DocumentKind.CBT ||
            kind == com.drdisagree.teledrive.core.files.DocumentKind.CB7
        ) return false
        if (MimeTypes.isApk(mimeType, fileName)) return false
    }
    if (!policy.openDirectly && sizeBytes > policy.autoFetchLimitBytes) return false
    return MimeTypes.isImage(mimeType) ||
            MimeTypes.isText(mimeType) ||
            MimeTypes.isApk(mimeType, fileName) ||
            MimeTypes.isDocument(mimeType) ||
            MimeTypes.documentKindOf(mimeType, fileName) != null ||
            (policy.autoFetchArchives && archive)
}

/**
 * Whether resolving this file is guaranteed metadata-only, so a
 * neighbour video may be resolve-warmed while the current one
 * plays (2026-12-24 next-video Preparing): the resolver answers
 * StreamedMedia / RequiresDownload / LocalMedia from prefs,
 * parts and key checks alone and never fetches bytes, because
 * [isAutoFetchable] is false for a true video MIME under every
 * policy. Archive-named or document-kind files are excluded —
 * those CAN auto-fetch under the desktop policies. Byte
 * warm-up (serving/priming the next stream) is deliberately
 * NOT done here: it enters the locked one-stream loading path
 * and needs the user's explicit word.
 */
fun isResolveOnlyVideoWarmable(mimeType: String, fileName: String?): Boolean =
    MimeTypes.isVideo(mimeType) &&
        !isArchiveFile(mimeType, fileName) &&
        MimeTypes.documentKindOf(mimeType, fileName) == null &&
        !MimeTypes.isApk(mimeType, fileName)

/**
 * Honest progress: a percent exists ONLY when the total is truly known.
 * Unknown/zero total -> null, and the UI shows true counts climbing.
 */
internal fun fetchProgressPercent(transferred: Long, total: Long): Int? =
    if (total <= 0L) null
    else ((transferred.coerceIn(0L, total) * 100L) / total).toInt()
