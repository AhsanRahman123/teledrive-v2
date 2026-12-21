package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.presentation.preview.PreviewContent

/**
 * Keep-prior viewer switching (2.1.11): W/E between images,
 * archive entries, HTML/PDF/MD/TXT flashed a split-second
 * loading screen on every switch because the pane rendered
 * the resolver's Loading state instead of the viewer already
 * on screen. The rule: while the next file is still loading
 * (or downloading), the prior ready viewer stays up; it is
 * replaced only when the next content is actually ready.
 * First open (no prior) still shows the honest loading stage.
 *
 * Only document/image family content is kept: media keeps its
 * own player handover, and a failed/unsupported result always
 * replaces the prior viewer immediately.
 */
internal fun PreviewContent.isKeepPriorViewerContent(): Boolean =
    this is PreviewContent.Image ||
        this is PreviewContent.Pdf ||
        this is PreviewContent.Document ||
        this is PreviewContent.HtmlDocument ||
        this is PreviewContent.PlainText

internal fun shouldKeepPriorViewer(
    nextContent: PreviewContent,
    priorFileId: String?,
    nextFileId: String
): Boolean =
    (nextContent is PreviewContent.Loading ||
        nextContent is PreviewContent.DownloadProgress) &&
        priorFileId != null &&
        priorFileId != nextFileId
