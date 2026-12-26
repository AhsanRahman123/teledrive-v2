package com.drdisagree.teledrive.desktop.media.player.audio

import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.25 synced-first lyrics (always-plain root cause):
 * validated synced beats exact plain, plain never settles
 * final, cached plain still owes a synced search, Better
 * Lyrics TTML word timing parses and stamps identity.
 */
class Pc2125LyricsTest {

    private val meta = TrackMetadata(
        title = "Rap God", artist = "Eminem",
        album = "The Marshall Mathers LP 2",
        durationMs = 364_000L
    )

    private fun plainDoc(source: String) = LyricsParser.parse(
        "plain one\nplain two", source
    ).copy(
        title = "Rap God", artist = "Eminem",
        declaredLengthMs = 364_000L
    )

    private fun syncedDoc(source: String) = LyricsParser.parse(
        "[00:10.00]<00:10.00>Look <00:10.40>I was\n" +
            "[00:12.00]gonna go easy",
        source
    ).copy(title = "Rap God", artist = "Eminem")

    @Test
    fun `synced beats exact plain, exact synced beats wrong cut`() {
        val plain = plainDoc(LyricsSourceIds.LRCLIB)
        val wordUnknown = syncedDoc(LyricsSourceIds.UNISON)
        assertEquals(
            wordUnknown,
            LyricsSelector.choose(
                listOf(plain, wordUnknown),
                preferWord = true, meta = meta
            )
        )
        val wrongWord = wordUnknown.copy(
            declaredLengthMs = 380_000L
        )
        val exactLine = LyricsParser.parse(
            "[00:10.00]Look I was", LyricsSourceIds.LRCLIB
        ).copy(
            title = "Rap God", artist = "Eminem",
            declaredLengthMs = 364_000L
        )
        assertEquals(
            exactLine,
            LyricsSelector.choose(
                listOf(wrongWord, exactLine),
                preferWord = true, meta = meta
            )
        )
    }

    @Test
    fun `plain result does not settle and next play finds synced`() {
        runBlocking {
            val root = Files.createTempDirectory("pc2125-lyr")
                .toFile()
            val store = LyricsStore(root)
            var syncedAvailable = false
            var fetches = 0
            val client = object : LyricsClient {
                override val sourceId: String =
                    LyricsSourceIds.BETTER_LYRICS
                override suspend fun fetch(
                    meta: TrackMetadata
                ): LyricsDocument {
                    fetches++
                    return if (syncedAvailable) {
                        syncedDoc(sourceId).copy(
                            declaredLengthMs = 364_000L
                        )
                    } else {
                        plainDoc(sourceId)
                    }
                }
            }
            val service = LyricsService(
                store,
                mapOf(LyricsSourceIds.BETTER_LYRICS to client)
            )
            val first = service.resolve("song1", meta)
            assertTrue(first.document?.isSynced == false)
            assertTrue(
                "plain must not settle final",
                store.settledVerdict("song1")?.kind !=
                    LyricsSettledVerdict.Kind.PLAIN
            )
            syncedAvailable = true
            val second = service.resolve("song1", meta)
            assertTrue(
                "cached plain owes synced search",
                second.document?.isSynced == true
            )
            assertTrue(fetches >= 2)
            root.deleteRecursively()
        }
    }

    @Test
    fun `better lyrics ttml word timing stamps identity`() {
        val ttml = "<tt xmlns=\"http://www.w3.org/ns/ttml\" " +
            "xmlns:ttm=\"http://www.w3.org/ns/ttml#metadata\">" +
            "<body dur=\"6:04.000\"><div>" +
            "<p begin=\"0:10.000\" end=\"0:12.000\">" +
            "<span begin=\"0:10.000\" end=\"0:10.400\">Look</span> " +
            "<span begin=\"0:10.400\" end=\"0:11.000\">I</span> " +
            "<span begin=\"0:11.000\" end=\"0:12.000\">was</span>" +
            "</p></div></body></tt>"
        val root = Json.parseToJsonElement(
            """{"ttml":${kotlinx.serialization.json.JsonPrimitive(ttml)}}"""
        ).jsonObject
        val doc = betterLyricsDocument(root, meta)
        assertTrue(doc != null)
        assertTrue(doc!!.isSynced)
        assertEquals(LyricsKind.WORD, doc.kind)
        assertEquals("Rap God", doc.title)
        assertTrue(doc.lines.first().words.isNotEmpty())
    }

    @Test
    fun `default chain is ytm order and stored order inserts`() {
        assertEquals(
            listOf(
                "betterlyrics", "unison", "lyricsplus", "qq",
                "lrclib"
            ),
            LyricsSourceIds.DEFAULT_ORDER.take(5)
        )
        val root = Files.createTempDirectory("pc2125-ord")
            .toFile()
        val store = LyricsStore(root)
        store.setSourceOrder(
            listOf("lrclib", "unison", "qq")
        )
        val order = store.sourceOrder()
        assertEquals("betterlyrics", order.first())
        assertTrue(order.indexOf("lrclib") < order.indexOf("qq"))
        root.deleteRecursively()
    }
}
