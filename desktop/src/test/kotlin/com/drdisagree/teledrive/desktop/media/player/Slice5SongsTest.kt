package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.desktop.media.player.audio.AudioSwitchOutcome
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsClient
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsDocument
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsParser
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSearchDecision
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSearchPolicy
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsService
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSettledVerdict
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsSourceIds
import com.drdisagree.teledrive.desktop.media.player.audio.LyricsStore
import com.drdisagree.teledrive.desktop.media.player.audio.PreviousAction
import com.drdisagree.teledrive.desktop.media.player.audio.TrackMetadata
import com.drdisagree.teledrive.desktop.media.player.audio.audioPreviousAction
import com.drdisagree.teledrive.desktop.media.player.mpv.RepeatMode
import com.drdisagree.teledrive.desktop.media.player.mpv.mpvLoadCommands
import com.drdisagree.teledrive.desktop.media.player.mpv.mpvRecoverCommands
import com.drdisagree.teledrive.desktop.window.PreviewSwitchKeys
import com.drdisagree.teledrive.desktop.window.SwitchKeyOutcome
import com.drdisagree.teledrive.desktop.window.switchKeyConsumed
import com.drdisagree.teledrive.desktop.window.switchKeyDirection
import java.awt.event.KeyEvent
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice 5 (songs): D11/D37 streamed switch lands paused, D10 W/E
 * dead on songs, D12/D43 lyrics re-search. Failing-first pins for
 * the three seams; the engine itself is absent here, so the mpv
 * command plans and the service/policy logic are pinned pure.
 */
class Slice5SongsTest {

    // -- D11/D37: every load path states its pause intent. --

    @Test
    fun `single load autoplay clears a carried pause`() {
        // The D37 shape: pause the current song, switch to a
        // streamed song (single load, no preload), mpv pause
        // carried across loadfile and the new song sat paused.
        val commands = mpvLoadCommands(
            mrl = "http://127.0.0.1/stream", startMs = 0L, autoplay = true
        )
        assertEquals(
            listOf(
                listOf("loadfile", "http://127.0.0.1/stream", "replace"),
                listOf("set", "pause", "no")
            ),
            commands
        )
    }

    @Test
    fun `single load with resume seek still autoplays after the seek`() {
        val commands = mpvLoadCommands(
            mrl = "file:///song.mp3", startMs = 42_000L, autoplay = true
        )
        assertEquals("loadfile", commands[0][0])
        assertEquals(listOf("seek", "42.0", "absolute"), commands[1])
        assertEquals(listOf("set", "pause", "no"), commands[2])
    }

    @Test
    fun `explicit non-autoplay load states pause yes`() {
        val commands = mpvLoadCommands(
            mrl = "file:///song.mp3", startMs = 0L, autoplay = false
        )
        assertEquals(listOf("set", "pause", "yes"), commands.last())
    }

    @Test
    fun `watchdog recover clears pause too`() {
        val commands = mpvRecoverCommands(
            mrl = "http://127.0.0.1/stream", positionMs = 61_500L
        )
        assertEquals(listOf("stop"), commands[0])
        assertEquals("loadfile", commands[1][0])
        assertEquals(listOf("seek", "61.5", "absolute"), commands[2])
        assertEquals(listOf("set", "pause", "no"), commands[3])
    }

    // -- D10: previous threshold + queue-end honesty. --

    @Test
    fun `previous past three seconds restarts, at or under goes back`() {
        assertEquals(
            PreviousAction.RESTART,
            audioPreviousAction(
                positionMs = 3_001L, engineOwnsConfirmed = true,
                hasPrevious = true
            )
        )
        assertEquals(
            PreviousAction.GO_PREVIOUS,
            audioPreviousAction(
                positionMs = 3_000L, engineOwnsConfirmed = true,
                hasPrevious = true
            )
        )
        assertEquals(
            PreviousAction.GO_PREVIOUS,
            audioPreviousAction(
                positionMs = 0L, engineOwnsConfirmed = true,
                hasPrevious = true
            )
        )
    }

    @Test
    fun `previous while the engine still reports the old song goes back`() {
        // The old song's position must never turn W into a restart
        // of the new song while its address resolves.
        assertEquals(
            PreviousAction.GO_PREVIOUS,
            audioPreviousAction(
                positionMs = 200_000L, engineOwnsConfirmed = false,
                hasPrevious = true
            )
        )
    }

    @Test
    fun `previous at the first song restarts and says so`() {
        assertEquals(
            PreviousAction.RESTART_AT_START,
            audioPreviousAction(
                positionMs = 1_000L, engineOwnsConfirmed = true,
                hasPrevious = false
            )
        )
    }

    private fun item(id: String) =
        AudioQueueItem(id, "Artist - $id.mp3", 180_000L)

