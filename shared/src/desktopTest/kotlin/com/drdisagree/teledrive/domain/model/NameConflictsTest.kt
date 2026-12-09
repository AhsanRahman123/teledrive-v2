package com.drdisagree.teledrive.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class NameConflictsTest {

    @Test
    fun `find matches case-insensitively and keeps item kinds`() {
        val conflicts = NameConflicts.find(
            incoming = listOf(
                Triple("1", "Report.pdf", false),
                Triple("2", "photos", true),
                Triple("3", "unique.txt", false)
            ),
            existingNames = listOf("report.PDF", "Photos")
        )
        assertEquals(
            listOf(
                ConflictingItem("1", "Report.pdf", isFolder = false),
                ConflictingItem("2", "photos", isFolder = true)
            ),
            conflicts
        )
    }

    @Test
    fun `choice resolution falls back per item, then apply-to-all, then keep both`() {
        assertEquals(
            ConflictChoice.SKIP,
            NameConflicts.choiceFor("1", mapOf("1" to ConflictChoice.SKIP), ConflictChoice.REPLACE)
        )
        assertEquals(
            ConflictChoice.REPLACE,
            NameConflicts.choiceFor("2", emptyMap(), ConflictChoice.REPLACE)
        )
        assertEquals(
            ConflictChoice.KEEP_BOTH,
            NameConflicts.choiceFor("3", emptyMap(), null)
        )
    }

    @Test
    fun `replace is never in force for a folder`() {
        val folder = ConflictingItem("9", "Stuff", isFolder = true)
        assertEquals(
            ConflictChoice.KEEP_BOTH,
            NameConflicts.effectiveChoice(folder, ConflictChoice.REPLACE)
        )
        val file = ConflictingItem("10", "a.txt", isFolder = false)
        assertEquals(
            ConflictChoice.REPLACE,
            NameConflicts.effectiveChoice(file, ConflictChoice.REPLACE)
        )
    }
}
