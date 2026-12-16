package com.drdisagree.teledrive.presentation.transfers

import com.drdisagree.teledrive.domain.model.TransferByteTotals
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.model.TransferWidgetStyle
import com.drdisagree.teledrive.presentation.navigation.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Mobile/version-one widget rules (2.1.5): never inside a player,
 * overall percent includes the queue, panel and bubble never show
 * together, hide leaves an edge tab.
 */
class TransferWidgetGateTest {

    @Test
    fun `widget shows on shell routes only, never in preview or transfers`() {
        val shell = listOf(
            Route.Home, Route.Files(), Route.Trash,
            Route.Channels, Route.Settings, Route.SettingsSection("appearance"),
            Route.Collection("FAVORITES"), Route.Search(),
            Route.DuplicateManager(),
            Route.EmptyItems(), Route.Exclusions, Route.Proxy
        )
        for (route in shell) {
            assertTrue(
                "expected visible on $route",
                transferWidgetVisible(route, enabled = true,
                    miniPlayerActive = false, fullscreen = false)
            )
        }
        val never = listOf<Route?>(
            Route.Preview("file"), Route.Transfers, Route.NoteEditor(),
            // Never Gallery either (2.1.5 widget verdict).
            Route.Gallery, Route.GalleryAlbum(null, "Album"),
            Route.Onboarding, null
        )
        for (route in never) {
            assertFalse(
                "expected hidden on $route",
                transferWidgetVisible(route, enabled = true,
                    miniPlayerActive = false, fullscreen = false)
            )
        }
    }

    @Test
    fun `hide always hides, even while a transfer is active`() {
        // 2.1.6 verdict: "hide-transfer-widget doesn't work" —
        // the old lock disabled hide exactly while work ran.
        assertTrue(widgetHideAllowed(1))
        assertTrue(widgetHideAllowed(3))
        assertTrue(widgetHideAllowed(0))
        // Hidden means the edge tab, whatever the style; one
        // tap restores (two-way door).
        assertEquals(
            WidgetFace.EDGE_TAB,
            widgetFace(TransferWidgetStyle.BUBBLE, hidden = true, panelOpen = false)
        )
        assertEquals(
            WidgetFace.EDGE_TAB,
            widgetFace(TransferWidgetStyle.STRIP, hidden = true, panelOpen = true)
        )
    }

    @Test
    fun `stage word shows while preparing and yields to moving bytes`() {
        val preparing = task("a", TransferType.UPLOAD, TransferState.RUNNING, 0, 100)
            .copy(stage = com.drdisagree.teledrive.domain.model.TransferStage.PREPARING)
        assertEquals("Preparing…", transferStageLabel(listOf(preparing)))
        val moving = task("b", TransferType.UPLOAD, TransferState.RUNNING, 50, 100)
            .copy(speedBytesPerSecond = 1_000)
        assertEquals(null, transferStageLabel(listOf(preparing, moving)))
        assertEquals(null, transferStageLabel(listOf(moving)))
    }

    @Test
    fun `mini player, fullscreen and the setting each hide the widget`() {
        assertFalse(
            transferWidgetVisible(Route.Files(), enabled = true,
                miniPlayerActive = true, fullscreen = false)
        )
        assertFalse(
            transferWidgetVisible(Route.Files(), enabled = true,
                miniPlayerActive = false, fullscreen = true)
        )
        assertFalse(
            transferWidgetVisible(Route.Files(), enabled = false,
                miniPlayerActive = false, fullscreen = false)
        )
    }

    private fun task(
        id: String,
        type: TransferType,
        state: TransferState,
        transferred: Long,
        size: Long,
        createdAt: Long = 0
    ) = TransferTask(
        id = id, type = type, fileId = null, displayName = id,
        sizeBytes = size, transferredBytes = transferred, state = state,
        priority = 0, errorMessage = null, speedBytesPerSecond = 0,
        createdAt = createdAt, updatedAt = 0, completedAt = null
    )

