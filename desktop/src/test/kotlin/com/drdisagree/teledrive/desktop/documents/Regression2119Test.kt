package com.drdisagree.teledrive.desktop.documents

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.desktop.media.player.AudioPlayerTokens
import com.drdisagree.teledrive.desktop.ui.previewHeaderReserveDp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.1.19 regression round: audio colour/playback MIME,
 * PDF scanned notice, header reserve, Bengali find. */
class Regression2119Test {

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance().toDouble() + 0.05
        val lb = b.luminance().toDouble() + 0.05
        return if (la > lb) la / lb else lb / la
    }

    @Test
    fun coverAccentDrivesControlsWhenAdaptOn() {
        val cover = Color(0x1E, 0x6F, 0xC8)
        for (scheme in listOf(lightColorScheme(), darkColorScheme())) {
            val on = AudioPlayerTokens.from(
                scheme, coverAverage = cover, adaptToArtwork = true
            )
            val off = AudioPlayerTokens.from(
                scheme, coverAverage = cover, adaptToArtwork = false
            )
            val none = AudioPlayerTokens.from(
                scheme, coverAverage = null, adaptToArtwork = true
            )
            assertTrue(
                "accent follows cover, not flat theme",
                on.accent != scheme.primary
            )
            assertEquals(scheme.primary, off.accent)
            assertEquals(scheme.primary, none.accent)
            assertTrue(
                "onAccent readable ${contrast(on.onAccent, on.accent)}",
                contrast(on.onAccent, on.accent) >= 4.5
            )
            assertTrue(
                "accentText readable",
                contrast(on.accentText, on.sheetContainer) >= 4.5
            )
            // Text never recolours per song.
            assertEquals(off.content, on.content)
        }
    }

    @Test
    fun genericMimeSongsServeAsAudio() {
        val generic = "application/octet-stream"
        assertEquals("audio/mpeg", MimeTypes.audioMimeType("song.mp3", generic))
        assertEquals("audio/mp4", MimeTypes.audioMimeType("song.m4a", generic))
        assertEquals("audio/opus", MimeTypes.audioMimeType("song.opus", generic))
        assertEquals("audio/flac", MimeTypes.audioMimeType("song.flac", generic))
        assertEquals("audio/wav", MimeTypes.audioMimeType("song.wav", generic))
        assertEquals("audio/ogg", MimeTypes.audioMimeType("song.ogg", ""))
        // Stored audio MIME wins; unknown name still audio.
        assertEquals(
            "audio/aac",
            MimeTypes.audioMimeType("song.mp3", "audio/aac")
        )
        assertTrue(
            MimeTypes.isAudio(
                MimeTypes.audioMimeType("track", generic)
            )
        )
    }

    @Test
    fun scannedNoticeOncePerDocument() {
        val gate = PdfScannedNoticeGate()
        assertTrue(gate.tryShow("doc-1"))
        assertFalse(gate.tryShow("doc-1"))
        assertFalse(gate.tryShow("doc-1"))
        assertTrue(gate.tryShow("doc-2"))
        assertFalse(gate.tryShow("doc-2"))
    }

    @Test
    fun headerReserveIsMeasuredHeight() {
        assertEquals(0f, previewHeaderReserveDp(true, 56f), 0f)
        assertEquals(56f, previewHeaderReserveDp(false, 56f), 0f)
        assertEquals(48f, previewHeaderReserveDp(false, 48f), 0f)
        assertEquals(64f, previewHeaderReserveDp(false, null), 0f)
        assertEquals(64f, previewHeaderReserveDp(false, 0f), 0f)
    }

    @Test
    fun bengaliFindMatchesAcrossForms() {
        // Heading composed + hyphen; query decomposed + space.
        val heading = "সমাজ-কর্ম পরিচিতি"
        val query = "সমাজ কর্ম"
        val ranges = normalizedFindRanges(heading, query)
        assertEquals(1, ranges.size)
        assertEquals("সমাজ-কর্ম", heading.substring(ranges[0]))
        // Decomposed কো (ক + ে + া) in page, composed query.
        val decomposed = "ক\u09C7\u09BEথায়"
        assertEquals(
            1, normalizedFindRanges(decomposed, "কোথায়").size
        )
        // য় decomposed (য + ়) vs composed.
        val yaDecomposed = "সম\u09AF\u09BC"
        assertEquals(
            1, normalizedFindRanges(yaDecomposed, "সময়").size
        )
        // ZWJ conjunct in page, plain query.
        val zwj = "ক\u09CD\u200Dষেত্র"
        assertEquals(1, normalizedFindRanges(zwj, "ক্ষেত্র").size)
        // Bengali digits vs ASCII, both directions.
        assertEquals(
            1, normalizedFindRanges("অধ্যায় ১২", "অধ্যায় 12").size
        )
        assertEquals(
            1, normalizedFindRanges("Chapter 12", "Chapter ১২").size
        )
        // En-dash heading, space query; NBSP page, space query.
        assertEquals(
            1, normalizedFindRanges("সমাজ\u2013কর্ম", query).size
        )
        assertEquals(
            1,
            normalizedFindRanges("সমাজ\u00A0কর্ম", query).size
        )
        // Truthful count, no false positive.
        assertEquals(
            3,
            normalizedFindRanges(
                "সমাজ কর্ম, সমাজ-কর্ম, সমাজ\u2014কর্ম", query
            ).size
        )
        assertEquals(
            0, normalizedFindRanges(heading, "অর্থনীতি").size
        )
        // TXT + HTML key paths agree.
        assertEquals(
            1, textFindMatches(heading, query).size
        )
        assertEquals(
            htmlFindNormalizeKey(query),
            htmlFindNormalizeKey("সমাজ-কর্ম")
        )
        assertTrue(
            htmlFindScript(query, backwards = false)
                .contains("normalize('NFC')")
        )
    }
}
