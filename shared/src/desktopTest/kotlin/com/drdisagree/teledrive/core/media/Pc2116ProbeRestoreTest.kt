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
 * Slice C 2026-12-24: a demuxer tail probe on a long MP3 with
 * no TLEN re-targeted the one Telegram download window to EOF
 * and left it there, starving the head prime (LIFE recordings:
 * Loading 0:00, duration shown, position never advances).
 * An isolated small read far from the playback frontier must
 * hand the window back to playback after serving; a seek's
 * continuation chunk must move the frontier instead of
 * fighting the restore on every chunk.
 */
class Pc2116ProbeRestoreTest {

    @Test
    fun `tail probe restores head window and playback continues`() =
        runBlocking {
            val size = 14_766_919L // LIFE-shaped
            val telegram = SingleDownloadTelegram(totalSize = size)
            val source = TelegramMediaByteSource(telegram, "remote", audioCoordinator = true)
            try {
                assertEquals(size, source.size())
                // Head prime + first playback chunks.
                var position = 0L
                repeat(4) {
                    val data = readFully(source, position, 256 * 1024)
                    assertEquals(256 * 1024, data.size)
                    position += data.size
                }
                // Demuxer EOF probe (ID3v1/size check).
                val probeAt = size - 128L * 1024L
                val probe = readFully(source, probeAt, 128 * 1024)
                assertEquals(128 * 1024, probe.size)
                assertEquals(
                    "window handed back to head after probe",
                    0L to 0L, telegram.rangeRequests.last()
                )
                // Playback continues from the frontier without a
                // 30 s buffer timeout or another tail fight.
                val next = withTimeout(15_000) {
                    readFully(source, position, 256 * 1024)
                }
                assertEquals(256 * 1024, next.size)
                assertTrue(
                    "no re-target to tail after restore: " +
                        telegram.rangeRequests.toList(),
                    telegram.rangeRequests.none {
                        it.first == probeAt &&
                            telegram.rangeRequests.indexOf(it) >
                            telegram.rangeRequests.lastIndexOf(0L to 0L)
                    }
                )
            } finally {
                source.close()
            }
        }

    @Test
    fun `seek continuation moves frontier instead of restoring per chunk`() =
        runBlocking {
            val size = 64L * 1024L * 1024L
            val telegram = SingleDownloadTelegram(totalSize = size)
            val source = TelegramMediaByteSource(telegram, "remote", audioCoordinator = true)
            try {
                source.size()
                readFully(source, 0L, 256 * 1024)
                val seekAt = 40L * 1024L * 1024L
                // First seek chunk may look like a probe; the
                // continuation must claim the window.
                readFully(source, seekAt, 256 * 1024)
                readFully(source, seekAt + 256L * 1024L, 256 * 1024)
                readFully(source, seekAt + 512L * 1024L, 256 * 1024)
                val afterSeek = telegram.rangeRequests.toList()
                val lastRestore = afterSeek.lastIndexOf(0L to 0L)
                assertTrue(
                    "seek window not restored away per chunk: $afterSeek",
                    afterSeek.drop(lastRestore + 1).none { it.first == 0L }
                )
            } finally {
                source.close()
            }
        }

    private suspend fun readFully(
        source: MediaByteSource,
        position: Long,
        count: Int
    ): ByteArray = withTimeout(20_000) {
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
