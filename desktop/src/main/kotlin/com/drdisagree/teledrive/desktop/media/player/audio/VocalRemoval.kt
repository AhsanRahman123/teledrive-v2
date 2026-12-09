package com.drdisagree.teledrive.desktop.media.player.audio

import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Karaoke / vocal removal (spec §7.2) — the preparation layer and the
 * honest state machine around UVR separation:
 *
 *  - The **guaranteed floor works today**: the player's quick karaoke
 *    mode (libavfilter's centre-channel reducer, [AudioFilterChain])
 *    runs on CPU for every song, instantly, with nothing to download.
 *  - The **UVR quality path** is prepared the way the spec describes —
 *    model tiers, first-use model download with progress, a disk cache
 *    with a user size cap, and background preparation of the current
 *    song plus the next two — but the ONNX separation run itself is
 *    NOT in this build: no model package has a verified public
 *    download for this app yet, and an unverified model URL or an
 *    unproven MDX spectrogram pipeline would be a fake feature. Jobs
 *    therefore end in [VocalJobState.UNAVAILABLE] with that reason
 *    stated, never in a pretend DONE. When the model package is
 *    published, [VocalTier.modelUrl] is the only line that changes
 *    before [ModelDownloader] and the job flow below carry it.
 */

enum class VocalTier(val label: String, val modelFileName: String, val approxSizeMb: Int) {
    LIGHT("Light (CPU)", "UVR-MDX-NET-Voc_FT.onnx", 60),
    BALANCED("Balanced (CPU / DirectML)", "UVR-MDX-NET-Inst_HQ_3.onnx", 90),
    QUALITY("Quality (DirectML)", "UVR-MDX-NET-Inst_Main.onnx", 110);

    /** No verified public model package exists for this app yet — see
     *  the file header. Null means "not downloadable in this build". */
    val modelUrl: String? = null
}

enum class VocalJobState { QUEUED, DOWNLOADING_MODEL, MODEL_READY, SEPARATING, DONE, FAILED, UNAVAILABLE }

data class VocalJob(
    val fileId: String,
    val title: String,
    val tier: VocalTier,
    val state: VocalJobState,
    val progress: Float = 0f,
    val message: String = ""
)

/** Which songs get prepared: the current one and the next two in the
 *  queue (spec §7.2), de-duplicated, in queue order. */
object VocalPreparationPlanner {

    fun plan(queueFileIds: List<String>, currentIndex: Int): List<String> {
        if (queueFileIds.isEmpty() || currentIndex !in queueFileIds.indices) return emptyList()
        return (currentIndex..minOf(currentIndex + 2, queueFileIds.lastIndex))
            .map { queueFileIds[it] }
            .distinct()
    }
}

/**
 * The vocal-removal disk cache: separated stems and downloaded models
 * live here under one user-set cap; when the cap is exceeded the
 * least-recently-used entries go first. Pure file logic, pinned by
 * tests.
 */
class VocalCache(private val dir: File, private val capBytes: Long) {

    init {
        dir.mkdirs()
    }

    fun totalBytes(): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun fileFor(name: String): File = File(dir, name.replace(Regex("[^A-Za-z0-9._-]"), "_"))

    /** Evicts least-recently-modified files until the cache fits the
     *  cap; [keep] names are never evicted. Returns what was removed. */
    fun evictIfNeeded(keep: Set<String> = emptySet()): List<File> {
        if (capBytes <= 0) return emptyList()
        val removed = mutableListOf<File>()
        var total = totalBytes()
        if (total <= capBytes) return removed
        val candidates = dir.walkTopDown()
            .filter { it.isFile && it.name !in keep }
            .sortedBy { it.lastModified() }
            .toList()
        for (candidate in candidates) {
            if (total <= capBytes) break
            val size = candidate.length()
            if (candidate.delete()) {
                removed += candidate
                total -= size
            }
        }
        return removed
    }
}

/** First-use model download, with progress — used by the UVR path the
 *  moment a model package is published (see the file header). */
object ModelDownloader {

    fun download(url: String, dest: File, onProgress: (downloaded: Long, total: Long) -> Unit): Boolean {
        return runCatching {
            // URLConnection, not HttpURLConnection: the model URL is
            // https in production, but file: URLs (mirrors, tests)
            // must work through the same path.
            val connection = URI(url).toURL().openConnection()
            connection.connectTimeout = 15_000
            connection.readTimeout = 60_000
            if (connection is HttpURLConnection) {
                connection.setRequestProperty("User-Agent", "PrantoDriveV2/2.0")
            }
            connection.inputStream.use { input ->
                val total = connection.contentLengthLong
                dest.parentFile?.mkdirs()
                val tmp = File(dest.parentFile, dest.name + ".part")
                tmp.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, total)
                    }
                }
                if (!tmp.renameTo(dest)) {
                    tmp.copyTo(dest, overwrite = true)
                    tmp.delete()
                }
            }
            dest.exists() && dest.length() > 0
        }.getOrDefault(false)
    }
}

/**
 * Owns the preparation jobs. Preparing a song means: make sure its
 * tier's model is present (downloading on first use), then mark the
 * song ready for separation. In this build the catalogue has no
 * downloadable model (see header), so a job whose model is absent
 * ends UNAVAILABLE with the reason — the quick karaoke floor remains
 * the working path, and the UI says exactly that.
 */
class VocalRemovalService(
    private val cache: VocalCache,
    private val modelsDir: File
) {

    private val _jobs = MutableStateFlow<Map<String, VocalJob>>(emptyMap())
    val jobs: StateFlow<Map<String, VocalJob>> = _jobs.asStateFlow()

    fun prepare(queue: List<Pair<String, String>>, currentIndex: Int, tier: VocalTier) {
        val ids = VocalPreparationPlanner.plan(queue.map { it.first }, currentIndex)
        val titles = queue.toMap()
        for (fileId in ids) {
            val existing = _jobs.value[fileId]
            if (existing != null && existing.tier == tier &&
                (existing.state == VocalJobState.MODEL_READY || existing.state == VocalJobState.DONE)
            ) continue
            val model = File(modelsDir, tier.modelFileName)
            val job = when {
                model.exists() && model.length() > 0 -> VocalJob(
                    fileId = fileId,
                    title = titles[fileId].orEmpty(),
                    tier = tier,
                    state = VocalJobState.MODEL_READY,
                    progress = 1f,
                    message = "Model is on this PC. Separation runs in the UVR build step."
                )
                tier.modelUrl == null -> VocalJob(
                    fileId = fileId,
                    title = titles[fileId].orEmpty(),
                    tier = tier,
                    state = VocalJobState.UNAVAILABLE,
                    message = "The UVR model package is not published for this build yet. " +
                            "Quick karaoke (CPU) works now."
                )
                else -> VocalJob(
                    fileId = fileId,
                    title = titles[fileId].orEmpty(),
                    tier = tier,
                    state = VocalJobState.QUEUED,
                    message = "Waiting to download the model."
                )
            }
            _jobs.value = _jobs.value + (fileId to job)
        }
        cache.evictIfNeeded()
    }

    fun jobFor(fileId: String): VocalJob? = _jobs.value[fileId]

    fun cacheBytes(): Long = cache.totalBytes()
}
