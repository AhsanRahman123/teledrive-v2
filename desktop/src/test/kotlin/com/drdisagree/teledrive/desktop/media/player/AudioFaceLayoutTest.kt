package com.drdisagree.teledrive.desktop.media.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Android player's layout law on PC (2.1.5 audio face):
 * calculated regions, never overlays hoping not to meet. These
 * spans are the screenshots as tests — the Queue|Lyrics pill
 * under the header and the right arrow on the lyrics column
 * must be impossible by construction at every window size.
 */
class AudioFaceLayoutTest {

    private fun assertDisjoint(
        label: String,
        first: AudioFaceSpan,
        second: AudioFaceSpan
    ) {
        assertFalse(
            "$label intersect: $first vs $second",
            first.intersects(second)
        )
    }

    @Test
    fun `no region overlaps another at any window size`() {
        for (width in listOf(700, 900, 1250, 1920)) {
            for (height in listOf(600, 800, 1080)) {
                for (panelOpen in listOf(true, false)) {
                    for (resume in listOf(true, false)) {
                        val plan = AudioFaceLayout.plan(
                            widthDp = width,
                            heightDp = height,
                            panelOpen = panelOpen,
                            resumeShown = resume
                        )
                        val where = "${width}x$height panel=$panelOpen " +
                            "resume=$resume"
                        // Header is a reserved region; the stage,
                        // artwork and panel all start below it.
                        assertEquals(where, 64, plan.header.height)
                        assertTrue(where, plan.stage.top >= plan.header.bottom)
                        assertTrue(
                            where,
                            plan.artworkBlock.top >= plan.header.bottom
                        )
                        plan.panel?.let {
                            assertTrue(where, it.top >= plan.header.bottom)
                            assertTrue(where, it.bottom <= plan.bar.top)
                        }
                        // Bar is the last region, flush to the bottom.
                        assertEquals(where, height, plan.bar.bottom)
                        assertEquals(
                            where,
                            AudioBarLayout.BAR_HEIGHT_DP,
                            plan.bar.height
                        )
                        plan.resume?.let {
                            assertEquals(where, plan.bar.top, it.bottom)
                        }
                        assertTrue(
                            where,
                            plan.artworkBlock.bottom <=
                                (plan.resume?.top ?: plan.bar.top)
                        )
                        // Pairwise: nothing shares pixels. A modal
                        // panel (narrow window) is the one Android
                        // exception — it sheets over the stage with
                        // a scrim — but it still never touches the
                        // header, resume row or bar, and the side
                        // arrows stand down while it is up.
                        val regions = mutableListOf(
                            "header" to plan.header,
                            "artwork" to plan.artworkBlock,
                            "bar" to plan.bar
                        )
                        plan.resume?.let { regions += "resume" to it }
                        if (plan.arrowsVisible) {
                            regions += "leftArrow" to plan.leftArrow
                            regions += "rightArrow" to plan.rightArrow
                        }
                        if (!plan.panelModal) {
                            plan.panel?.let { regions += "panel" to it }
                            regions += "stage" to plan.stage
                        }
                        for (i in regions.indices) {
                            for (j in i + 1 until regions.size) {
                                // Stage contains the artwork block and
                                // the arrows by design; containment is
                                // not overlap of controls.
                                if (regions[i].first == "stage" ||
                                    regions[j].first == "stage"
                                ) {
                                    continue
                                }
                                assertDisjoint(
                                    "$where ${regions[i].first}/" +
                                        regions[j].first,
                                    regions[i].second,
                                    regions[j].second
                                )
                            }
                        }
                        if (plan.panelModal) {
                            assertFalse(where, plan.arrowsVisible)
                            val panel = plan.panel!!
                            assertDisjoint("$where panel/header", panel, plan.header)
                            assertDisjoint("$where panel/bar", panel, plan.bar)
                            plan.resume?.let {
                                assertDisjoint("$where panel/resume", panel, it)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `right arrow ends 16 dp left of the panel when open`() {
        for (width in listOf(900, 1250, 1920)) {
            val plan = AudioFaceLayout.plan(width, 1080, panelOpen = true)
            val panel = plan.panel!!
            assertEquals(
                "width $width",
                16,
                panel.left - plan.rightArrow.right
            )
            assertEquals("width $width", 16, plan.leftArrow.left)
            assertEquals(48, plan.rightArrow.width)
            // Vertically centred in the stage region, not the window.
            val stageCentre = (plan.stage.top + plan.stage.bottom) / 2
            val arrowCentre = (plan.rightArrow.top + plan.rightArrow.bottom) / 2
            assertTrue(kotlin.math.abs(stageCentre - arrowCentre) <= 1)
        }
        // Panel closed: the arrow returns to the window's right edge.
        val closed = AudioFaceLayout.plan(1920, 1080, panelOpen = false)
        assertEquals(16, 1920 - closed.rightArrow.right)
        assertEquals(null, closed.panel)
        assertEquals(1920, closed.stage.width)
    }

    @Test
    fun `panel widths and modal threshold follow the design`() {
        assertEquals(400, AudioFaceLayout.panelWidthFor(1920))
        assertEquals(400, AudioFaceLayout.panelWidthFor(1250))
        assertEquals(360, AudioFaceLayout.panelWidthFor(1249))
        assertEquals(360, AudioFaceLayout.panelWidthFor(900))
        assertTrue(AudioFaceLayout.plan(899, 800, panelOpen = true).panelModal)
        assertFalse(AudioFaceLayout.plan(900, 800, panelOpen = true).panelModal)
        // Open by default only where the screen has the room.
        assertTrue(AudioFaceLayout.panelOpenByDefault(1920))
        assertTrue(AudioFaceLayout.panelOpenByDefault(900))
        assertFalse(AudioFaceLayout.panelOpenByDefault(899))
        assertFalse(AudioFaceLayout.panelOpenByDefault(480))
    }

    @Test
    fun `artwork card is PC sized and re-centres in the stage`() {
        val open = AudioFaceLayout.plan(1920, 1080, panelOpen = true)
        // min(0.42 x stage height, 420) at his window: about 400 dp,
        // not the old 540 dp that crowded the title.
        assertTrue("card ${open.cardEdgeDp}", open.cardEdgeDp in 380..420)
        val stageCentre = open.stage.left + open.stage.width / 2
        val blockCentre = open.artworkBlock.left + open.artworkBlock.width / 2
        assertTrue(kotlin.math.abs(stageCentre - blockCentre) <= 1)
        // Closing the panel re-centres in the full width.
        val closed = AudioFaceLayout.plan(1920, 1080, panelOpen = false)
        val closedCentre =
            closed.artworkBlock.left + closed.artworkBlock.width / 2
        assertTrue(kotlin.math.abs(960 - closedCentre) <= 1)
        // Anchored to the top of its region: title length or a
        // missing artist can never move the card.
        assertEquals(
            open.header.bottom + AudioFaceLayout.ARTWORK_TOP_PAD_DP,
            open.artworkBlock.top
        )
    }
}
