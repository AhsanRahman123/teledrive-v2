package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.desktop.media.player.audio.EngineIdentity
import com.drdisagree.teledrive.desktop.media.player.audio.KaraokeGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice D (2.1.7): audio behaviour from the 2.1.6 test review.
 * Next-track stale metadata, karaoke honesty, sleep timer
 * visibility. The engine is absent here (factory answers null):
 * identity transitions must still be atomic, and the engine
 * confirmation gate is pinned as pure logic.
 */
class SliceDAudio217Test {

    private fun item(id: String) =
        AudioQueueItem(id, "Artist - $id.mp3", 180_000L)

    // -- 1. Atomic track switch. --

    @Test
    fun `rapid next moves identity and generation together every press`() {
        val service = AudioPlaybackService(engineFactory = { null })
        val queue = listOf("a", "b", "c", "d", "e").map(::item)
        service.playQueue(queue, 0)
        var lastGeneration = service.session.value.generation
        assertEquals("a", service.session.value.currentItem?.fileId)
        // Unconfirmed until the engine proves it switched: the
        // face shows the queue item's own name meanwhile.
        assertFalse(service.session.value.engineConfirmed)

        for (expected in listOf("b", "c", "d", "e")) {
            service.next()
            val session = service.session.value
            assertEquals(expected, session.currentItem?.fileId)
            assertTrue(session.generation > lastGeneration)
            assertFalse(
                "identity for $expected must start unconfirmed",
                session.engineConfirmed
            )
            lastGeneration = session.generation
        }
    }

    @Test
    fun `previous and queue jump also start unconfirmed`() {
        val service = AudioPlaybackService(engineFactory = { null })
        service.playQueue(listOf("a", "b", "c").map(::item), 2)
        service.jumpTo(0)
        assertEquals("a", service.session.value.currentItem?.fileId)
        assertFalse(service.session.value.engineConfirmed)
    }

    @Test
    fun `previous song tags never confirm the new song`() {
        val before = EngineIdentity.EngineSnapshot(
            title = "Old Song", artist = "Old Artist",
            album = "Old Album", durationMs = 240_000L,
            positionMs = 200_000L
        )
        // The 2.1.6 straddle: engine still reporting the old
        // song after next was pressed.
        assertFalse(
            EngineIdentity.engineConfirmed(
                before, "Old Song", "Old Artist", "Old Album",
                durationMs = 240_000L, positionMs = 201_000L
            )
        )
        // The switch lands: new tags confirm.
        assertTrue(
            EngineIdentity.engineConfirmed(
                before, "New Song", "New Artist", "New Album",
                durationMs = 180_000L, positionMs = 1_000L
            )
        )
        // Same album, next track: title change alone confirms.
        assertTrue(
            EngineIdentity.engineConfirmed(
                before, "Next Track", "Old Artist", "Old Album",
                durationMs = 240_000L, positionMs = 500L
            )
        )
        // Identical tags and duration (a duplicate): the
        // position restarting confirms.
        assertTrue(
            EngineIdentity.engineConfirmed(
                before, "Old Song", "Old Artist", "Old Album",
                durationMs = 240_000L, positionMs = 300L
            )
        )
        // Duration alone changing confirms.
        assertTrue(
            EngineIdentity.engineConfirmed(
                before, "Old Song", "Old Artist", "Old Album",
                durationMs = 190_000L, positionMs = 200_500L
            )
        )
    }

    @Test
    fun `duplicate next pressed early still confirms`() {
        // Bug hunt: identical tags/duration, Next at 1.2s. The old
        // 2s restart-drop bar never confirmed; position froze.
        val before = EngineIdentity.EngineSnapshot(
            title = "Song", artist = "Artist", album = "Album",
            durationMs = 240_000L, positionMs = 1_200L
        )
        assertTrue(
            EngineIdentity.engineConfirmed(
                before, "Song", "Artist", "Album",
                durationMs = 240_000L, positionMs = 150L
            )
        )
        // Old duplicate still playing on: no confirmation.
        assertFalse(
            EngineIdentity.engineConfirmed(
                before, "Song", "Artist", "Album",
                durationMs = 240_000L, positionMs = 1_600L
            )
        )
        // Duplicate with a resume point far ahead confirms.
        assertTrue(
            EngineIdentity.engineConfirmed(
                before, "Song", "Artist", "Album",
                durationMs = 240_000L, positionMs = 62_000L
            )
        )
    }

