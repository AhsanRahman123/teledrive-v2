package com.drdisagree.teledrive.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutBindingsTest {

    @Test
    fun `chord display and parse round trip`() {
        val chord = KeyChord("T", ctrl = true, shift = true)
        assertEquals("Ctrl+Shift+T", chord.display())
        assertEquals(chord, KeyChord.parse("Ctrl+Shift+T"))
        assertEquals(KeyChord("K", ctrl = true), KeyChord.parse("ctrl+k"))
        assertNull(KeyChord.parse("Ctrl+"))
        assertNull(KeyChord.parse("Banana+K"))
    }

    @Test
    fun `defaults apply when no overrides exist`() {
        val effective = ShortcutCatalog.effective("")
        assertEquals(
            KeyChord("K", ctrl = true),
            effective[ShortcutCatalog.OPEN_PALETTE]
        )
        assertEquals(
            KeyChord("W", ctrl = true),
            effective[ShortcutCatalog.CLOSE_TAB]
        )
    }

    @Test
    fun `override replaces a binding and clearing removes it`() {
        var encoded = ShortcutCatalog.withOverride(
            "", ShortcutCatalog.NEW_TAB, KeyChord("N", ctrl = true)
        )
        assertEquals(
            KeyChord("N", ctrl = true),
            ShortcutCatalog.effective(encoded)[ShortcutCatalog.NEW_TAB]
        )
        encoded = ShortcutCatalog.withOverride(encoded, ShortcutCatalog.NEW_TAB, null)
        assertNull(ShortcutCatalog.effective(encoded)[ShortcutCatalog.NEW_TAB])
    }

    @Test
    fun `setting a binding back to its default drops the override line`() {
        val encoded = ShortcutCatalog.withOverride(
            "", ShortcutCatalog.NEW_TAB, KeyChord("T", ctrl = true)
        )
        assertEquals("", encoded)
    }

    @Test
    fun `conflicts name every command sharing a chord`() {
        val encoded = ShortcutCatalog.withOverride(
            "", ShortcutCatalog.CLOSE_TAB, KeyChord("T", ctrl = true)
        )
        val conflicts = ShortcutCatalog.conflicts(ShortcutCatalog.effective(encoded))
        val shared = conflicts[KeyChord("T", ctrl = true)].orEmpty()
        assertTrue(ShortcutCatalog.NEW_TAB in shared)
        assertTrue(ShortcutCatalog.CLOSE_TAB in shared)
    }

    @Test
    fun `unknown commands and malformed lines are ignored`() {
        val decoded = ShortcutCatalog.decodeOverrides("nope=Ctrl+K\nopen-palette=Ctrl+O\nbroken")
        assertEquals(KeyChord("O", ctrl = true), decoded[ShortcutCatalog.OPEN_PALETTE])
        assertEquals(1, decoded.size)
    }
}
