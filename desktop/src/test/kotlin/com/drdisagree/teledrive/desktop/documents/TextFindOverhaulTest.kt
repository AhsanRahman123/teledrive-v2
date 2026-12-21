package com.drdisagree.teledrive.desktop.documents

import org.junit.Assert.assertEquals
import org.junit.Test

class TextFindOverhaulTest {
    @Test
    fun `matches are case insensitive and capped`() {
        assertEquals(
            listOf(0..2, 4..6, 8..10),
            textFindMatches("Cat cat CAT", "cat")
        )
        assertEquals(2, textFindMatches("aaaa", "a", cap = 2).size)
        assertEquals(emptyList<IntRange>(), textFindMatches("abc", ""))
        assertEquals(emptyList<IntRange>(), textFindMatches("", "a"))
    }

    @Test
    fun `step wraps both directions`() {
        assertEquals(0, textFindStep(-1, 3, 1))
        assertEquals(2, textFindStep(-1, 3, -1))
        assertEquals(0, textFindStep(2, 3, 1))
        assertEquals(2, textFindStep(0, 3, -1))
        assertEquals(-1, textFindStep(0, 0, 1))
    }
}
