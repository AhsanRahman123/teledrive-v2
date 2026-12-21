package com.drdisagree.teledrive.presentation.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Geometry rows for the search-field clip fix (2.1.10):
 * the archive field was forced to 44dp and its placeholder
 * clipped vertically. The shared field's floor is 56dp and
 * its line height fits Bengali conjuncts whole.
 */
class AppSearchFieldTest {

    @Test
    fun `forced heights below the floor clip`() {
        assertTrue(searchFieldHeightClips(44))
        assertTrue(searchFieldHeightClips(48))
        assertTrue(searchFieldHeightClips(55))
    }

    @Test
    fun `floor and above never clip`() {
        assertFalse(searchFieldHeightClips(56))
        assertFalse(searchFieldHeightClips(64))
        assertEquals(56, SEARCH_FIELD_MIN_HEIGHT_DP)
    }

    @Test
    fun `line height fits tall glyphs inside the floor`() {
        // 24sp line + the field's own vertical padding fits
        // the 56dp floor; bodyMedium's default 20sp line
        // clipped Bengali conjuncts.
        assertEquals(24, SEARCH_FIELD_LINE_HEIGHT_SP)
        assertTrue(
            SEARCH_FIELD_LINE_HEIGHT_SP + 32 <=
                SEARCH_FIELD_MIN_HEIGHT_DP
        )
    }
}
