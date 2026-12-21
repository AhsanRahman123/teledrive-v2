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
    fun `2295 queue search life clear and no match`() {
        // 2.1.11 field case: typed "life" in a 2,295-song
        // queue and saw nothing (save box ate the list). The
        // filter itself must return the matching original
        // indices; clear restores the full queue; no match is
        // an empty list the panel renders as plain text.
        val big = (0 until 2295).map { i ->
            when (i) {
                17 -> "Life Is Beautiful"
                1200 -> "my LIFE story (very long title that must " +
                    "ellipsize in the row, never overlap)"
                2294 -> "Afterlife"
                else -> "Song number $i"
            }
        }
        assertEquals(
            listOf(17, 1200, 2294), filterQueueIndices(big, "life")
        )
        assertEquals(2295, filterQueueIndices(big, "").size)
        assertEquals(
            emptyList<Int>(), filterQueueIndices(big, "qqqq")
        )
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

    @Test
    fun `clear restore position computed after unfilter`() {
        // Guardian F4: current original index 1200, filtered
        // to 3 matches. Scrolling in the Clear click coerced
        // 1200 against 3 rows -> position 2 (wrong). After the
        // full list restores, the position is 1200.
        val filtered = listOf(17, 1200, 2294)
        assertEquals(1, queueRestorePosition(filtered, 1200))
        val restored = (0 until 2295).toList()
        assertEquals(1200, queueRestorePosition(restored, 1200))
        assertEquals(null, queueRestorePosition(filtered, 500))
        assertEquals(null, queueRestorePosition(emptyList(), 0))
    }

    @Test
    fun `initial position keeps context above current`() {
        val all = (0 until 2295).toList()
        assertEquals(1198, queueInitialPosition(all, 1200))
        assertEquals(0, queueInitialPosition(all, 0))
        assertEquals(0, queueInitialPosition(all, 1))
        assertEquals(0, queueInitialPosition(all, -1))
        assertEquals(
            0, queueInitialPosition(listOf(17, 1200), 1200)
        )
    }

    @Test
    fun `keyboard paging targets clamp at both ends`() {
        // 420dp video queue at 44dp rows shows ~9 rows.
        assertEquals(9, queuePageTarget(0, 9, 2294, down = true))
        assertEquals(2294, queuePageTarget(2290, 9, 2294, down = true))
        assertEquals(0, queuePageTarget(5, 9, 2294, down = false))
        assertEquals(100, queuePageTarget(109, 9, 2294, down = false))
        assertEquals(0, queuePageTarget(0, 9, -1, down = true))
        assertEquals(1, queuePageTarget(0, 0, 10, down = true))
    }
}
