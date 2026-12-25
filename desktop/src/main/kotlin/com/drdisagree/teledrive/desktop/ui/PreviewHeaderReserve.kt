package com.drdisagree.teledrive.desktop.ui

/**
 * How much height the preview content reserves for the
 * overlay title row (2.1.19). Media pages reserve nothing —
 * chrome floats over the picture. Document pages (PDF,
 * HTML, TXT, archive, text) reserve exactly the title
 * row's measured height, so their toolbar sits directly
 * under the share/info/3-dot row with no empty band and
 * the page keeps every reclaimed pixel. Before the first
 * measurement the old 64dp stands, so nothing jumps under
 * the header on the opening frame.
 */
internal fun previewHeaderReserveDp(
    mediaPage: Boolean,
    measuredHeaderHeightDp: Float?
): Float = when {
    mediaPage -> 0f
    measuredHeaderHeightDp != null &&
        measuredHeaderHeightDp > 0f -> measuredHeaderHeightDp
    else -> 64f
}
