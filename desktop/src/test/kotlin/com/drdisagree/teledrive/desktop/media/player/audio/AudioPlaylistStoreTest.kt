package com.drdisagree.teledrive.desktop.media.player.audio

import java.util.prefs.Preferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioPlaylistStoreTest {

    private fun store(): AudioPlaylistStore =
        AudioPlaylistStore(
            Preferences.userRoot().node("teledrive-test/audio-playlists-${System.nanoTime()}")
        )

    @Test
    fun `playlists round-trip ids titles and durations, never addresses`() {
        val store = store()
        val items = listOf(
            AudioQueueItem("file-1", "Artist - One", 201_000),
            AudioQueueItem("file-2", "Two\twith a tab", 0)
        )
        store.save("  Evening  ", items)
        assertEquals(listOf("Evening"), store.names())
        val loaded = store.load("Evening")
        assertEquals(2, loaded.size)
        assertEquals("file-1", loaded[0].fileId)
        assertEquals("Artist - One", loaded[0].title)
        assertEquals(201_000L, loaded[0].durationMs)
        // Tabs in titles are flattened so the line format survives.
        assertEquals("Two with a tab", loaded[1].title)
    }

    @Test
    fun `blank names save nothing and delete removes the entry`() {
        val store = store()
        store.save("   ", listOf(AudioQueueItem("f", "t")))
        assertTrue(store.names().isEmpty())
        store.save("Mix", listOf(AudioQueueItem("f", "t")))
        assertEquals(listOf("Mix"), store.names())
        store.delete("Mix")
        assertTrue(store.names().isEmpty())
        assertTrue(store.load("Mix").isEmpty())
    }
}
