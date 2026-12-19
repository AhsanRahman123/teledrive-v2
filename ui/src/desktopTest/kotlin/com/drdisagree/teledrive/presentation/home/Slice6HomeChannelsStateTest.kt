package com.drdisagree.teledrive.presentation.home

import com.drdisagree.teledrive.domain.model.DriveChannel
import com.drdisagree.teledrive.presentation.channels.ChannelsListState
import com.drdisagree.teledrive.presentation.channels.channelsListState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice 6 (D15/D16/D38): empty is not loading, and Home's first frame
 * is the real Home with unknown numbers labelled unknown — never a
 * skeleton gate, never placeholder zeros shown as fact.
 */
class Slice6HomeChannelsStateTest {

    private fun channel() = DriveChannel(
        chatId = 1, title = "Drive 1", fileCount = 0, remoteFileCount = 0,
        storedBytes = 0, backupFolders = emptySet(), photoPath = null,
        isActive = true, isIndexed = true, lastOpenedAt = 1
    )

    @Test
    fun `channels before first emission are loading not empty`() {
        assertEquals(
            ChannelsListState.LOADING,
            channelsListState(loaded = false, channels = emptyList())
        )
        // Even a (stale) non-empty list is not claimed before load.
        assertEquals(
            ChannelsListState.LOADING,
            channelsListState(loaded = false, channels = listOf(channel()))
        )
    }

    @Test
    fun `loaded empty is the true empty state`() {
        assertEquals(
            ChannelsListState.EMPTY,
            channelsListState(loaded = true, channels = emptyList())
        )
        assertEquals(
            ChannelsListState.LIST,
            channelsListState(loaded = true, channels = listOf(channel()))
        )
    }

    @Test
    fun `home initial state paints with counts unknown not zero-claimed`() {
        val initial = HomeUiState()
        assertFalse(initial.countsKnown)
        assertFalse(initial.storageKnown)
        assertFalse(initial.connectionKnown)
        // The zero fields exist but are gated by the known flags; the
        // screen reads "Counting files…" until they flip.
        val counted = initial.copy(countsKnown = true, totalFiles = 0)
        assertTrue(counted.countsKnown)
        assertEquals(0, counted.totalFiles)
    }
}
