package com.drdisagree.teledrive.presentation.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Slice A 2026-12-24: one tile band, dialog caps, thumbnail budget. */
class ShellGeometryTest {

    @Test
    fun `adaptive grid fills pane and keeps phone choice`() {
        // Order 8: Adaptive min 200 at 1920 -> 9 cols (~202dp
        // tiles, no empty right); min 160 at 1100 -> 6 cols.
        assertEquals(9, galleryColumns(3, 1920))
        assertEquals(6, galleryColumns(3, 1100))
        // Compact pane: chosen count wins, phone does not move.
        assertEquals(3, galleryColumns(3, 400))
        assertEquals(2, galleryColumns(2, 400))
        assertEquals(6, galleryColumns(6, 400, defaultGridSize = 6))
        // Zoom steps move the min tile both ways (no dead zoom).
        assertEquals(6, galleryColumns(2, 1920))
        assertEquals(17, galleryColumns(12, 1920))
        // Unknown width falls back to the chosen count.
        assertEquals(3, galleryColumns(3, 0))
    }

    @Test
    fun `dialog list cap is a clamped window fraction`() {
        // Hug to 90% of window minus pinned chrome (Q3).
        assertEquals(200.dp, dialogListMaxHeightFor(300.dp))
        assertEquals(580.dp, dialogListMaxHeightFor(800.dp))
        assertEquals(880.dp, dialogListMaxHeightFor(2000.dp))
        assertEquals(720.dp, dialogMaxHeightFor(800.dp))
    }

    @Test
    fun `thumbnail retry budget survives re-entry and expires`() {
        val id = "budget-test-file"
        ThumbnailRetryBudget.clear(id)
        val t0 = 1_000_000L
        repeat(ThumbnailRetryBudget.MAX_ATTEMPTS) { i ->
            assertEquals(i + 1, ThumbnailRetryBudget.recordAttempt(id, t0 + i))
        }
        assertFalse(ThumbnailRetryBudget.canRetry(id, t0 + 100))
        // Window expiry resets the budget.
        assertTrue(
            ThumbnailRetryBudget.canRetry(
                id, t0 + ThumbnailRetryBudget.WINDOW_MS + 1
            )
        )
        ThumbnailRetryBudget.clear(id)
        assertEquals(0, ThumbnailRetryBudget.attemptsFor(id, t0))
    }

    @Test
    fun `thumbnail backoff doubles and caps`() {
        val id = "backoff-test-file"
        ThumbnailRetryBudget.clear(id)
        val t0 = 2_000_000L
        assertEquals(2_500L, ThumbnailRetryBudget.backoffMs(id, t0))
        ThumbnailRetryBudget.recordAttempt(id, t0)
        assertEquals(5_000L, ThumbnailRetryBudget.backoffMs(id, t0))
        repeat(10) { ThumbnailRetryBudget.recordAttempt(id, t0) }
        assertEquals(30_000L, ThumbnailRetryBudget.backoffMs(id, t0))
        ThumbnailRetryBudget.clear(id)
    }
}
