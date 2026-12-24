package com.drdisagree.teledrive.presentation.preview

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The fetch-policy decisions behind spec Part 4: the default policy must
 * reproduce the full-screen preview's historical behaviour exactly (10 MB
 * cap, image/text/APK only, media streaming follows the preference), and
 * the DirectLook policy extends it in the three named ways only.
 */
class PreviewFetchPolicyTest {

    private val mb = 1024L * 1024

    @Test
    fun `default policy keeps the historical 10 MB cap`() {
        val policy = PreviewFetchPolicy.DEFAULT
        assertTrue(isAutoFetchable("image/png", "a.png", 10 * mb, policy))
        assertFalse(isAutoFetchable("image/png", "a.png", 10 * mb + 1, policy))
        assertTrue(isAutoFetchable("text/plain", "a.txt", 1 * mb, policy))
    }

    @Test
    fun `default policy does not fetch archives or media files`() {
        val policy = PreviewFetchPolicy.DEFAULT
        assertFalse(isAutoFetchable("application/zip", "a.zip", 1 * mb, policy))
        assertFalse(isAutoFetchable("video/mp4", "a.mp4", 1 * mb, policy))
    }

    @Test
    fun `default policy fetches documents whole on open within the cap`() {
        val policy = PreviewFetchPolicy.DEFAULT
        assertTrue(isAutoFetchable("application/pdf", "a.pdf", 1 * mb, policy))
        assertTrue(isAutoFetchable("application/epub+zip", "a.epub", 1 * mb, policy))
        assertTrue(isAutoFetchable("application/x-fictionbook+xml", "a.fb2", 1 * mb, policy))
        assertTrue(isAutoFetchable("application/x-cbz", "a.cbz", 1 * mb, policy))
        assertTrue(isAutoFetchable("application/x-mobipocket-ebook", "a.mobi", 1 * mb, policy))
        assertTrue(isAutoFetchable("application/octet-stream", "a.epub", 1 * mb, policy))
        assertFalse(isAutoFetchable("application/epub+zip", "a.epub", 10 * mb + 1, policy))
    }

    @Test
    fun `default policy streams media only with the preference`() {
        assertFalse(shouldStreamMedia(streamBeforeDownload = false, PreviewFetchPolicy.DEFAULT))
        assertTrue(shouldStreamMedia(streamBeforeDownload = true, PreviewFetchPolicy.DEFAULT))
    }

    @Test
    fun `extended policy streams media without the preference`() {
        val policy = PreviewFetchPolicy(streamMediaWithoutPreference = true)
        assertTrue(shouldStreamMedia(streamBeforeDownload = false, policy))
    }

    @Test
    fun `extended policy fetches archives and larger images up to its own cap`() {
        val policy = PreviewFetchPolicy(
            autoFetchLimitBytes = 64 * mb,
            streamMediaWithoutPreference = true,
            autoFetchArchives = true
        )
        assertTrue(isAutoFetchable("application/zip", "a.zip", 40 * mb, policy))
        assertTrue(isAutoFetchable("image/jpeg", "a.jpg", 64 * mb, policy))
        assertFalse(isAutoFetchable("image/jpeg", "a.jpg", 64 * mb + 1, policy))
        // Even the extended policy never auto-fetches a video file itself;
        // media reaches the preview through the stream, not a download.
        assertFalse(isAutoFetchable("video/mp4", "a.mp4", 1 * mb, policy))
    }

    @Test
    fun `desktop viewer opens big files directly with no wall`() {
        val policy = PreviewFetchPolicy.DESKTOP_VIEWER
        // His field-test files: 15 MB image, 16.7 MB HTML, big PDF.
        assertTrue(isAutoFetchable("image/jpeg", "flower.jpg", 15 * mb, policy))
        assertTrue(isAutoFetchable("text/html", "bookmarks.html", 17 * mb, policy))
        assertTrue(isAutoFetchable("application/pdf", "book.pdf", 200 * mb, policy))
        // Archives defer to the archive browser (ranged ZIP / streamed
        // 7z), so the resolver never downloads them blind.
        assertFalse(isAutoFetchable("application/zip", "Hidden 2.zip", 102 * mb, policy))
        assertFalse(isAutoFetchable("application/octet-stream", "a.7z", 50 * mb, policy))
        assertTrue(isArchiveFile("application/octet-stream", "a.rar"))
        // Media still streams, never downloads whole.
        assertFalse(isAutoFetchable("video/mp4", "a.mp4", 500 * mb, policy))
    }

    @Test
    fun `percent exists only when total is known`() {
        assertEquals(50, fetchProgressPercent(50, 100))
        assertEquals(100, fetchProgressPercent(150, 100))
        assertNull(fetchProgressPercent(50, 0))
        assertNull(fetchProgressPercent(50, -1))
    }

    @Test
    fun `desktop viewer fetches at preview priority above background work`() {
        // 2.1.2 image verdict: a small photo sat on Preparing behind
        // thumbnail generation because every download shared one
        // priority and Telegram thumbnails ran above it.
        assertTrue(
            PreviewFetchPolicy.DESKTOP_VIEWER.downloadPriority >
                com.drdisagree.teledrive.core.telegram.TelegramClient
                    .PRIORITY_NORMAL
        )
        assertTrue(
            com.drdisagree.teledrive.core.telegram.TelegramClient
                .PRIORITY_NORMAL >
                com.drdisagree.teledrive.core.telegram.TelegramClient
                    .PRIORITY_BACKGROUND
        )
        assertEquals(
            com.drdisagree.teledrive.core.telegram.TelegramClient
                .PRIORITY_NORMAL,
            PreviewFetchPolicy.DEFAULT.downloadPriority
        )
    }

    @Test
    fun `resolve-only video warm-up can never fetch bytes`() {
        // True videos are warmable and not auto-fetchable under
        // any policy, including the desktop viewer's.
        assertTrue(isResolveOnlyVideoWarmable("video/mp4", "a.mp4"))
        assertTrue(
            isResolveOnlyVideoWarmable("video/x-matroska", "a.mkv")
        )
        for (policy in listOf(
            PreviewFetchPolicy.DEFAULT,
            PreviewFetchPolicy.DESKTOP_VIEWER,
            PreviewFetchPolicy(
                autoFetchLimitBytes = Long.MAX_VALUE,
                streamMediaWithoutPreference = true,
                autoFetchArchives = true,
                openDirectly = true,
                deferArchivesToSurface = true
            )
        )) {
            assertFalse(
                isAutoFetchable("video/mp4", "a.mp4", 1, policy)
            )
            assertFalse(
                isAutoFetchable(
                    "video/x-matroska", "a.mkv", 1, policy
                )
            )
        }
        // Anything that could auto-fetch is not warmable.
        assertFalse(isResolveOnlyVideoWarmable("image/png", "a.png"))
        assertFalse(
            isResolveOnlyVideoWarmable("application/zip", "a.zip")
        )
        assertFalse(isResolveOnlyVideoWarmable("video/mp4", "a.zip"))
        assertFalse(
            isResolveOnlyVideoWarmable(
                "application/octet-stream", "a.mkv"
            )
        )
    }
}
