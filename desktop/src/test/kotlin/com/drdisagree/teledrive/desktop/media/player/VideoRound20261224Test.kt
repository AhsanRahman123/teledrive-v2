package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.drdisagree.teledrive.presentation.platform.FileShareResult
import com.drdisagree.teledrive.presentation.platform.FileSharer
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import com.drdisagree.teledrive.presentation.platform.LocalUrlOpener
import com.drdisagree.teledrive.presentation.platform.UrlOpener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Slice C fix round 2026-12-24: back-to-video provider scope,
 * stage-capped frame copy, PiP placement/size, scaling
 * persistence parsing, brightness honesty, portrait tray width.
 */
@OptIn(ExperimentalTestApi::class)
class VideoRound20261224Test {

    // (1) The pane reads both locals unconditionally; inside a
    // provider (Main's fixed tree shape) they compose, outside
    // they throw the exact back-to-video error.
    @Test
    fun `url opener and file sharer compose inside provider, throw outside`() {
        var readInside = false
        runDesktopComposeUiTest(width = 400, height = 300) {
            setContent {
                CompositionLocalProvider(
                    LocalUrlOpener provides UrlOpener { },
                    LocalFileSharer provides FileSharer { _, _, _ ->
                        FileShareResult.Empty
                    }
                ) {
                    LocalUrlOpener.current
                    LocalFileSharer.current
                    readInside = true
                }
            }
        }
        assertTrue(readInside)

        var threw = false
        try {
            runDesktopComposeUiTest(width = 400, height = 300) {
                setContent {
                    LocalUrlOpener.current
                }
            }
        } catch (failure: Throwable) {
            threw = generateSequence(failure) { it.cause }
                .any { it.message?.contains("UrlOpener") == true }
        }
        assertTrue("outside provider must throw", threw)
    }

    // (2) Frame copy cap: portrait 1080x1920 on a 1200x800 stage
    // fits the 450x800 picture box, not full source resolution.
    @Test
    fun `frame buffer caps at stage picture size`() {
        assertEquals(
            450 to 800,
            cappedVideoBufferSize(
                1080, 1920, 1200, 800,
                VideoScaling.FIT, VideoScalePreset.BEST_FIT
            )
        )
        // Landscape 4K on 1920x1080 stage caps to the stage.
        assertEquals(
            1920 to 1080,
            cappedVideoBufferSize(
                3840, 2160, 1920, 1080,
                VideoScaling.FIT, VideoScalePreset.BEST_FIT
            )
        )
        // Small source never upscales.
        assertEquals(
            640 to 360,
            cappedVideoBufferSize(
                640, 360, 1920, 1080,
                VideoScaling.FIT, VideoScalePreset.BEST_FIT
            )
        )
        // Zoom (cover) keeps cover resolution, capped at source.
        assertEquals(
            1080 to 1920,
            cappedVideoBufferSize(
                1080, 1920, 1200, 800,
                VideoScaling.ZOOM, VideoScalePreset.BEST_FIT
            )
        )
        // Fill caps each axis at the stage axis.
        assertEquals(
            1200 to 800,
            cappedVideoBufferSize(
                3840, 2160, 1200, 800,
                VideoScaling.FILL, VideoScalePreset.BEST_FIT
            )
        )
        // Unmeasured stage: long edge capped at 1920.
        assertEquals(
            1080 to 1920,
            cappedVideoBufferSize(
                2160, 3840, 0, 0,
                VideoScaling.FIT, VideoScalePreset.BEST_FIT
            )
        )
    }

    // (3) PiP placement/size maths.
    @Test
    fun `pip opens bottom right of work area and portrait fits`() {
        // Work area 1920x1040 (taskbar excluded), 480x270 window.
        assertEquals(
            1416 to 746,
            pipDefaultPosition(0, 0, 1920, 1040, 480, 270)
        )
        // Saved spot off-screen clamps fully inside.
        assertEquals(
            1440 to 770,
            clampPipToWorkArea(
                5000, 5000, 480, 270, 0, 0, 1920, 1040
            )
        )
        // Portrait 9:16 at default width would be 480x853;
        // height caps at 80% of the work area, aspect kept.
        val (w, h) = pipSizeForWidth(480, 9f / 16f, 1920, 1040)
        assertTrue(h <= (1040 * 0.8f).toInt() + 2)
        assertTrue(w in PlayerSettings.MIN_PIP_WIDTH..480)
        // Landscape default unchanged on a big screen.
        assertEquals(
            480 to 270,
            pipSizeForWidth(480, 16f / 9f, 1920, 1040)
        )
    }

    // (5) Scaling persistence parsing + tray width.
    @Test
    fun `scaling choice parses with safe defaults`() {
        assertEquals(VideoScaling.ZOOM, parseVideoScaling("ZOOM"))
        assertEquals(VideoScaling.FILL, parseVideoScaling("FILL"))
        assertEquals(VideoScaling.FIT, parseVideoScaling(null))
        assertEquals(VideoScaling.FIT, parseVideoScaling("junk"))
        assertEquals(
            VideoScalePreset.FIT_SCREEN,
            parseVideoScalePreset("FIT_SCREEN")
        )
        assertEquals(
            VideoScalePreset.BEST_FIT,
            parseVideoScalePreset(null)
        )
    }

    @Test
    fun `tray follows portrait picture width with floor`() {
        // 9:16 picture on 1200x800 stage: picture 450 wide.
        assertEquals(
            450,
            pictureBoxWidthPx(
                VideoScalePreset.BEST_FIT, 1200, 800, 0,
                1080, 1920, VideoScaling.FIT
            )
        )
        assertEquals(450, trayWidthPx(450, 1200, 440))
        // Very narrow picture: floor wins, never clips rows.
        assertEquals(440, trayWidthPx(200, 1200, 440))
        // Landscape: full stage width, never beyond it.
        assertEquals(1200, trayWidthPx(1200, 1200, 440))
        assertEquals(800, trayWidthPx(1200, 800, 440))
        // No frame yet: full width.
        assertEquals(
            1200,
            pictureBoxWidthPx(
                VideoScalePreset.BEST_FIT, 1200, 800, 0,
                0, 0, VideoScaling.FIT
            )
        )
    }

    // (6) Brightness honesty: label tells truth, value untouched.
    @Test
    fun `brightness apply state from write and readback`() {
        assertEquals(
            BrightnessApplyState.APPLIED,
            resolveBrightnessApplyState(0, true, 0)
        )
        assertEquals(
            BrightnessApplyState.APPLIED,
            resolveBrightnessApplyState(50, true, 51)
        )
        assertEquals(
            BrightnessApplyState.NOT_APPLIED,
            resolveBrightnessApplyState(0, true, 80)
        )
        assertEquals(
            BrightnessApplyState.NOT_APPLIED,
            resolveBrightnessApplyState(0, false, null)
        )
        assertEquals(
            BrightnessApplyState.UNVERIFIED,
            resolveBrightnessApplyState(0, true, null)
        )
        assertEquals(
            "Brightness (not applied)",
            brightnessValueLabel(BrightnessApplyState.NOT_APPLIED)
        )
        assertEquals(
            "Brightness",
            brightnessValueLabel(BrightnessApplyState.APPLIED)
        )
    }
}
