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
            listOf(KeyChord("K", ctrl = true)),
            effective[ShortcutCatalog.OPEN_PALETTE]
        )
        assertEquals(
            listOf(KeyChord("W", ctrl = true)),
            effective[ShortcutCatalog.CLOSE_TAB]
        )
        // Navigation/transfer commands exist but start unassigned.
        assertEquals(emptyList<KeyChord>(), effective[ShortcutCatalog.NAV_GALLERY])
        assertEquals(emptyList<KeyChord>(), effective[ShortcutCatalog.TRANSFERS_PAUSE_ALL])
    }

    @Test
    fun `a command can carry several bindings`() {
        var encoded = ShortcutCatalog.withAddedBinding(
            "", ShortcutCatalog.NAV_GALLERY, KeyChord("G", ctrl = true)
        )
        encoded = ShortcutCatalog.withAddedBinding(
            encoded, ShortcutCatalog.NAV_GALLERY, KeyChord("G", alt = true)
        )
        // Adding the same chord twice is a no-op.
        encoded = ShortcutCatalog.withAddedBinding(
            encoded, ShortcutCatalog.NAV_GALLERY, KeyChord("G", ctrl = true)
        )
        val effective = ShortcutCatalog.effective(encoded)
        assertEquals(
            listOf(KeyChord("G", ctrl = true), KeyChord("G", alt = true)),
            effective[ShortcutCatalog.NAV_GALLERY]
        )
        assertEquals(
            ShortcutCatalog.NAV_GALLERY,
            ShortcutCatalog.commandForChord(effective, KeyChord("G", alt = true))
        )

        encoded = ShortcutCatalog.withRemovedBinding(
            encoded, ShortcutCatalog.NAV_GALLERY, KeyChord("G", ctrl = true)
        )
        assertEquals(
            listOf(KeyChord("G", alt = true)),
            ShortcutCatalog.effective(encoded)[ShortcutCatalog.NAV_GALLERY]
        )
    }

    @Test
    fun `clearing a command removes every binding`() {
        val encoded = ShortcutCatalog.withBindings("", ShortcutCatalog.NEW_TAB, emptyList())
        assertEquals(
            emptyList<KeyChord>(),
            ShortcutCatalog.effective(encoded)[ShortcutCatalog.NEW_TAB]
        )
    }

    @Test
    fun `setting bindings back to exactly the default drops the override lines`() {
        val encoded = ShortcutCatalog.withBindings(
            "", ShortcutCatalog.NEW_TAB, listOf(KeyChord("T", ctrl = true))
        )
        assertEquals("", encoded)
    }

    @Test
    fun `conflicts name every command sharing a chord`() {
        val encoded = ShortcutCatalog.withAddedBinding(
            "", ShortcutCatalog.CLOSE_TAB, KeyChord("T", ctrl = true)
        )
        val conflicts = ShortcutCatalog.conflicts(ShortcutCatalog.effective(encoded))
        val shared = conflicts[KeyChord("T", ctrl = true)].orEmpty()
        assertTrue(ShortcutCatalog.NEW_TAB in shared)
        assertTrue(ShortcutCatalog.CLOSE_TAB in shared)
    }

    @Test
    fun `custom commands round trip and bind keys like built-ins`() {
        val custom = listOf(
            CustomCommand(
                id = "custom-abc",
                name = "Movies\t2026",
                operationId = ShortcutCatalog.NAV_FILES,
                targetFolderId = "folder-1",
                targetFolderName = "Movies"
            ),
            CustomCommand(
                id = "custom-def",
                name = "Pause everything",
                operationId = ShortcutCatalog.TRANSFERS_PAUSE_ALL
            )
        )
        assertEquals(custom, CustomCommands.decode(CustomCommands.encode(custom)))

        var encoded = ShortcutCatalog.withAddedBinding(
            "", "custom-abc", KeyChord("M", ctrl = true, alt = true), custom
        )
        encoded = ShortcutCatalog.withAddedBinding(
            encoded, ShortcutCatalog.NEW_TAB, KeyChord("M", ctrl = true, alt = true), custom
        )
        val effective = ShortcutCatalog.effective(encoded, custom)
        assertEquals(
            listOf(KeyChord("M", ctrl = true, alt = true)),
            effective["custom-abc"]
        )
        assertEquals(emptyList<KeyChord>(), effective["custom-def"])
        // The built-in 23 are untouched by custom bindings.
        assertEquals(23, ShortcutCatalog.commands.size)
        assertEquals(
            listOf(KeyChord("K", ctrl = true)),
            effective[ShortcutCatalog.OPEN_PALETTE]
        )
        // Conflict detection sees custom commands too.
        val conflicts = ShortcutCatalog.conflicts(effective)
        assertTrue("custom-abc" in conflicts[KeyChord("M", ctrl = true, alt = true)].orEmpty())

        encoded = ShortcutCatalog.withRemovedBinding(
            encoded, "custom-abc", KeyChord("M", ctrl = true, alt = true), custom
        )
        assertEquals(
            emptyList<KeyChord>(),
            ShortcutCatalog.effective(encoded, custom)["custom-abc"]
        )
    }

    @Test
    fun `custom commands with unknown operations are dropped`() {
        val decoded = CustomCommands.decode(
            "custom-x\tBad\tno-such-operation\t\t\n" +
                "custom-y\tGood\t${ShortcutCatalog.NAV_HOME}\t\t"
        )
        assertEquals(listOf("custom-y"), decoded.map { it.id })
    }

    @Test
    fun `unknown commands and malformed lines are ignored`() {
        val decoded = ShortcutCatalog.decodeOverrides("nope=Ctrl+K\nopen-palette=Ctrl+O\nbroken")
        assertEquals(listOf(KeyChord("O", ctrl = true)), decoded[ShortcutCatalog.OPEN_PALETTE])
        assertEquals(1, decoded.size)
    }
}
