package com.drdisagree.teledrive.desktop.media.player

/**
 * The audio bottom bar's fixed-zone layout (Limusic face rules;
 * field-test problem 20: the bar overlapped and cut controls;
 * 2.1.3: controls were compact and misaligned, the volume
 * control squeezed past its 200% readout — "properly aligned
 * with good amount of space, not compacting").
 *
 * The bar is 98 dp (88 + the 10 dp transport/seek gap his
 * 2.1.5 verdict asked for: "the play pause button row is
 * too narrow to the seek slider… raise it a little"), three
 * zones, never more: track info left
 * (truncates), transport centre (fixed, centred), utilities
 * right (fixed). Play is the one 44 dp filled circle; every
 * other control is a 20 dp glyph in a 40 dp target with 8 dp
 * gaps; the volume slider gets a full 120 dp plus a 48 dp
 * readout so "200%" always fits. As the window narrows, pieces
 * drop into the overflow menu in one set order — effects, then
 * the volume slider collapses to its icon, then shuffle/repeat,
 * then the left title, then the panel chevron, then the cover
 * thumb, then the seek total-time, then the queue button, then
 * the volume icon — so the centre transport always keeps the
 * width of the buttons it actually shows and zones never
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
    val showVolumeIcon: Boolean,
    val showEffects: Boolean,
    val showPanelChevron: Boolean,
    val showQueueButton: Boolean,
    val showSeekTotalTime: Boolean,
    /** Width left for the centre transport + seek column. */
    val centreWidthDp: Int,
    /** Width of the transport buttons actually shown. */
    val transportWidthDp: Int
) {
    companion object {
        const val TRANSPORT_SEEK_GAP_DP = 10
        const val BAR_HEIGHT_DP = 88 + TRANSPORT_SEEK_GAP_DP
        const val PLAY_BUTTON_DP = 44
        const val ICON_GLYPH_DP = 20
        const val ICON_TARGET_DP = 40
        const val COVER_THUMB_DP = 52
        const val VOLUME_SLIDER_DP = 120
        const val VOLUME_READOUT_DP = 48
        const val TRANSPORT_GAP_DP = 8

        /** Transport row at its widest: shuffle, previous, play,
         *  next, repeat with 8 dp gaps. Podcast ±15 s buttons
         *  replace shuffle/repeat, never add to them, and drop
         *  to the overflow menu below 560 dp. */
        const val TRANSPORT_WIDTH_DP =
            ICON_TARGET_DP * 4 + PLAY_BUTTON_DP + TRANSPORT_GAP_DP * 4

        /** Previous, play, next — the transport that always shows. */
        const val CORE_TRANSPORT_WIDTH_DP =
            ICON_TARGET_DP * 2 + PLAY_BUTTON_DP + TRANSPORT_GAP_DP * 2

        private const val BAR_HORIZONTAL_PADDING_DP = 32
        private const val RIGHT_GAP_DP = 6

        fun forWidth(widthDp: Float): AudioBarLayout {
            val width = widthDp.toInt().coerceAtLeast(0)
            val showEffects = width >= 1250
            val showVolumeSlider = width >= 1080
            val showShuffleRepeat = width >= 760
            val showLeftTitle = width >= 920
            val showPanelChevron = width >= 600
            val showCoverThumb = width >= 520
            val showSeekTotalTime = width >= 600
            // Last to go: at the narrowest widths the queue button
            // and then the volume icon join the overflow so the
            // core transport (previous/play/next) keeps full width.
            val showQueueButton = width >= 440
            val showVolumeIcon = width >= 400
            val leftZoneWidthDp = when {
                width >= 1250 -> 300
                width >= 920 -> 220
                showCoverThumb -> COVER_THUMB_DP + ICON_TARGET_DP + 16
                else -> ICON_TARGET_DP
            }
            // Right zone: [volume icon], [slider + %], [effects],
            // lyrics, [queue], [chevron].
            var rightButtons = 1 // lyrics
            if (showVolumeIcon) rightButtons++
            if (showQueueButton) rightButtons++
            if (showEffects) rightButtons++
            if (showPanelChevron) rightButtons++
            var rightWidth = rightButtons * ICON_TARGET_DP +
                (rightButtons - 1) * RIGHT_GAP_DP
            if (showVolumeSlider) {
                rightWidth += VOLUME_SLIDER_DP + VOLUME_READOUT_DP +
                    RIGHT_GAP_DP * 2
            }
            val centre = width - BAR_HORIZONTAL_PADDING_DP -
                leftZoneWidthDp - rightWidth
            return AudioBarLayout(
                leftZoneWidthDp = leftZoneWidthDp,
                showCoverThumb = showCoverThumb,
                showLeftTitle = showLeftTitle,
                showShuffleRepeat = showShuffleRepeat,
                showVolumeSlider = showVolumeSlider,
                showVolumeIcon = showVolumeIcon,
                showEffects = showEffects,
                showPanelChevron = showPanelChevron,
                showQueueButton = showQueueButton,
                showSeekTotalTime = showSeekTotalTime,
                centreWidthDp = centre,
                transportWidthDp = if (showShuffleRepeat) {
                    TRANSPORT_WIDTH_DP
                } else {
                    CORE_TRANSPORT_WIDTH_DP
                }
            )
        }
    }
}
