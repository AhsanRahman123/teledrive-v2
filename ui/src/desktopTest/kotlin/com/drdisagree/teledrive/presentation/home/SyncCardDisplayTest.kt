package com.drdisagree.teledrive.presentation.home

import com.drdisagree.teledrive.core.publish.PublishRunOutcome
import com.drdisagree.teledrive.core.publish.PublishRunState
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncCardDisplayTest {

    private val noBacklog = PendingSync()
    private val backlog = PendingSync(files = 3)

    @Test
    fun `hidden before any run has finished and nothing is pending`() {
        assertEquals(
            SyncCardDisplay.Hidden,
            syncCardDisplay(noBacklog, PublishRunState.Idle, null)
        )
    }

    @Test
    fun `a backlog or an active run shows the active card`() {
        assertEquals(
            SyncCardDisplay.Active,
            syncCardDisplay(backlog, PublishRunState.Idle, null)
        )
        assertEquals(
            SyncCardDisplay.Active,
            syncCardDisplay(noBacklog, PublishRunState.Running(1, 4), null)
        )
        assertEquals(
            SyncCardDisplay.Active,
            syncCardDisplay(noBacklog, PublishRunState.WaitingRetry(null), null)
        )
    }

    @Test
    fun `a completed run at zero backlog rests on all synced`() {
        assertEquals(
            SyncCardDisplay.AllSynced,
            syncCardDisplay(noBacklog, PublishRunState.Idle, PublishRunOutcome.Completed)
        )
    }

    @Test
    fun `failed and stopped outcomes stay visible at zero backlog`() {
        assertEquals(
            SyncCardDisplay.StickyFailed(2, "gone"),
            syncCardDisplay(
                noBacklog,
                PublishRunState.Idle,
                PublishRunOutcome.Failed(2, "gone")
            )
        )
        assertEquals(
            SyncCardDisplay.StickyStopped,
            syncCardDisplay(noBacklog, PublishRunState.Stopped, PublishRunOutcome.Stopped)
        )
    }

    @Test
    fun `last run time is 24 hour HH MM at the given offset`() {
        // 2026-12-10T00:00:00Z is a whole number of days after the epoch
        // only approximately; use a raw instant instead: 13:05 UTC.
        val epochMs = (13 * 60 + 5) * 60_000L
        assertEquals("13:05", formatSyncTimeOfDay(epochMs, 0))
        assertEquals("19:05", formatSyncTimeOfDay(epochMs, 6 * 3_600_000L))
        assertEquals("08:05", formatSyncTimeOfDay(epochMs, -5 * 3_600_000L))
    }
}
