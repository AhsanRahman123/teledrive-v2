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

/**
 * What the player shows while a sleep timer is armed (Android
 * shows the timer and its remaining time in the player; PC hid
 * it entirely, 2.1.6). Pure so the countdown text is pinned by
 * tests: minutes timers count down from their deadline, never
 * below zero; end-of-track says so in words; off shows nothing.
 */
object SleepTimerDisplay {

    fun label(timer: SleepTimer, deadlineMs: Long?, nowMs: Long): String? =
        when (timer) {
            SleepTimer.Off -> null
            SleepTimer.EndOfTrack -> "Sleep at end of track"
            is SleepTimer.Minutes -> {
                val remainingMs = (deadlineMs ?: (nowMs + timer.minutes * 60_000L)) - nowMs
                val totalSeconds = ((remainingMs.coerceAtLeast(0L) + 999L) / 1_000L)
                "Sleep in ${totalSeconds / 60}:" +
                    (totalSeconds % 60).toString().padStart(2, '0')
            }
        }
}
