package com.drdisagree.teledrive.presentation.transfers

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 2.1.20 phone-faces spec: PC widget faces match the phone's
 * old pair (vc260 known-good / vc264 restored), adapted only
 * for mouse and window bounds. These pin the phone geometry
 * and label logic so the PC-old filled-card faces cannot
 * return. Written red-first against 2.1.19.
 */
class WidgetPhoneFaceTest {

    private fun summary(
        active: Int = 0,
        running: Int = 0,
        paused: Int = 0,
        completed: Int = 0,
        failed: Int = 0,
        enqueueing: Int = 0,
        uploading: Int = 0,
        downloading: Int = 0,
        transferred: Long = 0,
        total: Long = 0,
        stage: String? = null
    ) = TransferStripSummary(
        activeCount = active,
        pausedCount = paused,
        runningCount = running,
        uploadingCount = uploading,
        downloadingCount = downloading,
        transferredBytes = transferred,
        totalBytes = total,
        completedCount = completed,
        failedCount = failed,
        stageLabel = stage,
        enqueueingCount = enqueueing
    )

    @Test
    fun `phone geometry constants`() {
        assertEquals(64f, PhoneWidgetFace.BUBBLE_SIZE_DP, 0f)
        assertEquals(3f, PhoneWidgetFace.RING_INSET_DP, 0f)
        assertEquals(4f, PhoneWidgetFace.RING_STROKE_DP, 0f)
        assertEquals(20f, PhoneWidgetFace.BADGE_HEIGHT_DP, 0f)
        assertEquals(2f, PhoneWidgetFace.BADGE_BORDER_DP, 0f)
        assertEquals(10f, PhoneWidgetFace.BADGE_OVERHANG_DP, 0f)
        assertEquals(26f, PhoneWidgetFace.TICK_SIZE_DP, 0f)
        assertEquals(36f, PhoneWidgetFace.STRIP_HEIGHT_DP, 0f)
        assertEquals(560f, PhoneWidgetFace.STRIP_MAX_WIDTH_DP, 0f)
        assertEquals(68f, PhoneWidgetFace.SHOW_WIDTH_DP, 0f)
        assertEquals(36f, PhoneWidgetFace.SHOW_HEIGHT_DP, 0f)
    }

    @Test
    fun `strip width is phone width capped by window`() {
        // Phone: min(560, window - margins). PC margin 12dp.
        assertEquals(560f, phoneStripWidthDp(1920f), 0f)
        assertEquals(560f, phoneStripWidthDp(1100f), 0f)
        assertEquals(456f, phoneStripWidthDp(480f), 0f)
        assertEquals(336f, phoneStripWidthDp(360f), 0f)
        assertEquals(0f, phoneStripWidthDp(20f), 0f)
    }

    @Test
    fun `bubble face decision matches phone`() {
        assertEquals(
            PhoneBubbleFace.TICK, phoneBubbleFace(summary())
        )
        assertEquals(
            PhoneBubbleFace.TICK,
            phoneBubbleFace(summary(completed = 3))
        )
        assertEquals(
            PhoneBubbleFace.COUNTS,
            phoneBubbleFace(summary(active = 3, running = 2))
        )
        assertEquals(
            PhoneBubbleFace.COUNTS,
            phoneBubbleFace(summary(active = 5, running = 0))
        )
        assertEquals(
            PhoneBubbleFace.PAUSED,
            phoneBubbleFace(summary(paused = 2))
        )
        assertEquals(
            PhoneBubbleFace.FAILED,
            phoneBubbleFace(summary(failed = 1, completed = 2))
        )
        // Live work outranks paused/failed, like the phone.
        assertEquals(
            PhoneBubbleFace.COUNTS,
            phoneBubbleFace(
                summary(active = 1, running = 1, paused = 2, failed = 1)
            )
        )
        assertEquals(
            PhoneBubbleFace.COUNTS,
            phoneBubbleFace(summary(enqueueing = 4))
        )
    }

    @Test
    fun `strip headline matches phone wording`() {
        assertEquals(
            "No active transfers", phoneStripHeadline(summary())
        )
        assertEquals(
            "6 running · 494 waiting",
            phoneStripHeadline(summary(active = 500, running = 6))
        )
        assertEquals(
            "2 running · 1 waiting · 3 paused · 1 failed",
            phoneStripHeadline(
                summary(active = 3, running = 2, paused = 3, failed = 1)
            )
        )
        assertEquals(
            "Preparing… · 2 running · 1 waiting",
            phoneStripHeadline(
                summary(
                    active = 3, running = 2, stage = "Preparing…"
                )
            )
        )
        assertEquals(
            "2 paused", phoneStripHeadline(summary(paused = 2))
        )
    }

    @Test
    fun `badge and done total are honest pc counts`() {
        assertEquals(0, phoneBadgeCount(summary()))
        assertEquals(
            500, phoneBadgeCount(summary(active = 500, running = 6))
        )
        assertEquals(
            null, phoneDoneTotal(summary())
        )
        assertEquals(
            62 to 88,
            phoneDoneTotal(
                summary(active = 26, running = 6, completed = 62)
            )
        )
        assertEquals(
            0 to 3,
            phoneDoneTotal(summary(active = 3, running = 2))
        )
    }

    @Test
    fun `bubble count lines match phone form`() {
        // One direction: "done of total" + "left - percent".
        val up = phoneBubbleCountLines(
            summary(
                active = 26, running = 6, completed = 62,
                uploading = 6, transferred = 700, total = 1000
            )
        )
        assertEquals(listOf("62 of 88", "26 left - 70%"), up)
        // Percent once, never backwards past 99 while active.
        val nearDone = phoneBubbleCountLines(
            summary(
                active = 1, running = 1, completed = 9,
                uploading = 1, transferred = 1000, total = 1000
            )
        )
        assertEquals(listOf("9 of 10", "1 left - 99%"), nearDone)
    }
}
