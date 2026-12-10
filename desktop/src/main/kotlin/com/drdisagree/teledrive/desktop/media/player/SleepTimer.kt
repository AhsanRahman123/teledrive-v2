package com.drdisagree.teledrive.desktop.media.player

/**
 * Sleep timer shared by both players (parity 142/165): fixed minutes
 * or end-of-track — pause when the current track/video finishes
 * instead of rolling into the next one.
 */
sealed interface SleepTimer {
    data object Off : SleepTimer
    data class Minutes(val minutes: Int) : SleepTimer
    data object EndOfTrack : SleepTimer

    companion object {
        /** The choices both players offer, in menu order. */
        val CHOICES: List<SleepTimer> = listOf(
            Off,
            Minutes(15),
            Minutes(30),
            Minutes(45),
            Minutes(60),
            EndOfTrack
        )
    }
}
