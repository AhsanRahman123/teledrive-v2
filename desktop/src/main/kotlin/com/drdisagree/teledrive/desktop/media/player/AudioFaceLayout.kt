package com.drdisagree.teledrive.desktop.media.player

import kotlin.math.min
import kotlin.math.roundToInt

/** One calculated region of the audio face, in dp. */
internal data class AudioFaceSpan(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int
) {
    val right: Int get() = left + width
    val bottom: Int get() = top + height

    fun intersects(other: AudioFaceSpan): Boolean =
        left < other.right && other.left < right &&
            top < other.bottom && other.top < bottom
}

/**
 * The audio face's calculated regions — the Android player's
 * layout law (`AudioPlayerLayout.kt`) at PC screen size: fixed
 * sequential regions, never overlays hoping not to meet, so no
 * button can overlap another by construction (2.1.5: the
 * Queue|Lyrics pill sat under the translucent header and the
 * right side-arrow sat on the lyrics column for many builds,
 * because header, arrows and player were three independent
 * overlays and nothing calculated their regions).
 *
 * Regions, top to bottom: the reserved header (64 dp, the
 * Android TopAppBar height — the stage starts below it), the
 * stage (artwork block anchored to its top, plain space below,
 * the lyrics/queue panel as a real region on its right when
 * open), the resume row when shown, and the kept Limusic
 * bottom bar (88 dp, [AudioBarLayout] arithmetic untouched).
 * The side arrows live in the stage's plain space: the right
 * arrow ends exactly 16 dp left of the panel when it is open
 * and returns to the window edge when it closes. Below 900 dp
 * the panel becomes Android's modal sheet (scrim, right
 * anchored) instead of squeezing the stage, and the arrows
 * stand down while it is up.
 *
 * Pure arithmetic, pinned by AudioFaceLayoutTest at his window
 * size and at narrow widths; the composables only render what
 * this decides. Honest floor: below about 436 dp of height
 * (header + artwork block minimum + bar) the block's text
 * lines clip inside the stage instead of moving the bar.
 */
