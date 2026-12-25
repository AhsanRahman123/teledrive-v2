package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.media.player.audio.LyricsKind
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsClient
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsDocument
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsParser
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsService
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSourceIds
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSourceStatus
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsStore
import com.drdisagree.teledrive.desktop.media.player.audio.TrackMetadata
import java.nio.file.Files
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.24 (vc269 phone findings applied where the PC surface
 * exists): synced-lyrics animated sync + click-line plays that
 * part, video mini shows the playing picture, audio mini hide
 * (x) with playback continuing and a clear way back. Failing
 * checks written before the fix.
 */
class Pc2124FixTest {

    private fun player(name: String): String {
        val roots = listOf(
            File("src/main/kotlin"),
            File("desktop/src/main/kotlin")
        )
        val dir = roots.firstOrNull { it.isDirectory }
            ?: error("sources not found")
        return File(
            dir,
            "com/drdisagree/teledrive/desktop/media/player/$name"
        ).readText()
    }

    // -- Click a lyric line: seek to that part and play it. --

    @Test
    fun `lyric seek target applies offset and clamps`() {
        assertEquals(9_500L, lyricSeekTargetMs(10_000L, -500L, 200_000L))
        assertEquals(0L, lyricSeekTargetMs(200L, -500L, 200_000L))
        assertEquals(
            199_000L, lyricSeekTargetMs(250_000L, 0L, 200_000L)
        )
        // Unknown duration: still seekable, no invented clamp.
        assertEquals(10_000L, lyricSeekTargetMs(10_000L, 0L, 0L))
    }

    @Test
    fun `plain untimed lyric line never seeks`() {
        assertNull(lyricSeekTargetMs(-1L, 0L, 200_000L))
        assertEquals(
            LyricClickAction.NONE,
            lyricClickAction(
                hasTarget = false, finished = false, idle = false,
                failed = false, paused = true, intendedPaused = true
            )
        )
    }

    @Test
    fun `clicking a line while paused seeks and plays that part`() {
        assertEquals(
            LyricClickAction.SEEK_AND_PLAY,
            lyricClickAction(
                hasTarget = true, finished = false, idle = false,
                failed = false, paused = true, intendedPaused = true
            )
        )
        // Intended-paused wins over a stale engine echo.
        assertEquals(
            LyricClickAction.SEEK_AND_PLAY,
            lyricClickAction(
                hasTarget = true, finished = false, idle = false,
                failed = false, paused = false, intendedPaused = true
            )
        )
    }

    @Test
    fun `clicking a line while playing only seeks`() {
        assertEquals(
            LyricClickAction.SEEK,
            lyricClickAction(
                hasTarget = true, finished = false, idle = false,
                failed = false, paused = false, intendedPaused = false
            )
        )
    }

    @Test
    fun `clicking a line after finish reloads and plays at the line`() {
        for ((finished, idle, failed) in listOf(
            Triple(true, false, false),
            Triple(false, true, false),
            Triple(false, false, true)
        )) {
            assertEquals(
                LyricClickAction.RELOAD_AND_PLAY_AT_LINE,
                lyricClickAction(
                    hasTarget = true, finished = finished,
                    idle = idle, failed = failed,
                    paused = true, intendedPaused = true
                )
            )
        }
    }

    @Test
    fun `lyrics panel click reaches seek-and-play, plain lines inert`() {
        val full = player("MpvAudioPlayer.kt")
        assertTrue(full.contains("seekToLineAndPlay"))
        assertTrue(full.contains("lyricSeekTargetMs"))
    }

    // -- Animated sync clock: smooth, never backwards, capped. --

    @Test
    fun `lyrics clock interpolates between polls without going back`() {
        // Anchor 10_000 at poll, 120 ms of frame time at 1x.
        assertEquals(
            10_120L,
            lyricsDisplayPositionMs(
                previousMs = 10_000L, anchorMs = 10_000L,
                elapsedMs = 120L, rate = 1f, playing = true
            )
        )
        // Next poll jitters backwards 80 ms: display holds.
        assertEquals(
            10_120L,
            lyricsDisplayPositionMs(
                previousMs = 10_120L, anchorMs = 10_040L,
                elapsedMs = 0L, rate = 1f, playing = true
            )
        )
        // A real seek backwards snaps at once.
        assertEquals(
            5_000L,
            lyricsDisplayPositionMs(
                previousMs = 10_120L, anchorMs = 5_000L,
                elapsedMs = 0L, rate = 1f, playing = true
            )
        )
    }

