package com.drdisagree.teledrive.core.media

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
 * Audio coordinator slice (order 3, 2026-12-24): one coordinator
 * per TDLib file owns the download offset across source
 * instances; a main reader's seek claims the frontier at once
 * (no head->seek->head->seek flip-flop); a bounded probe still
 * restores to the playback window; empty means real EOF only.
 */
class Pc2116AudioCoordTest {

    @Test
    fun `main reader seek claims frontier with no flip-flop`() =
        runBlocking {
            val size = 64L * 1024L * 1024L
            val telegram = SingleDownloadTelegram(totalSize = size)
            val source = TelegramMediaByteSource(telegram, "coord-seek", audioCoordinator = true)
            try {
                source.size()
                readFully(source, 0L, 256 * 1024, mainReader = true)
                val seekAt = 40L * 1024L * 1024L
                readFully(source, seekAt, 256 * 1024, mainReader = true)
                readFully(
                    source, seekAt + 256L * 1024L, 256 * 1024,
                    mainReader = true
                )
                val offsets = telegram.rangeRequests.map { it.first }
                assertEquals(
                    "prime then seek, never restored to head: $offsets",
                    listOf(0L, seekAt), offsets
                )
            } finally {
                source.close()
            }
        }

    @Test
    fun `restart prime resets stale seek window for probe restore`() =
        runBlocking {
            val size = 64L * 1024L * 1024L
            val telegram = SingleDownloadTelegram(totalSize = size)
            val seekAt = 40L * 1024L * 1024L
            val first = TelegramMediaByteSource(telegram, "coord-inherit", audioCoordinator = true)
            try {
                first.size()
                readFully(first, seekAt, 256 * 1024, mainReader = true)
            } finally {
                first.close()
            }
            val second = TelegramMediaByteSource(telegram, "coord-inherit", audioCoordinator = true)
            try {
                second.size()
                // Bounded tail probe in the restarted session
                // restores to the head, not to the stale seek
                // window from the earlier session.
                val probeAt = size - 128L * 1024L
                readFully(second, probeAt, 128 * 1024, mainReader = false)
                assertEquals(
                    "probe restores to restarted head window",
                    0L, telegram.rangeRequests.last().first
                )
            } finally {
                second.close()
            }
        }

    @Test
    fun `empty only at real EOF, mid-file read waits for data`() =
        runBlocking {
            val size = 4L * 1024L * 1024L
            val telegram = SingleDownloadTelegram(
                totalSize = size,
                bytesPerSecond = 2L * 1024L * 1024L
            )
            val source = TelegramMediaByteSource(telegram, "coord-eof", audioCoordinator = true)
            try {
                assertEquals(size, source.size())
                // At/past the real end: empty is EOF.
                assertTrue(source.read(size, 1024).isEmpty())
                // Mid-file with nothing downloaded yet: waits and
                // returns data, never an empty "EOF".
                val data = withTimeout(15_000) {
                    source.read(2L * 1024L * 1024L, 64 * 1024, mainReader = true)
                }
                assertEquals(64 * 1024, data.size)
            } finally {
                source.close()
            }
        }

    @Test
    fun `coordinator evicted on last close, kept while replacement open`() =
        runBlocking {
            val telegram = SingleDownloadTelegram(totalSize = 8L * 1024L * 1024L)
            val fileId = "coord-evict".hashCode()
            val first = TelegramMediaByteSource(telegram, "coord-evict", audioCoordinator = true)
            val second = TelegramMediaByteSource(telegram, "coord-evict", audioCoordinator = true)
            try {
                first.size(); second.size()
                assertTrue(coordinatorFileIds().contains(fileId))
                first.close()
                assertTrue(
                    "replacement still holds coordinator",
                    coordinatorFileIds().contains(fileId)
                )
            } finally {
                first.close(); second.close()
            }
            assertTrue(
                "evicted after last close: ${coordinatorFileIds()}",
                !coordinatorFileIds().contains(fileId)
            )
        }

    @Suppress("UNCHECKED_CAST")
    private fun coordinatorFileIds(): Set<Int> {
        // Private companion vals compile to static fields on the
        // outer class; search both shapes for the coordinators map.
        val outer = TelegramMediaByteSource::class.java
        val companion = outer.getDeclaredField("Companion")
            .apply { isAccessible = true }.get(null)
        for ((owner, instance) in listOf(
            outer to null, companion.javaClass to companion
        )) {
            for (field in owner.declaredFields) {
                if (!field.name.contains("coordinators")) continue
                field.isAccessible = true
                val map = field.get(instance) as? Map<Int, *>
                if (map != null) return map.keys.toSet()
            }
        }
        error("coordinators map not found")
    }

    private suspend fun readFully(
        source: MediaByteSource,
        position: Long,
        count: Int,
        mainReader: Boolean
    ): ByteArray = withTimeout(20_000) {
        val out = ByteArray(count)
        var filled = 0
        while (filled < count) {
            val data = source.read(
                position + filled, count - filled, mainReader
            )
            if (data.isEmpty()) {
                kotlinx.coroutines.delay(25L)
                continue
            }
            System.arraycopy(data, 0, out, filled, data.size)
            filled += data.size
        }
        out
    }

    /** Single-download TDLib semantics: re-target resets prefix. */
    private class SingleDownloadTelegram(
        private val totalSize: Long,
        private val bytesPerSecond: Long = 16L * 1024L * 1024L
    ) : TelegramClient by unused() {
        val rangeRequests: MutableList<Pair<Long, Long>> =
            Collections.synchronizedList(mutableListOf())

        @Volatile private var offset = 0L
        @Volatile private var limit = 0L
        @Volatile private var requestedAtMs = 0L
        @Volatile private var requested = false
        @Volatile private var cancelled = false

        private fun prefix(): Long {
            if (!requested || cancelled) return 0L
            val elapsed = System.currentTimeMillis() - requestedAtMs
            val grown = elapsed * bytesPerSecond / 1_000L
            val cap = if (limit == 0L) totalSize - offset
            else minOf(limit, totalSize - offset)
            return minOf(grown, cap).coerceAtLeast(0L)
        }

        override suspend fun resolveFile(
            remoteFileId: String
        ): TelegramFileInfo = info(remoteFileId.hashCode())

        override suspend fun getFileInfo(fileId: Int): TelegramFileInfo =
            info(fileId)

        override suspend fun requestFileRange(
            fileId: Int, offset: Long, limit: Long
        ) {
            rangeRequests += offset to limit
            this.offset = offset
            this.limit = limit
            requestedAtMs = System.currentTimeMillis()
            cancelled = false
            requested = true
        }

        override suspend fun readFilePart(
            fileId: Int, offset: Long, count: Long
        ): ByteArray {
            val coveredEnd = this.offset + prefix()
            if (offset < this.offset || offset >= coveredEnd) {
                return ByteArray(0)
            }
            val available = minOf(count, coveredEnd - offset)
            return ByteArray(available.toInt()) { 0x2A }
        }

        override suspend fun cancelFileDownload(fileId: Int) {
            cancelled = true
        }

        override fun fileUpdates(fileId: Int): Flow<TelegramFileInfo> =
            MutableSharedFlow()

        private fun info(fileId: Int): TelegramFileInfo {
            val prefix = prefix()
            return TelegramFileInfo(
                fileId = fileId,
                sizeBytes = totalSize,
                localPath = null,
                isDownloadingCompleted = prefix > 0L &&
                    offset + prefix >= totalSize,
                isDownloadingActive = requested && !cancelled,
                downloadOffset = offset,
                downloadedPrefixSize = prefix
            )
        }
    }
}
