package com.drdisagree.teledrive.presentation.transfers

import com.drdisagree.teledrive.domain.model.TransferWidgetKind
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.model.decodeEnabledWidgets
import com.drdisagree.teledrive.domain.model.TransferWidgetStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.1.18 slice D: off by default, quiet idle, corner hide,
 *  arbitration stays in zone (Island stray). */
class Widget2118Test {

    @Test
    fun offByDefaultOptInOnly() {
        val prefs = UserPreferences()
        assertFalse(prefs.showTransferWidget)
        assertTrue(
            decodeEnabledWidgets(
                prefs.transferWidgetsEnabled,
                TransferWidgetStyle.STRIP
            ).isEmpty()
        )
        assertTrue(
            decodeEnabledWidgets("", TransferWidgetStyle.BUBBLE).isEmpty()
        )
    }

    @Test
    fun idleIsQuietMinimal() {
        assertTrue(
            widgetFaceWidthDp(
                TransferWidgetKind.ISLAND,
                WidgetForm.IDLE_MINIMAL, 1920f
            ) <= 80f
        )
        assertTrue(
            widgetFaceWidthDp(
                TransferWidgetKind.CLEAN_CARD,
                WidgetForm.IDLE_MINIMAL, 1920f
            ) <= 180f
        )
        assertTrue(
            widgetFaceWidthDp(
                TransferWidgetKind.CAPSULE,
                WidgetForm.IDLE_MINIMAL, 1920f
            ) <= 164f
        )
    }

    @Test
    fun hiddenTabTucksIntoNearestCorner() {
        val safe = WidgetRectDp(0f, 56f, 1920f, 1080f)
        val br = hiddenCornerRect(0.9f, 0.9f, 204f, 52f, safe)
        assertEquals(1920f - 12f, br.right, 0.01f)
        assertEquals(1080f - 12f, br.bottom, 0.01f)
        val tl = hiddenCornerRect(0.1f, 0.1f, 204f, 52f, safe)
        assertEquals(12f, tl.left, 0.01f)
        assertEquals(56f + 12f, tl.top, 0.01f)
    }

    @Test
    fun arbitrationNeverMovesIslandOutOfTopZone() {
        val safe = WidgetRectDp(0f, 56f, 1920f, 1080f)
        val island = WidgetRectDp(900f, 68f, 1200f, 144f)
        val blocker = WidgetRectDp(880f, 60f, 1220f, 160f)
        val placed = arbitrateWidgetRects(
            requested = mapOf(TransferWidgetKind.ISLAND to island),
            safe = safe,
            obstacles = listOf(blocker),
            priority = listOf(TransferWidgetKind.ISLAND)
        ).getValue(TransferWidgetKind.ISLAND)
        assertTrue(
            "island strayed to top=${placed.top}",
            placed.top <= safe.top + WIDGET_MARGIN_DP + 1f
        )
        assertFalse(placed.intersects(blocker, WIDGET_GAP_DP))
    }

    @Test
    fun panelRowsNeverOverlapByConstruction() {
        // Panel width capped with side margins at 1920 and 360.
        assertEquals(480f, widgetPanelWidthDp(1920f), 0.01f)
        assertTrue(widgetPanelWidthDp(360f) <= 328f)
    }
}
