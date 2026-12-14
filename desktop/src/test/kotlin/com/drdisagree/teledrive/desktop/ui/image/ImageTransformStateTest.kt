package com.drdisagree.teledrive.desktop.ui.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The image viewer's geometry (spec Part 5): zoom-to-cursor keeps the pointed
 * image point still, pan is clamped to the displayed image, rotation swaps
 * the fit axes, and the fit/fill/actual modes mean what their names say.
 * Viewport 1000x800 and a 2000x1000 landscape image throughout, unless noted.
 */
class ImageTransformStateTest {

    private val vw = 1000f
    private val vh = 800f
    private val iw = 2000
    private val ih = 1000

    /** Image point (in rotated-natural units) shown under viewport point [x],[y] (centre-relative). */
    private fun pointUnder(state: ImageTransformState, x: Float, y: Float): Pair<Float, Float> {
        val eff = state.fitScale(vw, vh, iw, ih) * state.totalScale(vw, vh, iw, ih)
        return (x - state.offsetX) / eff to (y - state.offsetY) / eff
    }

    @Test
    fun fitScaleFitsTheWholeImage() {
        val state = ImageTransformState()
        // 2000x1000 into 1000x800: the width binds, scale 0.5.
        assertEquals(0.5f, state.fitScale(vw, vh, iw, ih), 1e-4f)
        assertEquals(50, state.zoomPercent(vw, vh, iw, ih))
        assertTrue(state.isIdentity)
    }

    @Test
    fun zoomAtKeepsTheCursorPointStill() {
        val state = ImageTransformState()
        val before = pointUnder(state, 200f, -100f)
        state.zoomAt(200f, -100f, 2f, vw, vh, iw, ih)
        val after = pointUnder(state, 200f, -100f)
        assertEquals(2f, state.zoom, 1e-4f)
        assertEquals(before.first, after.first, 1e-3f)
        assertEquals(before.second, after.second, 1e-3f)
    }

    @Test
    fun wheelZoomZoomsInAndOutAroundTheCursor() {
        val state = ImageTransformState()
        state.zoomByWheelSteps(2f, 100f, 50f, vw, vh, iw, ih)
        assertTrue(state.zoom > 1f)
        val zoomed = state.zoom
        state.zoomByWheelSteps(-2f, 100f, 50f, vw, vh, iw, ih)
        assertEquals(1f, state.zoom, 1e-3f)
        assertTrue(zoomed > 1f)
    }

    @Test
    fun zoomIsClampedAtBothEnds() {
        val state = ImageTransformState()
        repeat(30) { state.zoomInCentre(vw, vh, iw, ih) }
        assertEquals(ImageTransformState.MAX_ZOOM, state.zoom, 1e-3f)
        repeat(60) { state.zoomOutCentre(vw, vh, iw, ih) }
        assertEquals(ImageTransformState.MIN_ZOOM, state.zoom, 1e-3f)
    }

    @Test
    fun panIsClampedToTheDisplayedImage() {
        val state = ImageTransformState()
        // At fit the image is 1000x500 on screen: no pan room at all.
        state.panBy(500f, 500f, vw, vh, iw, ih)
        assertEquals(0f, state.offsetX, 1e-4f)
        assertEquals(0f, state.offsetY, 1e-4f)
        // At 3x the image is 3000x1500: pan room is (3000-1000)/2, (1500-800)/2.
        state.zoomAt(0f, 0f, 3f, vw, vh, iw, ih)
        state.panBy(10_000f, 10_000f, vw, vh, iw, ih)
        assertEquals(1000f, state.offsetX, 1e-3f)
        assertEquals(350f, state.offsetY, 1e-3f)
        state.panBy(-20_000f, -20_000f, vw, vh, iw, ih)
        assertEquals(-1000f, state.offsetX, 1e-3f)
        assertEquals(-350f, state.offsetY, 1e-3f)
    }

    @Test
    fun rotationSwapsTheFitAxesAndRecentres() {
        val state = ImageTransformState()
        state.zoomAt(0f, 0f, 2f, vw, vh, iw, ih)
        state.panBy(40f, 30f, vw, vh, iw, ih)
        state.rotate(clockwise = true)
        assertEquals(1, state.rotationQuarter)
        assertEquals(90f, state.rotationDegrees, 1e-4f)
        // Rotated, the image is 1000x2000: the height binds, scale 0.4.
        assertEquals(0.4f, state.fitScale(vw, vh, iw, ih), 1e-4f)
        assertEquals(0f, state.offsetX, 1e-4f)
        assertEquals(0f, state.offsetY, 1e-4f)
        // Zoom survives rotation; four turns come home.
        assertEquals(2f, state.zoom, 1e-4f)
        repeat(3) { state.rotate(clockwise = true) }
        assertEquals(0, state.rotationQuarter)
        state.rotate(clockwise = false)
        assertEquals(3, state.rotationQuarter)
    }

