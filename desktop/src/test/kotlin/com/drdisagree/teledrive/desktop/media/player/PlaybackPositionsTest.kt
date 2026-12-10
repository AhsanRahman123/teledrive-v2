package com.drdisagree.teledrive.desktop.media.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackPositionsTest {

    @Test
    fun `opening seconds never resume`() {
        assertNull(resumePositionMs(0, 600_000))
        assertNull(resumePositionMs(4_999, 600_000))
        assertEquals(5_000L, resumePositionMs(5_000, 600_000))
    }

    @Test
    fun `effectively finished files start over`() {
        assertNull(resumePositionMs(595_000, 600_000))
        assertNull(resumePositionMs(600_000, 600_000))
        assertEquals(589_999L, resumePositionMs(589_999, 600_000))
    }

    @Test
    fun `unknown duration still resumes`() {
        assertEquals(120_000L, resumePositionMs(120_000, 0))
    }

    @Test
    fun `sleep timer choices cover minutes and end of track`() {
        assertEquals(
            listOf(
                SleepTimer.Off,
                SleepTimer.Minutes(15),
                SleepTimer.Minutes(30),
                SleepTimer.Minutes(45),
                SleepTimer.Minutes(60),
                SleepTimer.EndOfTrack
            ),
            SleepTimer.CHOICES
        )
    }
}
