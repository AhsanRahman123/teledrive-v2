package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.core.media.StreamProgress
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsMatch
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsParser
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSearchHit
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSourceIds
import com.drdisagree.teledrive.desktop.media.player.audio.TrackMetadata
import com.drdisagree.teledrive.desktop.media.player.audio.audioPrimeReady
import java.net.HttpURLConnection
import java.net.URL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice C 2026-12-24: LIFE recordings (320 kbps mono MP3, 6:09,
 * ID3+Info, no TLEN, no stored duration) sat on Loading 0:00
 * with duration shown, then a bounded could-not-load. Start
 * fixes pinned here: audio main reader carries exact
 * Content-Length (no EOF size probe stealing the download
 * window), video main reader stays chunked (locked), the
 * prime threshold only counts head-window bytes, and a
 * recording-stamp title never auto-matches catalogue lyrics
 * ("Life – Tobu" junk). Byte-source window restore is pinned
 * in shared Pc2116ProbeRestoreTest.
 */
class Pc2116AudioStartTest {

    private fun source(size: Long) = object : MediaByteSource {
        override suspend fun size(): Long = size
        override suspend fun read(position: Long, count: Int): ByteArray {
            val n = minOf(count.toLong(), size - position).toInt()
            return if (n <= 0) ByteArray(0) else ByteArray(n) { 0x2A }
        }
        override fun close() {}
    }

    @Test
    fun `audio main reader exact length, video main reader chunked`() {
        val size = 14_766_919L // LIFE-shaped
        val server = MediaStreamServer()
        try {
            val audioUrl = server.serve(
                "life", "LIFE 2025-02-13 02.52.54.mp3", "audio/mpeg"
            ) { source(size) }
            val audio = URL(audioUrl).openConnection() as HttpURLConnection
            audio.connectTimeout = 5_000; audio.readTimeout = 15_000
            audio.setRequestProperty("Range", "bytes=0-")
            assertEquals(206, audio.responseCode)
            assertEquals(
                "audio main reader tells demuxer true size",
                size, audio.contentLengthLong
            )
            assertNull(
                "audio main reader never chunked",
                audio.getHeaderField("Transfer-Encoding")
            )
            assertEquals(
                "bytes 0-${size - 1}/$size",
                audio.getHeaderField("Content-Range")
            )
            // Head bytes arrive whole and in order (start path).
            val head = audio.inputStream.use { it.readNBytes(1024 * 1024) }
            assertEquals(1024 * 1024, head.size)
            audio.disconnect()

            val videoUrl = server.serve(
                "movie", "movie.mp4", "video/mp4"
            ) { source(size) }
            val video = URL(videoUrl).openConnection() as HttpURLConnection
            video.connectTimeout = 5_000; video.readTimeout = 15_000
            video.setRequestProperty("Range", "bytes=0-")
            assertEquals(206, video.responseCode)
            assertEquals(
                "video main reader stays chunked (locked)",
                "chunked", video.getHeaderField("Transfer-Encoding")
            )
            video.disconnect()
        } finally {
            server.stop()
        }
    }

    @Test
    fun `prime threshold counts head window only`() {
        fun progress(
            downloaded: Long, offset: Long = 0L,
            total: Long = 14_766_919L, completed: Boolean = false
        ) = StreamProgress(downloaded, total, offset, true, completed)

        assertFalse(audioPrimeReady(progress(0L)))
        assertFalse(audioPrimeReady(progress(512L * 1024L)))
        assertTrue(audioPrimeReady(progress(1024L * 1024L)))
        // Tail-parked prefix is not a head prime, however large.
        assertFalse(
            audioPrimeReady(progress(4L * 1024L * 1024L, offset = 14_000_000L))
        )
        assertTrue(audioPrimeReady(progress(0L, completed = true)))
        // Small file whole below threshold is ready.
        assertTrue(
            audioPrimeReady(progress(300_000L, total = 300_000L))
        )
        // No information never blocks a start.
        assertTrue(audioPrimeReady(null))
    }

    @Test
    fun `recording stamp title never matches catalogue lyrics`() {
        val meta = TrackMetadata.fromFileName(
            "LIFE 2025-02-13 02.52.54.mp3", durationMs = 368_000L
        )
        val junk = LyricsParser.parse(
            "[ti:Life]\n[ar:Tobu]\n[00:01.00]Everything changes",
            LyricsSourceIds.QQ
        )
        assertFalse(
            "Tobu Life must not dress a LIFE recording",
            LyricsMatch.validate(meta, junk).accepted
        )
        assertTrue(
            LyricsMatch.hitScore(
                meta,
                LyricsSearchHit(
                    sourceId = LyricsSourceIds.QQ,
                    title = "Life", artist = "Tobu", durationMs = 0L
                )
            ) < 0
        )
        assertTrue(
            LyricsMatch.isRecordingStampTitle("LIFE 2025-02-13 02.52.54")
        )
        assertFalse(LyricsMatch.isRecordingStampTitle("Life"))
        assertFalse(LyricsMatch.isRecordingStampTitle("Gasoline"))
    }
}
