package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.desktop.media.player.mpv.LibMpv
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlayback
import com.drdisagree.teledrive.desktop.media.player.mpv.mpvArgs
import com.drdisagree.teledrive.desktop.viewer.ViewerResourceCaps
import com.sun.jna.Pointer
import java.awt.image.BufferedImage
import java.io.Closeable
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import javax.imageio.ImageIO

/** One frame grab for the seek-preview worker. [exact] distinguishes
 *  the first fast keyframe pass from the delayed exact-frame pass. */
fun interface SeekFrameGrabber {
    fun grab(file: File, positionMs: Long, exact: Boolean): BufferedImage?
}

/**
 * The bounded exact-frame cache from spec §6.3. Keys include the
 * file identity and a 250 ms position bucket, so a file replaced on
 * disk cannot serve frames from its previous contents. Values are
 * charged at four bytes per pixel (the decoded ARGB size), and the
 * least-recently-used entries leave first.
 */
class SeekThumbnailCache(
    private val capBytes: Long = ViewerResourceCaps.SEEK_THUMBNAIL_CACHE_BYTES
) {

    data class Key(
        val path: String,
        val length: Long,
        val lastModified: Long,
        val bucketMs: Long
    )

    private val entries = LinkedHashMap<Key, BufferedImage>(16, 0.75f, true)
    private var bytes = 0L

    @Synchronized
    fun get(file: File, bucketMs: Long): BufferedImage? = entries[keyFor(file, bucketMs)]

    @Synchronized
    fun put(file: File, bucketMs: Long, image: BufferedImage) {
        val key = keyFor(file, bucketMs)
        entries.remove(key)?.let { bytes -= estimatedBytes(it) }
        val imageBytes = estimatedBytes(image)
        if (capBytes <= 0 || imageBytes > capBytes) return
        entries[key] = image
        bytes += imageBytes
        val iterator = entries.entries.iterator()
        while (bytes > capBytes && iterator.hasNext()) {
            val eldest = iterator.next()
            if (eldest.key == key) break
            bytes -= estimatedBytes(eldest.value)
            iterator.remove()
        }
    }

    @Synchronized
    fun contains(file: File, bucketMs: Long): Boolean = entries.containsKey(keyFor(file, bucketMs))

    @Synchronized
    fun size(): Int = entries.size

    @Synchronized
    fun sizeBytes(): Long = bytes

    @Synchronized
    fun clear() {
        entries.clear()
        bytes = 0L
    }

    companion object {
        fun keyFor(file: File, bucketMs: Long): Key = Key(
            path = file.absolutePath,
            length = runCatching { file.length() }.getOrDefault(0L),
            lastModified = runCatching { file.lastModified() }.getOrDefault(0L),
            bucketMs = bucketMs
        )

        fun estimatedBytes(image: BufferedImage): Long =
            image.width.toLong() * image.height.toLong() * 4L
    }
}

/**
 * Spec §6.3's persistent seek-thumbnail worker.
 *
 * One worker (and therefore one worker thread and one grabber) is
 * kept for a video surface instead of creating a process or engine
 * per hover. Requests are coalesced: while one grab is running,
 * newer positions replace the pending one and only the newest is
 * processed next. Every request has a generation; a result whose
 * generation is no longer current is dropped, and [cancel] makes
 * all in-flight and pending work stale. A preview first delivers a
 * fast keyframe grab, then — only if the pointer is still on the
 * same target after the refinement delay — an exact frame, which
 * is the frame admitted to the bounded cache. Prewarming fills the
 * exact cache only when no user preview is waiting.
 */
