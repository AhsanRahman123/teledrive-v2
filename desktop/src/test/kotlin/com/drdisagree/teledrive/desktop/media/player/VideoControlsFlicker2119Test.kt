package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.domain.model.PlayerBackingStrength
import com.drdisagree.teledrive.domain.model.PlayerIconColor
import com.drdisagree.teledrive.domain.model.PlayerTheme
import com.drdisagree.teledrive.domain.model.argbContrastRatio
import com.drdisagree.teledrive.domain.model.compositeArgbOver
import com.drdisagree.teledrive.domain.model.playerChromeTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.19 video-controls flicker (Pranto recording on 2.1.18):
 * control bar + top header flickered in/out as the mouse moved.
 *
 * Audit (gate VIDEO-FLICKER-2119-GATE.md): the show/hide logic
 * itself is the 1.6.26 known-good logic, unchanged since
 * 84533dfc (2026-12-11). What changed around it on 2026-12-24
 * (00ecab49 + b766dc78, shipped 2.1.16-2.1.18) coupled the tray
 * to the animated subtitle inset: tray width was derived from
 * the inset in composition, so every animation frame recomposed
 * the player and resized the tray, and tray height fed back
 * into the inset target. On top of that, every mouse-move event
 * incremented a snapshot-state tick read by the hide effect, so
 * moving the mouse recomposed the whole player per event and
 * restarted the idle timer per event; and the move threshold
 * compared against the previous event, so a slow mouse never
 * counted as activity at all and the controls hid mid-move.
 *
 * These tests pin the restored, stable discipline as a frame
 * sequence / timing harness: continuous movement (fast or slow)
 * keeps the controls up with exactly one reveal, stillness
 * hides them once after the delay, a manual hide is never
 * revived by movement, and the play/pause glyph colour reads
 * on every backing.
 */
class VideoControlsFlicker2119Test {

    /** One simulated frame of the controls layer. */
    private data class Frame(val atMs: Long, val visible: Boolean)

    /**
     * Drive [VideoControlsActivity] the way the player does:
     * pointer moves note activity (revealing an auto-hide),
     * the idle check hides after [delayMs] of stillness.
     * Returns every visibility transition as a frame.
     */
    private fun runSequence(
        delayMs: Long = 3_000L,
        showPreference: Boolean = true,
        moves: List<Triple<Long, Float, Float>>,
        untilMs: Long
    ): List<Frame> {
        val activity = VideoControlsActivity(initialMs = 0L)
        var visible = true
        val frames = mutableListOf(Frame(0L, true))
        val moveByTime = moves.groupBy { it.first }
        var now = 0L
        while (now <= untilMs) {
            moveByTime[now]?.forEach { (_, x, y) ->
                if (activity.onPointerMove(x, y, now) &&
                    !visible && showPreference
                ) {
                    visible = true
                    frames += Frame(now, true)
                }
            }
            if (visible && activity.shouldHide(now, delayMs)) {
                visible = false
                frames += Frame(now, false)
            }
            now += 16L
        }
        return frames
    }

    @Test
    fun `fast continuous mouse movement never hides the controls`() {
        // Mouse sweeping 20px every frame for 10 seconds: the
        // old per-event tick recomposed + restarted the timer
        // ~625 times; visibility must simply stay up.
        val moves = (0L..10_000L step 16L).map { t ->
            Triple(t, (t / 16L * 20L).toFloat(), 400f)
        }
        val frames = runSequence(moves = moves, untilMs = 10_000L)
        assertEquals(listOf(Frame(0L, true)), frames)
    }

    @Test
    fun `slow mouse movement still counts as activity`() {
        // 2px per frame: below the 4px threshold per event, so
        // the old previous-event comparison never counted a
        // single move and hid the controls mid-move. Distance
        // must accumulate from the last counted position.
        val moves = (0L..10_000L step 16L).map { t ->
            Triple(t, (t / 16L * 2L).toFloat(), 400f)
        }
        val frames = runSequence(moves = moves, untilMs = 10_000L)
        assertEquals(listOf(Frame(0L, true)), frames)
    }

    @Test
    fun `stillness hides once after the delay, next move reveals once`() {
        val moves = listOf(
            Triple(0L, 100f, 400f),
            Triple(8_000L, 300f, 400f)
        )
        val frames = runSequence(moves = moves, untilMs = 12_000L)
        assertEquals(4, frames.size)
        assertEquals(Frame(0L, true), frames[0])
        // Hidden at the first frame at/after 3s of stillness.
        assertFalse(frames[1].visible)
        assertTrue(frames[1].atMs in 3_000L..3_032L)
        // Revealed by the move at 8s, hidden again 3s later.
        assertEquals(Frame(8_000L, true), frames[2])
        assertFalse(frames[3].visible)
        assertTrue(frames[3].atMs in 11_000L..11_032L)
    }

    @Test
    fun `manual hide is never revived by mouse movement`() {
        val moves = (0L..10_000L step 16L).map { t ->
            Triple(t, (t / 16L * 20L).toFloat(), 400f)
        }
        val frames = runSequence(
            showPreference = false,
            moves = moves,
            untilMs = 10_000L
        )
        // Movement keeps activity fresh so no hide fires,
        // and no reveal transition is ever produced while
        // the preference says hidden.
        assertEquals(listOf(Frame(0L, true)), frames)
    }

    @Test
    fun `activity timestamp moves without any visibility churn`() {
        val activity = VideoControlsActivity(initialMs = 0L)
        var counted = 0
        for (t in 0L..5_000L step 16L) {
            if (activity.onPointerMove(t.toFloat(), 0f, t)) counted++
        }
        assertTrue(counted > 0)
        // Last counted move lands on the 16ms frame grid.
        assertEquals(4_992L, activity.lastActivityMs)
        assertFalse(activity.shouldHide(7_991L, 3_000L))
        assertTrue(activity.shouldHide(7_992L, 3_000L))
        assertEquals(0L, activity.remainingMs(9_000L, 3_000L))
    }

    @Test
    fun `play pause glyph colour reads on every backing`() {
        // The transport glyph uses the neutral panel foreground
        // (chromeText), never the chosen tint: a same-pole tint
        // (white on Light, black on Dark) is invisible with the
        // flat 2.1.12 chrome, which is how play/pause became
        // hard to read. Pin contrast over bright and dark
        // scenes for every theme/backing/icon choice.
        for (theme in PlayerTheme.entries) {
            for (backing in PlayerBackingStrength.entries) {
                for (icon in PlayerIconColor.entries) {
                    for (appDark in listOf(true, false)) {
                        val tokens = playerChromeTokens(
                            theme = theme,
                            iconColor = icon,
                            customIconArgb = null,
                            backing = backing,
                            appDark = appDark
                        )
                        val backingWithAlpha =
                            ((tokens.backingAlpha * 255).toLong() shl 24) or
                                (tokens.backingArgb and 0xFFFFFFL)
                        for (scene in listOf(0xFFFFFFFFL, 0xFF000000L)) {
                            val behind = compositeArgbOver(
                                backingWithAlpha, scene
                            )
                            val ratio = argbContrastRatio(
                                tokens.textArgb, behind
                            )
                            assertTrue(
                                "$theme/$backing/$icon dark=$appDark " +
                                    "scene=$scene ratio=$ratio",
                                ratio >= 3.0
                            )
                        }
                    }
                }
            }
        }
    }
}
