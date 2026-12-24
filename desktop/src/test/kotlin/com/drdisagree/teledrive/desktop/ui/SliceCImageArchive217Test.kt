package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.desktop.archive.ArchiveEntryInfo
import com.drdisagree.teledrive.desktop.archive.ArchiveExtractionQueue
import com.drdisagree.teledrive.desktop.ui.image.ImageLoadState
import com.drdisagree.teledrive.desktop.ui.image.ImageSafeArea
import com.drdisagree.teledrive.desktop.ui.image.ImageTransformState
import com.drdisagree.teledrive.desktop.ui.image.displayedSize
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice C (2.1.7): image fit inside the safe area, the loading
 * state machine with no infinite state, and the archive latest-open
 * race settling honestly.
 */
class SliceCImageArchive217Test {

    private val safe = ImageSafeArea.of(
        viewportWidth = 1920f,
        viewportHeight = 1080f,
        topChromePx = 80f,
        bottomChromePx = 160f
    )

    @Test
    fun `fit base shows whole image centred in safe area for every shape`() {
        // Portrait, landscape, tiny, huge, panorama, square.
        val shapes = listOf(
            1080 to 1920, 4000 to 3000, 64 to 64,
            12000 to 9000, 8000 to 500, 500 to 8000, 1920 to 1080
        )
        for ((w, h) in shapes) {
            val state = ImageTransformState().apply { resetToFit() }
            assertTrue(state.isFitBase)
            val (dw, dh) = state.displayedSize(safe, w, h)
            assertTrue("$w x $h width $dw <= ${safe.width}", dw <= safe.width + 0.5f)
            assertTrue("$w x $h height $dh <= ${safe.height}", dh <= safe.height + 0.5f)
            // Fit fills one dimension: never tiny in empty space.
            assertTrue(
                "$w x $h fills safe area ($dw x $dh)",
                dw >= safe.width - 1f || dh >= safe.height - 1f
            )
            assertEquals(0f, state.offsetX, 0f)
            assertEquals(0f, state.offsetY, 0f)
        }
    }

    @Test
    fun `rotated fit stays inside safe area`() {
        for (turns in 1..3) {
            val state = ImageTransformState().apply {
                resetToFit()
                repeat(turns) { rotate(clockwise = true) }
            }
            val (dw, dh) = state.displayedSize(safe, 4000, 1000)
            assertTrue("turn $turns width", dw <= safe.width + 0.5f)
            assertTrue("turn $turns height", dh <= safe.height + 0.5f)
        }
    }

    @Test
    fun `safe area centre shifts between chrome reserves`() {
        // Top 80, bottom 160: centre sits 40px above viewport centre.
        assertEquals(840f, safe.height, 0.5f)
        assertEquals(-40f, safe.centreShiftY, 0.5f)
        // Chrome can never eat the whole picture on a short window.
        val short = ImageSafeArea.of(800f, 300f, 80f, 160f)
        assertTrue(short.height >= 120f)
    }

    @Test
    fun `zoom slider wheel buttons share one zoom`() {
        val state = ImageTransformState().apply { resetToFit() }
        state.zoomInCentre(safe.width, safe.height, 2000, 1000)
        val byButton = state.zoom
        state.resetToFit()
        state.setZoomCentre(byButton)
        assertEquals(byButton, state.zoom, 1e-4f)
        state.resetToFit()
        state.zoomByWheelSteps(
            1f, 0f, 0f, safe.width, safe.height, 2000, 1000
        )
        assertTrue(state.zoom > 1f)
        // Slider fraction round-trips the same zoom.
        val fraction = ImageTransformState.zoomBarFraction(state.zoom)
        assertEquals(
            state.zoom,
            ImageTransformState.zoomForBarFraction(fraction),
            1e-3f
        )
    }

    @Test
    fun `loading machine never stays loading forever`() {
        var state: ImageLoadState = ImageLoadState.start(nowMs = 0L)
        assertTrue(state.isLoading)
        state = state.onTick(14_999L)
        assertTrue(state.isLoading)
        state = state.onTick(15_000L)
        assertTrue(state is ImageLoadState.Failed)
        assertTrue(state.canRetry)
        // Retry restarts with a fresh deadline; success is terminal.
        state = state.onRetry(nowMs = 20_000L)
        assertTrue(state.isLoading)
        state = state.onSuccess()
        assertEquals(ImageLoadState.Shown, state)
        assertEquals(ImageLoadState.Shown, state.onTick(999_999L))
        assertEquals(ImageLoadState.Shown, state.onFailure("late"))
        // Failure from loading names itself and can retry.
        val failed = ImageLoadState.start(0L).onFailure("boom")
        assertTrue(failed.canRetry)
    }