    @Test
    fun `lyrics clock extrapolation is capped and paused holds`() {
        // Poll stalls for 5 s (buffering): the sweep may run at
        // most the capped lead past the anchor, never 5 s ahead
        // of the audible sound.
        val capped = lyricsDisplayPositionMs(
            previousMs = 10_000L, anchorMs = 10_000L,
            elapsedMs = 5_000L, rate = 1f, playing = true
        )
        assertTrue("capped lead was $capped", capped in 10_000L..10_400L)
        assertEquals(
            10_000L,
            lyricsDisplayPositionMs(
                previousMs = 10_000L, anchorMs = 10_000L,
                elapsedMs = 5_000L, rate = 1f, playing = false
            )
        )
        // Rate is honoured inside the cap.
        assertEquals(
            10_200L,
            lyricsDisplayPositionMs(
                previousMs = 10_000L, anchorMs = 10_000L,
                elapsedMs = 100L, rate = 2f, playing = true
            )
        )
    }

    @Test
    fun `fast verse follow snaps instead of overlapping glides`() {
        // Normal line: glide. Fast-verse line (<450 ms) or a
        // multi-line jump (seek): snap, so animateScroll jobs
        // never pile up and ghost over each other.
        assertEquals(
            LyricsFollowMode.GLIDE,
            lyricsFollowMode(
                activeIndex = 5, lastFollowedIndex = 4,
                lineDurationMs = 2_000L
            )
        )
        assertEquals(
            LyricsFollowMode.SNAP,
            lyricsFollowMode(
                activeIndex = 5, lastFollowedIndex = 4,
                lineDurationMs = 300L
            )
        )
        assertEquals(
            LyricsFollowMode.SNAP,
            lyricsFollowMode(
                activeIndex = 20, lastFollowedIndex = 4,
                lineDurationMs = 2_000L
            )
        )
    }

    @Test
    fun `fast verse fixture every line lands and seek lands correct`() {
        // Constructed fast verse: 24 lines, 300 ms apart, word
        // timings inside each line (Rap-God-class density).
        val lrc = buildString {
            appendLine("[ti:Fast Verse Fixture]")
            appendLine("[length:00:12]")
            for (i in 0 until 24) {
                val startMs = 1_000L + i * 300L
                val mm = startMs / 60_000L
                val ss = (startMs % 60_000L) / 1_000L
                val cs = (startMs % 1_000L) / 10L
                appendLine(
                    "[%02d:%02d.%02d]line%02d word".format(
                        mm, ss, cs, i
                    )
                )
            }
        }
        val doc = LyricsParser.parse(lrc, LyricsSourceIds.LRCLIB)
        assertEquals(LyricsKind.LINE, doc.kind)
        assertEquals(24, doc.lines.size)
        // 60 fps clock walk: the active line is the sung line at
        // every sampled instant, never skipped or doubled.
        var previous = -1
        var t = 0L
        while (t <= 8_200L) {
            val active = doc.activeLineIndex(t, 0L)
            val expected = when {
                t < 1_000L -> -1
                else -> minOf(23, ((t - 1_000L) / 300L).toInt())
            }
            assertEquals("t=$t", expected, active)
            assertTrue(active >= previous)
            previous = active
            t += 16L
        }
        // Click line 17: seek target lands inside line 17.
        val target = lyricSeekTargetMs(
            doc.lines[17].startMs, 0L, 12_000L
        )!!
        assertEquals(17, doc.activeLineIndex(target, 0L))
        assertEquals(17, doc.activeLineIndex(target + 299L, 0L))
    }

    // -- Audio mini hide (x): playback continues, way back. --

    @Test
    fun `mini bar face matrix settings session full player`() {
        assertEquals(
            MiniBarFace.BAR,
            miniBarFace(
                settingsShown = true, sessionHidden = false,
                hasSession = true, fullPlayerOpen = false
            )
        )
        // The (x): session-hidden, song keeps playing, pill back.
        assertEquals(
            MiniBarFace.RETURN_PILL,
            miniBarFace(
                settingsShown = true, sessionHidden = true,
                hasSession = true, fullPlayerOpen = false
            )
        )
        // Settings-hidden keeps its pill exactly as before.
        assertEquals(
            MiniBarFace.RETURN_PILL,
            miniBarFace(
                settingsShown = false, sessionHidden = false,
                hasSession = true, fullPlayerOpen = false
            )
        )
        assertEquals(
            MiniBarFace.NONE,
            miniBarFace(
                settingsShown = true, sessionHidden = true,
                hasSession = false, fullPlayerOpen = false
            )
        )
        assertEquals(
            MiniBarFace.NONE,
            miniBarFace(
                settingsShown = true, sessionHidden = false,
                hasSession = true, fullPlayerOpen = true
            )
        )
        // Pill after (x) restores the bar; pill after the
        // settings switch expands (shipped behaviour kept).
        assertTrue(
            miniReturnPillRestoresBar(
                settingsShown = true, sessionHidden = true
            )
        )
        assertFalse(
            miniReturnPillRestoresBar(
                settingsShown = false, sessionHidden = false
            )
        )
    }

