package com.drdisagree.teledrive.core.media

import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import com.drdisagree.teledrive.testing.unused
import java.util.Collections
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.4 stream ownership gates, reproducing his exact failure at
 * the level testable without his PC: concurrent readers (main,
 * abandoned seek connection, read-ahead) against a fake Telegram
 * with true single-download semantics — one download per file,
 * requestFileRange resets the prefix, prefix grows over time.
 * 2.1.3 let every reader re-target that window forever; the live
 * seek starved at ~19 KB/s. Now only the newest foreground reader
 * owns the window, abandoned/background readers never re-target,
 * and the live seek gets its data.
 */
class StreamWindowFix214Test {

    @Test
    fun `arbiter - only newest foreground claims, background never does`() {
        val arbiter = StreamWindowArbiter()
        val total = 2_000L * 1024 * 1024
        val first = arbiter.claim(0L, 512L * 1024, total, background = false)!!
        assertTrue(first.mustRequest)
        // Inside the live window: shares, no re-target.
        val inside = arbiter.claim(1024L * 1024, 512L * 1024, total, background = false)!!
        assertTrue(!inside.mustRequest)
        assertEquals(first.generation, inside.generation)
        // Background outside the window: no claim, no re-target.
        val bg = arbiter.claim(900L * 1024 * 1024, 512L * 1024, total, background = true)
        assertEquals(null, bg)
        // A seek claims a new generation; the old owner is superseded.
        val seek = arbiter.claim(900L * 1024 * 1024, 512L * 1024, total, background = false)!!
        assertTrue(seek.mustRequest)
        assertTrue(arbiter.isCurrent(seek.generation))
        assertTrue(!arbiter.isCurrent(first.generation))
    }

    @Test
    fun `concurrent readers - abandoned exits, live seek gets data, retargets bounded`() =
        runBlocking {
            val telegram = SingleDownloadTelegram(totalSize = 2_000L * 1024 * 1024)
            val source = TelegramMediaByteSource(telegram, "remote")
            try {
                // Abandoned connection from before the seek: reads at
                // the old position and would wait for its window.
                val abandoned = async { source.read(0L, 512 * 1024) }
                // Wait until it has claimed/requested its window.
                withTimeout(5_000) {
                    while (telegram.rangeRequests.isEmpty()) delay(10)
                }
                // Read-ahead at a third position must not compete.
                val readAhead = async {
                    source.read(300L * 1024 * 1024, 512 * 1024, background = true)
                }
                // The live seek: newest foreground reader.
                val seekAt = 900L * 1024 * 1024
                val seek = async { source.read(seekAt, 512 * 1024) }

                val seekData = withTimeout(10_000) { seek.await() }
                assertEquals("seek lands with data", 512 * 1024, seekData.size)
                val abandonedData = withTimeout(5_000) { abandoned.await() }
                assertEquals(
                    "abandoned reader is cancelled/superseded, not fighting",
                    0, abandonedData.size
                )
                val bgData = withTimeout(10_000) { readAhead.await() }
                assertEquals("background read-ahead gives up empty", 0, bgData.size)
                assertTrue(
                    "re-target count bounded, was ${telegram.rangeRequests}",
                    telegram.rangeRequests.size <= 3
                )
                assertEquals(
                    "last window is the seek position",
                    seekAt, telegram.rangeRequests.last().first
                )
            } finally {
                source.close()
            }
        }

    @Test
    fun `sequential playback inside window does not retarget`() = runBlocking {
        val telegram = SingleDownloadTelegram(totalSize = 2_000L * 1024 * 1024)
        val source = TelegramMediaByteSource(telegram, "remote")
        try {
            var position = 100L * 1024 * 1024
            repeat(8) {
                val data = withTimeout(10_000) { source.read(position, 512 * 1024) }
                assertEquals(512 * 1024, data.size)
                position += 512L * 1024
            }
            assertEquals(
                "one window request for sequential reads",
                1, telegram.rangeRequests.size
            )
        } finally {
            source.close()
        }
    }

