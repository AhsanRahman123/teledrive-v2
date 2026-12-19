package com.drdisagree.teledrive.core.media

import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import com.drdisagree.teledrive.testing.unused
import java.util.Collections
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.5 old-player restore, byte-source level, reproducing
 * Pranto's sequence against a fake Telegram with true
 * single-download semantics (one download per file, re-target
 * resets the prefix, prefix grows over time; reads return only
 * bytes actually downloaded, empty when nothing is there yet):
 *
 * - open primes an unlimited download from byte 0 (Preparing fast);
 * - sequential playback reads land;
 * - a seek read re-targets the one download to the seek position,
 *   unlimited, and lands with data (readout and picture move);
 * - parted files behave the same per part;
 * - progress numbers are honest from the first poll.
 *
 * Reads are serialized by the caller (the stream server's read
 * lock), exactly as the old player did, so these tests read one
 * at a time.
 */
class OldPlayerRestoreStreamTest {

    @Test
    fun `open primes unlimited from zero and sequential reads land`() = runBlocking {
        val telegram = SingleDownloadTelegram(totalSize = 2_000L * 1024 * 1024)
        val source = TelegramMediaByteSource(telegram, "remote")
        try {
            assertEquals(2_000L * 1024 * 1024, source.size())
            assertEquals(
                "resolve primes from byte 0, unlimited",
                listOf(0L to 0L), telegram.rangeRequests.toList()
            )
            var position = 0L
            repeat(4) {
                val data = readFully(source, position, 256 * 1024)
                assertEquals(256 * 1024, data.size)
                position += data.size
            }
        } finally {
            source.close()
        }
    }

    @Test
    fun `seek read retargets unlimited to seek position and lands`() = runBlocking {
        val telegram = SingleDownloadTelegram(totalSize = 2_000L * 1024 * 1024)
        val source = TelegramMediaByteSource(telegram, "remote")
        try {
            source.size()
            val first = readFully(source, 0L, 256 * 1024)
            assertEquals(256 * 1024, first.size)
            // Seek click to 1:19:30 of a 2.2 GB movie, roughly.
            val seekAt = 1_400L * 1024 * 1024
            val seekData = readFully(source, seekAt, 256 * 1024)
            assertEquals("seek lands with data", 256 * 1024, seekData.size)
            assertEquals(
                "download re-targeted to the seek position, unlimited",
                seekAt to 0L, telegram.rangeRequests.last()
            )
            // Playback continues from there without another re-target
            // fight: the next sequential read lands too.
            val next = readFully(source, seekAt + 256 * 1024, 256 * 1024)
            assertEquals(256 * 1024, next.size)
        } finally {
            source.close()
        }
    }

    @Test
    fun `range-only consumer does not prime from zero`() = runBlocking {
        val telegram = SingleDownloadTelegram(totalSize = 500L * 1024 * 1024)
        val source = TelegramMediaByteSource(
            telegram, "remote", primeFromStart = false
        )
        try {
            source.size()
            assertTrue(
                "no whole-file prime for archive readers",
                telegram.rangeRequests.isEmpty()
            )
            val tail = 499L * 1024 * 1024
            val data = readFully(source, tail, 64 * 1024)
            assertEquals(64 * 1024, data.size)
            // v1 range-only rule: request exactly the window needed,
            // never an unbounded download from the tail.
            assertEquals(tail to 64L * 1024, telegram.rangeRequests.last())
        } finally {
            source.close()
        }
    }

