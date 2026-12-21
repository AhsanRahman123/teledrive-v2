package com.drdisagree.teledrive.presentation.platform

import org.junit.Assert.assertEquals
import org.junit.Test

/** 2.1.9: share confirmations come from the result, never optimism. */
class ShareResultTest {

    @Test
    fun `copied with count maps to copied message`() {
        assertEquals(
            ShareOutcomeMessage.COPIED,
            shareOutcomeMessage(FileShareResult.Copied(3))
        )
    }

    @Test
    fun `copied zero and empty map to empty message`() {
        assertEquals(
            ShareOutcomeMessage.EMPTY,
            shareOutcomeMessage(FileShareResult.Copied(0))
        )
        assertEquals(
            ShareOutcomeMessage.EMPTY,
            shareOutcomeMessage(FileShareResult.Empty)
        )
    }

    @Test
    fun `failed maps to failed message never copied`() {
        assertEquals(
            ShareOutcomeMessage.FAILED,
            shareOutcomeMessage(FileShareResult.Failed)
        )
    }

    @Test
    fun `fake sharer result reaches the caller`() {
        val sharer = FileSharer { paths, _, _ ->
            if (paths.isEmpty()) {
                FileShareResult.Empty
            } else {
                FileShareResult.Copied(paths.size)
            }
        }
        assertEquals(
            FileShareResult.Copied(2),
            sharer.share(listOf("a", "b"), "*/*", "Share")
        )
        assertEquals(
            FileShareResult.Empty,
            sharer.share(emptyList(), "*/*", "Share")
        )
    }
}
