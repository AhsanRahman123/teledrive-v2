package com.drdisagree.teledrive.presentation.transfers

import com.drdisagree.teledrive.core.files.FileNameUtils
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.presentation.files.emptyPlaceholderText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice E 2026-12-24: upload honesty. "28 active" was
 * queued+running; overall percent dropped finished files;
 * completed was all-time; idle showed while enqueueing.
 */
class SliceETransferHonestyTest {

    private fun task(state: TransferState, id: String) = TransferTask(
        id = id,
        type = TransferType.UPLOAD,
        fileId = null,
        displayName = "file-$id",
        sizeBytes = 100,
        transferredBytes = 0,
        state = state,
        priority = 0,
        errorMessage = null,
        speedBytesPerSecond = 0,
        createdAt = 0,
        updatedAt = 0,
        stage = null,
        completedAt = null
    )

    @Test
    fun `headline counts running only, waiting named apart`() {
        val summary = transferStripSummary(
            activeTasks = listOf(
                task(TransferState.RUNNING, "1"),
                task(TransferState.RUNNING, "2"),
                task(TransferState.RUNNING, "3"),
                task(TransferState.RUNNING, "4")
            ),
            activeCount = 28,
            pausedCount = 0
        )
        assertEquals("4 running · 24 waiting", transferHeadline(summary))
    }

    @Test
    fun `idle only when nothing running waiting paused or preparing`() {
        val idle = transferStripSummary(emptyList(), 0, 0)
        assertEquals("Transfers idle", transferHeadline(idle))
        assertFalse(idle.visible)

        val preparing = transferStripSummary(
            emptyList(), 0, 0, enqueueingCount = 35
        )
        assertEquals("Preparing 35…", transferHeadline(preparing))
        assertTrue(preparing.visible)

        val paused = transferStripSummary(emptyList(), 0, 2)
        assertEquals("2 paused", transferHeadline(paused))
    }

    @Test
    fun `completed count is this session, never all-time`() {
        val honesty = TransferSessionHonesty()
        // App start idle with 7,005 all-time completed: no count.
        val start = honesty.apply(
            transferStripSummary(emptyList(), 0, 0, completedCount = 7_005)
        )
        assertEquals(0, start.completedCount)
        assertEquals("No active transfers", idleSummaryLine(start))

        // Batch runs; 3 finish during it.
        honesty.apply(
            transferStripSummary(
                listOf(task(TransferState.RUNNING, "1")),
                activeCount = 10, pausedCount = 0,
                completedCount = 7_005
            )
        )
        val mid = honesty.apply(
            transferStripSummary(
                listOf(task(TransferState.RUNNING, "1")),
                activeCount = 7, pausedCount = 0,
                completedCount = 7_008
            )
        )
        assertEquals(3, mid.completedCount)

        // Idle after: the session's 3, not 7,008.
        val after = honesty.apply(
            transferStripSummary(emptyList(), 0, 0, completedCount = 7_008)
        )
        assertEquals(3, after.completedCount)
        assertEquals("3 completed", idleSummaryLine(after))

        // Final-completion emission: the last files finish in
        // the same emission that empties active (e.g. inside a
        // viewer). Their increment must still count.
        val honesty2 = TransferSessionHonesty()
        honesty2.apply(
            transferStripSummary(
                listOf(task(TransferState.RUNNING, "1")),
                activeCount = 2, pausedCount = 0,
                completedCount = 7_005
            )
        )
        val finished = honesty2.apply(
            transferStripSummary(
                emptyList(), 0, 0, completedCount = 7_007
            )
        )
        assertEquals(2, finished.completedCount)
    }

    @Test
    fun `percent never goes backwards inside a session`() {
        val honesty = TransferSessionHonesty()
        fun summary(transferred: Long, total: Long) =
            transferStripSummary(
                listOf(task(TransferState.RUNNING, "1")),
                activeCount = 5, pausedCount = 0,
                totals = com.drdisagree.teledrive.domain.model
                    .TransferByteTotals(
                        transferredBytes = transferred,
                        totalBytes = total
                    )
            )
        assertEquals(50, honesty.apply(summary(500, 1_000)).percent)
        // New work joins mid-batch: raw percent drops, shown holds.
        assertEquals(50, honesty.apply(summary(500, 2_000)).percent)
        assertEquals(75, honesty.apply(summary(1_500, 2_000)).percent)
    }

    @Test
    fun `zero-byte placeholder wording is plain`() {
        val text = emptyPlaceholderText(2)
        assertTrue(text.contains("Kept 2 empty files"))
        assertTrue(text.contains("Telegram cannot store a 0-byte file"))
        assertTrue(emptyPlaceholderText(1).contains("it stays"))
    }

    @Test
    fun `sanitisation is told plainly`() {
        val notice = FileNameUtils.sanitizedNameNotice("11598/5")
        assertTrue(notice!!.contains("11598_5"))
        assertNull(FileNameUtils.sanitizedNameNotice("11598_5"))
        assertNull(FileNameUtils.sanitizedNameNotice("  "))
    }
}
