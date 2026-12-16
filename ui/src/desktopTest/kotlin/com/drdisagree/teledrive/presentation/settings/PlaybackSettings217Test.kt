package com.drdisagree.teledrive.presentation.settings

import org.junit.Assert.assertEquals
import org.junit.Test

/** 2.1.7 slice A: Settings -> Playback defects from the 2.1.6 verdict. */
class PlaybackSettings217Test {

    @Test
    fun `lyrics offset slider is one clean track, not two sliders`() {
        // -5000..5000 used to draw ~10000 tick marks.
        assertEquals(0, sliderTickSteps(-5000..5000))
        assertEquals(0, sliderTickSteps(0..100))
        // Small ranges keep their honest ticks.
        assertEquals(9, sliderTickSteps(0..10))
        assertEquals(0, sliderTickSteps(0..1))
    }
}
