package com.drdisagree.teledrive.domain.model

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/** Spec Part 11.1: context-menu order, hiding, and tolerant decoding. */
class ContextMenuConfigTest {

    @Test
    fun defaultOrderIsTheBuiltInOrder() {
        assertEquals(ContextMenuConfig.ENTRY_IDS, ContextMenuConfig.orderedIds(""))
    }

    @Test
    fun userOrderWinsAndHiddenEntriesDropOut() {
        var encoded = ContextMenuConfig.withOrder(
            "",
            listOf(ContextMenuConfig.TRASH, ContextMenuConfig.SHARE)
        )
        encoded = ContextMenuConfig.withHidden(encoded, ContextMenuConfig.RENAME, true)
        val ids = ContextMenuConfig.orderedIds(encoded)
        assertEquals(ContextMenuConfig.TRASH, ids.first())
        assertEquals(ContextMenuConfig.SHARE, ids[1])
        assertFalse(ContextMenuConfig.RENAME in ids)
        assertTrue(ContextMenuConfig.isHidden(encoded, ContextMenuConfig.RENAME))
    }

    @Test
    fun appliedReordersAndFiltersMenuActions() {
        var encoded = ContextMenuConfig.withOrder(
            "",
            listOf(ContextMenuConfig.DETAILS, ContextMenuConfig.SHARE)
        )
        encoded = ContextMenuConfig.withHidden(encoded, ContextMenuConfig.TRASH, true)
        val menu = listOf(
            ContextMenuConfig.SHARE,
            ContextMenuConfig.TRASH,
            ContextMenuConfig.DETAILS,
            ContextMenuConfig.COPY
        )
        assertEquals(
            listOf(
                ContextMenuConfig.DETAILS,
                ContextMenuConfig.SHARE,
                ContextMenuConfig.COPY
            ),
            ContextMenuConfig.applied(encoded, menu) { it }
        )
    }

    @Test
    fun unknownIdsAndLinesAreIgnored() {
        val encoded = "o:not_a_real_entry\nh:also_fake\ngarbage line\no:share"
        assertEquals(
            listOf(ContextMenuConfig.SHARE) +
                ContextMenuConfig.ENTRY_IDS.filter { it != ContextMenuConfig.SHARE },
            ContextMenuConfig.orderedIds(encoded)
        )
        assertFalse(ContextMenuConfig.isHidden(encoded, "also_fake"))
    }

    @Test
    fun everydayActionsLeadTheDefaultMenu() {
        // Field test A19: Download/Favorite were buried in submenus.
        assertEquals(
            listOf(
                ContextMenuConfig.SHARE,
                ContextMenuConfig.DOWNLOAD,
                ContextMenuConfig.FAVORITE,
                ContextMenuConfig.SHELF
            ),
            ContextMenuConfig.orderedIds("").take(4)
        )
    }

    @Test
    fun clearingEverythingReturnsTheDefault() {
        var encoded = ContextMenuConfig.withHidden("", ContextMenuConfig.COPY, true)
        encoded = ContextMenuConfig.withHidden(encoded, ContextMenuConfig.COPY, false)
        encoded = ContextMenuConfig.withOrder(encoded, ContextMenuConfig.ENTRY_IDS)
        assertEquals(ContextMenuConfig.ENTRY_IDS, ContextMenuConfig.orderedIds(encoded))
    }
}
