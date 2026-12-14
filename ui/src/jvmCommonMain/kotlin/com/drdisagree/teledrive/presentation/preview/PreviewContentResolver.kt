package com.drdisagree.teledrive.presentation.preview

import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.preview_archive_failed
import com.drdisagree.teledrive.resources.preview_fetch_failed
import com.drdisagree.teledrive.resources.preview_no_copy_available
import com.drdisagree.teledrive.resources.preview_no_preview_for_type
import com.drdisagree.teledrive.resources.preview_only_zip
import com.drdisagree.teledrive.resources.preview_read_failed
import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.core.media.ApkIconExtractor
import com.drdisagree.teledrive.core.media.ApkInspector
import com.drdisagree.teledrive.core.media.MediaPart
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramDownloadEvent
import com.drdisagree.teledrive.data.local.dao.CacheDao
import com.drdisagree.teledrive.data.local.dao.FilePartDao
import com.drdisagree.teledrive.data.local.entity.CacheEntryEntity
import com.drdisagree.teledrive.data.local.entity.CacheEntryType
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.timeout
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.FlowPreview
import kotlin.time.Duration.Companion.seconds
import net.lingala.zip4j.ZipFile
import java.io.File

/** Original local files are always plaintext; only remote copies and caches are ever encrypted. */
class PreviewContentResolver(
    private val storagePaths: AppStoragePaths,
    private val telegramClient: TelegramClient,
    private val streamCrypto: StreamCrypto,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val cacheDao: CacheDao,
    private val filePartDao: FilePartDao,
    private val settingsRepository: SettingsRepository,
    private val thumbnailStore: ThumbnailStore,
    private val dispatchers: DispatcherProvider
) {

    fun resolve(file: DriveFile): Flow<PreviewContent> =
        resolve(file, PreviewFetchPolicy.DEFAULT)

    fun resolve(file: DriveFile, policy: PreviewFetchPolicy): Flow<PreviewContent> = flow {
        emit(PreviewContent.Loading)
        val localPath = file.localPath?.takeIf { File(it).exists() }
        if (localPath != null) {
            emit(fromLocal(file, localPath, policy))
            return@flow
        }

        val remoteFileId = file.remoteFileId
        if (!file.hasRemoteCopy || remoteFileId == null) {
            emit(PreviewContent.Failed(Res.string.preview_no_copy_available))
            return@flow
        }

        val prefs = settingsRepository.preferences.first()
        val isMedia = file.category == FileCategory.VIDEO || file.category == FileCategory.AUDIO
        val parts = if (isMedia) filePartDao.partsOf(file.id) else emptyList()
        val streamMedia = shouldStreamMedia(prefs.streamBeforeDownload, policy)

        // No thumbnail frame grab on open: it was a second consumer
        // of the same single ranged download, delaying the first
        // frame and pulling bytes after the viewer left. Tiles get
        // frames through the thumbnail store when actually shown.
        if (streamMedia && isMedia && parts.isNotEmpty()) {
            val mediaParts = parts.mapNotNull { part ->
                part.remoteFileId?.let { MediaPart(it, part.plainOffset, part.plainSize) }
            }
            if (mediaParts.size == parts.size &&
                (!file.isEncrypted || wrappedKeyRepository.exists(CryptoKeys.CONTENT))
            ) {
                emit(
                    PreviewContent.StreamedMedia(
                        remoteFileId = remoteFileId,
                        isAudio = file.category == FileCategory.AUDIO,
                        parts = mediaParts,
                        encrypted = file.isEncrypted
                    )
                )
                return@flow
            }
        }

        if (streamMedia && isMedia && parts.isEmpty()) {
            if (!file.isEncrypted) {
                emit(
                    PreviewContent.StreamedMedia(
                        remoteFileId = remoteFileId,
                        isAudio = file.category == FileCategory.AUDIO
                    )
                )
                return@flow
            }

            if (wrappedKeyRepository.exists(CryptoKeys.CONTENT)) {
                val single = listOf(MediaPart(remoteFileId, 0, file.sizeBytes))
                emit(
                    PreviewContent.StreamedMedia(
                        remoteFileId = remoteFileId,
                        isAudio = file.category == FileCategory.AUDIO,
                        parts = single,
                        encrypted = true
                    )
                )
                return@flow
            }
        }

        // Only files the surface's fetch policy allows are fetched on open, so browsing
        // stays instant and a large transfer never starts unasked.
        if (!isAutoFetchable(file.mimeType, file.name, file.sizeBytes, policy)) {
            emit(PreviewContent.RequiresDownload(file.sizeBytes))
            return@flow
        }

        // Internal retry (2.1.6): a fetch that succeeds seconds
        // later must not present as "Could not fetch file" first.
        // Rapid navigation + neighbour prefetch raced the same
        // cache file and one side failed; the per-file lock in
        // fetchToCache serializes that, and one quiet retry covers
        // a transient TDLib failure before any error is shown.
        var cached: File? = null
        var attempt = 0
        while (cached == null && attempt < FETCH_ATTEMPTS) {
            if (attempt > 0) delay(FETCH_RETRY_DELAY_MS)
            cached = try {
                fetchToCache(file, policy.downloadPriority) { transferred, total, finishing ->
                    emit(PreviewContent.DownloadProgress(transferred, total, finishing))
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                SafeLog.w(TAG, "Preview fetch attempt failed", failure)
                null
            }
            attempt++
        }
        if (cached == null) {
            emit(PreviewContent.Failed(Res.string.preview_fetch_failed))
        } else {
            emit(fromLocal(file, cached.absolutePath, policy))
            if (file.isEncrypted && MimeTypes.isImage(file.mimeType)) {
                runCatching { thumbnailStore.storeFromDecrypted(file.id, cached) }
            }
        }
    }
        .catch { failure ->
            SafeLog.w(TAG, "Preview failed", failure)
            emit(PreviewContent.Failed(Res.string.preview_fetch_failed))
        }
        .flowOn(dispatchers.io)


    private fun fromLocal(file: DriveFile, path: String, policy: PreviewFetchPolicy): PreviewContent {
        // Documents route before archives: a .cbz is a zip on disk but a
        // comic in the document family, never the zip-listing branch.
        MimeTypes.documentKindOf(file.mimeType, file.name)?.let { kind ->
            return PreviewContent.Document(path, kind)
        }
        // Desktop (openDirectly): HTML is a page for a browser engine,
        // whole file, scripts and styling intact. Other surfaces keep
        // the historical text rendering below.
        if (policy.openDirectly && isHtmlFile(file.mimeType, file.name)) {
            return PreviewContent.HtmlDocument(path)
        }
        return when {
        MimeTypes.isImage(file.mimeType) -> PreviewContent.Image(File(path))
        MimeTypes.isVideo(file.mimeType) -> PreviewContent.LocalMedia(path, isAudio = false)
        MimeTypes.isAudio(file.mimeType) -> PreviewContent.LocalMedia(path, isAudio = true)
        MimeTypes.isPdf(file.mimeType) -> PreviewContent.Pdf(path)
        MimeTypes.isText(file.mimeType) -> readText(path)
        isArchiveFile(file.mimeType, file.name) -> readArchive(file, path)
        MimeTypes.isApk(file.mimeType, file.name) -> readApk(path)
        else -> PreviewContent.Unsupported(Res.string.preview_no_preview_for_type)
        }
    }

    private fun readApk(path: String): PreviewContent = runCatching {
        val file = File(path)
        val iconBytes = ApkIconExtractor.extractIconBytes(file)
        val info = ApkInspector.inspect(file)
        if (iconBytes != null || info != null) {
            PreviewContent.Apk(
                iconBytes = iconBytes,
                label = info?.label,
                packageName = info?.packageName,
                versionName = info?.versionName,
                versionCode = info?.versionCode,
                minSdk = info?.minSdk,
                targetSdk = info?.targetSdk,
                permissions = info?.permissions.orEmpty(),
                sizeBytes = file.length()
            )
        } else {
            PreviewContent.Unsupported(Res.string.preview_no_preview_for_type)
        }
    }.getOrElse { PreviewContent.Unsupported(Res.string.preview_no_preview_for_type) }

    private fun readText(path: String): PreviewContent = runCatching {
        val target = File(path)
        val truncated = target.length() > TEXT_LIMIT
        val bytes = target.inputStream().use { stream ->
            val buffer = ByteArray(TEXT_LIMIT)
            var read = 0
            while (read < TEXT_LIMIT) {
                val count = stream.read(buffer, read, TEXT_LIMIT - read)
                if (count <= 0) break
                read += count
            }
            buffer.copyOf(read)
        }
        PreviewContent.PlainText(String(bytes, Charsets.UTF_8), truncated)
    }.getOrElse { PreviewContent.Failed(Res.string.preview_read_failed) }

    private fun readArchive(file: DriveFile, path: String): PreviewContent {
        if (file.mimeType != "application/zip") {
            return PreviewContent.Unsupported(Res.string.preview_only_zip)
        }
        return runCatching {
            val entries = ZipFile(path).fileHeaders.map { header ->
                ArchiveEntry(
                    name = header.fileName,
                    sizeBytes = header.uncompressedSize,
                    compressedBytes = header.compressedSize,
                    isDirectory = header.isDirectory
                )
            }
            PreviewContent.Archive(entries, "ZIP")
        }.getOrElse { PreviewContent.Failed(Res.string.preview_archive_failed) }
    }

    @OptIn(FlowPreview::class)
    private suspend fun fetchToCache(
        file: DriveFile,
        downloadPriority: Int,
        onProgress: suspend (Long, Long, Boolean) -> Unit
    ): File? = fetchLockFor(file.id).withLock {
        fetchToCacheLocked(file, downloadPriority, onProgress)
    }

    private suspend fun fetchToCacheLocked(
        file: DriveFile,
        downloadPriority: Int,
        onProgress: suspend (Long, Long, Boolean) -> Unit
    ): File? {
        val previewDir = File(storagePaths.cacheDir, "previews").apply { mkdirs() }
        val target = File(previewDir, "${file.id}-${file.name}")
        if (target.exists() && target.length() > 0) {
            // A truncated cache copy (killed mid-copy in an older build)
            // must never be served as the picture: it decodes as a stall
            // or a broken image forever. Size is the truth we have.
            val truncated = !file.isEncrypted && file.sizeBytes > 0 &&
                target.length() != file.sizeBytes
            if (!truncated) {
                cacheDao.touch(target.absolutePath, System.currentTimeMillis())
                return target
            }
            target.delete()
        }

        var tdlibPath: String? = null
        var lastTransferred = 0L
        var lastTotal = file.sizeBytes
        // Stall watchdog: bytes that stop moving for a full minute are
        // a failed fetch with a reason and a retry, not a preparing
        // screen that sits forever (field-test problem 8). Progress
        // events reset the clock, so a slow-but-moving download is
        // never cut.
        telegramClient.downloadDocumentWithPriority(
            file.remoteFileId ?: return null, downloadPriority
        )
            .timeout(STALL_TIMEOUT_SECONDS.seconds)
            .collect { event ->
                when (event) {
                    is TelegramDownloadEvent.Progress -> {
                        lastTransferred = event.transferredBytes
                        lastTotal = event.totalBytes
                        onProgress(event.transferredBytes, event.totalBytes, false)
                    }

                    is TelegramDownloadEvent.Completed -> {
                        tdlibPath = event.localPath
                        // Bytes landed; copy/decrypt/cache still ahead.
                        // Name that stage instead of leaving the last
                        // percent (99%) pinned while it runs.
                        onProgress(lastTransferred, lastTotal, true)
                    }
                }
            }
        val source = tdlibPath?.let(::File)?.takeIf { it.exists() } ?: return null

        // Land beside the target and rename into place: a crash or a
        // second opener mid-copy can never observe a partial picture.
        // Unique partial per attempt: two openers of the same file
        // (rapid nav + neighbour prefetch) must never share, delete
        // or rename each other's half-copied picture.
        val partial = File(
            previewDir,
            "${file.id}-${file.name}.${java.util.UUID.randomUUID()}.part"
        )
        val success = runCatching {
            if (file.isEncrypted) {
                val key = wrappedKeyRepository.get(CryptoKeys.CONTENT)
                    ?: error("Encryption key missing")
                source.inputStream().buffered().use { input ->
                    partial.outputStream().buffered().use { output ->
                        streamCrypto.decryptStream(key, input, output)
                    }
                }
            } else {
                source.copyTo(partial, overwrite = true)
            }
            if (!partial.renameTo(target)) {
                partial.copyTo(target, overwrite = true)
                partial.delete()
            }
        }.isSuccess

        if (!success) {
            partial.delete()
            return null
        }
        runCatching { telegramClient.deleteLocalCopy(file.remoteFileId ?: return@runCatching) }
        val now = System.currentTimeMillis()
        cacheDao.upsert(
            CacheEntryEntity(
                path = target.absolutePath,
                fileId = file.id,
                type = CacheEntryType.PREVIEW,
                sizeBytes = target.length(),
                encrypted = false,
                createdAt = now,
                lastAccessAt = now
            )
        )
        return target
    }

    companion object {
        internal fun isHtmlFile(mimeType: String, fileName: String?): Boolean =
            mimeType == "text/html" ||
                fileName?.lowercase()?.let { it.endsWith(".html") || it.endsWith(".htm") } == true

        private const val TAG = "PreviewContent"
        private const val TEXT_LIMIT = 256 * 1024
        private const val STALL_TIMEOUT_SECONDS = 60L
        private const val FETCH_ATTEMPTS = 2
        private const val FETCH_RETRY_DELAY_MS = 750L

        // One fetch at a time per file, process-wide: the viewer and
        // neighbour prefetch ask for the same photo concurrently
        // during rapid navigation.
        private val fetchLocks =
            java.util.concurrent.ConcurrentHashMap<String, Mutex>()

        private fun fetchLockFor(fileId: String): Mutex =
            fetchLocks.getOrPut(fileId) { Mutex() }
    }
}
