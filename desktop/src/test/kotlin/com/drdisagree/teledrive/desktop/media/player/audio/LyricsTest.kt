package com.drdisagree.teledrive.desktop.media.player.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsTest {

    @Test
    fun `simple LRC parses lines, metadata and ends`() {
        val doc = LyricsParser.parse(
            """
            [ti:Make You Mine]
            [ar:Madison Beer]
            [00:10.00]First line
            [00:14.50]Second line
            [00:20.00]Third line
            """.trimIndent(),
            LyricsSourceIds.LRCLIB
        )
        assertEquals("Make You Mine", doc.title)
        assertEquals("Madison Beer", doc.artist)
        assertEquals(LyricsKind.LINE, doc.kind)
        assertEquals(3, doc.lines.size)
        assertEquals(10_000L, doc.lines[0].startMs)
        assertEquals(14_500L, doc.lines[0].endMs)
        assertEquals(-1L, doc.lines[2].endMs)
        assertEquals(1, doc.activeLineIndex(15_000))
        assertEquals(-1, doc.activeLineIndex(5_000))
    }

    @Test
    fun `enhanced LRC parses word timings`() {
        val doc = LyricsParser.parse(
            "[00:10.00]<00:10.00>I <00:10.40>want <00:10.90>you",
            LyricsSourceIds.LYRICS_PLUS
        )
        assertEquals(LyricsKind.WORD, doc.kind)
        val words = doc.lines.single().words
        assertEquals(listOf("I", "want", "you"), words.map { it.text })
        assertEquals(10_400L, words[1].startMs)
        assertEquals(10_900L, words[1].endMs)
        assertEquals(2, doc.activeWordIndex(doc.lines.single(), 11_000))
        assertFalse(words.first().estimated)
    }

    @Test
    fun `plain text stays plain and multiple stamps share a line`() {
        val plain = LyricsParser.parse("Just some words\nNo timings here", LyricsSourceIds.LRCLIB)
        assertEquals(LyricsKind.PLAIN, plain.kind)
        assertEquals(2, plain.lines.size)

        val repeated = LyricsParser.parse(
            "[00:10.00][00:30.00]Chorus again",
            LyricsSourceIds.LRCLIB
        )
        assertEquals(2, repeated.lines.size)
        assertEquals(30_000L, repeated.lines[1].startMs)
    }

    @Test
    fun `TTML parses lines, singers and word spans`() {
        val ttml = """
            <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata">
            <body><div>
            <p begin="00:05.000" end="00:08.000" ttm:agent="v1"><span begin="00:05.000" end="00:05.500">Hello</span> <span begin="00:05.500" end="00:08.000">world</span></p>
            <p begin="00:09.000" end="00:12.000" ttm:agent="v2">Second singer line</p>
            </div></body></tt>
        """.trimIndent()
        val doc = LyricsParser.parse(ttml, LyricsSourceIds.UNISON)
        assertEquals(LyricsKind.WORD, doc.kind)
        assertEquals(2, doc.lines.size)
        assertEquals("v1", doc.lines[0].singer)
        assertEquals("Hello world", doc.lines[0].text)
        assertEquals(5_500L, doc.lines[0].words[1].startMs)
        assertEquals("v2", doc.lines[1].singer)
    }

    @Test
    fun `estimated word timings are marked and cover the line`() {
        val doc = LyricsParser.parse(
            "[00:10.00]One two three\n[00:14.00]Next",
            LyricsSourceIds.LRCLIB
        )
        val estimated = estimateWordTimings(doc)
        assertEquals(LyricsKind.WORD, estimated.kind)
        val words = estimated.lines[0].words
        assertEquals(3, words.size)
        assertTrue(words.all { it.estimated })
        assertEquals(10_000L, words.first().startMs)
        assertEquals(14_000L, words.last().endMs)
    }

    @Test
    fun `selector prefers synced over plain, and word over line when asked`() {
        val plain = LyricsParser.parse("plain words", LyricsSourceIds.LRCLIB)
        val line = LyricsParser.parse("[00:01.00]synced", LyricsSourceIds.NETEASE)
        val word = LyricsParser.parse(
            "[00:01.00]<00:01.00>word", LyricsSourceIds.UNISON
        )
        assertEquals(line, LyricsSelector.choose(listOf(plain, line), preferWord = false))
        assertEquals(word, LyricsSelector.choose(listOf(line, word), preferWord = true))
        assertEquals(plain, LyricsSelector.choose(listOf(plain, null), preferWord = false))
        assertNull(LyricsSelector.choose(listOf(null, null), preferWord = false))
    }

    @Test
    fun `LRC round trip keeps word timings`() {
        val doc = LyricsParser.parse(
            "[ti:Song]\n[00:10.00]<00:10.00>Hello <00:10.50>there",
            LyricsSourceIds.LOCAL
        )
        val again = LyricsParser.parse(LyricsParser.toLrc(doc), LyricsSourceIds.LOCAL)
        assertEquals(LyricsKind.WORD, again.kind)
        assertEquals("Song", again.title)
        assertEquals(listOf("Hello", "there"), again.lines.single().words.map { it.text })
        assertEquals(10_500L, again.lines.single().words[1].startMs)
    }

    @Test
    fun `timing nudge offset shifts the active line`() {
        val doc = LyricsParser.parse("[00:10.00]Line", LyricsSourceIds.LRCLIB)
        assertEquals(-1, doc.activeLineIndex(9_500))
        assertEquals(0, doc.activeLineIndex(9_500, offsetMs = -600))
        assertEquals(-1, doc.activeLineIndex(10_400, offsetMs = 600).takeIf { it == 0 } ?: -1)
    }
}

