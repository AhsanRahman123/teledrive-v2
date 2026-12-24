package com.drdisagree.teledrive.core.media

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import com.drdisagree.teledrive.core.telegram.TelegramClient
import java.io.IOException
import kotlinx.coroutines.runBlocking

/** Media3 calls these on its own IO thread, so blocking on TDLib is safe. */
@UnstableApi
class TelegramDataSource(
    telegramClient: TelegramClient,
    remoteFileId: String,
    /**
     * Audio only (guardian HOLD, 2026-12-25): the main-reader
     * seek claim is an audio-coordinator behaviour. Video keeps
     * mainReader = false exactly as before this slice (locked
     * ground) — a video seek/probe must not claim or restore
     * the audio frontier.
     */
    private val isAudio: Boolean = false
) : BaseDataSource(true) {

    private val source = BufferedMediaByteSource(
        TelegramMediaByteSource(
            telegramClient, remoteFileId,
            audioCoordinator = isAudio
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
        // Audio main reader: a seek claims the coordinator
        // frontier. Video: mainReader = false, pre-slice path.
        val data = runTelegram("read") {
            source.read(position, toRead, mainReader = isAudio)
        }
        // Empty with bytes remaining is a closed source, never
        // EOF (Q1: "no bytes yet" is not end of file). END is
        // returned only above, when bytesRemaining == 0.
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
