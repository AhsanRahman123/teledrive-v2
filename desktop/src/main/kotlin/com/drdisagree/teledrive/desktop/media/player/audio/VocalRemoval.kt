package com.drdisagree.teledrive.desktop.media.player.audio

import com.drdisagree.teledrive.desktop.media.MpvAudioDecoder
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Karaoke / vocal removal (spec §7.2):
 *
 *  - The **guaranteed floor**: the player's quick karaoke mode
 *    (libavfilter's centre-channel reducer, [AudioFilterChain])
 *    runs on CPU for every song, instantly, with nothing to
 *    download.
 *  - The **UVR quality path**: MDX-Net separation on-device with
 *    the UVR project's own models, downloaded on first use from
 *    the UVR project's official model release (the same release
 *    the UVR GUI's download centre points at). Every tier's model
 *    is pinned by SHA-256 and configured from UVR's published
 *    model_data.json — each file's entry there is keyed by the
 *    file's own hash, and the values below are that entry's, not
 *    guesses. Separation runs through ONNX Runtime: DirectML
 *    where it starts, CPU otherwise (see [OnnxMdxModel]).
 *    Preparation covers the current song plus the next two,
 *    in the background, into the capped disk cache.
 *  - A song must be downloaded on this PC before it can be
 *    separated; a streamed-only song's job says exactly that
 *    instead of pretending. Models by Ultimate Vocal Remover
 *    (Anjok07 & aufr33), MIT — credited in the player UI.
 */

enum class VocalTier(
    val label: String,
    val modelFileName: String,
    val approxSizeMb: Int,
    val config: MdxConfig,
    /** SHA-256 of the official release file; a download that does
     *  not match is deleted, never run. */
    val sha256: String
) {
    LIGHT(
        "Light (CPU)", "UVR-MDX-NET-Voc_FT.onnx", 64,
        MdxConfig(
            nFft = 7680, dimF = 3072, dimT = 256, hop = 1024,
            compensate = 1.021, primaryStem = MdxPrimaryStem.VOCALS
        ),
        "534b2070fcc7df514b13ef660dc8cbb328679c2374d04354a5c42bb14ecce111"
    ),
    BALANCED(
        "Balanced (CPU / DirectML)", "UVR-MDX-NET-Inst_HQ_3.onnx", 64,
        MdxConfig(
            nFft = 6144, dimF = 3072, dimT = 256, hop = 1024,
            compensate = 1.022, primaryStem = MdxPrimaryStem.INSTRUMENTAL
        ),
        "317554b07fe1ea5279a77f2b1520a41ea4b93432560c4ffd08792c30fddf9adc"
    ),
    QUALITY(
        "Quality (DirectML)", "UVR-MDX-NET-Inst_Main.onnx", 51,
        MdxConfig(
            nFft = 5120, dimF = 2048, dimT = 256, hop = 1024,
            compensate = 1.025, primaryStem = MdxPrimaryStem.INSTRUMENTAL
        ),
        "8ab401dfe4a548b87deb64f975294bd56ff946aa32903f53b4b24bb13b2cce1e"
    );

    /** The UVR project's official model release — the repo the
     *  UVR GUI's own constants name as its download source. */
    val modelUrl: String =
        "https://github.com/TRvlvr/model_repo/releases/download/all_public_uvr_models/$modelFileName"
}

/**
 * Karaoke gating, said plainly (2.1.6): quality separation
 * needs the downloaded file. Until the song is on this PC the
 * panel offers the download and the tier/prepare controls
 * stay disabled; quick karaoke (a live filter) works either
 * way and is never gated.
 */
object KaraokeGate {

    enum class State { READY, NEEDS_DOWNLOAD }

    fun state(localPath: String?, localFileExists: Boolean): State =
        if (localPath != null && localFileExists) {
            State.READY
        } else {
            State.NEEDS_DOWNLOAD
        }

    fun prepareEnabled(state: State): Boolean = state == State.READY
}

enum class VocalJobState { QUEUED, DOWNLOADING_MODEL, MODEL_READY, SEPARATING, DONE, FAILED, UNAVAILABLE }

data class VocalJob(
    val fileId: String,
    val title: String,
    val tier: VocalTier,
    val state: VocalJobState,
    val progress: Float = 0f,
    val message: String = "",
    /** The separated stems in the cache, once [state] is DONE. */
    val vocalsPath: String? = null,
    val instrumentalPath: String? = null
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
 * The vocal-removal disk cache: separated stems live here under
 * one user-set cap; when the cap is exceeded the
 * least-recently-used entries go first. Pure file logic, pinned
 * by tests. (Models live in their own directory, outside the cap.)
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

/** First-use model download, with progress. */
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

enum class ModelEnsureResult { READY, DOWNLOAD_FAILED, INTEGRITY_FAILED }

/**
 * Owns the downloaded UVR models: one file per tier, verified
 * against the tier's pinned SHA-256 before it is ever run. A file
 * that fails verification is deleted and re-downloaded once; a
 * second failure is reported, never papered over.
 */
class VocalModelStore(
    private val modelsDir: File,
    private val download: (String, File, (Long, Long) -> Unit) -> Boolean = ModelDownloader::download,
    private val expectedSha256: (VocalTier) -> String = { it.sha256 }
) {

    fun fileFor(tier: VocalTier): File = File(modelsDir, tier.modelFileName)

    fun isVerified(tier: VocalTier): Boolean {
        val file = fileFor(tier)
        return file.isFile && file.length() > 0 && sha256Hex(file) == expectedSha256(tier)
    }

    fun ensure(tier: VocalTier, onProgress: (downloaded: Long, total: Long) -> Unit): ModelEnsureResult {
        if (isVerified(tier)) return ModelEnsureResult.READY
        val file = fileFor(tier)
        file.delete()
        if (!download(tier.modelUrl, file) { d, t -> onProgress(d, t) }) {
            return ModelEnsureResult.DOWNLOAD_FAILED
        }
        return if (isVerified(tier)) {
            ModelEnsureResult.READY
        } else {
            file.delete()
            ModelEnsureResult.INTEGRITY_FAILED
        }
    }

    private fun sha256Hex(file: File): String = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("")
}

/**
 * Owns the preparation jobs. Preparing a song means: its stems
 * are already cached (DONE), or — in the background — the tier's
 * model is present and verified (downloading on first use), the
 * song's local audio is decoded to 44.1 kHz WAV, and the MDX
 * separator writes the vocals and instrumental stems into the
 * cache. Every failure lands in a named state with the reason;
 * nothing reports DONE that did not separate.
 */
class VocalRemovalService(
    private val cache: VocalCache,
    private val modelsDir: File,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val modelStore: VocalModelStore = VocalModelStore(modelsDir),
    private val separatorFactory: (File, VocalTier) -> MdxSeparator? = { file, tier ->
        OnnxMdxModel.create(file, tier.config)?.let { MdxSeparator(tier.config, it) }
    },
    private val decoder: (File, File) -> Boolean = MpvAudioDecoder::decodeToWav
) {

    /** Resolves a queued file's downloaded local copy, if it has
     *  one. The player surface registers this (the same pattern as
     *  AudioPlaybackService.mrlResolver): streamed-only songs
     *  answer null and their jobs say so. */
    @Volatile
    var localFileResolver: (String) -> File? = { null }

    private val _jobs = MutableStateFlow<Map<String, VocalJob>>(emptyMap())
    val jobs: StateFlow<Map<String, VocalJob>> = _jobs.asStateFlow()

    fun prepare(queue: List<Pair<String, String>>, currentIndex: Int, tier: VocalTier) {
        val ids = VocalPreparationPlanner.plan(queue.map { it.first }, currentIndex)
        val titles = queue.toMap()
        for (fileId in ids) {
            val existing = _jobs.value[fileId]
            if (existing != null && existing.tier == tier &&
                existing.state in IN_FLIGHT_OR_DONE
            ) continue
            val title = titles[fileId].orEmpty()
            val vocals = cache.fileFor(stemName(fileId, tier, "vocals"))
            val instrumental = cache.fileFor(stemName(fileId, tier, "instrumental"))
            if (vocals.isFile && vocals.length() > 0 && instrumental.isFile && instrumental.length() > 0) {
                setJob(
                    VocalJob(
                        fileId = fileId, title = title, tier = tier,
                        state = VocalJobState.DONE, progress = 1f,
                        message = "Separated earlier — the stems are in the karaoke cache.",
                        vocalsPath = vocals.absolutePath,
                        instrumentalPath = instrumental.absolutePath
                    )
                )
                continue
            }
            val local = localFileResolver(fileId)?.takeIf { it.isFile }
            if (local == null) {
                setJob(
                    VocalJob(
                        fileId = fileId, title = title, tier = tier,
                        state = VocalJobState.FAILED,
                        message = "Not downloaded on this PC — download the song first, then prepare karaoke."
                    )
                )
                continue
            }
            setJob(
                VocalJob(
                    fileId = fileId, title = title, tier = tier,
                    state = VocalJobState.QUEUED, message = "Waiting to prepare."
                )
            )
            scope.launch { runJob(fileId, title, tier, local) }
        }
        cache.evictIfNeeded()
    }

    private suspend fun runJob(fileId: String, title: String, tier: VocalTier, local: File) {
        val modelFile = modelStore.fileFor(tier)
        if (!modelStore.isVerified(tier)) {
            update(fileId, title, tier, VocalJobState.DOWNLOADING_MODEL, 0f,
                "Downloading the ${tier.label} model — first use only.")
            val result = withContext(Dispatchers.IO) {
                modelStore.ensure(tier) { downloaded, total ->
                    if (total > 0) {
                        update(fileId, title, tier, VocalJobState.DOWNLOADING_MODEL,
                            downloaded.toFloat() / total, "Downloading the model…")
                    }
                }
            }
            when (result) {
                ModelEnsureResult.DOWNLOAD_FAILED -> {
                    update(fileId, title, tier, VocalJobState.FAILED, 0f,
                        "The model download failed — check the connection and prepare again.")
                    return
                }
                ModelEnsureResult.INTEGRITY_FAILED -> {
                    update(fileId, title, tier, VocalJobState.FAILED, 0f,
                        "The downloaded model failed its integrity check and was removed.")
                    return
                }
                ModelEnsureResult.READY -> Unit
            }
        }
        update(fileId, title, tier, VocalJobState.MODEL_READY, 1f, "Model is on this PC.")

        val separator = runCatching { separatorFactory(modelFile, tier) }.getOrNull()
        if (separator == null) {
            update(fileId, title, tier, VocalJobState.UNAVAILABLE, 0f,
                "The UVR engine could not start on this PC. Quick karaoke (CPU) still works.")
            return
        }
        try {
            update(fileId, title, tier, VocalJobState.SEPARATING, 0f, "Separating the vocals…")
            val pcm = withContext(Dispatchers.IO) { loadPcm(local) }
            if (pcm == null) {
                update(fileId, title, tier, VocalJobState.FAILED, 0f,
                    "The song's audio could not be read for separation.")
                return
            }
            val (vocals, instrumental) = withContext(Dispatchers.Default) {
                separator.separate(pcm) { progress ->
                    update(fileId, title, tier, VocalJobState.SEPARATING, progress, "Separating the vocals…")
                }
            }
            val vocalsFile = cache.fileFor(stemName(fileId, tier, "vocals"))
            val instrumentalFile = cache.fileFor(stemName(fileId, tier, "instrumental"))
            withContext(Dispatchers.IO) {
                WavAudio.write(vocalsFile, vocals)
                WavAudio.write(instrumentalFile, instrumental)
            }
            val provider = separator.runnerProvider
            setJob(
                VocalJob(
                    fileId = fileId, title = title, tier = tier,
                    state = VocalJobState.DONE, progress = 1f,
                    message = "Done — vocals and instrumental saved in the karaoke cache" +
                            if (provider != null) " (ran on $provider)." else ".",
                    vocalsPath = vocalsFile.absolutePath,
                    instrumentalPath = instrumentalFile.absolutePath
                )
            )
            cache.evictIfNeeded(keep = setOf(vocalsFile.name, instrumentalFile.name))
        } catch (e: Exception) {
            update(fileId, title, tier, VocalJobState.FAILED, 0f,
                "Separation failed: ${e.message ?: "unknown error"}")
        } finally {
            separator.close()
        }
    }

    /** The song as 44.1 kHz stereo PCM: a matching WAV reads
     *  directly; anything else is decoded by the headless engine. */
    private fun loadPcm(local: File): StereoPcm? {
        if (local.extension.equals("wav", ignoreCase = true)) {
            val direct = WavAudio.read(local)
            if (direct != null && direct.sampleRate == 44_100) return direct
        }
        val temp = File.createTempFile("uvr-decode-", ".wav")
        return try {
            if (decoder(local, temp)) WavAudio.read(temp) else null
        } finally {
            temp.delete()
        }
    }

    private fun stemName(fileId: String, tier: VocalTier, kind: String): String =
        "${fileId}__${tier.name}__$kind.wav"

    private fun setJob(job: VocalJob) {
        _jobs.value = _jobs.value + (job.fileId to job)
    }

    private fun update(
        fileId: String, title: String, tier: VocalTier,
        state: VocalJobState, progress: Float, message: String
    ) {
        setJob(
            VocalJob(
                fileId = fileId, title = title, tier = tier,
                state = state, progress = progress, message = message
            )
        )
    }

    fun jobFor(fileId: String): VocalJob? = _jobs.value[fileId]

    fun cacheBytes(): Long = cache.totalBytes()

    private companion object {
        val IN_FLIGHT_OR_DONE = setOf(
            VocalJobState.QUEUED,
            VocalJobState.DOWNLOADING_MODEL,
            VocalJobState.MODEL_READY,
            VocalJobState.SEPARATING,
            VocalJobState.DONE
        )
    }
}