class TrackMetadataTest {

    @Test
    fun `artist dash title is the common shape`() {
        val meta = TrackMetadata.fromFileName("Madison Beer - make you mine.mp3", 200_000)
        assertEquals("Madison Beer", meta.artist)
        assertEquals("make you mine", meta.title)
        assertEquals(200_000L, meta.durationMs)
    }

    @Test
    fun `track numbers are dropped and bare titles stay titles`() {
        assertEquals("Blue Sky", TrackMetadata.fromFileName("03. Blue Sky.flac").title)
        assertEquals("Blue Sky", TrackMetadata.fromFileName("Blue Sky.flac").title)
        val numbered = TrackMetadata.fromFileName("01 - Artist Name - Song Name.ogg")
        assertEquals("Artist Name", numbered.artist)
        assertEquals("Song Name", numbered.title)
    }

    @Test
    fun `tags win over the file name`() {
        val merged = TrackMetadata.merge(
            TrackMetadata.fromFileName("wrong - name.mp3"),
            tagTitle = "Real Title", tagArtist = "", tagAlbum = "Real Album"
        )
        assertEquals("Real Title", merged.title)
        assertEquals("wrong", merged.artist)
        assertEquals("Real Album", merged.album)
    }
}

class AudioFilterChainTest {

    @Test
    fun `chains compose in one string`() {
        assertEquals("", AudioFilterChain.build())
        val chain = AudioFilterChain.build(
            preset = AudioEffectPreset.BASS,
            karaokeQuick = true,
            pitchPercent = 110
        )
        assertTrue(chain.contains("equalizer=f=60"))
        assertTrue(chain.contains("rubberband=pitch-scale=1.1"))
        assertTrue(chain.endsWith(AudioFilterChain.KARAOKE_FILTER))
    }

    @Test
    fun `removed loudness cannot ride back in through an old preset`() {
        // Loudness normalisation was removed at his order
        // (2.1.6); a preset saved while it existed is stripped.
        assertEquals(
            "equalizer=f=100:width_type=o:width=2:g=5",
            AudioFilterChain.build(
                savedChain = "loudnorm,equalizer=f=100:width_type=o:width=2:g=5"
            )
        )
        assertEquals("", AudioFilterChain.build(savedChain = "loudnorm"))
    }

    @Test
    fun `saved presets round trip`() {
        val store = AudioPresetStore(
            java.util.prefs.Preferences.userRoot().node("teledrive-test/audio-presets-${System.nanoTime()}")
        )
        store.save("My preset", "equalizer=f=100:width_type=o:width=2:g=5")
        assertEquals(
            "equalizer=f=100:width_type=o:width=2:g=5",
            store.all()["My preset"]
        )
        store.delete("My preset")
        assertTrue(store.all().isEmpty())
        assertNotNull(store)
    }
}
