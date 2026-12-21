package com.drdisagree.teledrive.desktop.media.player.audio

import org.junit.Assert.assertEquals
import org.junit.Test

/** 2.1.9 queue search: original indices, forgiving matching. */
class QueueSearchTest {

    private val titles = listOf(
        "Dexter Theme", "Café del Mar", "dexter ending",
        "Blue in Green", "CAFE society"
    )

    @Test
    fun `blank query returns every original index`() {
        assertEquals(listOf(0, 1, 2, 3, 4), filterQueueIndices(titles, ""))
        assertEquals(listOf(0, 1, 2, 3, 4), filterQueueIndices(titles, "  "))
    }

    @Test
    fun `filter carries original indices not filtered positions`() {
        assertEquals(listOf(0, 2), filterQueueIndices(titles, "dexter"))
        assertEquals(listOf(3), filterQueueIndices(titles, "green"))
    }

    @Test
    fun `matching is case and diacritic insensitive both ways`() {
        assertEquals(listOf(1, 4), filterQueueIndices(titles, "cafe"))
        assertEquals(listOf(1, 4), filterQueueIndices(titles, "CAFÉ"))
        assertEquals(listOf(0, 2), filterQueueIndices(titles, "DEXTER"))
    }

    @Test
    fun `no match is an empty list`() {
        assertEquals(emptyList<Int>(), filterQueueIndices(titles, "zzz"))
    }

    @Test
    fun `playlist names filter with the same query`() {
        assertEquals(
            listOf("Café mix"),
            filterPlaylistNames(listOf("Café mix", "Rock"), "cafe")
        )
        assertEquals(
            listOf("Café mix", "Rock"),
            filterPlaylistNames(listOf("Café mix", "Rock"), "")
        )
    }
}
