package com.drdisagree.teledrive.desktop.ui

/**
 * Thumbnail queue cap (2.1.9): about twice the visible window
 * may queue; scrolling far no longer queues behind hundreds
 * of earlier jobs. Unknown window (first composition) gets a
 * modest default; a tiny window still gets a workable floor.
 */
internal fun archiveThumbnailQueueCap(visibleCount: Int): Int = when {
    visibleCount <= 0 -> 24
    else -> maxOf(8, visibleCount * 2)
}

/**
 * A queued entry open is stale when the user has scrolled far
 * from its row (2.1.9): more than one viewport beyond the
 * visible window either way. It must then cancel instead of
 * auto-pushing seconds later ("I didn't click and it
 * opened"). Unknown row/window is never stale.
 */
internal fun archiveOpenStaleOnScroll(
    openingRowIndex: Int,
    firstVisibleIndex: Int,
    lastVisibleIndex: Int
): Boolean {
    if (openingRowIndex < 0 || firstVisibleIndex < 0 ||
        lastVisibleIndex < firstVisibleIndex
    ) {
        return false
    }
    val margin = lastVisibleIndex - firstVisibleIndex + 1
    return openingRowIndex < firstVisibleIndex - margin ||
        openingRowIndex > lastVisibleIndex + margin
}

/**
 * Bottom-button scroll offset (2.1.9): align the last entry's
 * bottom (plus bottom padding) with the viewport bottom, in
 * every layout and zoom. A row taller than the viewport
 * top-aligns (offset 0, still scrollable); an unknown row
 * height asks for the full viewport so the lazy container
 * clamps to its true maximum scroll.
 */
internal fun archiveBottomScrollOffset(
    viewportHeightPx: Int,
    itemHeightPx: Int,
    bottomPaddingPx: Int
): Int = when {
    viewportHeightPx <= 0 -> 0
    itemHeightPx <= 0 -> -viewportHeightPx
    itemHeightPx + bottomPaddingPx >= viewportHeightPx -> 0
    else -> -(viewportHeightPx - itemHeightPx - bottomPaddingPx)
}

