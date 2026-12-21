package com.drdisagree.teledrive.desktop

import com.drdisagree.teledrive.core.media.MediaByteSource
import com.drdisagree.teledrive.desktop.media.MediaStreamServer
import com.drdisagree.teledrive.desktop.media.player.LoopMode
import com.drdisagree.teledrive.desktop.media.player.PlayerControlPreferences
import com.drdisagree.teledrive.desktop.media.player.PlayerControlPreferencesStore
import com.drdisagree.teledrive.desktop.media.player.shouldReissuePlay
import com.drdisagree.teledrive.desktop.media.player.shouldTreatAsFinished
import com.drdisagree.teledrive.desktop.ui.ShareAction
import com.drdisagree.teledrive.desktop.ui.shareActionFor
import com.drdisagree.teledrive.domain.model.PlayerBackingStrength
import com.drdisagree.teledrive.domain.model.PlayerIconColor
import com.drdisagree.teledrive.domain.model.PlayerTheme
import com.drdisagree.teledrive.domain.model.compositeArgbOver
import com.drdisagree.teledrive.domain.model.argbContrastRatio
import com.drdisagree.teledrive.domain.model.playerChromeTokens
import java.net.Socket
import java.net.URL
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.prefs.Preferences
import kotlinx.coroutines.delay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.7 slice A (video + player settings), Pranto's 2.1.6 verdict:
 * small MP4 ~18s Preparing, switch ~30s with a fake progress bar,
 * pause that won't resume, customisation for show, brightness not
 * persistent, two loop buttons, Share demanding a download.
 */
class VideoFix217Test {

    /**
     * Source whose reads at position 0 stall (bytes not downloaded
     * yet) while other positions answer at once — the moov-at-tail
     * small MP4. v1 semantics (restored 2026-12-19): connections
     * serialize behind the read lock and every response completes
     * whole; no probe jumps the queue by cancelling the main read.
     */
    private class StalledMainSource(
        private val size: Long,
        private val stallMs: Long
    ) : MediaByteSource {
        @Volatile var closed = false
        @Volatile var sizeCalls = 0
        override suspend fun size(): Long {
            sizeCalls++
            return size
        }

        override suspend fun read(position: Long, count: Int): ByteArray {
            if (position == 0L) delay(stallMs) // main reader: starved
            val n = minOf(count.toLong(), size - position).toInt()
            if (n <= 0) return ByteArray(0)
            return ByteArray(n) { 0x2A }
        }

        override fun close() {
            closed = true
        }
    }

    private fun openRange(url: String, range: String): java.io.InputStream {
        val parsed = URL(url)
        val socket = Socket(parsed.host, parsed.port)
        socket.soTimeout = 20_000
        socket.getOutputStream().write(
            ("GET ${parsed.path} HTTP/1.1\r\nHost: ${parsed.host}:${parsed.port}\r\n" +
                "Range: $range\r\nConnection: close\r\n\r\n")
                .toByteArray(Charsets.US_ASCII)
        )
        socket.getOutputStream().flush()
        val input = socket.getInputStream().buffered()
        val header = StringBuilder()
        var matched = 0
        while (matched < 4) {
            val byte = input.read()
            check(byte >= 0) { "stream closed before headers" }
            header.append(byte.toChar())
            matched = when {
                matched == 0 && byte == '\r'.code -> 1
                matched == 1 && byte == '\n'.code -> 2
                matched == 2 && byte == '\r'.code -> 3
                matched == 3 && byte == '\n'.code -> 4
                byte == '\r'.code -> 1
                else -> 0
            }
        }
        check(header.contains("206")) { "expected 206, got: $header" }
        return if (header.contains("chunked", ignoreCase = true)) {
            ChunkedInputStream(input)
        } else {
            input
        }
    }