    @Test
    fun `first load confirms from an empty snapshot`() {
        val empty = EngineIdentity.EngineSnapshot()
        assertFalse(
            EngineIdentity.engineConfirmed(
                empty, "", "", "", durationMs = 0L, positionMs = 0L
            )
        )
        assertTrue(
            EngineIdentity.engineConfirmed(
                empty, "Song", "Artist", "", durationMs = 180_000L,
                positionMs = 0L
            )
        )
        // No snapshot at all: nothing was playing before.
        assertTrue(
            EngineIdentity.engineConfirmed(
                null, "Song", "Artist", "", 180_000L, 0L
            )
        )
    }

    // -- 2. Karaoke honesty. --

    @Test
    fun `karaoke prepare is gated on a downloaded copy`() {
        assertEquals(
            KaraokeGate.State.NEEDS_DOWNLOAD,
            KaraokeGate.state(localPath = null, localFileExists = false)
        )
        assertEquals(
            KaraokeGate.State.NEEDS_DOWNLOAD,
            KaraokeGate.state(localPath = "/gone.mp3", localFileExists = false)
        )
        assertEquals(
            KaraokeGate.State.READY,
            KaraokeGate.state(localPath = "/song.mp3", localFileExists = true)
        )
        assertFalse(
            KaraokeGate.prepareEnabled(KaraokeGate.State.NEEDS_DOWNLOAD)
        )
        assertTrue(KaraokeGate.prepareEnabled(KaraokeGate.State.READY))
    }

    // -- 3. Sleep timer visibility. --

    @Test
    fun `sleep timer label counts down and clears`() {
        assertNull(SleepTimerDisplay.label(SleepTimer.Off, null, 0L))
        assertEquals(
            "Sleep at end of track",
            SleepTimerDisplay.label(SleepTimer.EndOfTrack, null, 0L)
        )
        val deadline = 1_000_000L + 15 * 60_000L
        assertEquals(
            "Sleep in 15:00",
            SleepTimerDisplay.label(
                SleepTimer.Minutes(15), deadline, nowMs = 1_000_000L
            )
        )
        assertEquals(
            "Sleep in 0:07",
            SleepTimerDisplay.label(
                SleepTimer.Minutes(15), deadline,
                nowMs = deadline - 6_500L
            )
        )
        // Never below zero, however late the tick lands.
        assertEquals(
            "Sleep in 0:00",
            SleepTimerDisplay.label(
                SleepTimer.Minutes(15), deadline,
                nowMs = deadline + 60_000L
            )
        )
    }

    @Test
    fun `arming minutes sets a deadline, clearing removes it`() {
        val service = AudioPlaybackService(engineFactory = { null })
        service.playQueue(listOf(item("a")), 0)
        val before = System.currentTimeMillis()
        service.setSleepTimer(SleepTimer.Minutes(30))
        val armed = service.session.value
        assertEquals(SleepTimer.Minutes(30), armed.sleepTimer)
        val deadline = armed.sleepDeadlineMs
        assertTrue(deadline != null && deadline >= before + 30 * 60_000L)
        service.setSleepTimer(SleepTimer.Off)
        assertEquals(SleepTimer.Off, service.session.value.sleepTimer)
        assertNull(service.session.value.sleepDeadlineMs)
        service.setSleepTimer(SleepTimer.EndOfTrack)
        assertNull(service.session.value.sleepDeadlineMs)
        service.setSleepTimer(SleepTimer.Off)
    }
}
