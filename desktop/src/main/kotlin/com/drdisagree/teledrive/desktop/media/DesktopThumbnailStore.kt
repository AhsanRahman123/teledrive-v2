package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.core.files.Urls
import com.drdisagree.teledrive.core.media.MediaPart
import com.drdisagree.teledrive.core.media.PartedMediaByteSource
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramDownloadEvent
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.ThumbnailDao
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.ThumbnailEntity
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import java.awt.Color
import java.awt.Image
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO
import com.drdisagree.teledrive.core.media.ApkIconExtractor
import com.drdisagree.teledrive.desktop.media.player.audio.CoverArtLookup
import com.drdisagree.teledrive.desktop.media.player.audio.TrackMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Cache files are sealed when thumbnail encryption is on; non-images fall back to the thumbnail
 * Telegram holds.
 */
class DesktopThumbnailStore(
    private val storagePaths: AppStoragePaths,
    private val fileDao: FileDao,
    private val thumbnailDao: ThumbnailDao,
    private val telegramClient: TelegramClient,
    private val streamCrypto: StreamCrypto,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val settingsRepository: SettingsRepository
) : ThumbnailStore {

    private val generationSemaphore = Semaphore(3)

    /** Remote frame grabs that failed recently; tiles must not hammer TDLib. */
    private val failedFrameAt = ConcurrentHashMap<String, Long>()

    override suspend fun thumbnailBytes(fileId: String): ByteArray? {
        if (!settingsRepository.preferences.first().linkPreviews && isNote(fileId)) {
            thumbnailDao.delete(fileId)
            return null
        }
        thumbnailDao.byFileId(fileId)?.let { cached ->
            val file = File(cached.path)
            if (file.exists()) {
                // LRU touch at most hourly per tile: a DB write per
                // composed tile contended with the section's own
                // queries on every switch (section CPU report §6).
                val now = System.currentTimeMillis()
                if (now - cached.lastAccessAt > TOUCH_INTERVAL_MS) {
                    thumbnailDao.touch(fileId, now)
                }
                val raw = file.readBytes()
                return if (cached.encrypted) {
                    runCatching {
                        streamCrypto.decryptBytes(thumbnailKey(), raw)
                    }.getOrNull()
                } else raw
            }
            thumbnailDao.delete(fileId)
        }
        return generationSemaphore.withPermit { generate(fileId) }
    }

    override suspend fun uploadThumbnailFile(fileId: String): File? {
        val bytes = thumbnailBytes(fileId) ?: return null
        val dir = File(storagePaths.cacheDir, "upload-thumbs").apply { mkdirs() }
        val target = File(dir, "$fileId.jpg")
        return runCatching {
            if (!target.exists() || !target.readBytes().contentEquals(bytes)) {
                target.writeBytes(bytes)
            }
            target
        }.getOrNull()
    }

    private suspend fun isNote(fileId: String): Boolean =
        fileDao.byId(fileId)?.let { MimeTypes.isText(it.mimeType) } == true

    private suspend fun generate(fileId: String): ByteArray? {
        val entity = fileDao.byId(fileId) ?: return null
        val local = entity.localPath?.let { path ->
            val file = File(path)
            when {
                !file.exists() -> null
                MimeTypes.isText(entity.mimeType) -> linkThumbnail(file)
                MimeTypes.isImage(entity.mimeType) -> decodeImageThumbnail(file)
                // Document-uploaded movies carry a generic mime;
                // name/category are the honest signal, else local
                // video tiles never got a frame (2.1.7).
                entity.category == FileCategory.VIDEO ||
                    MimeTypes.isVideo(entity.mimeType, entity.name) ->
                    VideoFrameThumbnailer.grabFrame(file)?.let { scaleToThumbnail(it) }

                // A local song's cover is its embedded art; without
                // this the audio player had no cover (and no
                // cover-adaptive colours) for local files.
                entity.category == FileCategory.AUDIO ||
                    MimeTypes.isAudio(entity.mimeType) ->
                    EmbeddedCoverArt.extract(file)
                        ?.let { runCatching { ImageIO.read(ByteArrayInputStream(it)) }.getOrNull() }
                        ?.let { scaleToThumbnail(it) }

                MimeTypes.isApk(entity.mimeType, file.name) -> decodeApkIcon(file)
                else -> null
            }
        }

        val jpegBytes = if (local != null) {
            toJpeg(local)
        } else {
            val iconFileId = entity.iconFileId
            val telegram = if (iconFileId != null) {
                fetchIconBytes(entity, iconFileId) ?: fetchRemoteThumbnail(entity)
            } else {
                fetchRemoteThumbnail(entity)
            }
            // A document-uploaded movie has no Telegram thumbnail (#17):
            // grab a frame from the remote bytes themselves. A
            // remote/streamed song with no Telegram cover gets a
            // validated online cover instead of the placeholder
            // everywhere (field-test #19); either result is cached by
            // the save() below like every other thumbnail.
            telegram ?: remoteImageThumbnail(entity)?.let { toJpeg(it) }
                ?: frameFromRemote(entity)?.let { toJpeg(it) }
                ?: if (entity.category == FileCategory.AUDIO ||
                    MimeTypes.isAudio(entity.mimeType)
                ) {
                    withContext(Dispatchers.IO) {
                        CoverArtLookup.fetch(TrackMetadata.fromFileName(entity.name))
                    }
                } else {
                    null
                }
        } ?: return null
        return save(fileId, jpegBytes)
    }

    override suspend fun storeFromDecrypted(fileId: String, plain: File) {
        if (thumbnailDao.byFileId(fileId)?.let { File(it.path).exists() } == true) return
        val entity = fileDao.byId(fileId) ?: return
        if (!MimeTypes.isImage(entity.mimeType)) return
        generationSemaphore.withPermit {
            val image = decodeImageThumbnail(plain) ?: return@withPermit
            save(fileId, toJpeg(image))
        }
    }

    /**
     * Frame-grab a streamed video's thumbnail (#17). Only the head and
     * tail of the stream are fetched, laid into a sparse file at their
     * true offsets so container indexes (mp4 moov at the end, mkv cues)
     * still resolve; the bundled mpv grabs one frame from that. The
     * whole movie is never downloaded for a tile.
     */
    override suspend fun storeFromStream(
        fileId: String,
        parts: List<MediaPart>,
        encrypted: Boolean
    ) {
        if (parts.isEmpty()) return
        if (thumbnailDao.byFileId(fileId)?.let { File(it.path).exists() } == true) return
        val entity = fileDao.byId(fileId) ?: return
        generationSemaphore.withPermit {
            val frame = frameFromParts(entity, parts, encrypted) ?: return@withPermit
            save(fileId, toJpeg(frame))
        }
    }

    /**
     * A document-uploaded image often has no Telegram thumbnail at
     * all, so the tile stayed grey forever (B12). Fetch the image
     * itself (bounded size, failure cooldown) and shrink it here;
     * the result is cached by save() like every other thumbnail.
     * Encrypted images keep the icon/telegram path — their bytes
     * are sealed and this shortcut must not guess at them.
     */
    private suspend fun remoteImageThumbnail(entity: FileEntity): BufferedImage? {
        if (!MimeTypes.isImage(entity.mimeType) || entity.isEncrypted) return null
        if (entity.sizeBytes <= 0 || entity.sizeBytes > REMOTE_IMAGE_LIMIT_BYTES) {
            return null
        }
        val remoteFileId = entity.remoteFileId ?: return null
        val cooldownKey = "img:" + entity.id
        val lastFailure = failedFrameAt[cooldownKey]
        if (lastFailure != null &&
            System.currentTimeMillis() - lastFailure < FRAME_RETRY_COOLDOWN_MS
        ) {
            return null
        }
        var readyPath: String? = null
        runCatching {
            telegramClient.downloadDocumentWithPriority(
                remoteFileId,
                com.drdisagree.teledrive.core.telegram.TelegramClient.PRIORITY_BACKGROUND
            ).collect { event ->
                if (event is TelegramDownloadEvent.Completed) {
                    readyPath = event.localPath
                }
            }
        }
        val image = readyPath?.let { path ->
            File(path).takeIf { it.exists() }?.let(::decodeImageThumbnail)
        }
        if (image == null) {
            failedFrameAt[cooldownKey] = System.currentTimeMillis()
        } else {
            failedFrameAt.remove(cooldownKey)
        }
        return image
    }

    private suspend fun frameFromRemote(entity: FileEntity): BufferedImage? {
        val isVideo = entity.category == FileCategory.VIDEO ||
            MimeTypes.isVideo(entity.mimeType, entity.name)
        if (!isVideo) return null
        val remoteFileId = entity.remoteFileId ?: return null
        return frameFromParts(
            entity,
            listOf(MediaPart(remoteFileId, 0, entity.sizeBytes)),
            entity.isEncrypted
        )
    }

    private suspend fun frameFromParts(
        entity: FileEntity,
        parts: List<MediaPart>,
        encrypted: Boolean
    ): BufferedImage? {
        val lastFailure = failedFrameAt[entity.id]
        if (lastFailure != null &&
            System.currentTimeMillis() - lastFailure < FRAME_RETRY_COOLDOWN_MS
        ) {
            return null
        }
        val frame = runCatching {
            val source = PartedMediaByteSource(
                telegramClient = telegramClient,
                streamCrypto = streamCrypto,
                parts = parts,
                encrypted = encrypted,
                contentKey = if (encrypted) {
                    wrappedKeyRepository.get(CryptoKeys.CONTENT)
                } else {
                    null
                }
            )
            try {
                val total = source.size()
                if (total <= 0) return@runCatching null
                val dir = File(storagePaths.cacheDir, "thumb-frames").apply { mkdirs() }
                val extension = entity.name.substringAfterLast('.', "mkv")
                    .lowercase().filter { it.isLetterOrDigit() }.take(8)
                    .ifEmpty { "mkv" }
                val sparse = File(dir, "${entity.id}.$extension")
                try {
                    RandomAccessFile(sparse, "rw").use { file ->
                        file.setLength(total)
                        writeRange(source, file, 0, minOf(total, FRAME_HEAD_BYTES))
                        if (total > FRAME_HEAD_BYTES + FRAME_TAIL_BYTES) {
                            writeRange(
                                source,
                                file,
                                total - FRAME_TAIL_BYTES,
                                FRAME_TAIL_BYTES
                            )
                        }
                    }
                    VideoFrameThumbnailer.grabFrame(sparse)?.let { scaleToThumbnail(it) }
                } finally {
                    sparse.delete()
                }
            } finally {
                source.close()
            }
        }.getOrNull()
        if (frame == null) {
            failedFrameAt[entity.id] = System.currentTimeMillis()
        } else {
            failedFrameAt.remove(entity.id)
        }
        return frame
    }

    private suspend fun writeRange(
        source: PartedMediaByteSource,
        file: RandomAccessFile,
        start: Long,
        length: Long
    ) {
        var written = 0L
        file.seek(start)
        while (written < length) {
            val want = minOf(FRAME_CHUNK_BYTES, length - written).toInt()
            val chunk = source.read(start + written, want)
            if (chunk.isEmpty()) break
            file.write(chunk)
            written += chunk.size
        }
    }

    private suspend fun save(fileId: String, jpegBytes: ByteArray): ByteArray {
        val encrypt = settingsRepository.preferences.first().encryptThumbnails
        val stored = if (encrypt) {
            streamCrypto.encryptBytes(thumbnailKey(), jpegBytes)
        } else jpegBytes

        val dir = File(storagePaths.cacheDir, "thumbnails").apply { mkdirs() }
        val target = File(dir, "$fileId.thumb")
        runCatching { target.writeBytes(stored) }.onFailure { return jpegBytes }

        val now = System.currentTimeMillis()
        thumbnailDao.upsert(
            ThumbnailEntity(
                fileId = fileId,
                path = target.absolutePath,
                encrypted = encrypt,
                width = MAX_DIMENSION,
                height = MAX_DIMENSION,
                sizeBytes = stored.size.toLong(),
                generatedAt = now,
                lastAccessAt = now
            )
        )
        return jpegBytes
    }

    private suspend fun linkThumbnail(file: File): BufferedImage? {
        if (file.length() > LINK_NOTE_LIMIT) return null
        if (!settingsRepository.preferences.first().linkPreviews) return null
        val url = Urls.sole(file.readText()) ?: return null
        val imagePath = telegramClient
            .linkPreview(Urls.normalize(url), withImage = true)
            ?.imagePath
            ?: return null
        return File(imagePath).takeIf { it.exists() }?.let(::decodeImageThumbnail)
    }

    private fun decodeApkIcon(file: File): BufferedImage? {
        val bytes = ApkIconExtractor.extractIconBytes(file) ?: return null
        return runCatching { ImageIO.read(ByteArrayInputStream(bytes)) }.getOrNull()
    }

    /**
     * A24: decode subsampled. ImageIO.read materialised the whole
     * photo (a 8000x6000 shot is ~192 MB of bitmap) only to shrink
     * it to 512px; the reader now skips pixels during decode so the
     * full bitmap never exists.
     */
    private fun decodeImageThumbnail(file: File): BufferedImage? = runCatching {
        ImageIO.createImageInputStream(file)?.use { input ->
            val readers = ImageIO.getImageReaders(input)
            if (!readers.hasNext()) return@runCatching null
            val reader = readers.next()
            try {
                reader.input = input
                val width = reader.getWidth(0)
                val height = reader.getHeight(0)
                val factor = maxOf(
                    1,
                    minOf(width, height) / MAX_DIMENSION
                )
                val param = reader.defaultReadParam.apply {
                    if (factor > 1) setSourceSubsampling(factor, factor, 0, 0)
                }
                val decoded = reader.read(0, param) ?: return@runCatching null
                scaleToThumbnail(decoded)
            } finally {
                reader.dispose()
            }
        }
    }.getOrNull()

    private fun scaleToThumbnail(original: BufferedImage): BufferedImage {
        if (original.width <= MAX_DIMENSION && original.height <= MAX_DIMENSION) {
            return original
        }
        val scale = minOf(
            MAX_DIMENSION.toDouble() / original.width,
            MAX_DIMENSION.toDouble() / original.height
        )
        val targetW = (original.width * scale).toInt().coerceAtLeast(1)
        val targetH = (original.height * scale).toInt().coerceAtLeast(1)
        val scaled = original.getScaledInstance(targetW, targetH, IMAGE_SCALE_MODE)
        return BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB).also { copy ->
            val graphics = copy.createGraphics()
            graphics.drawImage(scaled, 0, 0, Color.WHITE, null)
            graphics.dispose()
        }
    }

    private fun toJpeg(image: BufferedImage): ByteArray {
        val rgb = if (image.type == BufferedImage.TYPE_INT_RGB) {
            image
        } else {
            BufferedImage(image.width, image.height, BufferedImage.TYPE_INT_RGB).also { copy ->
                val graphics = copy.createGraphics()
                graphics.drawImage(image, 0, 0, Color.WHITE, null)
                graphics.dispose()
            }
        }
        return ByteArrayOutputStream().use { output ->
            ImageIO.write(rgb, "jpg", output)
            output.toByteArray()
        }
    }

    private suspend fun fetchIconBytes(entity: FileEntity, iconFileId: String): ByteArray? {
        var readyPath: String? = null
        val rawRemoteFileId = iconFileId.substringBefore(":")
        runCatching {
            telegramClient.downloadDocumentWithPriority(
                rawRemoteFileId,
                com.drdisagree.teledrive.core.telegram.TelegramClient.PRIORITY_BACKGROUND
            ).collect { event ->
                if (event is TelegramDownloadEvent.Completed) {
                    readyPath = event.localPath
                }
            }
        }
        val path = readyPath ?: return null
        val rawBytes = runCatching { File(path).readBytes() }.getOrNull() ?: return null
        return if (entity.isEncrypted) {
            val key = wrappedKeyRepository.get(CryptoKeys.CONTENT) ?: return null
            runCatching { streamCrypto.decryptBytes(key, rawBytes) }.getOrNull()
        } else {
            rawBytes
        }
    }

    private suspend fun fetchRemoteThumbnail(entity: FileEntity): ByteArray? {
        val chatId = entity.chatId ?: return null
        val messageId = entity.messageId ?: return null
        if (MimeTypes.isText(entity.mimeType) &&
            !settingsRepository.preferences.first().linkPreviews
        ) return null
        return runCatching { telegramClient.fetchThumbnail(chatId, messageId) }.getOrNull()
    }

    private fun thumbnailKey(): ByteArray =
        wrappedKeyRepository.getOrCreate(CryptoKeys.THUMBNAIL)

    private companion object {
        const val LINK_NOTE_LIMIT = 8L * 1024
        const val TOUCH_INTERVAL_MS = 60L * 60 * 1000
        const val MAX_DIMENSION = 512
        const val IMAGE_SCALE_MODE = Image.SCALE_SMOOTH
        const val FRAME_HEAD_BYTES = 6L * 1024 * 1024
        const val FRAME_TAIL_BYTES = 2L * 1024 * 1024
        const val FRAME_CHUNK_BYTES = 1024L * 1024
        const val FRAME_RETRY_COOLDOWN_MS = 10L * 60 * 1000
        const val REMOTE_IMAGE_LIMIT_BYTES = 20L * 1024 * 1024
    }
}
