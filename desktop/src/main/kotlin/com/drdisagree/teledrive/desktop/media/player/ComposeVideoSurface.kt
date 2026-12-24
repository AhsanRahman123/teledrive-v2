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

/**
 * The buffer size VLC should scale into before the frame copy
 * (2026-12-24 CPU fix): previously RV32 at FULL source resolution
 * every frame — a 1080x1920 portrait clip copied ~474 MiB/s
 * through Java/Skia at 60fps whatever the window size, saturating
 * his PC during playback. Now the callback buffer is capped at
 * the size the picture actually occupies on stage, so VLC scales
 * before the copy and the displayed quality is unchanged.
 *
 * - FIT/Best-fit: the letterboxed picture box inside the stage.
 * - ZOOM/Fit-screen (cover): the cover box (the visible crop is
 *   at cover resolution; capping to the fit box would blur it),
 *   never above source size.
 * - FILL: each axis capped at the stage axis (the display
 *   stretches it back, exactly as Fill already does).
 * - Stage not measured yet: long edge capped at 1920 so a
 *   4K source still cannot start at full-resolution copy.
 *
 * Never upscales, preserves aspect (except FILL), even
 * dimensions for the scaler. Pure, so the cap maths is pinned
 * by unit tests. Note: VLC negotiates the format when the media
 * (or its resolution) starts; enlarging the window or switching
 * to Zoom mid-video keeps the negotiated cap until the next
 * media — a slight upscale then, never a loading-path change.
 */
internal fun cappedVideoBufferSize(
    sourceWidth: Int,
    sourceHeight: Int,
    stageWidth: Int,
    stageHeight: Int,
    scaling: VideoScaling,
    preset: VideoScalePreset
): Pair<Int, Int> {
    if (sourceWidth <= 0 || sourceHeight <= 0) {
        return sourceWidth.coerceAtLeast(2) to sourceHeight.coerceAtLeast(2)
    }
    // Nearest even, never round down (2.1.16 portrait Fit):
    // truncating made a 9:16 picture land several px short of
    // the stage height, then ContentScale.Fit letterboxed
    // inside the already-short bitmap. Nearest-even keeps the
    // fitted height within 1px of the stage (a buffer 1px
    // over the stage is scaled back by Fit, exact).
    fun even(value: Float, cap: Int): Int {
        val nearest = (kotlin.math.round(value / 2f) * 2)
            .toInt().coerceAtLeast(2)
        return if (nearest <= cap) nearest
        else (cap / 2 * 2).coerceAtLeast(2)
    }
    if (stageWidth <= 0 || stageHeight <= 0) {
        val scale = minOf(
            1f,
            MAX_UNMEASURED_LONG_EDGE.toFloat() /
                maxOf(sourceWidth, sourceHeight)
        )
        return even(sourceWidth * scale, sourceWidth) to
            even(sourceHeight * scale, sourceHeight)
    }
    if (scaling == VideoScaling.FILL ||
        preset == VideoScalePreset.FILL
    ) {
        return even(
            minOf(sourceWidth, stageWidth).toFloat(), sourceWidth
        ) to even(
            minOf(sourceHeight, stageHeight).toFloat(), sourceHeight
        )
    }
    val cover = scaling == VideoScaling.ZOOM ||
        preset == VideoScalePreset.FIT_SCREEN
    val scale = if (cover) {
        minOf(
            1f,
            maxOf(
                stageWidth.toFloat() / sourceWidth,
                stageHeight.toFloat() / sourceHeight
            )
        )
    } else {
        minOf(
            1f,
            stageWidth.toFloat() / sourceWidth,
            stageHeight.toFloat() / sourceHeight
        )
    }
    return even(sourceWidth * scale, sourceWidth) to
        even(sourceHeight * scale, sourceHeight)
}

private const val MAX_UNMEASURED_LONG_EDGE = 1920

