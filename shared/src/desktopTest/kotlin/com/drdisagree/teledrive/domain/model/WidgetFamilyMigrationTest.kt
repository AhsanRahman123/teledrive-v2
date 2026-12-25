package com.drdisagree.teledrive.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.18 widget revert: Clean Card / Capsule / Pranto Island
 * choices migrate back onto the old strip/bubble pair. Same
 * vectors as the Android round.
 */
class WidgetFamilyMigrationTest {

    private fun legacy(
        show: Boolean = true,
        style: TransferWidgetStyle = TransferWidgetStyle.STRIP,
        color: Int = 2,
        custom: Int = 0,
        hidden: Boolean = false,
        anchor: String = "0.5,1.0"
    ) = LegacyWidgetPrefs(show, style, color, custom, hidden, anchor)

    @Test
    fun `blank family leaves legacy unchanged`() {
        val before = legacy(
            style = TransferWidgetStyle.BUBBLE, hidden = true
        )
        assertEquals(
            before,
            migrateWidgetFamilyToLegacy(before, "", "", "")
        )
    }

    @Test
    fun `NONE turns master off, unhides, keeps style and colour`() {
        val result = migrateWidgetFamilyToLegacy(
            legacy(hidden = true), "NONE", "", ""
        )
        assertFalse(result.show)
        assertFalse(result.hidden)
        assertEquals(TransferWidgetStyle.STRIP, result.style)
        assertEquals(2, result.colorIndex)
        assertEquals("0.5,1.0", result.anchorPosition)
    }

    @Test
    fun `capsule becomes bubble anchored to nearer side`() {
        val result = migrateWidgetFamilyToLegacy(
            legacy(),
            enabled = "CLEAN_CARD,CAPSULE,ISLAND",
            colours = "",
            placements = "CAPSULE=0.9,0.72,0;ISLAND=0.5,0.05,0;" +
                "CLEAN_CARD=0.82,0.92,0"
        )
        assertTrue(result.show)
        assertEquals(TransferWidgetStyle.BUBBLE, result.style)
        assertEquals("1.0,0.72", result.anchorPosition)
        assertFalse(result.hidden)
    }

    @Test
    fun `capsule on left half anchors left`() {
        val result = migrateWidgetFamilyToLegacy(
            legacy(), "CAPSULE", "", "CAPSULE=0.2,0.4,0"
        )
        assertEquals("0.0,0.4", result.anchorPosition)
    }

    @Test
    fun `visible island beats hidden capsule`() {
        val result = migrateWidgetFamilyToLegacy(
            legacy(),
            enabled = "CAPSULE,ISLAND",
            colours = "",
            placements = "CAPSULE=0.9,0.72,1;ISLAND=0.3,0.05,0"
        )
        assertEquals(TransferWidgetStyle.BUBBLE, result.style)
        // Island centreX kept, top anchor (UI clamps below title).
        assertEquals("0.3,0.0", result.anchorPosition)
        assertFalse(result.hidden)
    }

    @Test
    fun `clean card becomes strip at bottom`() {
        val result = migrateWidgetFamilyToLegacy(
            legacy(style = TransferWidgetStyle.BUBBLE),
            "CLEAN_CARD", "", "CLEAN_CARD=0.82,0.92,0"
        )
        assertEquals(TransferWidgetStyle.STRIP, result.style)
        assertEquals("0.82,1.0", result.anchorPosition)
    }

    @Test
    fun `hidden only when every enabled widget is hidden`() {
        val allHidden = migrateWidgetFamilyToLegacy(
            legacy(),
            enabled = "CAPSULE,ISLAND",
            colours = "",
            placements = "CAPSULE=0.9,0.72,1;ISLAND=0.5,0.05,1"
        )
        assertTrue(allHidden.hidden)
        // Precedence still picks Capsule among the hidden.
        assertEquals("1.0,0.72", allHidden.anchorPosition)

        val oneVisible = migrateWidgetFamilyToLegacy(
            legacy(),
            enabled = "CLEAN_CARD,ISLAND",
            colours = "",
            placements = "CLEAN_CARD=0.82,0.92,1;ISLAND=0.5,0.05,0"
        )
        assertFalse(oneVisible.hidden)
    }