    @Test
    fun `moving and preparing counts are said separately`() {
        // "2 running" while one file moved and one sat in
        // Preparing read as a lie (2.1.6 addendum).
        val moving = task("a", TransferType.UPLOAD, TransferState.RUNNING, 50, 100)
        val preparing = task("b", TransferType.UPLOAD, TransferState.RUNNING, 0, 100)
            .copy(stage = com.drdisagree.teledrive.domain.model.TransferStage.PREPARING)
        assertEquals(1, transferMovingCount(listOf(moving, preparing)))
        val summary = transferStripSummary(
            activeTasks = listOf(moving, preparing),
            activeCount = 2,
            pausedCount = 0
        )
        assertEquals(2, summary.runningCount)
        assertEquals(1, summary.movingCount)
        assertEquals(1, summary.preparingCount)
    }

    @Test
    fun `overall percent includes queued bytes from repository totals`() {
        val summary = transferStripSummary(
            activeTasks = listOf(
                task("run", TransferType.DOWNLOAD, TransferState.RUNNING, 50, 100)
            ),
            activeCount = 3,
            pausedCount = 0,
            totals = TransferByteTotals(
                transferredBytes = 50,
                totalBytes = 1_100,
                uploadedBytes = 0,
                downloadedBytes = 50
            )
        )
        assertEquals(50L, summary.transferredBytes)
        assertEquals(1_100L, summary.totalBytes)
        assertEquals(4, summary.percent)
        assertEquals(50L, summary.downloadedBytes)
    }

    @Test
    fun `panel and bubble are never composed together, hide is an edge tab`() {
        assertEquals(
            WidgetFace.BUBBLE,
            widgetFace(TransferWidgetStyle.BUBBLE, hidden = false, panelOpen = false)
        )
        assertEquals(
            WidgetFace.PANEL,
            widgetFace(TransferWidgetStyle.BUBBLE, hidden = false, panelOpen = true)
        )
        assertEquals(
            WidgetFace.EDGE_TAB,
            widgetFace(TransferWidgetStyle.BUBBLE, hidden = true, panelOpen = false)
        )
        assertEquals(
            WidgetFace.STRIP_WITH_PANEL,
            widgetFace(TransferWidgetStyle.STRIP, hidden = false, panelOpen = true)
        )
        assertEquals(
            WidgetFace.EDGE_TAB,
            widgetFace(TransferWidgetStyle.STRIP, hidden = true, panelOpen = true)
        )
    }

    @Test
    fun `panel rows keep a stable created order across active and paused`() {
        val rows = panelRows(
            active = listOf(
                task("b", TransferType.DOWNLOAD, TransferState.RUNNING, 90, 100, createdAt = 2),
                task("a", TransferType.UPLOAD, TransferState.QUEUED, 0, 100, createdAt = 1)
            ),
            paused = listOf(
                task("c", TransferType.DOWNLOAD, TransferState.PAUSED, 10, 100, createdAt = 3),
                task("a", TransferType.UPLOAD, TransferState.PAUSED, 0, 100, createdAt = 1)
            )
        )
        assertEquals(listOf("a", "b", "c"), rows.map { it.id })
    }

    @Test
    fun `idle counts are short lines that fit the bubble`() {
        val summary = transferStripSummary(
            emptyList(), activeCount = 0, pausedCount = 1,
            completedCount = 36, failedCount = 2
        )
        assertEquals(
            listOf("36 done", "2 failed", "1 paused"),
            idleCountLines(summary)
        )
        assertTrue(idleCountLines(summary).all { it.length <= 12 })
    }

    @Test
    fun `drag persists exactly once and cancel restores the start`() {
        val drag = WidgetDragTracker(startX = 100f, startY = 100f)
        assertFalse(drag.move(101f, 101f))
        assertTrue(drag.move(160f, 140f))
        assertTrue(drag.move(200f, 180f))
        assertEquals(WidgetDragOutcome.PERSIST, drag.finish(cancelled = false))
        // A second finish (release + cancel racing) persists nothing more.
        assertEquals(WidgetDragOutcome.NONE, drag.finish(cancelled = false))

        val cancelled = WidgetDragTracker(startX = 100f, startY = 100f)
        cancelled.move(200f, 200f)
        assertEquals(WidgetDragOutcome.RESTORE, cancelled.finish(cancelled = true))

        val tap = WidgetDragTracker(startX = 100f, startY = 100f)
        tap.move(101f, 100f)
        assertEquals(WidgetDragOutcome.TAP, tap.finish(cancelled = false))
    }
}
