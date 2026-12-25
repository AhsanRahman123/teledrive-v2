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
    // PDF/HTML excluded (2026-12-24): keeping the prior
    // heavyweight viewer composed under the new file's header
    // was the ghost titles/toolbar/zoom overlap. Those switch
    // straight to their own named opening stage, one surface
    // owner at a time.
    this is PreviewContent.Image ||
        this is PreviewContent.Document ||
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

/**
 * Which retained bitmap the image viewer paints (guardian F1,
 * 2.1.11 fix round): a READY bitmap for the current file always
 * wins by matching id — GIF frame first, then the still decode.
 * A prior file's bitmap is keep-prior only while the next file
 * is neither ready nor failed: GIF->still must not keep painting
 * the old GIF once the still lands, still/GIF->SVG must hand
 * over to the vector render, and a failed next file replaces
 * the prior picture with the honest failure, never hides behind
 * it. Rapid W/E is the same rule per switch: ids that do not
 * match the current file are prior, never current.
 */
internal fun <T> selectImageBitmap(
    currentFileId: String,
    gifForId: String?,
    gifBitmap: T?,
    shownForId: String?,
    shownBitmap: T?,
    vectorReady: Boolean,
    failed: Boolean,
    filmstripBitmap: T?
): T? {
    if (gifForId == currentFileId && gifBitmap != null) {
        return gifBitmap
    }
    if (shownForId == currentFileId && shownBitmap != null) {
        return shownBitmap
    }
    if (vectorReady || failed) return null
    return gifBitmap ?: shownBitmap ?: filmstripBitmap
}

/**
 * 2.1.23 stable image viewer restore. Chrome (header + side
 * arrows) resets visible only on first open or a kind change:
 * image-to-image next/previous keeps the viewer's own hide/show
 * state, so hidden controls never pop back stacked over the
 * next picture (the per-file reset left header/arrows up while
 * toolbar/filmstrip stayed hidden, with nothing re-reporting).
 */
internal fun previewChromeResetOnSwitch(
    prevIsImage: Boolean?,
    nextIsImage: Boolean
): Boolean = prevIsImage == null || prevIsImage != nextIsImage

/** Toast inset: above toolbar+filmstrip only while chrome is up. */
internal fun imageToastBottomDp(
    isImage: Boolean,
    chromeVisible: Boolean,
    hasFilmstrip: Boolean
): Int = when {
    !isImage -> 0
    !chromeVisible -> 24
    hasFilmstrip -> 176
    else -> 92
}

/**
 * Honest loading line only when nothing is on screen: a
 * keep-prior picture during a switch, and sharpening over a
 * shown picture, never flash an Opening pill over the image.
 */
internal fun imageLoadingPillVisible(
    isLoading: Boolean,
    hasDisplayedBitmap: Boolean
): Boolean = isLoading && !hasDisplayedBitmap

/** Arrow/Page navigation direction for the image viewer, 0 = not nav. */
internal fun imageNavDirection(keyName: String): Int = when (keyName) {
    "DirectionLeft", "PageUp" -> -1
    "DirectionRight", "PageDown" -> 1
    else -> 0
}
