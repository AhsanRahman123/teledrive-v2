package com.drdisagree.teledrive.core.media

import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import com.drdisagree.teledrive.testing.unused
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.3 stream-source verdicts from the 2.1.2 video field test:
 * resolving pulled the whole movie from byte 0 and every probe
 * re-targeted the one Telegram download (network collapse during
 * Preparing), reads trusted holes in a partial download (green
 * corruption), and waiting timed out at 30 s and truncated the
 * response.
 */
class StreamByteSourceFix213Test {

    @Test
    fun `download window is bounded for large files and whole for small`() {
        val (offset, limit) = streamDownloadWindow(
            position = 500L * 1024 * 1024,
            count = 256L * 1024,
            totalSize = 2_200L * 1024 * 1024
        )
        assertEquals(500L * 1024 * 1024, offset)
        assertTrue("window must be bounded, was $limit", limit in 1..(64L * 1024 * 1024))

        val (smallOffset, smallLimit) = streamDownloadWindow(0L, 256L * 1024, 637L * 1024)
        assertEquals(0L, smallOffset)
        assertEquals("small file downloads whole", 0L, smallLimit)
    }

    @Test
    fun `resolving a streamed file starts no download`() = runBlocking {
        val telegram = FakeTelegram(totalSize = 2_200L * 1024 * 1024)
        val source = TelegramMediaByteSource(telegram, "remote")
        assertEquals(2_200L * 1024 * 1024, source.size())
        assertTrue(
            "size probe must not pull the movie",
            telegram.rangeRequests.isEmpty()
        )
        source.close()
    }

    @Test
    fun `first read at resume point opens a bounded window there`() = runBlocking {
        val telegram = FakeTelegram(totalSize = 2_200L * 1024 * 1024)
        val source = TelegramMediaByteSource(telegram, "remote")
        val resumeAt = 900L * 1024 * 1024
        val data = source.read(resumeAt, 100_000)
        assertEquals(100_000, data.size)
        assertEquals(1, telegram.rangeRequests.size)
        val (offset, limit) = telegram.rangeRequests.single()
        assertEquals("window opens at the resume point", resumeAt, offset)
        assertTrue("window is bounded", limit in 1..(64L * 1024 * 1024))
        source.close()
        assertTrue("leaving cancels the download", telegram.cancelled)
    }

    @Test
    fun `read never returns hole bytes from a partial download`() = runBlocking {
        // The local file answers zeroes for anything not downloaded
        // and short reads at first; the source must wait for true
        // coverage instead of handing zeroes to the decoder.
        val telegram = FakeTelegram(
            totalSize = 12L * 1024 * 1024,
            shortReadsBeforeFull = 2
        )
        val source = TelegramMediaByteSource(telegram, "remote")
        val data = source.read(0L, 50_000)
        assertEquals(50_000, data.size)
        assertTrue(
            "data must be the real bytes, not zero holes",
            data.all { it == FakeTelegram.BYTE }
        )
        source.close()
    }

    @Test
    fun `progress reports the true downloaded prefix`() = runBlocking {
        val telegram = FakeTelegram(totalSize = 8L * 1024 * 1024)
        val source = TelegramMediaByteSource(telegram, "remote")
        source.read(0L, 10_000)
        val progress = source.progress()
        assertTrue(progress != null)
        assertEquals(8L * 1024 * 1024, progress!!.totalBytes)
        assertTrue(progress.percentOfFile in 0..100)
        source.close()
    }

    /**
     * A Telegram stand-in whose download covers exactly the last
     * requested window, instantly — enough to pin window targeting,
     * coverage gating and cancellation without a network.
     */
    private class FakeTelegram(
        private val totalSize: Long,
        private val shortReadsBeforeFull: Int = 0
    ) : TelegramClient by unused() {
        val rangeRequests = mutableListOf<Pair<Long, Long>>()
        var cancelled = false
        private var downloadOffset = 0L
        private var downloadedPrefix = 0L
        private var shortReadsLeft = shortReadsBeforeFull

        override suspend fun resolveFile(remoteFileId: String): TelegramFileInfo =
            info()

        override suspend fun getFileInfo(fileId: Int): TelegramFileInfo = info()

        override suspend fun requestFileRange(fileId: Int, offset: Long, limit: Long) {
            rangeRequests += offset to limit
            downloadOffset = offset
            downloadedPrefix = if (limit == 0L) {
                totalSize - offset
            } else {
                minOf(limit, totalSize - offset)
            }
        }

        override suspend fun readFilePart(
            fileId: Int,
            offset: Long,
            count: Long
        ): ByteArray {
            val covered = offset >= downloadOffset &&
                offset + count <= downloadOffset + downloadedPrefix
            if (!covered) return ByteArray(count.toInt()) // zero holes
            if (shortReadsLeft > 0) {
                shortReadsLeft--
                return ByteArray((count / 2).toInt()) { BYTE }
            }
            return ByteArray(count.toInt()) { BYTE }
        }

        override suspend fun cancelFileDownload(fileId: Int) {
            cancelled = true
        }

        override fun fileUpdates(fileId: Int): Flow<TelegramFileInfo> = emptyFlow()

        private fun info() = TelegramFileInfo(
            fileId = 7,
            sizeBytes = totalSize,
            localPath = null,
            isDownloadingCompleted = downloadOffset + downloadedPrefix >= totalSize &&
                downloadedPrefix > 0L,
            isDownloadingActive = rangeRequests.isNotEmpty(),
            downloadOffset = downloadOffset,
            downloadedPrefixSize = downloadedPrefix
        )

        companion object {
            const val BYTE: Byte = 0x2A
        }
    }
}
