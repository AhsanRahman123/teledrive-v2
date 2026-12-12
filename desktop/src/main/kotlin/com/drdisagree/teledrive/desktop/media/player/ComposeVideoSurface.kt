package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import java.nio.ByteBuffer
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.embedded.videosurface.CallbackVideoSurface
import uk.co.caprica.vlcj.player.embedded.videosurface.VideoSurfaceAdapters
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormat
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.BufferFormatCallbackAdapter
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.RenderCallback
import uk.co.caprica.vlcj.player.embedded.videosurface.callback.format.RV32BufferFormat

/**
 * VLC invokes [RenderCallback.display] on a native render thread. Every ImageBitmap must own
 * immutable pixel storage: Skia retains the byte array passed to installPixels for the lifetime
 * of the bitmap. Reusing one mutable byte array between frames lets VLC overwrite pixels that
 * Compose is still drawing, which can show partial/green frames when media dimensions change.
 */
internal data class VideoFramePixels(
    val width: Int,
    val height: Int,
    val rowBytes: Int,
    val pixels: ByteArray
) {
    fun toImageBitmap(): ImageBitmap? {
        if (width <= 0 || height <= 0 || rowBytes < width * BYTES_PER_PIXEL) return null
        val bitmap = Bitmap()
        val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
        if (!bitmap.installPixels(info, pixels, rowBytes)) return null
        return bitmap.asComposeImageBitmap()
    }
}

internal fun composeVideoSurface(
    onFrame: (MediaPlayer, VideoFramePixels) -> Unit
): CallbackVideoSurface {
    val bufferFormat = object : BufferFormatCallbackAdapter() {
        override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat =
            RV32BufferFormat(sourceWidth, sourceHeight)
    }

    val render = object : RenderCallback {
        override fun lock(mediaPlayer: MediaPlayer) = Unit

        override fun unlock(mediaPlayer: MediaPlayer) = Unit

        override fun display(
            mediaPlayer: MediaPlayer,
            nativeBuffers: Array<ByteBuffer>,
            bufferFormat: BufferFormat,
            displayWidth: Int,
            displayHeight: Int
        ) {
            val width = bufferFormat.width
            val height = bufferFormat.height
            if (width <= 0 || height <= 0) return

            val rowBytes = bufferFormat.pitches.firstOrNull() ?: (width * BYTES_PER_PIXEL)
            if (rowBytes < width * BYTES_PER_PIXEL) return
            val byteCount = rowBytes.toLong() * height
            if (byteCount <= 0L || byteCount > Int.MAX_VALUE) return

            val source = nativeBuffers.firstOrNull() ?: return
            // Never publish a partial frame. A truncated copy is exactly the sort of
            // green/black strip that can appear during a resolution or media transition.
            val framePixels = copyVideoFramePixels(source, rowBytes, height) ?: return

            // Keep native callback work bounded. Skia bitmap construction happens after the
            // conflated handoff on the Compose dispatcher, so superseded frames are never decoded.
            // The emitting player travels with the frame: during an appearance
            // instance swap two players share this surface shape, and the
            // viewer accepts frames only from the player that is currently
            // live (see PlayerEventGate), never from a swap candidate.
            onFrame(mediaPlayer, VideoFramePixels(width, height, rowBytes, framePixels))
        }
    }

    return CallbackVideoSurface(
        bufferFormat,
        render,
        true,
        VideoSurfaceAdapters.getVideoSurfaceAdapter()
    )
}

/**
 * Copies one complete VLC plane into storage owned by the published Compose frame.
 * The returned array is never reused by later frames because Skia retains it.
 */
internal fun copyVideoFramePixels(
    source: ByteBuffer,
    rowBytes: Int,
    height: Int
): ByteArray? {
    if (rowBytes <= 0 || height <= 0) return null
    val byteCount = rowBytes.toLong() * height
    if (byteCount <= 0L || byteCount > Int.MAX_VALUE) return null

    val readable = source.duplicate().apply { position(0) }
    if (readable.remaining() < byteCount.toInt()) return null

    return ByteArray(byteCount.toInt()).also { readable.get(it) }
}

private const val BYTES_PER_PIXEL = 4

/**
 * Detects the full-green corruption frame he recorded on small MP4s
 * (2.1.2, 4:44): decoded data with missing/zeroed references renders
 * as green macroblocks — green channel high, red and blue near zero,
 * across essentially the whole picture. A real scene is never that
 * uniform, so a high sampled fraction is a decoder/stream fault, and
 * the player answers it by restarting the media with software
 * decoding (see RestoredVideoPlayer) instead of showing it.
 *
 * Pixels are BGRA rows of [rowBytes]. Sampling keeps this cheap
 * enough to run on every frame.
 */
internal fun isGreenCorruptionFrame(
    pixels: ByteArray,
    width: Int,
    height: Int,
    rowBytes: Int
): Boolean {
    if (width <= 0 || height <= 0 || rowBytes < width * BYTES_PER_PIXEL) return false
    if (pixels.size < rowBytes.toLong() * height) return false
    val stepX = maxOf(1, width / 64)
    val stepY = maxOf(1, height / 64)
    var sampled = 0
    var green = 0
    var y = 0
    while (y < height) {
        var x = 0
        val rowStart = y * rowBytes
        while (x < width) {
            val at = rowStart + x * BYTES_PER_PIXEL
            val blue = pixels[at].toInt() and 0xFF
            val greenChannel = pixels[at + 1].toInt() and 0xFF
            val red = pixels[at + 2].toInt() and 0xFF
            sampled++
            if (greenChannel >= 96 && red <= 64 && blue <= 64 &&
                greenChannel >= red * 2 && greenChannel >= blue * 2
            ) {
                green++
            }
            x += stepX
        }
        y += stepY
    }
    return sampled > 0 && green * 100 >= sampled * 72
}

/**
 * True when a frame arrives materially smaller than the size this
 * media first rendered at — the "low resolution after glitch
 * recovery" he recorded. The player restarts once with software
 * decoding at the same position; if the source truly is that small,
 * the restarted frames agree and are accepted.
 */
internal fun isShrunkenFrame(
    firstWidth: Int,
    firstHeight: Int,
    width: Int,
    height: Int
): Boolean {
    if (firstWidth <= 0 || firstHeight <= 0 || width <= 0 || height <= 0) return false
    // Both dimensions: a rotation-metadata swap trades width for
    // height and must never count as shrinkage.
    return width * 4 < firstWidth * 3 && height * 4 < firstHeight * 3
}