    @Test
    fun `cached open after stuck open settles opening state`() {
        val tempRoot = Files.createTempDirectory("slice-c-archive").toFile()
        try {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val state = ArchiveBrowserState(
                archivePath = File(tempRoot, "missing.zip").absolutePath,
                tempRoot = tempRoot,
                queue = ArchiveExtractionQueue(scope),
                scope = scope
            )
            val cached = ArchiveEntryInfo(
                "photos/b.png", 4L, 4L, false, null, false
            )
            File(tempRoot, archiveEntryCacheName(cached.path))
                .writeBytes(byteArrayOf(1, 2, 3, 4))
            val uncached = ArchiveEntryInfo(
                "photos/a.png", 10L, 10L, false, null, false
            )
            // Open the uncached entry first (no reader: honest error),
            // then the cached one — the exact stuck-openingEntry race.
            state.openEntry(uncached) { }
            var delivered: File? = null
            state.openEntry(cached) { delivered = it }
            assertEquals(4L, delivered?.length())
            assertNull(
                "openingEntry must settle, never stick",
                state.openingEntry
            )
            assertEquals(cached.path, state.openedEntryPath)
            assertEquals(cached, state.lastOpenEntry)
            // Sibling index follows the delivered entry, not a stale open.
            state.dispose()
            assertNull(state.openingEntry)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `uncached open without reader fails honestly not forever`() {
        val tempRoot = Files.createTempDirectory("slice-c-archive2").toFile()
        try {
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
            val state = ArchiveBrowserState(
                archivePath = File(tempRoot, "missing.zip").absolutePath,
                tempRoot = tempRoot,
                queue = ArchiveExtractionQueue(scope),
                scope = scope
            )
            val entry = ArchiveEntryInfo(
                "photos/a.png", 10L, 10L, false, null, false
            )
            state.openEntry(entry) { }
            assertNull(state.openingEntry)
            assertTrue(state.openError != null)
            assertEquals(entry, state.lastOpenEntry)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun `near black frame luminance is below threshold`() {
        val black = java.awt.image.BufferedImage(
            64, 64, java.awt.image.BufferedImage.TYPE_INT_RGB
        )
        val bright = java.awt.image.BufferedImage(
            64, 64, java.awt.image.BufferedImage.TYPE_INT_RGB
        )
        val g = bright.createGraphics()
        g.color = java.awt.Color(200, 180, 160)
        g.fillRect(0, 0, 64, 64)
        g.dispose()
        assertTrue(
            com.drdisagree.teledrive.desktop.media.meanLuminance(black) <
                com.drdisagree.teledrive.desktop.media.NEAR_BLACK_LUMA
        )
        assertTrue(
            com.drdisagree.teledrive.desktop.media.meanLuminance(bright) >
                com.drdisagree.teledrive.desktop.media.NEAR_BLACK_LUMA
        )
    }

    @Test
    fun `count query counts the same scope it pages`() {
        val spec = com.drdisagree.teledrive.domain.model.FileQuerySpec(
            categories = listOf(
                com.drdisagree.teledrive.domain.model.FileCategory.VIDEO
            )
        )
        val countSql = com.drdisagree.teledrive.data.local
            .FileQueryBuilder.buildCount(spec).sql
        val pageSql = com.drdisagree.teledrive.data.local
            .FileQueryBuilder.build(spec).sql
        assertTrue(countSql.contains("SELECT COUNT(*) FROM files"))
        // Anchor at the files table: the WITH RECURSIVE prefix has
        // its own WHERE clauses. The count carries no ORDER BY
        // (2026-12-24: sorting the match set just to count it was
        // waste); the WHERE scope must still be identical.
        assertTrue(!countSql.contains("ORDER BY"))
        assertTrue(
            countSql.substringAfter("FROM files WHERE") ==
                pageSql.substringAfter("FROM files WHERE")
                    .substringBefore(" ORDER BY")
        )
    }
}