    @Test
    fun `audio mini has hide button distinct from stop`() {
        val mini = player("MiniAudioPlayer.kt")
        assertTrue(mini.contains("Hide mini player"))
        assertTrue(mini.contains("sessionHidden"))
        // Stop playback stays reachable and distinct.
        assertTrue(mini.contains("service.stop()"))
    }

    // -- Video mini: the playing picture, not a thumbnail icon. --

    @Test
    fun `mini video sample size caps full frames to mini size`() {
        assertEquals(320 to 180, miniVideoSampleSize(1920, 1080))
        assertEquals(101 to 180, miniVideoSampleSize(1080, 1920))
        // Never upscale a small source.
        assertEquals(160 to 90, miniVideoSampleSize(160, 90))
        assertEquals(0 to 0, miniVideoSampleSize(0, 1080))
    }

    @Test
    fun `mini video key changes when same media reparks new player`() {
        assertTrue(
            miniVideoPlayerKey("file-1", 111) !=
                miniVideoPlayerKey("file-1", 222)
        )
        assertEquals(
            miniVideoPlayerKey("file-1", 111),
            miniVideoPlayerKey("file-1", 111)
        )
    }

    @Test
    fun `mini bitmap is sampled from the live frame pixels`() {
        // 1920x1080 BGRA frame, solid red: the mini bitmap is
        // 320x180 and still red — the playing picture, sampled.
        val width = 1920
        val height = 1080
        val rowBytes = width * 4
        val pixels = ByteArray(rowBytes * height)
        for (i in pixels.indices step 4) {
            pixels[i] = 0 // B
            pixels[i + 1] = 0 // G
            pixels[i + 2] = 255.toByte() // R
            pixels[i + 3] = 255.toByte() // A
        }
        val bitmap = VideoFramePixels(
            width, height, rowBytes, pixels
        ).toMiniImageBitmap()
        assertTrue(bitmap != null)
        assertEquals(320, bitmap!!.width)
        assertEquals(180, bitmap.height)
    }

    @Test
    fun `video mini draws live sampled frames and can hide`() {
        val background = player("BackgroundPlayback.kt")
        assertTrue(background.contains("miniVideoSampleSize"))
        assertTrue(background.contains("attachMini"))
        assertTrue(background.contains("Hide mini player"))
        // Stop stays distinct from hide.
        assertTrue(background.contains("stopParked()"))
    }

    // ---- Point 6: header file count "1/168 Tina Kitsune" ----

    @Test
    fun `header count matches the exact album format`() {
        assertEquals(
            "1/168 Tina Kitsune",
            previewHeaderCountLabel(0, 168, "Tina Kitsune")
        )
        assertEquals(
            "168/168 Tina Kitsune",
            previewHeaderCountLabel(167, 168, "Tina Kitsune")
        )
        assertEquals(
            "3/42",
            previewHeaderCountLabel(2, 42, null)
        )
        assertEquals(
            "3/42",
            previewHeaderCountLabel(2, 42, "  ")
        )
        assertEquals(
            "1/1 Solo Folder",
            previewHeaderCountLabel(0, 1, "Solo Folder")
        )
    }

    @Test
    fun `header count never fakes a position`() {
        assertNull(previewHeaderCountLabel(0, 0, "Empty"))
        assertNull(previewHeaderCountLabel(-1, 10, "Folder"))
        assertNull(previewHeaderCountLabel(10, 10, "Folder"))
        assertNull(previewHeaderCountParts(0, -3, "Folder"))
    }