    private class ChunkedInputStream(
        private val raw: java.io.InputStream
    ) : java.io.InputStream() {
        private var remainingInChunk = 0
        private var finished = false

        override fun read(): Int {
            val one = ByteArray(1)
            val n = read(one, 0, 1)
            return if (n < 0) -1 else one[0].toInt() and 0xFF
        }

        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            if (finished) return -1
            if (remainingInChunk == 0) {
                val sizeLine = readLine() ?: run {
                    finished = true
                    return -1
                }
                remainingInChunk = sizeLine.trim()
                    .substringBefore(';').toIntOrNull(16) ?: 0
                if (remainingInChunk == 0) {
                    while (true) {
                        val trailer = readLine()
                        if (trailer.isNullOrEmpty()) break
                    }
                    finished = true
                    return -1
                }
            }
            val toRead = minOf(length, remainingInChunk)
            val n = raw.read(buffer, offset, toRead)
            if (n < 0) {
                finished = true
                return -1
            }
            remainingInChunk -= n
            if (remainingInChunk == 0) readLine()
            return n
        }

        private fun readLine(): String? {
            val line = StringBuilder()
            while (true) {
                val byte = raw.read()
                if (byte < 0) return if (line.isEmpty()) null else line.toString()
                if (byte == '\n'.code) {
                    return line.toString().trimEnd('\r')
                }
                line.append(byte.toChar())
            }
        }