internal data class AudioFaceLayout(
    val header: AudioFaceSpan,
    val stage: AudioFaceSpan,
    val artworkBlock: AudioFaceSpan,
    val cardEdgeDp: Int,
    val panel: AudioFaceSpan?,
    val panelModal: Boolean,
    val resume: AudioFaceSpan?,
    val bar: AudioFaceSpan,
    val leftArrow: AudioFaceSpan,
    val rightArrow: AudioFaceSpan,
    val arrowsVisible: Boolean
) {
    companion object {
        const val HEADER_DP = 64
        const val ARROW_DP = 48
        const val ARROW_EDGE_DP = 16
        const val RESUME_DP = 40
        const val ARTWORK_TOP_PAD_DP = 24
        const val CARD_MAX_DP = 420
        const val PANEL_WIDE_DP = 400
        const val PANEL_MEDIUM_DP = 360
        const val PANEL_MODAL_BELOW_DP = 900

        /** Title/artist/album under the card, Android styles
         *  scaled one step for PC distance: 28 gap + two title
         *  lines + 8 + artist + 4 + album. */
        const val ARTWORK_TEXT_DP = 164

        fun panelWidthFor(widthDp: Int): Int = when {
            widthDp >= 1250 -> PANEL_WIDE_DP
            widthDp >= PANEL_MODAL_BELOW_DP -> PANEL_MEDIUM_DP
            else -> min(PANEL_MEDIUM_DP, widthDp * 92 / 100)
        }

        /** PC has the room Android does not: the panel opens by
         *  default at wide windows, closed (modal on demand)
         *  below them. */
        fun panelOpenByDefault(widthDp: Int): Boolean =
            widthDp >= PANEL_MODAL_BELOW_DP

        fun plan(
            widthDp: Int,
            heightDp: Int,
            panelOpen: Boolean,
            resumeShown: Boolean = false,
            topReserveDp: Int = HEADER_DP
        ): AudioFaceLayout {
            val width = widthDp.coerceAtLeast(0)
            val height = heightDp.coerceAtLeast(0)
            val header = AudioFaceSpan(0, 0, width, topReserveDp)
            val bar = AudioFaceSpan(
                0,
                height - AudioBarLayout.BAR_HEIGHT_DP,
                width,
                AudioBarLayout.BAR_HEIGHT_DP
            )
            val resume = if (resumeShown) {
                AudioFaceSpan(0, bar.top - RESUME_DP, width, RESUME_DP)
            } else {
                null
            }
            val middleTop = header.bottom
            val middleBottom = resume?.top ?: bar.top
            val middleHeight = (middleBottom - middleTop).coerceAtLeast(0)

            val panelModal = panelOpen && width < PANEL_MODAL_BELOW_DP
            val panel = if (panelOpen) {
                val panelWidth = panelWidthFor(width)
                AudioFaceSpan(
                    width - panelWidth, middleTop, panelWidth, middleHeight
                )
            } else {
                null
            }
            // A modal panel sheets over the stage; an inline panel
            // is a region the stage ends before.
            val stageRight = if (panel != null && !panelModal) {
                panel.left
            } else {
                width
            }
            val stage = AudioFaceSpan(0, middleTop, stageRight, middleHeight)

            // Card edge: Android's one artwork form scaled for
            // the bigger screen — min(0.42 x stage height, 420),
            // also capped so the block (card + 160 of title width)
            // keeps the arrows' plain space clear on both sides
            // and the text under the card inside the stage.
            val cardEdge = minOf(
                (middleHeight * 0.42f).roundToInt(),
                CARD_MAX_DP,
                stage.width - 320,
                middleHeight - ARTWORK_TOP_PAD_DP - ARTWORK_TEXT_DP
            ).coerceAtLeast(48)
            val blockWidth = min(stage.width, cardEdge + 160)
            val artworkBlock = AudioFaceSpan(
                left = (stage.width - blockWidth) / 2,
                top = middleTop + ARTWORK_TOP_PAD_DP,
                width = blockWidth,
                height = cardEdge + ARTWORK_TEXT_DP
            )

            val arrowTop = middleTop + (middleHeight - ARROW_DP) / 2
            val leftArrow = AudioFaceSpan(
                ARROW_EDGE_DP, arrowTop, ARROW_DP, ARROW_DP
            )
            // The right arrow never enters the panel region: its
            // span ends 16 dp left of the panel (or of the window
            // edge when the panel is closed).
            val arrowRightEdge = (panel?.left ?: width) - ARROW_EDGE_DP
            val rightArrow = AudioFaceSpan(
                arrowRightEdge - ARROW_DP, arrowTop, ARROW_DP, ARROW_DP
            )

            return AudioFaceLayout(
                header = header,
                stage = stage,
                artworkBlock = artworkBlock,
                cardEdgeDp = cardEdge,
                panel = panel,
                panelModal = panelModal,
                resume = resume,
                bar = bar,
                leftArrow = leftArrow,
                rightArrow = rightArrow,
                arrowsVisible = !panelModal
            )
        }
    }
}

/**
 * One owner of "current song" for the preview header (2.1.5:
 * the header kept naming the opened file while transport
 * next/previous moved the audio queue — the stuck title in
 * every screenshot). On an audio page the header follows
 * `AudioPlaybackService.session.currentItem`, the same identity
 * the stage, bar, queue highlight and lyrics already read;
 * inside an archive the entry name wins, and before the
 * session exists the opened file is the truth.
 */
internal object AudioFaceIdentity {

    fun headerTitle(
        entryName: String?,
        openedName: String,
        isAudioPage: Boolean,
        currentItemTitle: String?
    ): String = when {
        !entryName.isNullOrEmpty() -> entryName
        isAudioPage && !currentItemTitle.isNullOrEmpty() -> currentItemTitle
        else -> openedName
    }
}
