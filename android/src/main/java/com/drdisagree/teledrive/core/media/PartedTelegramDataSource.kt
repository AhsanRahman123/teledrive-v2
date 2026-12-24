package com.drdisagree.teledrive.core.media

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.telegram.TelegramClient
import java.io.IOException
import kotlinx.coroutines.runBlocking

@UnstableApi
class PartedTelegramDataSource(
    telegramClient: TelegramClient,
    streamCrypto: StreamCrypto,
    parts: List<MediaPart>,
    encrypted: Boolean,
    contentKey: ByteArray?,
    /**
     * Audio only, same rule as [TelegramDataSource]: the
     * main-reader hint is passed for audio and never for video.
     * PartedMediaByteSource has no shared probe window to
     * claim/restore (each part primes its own download and its
     * await re-targets a window that cannot reach), so it
     * ignores the hint today; threading it keeps parted audio
     * on the same contract without inventing window arbitration
     * in the locked parted video path.
     */
    private val isAudio: Boolean = false
) : BaseDataSource(true) {

    private val source = BufferedMediaByteSource(
        PartedMediaByteSource(
            telegramClient = telegramClient,
            streamCrypto = streamCrypto,
            parts = parts,
            encrypted = encrypted,
            contentKey = contentKey
        )
    )

    private var uri: Uri? = null
    private var position: Long = 0
    private var bytesRemaining: Long = C.LENGTH_UNSET.toLong()
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        uri = dataSpec.uri
        position = dataSpec.position

        val totalSize = runTelegram("resolve") { source.size() }
        bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            dataSpec.length
        } else {
            totalSize - position
        }
        if (bytesRemaining < 0) throw IOException("Position beyond end of file")

        opened = true
        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val toRead = minOf(length.toLong(), bytesRemaining).toInt()
        val data = runTelegram("read") {
            source.read(position, toRead, mainReader = isAudio)
        }
        // Empty with bytes remaining is a closed source, never
        // EOF (Q1: "no bytes yet" is not end of file).
        if (data.isEmpty()) {
            // Audio only: video keeps pre-slice END_OF_INPUT
            // (locked video path, guardian HOLD 2026-12-25).
            if (!isAudio) return C.RESULT_END_OF_INPUT
            throw IOException(
                "Telegram stream closed at $position " +
                    "with $bytesRemaining bytes remaining"
            )
        }

        System.arraycopy(data, 0, buffer, offset, data.size)
        position += data.size
        bytesRemaining -= data.size
        bytesTransferred(data.size)
        return data.size
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        if (opened) {
            opened = false
            runCatching { source.close() }
            transferEnded()
        }
        uri = null
    }

    private fun <T> runTelegram(stage: String, block: suspend () -> T): T = try {
        runBlocking { block() }
    } catch (e: Exception) {
        throw IOException("Telegram stream $stage failed", e)
    }
}
