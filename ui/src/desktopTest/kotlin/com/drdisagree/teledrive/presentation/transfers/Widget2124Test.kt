package com.drdisagree.teledrive.presentation.transfers

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.24 widget stability (vc269: ghost, flicker, misbehave;
 * bring back the stable bubble+strip): no shadow trail while
 * dragging any face, no first-frame wrong-place paint for the
 * strip, no repaint for an unchanged summary tick. Failing
 * checks written before the fix.
 */
class Widget2124Test {

    private fun stripSource(): String {
        val roots = listOf(
            File("src/jvmCommonMain/kotlin"),
            File("ui/src/jvmCommonMain/kotlin")
        )
        val dir = roots.firstOrNull { it.isDirectory }
            ?: error("sources not found")
        return File(
            dir,
            "com/drdisagree/teledrive/presentation/transfers/" +
                "TransferStrip.kt"
        ).readText()
    }

    @Test
    fun `no face keeps its shadow while dragging`() {
        // Bubble and Show pill already dropped the shadow while
        // dragging (ghost/trail source); the strip kept 8dp.
        assertEquals(0f, widgetShadowElevationDp(true, 8f), 0.001f)
        assertEquals(0f, widgetShadowElevationDp(true, 6f), 0.001f)
        assertEquals(8f, widgetShadowElevationDp(false, 8f), 0.001f)
        assertEquals(6f, widgetShadowElevationDp(false, 6f), 0.001f)
        val source = stripSource()
        assertFalse(
            "strip must not hard-code shadow while dragging",
            source.contains("shadowElevation = 8.dp")
        )
    }

    @Test
    fun `strip first frame size is seeded exact never zero`() {
        // Width is deterministic (phoneStripWidthDp) and height
        // is the fixed 36dp face: the first frame must already
        // sit at the anchor, not paint at a 0-size offset and
        // jump when onSizeChanged lands.
        val (widthPx, heightPx) = stripSeedSizePx(
            containerWidthPx = 1100f, density = 1f
        )
        assertEquals(560f, widthPx, 0.001f)
        assertEquals(36f, heightPx, 0.001f)
        val (smallWidthPx, smallHeightPx) = stripSeedSizePx(
            containerWidthPx = 480f, density = 2f
        )
        assertEquals((480f - 48f), smallWidthPx, 0.001f)
        assertEquals(72f, smallHeightPx, 0.001f)
        val source = stripSource()
        assertTrue(source.contains("stripSeedSizePx"))
    }

    @Test
    fun `unchanged summary tick does not repaint the widget`() {
        val session = TransferWidgetSessionState()
        val data = TransferWidgetData(
            TransferStripSummary(0, 0, 0, 0, 0, 0, 0),
            emptyList()
        )
        assertTrue(session.observe(data))
        // The 1 s clock tick re-emits an equal summary while
        // idle: observing it again must be a no-op, so the
        // faces never recompose/repaint on a timer alone.
        assertFalse(session.observe(data.copy()))
        val changed = data.copy(
            summary = data.summary.copy(activeCount = 1)
        )
        assertTrue(session.observe(changed))
    }

    @Test
    fun `island transfer indicator percent tick idle`() {
        val running = TransferStripSummary(
            activeCount = 3, pausedCount = 0, runningCount = 2,
            uploadingCount = 2, downloadingCount = 0,
            transferredBytes = 420, totalBytes = 1000
        )
        assertEquals("42%", islandTransferIndicator(running))
        val done = TransferStripSummary(
            activeCount = 0, pausedCount = 0, runningCount = 0,
            uploadingCount = 0, downloadingCount = 0,
            transferredBytes = 1000, totalBytes = 1000,
            completedCount = 5
        )
        assertEquals("Done", islandTransferIndicator(done))
        val idle = TransferStripSummary(0, 0, 0, 0, 0, 0, 0)
        assertEquals("", islandTransferIndicator(idle))
    }
}