    @Test
    fun `parted far seek never queues behind a dead read`() = runBlocking {
        val partSize = 100L * 1024 * 1024
        val telegram = SingleDownloadTelegram(totalSize = partSize)
        val parts = listOf(
            MediaPart("part0", 0L, partSize),
            MediaPart("part1", partSize, partSize),
            MediaPart("part2", partSize * 2, partSize)
        )
        val source = PartedMediaByteSource(
            telegram, StreamCrypto(), parts,
            encrypted = false, contentKey = null
        )
        try {
            // Dead read in part 0 holding the mutex, waiting coverage.
            val dead = async { source.read(0L, 512 * 1024) }
            withTimeout(5_000) {
                while (telegram.rangeRequests.isEmpty()) delay(10)
            }
            // Far seek into part 2 must supersede it, not queue.
            val seek = async { source.read(partSize * 2, 512 * 1024) }
            val seekData = withTimeout(10_000) { seek.await() }
            assertEquals("far seek gets data", 512 * 1024, seekData.size)
            val deadData = withTimeout(5_000) { dead.await() }
            assertEquals("dead read released the mutex empty", 0, deadData.size)
        } finally {
            source.close()
        }
    }

    @Test
    fun `parted progress has numbers before any part opens`() = runBlocking {
        val partSize = 50L * 1024 * 1024
        val source = PartedMediaByteSource(
            SingleDownloadTelegram(totalSize = partSize), StreamCrypto(),
            listOf(MediaPart("p0", 0L, partSize), MediaPart("p1", partSize, partSize)),
            encrypted = false, contentKey = null
        )
        try {
            val progress = source.progress()
            assertTrue(progress != null)
            assertEquals(partSize * 2, progress!!.totalBytes)
            assertEquals(0L, progress.downloadedBytes)
        } finally {
            source.close()
        }
    }

    /**
     * True TDLib single-download semantics: one download per file,
     * requestFileRange re-targets it and resets the downloaded
     * prefix to zero; the prefix then grows at a fixed rate.
     * Every fileId shares the same state, which is the harshest
     * case for parted files too.
     */
    private class SingleDownloadTelegram(
        private val totalSize: Long,
        private val bytesPerSecond: Long = 4L * 1024 * 1024
    ) : TelegramClient by unused() {
        val rangeRequests: MutableList<Pair<Long, Long>> =
            Collections.synchronizedList(mutableListOf())
        @Volatile private var downloadOffset = 0L
        @Volatile private var windowLimit = 0L
        @Volatile private var requestedAtMs = 0L
        @Volatile private var cancelled = false

        private fun prefix(): Long {
            if (rangeRequests.isEmpty() || cancelled) return 0L
            val elapsed = System.currentTimeMillis() - requestedAtMs
            val grown = elapsed * bytesPerSecond / 1_000L
            val cap = if (windowLimit == 0L) {
                totalSize - downloadOffset
            } else {
                minOf(windowLimit, totalSize - downloadOffset)
            }
            return minOf(grown, cap).coerceAtLeast(0L)
        }

        override suspend fun resolveFile(remoteFileId: String): TelegramFileInfo =
            info()

        override suspend fun getFileInfo(fileId: Int): TelegramFileInfo = info()

        override suspend fun requestFileRange(fileId: Int, offset: Long, limit: Long) {
            rangeRequests += offset to limit
            downloadOffset = offset
            windowLimit = limit
            requestedAtMs = System.currentTimeMillis()
            cancelled = false
        }

        override suspend fun readFilePart(
            fileId: Int,
            offset: Long,
            count: Long
        ): ByteArray {
            val covered = offset >= downloadOffset &&
                offset + count <= downloadOffset + prefix()
            return if (covered) {
                ByteArray(count.toInt()) { 0x2A }
            } else {
                ByteArray(count.toInt()) // zero holes, must never be served
            }
        }

        override suspend fun cancelFileDownload(fileId: Int) {
            cancelled = true
        }

        // Never emits: readers wake on their recheck interval,
        // like a quiet TDLib file with no updates yet.
        override fun fileUpdates(fileId: Int): Flow<TelegramFileInfo> =
            MutableSharedFlow()

        private fun info(): TelegramFileInfo {
            val prefix = prefix()
            return TelegramFileInfo(
                fileId = 7,
                sizeBytes = totalSize,
                localPath = null,
                isDownloadingCompleted = prefix > 0L &&
                    downloadOffset + prefix >= totalSize,
                isDownloadingActive = rangeRequests.isNotEmpty() && !cancelled,
                downloadOffset = downloadOffset,
                downloadedPrefixSize = prefix
            )
        }
    }
}
