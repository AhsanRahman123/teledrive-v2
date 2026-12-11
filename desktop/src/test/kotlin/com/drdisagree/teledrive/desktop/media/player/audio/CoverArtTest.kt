package com.drdisagree.teledrive.desktop.media.player.audio

import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverArtTest {

    @Test
    fun `online cover must match title and artist`() {
        val body = """
            {"resultCount":2,"results":[
              {"trackName":"Gasoline","artistName":"Someone Else",
               "artworkUrl100":"https://example.com/wrong/100x100bb.jpg"},
              {"trackName":"Gasoline","artistName":"Halsey",
               "artworkUrl100":"https://example.com/right/100x100bb.jpg"}
            ]}
        """.trimIndent()
        val meta = TrackMetadata(title = "Gasoline", artist = "Halsey")
        val candidate = CoverArtLookup.bestCandidate(meta, body)
        assertEquals("https://example.com/right/600x600bb.jpg", candidate?.artworkUrl)
    }

    @Test
    fun `no validated cover means no cover, not a wrong one`() {
        val body = """
            {"results":[{"trackName":"Colors","artistName":"Halsey",
             "artworkUrl100":"https://example.com/c/100x100bb.jpg"}]}
        """.trimIndent()
        assertNull(
            CoverArtLookup.bestCandidate(
                TrackMetadata(title = "Gasoline", artist = "Halsey"), body
            )
        )
        assertNull(CoverArtLookup.bestCandidate(TrackMetadata("Gasoline"), null))
    }

    @Test
    fun `cover cache round-trips and remembers a miss`() {
        val store = CoverArtStore(Files.createTempDirectory("cover-test").toFile())
        assertNull(store.load("song1"))
        assertFalse(store.recentlyMissed("song1"))
        store.markMissed("song1")
        assertTrue(store.recentlyMissed("song1"))
        val bytes = byteArrayOf(1, 2, 3)
        store.save("song1", bytes)
        assertArrayEquals(bytes, store.load("song1"))
        assertFalse("saving art clears the miss marker", store.recentlyMissed("song1"))
    }
}
