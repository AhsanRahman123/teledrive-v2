package com.drdisagree.teledrive.presentation.preview

import com.drdisagree.teledrive.core.media.ThumbnailStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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
import kotlinx.coroutines.flow.timeout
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

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)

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

        if (streamMedia && isMedia && parts.isNotEmpty()) {
            val mediaParts = parts.mapNotNull { part ->
                part.remoteFileId?.let { MediaPart(it, part.plainOffset, part.plainSize) }
            }
            if (mediaParts.size == parts.size &&
                (!file.isEncrypted || wrappedKeyRepository.exists(CryptoKeys.CONTENT))
            ) {
                captureVideoFrame(file, mediaParts)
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
                captureVideoFrame(
                    file,
                    listOf(MediaPart(remoteFileId, 0, file.sizeBytes))
                )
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
                captureVideoFrame(file, single)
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

        val cached = fetchToCache(file) { transferred, total, finishing ->
            emit(PreviewContent.DownloadProgress(transferred, total, finishing))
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

    private fun captureVideoFrame(file: DriveFile, parts: List<MediaPart>) {
        // Any streamed video, encrypted or not: a document-uploaded movie
        // has no Telegram thumbnail, so the frame grab is its only tile.
        if (file.category != FileCategory.VIDEO &&
            !MimeTypes.isVideo(file.mimeType, file.name)
        ) return
        scope.launch {
            runCatching {
                thumbnailStore.storeFromStream(file.id, parts, encrypted = file.isEncrypted)
            }
        }
    }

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
        telegramClient.downloadDocument(file.remoteFileId ?: return null)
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
        val partial = File(previewDir, "${file.id}-${file.name}.part")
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
    }
}