    @Test
    fun `no placement for chosen kind keeps legacy anchor`() {
        val result = migrateWidgetFamilyToLegacy(
            legacy(anchor = "0.25,0.75"), "ISLAND", "", ""
        )
        assertEquals(TransferWidgetStyle.BUBBLE, result.style)
        assertEquals("0.25,0.75", result.anchorPosition)
    }

    @Test
    fun `chosen colour becomes custom argb, fade and tone dropped`() {
        // Capsule preset 4 = Green 0xFF16A34A, with a fade + tone
        // that the old pair cannot carry.
        val preset = migrateWidgetFamilyToLegacy(
            legacy(), "CAPSULE",
            colours = "CAPSULE=4,0,${0xFFDB2777.toInt()},DARK",
            placements = ""
        )
        assertEquals(-1, preset.colorIndex)
        assertEquals(0xFF16A34A.toInt(), preset.customColorArgb)

        val own = migrateWidgetFamilyToLegacy(
            legacy(), "ISLAND",
            colours = "ISLAND=-1,${0xFF123456.toInt()},0,LIGHT",
            placements = ""
        )
        assertEquals(-1, own.colorIndex)
        assertEquals(0xFF123456.toInt(), own.customColorArgb)
    }

    @Test
    fun `no colour entry keeps legacy colour`() {
        val result = migrateWidgetFamilyToLegacy(
            legacy(color = 5, custom = 123), "CAPSULE",
            colours = "ISLAND=0,0,0,AUTO", placements = ""
        )
        assertEquals(5, result.colorIndex)
        assertEquals(123, result.customColorArgb)
    }

    @Test
    fun `master off stays off when a family kind was enabled`() {
        val result = migrateWidgetFamilyToLegacy(
            legacy(show = false), "CAPSULE", "", ""
        )
        assertFalse(result.show)
        assertEquals(TransferWidgetStyle.BUBBLE, result.style)
    }

    @Test
    fun `junk enabled names are ignored, all junk is blank`() {
        val before = legacy()
        assertEquals(
            before,
            migrateWidgetFamilyToLegacy(before, "JUNK,NOPE", "", "")
        )
    }

    @Test
    fun `colour chosen before enabled was written still migrates`() {
        // Settings could write a colour while enabled stayed blank
        // (legacy strip = Clean Card). That pick must survive.
        val result = migrateWidgetFamilyToLegacy(
            legacy(), "",
            colours = "CLEAN_CARD=7,0,0,AUTO", placements = ""
        )
        assertEquals(TransferWidgetStyle.STRIP, result.style)
        assertEquals(-1, result.colorIndex)
        assertEquals(0xFF2563EB.toInt(), result.customColorArgb)
    }

    @Test
    fun `preferences migration clears family strings and is idempotent`() {
        val prefs = UserPreferences(
            showTransferWidget = true,
            transferWidgetStyle = TransferWidgetStyle.STRIP,
            transferWidgetsEnabled = "ISLAND",
            transferWidgetColours = "ISLAND=0,0,0,AUTO",
            transferWidgetPlacements = "ISLAND=0.5,0.05,0"
        )
        val migrated = prefs.withWidgetFamilyMigrated()
        assertEquals(TransferWidgetStyle.BUBBLE, migrated.transferWidgetStyle)
        assertEquals("0.5,0.0", migrated.transferStripPosition)
        assertEquals("", migrated.transferWidgetsEnabled)
        assertEquals("", migrated.transferWidgetColours)
        assertEquals("", migrated.transferWidgetPlacements)
        assertEquals(migrated, migrated.withWidgetFamilyMigrated())
    }

    @Test
    fun `non-finite placement never poisons migrated anchor`() {
        // NaN/Infinity placements are dropped; the legacy
        // anchor survives instead of migrating to "NaN,...".
        val result = migrateWidgetFamilyToLegacy(
            legacy(anchor = "0.5,1.0"),
            enabled = "CAPSULE",
            colours = "",
            placements = "CAPSULE=NaN,Infinity,0"
        )
        assertEquals("0.5,1.0", result.anchorPosition)
    }

    @Test
    fun `fresh install default is master on strip`() {
        val defaults = UserPreferences()
        assertTrue(defaults.showTransferWidget)
        assertEquals(
            TransferWidgetStyle.STRIP, defaults.transferWidgetStyle
        )
        assertEquals(defaults, defaults.withWidgetFamilyMigrated())
    }
}