class SeekThumbnailWorker(
    private val grabber: SeekFrameGrabber,
    private val cache: SeekThumbnailCache = SeekThumbnailCache(),
    private val refineDelayMs: Long = DEFAULT_REFINE_DELAY_MS,
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "SeekThumbnailWorker").apply { isDaemon = true }
    }
) : Closeable {

    private data class PreviewRequest(
        val file: File,
        val positionMs: Long,
        val generation: Long,
        val onFrame: (positionMs: Long, image: BufferedImage) -> Unit
    )

    private data class PrewarmRequest(val file: File, val positionMs: Long)

    private val lock = Any()
    private var generation = 0L
    private var pendingPreview: PreviewRequest? = null
    private val pendingPrewarm = ArrayDeque<PrewarmRequest>()
    private var drainActive = false
    private var closed = false

    /** The cached exact frame for [positionMs], when one exists. */
    fun cachedFrame(file: File, positionMs: Long): BufferedImage? =
        cache.get(file, bucketOf(positionMs))

    /**
     * Requests a preview frame. A cached exact frame is delivered
     * immediately; otherwise the newest pending request wins. The
     * callback may run on the caller for a cache hit, or on the
     * worker thread for a grab.
     */
    fun request(file: File, positionMs: Long, onFrame: (Long, BufferedImage) -> Unit) {
        val targetMs = positionMs.coerceAtLeast(0L)
        val cached = cache.get(file, bucketOf(targetMs))
        synchronized(lock) {
            if (closed) return
            generation++
            if (cached != null) {
                pendingPreview = null
            } else {
                pendingPreview = PreviewRequest(file, targetMs, generation, onFrame)
                ensureDrainLocked()
            }
        }
        if (cached != null) onFrame(targetMs, cached)
    }

    /** Queues background exact grabs for [positionsMs]. Preview
     *  requests always take precedence over queued prewarm work. */
    fun prewarm(file: File, positionsMs: Collection<Long>) {
        synchronized(lock) {
            if (closed) return
            var added = false
            for (position in positionsMs) {
                val targetMs = position.coerceAtLeast(0L)
                val bucket = bucketOf(targetMs)
                if (cache.contains(file, bucket)) continue
                if (pendingPrewarm.any { it.file == file && bucketOf(it.positionMs) == bucket }) continue
                pendingPrewarm.addLast(PrewarmRequest(file, targetMs))
                added = true
            }
            if (added) ensureDrainLocked()
        }
    }

    /** Drops pending work and makes every in-flight result stale.
     *  Called when a seek ends or the pointer leaves the seek bar. */
    fun cancel() {
        synchronized(lock) {
            generation++
            pendingPreview = null
        }
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            generation++
            pendingPreview = null
            pendingPrewarm.clear()
        }
        executor.shutdownNow()
        (grabber as? Closeable)?.close()
    }

    private fun ensureDrainLocked() {
        if (drainActive || closed) return
        drainActive = true
        executor.execute { drain() }
    }

    private fun drain() {
        while (true) {
            val preview: PreviewRequest?
            val prewarm: PrewarmRequest?
            synchronized(lock) {
                if (closed) {
                    drainActive = false
                    return
                }
                preview = pendingPreview
                pendingPreview = null
                prewarm = if (preview == null) pendingPrewarm.removeFirstOrNull() else null
                if (preview == null && prewarm == null) {
                    drainActive = false
                    return
                }
            }
            try {
                if (preview != null) processPreview(preview)
                else if (prewarm != null) processPrewarm(prewarm)
            } catch (e: InterruptedException) {
                if (isClosed()) return
                Thread.currentThread().interrupt()
                synchronized(lock) {
                    drainActive = false
                    if (pendingPreview != null || pendingPrewarm.isNotEmpty()) ensureDrainLocked()
                }
                return
            } catch (e: Exception) {
                SafeLog.w(TAG, "seek thumbnail work failed: ${e.message}", e)
            }
        }
    }

    private fun processPreview(request: PreviewRequest) {
        if (!isCurrent(request)) return
        val keyframe = runCatching { grabber.grab(request.file, request.positionMs, exact = false) }
            .onFailure { SafeLog.w(TAG, "keyframe seek grab failed: ${it.message}") }
            .getOrNull()
        if (keyframe != null && isCurrent(request)) {
            request.onFrame(request.positionMs, keyframe)
        }
        if (!awaitRefinementWindow(request)) return
        val exact = runCatching { grabber.grab(request.file, request.positionMs, exact = true) }
            .onFailure { SafeLog.w(TAG, "exact seek grab failed: ${it.message}") }
            .getOrNull() ?: return
        cache.put(request.file, bucketOf(request.positionMs), exact)
        if (isCurrent(request)) {
            request.onFrame(request.positionMs, exact)
        }
    }

    private fun processPrewarm(request: PrewarmRequest) {
        if (isClosed()) return
        if (cache.contains(request.file, bucketOf(request.positionMs))) return
        val exact = runCatching { grabber.grab(request.file, request.positionMs, exact = true) }
            .onFailure { SafeLog.w(TAG, "seek thumbnail prewarm failed: ${it.message}") }
            .getOrNull() ?: return
        if (!isClosed()) cache.put(request.file, bucketOf(request.positionMs), exact)
    }

    private fun awaitRefinementWindow(request: PreviewRequest): Boolean {
        var remaining = refineDelayMs
        while (remaining > 0) {
            if (!isCurrent(request) || hasPendingPreview()) return false
            val step = minOf(remaining, 10L)
            Thread.sleep(step)
            remaining -= step
        }
        return isCurrent(request) && !hasPendingPreview()
    }

    private fun isCurrent(request: PreviewRequest): Boolean = synchronized(lock) {
        !closed && generation == request.generation
    }

    private fun hasPendingPreview(): Boolean = synchronized(lock) { pendingPreview != null }

    private fun isClosed(): Boolean = synchronized(lock) { closed }

    companion object {
        const val BUCKET_MS = 250L
        const val DEFAULT_REFINE_DELAY_MS = 180L
        private const val TAG = "SeekThumbnailWorker"

        fun bucketOf(positionMs: Long): Long {
            val target = positionMs.coerceAtLeast(0L)
            return (target / BUCKET_MS) * BUCKET_MS
        }
    }
}

