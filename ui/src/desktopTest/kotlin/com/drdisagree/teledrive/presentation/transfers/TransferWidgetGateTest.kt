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
                    miniPlayerActive = false, fullscreen = false,
                    preferencesLoaded = true)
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
                    miniPlayerActive = false, fullscreen = false,
                    preferencesLoaded = true)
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
                miniPlayerActive = true, fullscreen = false,
                preferencesLoaded = true)
        )
        assertFalse(
            transferWidgetVisible(Route.Files(), enabled = true,
                miniPlayerActive = false, fullscreen = true,
                preferencesLoaded = true)
        )
        assertFalse(
            transferWidgetVisible(Route.Files(), enabled = false,
                miniPlayerActive = false, fullscreen = false,
                    preferencesLoaded = true)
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
        val now = 1_000_000L
        val moving = task("a", TransferType.UPLOAD, TransferState.RUNNING, 50, 100)
            .copy(updatedAt = now)
        val preparing = task("b", TransferType.UPLOAD, TransferState.RUNNING, 0, 100)
            .copy(
                stage = com.drdisagree.teledrive.domain.model
                    .TransferStage.PREPARING,
                updatedAt = now
            )
        // Stale unstaged: running, but not moving/active.
        val stale = task("c", TransferType.DOWNLOAD, TransferState.RUNNING, 10, 100)
            .copy(updatedAt = now - 60_000)
        assertEquals(
            1, transferMovingCount(listOf(moving, preparing), now)
        )
        assertEquals(
            1,
            transferMovingCount(listOf(moving, preparing, stale), now)
        )
        val summary = transferStripSummary(
            activeTasks = listOf(moving, preparing, stale),
            activeCount = 3,
            pausedCount = 0,
            nowMs = now
        )
        assertEquals(3, summary.runningCount)
        assertEquals(1, summary.movingCount)
        assertEquals(1, summary.movingUploadingCount)
        assertEquals(0, summary.movingDownloadingCount)
        assertEquals(1, summary.preparingCount)
        assertEquals(1, summary.stalledCount)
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

    // -- 2.1.9: bubble text plan, strip anywhere, hide/show. --

    @Test
    fun `bubble plan caps lines and puts failed first`() {
        val idle = transferStripSummary(
            emptyList(), activeCount = 0, pausedCount = 5,
            completedCount = 1234, failedCount = 67
        )
        val full = bubbleTextPlan(idle, compact = false, "overall", null)
        assertEquals(
            listOf("67 failed", "5 paused", "1234 done"), full.allLines
        )
        val compact = bubbleTextPlan(idle, compact = true, "overall", null)
        assertEquals(listOf("67 failed"), compact.allLines)
        val quiet = bubbleTextPlan(
            transferStripSummary(emptyList(), 0, 0),
            compact = true, overallLabel = "overall", speedLabel = null
        )
        assertEquals(listOf("Idle"), quiet.allLines)
    }

    @Test
    fun `bubble plan active stage percent speed within three lines`() {
        val active = transferStripSummary(
            listOf(task("a", TransferType.UPLOAD, TransferState.RUNNING, 50, 100)),
            activeCount = 1, pausedCount = 0
        ).copy(speedBytesPerSecond = 5_000)
        val plan = bubbleTextPlan(active, false, "overall", "5 KB/s")
        assertEquals(listOf("50%", "overall", "5 KB/s"), plan.allLines)
        assertEquals(
            listOf("50%"),
            bubbleTextPlan(active, true, "overall", "5 KB/s").allLines
        )
        val staged = active.copy(
            transferredBytes = 0, speedBytesPerSecond = 0,
            stageLabel = "Waiting for Telegram…"
        )
        val stagedPlan = bubbleTextPlan(staged, false, "overall", null)
        assertEquals("Waiting for Telegram…", stagedPlan.headline)
        assertTrue(stagedPlan.allLines.size <= 3)
    }

    @Test
    fun `inscribed square is size over root two`() {
        assertEquals(62.225f, bubbleInscribedSquareDp(88f), 0.01f)
        assertEquals(39.598f, bubbleInscribedSquareDp(56f), 0.01f)
    }

    @Test
    fun `strip fraction anywhere along bottom round trips no snap`() {
        val margin = 16f
        val max = 1000f
        for (fraction in listOf(0f, 0.25f, 0.5f, 0.73f, 1f)) {
            val offset = stripOffsetForFraction(fraction, margin, max)
            assertEquals(
                fraction,
                stripFractionForOffset(offset, margin, max), 0.001f
            )
        }
        // Centre stays centre: no snap to a side.
        assertEquals(
            (margin + max) / 2f,
            stripOffsetForFraction(0.5f, margin, max), 0.001f
        )
        // Out-of-range fractions clamp, never leave the window.
        assertEquals(margin, stripOffsetForFraction(-2f, margin, max), 0.001f)
        assertEquals(max, stripOffsetForFraction(3f, margin, max), 0.001f)
    }

    @Test
    fun `strip cold start adopts saved fraction after default emission`() {
        // Guardian F1: preferences start at the default 1f, the
        // saved fraction lands after. Unseeded (-1f) adopts the
        // default, then the saved value replaces it — the strip
        // cold-starts where he left it, not at the right margin.
        var current = -1f
        var previous: Float? = null
        fun emission(incoming: Float) {
            current = stripFractionOnPersistedEmission(
                current, previous, incoming
            )
            previous = incoming.coerceIn(0f, 1f)
        }
        emission(1f)
        assertEquals(1f, current, 0.001f)
        emission(0.3f)
        assertEquals(0.3f, current, 0.001f)
        // Resting where the last emission put it: a settings reset
        // emission moves the idle strip.
        emission(1f)
        assertEquals(1f, current, 0.001f)
        // A drag moves current away; the drag's own persist echo
        // and any late emission never fight the hand.
        current = 0.62f
        emission(0.62f)
        assertEquals(0.62f, current, 0.001f)
        current = 0.2f
        emission(0.62f)
        assertEquals(0.2f, current, 0.001f)
        // Dragged before the saved value ever landed: user wins.
        current = -1f
        previous = null
        emission(1f)
        current = 0.15f
        emission(0.8f)
        assertEquals(0.15f, current, 0.001f)
        // Out-of-range persisted values clamp on adoption.
        assertEquals(
            1f, stripFractionOnPersistedEmission(-1f, null, 3f), 0.001f
        )
        assertEquals(
            0f, stripFractionOnPersistedEmission(1f, 1f, -2f), 0.001f
        )
    }

    @Test
    fun `strip offset clamps fully inside on resize`() {
        // 1200 wide window, 440 strip, 16 margin: max offset 744.
        assertEquals(
            744f, clampStripOffset(900f, 16f, 1200f, 440f), 0.001f
        )
        assertEquals(
            16f, clampStripOffset(-50f, 16f, 1200f, 440f), 0.001f
        )
        assertEquals(
            400f, clampStripOffset(400f, 16f, 1200f, 440f), 0.001f
        )
        // Window narrower than the strip: margin wins, no negative.
        assertEquals(
            16f, clampStripOffset(400f, 16f, 300f, 440f), 0.001f
        )
    }

    @Test
    fun `hide then show restores exact face including open panel`() {
        for (style in TransferWidgetStyle.entries) {
            for (panelOpen in listOf(false, true)) {
                val before = widgetFace(style, hidden = false, panelOpen)
                assertEquals(
                    WidgetFace.EDGE_TAB,
                    widgetFace(style, hidden = true, panelOpen)
                )
                // Panel state is not force-closed on hide, so the
                // one Show tap returns this exact face.
                assertEquals(
                    before, widgetFace(style, hidden = false, panelOpen)
                )
            }
        }
    }

    @Test
    fun `cold start renders no widget until preferences load`() {
        // Guardian F6: default preferences (hidden=false,
        // bottom strip) must never paint a first frame; the
        // widget appears only once the saved hidden/position
        // values are the ones rendering.
        for (route in listOf(Route.Home, Route.Files(), Route.Settings)) {
            assertFalse(
                "no widget before prefs load on $route",
                transferWidgetVisible(
                    route, enabled = true,
                    miniPlayerActive = false, fullscreen = false,
                    preferencesLoaded = false
                )
            )
            assertTrue(
                "widget after prefs load on $route",
                transferWidgetVisible(
                    route, enabled = true,
                    miniPlayerActive = false, fullscreen = false,
                    preferencesLoaded = true
                )
            )
        }
    }
}
