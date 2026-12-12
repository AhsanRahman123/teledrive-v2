package com.drdisagree.teledrive.desktop.media.player.audio

import java.io.File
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

    @Test
    fun `pre-fix cached art is dropped once and new art is kept`() {
        val root = Files.createTempDirectory("cover-reset-test").toFile()
        // Art cached under the wrong song by the pre-2.1.3 build.
        val dir = File(root, "cover-art").apply { mkdirs() }
        File(dir, "song1.img").writeBytes(byteArrayOf(9, 9, 9))
        val store = CoverArtStore(root)
        assertNull("wrong-song cache must not survive", store.load("song1"))
        val bytes = byteArrayOf(1, 2, 3)
        store.save("song1", bytes)
        // A later open keeps the new cache: the reset is once.
        assertArrayEquals(bytes, CoverArtStore(root).load("song1"))
    }

    @Test
    fun `query variants try full identity then title then album`() {
        val meta = TrackMetadata(
            title = "Grenade (Official Audio)", artist = "Bruno Mars",
            album = "Doo-Wops & Hooligans"
        )
        val variants = CoverArtLookup.queryVariants(meta)
        assertEquals("Bruno Mars Grenade (Official Audio)", variants.first())
        assertTrue(variants.contains("Bruno Mars grenade"))
        assertTrue(variants.contains("Grenade (Official Audio)"))
        assertTrue(variants.contains("Bruno Mars Doo-Wops & Hooligans"))
        assertEquals(variants.distinct(), variants)
    }

    @Test
    fun `deezer candidate must validate title artist and duration`() {
        val body = """
            {"data":[
              {"title":"Grenade","duration":222,
               "artist":{"name":"Bruno Mars"},
               "album":{"cover_xl":"https://example.com/right.jpg"}},
              {"title":"Grenade","duration":222,
               "artist":{"name":"Someone Else"},
               "album":{"cover_xl":"https://example.com/wrong.jpg"}}
            ]}
        """.trimIndent()
        val meta = TrackMetadata(
            title = "Grenade", artist = "Bruno Mars", durationMs = 222_000
        )
        assertEquals(
            "https://example.com/right.jpg",
            CoverArtLookup.bestDeezerCandidate(meta, body)?.artworkUrl
        )
        // A wildly different length is a different cut: no cover
        // beats a wrong cover.
        assertNull(
            CoverArtLookup.bestDeezerCandidate(
                meta.copy(durationMs = 60_000), body
            )
        )
    }

    @Test
    fun `miss is keyed to the searched identity and retry clears it`() {
        val store = CoverArtStore(Files.createTempDirectory("cover-miss").toFile())
        store.markMissed("song1", identity = "dreamer|")
        assertTrue(store.recentlyMissed("song1", identity = "dreamer|"))
        // Embedded tags arrived: a better identity searches again.
        assertFalse(store.recentlyMissed("song1", identity = "dreamer|artist"))
        store.clearMiss("song1")
        assertFalse(store.recentlyMissed("song1", identity = "dreamer|"))
    }
}