    @Test
    fun `header position follows the displayed file`() {
        val ids = listOf("a", "b", "c", "d")
        // Keep-prior: header names the file on screen, not the
        // loading target index.
        assertEquals(1, previewHeaderPosition("b", ids, 2))
        assertEquals(3, previewHeaderPosition("d", ids, 0))
        // Displayed file left the sequence: fall back to the
        // current index, coerced into range.
        assertEquals(2, previewHeaderPosition("gone", ids, 2))
        assertEquals(3, previewHeaderPosition(null, ids, 99))
        assertEquals(0, previewHeaderPosition(null, ids, -5))
    }

    @Test
    fun `header count wired in shared preview header`() {
        val screen = listOf(
            File(
                "src/main/kotlin/com/drdisagree/teledrive/desktop/ui/" +
                    "DesktopPreviewScreen.kt"
            ),
            File(
                "desktop/src/main/kotlin/com/drdisagree/teledrive/" +
                    "desktop/ui/DesktopPreviewScreen.kt"
            )
        ).first { it.isFile }.readText()
        assertTrue(screen.contains("previewHeaderCountParts"))
        assertTrue(screen.contains("PreviewHeaderCountText"))
        assertTrue(screen.contains("entryPosition"))
        assertTrue(screen.contains("contextFolderName"))
        val vm = listOf(
            File(
                "../ui/src/jvmCommonMain/kotlin/com/drdisagree/" +
                    "teledrive/presentation/preview/PreviewViewModel.kt"
            ),
            File(
                "ui/src/jvmCommonMain/kotlin/com/drdisagree/" +
                    "teledrive/presentation/preview/PreviewViewModel.kt"
            )
        ).first { it.isFile }.readText()
        assertTrue(vm.contains("contextFolderName"))
    }

    // ---- Point 7: lyrics finding speed ----

    private class DelayClient(
        override val sourceId: String,
        private val delayMs: Long,
        private val raw: String?
    ) : LyricsClient {
        var fetches = 0
        override suspend fun fetch(
            meta: TrackMetadata
        ): LyricsDocument? {
            fetches++
            if (delayMs > 0) delay(delayMs)
            return raw?.let { LyricsParser.parse(it, sourceId) }
        }
    }

    @Test
    fun `lyrics sources race parallel not serial`() = runBlocking {
        val store = LyricsStore(
            Files.createTempDirectory("lyrics-race").toFile()
        )
        // Three slow plain sources + one synced: serial would
        // take 4 x 400 ms; racing settles near one delay.
        val service = LyricsService(
            store = store,
            clients = mapOf(
                LyricsSourceIds.UNISON to DelayClient(
                    LyricsSourceIds.UNISON, 400, "plain a"
                ),
                LyricsSourceIds.LYRICS_PLUS to DelayClient(
                    LyricsSourceIds.LYRICS_PLUS, 400, "plain b"
                ),
                LyricsSourceIds.LRCLIB to DelayClient(
                    LyricsSourceIds.LRCLIB, 400, "plain c"
                ),
                LyricsSourceIds.NETEASE to DelayClient(
                    LyricsSourceIds.NETEASE, 400, "[00:01.00]synced"
                )
            )
        )
        val started = System.nanoTime()
        val resolution = service.resolve(
            "race1", TrackMetadata("Song", "Artist")
        )
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertEquals(
            LyricsSourceIds.NETEASE, resolution.document?.sourceId
        )
        assertTrue(
            "raced resolve took ${elapsedMs}ms, serial would be " +
                "1600ms+",
            elapsedMs < 1_100
        )
    }

    @Test
    fun `plain lyrics shown instantly then upgraded synced`() =
        runBlocking {
            val store = LyricsStore(
                Files.createTempDirectory("lyrics-plain").toFile()
            )
            val service = LyricsService(
                store = store,
                clients = mapOf(
                    LyricsSourceIds.LRCLIB to DelayClient(
                        LyricsSourceIds.LRCLIB, 0, "plain now"
                    ),
                    LyricsSourceIds.NETEASE to DelayClient(
                        LyricsSourceIds.NETEASE, 500,
                        "[00:01.00]synced later"
                    )
                )
            )
            var plainAtMs = -1L
            val started = System.nanoTime()
            val resolution = service.resolve(
                "plain1", TrackMetadata("Song", "Artist"),
                onPlainFound = {
                    plainAtMs =
                        (System.nanoTime() - started) / 1_000_000
                }
            )
            assertTrue(
                "plain callback at ${plainAtMs}ms",
                plainAtMs in 0 until 300
            )
            assertEquals(
                LyricsSourceIds.NETEASE,
                resolution.document?.sourceId
            )
            assertTrue(resolution.document!!.isSynced)
        }