    @Test
    fun actualModeIsOnePixelPerPixel() {
        val state = ImageTransformState()
        state.setMode(ImageFitMode.ACTUAL, vw, vh, iw, ih)
        val eff = state.fitScale(vw, vh, iw, ih) * state.totalScale(vw, vh, iw, ih)
        assertEquals(1f, eff, 1e-4f)
        assertEquals(100, state.zoomPercent(vw, vh, iw, ih))
    }

    @Test
    fun fillModeCoversTheViewport() {
        val state = ImageTransformState()
        state.setMode(ImageFitMode.FILL, vw, vh, iw, ih)
        val eff = state.fitScale(vw, vh, iw, ih) * state.totalScale(vw, vh, iw, ih)
        // Displayed 2000x1000 at fill scale 0.8 -> 1600x800, covering 1000x800.
        assertTrue(iw * eff >= vw)
        assertTrue(ih * eff >= vh)
    }

    @Test
    fun flipsToggleAndResetRestoresIdentity() {
        val state = ImageTransformState()
        state.flipHorizontal()
        assertTrue(state.flippedHorizontally)
        assertFalse(state.isIdentity)
        state.flipHorizontal()
        state.flipVertical()
        assertTrue(state.flippedVertically)
        state.rotate(clockwise = true)
        state.reset()
        assertTrue(state.isIdentity)
    }

    @Test
    fun autoZoomIsDefaultAndNeverUpscalesSmallImages() {
        val state = ImageTransformState()
        assertEquals(ImageFitMode.AUTO, state.mode)
        // Big image: fit (50%).
        assertEquals(50, state.zoomPercent(vw, vh, iw, ih))
        // Small image in a big window: exactly 100%, not stretched.
        assertEquals(100, state.zoomPercent(vw, vh, 400, 300))
    }

    @Test
    fun neighbourPrefetchIsCappedFor8Gb() {
        val sizes = mapOf(0 to 5L * 1024 * 1024, 2 to 90L * 1024 * 1024, 3 to null)
        val plan = neighbourPrefetchPlan(1, 4) { sizes[it] }
        assertEquals(listOf(0, 2), plan.map { it.index })
        assertTrue(plan[0].fullDecode)
        assertFalse(plan[1].fullDecode) // 90 MB neighbour: thumbnail only
        assertEquals(emptyList<NeighbourPrefetch>(), neighbourPrefetchPlan(0, 1) { 1L })
    }
}

class ZoomBarMappingTest {
    @org.junit.Test
    fun barEndsAndRoundTrip() {
        org.junit.Assert.assertEquals(
            0f, ImageTransformState.zoomBarFraction(ImageTransformState.MIN_ZOOM), 0.001f
        )
        org.junit.Assert.assertEquals(
            1f, ImageTransformState.zoomBarFraction(ImageTransformState.MAX_ZOOM), 0.001f
        )
        listOf(0.25f, 1f, 2.5f, 10f).forEach { zoom ->
            org.junit.Assert.assertEquals(
                zoom,
                ImageTransformState.zoomForBarFraction(
                    ImageTransformState.zoomBarFraction(zoom)
                ),
                zoom * 0.01f
            )
        }
        // Logarithmic: 1x sits left of centre, framing range gets room.
        org.junit.Assert.assertTrue(ImageTransformState.zoomBarFraction(1f) < 0.5f)
    }

    @org.junit.Test
    fun setZoomCentreReachesTargetAndClamps() {
        val state = ImageTransformState()
        state.setZoomCentre(4f)
        org.junit.Assert.assertEquals(4f, state.zoom, 0.001f)
        state.setZoomCentre(10_000f)
        org.junit.Assert.assertEquals(ImageTransformState.MAX_ZOOM, state.zoom, 0.001f)
        state.setZoomCentre(0.0001f)
        org.junit.Assert.assertEquals(ImageTransformState.MIN_ZOOM, state.zoom, 0.001f)
    }
}