    @Test
    fun `next at queue end is a named outcome with a notice, not silence`() {
        val service = AudioPlaybackService(engineFactory = { null })
        service.playQueue(listOf("a", "b").map(::item), 1)
        assertEquals(AudioSwitchOutcome.QUEUE_END, service.next())
        assertEquals("b", service.session.value.currentItem?.fileId)
        val notice = service.notice.value
        assertNotNull("queue end must say so", notice)
        assertTrue(notice!!.message.contains("Last song"))
    }

    @Test
    fun `next inside the queue switches and repeat all wraps`() {
        val service = AudioPlaybackService(engineFactory = { null })
        service.playQueue(listOf("a", "b").map(::item), 0)
        assertEquals(AudioSwitchOutcome.SWITCHED, service.next())
        assertEquals("b", service.session.value.currentItem?.fileId)
        service.setRepeatMode(RepeatMode.ALL)
        assertEquals(AudioSwitchOutcome.SWITCHED, service.next())
        assertEquals("a", service.session.value.currentItem?.fileId)
    }

    @Test
    fun `previous at the first song restarts with a notice`() {
        val service = AudioPlaybackService(engineFactory = { null })
        service.playQueue(listOf("a", "b").map(::item), 0)
        assertEquals(AudioSwitchOutcome.RESTARTED, service.previous())
        assertEquals("a", service.session.value.currentItem?.fileId)
        assertTrue(
            service.notice.value!!.message.contains("First song")
        )
    }

    @Test
    fun `previous inside the queue switches back`() {
        val service = AudioPlaybackService(engineFactory = { null })
        service.playQueue(listOf("a", "b", "c").map(::item), 2)
        assertEquals(AudioSwitchOutcome.SWITCHED, service.previous())
        assertEquals("b", service.session.value.currentItem?.fileId)
    }

    @Test
    fun `shuffle next then previous returns and next retraces`() {
        // W/E in the music player (2.1.10): E follows the
        // shuffle order, W returns to the song that played
        // before it, and E again retraces — never a silent
        // dead press or a jump to an unplayed neighbour.
        val service = AudioPlaybackService(engineFactory = { null })
        service.playQueue(
            listOf("a", "b", "c", "d", "e", "f").map(::item), 0
        )
        service.setShuffle(true)
        assertEquals(AudioSwitchOutcome.SWITCHED, service.next())
        val shuffled = service.session.value.currentItem?.fileId
        assertTrue(shuffled != null && shuffled != "a")
        assertEquals(AudioSwitchOutcome.SWITCHED, service.previous())
        assertEquals("a", service.session.value.currentItem?.fileId)
        assertEquals(AudioSwitchOutcome.SWITCHED, service.next())
        assertEquals(shuffled, service.session.value.currentItem?.fileId)
    }

    // -- D10: the window-level W/E route. --

    @Test
    fun `plain W and E route, modified keys never do`() {
        assertEquals(
            -1,
            switchKeyDirection(
                KeyEvent.VK_W, ctrl = false, alt = false, meta = false
            )
        )
        assertEquals(
            1,
            switchKeyDirection(
                KeyEvent.VK_E, ctrl = false, alt = false, meta = false
            )
        )
        assertNull(
            switchKeyDirection(
                KeyEvent.VK_E, ctrl = true, alt = false, meta = false
            )
        )
        assertNull(
            switchKeyDirection(
                KeyEvent.VK_W, ctrl = false, alt = true, meta = false
            )
        )
        assertNull(
            switchKeyDirection(
                KeyEvent.VK_A, ctrl = false, alt = false, meta = false
            )
        )
    }

    @Test
    fun `only claimed outcomes consume the key`() {
        // Guard-blocked / overlay outcomes must leave the letter
        // for the text field or menu that owns it.
        assertTrue(switchKeyConsumed(SwitchKeyOutcome.SWITCHED))
        assertTrue(switchKeyConsumed(SwitchKeyOutcome.RESTARTED))
        assertTrue(switchKeyConsumed(SwitchKeyOutcome.QUEUE_END))
        assertFalse(switchKeyConsumed(SwitchKeyOutcome.GUARD_BLOCKED))
        assertFalse(switchKeyConsumed(SwitchKeyOutcome.OVERLAY_OPEN))
        assertFalse(switchKeyConsumed(SwitchKeyOutcome.NO_HANDLER))
    }