        override fun close() = raw.close()
    }

    @Test
    fun `probe and main both complete whole serialized as v1`() {
        val server = MediaStreamServer()
        val size = 4L * 1024 * 1024
        val source = StalledMainSource(size, stallMs = 3_000)
        val url = server.serve("movie", "movie.mp4", "video/mp4") { source }
        val pool = Executors.newFixedThreadPool(2)
        try {
            // Prime: serving alone resolves the source (download starts
            // in parallel with engine start, not after first request).
            val deadline = System.currentTimeMillis() + 2_000
            while (source.sizeCalls == 0 &&
                System.currentTimeMillis() < deadline
            ) {
                Thread.sleep(10)
            }
            assertTrue("serve primes the source", source.sizeCalls > 0)

            val main = openRange(url, "bytes=0-")
            val mainDrain = pool.submit<Long> {
                main.use { input ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        total += read
                    }
                    total
                }
            }
            Thread.sleep(300) // main reader is inside its stall
            val probe = openRange(url, "bytes=${size - 4096}-")
            val probeBytes = probe.use { it.readBytes().size }
            assertEquals(4096, probeBytes)
            // The main response was never truncated by the probe.
            assertEquals(size, mainDrain.get(15, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
            server.stop()
        }
    }

    @Test
    fun `shutdown closes the source at once, not after the last read`() {
        val server = MediaStreamServer()
        val size = 4L * 1024 * 1024
        val source = StalledMainSource(size, stallMs = 30_000)
        val url = server.serve("movie", "movie.mp4", "video/mp4") { source }
        val pool = Executors.newFixedThreadPool(1)
        try {
            val main = openRange(url, "bytes=0-")
            val drain = pool.submit<Long> {
                main.use { input ->
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        total += read
                    }
                    total
                }
            }
            Thread.sleep(300) // read is starved inside the source
            server.shutdownStream("movie")
            // The download must stop now — the next video must not
            // compete with this one's still-pulling download.
            val deadline = System.currentTimeMillis() + 2_000
            while (!source.closed && System.currentTimeMillis() < deadline) {
                Thread.sleep(10)
            }
            assertTrue("source closed immediately on shutdown", source.closed)
            drain.get(10, TimeUnit.SECONDS)
        } finally {
            pool.shutdownNow()
            server.stop()
        }
    }

    @Test
    fun `every chrome combination keeps panel pole and exact tint`() {
        // 2.1.11: panel pole is the theme's, never flipped for
        // tint contrast; the tint is exact; text is neutral.
        // Full matrix + readability: PlayerChromeTokensTest.
        val customs = listOf<Long?>(null, 0xFFE5484DL, 0xFF4F86F7L, 0xFF3FA34DL)
        for (theme in PlayerTheme.entries) {
            for (icon in PlayerIconColor.entries) {
                for (backing in PlayerBackingStrength.entries) {
                    for (appDark in listOf(true, false)) {
                        for (custom in customs) {
                            val tokens = playerChromeTokens(
                                theme, icon, custom, backing, appDark
                            )
                            val expectedPanel = when (theme) {
                                PlayerTheme.DARK -> 0xFF000000L
                                PlayerTheme.LIGHT -> 0xFFFFFFFFL
                                PlayerTheme.AUTO,
                                PlayerTheme.TRANSPARENT ->
                                    if (appDark) 0xFF000000L
                                    else 0xFFFFFFFFL
                            }
                            assertEquals(
                                "$theme/$icon/$backing/$appDark/$custom",
                                expectedPanel, tokens.backingArgb
                            )
                            if (custom != null) {
                                assertEquals(custom, tokens.tintArgb)
                                assertEquals(custom, tokens.accentArgb)
                            }
                            assertTrue(
                                tokens.textArgb == 0xFF000000L ||
                                    tokens.textArgb == 0xFFFFFFFFL
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `each customisation control visibly changes the tokens`() {
        val base = playerChromeTokens(
            PlayerTheme.DARK, PlayerIconColor.THEME_DEFAULT, null,
            PlayerBackingStrength.SOFT, appDark = true
        )
        val light = playerChromeTokens(
            PlayerTheme.LIGHT, PlayerIconColor.THEME_DEFAULT, null,
            PlayerBackingStrength.SOFT, appDark = true
        )
        assertTrue("theme changes backing", base.backingArgb != light.backingArgb)
        assertTrue("theme changes tint", base.tintArgb != light.tintArgb)

        val strong = playerChromeTokens(
            PlayerTheme.DARK, PlayerIconColor.THEME_DEFAULT, null,
            PlayerBackingStrength.STRONG, appDark = true
        )
        assertTrue(
            "backing strength changes alpha",
            strong.backingAlpha > base.backingAlpha
        )

        val transparent = playerChromeTokens(
            PlayerTheme.TRANSPARENT, PlayerIconColor.THEME_DEFAULT, null,
            PlayerBackingStrength.STRONG, appDark = true
        )
        assertTrue(
            "transparent is visibly lighter than strong",
            transparent.backingAlpha < strong.backingAlpha
        )
        val transparentSoft = playerChromeTokens(
            PlayerTheme.TRANSPARENT, PlayerIconColor.THEME_DEFAULT, null,
            PlayerBackingStrength.SOFT, appDark = true
        )
        assertTrue(
            "backing strength still works under Transparent",
            transparent.backingAlpha > transparentSoft.backingAlpha
        )

        val autoDark = playerChromeTokens(
            PlayerTheme.AUTO, PlayerIconColor.THEME_DEFAULT, null,
            PlayerBackingStrength.SOFT, appDark = true
        )
        val autoLight = playerChromeTokens(
            PlayerTheme.AUTO, PlayerIconColor.THEME_DEFAULT, null,
            PlayerBackingStrength.SOFT, appDark = false
        )
        assertTrue("auto follows app theme", autoDark.backingArgb != autoLight.backingArgb)

        // Custom colour that reads is kept exactly; black/white chips
        // (custom cleared) resolve to black/white where readable.
        val custom = playerChromeTokens(
            PlayerTheme.DARK, PlayerIconColor.THEME_DEFAULT, 0xFFF4A62AL,
            PlayerBackingStrength.STRONG, appDark = true
        )
        assertEquals(0xFFF4A62AL, custom.tintArgb)
        assertFalse(custom.tintSubstituted)
    }

    @Test
    fun `brightness set to zero persists across restarts`() {
        val node = Preferences.userRoot()
            .node("com/drdisagree/teledrive/test-${UUID.randomUUID()}")
        try {
            assertEquals(
                "never set = -1",
                -1,
                PlayerControlPreferencesStore.load(node, null).brightness
            )
            PlayerControlPreferencesStore.save(
                node,
                PlayerControlPreferences(brightness = 0)
            )
            assertEquals(
                "0% stays 0%",
                0,
                PlayerControlPreferencesStore.load(node, null).brightness
            )
            // An unrelated full save carrying the live value keeps it.
            PlayerControlPreferencesStore.save(
                node,
                PlayerControlPreferences(brightness = 0, volume = 80)
            )
            assertEquals(
                0,
                PlayerControlPreferencesStore.load(node, null).brightness
            )
        } finally {
            node.removeNode()
        }
    }

    @Test
    fun `loop button cycles off all one off`() {
        assertEquals(LoopMode.ALL, LoopMode.OFF.next())
        assertEquals(LoopMode.ONE, LoopMode.ALL.next())
        assertEquals(LoopMode.OFF, LoopMode.ONE.next())
        assertEquals(LoopMode.OFF, LoopMode.of(repeatAll = false, repeatOne = false))
        assertEquals(LoopMode.ALL, LoopMode.of(repeatAll = true, repeatOne = false))
        assertEquals(LoopMode.ONE, LoopMode.of(repeatAll = false, repeatOne = true))
    }

    @Test
    fun `share always copies the link, never demands a download`() {
        assertEquals(
            ShareAction.COPY_LINK,
            shareActionFor("https://t.me/c/123/456")
        )
        assertEquals(ShareAction.LINK_UNAVAILABLE, shareActionFor(null))
        assertEquals(ShareAction.LINK_UNAVAILABLE, shareActionFor(""))
    }

    @Test
    fun `unmet play intent reissues once, buffering does not`() {
        assertTrue(
            shouldReissuePlay(
                intendedPlaying = true, enginePlaying = false,
                finished = false, buffering = false,
                msSinceIntent = 2_500, alreadyReissued = false
            )
        )
        assertFalse(
            shouldReissuePlay(
                intendedPlaying = true, enginePlaying = false,
                finished = false, buffering = true,
                msSinceIntent = 2_500, alreadyReissued = false
            )
        )
        assertFalse(
            shouldReissuePlay(
                intendedPlaying = true, enginePlaying = false,
                finished = false, buffering = false,
                msSinceIntent = 2_500, alreadyReissued = true
            )
        )
        assertFalse(
            shouldReissuePlay(
                intendedPlaying = false, enginePlaying = false,
                finished = false, buffering = false,
                msSinceIntent = 2_500, alreadyReissued = false
            )
        )
    }
}

class SliderAndEnd217Test {
    @org.junit.Test fun sliderFillIsExact() {
        org.junit.Assert.assertEquals(
            0f,
            com.drdisagree.teledrive.desktop.media.player
                .sliderFillFraction(0f, 0f, 100f),
            0.0001f
        )
        org.junit.Assert.assertEquals(
            1f,
            com.drdisagree.teledrive.desktop.media.player
                .sliderFillFraction(100f, 0f, 100f),
            0.0001f
        )
        org.junit.Assert.assertEquals(
            0.5f,
            com.drdisagree.teledrive.desktop.media.player
                .sliderFillFraction(50f, 0f, 100f),
            0.0001f
        )
    }

    @org.junit.Test fun finishedWatchdogDecision() {
        val f = ::shouldTreatAsFinished
        org.junit.Assert.assertTrue(f(60_000, 60_000, true, false, false))
        org.junit.Assert.assertFalse(f(30_000, 60_000, true, false, false))
        org.junit.Assert.assertFalse(f(60_000, 60_000, false, false, false))
        org.junit.Assert.assertFalse(f(60_000, 60_000, true, true, false))
        org.junit.Assert.assertFalse(f(60_000, 60_000, true, false, true))
        org.junit.Assert.assertFalse(f(0, 0, true, false, false))
    }
}
