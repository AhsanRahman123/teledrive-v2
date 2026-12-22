package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.ui.comFileDialogPlan
import com.drdisagree.teledrive.desktop.ui.normalizeDialogExtensions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** B4 pure logic (2.1.12): quantizer, dialog plan, PiP maths. */
class B4PlayerUiTest {

    @Test
    fun `volume quantizer emits only on rounded change`() {
        val range = 0f..150f
        assertEquals(80, quantizeSliderEmission(80.4f, null, range))
        assertNull(quantizeSliderEmission(80.49f, 80, range))
        assertEquals(81, quantizeSliderEmission(80.6f, 80, range))
        assertEquals(150, quantizeSliderEmission(999f, 80, range))
        assertEquals(0, quantizeSliderEmission(-5f, 80, range))
        // Local drag wins over parent echo while dragging.
        assertEquals(83.5f, sliderDisplayValue(83.5f, 80f), 0.001f)
        assertEquals(80f, sliderDisplayValue(null, 80f), 0.001f)
    }

    @Test
    fun `com dialog plan - multi, save, extensions`() {
        val open = comFileDialogPlan(
            multiSelect = true, save = false,
            extensions = setOf(".MP3", "*.flac", "mp3", "bad ext!")
        )
        assertEquals("*.flac;*.mp3", open.filterSpec)
        assertEquals("flac", open.defaultExtension)
        assertTrue(open.options and 0x200 != 0) // ALLOWMULTISELECT
        assertTrue(open.options and 0x1000 != 0) // FILEMUSTEXIST

        val save = comFileDialogPlan(
            multiSelect = true, save = true,
            extensions = setOf("lrc")
        )
        assertTrue(save.options and 0x2 != 0) // OVERWRITEPROMPT
        assertTrue(save.options and 0x200 == 0) // never multi save

        val any = comFileDialogPlan(false, false, emptySet())
        assertNull(any.filterSpec)
        assertNull(any.defaultExtension)
        assertEquals(
            listOf("flac", "mp3"),
            normalizeDialogExtensions(setOf(".MP3", "*.flac"))
        )
    }

    @Test
    fun `pip clamp, aspect and resize`() {
        assertEquals(
            0 to 630,
            clampPipPosition(-50, 9999, 480, 270, 1920, 900)
        )
        assertEquals(
            1440 to 0,
            clampPipPosition(9999, -5, 480, 270, 1920, 900)
        )
        assertEquals(270, pipHeightForWidth(480, 16f / 9f))
        assertEquals(
            PlayerSettings.MIN_PIP_WIDTH,
            pipResizeWidth(300, -999)
        )
        assertEquals(
            PlayerSettings.MAX_PIP_WIDTH,
            pipResizeWidth(300, 9999)
        )
    }
}
