package com.drdisagree.teledrive.desktop.window

import com.drdisagree.teledrive.domain.model.WindowMaterial
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Mica/Acrylic (2.1.2: "none of them work... just there for
 * show"): the DWM backdrop values and the undecorated-window
 * resize math behind the real whole-window material mode.
 */
class WindowMaterialTest {

    @Test
    fun `backdrop values match DWMSBT`() {
        assertEquals(1, dwmBackdropValue(WindowMaterial.NONE))
        assertEquals(2, dwmBackdropValue(WindowMaterial.MICA))
        assertEquals(3, dwmBackdropValue(WindowMaterial.ACRYLIC))
    }

    @Test
    fun `right and bottom drags grow the window in place`() {
        val start = WindowRectDp(100f, 100f, 800f, 600f)
        assertEquals(
            WindowRectDp(100f, 100f, 900f, 600f),
            resizedWindowRect(start, WindowResizeEdge.RIGHT, 100f, 0f, 480f, 600f)
        )
        assertEquals(
            WindowRectDp(100f, 100f, 800f, 700f),
            resizedWindowRect(start, WindowResizeEdge.BOTTOM, 0f, 100f, 480f, 600f)
        )
    }

    @Test
    fun `left and top drags move the origin, opposite edge stays`() {
        val start = WindowRectDp(100f, 100f, 800f, 600f)
        assertEquals(
            WindowRectDp(50f, 100f, 850f, 600f),
            resizedWindowRect(start, WindowResizeEdge.LEFT, -50f, 0f, 480f, 600f)
        )
        assertEquals(
            WindowRectDp(100f, 60f, 800f, 640f),
            resizedWindowRect(start, WindowResizeEdge.TOP, 0f, -40f, 480f, 600f)
        )
        assertEquals(
            WindowRectDp(50f, 60f, 850f, 640f),
            resizedWindowRect(start, WindowResizeEdge.TOP_LEFT, -50f, -40f, 480f, 600f)
        )
    }

    @Test
    fun `minimum size stops both size and origin`() {
        val start = WindowRectDp(100f, 100f, 800f, 600f)
        // Dragging the left edge far right: width floors at the
        // minimum and the origin stops with it.
        assertEquals(
            WindowRectDp(420f, 100f, 480f, 600f),
            resizedWindowRect(start, WindowResizeEdge.LEFT, 500f, 0f, 480f, 600f)
        )
        assertEquals(
            WindowRectDp(100f, 100f, 480f, 600f),
            resizedWindowRect(start, WindowResizeEdge.RIGHT, -500f, 0f, 480f, 600f)
        )
    }
}