    @Test
    fun `registry holds one handler and suspension blocks routing`() {
        val first: (Int) -> SwitchKeyOutcome =
            { SwitchKeyOutcome.SWITCHED }
        val second: (Int) -> SwitchKeyOutcome =
            { SwitchKeyOutcome.QUEUE_END }
        PreviewSwitchKeys.register(first)
        try {
            assertEquals(
                SwitchKeyOutcome.SWITCHED,
                PreviewSwitchKeys.dispatch(1)
            )
            PreviewSwitchKeys.register(second)
            // A stale unregister must not drop the live handler.
            PreviewSwitchKeys.unregister(first)
            assertEquals(
                SwitchKeyOutcome.QUEUE_END,
                PreviewSwitchKeys.dispatch(1)
            )
            PreviewSwitchKeys.suspend()
            try {
                assertEquals(
                    SwitchKeyOutcome.OVERLAY_OPEN,
                    PreviewSwitchKeys.dispatch(1)
                )
            } finally {
                PreviewSwitchKeys.resume()
            }
            assertEquals(
                SwitchKeyOutcome.QUEUE_END,
                PreviewSwitchKeys.dispatch(1)
            )
        } finally {
            PreviewSwitchKeys.unregister(second)
        }
        assertEquals(
            SwitchKeyOutcome.NO_HANDLER,
            PreviewSwitchKeys.dispatch(1)
        )
    }

    // -- D12/D43: lyrics settle, one upgrade, retry is the door. --

    private fun plainDoc(): LyricsDocument =
        LyricsParser.parse("plain line one\nplain line two", "lrclib")

    private fun syncedDoc(): LyricsDocument =
        LyricsParser.parse("[00:01.00]synced line", "lrclib")

    @Test
    fun `first identity searches, refined identity upgrades once`() {
        val filenameIdentity = "song|unknown|180"
        val tagIdentity = "song|artist|180"
        assertEquals(
            LyricsSearchDecision.SEARCH,
            LyricsSearchPolicy.decide(
                existing = null, searchedIdentities = emptySet(),
                identity = filenameIdentity, forceRetry = false,
                settled = null
            )
        )
        // Plain lyrics showing, tags refine the artist: the one
        // upgrade search may run (in place, never over the shown
        // lyrics — see the searching-visibility pin below).
        assertEquals(
            LyricsSearchDecision.SEARCH,
            LyricsSearchPolicy.decide(
                existing = plainDoc(),
                searchedIdentities = setOf(filenameIdentity),
                identity = tagIdentity, forceRetry = false,
                settled = null
            )
        )
        // A second refinement is over budget.
        assertEquals(
            LyricsSearchDecision.SKIP,
            LyricsSearchPolicy.decide(
                existing = plainDoc(),
                searchedIdentities = setOf(filenameIdentity, tagIdentity),
                identity = "song|other artist|180", forceRetry = false,
                settled = null
            )
        )
    }

    @Test
    fun `duration jitter alone never re-searches`() {
        assertEquals(
            LyricsSearchDecision.SKIP,
            LyricsSearchPolicy.decide(
                existing = null,
                searchedIdentities = setOf("song|artist|179"),
                identity = "song|artist|180", forceRetry = false,
                settled = null
            )
        )
        // Duration becoming known after an unknown-duration pass
        // is a real refinement: matching is keyed on length.
        assertEquals(
            LyricsSearchDecision.SEARCH,
            LyricsSearchPolicy.decide(
                existing = null,
                searchedIdentities = setOf("song|artist|0"),
                identity = "song|artist|180", forceRetry = false,
                settled = null
            )
        )
    }

    @Test
    fun `synced lyrics showing end the matter until manual retry`() {
        assertEquals(
            LyricsSearchDecision.SKIP,
            LyricsSearchPolicy.decide(
                existing = syncedDoc(),
                searchedIdentities = setOf("song|unknown|180"),
                identity = "song|artist|180", forceRetry = false,
                settled = null
            )
        )
        assertEquals(
            LyricsSearchDecision.SEARCH,
            LyricsSearchPolicy.decide(
                existing = syncedDoc(),
                searchedIdentities = setOf("song|artist|180"),
                identity = "song|artist|180", forceRetry = true,
                settled = null
            )
        )
    }

    @Test
    fun `plain verdict still owes one synced search per session`() {
        val settled = LyricsSettledVerdict(
            kind = LyricsSettledVerdict.Kind.PLAIN,
            identity = "song|artist|180",
            upgradeUsed = true
        )
        // 2.1.25 synced-first: plain is a fallback, never
        // final — one synced search per face session.
        assertEquals(
            LyricsSearchDecision.SEARCH,
            LyricsSearchPolicy.decide(
                existing = null, searchedIdentities = emptySet(),
                identity = "song|artist|180", forceRetry = false,
                settled = settled
            )
        )
        // Already searched this session: cache only, no loop.
        assertEquals(
            LyricsSearchDecision.CACHE_ONLY,
            LyricsSearchPolicy.decide(
                existing = null,
                searchedIdentities = setOf("song|artist|180"),
                identity = "song|artist|180", forceRetry = false,
                settled = settled
            )
        )
        assertEquals(
            LyricsSearchDecision.SEARCH,
            LyricsSearchPolicy.decide(
                existing = null, searchedIdentities = emptySet(),
                identity = "song|artist|180", forceRetry = true,
                settled = settled
            )
        )
    }

