package com.drdisagree.teledrive.desktop.media.player.audio

import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Match validation (field-test problems #3/#18): a lyrics result is
 * accepted only when title, artist and duration actually agree with
 * the playing song. The Halsey "Gasoline" fixture is the real failure:
 * Chinese credit lines were accepted and cached as the lyrics.
 */
class LyricsMatchTest {

    private val gasoline = TrackMetadata(
        title = "Gasoline", artist = "Halsey", durationMs = 197_000L
    )

    private val chineseCredits = """
        [ti:Gasoline]
        [ar:未知歌手]
        [00:00.00]作词：林夕
        [00:02.00]作曲：陈辉阳
        [00:04.00]编曲：赵增熹
        [00:06.00]制作人：梁荣骏
        [00:08.00]混音：李军
        [00:10.00]录音：王路遥
    """.trimIndent()

    @Test
    fun `halsey gasoline chinese credits are rejected`() {
        val doc = LyricsParser.parse(chineseCredits, LyricsSourceIds.QQ)
        val verdict = LyricsMatch.validate(gasoline, doc)
        assertFalse("Chinese credits must not pass as Gasoline lyrics: $verdict", verdict.accepted)
    }

    @Test
    fun `real gasoline lyrics are accepted`() {
        val doc = LyricsParser.parse(
            """
            [ti:Gasoline]
            [ar:Halsey]
            [length:03:17]
            [00:12.00]Are you insane like me?
            [00:15.00]Been in pain like me?
            [00:18.00]Bought a hundred dollar bottle of champagne like me?
            [00:22.00]Just to pour that motherfucker down the drain like me?
            """.trimIndent(),
            LyricsSourceIds.LRCLIB
        )
        assertTrue(LyricsMatch.validate(gasoline, doc).accepted)
    }

    @Test
    fun `wrong title is rejected even with right artist`() {
        val doc = LyricsParser.parse(
            "[ti:Colors]\n[ar:Halsey]\n[00:01.00]Your little brother never tells you but he loves you so",
            LyricsSourceIds.LRCLIB
        )
        assertFalse(LyricsMatch.validate(gasoline, doc).accepted)
    }

    @Test
    fun `duration far from the track is rejected`() {
        val doc = LyricsParser.parse(
            "[ti:Gasoline]\n[ar:Halsey]\n[length:01:02]\n[00:01.00]Are you insane like me?",
            LyricsSourceIds.LRCLIB
        )
        assertFalse(LyricsMatch.validate(gasoline, doc).accepted)
    }

    @Test
    fun `qualifiers and featuring do not break a true match`() {
        val meta = TrackMetadata(
            title = "Gasoline (Official Audio)", artist = "Halsey feat. Someone",
            durationMs = 198_000L
        )
        val doc = LyricsParser.parse(
            "[ti:Gasoline]\n[ar:Halsey]\n[00:12.00]Are you insane like me?",
            LyricsSourceIds.LRCLIB
        ).copy(declaredLengthMs = 197_000L)
        assertTrue(LyricsMatch.validate(meta, doc).accepted)
    }

    @Test
    fun `search hits are ranked by title artist and duration, wrong ones dropped`() {
        val hits = listOf(
            LyricsSearchHit("qq", "Gasoline", "未知歌手", durationMs = 240_000L, ref = "wrong"),
            LyricsSearchHit("qq", "Gasoline", "Halsey", durationMs = 196_000L, ref = "right"),
            LyricsSearchHit("qq", "Colors", "Halsey", durationMs = 197_000L, ref = "other")
        )
        val ranked = LyricsMatch.rankHits(gasoline, hits)
        assertEquals(listOf("right"), ranked.map { it.ref })
    }

    @Test
    fun `service does not cache a rejected match and evicts a cached wrong one`() = runBlocking {
        val store = LyricsStore(Files.createTempDirectory("lyrics-match-test").toFile())
        var fetches = 0
        val client = object : LyricsClient {
            override val sourceId: String = LyricsSourceIds.QQ
            override suspend fun fetch(meta: TrackMetadata): LyricsDocument {
                fetches++
                return LyricsParser.parse(chineseCredits, sourceId)
            }
        }
        val service = LyricsService(store, mapOf(LyricsSourceIds.QQ to client))
        // A wrong match cached by the old build must be evicted, not served.
        store.saveCached("song1", LyricsParser.parse(chineseCredits, LyricsSourceIds.QQ))
        val resolution = service.resolve("song1", gasoline)
        assertNull(resolution.document)
        assertEquals(
            LyricsSourceStatus.REJECTED,
            resolution.statuses[LyricsSourceIds.QQ]
        )
        assertNull("rejected lyrics must not stay cached", store.loadCached("song1", LyricsSourceIds.QQ))
        assertTrue("cache eviction should trigger one re-fetch", fetches >= 1)
    }

    @Test
    fun `titles starting with With are not stripped to nothing`() {
        assertEquals("with or without you", LyricsMatch.normalize("With or Without You"))
        assertTrue(
            LyricsMatch.similarity("With or Without You", "With or Without You") > 0.9
        )
    }

    @Test
    fun `filename parsing strips noise and keeps artist title`() {
        val meta = TrackMetadata.fromFileName("Halsey - Gasoline (Official Audio) [320kbps].mp3")
        assertEquals("Halsey", meta.artist)
        assertEquals("Gasoline", meta.title)
        val underscored = TrackMetadata.fromFileName("01._Halsey_-_Gasoline.flac")
        assertEquals("Halsey", underscored.artist)
        assertEquals("Gasoline", underscored.title)
    }
}