    @Test
    fun `parted seek fetches the part holding the position`() = runBlocking {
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
            assertEquals(partSize * 3, source.size())
            val first = readFully(source, 0L, 256 * 1024)
            assertEquals(256 * 1024, first.size)
            val seekAt = partSize * 2 + 10L * 1024 * 1024
            val seekData = readFully(source, seekAt, 256 * 1024)
            assertEquals("parted seek lands with data", 256 * 1024, seekData.size)
            assertTrue(
                "a download was requested for the seek part",
                telegram.rangeRequests.any { it.second == 0L }
            )
        } finally {
            source.close()
        }
    }

    @Test
    fun `progress has honest numbers from the first poll`() = runBlocking {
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
     * Fills [count] bytes the way the stream server does: old reads
     * return whatever is downloaded immediately, so a partial read
     * is normal and the caller loops.
     */
    private suspend fun readFully(
        source: MediaByteSource,
        position: Long,
        count: Int
    ): ByteArray = withTimeout(15_000) {
        val out = ByteArray(count)
        var filled = 0
        while (filled < count) {
            val data = source.read(position + filled, count - filled)
            if (data.isEmpty()) {
                kotlinx.coroutines.delay(25L)
                continue
            }
            System.arraycopy(data, 0, out, filled, data.size)
            filled += data.size
        }
        out
    }

    /**
     * True TDLib single-download semantics: one download per file,
     * requestFileRange re-targets it and resets the downloaded
     * prefix to zero; the prefix then grows at a fixed rate.
     * readFilePart returns only bytes actually downloaded (empty
     * when the range has nothing yet), as the old player relied on.
     */
    private class SingleDownloadTelegram(
        private val totalSize: Long,
        private val bytesPerSecond: Long = 8L * 1024 * 1024
    ) : TelegramClient by unused() {
        val rangeRequests: MutableList<Pair<Long, Long>> =
            Collections.synchronizedList(mutableListOf())

        private class Download {
            @Volatile var offset = 0L
            @Volatile var limit = 0L
            @Volatile var requestedAtMs = 0L
            @Volatile var cancelled = false
            @Volatile var requested = false
        }

        private val downloads =
            java.util.concurrent.ConcurrentHashMap<Int, Download>()

        private fun download(fileId: Int): Download =
            downloads.getOrPut(fileId) { Download() }

        private fun prefix(fileId: Int): Long {
            val dl = download(fileId)
            if (!dl.requested || dl.cancelled) return 0L
            val elapsed = System.currentTimeMillis() - dl.requestedAtMs
            val grown = elapsed * bytesPerSecond / 1_000L
            val cap = if (dl.limit == 0L) {
                totalSize - dl.offset
            } else {
                minOf(dl.limit, totalSize - dl.offset)
            }
            return minOf(grown, cap).coerceAtLeast(0L)
        }

        override suspend fun resolveFile(remoteFileId: String): TelegramFileInfo =
            info(remoteFileId.hashCode())

        override suspend fun getFileInfo(fileId: Int): TelegramFileInfo =
            info(fileId)

        override suspend fun requestFileRange(fileId: Int, offset: Long, limit: Long) {
            rangeRequests += offset to limit
            val dl = download(fileId)
            dl.offset = offset
            dl.limit = limit
            dl.requestedAtMs = System.currentTimeMillis()
            dl.cancelled = false
            dl.requested = true
        }

        override suspend fun readFilePart(
            fileId: Int,
            offset: Long,
            count: Long
        ): ByteArray {
            val dl = download(fileId)
            val coveredEnd = dl.offset + prefix(fileId)
            if (offset < dl.offset || offset >= coveredEnd) return ByteArray(0)
            val available = minOf(count, coveredEnd - offset)
            return ByteArray(available.toInt()) { 0x2A }
        }

        override suspend fun cancelFileDownload(fileId: Int) {
            download(fileId).cancelled = true
        }

        override fun fileUpdates(fileId: Int): Flow<TelegramFileInfo> =
            MutableSharedFlow()

        private fun info(fileId: Int): TelegramFileInfo {
            val dl = download(fileId)
            val prefix = prefix(fileId)
            return TelegramFileInfo(
                fileId = fileId,
                sizeBytes = totalSize,
                localPath = null,
                isDownloadingCompleted = prefix > 0L &&
                    dl.offset + prefix >= totalSize,
                isDownloadingActive = dl.requested && !dl.cancelled,
                downloadOffset = dl.offset,
                downloadedPrefixSize = prefix
            )
        }
    }
}