    @Test
    fun `searching is never shown over lyrics already on screen`() {
        assertFalse(LyricsSearchPolicy.showSearching(plainDoc()))
        assertFalse(LyricsSearchPolicy.showSearching(syncedDoc()))
        assertTrue(LyricsSearchPolicy.showSearching(null))
    }

    @Test
    fun `settled verdict persists per file and clears on demand`() {
        val dir = Files.createTempDirectory("lyrics-settled").toFile()
        val store = LyricsStore(dir)
        assertNull(store.settledVerdict("file1"))
        val verdict = LyricsSettledVerdict(
            kind = LyricsSettledVerdict.Kind.NONE,
            identity = "song|artist|180",
            upgradeUsed = false
        )
        store.setSettledVerdict("file1", verdict)
        // A fresh store over the same directory: the verdict
        // survived, keyed to this file only.
        val reopened = LyricsStore(dir)
        assertEquals(verdict, reopened.settledVerdict("file1"))
        assertNull(reopened.settledVerdict("file2"))
        reopened.clearSettledVerdict("file1")
        assertNull(LyricsStore(dir).settledVerdict("file1"))
    }

    private class CountingClient(
        override val sourceId: String,
        private val raw: String?
    ) : LyricsClient {
        var fetches = 0
        override suspend fun fetch(meta: TrackMetadata): LyricsDocument? {
            fetches++
            return raw?.let { LyricsParser.parse(it, sourceId) }
        }
    }

    @Test
    fun `resolve searches once, upgrades once on refinement, then settles`() =
        runBlocking {
            val store = LyricsStore(
                Files.createTempDirectory("lyrics-slice5").toFile()
            )
            val client = CountingClient(LyricsSourceIds.LRCLIB, null)
            val service = LyricsService(
                store, mapOf(LyricsSourceIds.LRCLIB to client)
            )
            val filenameMeta = TrackMetadata(
                title = "Song", artist = "", durationMs = 180_000L
            )
            val tagMeta = TrackMetadata(
                title = "Song", artist = "Artist", durationMs = 180_000L
            )
            // Filename identity: searched, found nothing, settled.
            assertNull(service.resolve("file1", filenameMeta).document)
            assertEquals(1, client.fetches)
            // Same identity again (revisit / warm-up echo): no fetch.
            assertNull(service.resolve("file1", filenameMeta).document)
            assertEquals(1, client.fetches)
            // Tag identity refines the artist: the one upgrade.
            assertNull(service.resolve("file1", tagMeta).document)
            assertEquals(2, client.fetches)
            // Settled for good now, even under another refinement.
            val otherMeta = TrackMetadata(
                title = "Song", artist = "Other", durationMs = 180_000L
            )
            assertNull(service.resolve("file1", otherMeta).document)
            assertEquals(2, client.fetches)
            // Manual retry is the only door back to the network.
            assertNull(
                service.resolve("file1", tagMeta, forceRetry = true)
                    .document
            )
            assertEquals(3, client.fetches)
        }

    @Test
    fun `plain lyrics upgrade to synced on refinement without re-search after`() =
        runBlocking {
            val store = LyricsStore(
                Files.createTempDirectory("lyrics-slice5-plain").toFile()
            )
            var raw: String? = "plain line one\nplain line two"
            val client = object : LyricsClient {
                override val sourceId: String = LyricsSourceIds.LRCLIB
                var fetches = 0
                override suspend fun fetch(
                    meta: TrackMetadata
                ): LyricsDocument? {
                    fetches++
                    return raw?.let { LyricsParser.parse(it, sourceId) }
                }
            }
            val service = LyricsService(
                store, mapOf(LyricsSourceIds.LRCLIB to client)
            )
            val filenameMeta = TrackMetadata(
                title = "Song", artist = "", durationMs = 180_000L
            )
            val tagMeta = TrackMetadata(
                title = "Song", artist = "Artist", durationMs = 180_000L
            )
            val first = service.resolve("file1", filenameMeta)
            assertEquals(false, first.document?.isSynced)
            assertEquals(1, client.fetches)
            // The refined identity can now find the synced cut.
            raw = "[ti:Song]\n[ar:Artist]\n[length:03:00]\n[00:01.00]synced line"
            val upgraded = service.resolve("file1", tagMeta)
            assertEquals(true, upgraded.document?.isSynced)
            assertEquals(2, client.fetches)
            // Revisit: cache answers, zero network.
            val replay = service.resolve("file1", tagMeta)
            assertEquals(true, replay.document?.isSynced)
            assertEquals(2, client.fetches)
        }
}
