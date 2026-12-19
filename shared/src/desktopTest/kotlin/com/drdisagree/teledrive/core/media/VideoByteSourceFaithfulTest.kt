package com.drdisagree.teledrive.core.media

import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramException
import com.drdisagree.teledrive.core.telegram.TelegramFileInfo
import java.util.Collections
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * True ReadFilePart semantics (v1 findings): all-or-nothing — a
 * range not fully downloaded throws 400, it never returns a short
 * part. A read must therefore wait for FULL coverage; returning on
 * "any bytes at position" (2.1.6) threw inside the HTTP body and
 * killed the connection before VLC could reach Playing.
 */
class VideoByteSourceFaithfulTest {

    private class AllOrNothingTelegram(
        private val totalSize: Long,
        private val bytesPerSecond: Long = 4L * 1024 * 1024
    ) : TelegramClient by unusedTelegramClient() {
        val rangeRequests: MutableList<Pair<Long, Long>> =
            Collections.synchronizedList(mutableListOf())
        @Volatile var offset = 0L
        @Volatile var requestedAtMs = 0L
        @Volatile var requested = false

        private fun prefix(): Long {
            if (!requested) return 0L
            val grown = (System.currentTimeMillis() - requestedAtMs) *
                bytesPerSecond / 1_000L
            return minOf(grown, totalSize - offset).coerceAtLeast(0L)
        }

        override suspend fun resolveFile(remoteFileId: String) = info()
        override suspend fun getFileInfo(fileId: Int) = info()
        override suspend fun requestFileRange(fileId: Int, offset: Long, limit: Long) {
            rangeRequests += offset to limit
            this.offset = offset
            requestedAtMs = System.currentTimeMillis()
            requested = true
        }
        override suspend fun readFilePart(fileId: Int, offset: Long, count: Long): ByteArray {
            val end = this.offset + prefix()
            if (offset < this.offset || offset + count > end) {
                throw TelegramException(400, "not enough downloaded bytes")
            }
            return ByteArray(count.toInt()) { 0x2A }
        }
        override suspend fun cancelFileDownload(fileId: Int) { requested = false }
        override fun fileUpdates(fileId: Int): Flow<TelegramFileInfo> = MutableSharedFlow()
        private fun info() = TelegramFileInfo(
            fileId = 7, sizeBytes = totalSize, localPath = null,
            isDownloadingCompleted = requested && offset + prefix() >= totalSize,
            isDownloadingActive = requested,
            downloadOffset = offset, downloadedPrefixSize = prefix()
        )
    }

    @Test fun `first chunk waits full coverage instead of throwing on partial prefix`() = runBlocking {
        val telegram = AllOrNothingTelegram(totalSize = 8L * 1024 * 1024)
        val source = TelegramMediaByteSource(telegram, "remote")
        try {
            source.size() // primes from 0
            val data = withTimeout(10_000) { source.read(0L, 256 * 1024) }
            assertEquals(256 * 1024, data.size)
            // No re-target churn: the primed window was left alone.
            assertEquals(listOf(0L to 0L), telegram.rangeRequests.toList())
        } finally { source.close() }
    }

    @Test fun `seek chunk waits full coverage at seek position`() = runBlocking {
        val telegram = AllOrNothingTelegram(totalSize = 64L * 1024 * 1024)
        val source = TelegramMediaByteSource(telegram, "remote")
        try {
            source.size()
            val seekAt = 40L * 1024 * 1024
            val data = withTimeout(10_000) { source.read(seekAt, 256 * 1024) }
            assertEquals(256 * 1024, data.size)
            assertEquals(seekAt to 0L, telegram.rangeRequests.last())
        } finally { source.close() }
    }
}

/** Proxy delegate: every unimplemented Telegram call throws. */
private fun unusedTelegramClient(): TelegramClient =
    java.lang.reflect.Proxy.newProxyInstance(
        TelegramClient::class.java.classLoader,
        arrayOf(TelegramClient::class.java)
    ) { _, method, _ ->
        throw UnsupportedOperationException(method.name)
    } as TelegramClient