internal fun composeVideoSurface(
    stageSize: () -> Pair<Int, Int> = { 0 to 0 },
    scaling: () -> Pair<VideoScaling, VideoScalePreset> = {
        VideoScaling.FIT to VideoScalePreset.BEST_FIT
    },
    // Offer the native plane to the session-owned pooled
    // latest-frame slot (copy happens there, only if the
    // previous frame was already taken); wake the current
    // viewer (mini or full) either way so a waiting frame is
    // always drained. See VideoFrameSinkRegistry.
    offerFrame: (
        MediaPlayer, ByteBuffer, Int, Int, Int
    ) -> Boolean,
    onFrameReady: (MediaPlayer) -> Unit
): CallbackVideoSurface {
    val bufferFormat = object : BufferFormatCallbackAdapter() {
        override fun getBufferFormat(sourceWidth: Int, sourceHeight: Int): BufferFormat {
            val (stageWidth, stageHeight) = stageSize()
            val (mode, preset) = scaling()
            val (width, height) = cappedVideoBufferSize(
                sourceWidth, sourceHeight,
                stageWidth, stageHeight, mode, preset
            )
            return RV32BufferFormat(width, height)
        }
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
            // Never publish a partial frame: the slot rejects a
            // truncated plane instead of copying it (green/black
            // strip during a resolution/media transition).
            // Superseded frames are dropped BEFORE the copy when
            // a frame is already waiting untaken, and the copy
            // lands in a pooled buffer — no per-frame full-size
            // allocation on this native thread. Skia bitmap
            // construction happens after the handoff, from an
            // owned copy the consumer makes out of the pool.
            offerFrame(mediaPlayer, source, width, height, rowBytes)
            onFrameReady(mediaPlayer)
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

/**
 * Pooled frame buffers (2.1.16): the render callback used to
 * allocate a full-size ByteArray per frame, including frames
 * the conflated handoff then dropped. Buffers are keyed by
 * exact size (stable per media/stage cap), capped, and only
 * ever hold a frame between the native copy and the consumer
 * taking it. The array handed to Skia is a separate owned
 * copy made by the consumer, because Skia retains it for the
 * bitmap's lifetime — a pooled buffer must never be drawn.
 */
internal class VideoFrameBufferPool(
    private val maxBuffersPerSize: Int = 3
) {
    private val free = HashMap<Int, ArrayDeque<ByteArray>>()

    @Volatile
    var allocatedCount: Int = 0
        private set

    @Volatile
    var reusedCount: Int = 0
        private set

    @Synchronized
    fun acquire(size: Int): ByteArray {
        val pooled = free[size]?.removeLastOrNull()
        if (pooled != null) {
            reusedCount++
            return pooled
        }
        allocatedCount++
        return ByteArray(size)
    }

    @Synchronized
    fun release(buffer: ByteArray) {
        val bucket = free.getOrPut(buffer.size) { ArrayDeque() }
        if (bucket.size < maxBuffersPerSize) {
            bucket.addLast(buffer)
        }
    }

    @Synchronized
    fun clear() {
        free.clear()
    }
}

/**
 * Latest-frame slot for one player: at most one frame waits
 * untaken. A frame arriving while one waits is superseded
 * and dropped BEFORE its copy (the waiting frame is at most
 * one frame old; the next frame after the take copies
 * normally). This caps copy work to what the viewer actually
 * consumes, however fast the decoder produces.
 */
internal class LatestVideoFrameSlot(
    val pool: VideoFrameBufferPool = VideoFrameBufferPool()
) {
    private class Waiting(
        val width: Int,
        val height: Int,
        val rowBytes: Int,
        val buffer: ByteArray
    )

    private var waiting: Waiting? = null

    @Volatile
    var droppedSupersededCount: Int = 0
        private set

    @Volatile
    var storedCount: Int = 0
        private set

    /**
     * Copy [source] into a pooled buffer and park it as the
     * waiting frame. False (no copy made) when a frame is
     * already waiting or the plane is truncated/invalid.
     */
    @Synchronized
    fun offerCopy(
        source: ByteBuffer,
        width: Int,
        height: Int,
        rowBytes: Int
    ): Boolean {
        if (width <= 0 || height <= 0 ||
            rowBytes < width * BYTES_PER_PIXEL
        ) {
            return false
        }
        val byteCount = rowBytes.toLong() * height
        if (byteCount <= 0L || byteCount > Int.MAX_VALUE) {
            return false
        }
        if (waiting != null) {
            droppedSupersededCount++
            return false
        }
        val readable = source.duplicate().apply { position(0) }
        if (readable.remaining() < byteCount.toInt()) {
            return false
        }
        val buffer = pool.acquire(byteCount.toInt())
        readable.get(buffer)
        waiting = Waiting(width, height, rowBytes, buffer)
        storedCount++
        return true
    }

    /**
     * Take the waiting frame as an owned copy (safe to hand
     * to Skia) and return its pooled buffer. Null when no
     * frame waits.
     */
    @Synchronized
    fun take(): VideoFramePixels? {
        val frame = waiting ?: return null
        waiting = null
        val owned = frame.buffer.copyOf()
        pool.release(frame.buffer)
        return VideoFramePixels(
            frame.width, frame.height, frame.rowBytes, owned
        )
    }

    /** Drop the waiting frame without taking it (media switch). */
    @Synchronized
    fun clearWaiting() {
        waiting?.let { pool.release(it.buffer) }
        waiting = null
    }

    @Synchronized
    fun hasWaiting(): Boolean = waiting != null
}

/**
 * One video surface per native player, for its whole life
 * (2.1.16 mini-bar expand black player). The session owns
 * the player, its surface, its frame slot/pool and its last
 * frame; viewers (full player, mini bar) only draw.
 *
 * The parked/adopted return door used to call
 * `videoSurface().set(newSurface)` on a player that was
 * already playing. libVLC only negotiates the callback
 * surface when the video output starts; swapping it
 * mid-playback left frames flowing to the OLD viewer's dead
 * channel and the expanded player black forever (paused:
 * no new frame ever; playing: frames to nowhere).
 *
 * Now the surface is set exactly once, when the player is
 * created, before its first play. Expand, replay and
 * adoption never set it again — only the frame wakeup sink
 * and stage/scaling providers repoint to the current
 * viewer. Mini and full therefore draw the same frame
 * state. The last taken frame is retained per player so a
 * paused adoption/replay shows its picture immediately
 * instead of black until play/seek; it is cleared only by
 * teardown detach (a different media replaces it with its
 * own first taken frame).
 *
 * Entries are removed by the teardown detach; a parked
 * player deliberately keeps its entry (that is the point).
 */
internal object VideoFrameSinkRegistry {

    internal class Entry(
        var sink: (MediaPlayer) -> Unit,
        var stageSize: () -> Pair<Int, Int>,
        var scaling: () -> Pair<VideoScaling, VideoScalePreset>
    ) {
        val slot = LatestVideoFrameSlot()

        @Volatile
        var lastFrame: VideoFramePixels? = null

        @Volatile
        var lastFrameAtMs: Long = 0L
    }

    private val entries =
        java.util.IdentityHashMap<MediaPlayer, Entry>()

    /**
     * Point [player]'s frames at this viewer. True when this
     * is the first configuration and the caller must set the
     * surface on the native player (once, before first play);
     * false when a surface is already attached
     * (parked/adopted/replay) and must be left exactly as it
     * is — only the sink/providers move.
     */
    @Synchronized
    fun attach(
        player: MediaPlayer,
        stageSize: () -> Pair<Int, Int>,
        scaling: () -> Pair<VideoScaling, VideoScalePreset>,
        sink: (MediaPlayer) -> Unit
    ): Boolean {
        val existing = entries[player]
        if (existing != null) {
            existing.sink = sink
            existing.stageSize = stageSize
            existing.scaling = scaling
            return false
        }
        entries[player] = Entry(sink, stageSize, scaling)
        return true
    }

    /**
     * Mini-bar attach: repoint only the wakeup sink. The
     * stage/scaling providers deliberately stay the full
     * viewer's, so a format renegotiation while parked can
     * never shrink the buffer cap to thumbnail size and make
     * the expanded picture blurry until the next media.
     * False when the player has no entry (nothing to draw).
     */
    @Synchronized
    fun attachMini(
        player: MediaPlayer,
        sink: (MediaPlayer) -> Unit
    ): Boolean {
        val existing = entries[player] ?: return false
        existing.sink = sink
        return true
    }

    private fun entry(player: MediaPlayer): Entry? =
        synchronized(this) { entries[player] }

    /**
     * Render-callback offer: copy into the pooled slot if
     * the previous frame was taken, drop superseded before
     * copy otherwise. Wakeup is separate ([wake]) and fires
     * either way, so a waiting frame is always drained even
     * if the sink moved (mini -> full) between frames.
     */
    fun offerFrame(
        player: MediaPlayer,
        source: ByteBuffer,
        width: Int,
        height: Int,
        rowBytes: Int
    ): Boolean = entry(player)?.slot?.offerCopy(
        source, width, height, rowBytes
    ) ?: false

    /** Wake the current viewer (mini or full) for [player]. */
    fun wake(player: MediaPlayer) {
        entry(player)?.sink?.invoke(player)
    }

    /**
     * Take the newest waiting frame as an owned copy and
     * retain it as the player's last frame. Null when no
     * frame waits (caller keeps drawing [lastFrame]).
     */
    fun takeFrame(player: MediaPlayer): VideoFramePixels? {
        val entry = entry(player) ?: return null
        val frame = entry.slot.take() ?: return null
        entry.lastFrame = frame
        entry.lastFrameAtMs = System.currentTimeMillis()
        return frame
    }

    /** Drop a waiting frame (different-media switch). */
    fun clearWaiting(player: MediaPlayer) {
        entry(player)?.slot?.clearWaiting()
    }

    fun stageSize(player: MediaPlayer): Pair<Int, Int> =
        entry(player)?.stageSize?.invoke() ?: (0 to 0)

    fun scaling(
        player: MediaPlayer
    ): Pair<VideoScaling, VideoScalePreset> =
        entry(player)?.scaling?.invoke()
            ?: (VideoScaling.FIT to VideoScalePreset.BEST_FIT)

    /** Last frame this player rendered, for adopted seeding. */
    fun lastFrame(player: MediaPlayer): VideoFramePixels? =
        entry(player)?.lastFrame

    /** Teardown only: the surface is being detached for good. */
    @Synchronized
    fun detach(player: MediaPlayer) {
        entries.remove(player)?.let { removed ->
            removed.slot.clearWaiting()
            removed.slot.pool.clear()
            removed.lastFrame = null
        }
    }

    @Synchronized
    internal fun clearForTest() {
        entries.values.forEach {
            it.slot.clearWaiting()
            it.slot.pool.clear()
        }
        entries.clear()
    }

    internal fun slotForTest(
        player: MediaPlayer
    ): LatestVideoFrameSlot? = entry(player)?.slot
}

/**
 * Tiny sampled copy of a frame for the ambient backdrop
 * (2.1.16 portrait sides): at most [maxWidth]x[maxHeight]
 * pixels, nearest-sampled from the BGRA plane. Drawn
 * stretched over the whole stage it bilinear-upscales into
 * a soft colour field — the pillarbox bars take the
 * picture's own colours instead of huge flat black, at
 * near-zero cost (no per-frame blur of a stage-size image
 * on his PC). Refreshed a few times a second by the viewer.
 */
internal fun sampleFramePixels(
    frame: VideoFramePixels,
    maxWidth: Int = 48,
    maxHeight: Int = 48
): VideoFramePixels? {
    if (frame.width <= 0 || frame.height <= 0) return null
    val outW = minOf(frame.width, maxWidth).coerceAtLeast(1)
    val outH = minOf(frame.height, maxHeight).coerceAtLeast(1)
    val outRow = outW * BYTES_PER_PIXEL
    val out = ByteArray(outRow * outH)
    for (y in 0 until outH) {
        val srcY = y * frame.height / outH
        val srcRow = srcY * frame.rowBytes
        val dstRow = y * outRow
        for (x in 0 until outW) {
            val srcX = x * frame.width / outW
            val src = srcRow + srcX * BYTES_PER_PIXEL
            val dst = dstRow + x * BYTES_PER_PIXEL
            if (src + BYTES_PER_PIXEL > frame.pixels.size) {
                return null
            }
            frame.pixels.copyInto(
                out, dst, src, src + BYTES_PER_PIXEL
            )
        }
    }
    return VideoFramePixels(outW, outH, outRow, out)
}

/**
 * True when the fitted picture leaves real bars on this
 * stage (portrait reel on a landscape window, or the
 * reverse): aspect mismatch beyond a small tolerance.
 * Only then does the ambient backdrop draw; a picture that
 * fills the stage never pays for it.
 */
internal fun stageHasBars(
    stageWidth: Int,
    stageHeight: Int,
    videoWidth: Int,
    videoHeight: Int
): Boolean {
    if (stageWidth <= 0 || stageHeight <= 0 ||
        videoWidth <= 0 || videoHeight <= 0
    ) {
        return false
    }
    val stageAspect = stageWidth.toFloat() / stageHeight
    val videoAspect = videoWidth.toFloat() / videoHeight
    return kotlin.math.abs(stageAspect - videoAspect) /
        stageAspect > 0.04f
}
