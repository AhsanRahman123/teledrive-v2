package com.drdisagree.teledrive.desktop.media.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 2.1.16 mini seek (Pranto 2026-12-24): the mini players carry a
 * draggable seek bar instead of volume — mini audio replaces its
 * volume slider, mini video keeps/improves its seek slider, and
 * the full players keep their volume sliders unchanged. Both
 * minis scrub through the full players' SeekDragController
 * contract: drag = thumb only, release = one seek, Esc = none.
 */
class MiniSeekSurfacesTest {

    private fun source(relative: String): String {
        val roots = listOf(
            File("src/main/kotlin"),
            File("desktop/src/main/kotlin")
        )
        val dir = roots.firstOrNull { it.isDirectory }
            ?: error("sources not found from ${File(".").absolutePath}")
        return File(dir, relative).readText()
    }

    private fun player(name: String): String = source(
        "com/drdisagree/teledrive/desktop/media/player/$name"
    )

    @Test
    fun miniAudioSeeksAndIslandCardHasVolume() {
        val mini = player("MiniAudioPlayer.kt")
        assertTrue(mini.contains("SeekDragController()"))
        assertTrue(mini.contains("service.seekTo(it)"))
        // 2.1.24 island media tab: volume joins seek in the
        // expanded card (Pranto final order).
        assertTrue(mini.contains("service.setVolume"))
        assertTrue(mini.contains("MAX_PLAYER_VOLUME"))
    }

    @Test
    fun miniVideoSeeksWithDragLabel() {
        val background = player("BackgroundPlayback.kt")
        assertTrue(background.contains("fun MiniVideoPlayer("))
        assertTrue(background.contains("SeekDragController()"))
        assertTrue(background.contains("BackgroundPlayback.seekTo(it)"))
        // The time label follows the drag target, like the full
        // player, and unknown duration is a disabled honest bar.
        assertTrue(background.contains("seekDrag.targetMs"))
        assertTrue(background.contains("enabled = parked.durationMs > 0L"))
    }

    @Test
    fun fullPlayersKeepVolume() {
        val full = player("MpvAudioPlayer.kt")
        assertTrue(full.contains("service.setVolume"))
        assertTrue(full.contains("SeekDragController()"))
    }

    @Test
    fun miniAudioSeekHonesty() {
        // Engine has not proven it switched to this song: no seek
        // (it would seek the previous song), duration from the
        // item only for display.
        assertFalse(
            miniAudioSeekEnabled(
                engineOwnsSong = false,
                engineDurationMs = 200_000L,
                itemDurationMs = 200_000L
            )
        )
        // Unknown duration: disabled, never a fake total.
        assertFalse(
            miniAudioSeekEnabled(
                engineOwnsSong = true,
                engineDurationMs = 0L,
                itemDurationMs = 0L
            )
        )
        assertTrue(
            miniAudioSeekEnabled(
                engineOwnsSong = true,
                engineDurationMs = 200_000L,
                itemDurationMs = 0L
            )
        )
        // Item duration backs up a not-yet-reported engine total.
        assertEquals(
            180_000L,
            miniAudioSeekDurationMs(
                engineOwnsSong = true,
                engineDurationMs = 0L,
                itemDurationMs = 180_000L
            )
        )
        assertEquals(
            0L,
            miniAudioSeekDurationMs(
                engineOwnsSong = false,
                engineDurationMs = 200_000L,
                itemDurationMs = 0L
            )
        )
    }
}