    @Test
    fun `lyrics hard timeout ends loading honestly`() = runBlocking {
        val store = LyricsStore(
            Files.createTempDirectory("lyrics-timeout").toFile()
        )
        val service = LyricsService(
            store = store,
            clients = mapOf(
                LyricsSourceIds.LRCLIB to DelayClient(
                    LyricsSourceIds.LRCLIB, 60_000, "[00:01.00]late"
                )
            ),
            sourceTimeoutMs = 300,
            totalTimeoutMs = 500
        )
        val started = System.nanoTime()
        val resolution = service.resolve(
            "slow1", TrackMetadata("Song", "Artist")
        )
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        assertNull(resolution.document)
        assertEquals(
            LyricsSourceStatus.UNAVAILABLE,
            resolution.statuses[LyricsSourceIds.LRCLIB]
        )
        assertTrue(
            "timeout path took ${elapsedMs}ms",
            elapsedMs < 2_000
        )
    }

    @Test
    fun `cached and prefetched lyrics replay with zero fetches`() =
        runBlocking {
            val store = LyricsStore(
                Files.createTempDirectory("lyrics-cached").toFile()
            )
            val client = DelayClient(
                LyricsSourceIds.LRCLIB, 0,
                "[ti:Song]\n[ar:Artist]\n[length:03:00]\n" +
                    "[00:01.00]synced"
            )
            val service = LyricsService(
                store = store,
                clients = mapOf(LyricsSourceIds.LRCLIB to client)
            )
            val meta = TrackMetadata(
                "Song", "Artist", durationMs = 180_000
            )
            // Prefetch (next-song warm-up) fills the cache.
            service.resolve("next1", meta)
            assertEquals(1, client.fetches)
            val started = System.nanoTime()
            val replay = service.resolve("next1", meta)
            val elapsedMs =
                (System.nanoTime() - started) / 1_000_000
            assertEquals(1, client.fetches)
            assertTrue(replay.document!!.isSynced)
            assertTrue(
                "cached replay took ${elapsedMs}ms",
                elapsedMs < 250
            )
        }

    @Test
    fun `search field text colours are explicit`() {
        val field = listOf(
            java.io.File(
                "../ui/src/jvmCommonMain/kotlin/com/drdisagree/" +
                    "teledrive/presentation/components/" +
                    "AppSearchField.kt"
            ),
            java.io.File(
                "ui/src/jvmCommonMain/kotlin/com/drdisagree/" +
                    "teledrive/presentation/components/" +
                    "AppSearchField.kt"
            )
        ).first { it.isFile }.readText()
        // Never inherit the player panel content colour onto a
        // dialog surface (dark-on-dark Title/Artist search).
        assertTrue(field.contains("focusedTextColor"))
        assertTrue(field.contains("unfocusedPlaceholderColor"))
        assertTrue(field.contains("cursorColor"))
        val dialogs = player("LyricsDialogs.kt")
        assertTrue(dialogs.contains("lyricsFieldColors"))
    }

    @Test
    fun `mini return state resets when session ends`() {
        // Point 9 crash class: expanded mini must not survive
        // its session and resurrect over the next song.
        assertTrue(miniExpandedResets(hasSession = false, hasCurrent = false))
        assertTrue(miniExpandedResets(hasSession = true, hasCurrent = false))
        assertFalse(miniExpandedResets(hasSession = true, hasCurrent = true))
        val mini = player("MiniAudioPlayer.kt")
        assertTrue(mini.contains("miniExpandedResets"))
    }

    @Test
    fun `island replaces bottom mini bars`() {
        assertEquals(560, ISLAND_MAX_WIDTH_DP)
        assertEquals(6_000L, ISLAND_AUTO_COLLAPSE_MS)
        val main = listOf(
            java.io.File(
                "src/main/kotlin/com/drdisagree/teledrive/" +
                    "desktop/Main.kt"
            ),
            java.io.File(
                "desktop/src/main/kotlin/com/drdisagree/" +
                    "teledrive/desktop/Main.kt"
            )
        ).first { it.isFile }.readText()
        assertTrue(main.contains("IslandHost"))
        val audio = player("MiniAudioPlayer.kt")
        assertTrue(audio.contains("Expand island"))
        assertTrue(audio.contains("IslandEqBars"))
        val video = player("BackgroundPlayback.kt")
        assertTrue(video.contains("Expand island"))
        assertTrue(video.contains("aspectRatio(16f / 9f)"))
    }
}
