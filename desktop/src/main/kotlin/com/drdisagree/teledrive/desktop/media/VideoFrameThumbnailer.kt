package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.desktop.media.player.mpv.LibMpv
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlayback
import com.drdisagree.teledrive.desktop.media.player.mpv.mpvArgs
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * One frame of a local video, for thumbnails (roadmap Phase 6: video-frame
 * thumbnails were absent — local videos fell back to Telegram's thumbnail
 * or a plain icon tile).
 *
 * The grab runs a short-lived headless libmpv instance (the bundled engine,
 * `vo=image`, one frame, no audio) on the caller's thread and polls for the
 * written frame with a hard deadline; the instance is destroyed in all
 * paths. Grabs are serialized on a lock — thumbnail generation is never
 * latency-critical, and native contexts stay single-file. Any failure
 * (engine absent, unreadable file, no frame in time) answers null and the
 * caller falls back exactly as before. The player's own instance is never
 * touched: libmpv supports independent contexts in one process.
 */
object VideoFrameThumbnailer {

    private val grabPermits = java.util.concurrent.Semaphore(MAX_PARALLEL_GRABS)

    fun grabFrame(video: File): BufferedImage? {
        if (!video.exists()) return null
        val lib = MpvPlayback.library() ?: return null
        grabPermits.acquire()
        try {
            return runCatching { grab(lib, video) }
                .onFailure { SafeLog.w(TAG, "frame grab failed for ${video.name}", it) }
                .getOrNull()
        } finally {
            grabPermits.release()
        }
    }

    private fun grab(lib: LibMpv, video: File): BufferedImage? {
        val outDir = Files.createTempDirectory("teledrive-frame").toFile()
        try {
            // Opening frames are often black/fade-in: try deeper
            // offsets and reject near-black frames, keeping the
            // brightest seen (Recent thumbnails near-black, 2.1.7).
            var brightest: BufferedImage? = null
            var brightestLuma = -1.0
            // One total budget across offsets, not 6 s each: a
            // dark/failing video must not hold its permit (and
            // everything queued behind it) for 24 s.
            val deadline = System.nanoTime() + TOTAL_DEADLINE_NANOS
            for (offset in intArrayOf(5, 2, 1, 0)) {
                if (System.nanoTime() >= deadline) break
                val frame = grabAt(lib, video, outDir, startSeconds = offset, deadline)
                    ?: continue
                val luma = meanLuminance(frame)
                if (luma > brightestLuma) {
                    brightest = frame
                    brightestLuma = luma
                }
                if (luma >= NEAR_BLACK_LUMA) return frame
            }
            return brightest
        } finally {
            outDir.deleteRecursively()
        }
    }

    private fun grabAt(
        lib: LibMpv,
        video: File,
        outDir: File,
        startSeconds: Int,
        totalDeadline: Long
    ): BufferedImage? {
        // Each offset gets a clean directory: a leftover frame from
        // an earlier offset must not pose as this offset's frame
        // when this grab writes nothing (bug hunt).
        outDir.listFiles()?.forEach { it.delete() }
        val context = lib.mpv_create() ?: return null
        try {
            fun option(name: String, value: String) {
                lib.mpv_set_option_string(context, name, value)
            }
            option("vo", "image")
            option("ao", "null")
            option("image-format", "jpg")
            option("image-outdir", outDir.absolutePath)
            option("frames", "1")
            option("start", startSeconds.toString())
            option("hwdec", "no")
            option("really-quiet", "yes")
            if (lib.mpv_initialize(context) != 0) return null
            lib.mpv_command(context, mpvArgs("loadfile", video.absolutePath))

            val deadline = minOf(System.nanoTime() + DEADLINE_NANOS, totalDeadline)
            var frame: File? = null
            while (System.nanoTime() < deadline) {
                frame = outDir.listFiles()
                    ?.filter { it.isFile && it.length() > 0 }
                    ?.minByOrNull { it.name }
                if (frame != null && eofReached(lib, context)) break
                if (frame != null && stable(frame)) break
                Thread.sleep(POLL_MS)
            }
            val ready = frame ?: return null
            return runCatching { ImageIO.read(ready) }.getOrNull()
        } finally {
            runCatching { lib.mpv_terminate_destroy(context) }
        }
    }

    /** The written file's size stopped changing: the frame is fully on disk. */
    private fun stable(file: File): Boolean {
        val first = file.length()
        if (first <= 0) return false
        Thread.sleep(STABLE_MS)
        return file.length() == first
    }

    private fun eofReached(lib: LibMpv, context: com.sun.jna.Pointer): Boolean {
        val value = lib.mpv_get_property_string(context, "eof-reached") ?: return false
        return try {
            value.getString(0) == "yes"
        } finally {
            lib.mpv_free(value)
        }
    }

    private const val TAG = "VideoFrameThumbnailer"
    private const val POLL_MS = 100L
    private const val STABLE_MS = 150L
    private const val DEADLINE_NANOS = 6_000_000_000L
    private const val TOTAL_DEADLINE_NANOS = 8_000_000_000L
    private const val MAX_PARALLEL_GRABS = 2
}


/** Mean luminance 0..255, sampled on a coarse grid. */
internal fun meanLuminance(image: BufferedImage): Double {
    val stepX = maxOf(1, image.width / 32)
    val stepY = maxOf(1, image.height / 32)
    var sum = 0.0
    var count = 0
    var y = 0
    while (y < image.height) {
        var x = 0
        while (x < image.width) {
            val rgb = image.getRGB(x, y)
            sum += 0.2126 * (rgb shr 16 and 0xFF) +
                0.7152 * (rgb shr 8 and 0xFF) +
                0.0722 * (rgb and 0xFF)
            count++
            x += stepX
        }
        y += stepY
    }
    return if (count == 0) 0.0 else sum / count
}

/** Below this a frame reads as a black tile, not a thumbnail. */
internal const val NEAR_BLACK_LUMA = 18.0
