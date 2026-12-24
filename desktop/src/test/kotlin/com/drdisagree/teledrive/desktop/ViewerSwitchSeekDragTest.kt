package com.drdisagree.teledrive.desktop

import com.drdisagree.teledrive.desktop.media.player.SeekDragController
import com.drdisagree.teledrive.desktop.ui.image.imageDecodeCacheKey
import com.drdisagree.teledrive.desktop.ui.image.neighbourPrefetchPlan
import com.drdisagree.teledrive.desktop.ui.isKeepPriorViewerContent
import com.drdisagree.teledrive.desktop.ui.selectImageBitmap
import com.drdisagree.teledrive.desktop.ui.shouldKeepPriorViewer
import com.drdisagree.teledrive.presentation.preview.PreviewContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.11 viewer switch + seek drag contracts.
 *
 * Switch: W/E x20 rapid — while each next file loads, the
 * prior ready viewer stays up (never a loading flash); it is
 * replaced only by ready content. First open has no prior and
 * shows the honest loading stage.
 *
 * Seek drag (song + video): drag steps issue no seeks, release
 * issues exactly one seek to the released position, cancel
 * issues none and the thumb returns. Keyboard seek does not
 * pass through the controller.
 */
class ViewerSwitchSeekDragTest {

    @Test
    fun rapidSwitch20KeepsPriorViewerUntilReady() {
        var priorId: String? = null
        var flashes = 0
        repeat(20) { step ->
            val nextId = "file-$step"
            // Resolver reports Loading first on every switch.
            val keep = shouldKeepPriorViewer(
                PreviewContent.Loading, priorId, nextId
            )
            if (step == 0) {
                assertFalse("first open: no prior to keep", keep)
            } else {
                assertTrue("switch $step keeps prior viewer", keep)
            }
            if (!keep && step > 0) flashes++
            // Then ready content replaces the prior viewer.
            val ready: PreviewContent = PreviewContent.Image("model-$step")
            assertTrue(ready.isKeepPriorViewerContent())
            assertFalse(
                shouldKeepPriorViewer(ready, priorId, nextId)
            )
            priorId = nextId
        }
        assertEquals(0, flashes)
    }

    @Test
    fun keepPriorOnlyWhileLoadingAndOnlyViewerFamily() {
        assertTrue(
            shouldKeepPriorViewer(
                PreviewContent.DownloadProgress(1, 10), "a", "b"
            )
        )
        assertFalse(
            shouldKeepPriorViewer(PreviewContent.Loading, "a", "a")
        )
        assertFalse(
            shouldKeepPriorViewer(PreviewContent.Loading, null, "b")
        )
        // PDF/HTML heavyweight viewers never keep-prior
        // (2026-12-24 ghost titles/toolbar): one surface
        // owner at a time, named opening stage instead.
        assertFalse(PreviewContent.Pdf("/x.pdf").isKeepPriorViewerContent())
        assertFalse(
            PreviewContent.HtmlDocument("/x.html")
                .isKeepPriorViewerContent()
        )
        assertTrue(
            PreviewContent.PlainText("hi", false)
                .isKeepPriorViewerContent()
        )
        assertFalse(
            PreviewContent.LocalMedia("/x.mp4", false)
                .isKeepPriorViewerContent()
        )
        assertFalse(PreviewContent.Loading.isKeepPriorViewerContent())
    }

    @Test
    fun gifToStillReadyStillWinsOverPriorGif() {
        // While the still decodes, the prior GIF is keep-prior.
        assertEquals(
            "gif-frame",
            selectImageBitmap(
                currentFileId = "still", gifForId = "gif",
                gifBitmap = "gif-frame", shownForId = null,
                shownBitmap = null, vectorReady = false,
                failed = false, filmstripBitmap = "thumb"
            )
        )
        // Once the still lands, it wins — the old GIF must not
        // keep painting forever (guardian F1 blocker).
        assertEquals(
            "still-bitmap",
            selectImageBitmap(
                currentFileId = "still", gifForId = "gif",
                gifBitmap = "gif-frame", shownForId = "still",
                shownBitmap = "still-bitmap", vectorReady = false,
                failed = false, filmstripBitmap = "thumb"
            )
        )
    }

    @Test
    fun stillAndGifToSvgHandOverToVector() {
        // Prior still/GIF kept while the SVG decodes...
        assertEquals(
            "still-bitmap",
            selectImageBitmap(
                currentFileId = "svg", gifForId = null,
                gifBitmap = null, shownForId = "still",
                shownBitmap = "still-bitmap", vectorReady = false,
                failed = false, filmstripBitmap = null
            )
        )
        // ...then the ready vector replaces it (null bitmap =
        // AsyncImage vector render), from still and GIF alike.
        assertNull(
            selectImageBitmap(
                currentFileId = "svg", gifForId = null,
                gifBitmap = null, shownForId = "still",
                shownBitmap = "still-bitmap", vectorReady = true,
                failed = false, filmstripBitmap = null
            )
        )
        assertNull(
            selectImageBitmap(
                currentFileId = "svg", gifForId = "gif",
                gifBitmap = "gif-frame", shownForId = null,
                shownBitmap = null, vectorReady = true,
                failed = false, filmstripBitmap = null
            )
        )
    }

