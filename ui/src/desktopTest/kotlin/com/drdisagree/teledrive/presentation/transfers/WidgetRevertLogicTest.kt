package com.drdisagree.teledrive.presentation.transfers

import com.drdisagree.teledrive.domain.model.TransferWidgetStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.18 widget revert decisions: no snap anywhere, tap opens
 * Transfers directly, tick only when truly done, waiting said
 * once, top chrome never covered.
 */
class WidgetRevertLogicTest {

    private fun summary(
        active: Int = 0,
        running: Int = 0,
        paused: Int = 0,
        completed: Int = 0,
        failed: Int = 0,
        enqueueing: Int = 0
    ) = TransferStripSummary(
        activeCount = active,
        pausedCount = paused,
        runningCount = running,
        uploadingCount = running,
        downloadingCount = 0,
        transferredBytes = 0,
        totalBytes = 0,
        completedCount = completed,
        failedCount = failed,
        enqueueingCount = enqueueing
    )

    @Test
    fun `drag release rests exactly where dropped, no snap`() {
        // Mid-screen drop stays mid-screen (old snap jumped to an
        // edge); near-edge drop does not get pulled onto the edge.
        assertEquals(
            400f to 320f,
            freeWidgetSettleOffset(
                400f, 320f, 200f, 60f, 1000f, 700f,
                margin = 12f, topMargin = 68f
            )
        )
        assertEquals(
            30f to 90f,
            freeWidgetSettleOffset(
                30f, 90f, 200f, 60f, 1000f, 700f,
                margin = 12f, topMargin = 68f
            )
        )
    }

    @Test
    fun `drag release clamps to bounds and below top chrome`() {
        // Past every bound: clamped inside, top stops below the
        // title zone instead of covering it.
        assertEquals(
            12f to 68f,
            freeWidgetSettleOffset(
                -500f, -500f, 200f, 60f, 1000f, 700f,
                margin = 12f, topMargin = 68f
            )
        )
        assertEquals(
            788f to 628f,
            freeWidgetSettleOffset(
                5000f, 5000f, 200f, 60f, 1000f, 700f,
                margin = 12f, topMargin = 68f
            )
        )
        // Island migration anchor (centreY 0) lands below chrome.
        assertEquals(
            68f,
            widgetOffsetForCentre(
                0f, 700f, 88f, margin = 12f, topMargin = 68f
            ),
            0.001f
        )
    }

    @Test
    fun `tap on either face opens Transfers, Show restores`() {
        assertEquals(
            WidgetTapAction.OPEN_TRANSFERS,
            widgetTapAction(WidgetFace.BUBBLE)
        )
        assertEquals(
            WidgetTapAction.OPEN_TRANSFERS,
            widgetTapAction(WidgetFace.STRIP)
        )
        assertEquals(
            WidgetTapAction.RESTORE,
            widgetTapAction(WidgetFace.EDGE_TAB)
        )
        // No panel face exists any more.
        assertEquals(
            setOf(
                WidgetFace.BUBBLE, WidgetFace.STRIP, WidgetFace.EDGE_TAB
            ),
            WidgetFace.entries.toSet()
        )
        assertEquals(
            WidgetFace.BUBBLE,
            widgetFace(TransferWidgetStyle.BUBBLE, hidden = false)
        )
        assertEquals(
            WidgetFace.STRIP,
            widgetFace(TransferWidgetStyle.STRIP, hidden = false)
        )
        assertEquals(
            WidgetFace.EDGE_TAB,
            widgetFace(TransferWidgetStyle.STRIP, hidden = true)
        )
    }

    @Test
    fun `tick only when done with nothing unfinished`() {
        assertTrue(bubbleShowsTick(summary(completed = 3)))
        assertFalse(bubbleShowsTick(summary()))
        assertFalse(
            bubbleShowsTick(summary(active = 1, running = 1, completed = 3))
        )
        assertFalse(bubbleShowsTick(summary(paused = 1, completed = 3)))
        assertFalse(bubbleShowsTick(summary(failed = 1, completed = 3)))
        assertFalse(
            bubbleShowsTick(summary(enqueueing = 2, completed = 3))
        )
    }

    @Test
    fun `waiting is said once in strip lines`() {
        val busy = summary(active = 28, running = 4)
        val lines = stripCountLines(busy)
        val waitingMentions = lines.count { it.contains("waiting") }
        assertEquals(1, waitingMentions)
        assertTrue(lines.first().contains("4 running"))
        assertTrue(lines.first().contains("24 waiting"))
    }

    @Test
    fun `show tab count includes enqueueing`() {
        assertEquals(
            9, showTabCount(summary(active = 4, paused = 2, enqueueing = 3))
        )
        assertEquals(0, showTabCount(summary(completed = 5)))
    }
}