/**
 * The persistent second libmpv instance behind the seek worker.
 *
 * It is created once and reused for every grab: the file stays
 * loaded while paused, and each grab is a seek command on that
 * context (`absolute+keyframes` for the fast pass,
 * `absolute+exact` for refinement) with `vo=image` writing the
 * displayed frame as JPEG. This is the Phase 6 frame-grab pattern
 * kept in one long-lived context, as §6.3 requires, rather than a
 * new context per hover. The playback engine's context is never
 * touched. Any failure answers null and the seek bar shows its
 * time/chapter preview without a frame.
 */
class MpvSeekThumbnailGrabber : SeekFrameGrabber, Closeable {

    private var context: Pointer? = null
    private var outDir: File? = null
    private var loadedPath: String? = null
    private var closed = false

    @Synchronized
    override fun grab(file: File, positionMs: Long, exact: Boolean): BufferedImage? {
        if (closed || !file.isFile) return null
        val lib = MpvPlayback.library() ?: return null
        return runCatching { grabNow(lib, file, positionMs.coerceAtLeast(0L), exact) }
            .onFailure { SafeLog.w(TAG, "seek frame grab failed for ${file.name}", it) }
            .getOrNull()
    }

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        val lib = MpvPlayback.library()
        context?.let { created -> runCatching { lib?.mpv_terminate_destroy(created) } }
        context = null
        loadedPath = null
        outDir?.deleteRecursively()
        outDir = null
    }

    private fun grabNow(lib: LibMpv, file: File, positionMs: Long, exact: Boolean): BufferedImage? {
        val ctx = ensureContext(lib) ?: return null
        val dir = outDir ?: return null
        if (loadedPath != file.absolutePath) {
            clearFrames(dir)
            lib.mpv_command(ctx, mpvArgs("loadfile", file.absolutePath, "replace"))
            loadedPath = file.absolutePath
            if (!waitForLoaded(lib, ctx)) return null
            lib.mpv_set_property_string(ctx, "pause", "yes")
        }
        clearFrames(dir)
        val flags = if (exact) "absolute+exact" else "absolute+keyframes"
        lib.mpv_command(ctx, mpvArgs("seek", (positionMs / 1000.0).toString(), flags))

        val deadline = System.nanoTime() + DEADLINE_NANOS
        var frame: File? = null
        while (System.nanoTime() < deadline) {
            frame = dir.listFiles()
                ?.filter { it.isFile && it.length() > 0 }
                ?.minByOrNull { it.name }
            if (frame != null && stable(frame)) break
            Thread.sleep(POLL_MS)
        }
        val ready = frame ?: return null
        return runCatching { ImageIO.read(ready) }.getOrNull()
    }

    private fun ensureContext(lib: LibMpv): Pointer? {
        context?.let { return it }
        val dir = Files.createTempDirectory("teledrive-seek-frame").toFile()
        val created = lib.mpv_create() ?: return null
        fun option(name: String, value: String) {
            lib.mpv_set_option_string(created, name, value)
        }
        option("vo", "image")
        option("ao", "null")
        option("image-format", "jpg")
        option("image-outdir", dir.absolutePath)
        option("hwdec", "no")
        option("really-quiet", "yes")
        option("pause", "yes")
        option("keep-open", "yes")
        if (lib.mpv_initialize(created) != 0) {
            runCatching { lib.mpv_terminate_destroy(created) }
            dir.deleteRecursively()
            return null
        }
        context = created
        outDir = dir
        loadedPath = null
        return created
    }

    private fun waitForLoaded(lib: LibMpv, ctx: Pointer): Boolean {
        val deadline = System.nanoTime() + DEADLINE_NANOS
        while (System.nanoTime() < deadline) {
            val duration = property(lib, ctx, "duration")
            val position = property(lib, ctx, "time-pos")
            if (!duration.isNullOrBlank() || !position.isNullOrBlank()) return true
            if (property(lib, ctx, "eof-reached") == "yes") return false
            Thread.sleep(POLL_MS)
        }
        return false
    }

    private fun clearFrames(dir: File) {
        dir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    /** The written file's size stopped changing: the frame is fully on disk. */
    private fun stable(file: File): Boolean {
        val first = file.length()
        if (first <= 0) return false
        Thread.sleep(STABLE_MS)
        return file.length() == first
    }

    private fun property(lib: LibMpv, ctx: Pointer, name: String): String? {
        val value = lib.mpv_get_property_string(ctx, name) ?: return null
        return try {
            value.getString(0, "UTF-8")
        } finally {
            lib.mpv_free(value)
        }
    }

    private companion object {
        const val TAG = "MpvSeekThumbnailGrabber"
        const val POLL_MS = 50L
        const val STABLE_MS = 100L
        const val DEADLINE_NANOS = 5_000_000_000L
    }
}