    @Test
    fun stillToGifAndGifToGifCurrentFrameWins() {
        // Prior still kept until the first GIF frame lands.
        assertEquals(
            "still-bitmap",
            selectImageBitmap(
                currentFileId = "gif", gifForId = null,
                gifBitmap = null, shownForId = "still",
                shownBitmap = "still-bitmap", vectorReady = false,
                failed = false, filmstripBitmap = null
            )
        )
        assertEquals(
            "gif-frame",
            selectImageBitmap(
                currentFileId = "gif", gifForId = "gif",
                gifBitmap = "gif-frame", shownForId = "still",
                shownBitmap = "still-bitmap", vectorReady = false,
                failed = false, filmstripBitmap = null
            )
        )
        // GIF->GIF: prior frame keep-prior, then current wins.
        assertEquals(
            "gif1-frame",
            selectImageBitmap(
                currentFileId = "gif2", gifForId = "gif1",
                gifBitmap = "gif1-frame", shownForId = null,
                shownBitmap = null, vectorReady = false,
                failed = false, filmstripBitmap = null
            )
        )
        assertEquals(
            "gif2-frame",
            selectImageBitmap(
                currentFileId = "gif2", gifForId = "gif2",
                gifBitmap = "gif2-frame", shownForId = null,
                shownBitmap = null, vectorReady = false,
                failed = false, filmstripBitmap = null
            )
        )
    }

    @Test
    fun failedNextReplacesPriorAndRapidSwitchIds() {
        // Still -> failed GIF: failure replaces the prior
        // picture, never hides behind it.
        assertNull(
            selectImageBitmap(
                currentFileId = "bad-gif", gifForId = null,
                gifBitmap = null, shownForId = "still",
                shownBitmap = "still-bitmap", vectorReady = false,
                failed = true, filmstripBitmap = null
            )
        )
        // Rapid W/E x20 alternating kinds: at every switch the
        // prior is keep-prior only until ready, then the ready
        // bitmap for the CURRENT id paints.
        var gifForId: String? = null
        var gifBitmap: String? = null
        var shownForId: String? = null
        var shownBitmap: String? = null
        repeat(20) { step ->
            val id = "file-$step"
            val isGif = step % 2 == 0
            val prior = gifBitmap ?: shownBitmap
            assertEquals(
                prior,
                selectImageBitmap(
                    id, gifForId, gifBitmap, shownForId,
                    shownBitmap, vectorReady = false,
                    failed = false, filmstripBitmap = null
                )
            )
            if (isGif) {
                gifForId = id; gifBitmap = "bmp-$step"
            } else {
                shownForId = id; shownBitmap = "bmp-$step"
            }
            assertEquals(
                "bmp-$step",
                selectImageBitmap(
                    id, gifForId, gifBitmap, shownForId,
                    shownBitmap, vectorReady = false,
                    failed = false, filmstripBitmap = null
                )
            )
        }
    }

    @Test
    fun neighbourPrefetchMemoryBoundedAndCacheKeyAligned() {
        // At most two neighbours, full decode only for bounded
        // local copies — memory stays capped on an 8 GB PC.
        val plan = neighbourPrefetchPlan(10, 100) { 1024L }
        assertEquals(listOf(9, 11), plan.map { it.index })
        assertTrue(plan.all { it.fullDecode })
        val huge = neighbourPrefetchPlan(10, 100) { 500L * 1024 * 1024 }
        assertTrue(huge.none { it.fullDecode })
        val remote = neighbourPrefetchPlan(10, 100) { null }
        assertTrue(remote.none { it.fullDecode })
        // Prefetch and switch decode share one cache key per
        // file+bound, so the switch is a cache hit.
        assertEquals(
            imageDecodeCacheKey("file-11", 1728),
            imageDecodeCacheKey("file-11", 1728)
        )
        assertTrue(
            imageDecodeCacheKey("file-11", 1728) !=
                imageDecodeCacheKey("file-11", 2048)
        )
    }

    @Test
    fun seekDragIssuesNoSeeksUntilSingleReleaseSeek() {
        val drag = SeekDragController()
        val seeks = mutableListOf<Long>()
        // Hold-drag across the bar: thumb moves, song keeps
        // playing, zero seeks issued.
        for (value in listOf(10_000L, 40_000L, 90_000L, 55_000L)) {
            drag.onDrag(value)
            assertEquals(value, drag.targetMs)
        }
        assertTrue(seeks.isEmpty())
        // Release: exactly one seek, to the released position.
        drag.onRelease()?.let { seeks += it }
        assertEquals(listOf(55_000L), seeks)
        assertNull(drag.targetMs)
        // A second release with no drag seeks nowhere.
        assertNull(drag.onRelease())
    }

    @Test
    fun seekDragCancelReturnsWithoutSeeking() {
        val drag = SeekDragController()
        drag.onDrag(30_000L)
        drag.onDrag(80_000L)
        drag.onCancel()
        assertNull(drag.targetMs)
        assertFalse(drag.dragging)
        assertNull(drag.onRelease())
        // Next drag after a cancel works normally.
        drag.onDrag(12_000L)
        assertEquals(12_000L, drag.onRelease())
    }
}
