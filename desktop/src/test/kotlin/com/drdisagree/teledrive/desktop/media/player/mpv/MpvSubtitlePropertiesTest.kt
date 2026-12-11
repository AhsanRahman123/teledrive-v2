package com.drdisagree.teledrive.desktop.media.player.mpv

import com.drdisagree.teledrive.desktop.media.player.EDGE_DEPRESSED
import com.drdisagree.teledrive.desktop.media.player.EDGE_NONE
import com.drdisagree.teledrive.desktop.media.player.EDGE_RAISED
import com.drdisagree.teledrive.desktop.media.player.EDGE_SHADOW
import com.drdisagree.teledrive.desktop.media.player.SubtitleAppearance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MpvSubtitlePropertiesTest {

    @Test
    fun `system defaults emit only scale and position`() {
        val properties = SubtitleAppearance().toMpvProperties()
        assertEquals("1.0", properties["sub-scale"])
        assertEquals("88", properties["sub-pos"])
        assertFalse(properties.containsKey("sub-font"))
        assertFalse(properties.containsKey("sub-color"))
    }

    @Test
    fun `bigger text scale maps to bigger sub-scale - direction pinned`() {
        val small = SubtitleAppearance(textScale = 0.5f).toMpvProperties()
        val large = SubtitleAppearance(textScale = 2.0f).toMpvProperties()
        assertEquals("0.5", small["sub-scale"])
        assertEquals("2.0", large["sub-scale"])
    }

    @Test
    fun `position fraction grows downward like sub-pos - direction pinned`() {
        val high = SubtitleAppearance(verticalPosition = 0.2f).toMpvProperties()
        val low = SubtitleAppearance(verticalPosition = 0.9f).toMpvProperties()
        assertEquals("20", high["sub-pos"])
        assertEquals("90", low["sub-pos"])
    }

    @Test
    fun `custom appearance emits font and RRGGBBAA colours`() {
        val appearance = SubtitleAppearance(
            useSystemDefaults = false,
            fontFamily = "Verdana",
            textColor = 0xFFFF0000.toInt(),
            textOpacity = 0.5f,
            backgroundColor = 0xFF000000.toInt(),
            backgroundOpacity = 0.65f,
            edgeType = EDGE_NONE
        )
        val properties = appearance.toMpvProperties()
        assertEquals("Verdana", properties["sub-font"])
        assertEquals("#FF000080", properties["sub-color"])
        assertEquals("#000000A6", properties["sub-back-color"])
        assertEquals("background-box", properties["sub-border-style"])
    }

    @Test
    fun `edge types map to border style and shadow offset`() {
        fun appearance(edge: Int) = SubtitleAppearance(
            useSystemDefaults = false,
            backgroundOpacity = 0f,
            edgeType = edge
        ).toMpvProperties()
        assertEquals("none", appearance(EDGE_NONE)["sub-border-style"])
        assertEquals("0", appearance(EDGE_NONE)["sub-border-size"])
        assertEquals("outline-and-shadow", appearance(EDGE_SHADOW)["sub-border-style"])
        assertEquals("2", appearance(EDGE_SHADOW)["sub-shadow-offset"])
        // Raised/depressed have no libmpv equivalent; they are shown as
        // outline-and-shadow rather than dropped.
        assertEquals("outline-and-shadow", appearance(EDGE_RAISED)["sub-border-style"])
        assertEquals("outline-and-shadow", appearance(EDGE_DEPRESSED)["sub-border-style"])
    }

    @Test
    fun `window colour takes precedence over background box`() {
        val appearance = SubtitleAppearance(
            useSystemDefaults = false,
            backgroundColor = 0xFF000000.toInt(),
            backgroundOpacity = 0.65f,
            windowColor = 0xFF0000FF.toInt(),
            windowOpacity = 0.5f,
            edgeType = EDGE_NONE
        )
        val properties = appearance.toMpvProperties()
        assertEquals("#0000FF80", properties["sub-back-color"])
        assertEquals("background-box", properties["sub-border-style"])
        // Window invisible: the per-line background stands.
        val noWindow = appearance.copy(windowOpacity = 0f).toMpvProperties()
        assertEquals("#000000A6", noWindow["sub-back-color"])
    }

    @Test
    fun `mpv colour conversion keeps channels and applies opacity as alpha`() {
        assertEquals("#FFFFFF00", mpvColor(0xFFFFFFFF.toInt(), 0f))
        assertEquals("#000000FF", mpvColor(0xFF000000.toInt(), 1f))
        assertEquals("#336699FF", mpvColor(0xFF336699.toInt(), 1f))
    }
}
