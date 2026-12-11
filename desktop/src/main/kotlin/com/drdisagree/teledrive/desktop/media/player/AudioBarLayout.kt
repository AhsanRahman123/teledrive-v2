package com.drdisagree.teledrive.desktop.media.player

/**
 * The audio bottom bar's fixed-zone layout (Limusic face rules,
 * behaviour study §8; field-test problem 20: the bar overlapped
 * and cut controls).
 *
 * The bar is 72 dp, three zones, never more: track info left
 * (truncates), transport centre (fixed), utilities right
 * (fixed). Play is the one 36 dp filled circle; every other
 * control is an 18 dp glyph in a 32 dp target. As the window
 * narrows, pieces drop into the overflow menu in one set order —
 * effects, then the volume slider collapses to its icon, then
 * shuffle/repeat, then the left title, then the panel chevron,
 * then the cover thumb, then the seek total-time, then the
 * queue button — so the
 * centre transport always keeps its full width and zones never
 * overlap or wrap to a second row. Interface scale counts: at
 * 150% a 480 px window is a 320 dp bar, and the layout must
 * still fit.
 *
 * Pure arithmetic, pinned by tests at his window size and at
 * narrow widths; the composable only renders what this decides.
 */
internal data class AudioBarLayout(
    val leftZoneWidthDp: Int,
    val showCoverThumb: Boolean,
    val showLeftTitle: Boolean,
    val showShuffleRepeat: Boolean,
    val showVolumeSlider: Boolean,
    val showEffects: Boolean,
    val showPanelChevron: Boolean,
    val showQueueButton: Boolean,
    val showSeekTotalTime: Boolean,
    /** Width left for the centre transport + seek column. */
    val centreWidthDp: Int
) {
    companion object {
        const val BAR_HEIGHT_DP = 72
        const val PLAY_BUTTON_DP = 36
        const val ICON_GLYPH_DP = 18
        const val ICON_TARGET_DP = 32
        const val COVER_THUMB_DP = 48

        /** Transport row at its widest: shuffle, previous, play,
         *  next, repeat with 4 dp gaps. Podcast ±15 s buttons
         *  replace shuffle/repeat, never add to them. */
        const val TRANSPORT_WIDTH_DP =
            ICON_TARGET_DP * 4 + PLAY_BUTTON_DP + 4 * 4

        private const val BAR_HORIZONTAL_PADDING_DP = 24
        private const val RIGHT_GAP_DP = 2

        fun forWidth(widthDp: Float): AudioBarLayout {
            val width = widthDp.toInt().coerceAtLeast(0)
            val showEffects = width >= 1100
            val showVolumeSlider = width >= 950
            val showShuffleRepeat = width >= 700
            val showLeftTitle = width >= 860
            val showPanelChevron = width >= 560
            val showCoverThumb = width >= 480
            val showSeekTotalTime = width >= 560
            // Last to go: at the narrowest widths the queue button
            // joins the overflow so even the podcast transport
            // (previous/back/play/forward/next) keeps full width.
            val showQueueButton = width >= 400
            val leftZoneWidthDp = when {
                width >= 1100 -> 280
                width >= 860 -> 200
                showCoverThumb -> COVER_THUMB_DP + ICON_TARGET_DP + 12
                else -> ICON_TARGET_DP
            }
            // Right zone: volume icon, [slider + %], [effects],
            // lyrics, queue, [chevron].
            var rightButtons = 2 // volume, lyrics
            if (showQueueButton) rightButtons++
            if (showEffects) rightButtons++
            if (showPanelChevron) rightButtons++
            var rightWidth = rightButtons * ICON_TARGET_DP +
                (rightButtons - 1) * RIGHT_GAP_DP
            if (showVolumeSlider) rightWidth += 72 + 40 + RIGHT_GAP_DP * 2
            val centre = width - BAR_HORIZONTAL_PADDING_DP -
                leftZoneWidthDp - rightWidth
            return AudioBarLayout(
                leftZoneWidthDp = leftZoneWidthDp,
                showCoverThumb = showCoverThumb,
                showLeftTitle = showLeftTitle,
                showShuffleRepeat = showShuffleRepeat,
                showVolumeSlider = showVolumeSlider,
                showEffects = showEffects,
                showPanelChevron = showPanelChevron,
                showQueueButton = showQueueButton,
                showSeekTotalTime = showSeekTotalTime,
                centreWidthDp = centre
            )
        }
    }
}
