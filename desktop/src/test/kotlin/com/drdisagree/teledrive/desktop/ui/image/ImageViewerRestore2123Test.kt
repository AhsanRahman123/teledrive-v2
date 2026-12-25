package com.drdisagree.teledrive.desktop.ui.image

import com.drdisagree.teledrive.desktop.ui.imageLoadingPillVisible
import com.drdisagree.teledrive.desktop.ui.imageNavDirection
import com.drdisagree.teledrive.desktop.ui.imageToastBottomDp
import com.drdisagree.teledrive.desktop.ui.previewChromeResetOnSwitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.23 stable image viewer restore: the behaviours Pranto's
 * known-good viewer had and later rounds drifted from.
 */
class ImageViewerRestore2123Test {

    @Test
    fun chromeNeverPopsBackOnImageToImageSwitch() {
        // Manually/auto hidden header + side arrows stay hidden
        // across next/previous; only a kind change or first open
        // resets chrome visible.
        assertFalse(previewChromeResetOnSwitch(prevIsImage = true, nextIsImage = true))
        assertTrue(previewChromeResetOnSwitch(prevIsImage = false, nextIsImage = true))
        assertTrue(previewChromeResetOnSwitch(prevIsImage = true, nextIsImage = false))
        assertTrue(previewChromeResetOnSwitch(prevIsImage = null, nextIsImage = true))
    }

    @Test
    fun zoomSliderRangeIsSaneWhileWheelKeepsDeepZoom() {
        // Slider full-right must not jump to a 50x extreme crop;
        // wheel/button deep zoom (known-good, sharp) is unchanged.
        assertEquals(8f, ImageTransformState.zoomForBarFraction(1f), 0.001f)
        assertEquals(0.25f, ImageTransformState.zoomForBarFraction(0f), 0.001f)
        assertEquals(0.4f, ImageTransformState.zoomBarFraction(1f), 0.001f)
        assertEquals(1f, ImageTransformState.zoomBarFraction(50f), 0.001f)
        val t = ImageTransformState()
        repeat(40) { t.zoomStepCentre(1.25f) }
        assertEquals(ImageTransformState.MAX_ZOOM, t.zoom, 0.001f)
    }

    @Test
    fun toastRidesAboveChromeOnlyWhileChromeIsUp() {
        assertEquals(176, imageToastBottomDp(isImage = true, chromeVisible = true, hasFilmstrip = true))
        assertEquals(92, imageToastBottomDp(isImage = true, chromeVisible = true, hasFilmstrip = false))
        assertEquals(24, imageToastBottomDp(isImage = true, chromeVisible = false, hasFilmstrip = true))
        assertEquals(0, imageToastBottomDp(isImage = false, chromeVisible = true, hasFilmstrip = true))
    }

    @Test
    fun loadingPillNeverFlashesOverAPictureAlreadyUp() {
        // Keep-prior picture up during a switch: no Opening pill.
        assertFalse(imageLoadingPillVisible(isLoading = true, hasDisplayedBitmap = true))
        // Sharpening over a shown picture is silent.
        assertFalse(imageLoadingPillVisible(isLoading = false, hasDisplayedBitmap = true))
        // First open with nothing up: honest loading line.
        assertTrue(imageLoadingPillVisible(isLoading = true, hasDisplayedBitmap = false))
        assertFalse(imageLoadingPillVisible(isLoading = false, hasDisplayedBitmap = false))
    }

    @Test
    fun arrowAndPageKeysNavigate() {
        assertEquals(-1, imageNavDirection("DirectionLeft"))
        assertEquals(1, imageNavDirection("DirectionRight"))
        assertEquals(-1, imageNavDirection("PageUp"))
        assertEquals(1, imageNavDirection("PageDown"))
        assertEquals(0, imageNavDirection("DirectionUp"))
        assertEquals(0, imageNavDirection("H"))
    }
}
