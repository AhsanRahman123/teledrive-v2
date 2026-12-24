package com.drdisagree.teledrive.core.transfer

import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.crypto.KeyUnavailableException
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.DiscardingOutputStream
import com.drdisagree.teledrive.core.files.DownloadWriter
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.HashAccumulator
import com.drdisagree.teledrive.core.files.Hashing
import com.drdisagree.teledrive.core.files.LocalCopyDeleter
import com.drdisagree.teledrive.core.files.PartialDownload
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramDownloadEvent
import com.drdisagree.teledrive.core.telegram.TelegramException
import com.drdisagree.teledrive.core.telegram.TelegramLimits
import com.drdisagree.teledrive.core.telegram.TelegramUploadEvent
import com.drdisagree.teledrive.data.local.dao.BackupDao
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.FilePartDao
import com.drdisagree.teledrive.data.local.dao.TransferDao
import com.drdisagree.teledrive.data.local.entity.BackupRecordEntity
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.data.remote.telegram.ManifestCodec
import com.drdisagree.teledrive.data.remote.telegram.RemoteFileManifest
import com.drdisagree.teledrive.data.repository.FileBase
import com.drdisagree.teledrive.data.repository.FolderPathResolver
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.TransferStage
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds

/**
 * Pause and cancel are cooperative: the row is checked on each progress event and TDLib is stopped
 * by aborting collection.
 */
class TransferExecutor(
    private val messages: TransferErrorMessages,
    private val storagePaths: AppStoragePaths,
    private val telegramClient: TelegramClient,
    private val transferDao: TransferDao,
    private val fileDao: FileDao,
    private val backupDao: BackupDao,
    private val manifestCodec: ManifestCodec,
    private val folderPathResolver: FolderPathResolver,
    private val thumbnailStore: ThumbnailStore,
    private val streamCrypto: StreamCrypto,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val downloadWriter: DownloadWriter,
    private val fileImporter: FileImporter,
    private val settingsRepository: SettingsRepository,
    private val filePartDao: FilePartDao,
    private val partUploader: PartUploader,
    private val partDownloader: PartDownloader,
    private val apkIconUploader: ApkIconUploader,
    private val localCopyDeleter: LocalCopyDeleter
) : TransferRunner {

    // Test seam only; not constructor params (Koin singleOf would try
    // to resolve Long from the graph and fail instantiation).
    internal var diskWaitMs: Long = DiskSpaceGuard.WAIT_MS
    internal var diskPollMs: Long = DiskSpaceGuard.POLL_MS

    /**
     * A dead connection stops emitting without an error, which would leave the row RUNNING forever.
     */
    private fun <T> Flow<T>.failWhenIdle(message: String): Flow<T> = channelFlow {
        // Rendezvous, not buffered: the producer must not run ahead
        // of the collector. With a buffer, a part upload raced past
        // the collector's pause/cancel check, threw its own error
        // (source-changed validation) and masked the user's cancel,
        // so already-sent parts were never dropped (2.1.2 CI).
        val relay = Channel<T>()
        launch {
            try {
                collect { relay.send(it) }
                relay.close()
            } catch (e: Throwable) {
                relay.close(e)
            }
        }
        while (true) {
            val received =
                withTimeoutOrNull(STALL_TIMEOUT_MS.milliseconds) { relay.receiveCatching() }
                    ?: throw TelegramException(STALL_CODE, message)
            received.exceptionOrNull()?.let { throw it }
            if (received.isClosed) break
            send(received.getOrThrow())
        }
    }

    override suspend fun execute(transfer: TransferEntity): TransferOutcome = try {
        when (transfer.type) {
            TransferType.UPLOAD, TransferType.BACKUP -> executeUpload(transfer)
            TransferType.DOWNLOAD, TransferType.RESTORE -> executeDownload(transfer)
        }
    } catch (_: KeyUnavailableException) {
        TransferOutcome.Failed(messages.keyMissing)
    } catch (control: TransferControlException) {
        // Pause/cancel that landed during Preparing, before any
        // flow was being collected: the user's word, reported
        // as itself, never as a failure.
        if (control.paused) TransferOutcome.Paused
        else TransferOutcome.Canceled
    }

    private suspend fun executeUpload(transfer: TransferEntity): TransferOutcome =
        try {
            executeUploadInner(transfer)
        } catch (control: TransferControlException) {
            // Cancel/pause during Preparing (the checkControl calls
            // before the upload flow starts) must clean up exactly
            // like a cancel inside the flow: a first upload's
            // already-sent parts are dropped, a file already in the
            // channel keeps its parts, pause keeps everything for
            // resume. Without this the early check left sent parts
            // orphaned in the channel.
            val fileId = transfer.fileId
            if (fileId != null) {
                fileDao.setBackupStateIfLocalOnly(
                    fileId,
                    if (control.paused) BackupState.QUEUED else BackupState.NONE
                )
                if (!control.paused && fileDao.byId(fileId)?.messageId == null) {
                    partUploader.discardParts(fileId)
                }
            }
            if (control.paused) TransferOutcome.Paused else TransferOutcome.Canceled
        }

    private suspend fun executeUploadInner(transfer: TransferEntity): TransferOutcome {
        val fileId = transfer.fileId
            ?: return TransferOutcome.Failed(messages.noFileReference)
        val entity = fileDao.byId(fileId)
            ?: return TransferOutcome.Failed(messages.fileRecordMissing)
        // Committing reconcile (Q5): a previous run was killed
        // after Telegram confirmed the post but before the local
        // commit landed. The marker (stage + message id) was
        // persisted first thing on confirmation, so adopt that
        // post instead of resending and double-posting. Split
        // uploads resume through their recorded parts instead.
        if (transfer.stage == TransferStage.COMMITTING &&
            transfer.messageId != null &&
            filePartDao.countOf(entity.id) == 0
        ) {
            reconcileCommit(transfer, entity)?.let { return it }
            // Marker cleared (post gone): fall through and upload.
        }
        // Every stage is named live (D33): checking (limits/hash),
        // thumbnail, sealing, waiting for Telegram, then bytes.
        // One "Preparing" bucket hid which step held the file for
        // a minute at 0 B (D04).
        transferDao.setStage(
            transfer.id, TransferStage.CHECKING, System.currentTimeMillis()
        )
        val localPath = entity.localPath
            ?: return TransferOutcome.Failed(messages.noLocalCopy)
        val sourceFile = File(localPath)
        if (!sourceFile.exists()) return TransferOutcome.Failed(messages.localFileGone)

        val prefs = settingsRepository.preferences.first()
        val chatId = transfer.chatId
            ?: entity.chatId
            ?: telegramClient.ensureStorageChat(prefs.storageChatId).also { resolved ->
                if (resolved != prefs.storageChatId) {
                    settingsRepository.update { it.copy(storageChatId = resolved) }
                }
            }

        val encrypt = prefs.encryptFiles && prefs.keyBackupCreated
        val uploadSize = sourceFile.length()
        val sizeChanged = entity.sizeBytes != uploadSize
        // One limits round-trip, reused below (it ran twice).
        val splits = splitsIntoParts(entity, sourceFile, encrypt)
        checkControl(transfer.id)
        // A big single-file upload must start moving, not sit on
        // "Preparing · 0 B" while the whole file is hashed first
        // (2.1.5: 679 MB, no bytes, no speed, taskbar idle). The
        // old rule hashed up front whenever the file did NOT
        // split, at any size. Hash up front only when it is
        // cheap; the manifest hash is optional and dedupe
        // already ran at import.
        val hashUpFront = shouldHashUpFront(uploadSize, splits)
        val contentHash = when {
            !hashUpFront -> if (sizeChanged) null else entity.contentHash
            sizeChanged -> Hashing.sha256(sourceFile)
            else -> entity.contentHash ?: Hashing.sha256(sourceFile)
        }
        checkControl(transfer.id)
        if (sizeChanged || (contentHash != null && contentHash != entity.contentHash)) {
            fileDao.upsert(entity.copy(sizeBytes = uploadSize, contentHash = contentHash))
        }
        val supersededMessageId = entity.messageId
            ?.takeIf { entity.chatId == chatId && filePartDao.countOf(entity.id) == 0 }

        // Thumbnail/icon work is decoration, never the upload's
        // critical path (D04): a cache miss queues behind tile
        // generation and serialised video frame grabs, which held
        // both claimed uploads at "Preparing · 0 B" for over a
        // minute. Named, bounded, and skipped past the budget —
        // the tile is generated later and Telegram makes its own
        // preview meanwhile. Pause/cancel answer inside the wait,
        // not after it. Encrypted non-APK uploads need no preview
        // at all, so they do not even ask.
        transferDao.setStage(
            transfer.id, TransferStage.THUMBNAIL, System.currentTimeMillis()
        )
        val isApk = com.drdisagree.teledrive.core.files.MimeTypes
            .isApk(entity.mimeType, entity.name)
        val thumbnailWork = if (encrypt && !isApk) {
            null
        } else {
            awaitWithControl(transfer.id, THUMBNAIL_BUDGET_MS) {
                // Decoration failing must never fail the upload:
                // side features work separately or not at all.
                try {
                    val raw = thumbnailStore.uploadThumbnailFile(entity.id)?.absolutePath
                    val icon = apkIconUploader.uploadIconIfApk(entity, chatId, encrypt)
                    raw to icon
                } catch (control: TransferControlException) {
                    throw control
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null to null
                }
            }
        }
        val rawIconPath = thumbnailWork?.first
        val iconFileId = thumbnailWork?.second
        val previewPath = if (encrypt) null else rawIconPath

        val manifest = RemoteFileManifest(
            fileId = entity.id,
            name = entity.name,
            folderPath = folderPathResolver.pathOf(entity.folderId),
            folderId = entity.folderId,
            mimeType = entity.mimeType,
            sizeBytes = uploadSize,
            contentHash = contentHash,
            hidden = entity.isHidden,
            archived = entity.isArchived,
            encrypted = encrypt,
            createdAt = entity.createdAt,
            modifiedAt = entity.modifiedAt,
            width = entity.width,
            height = entity.height,
            durationMs = entity.durationMs,
            iconFileId = iconFileId
        )
        val caption = manifestCodec.encode(manifest, encrypt)

        fileDao.setBackupState(entity.id, BackupState.UPLOADING)

        if (splits) {
            return uploadInParts(
                transfer = transfer,
                entity = entity,
                sourceFile = sourceFile,
                localPath = localPath,
                chatId = chatId,
                manifest = manifest,
                encrypt = encrypt,
                contentHash = contentHash,
                supersededMessageId = supersededMessageId,
                previewPath = previewPath
            )
        }

        if (encrypt) {
            // vc254 disk guard: the sealed staging copy is growth on a
            // nearly-full disk; wait bounded, then fail with retry so
            // the queue row survives instead of dying mid-seal.
            val sealNeeded = streamCrypto.storedSize(uploadSize)
            val hasRoom = DiskSpaceGuard.awaitRoom(
                directory = stagingDir(),
                neededBytes = sealNeeded,
                waitMs = diskWaitMs,
                pollMs = diskPollMs,
                onWaiting = {
                    transferDao.setStage(
                        transfer.id,
                        TransferStage.WAITING_DISK,
                        System.currentTimeMillis()
                    )
                },
                checkControl = { checkControl(transfer.id) }
            )
            if (!hasRoom) {
                fileDao.setBackupStateIfLocalOnly(entity.id, BackupState.QUEUED)
                return TransferOutcome.Failed(
                    messages.cacheFull(sealNeeded),
                    retryAfterSeconds = DiskSpaceGuard.RETRY_AFTER_SECONDS
                )
            }
        }
        var stagingFile: File? = null
        val (uploadPath, uploadName) = if (encrypt) {
            // Name the stage truthfully while the sealed copy is
            // written; the first progress event clears it.
            transferDao.setStage(
                transfer.id, TransferStage.SEALING, System.currentTimeMillis()
            )
            val staging = File(stagingDir(), "${entity.id}.tde")
            val key = wrappedKeyRepository.getOrCreate(CryptoKeys.CONTENT)
            sourceFile.inputStream().use { input ->
                staging.outputStream().buffered().use { output ->
                    streamCrypto.encryptStream(key, input, output)
                }
            }
            stagingFile = staging
            staging.absolutePath to "${entity.id}.tde"
        } else {
            sourceFile.absolutePath to entity.name
        }

        // Cancel/pause during Preparing (hashing, staging, icon)
        // must stop here: the control watcher only runs once the
        // upload flow is being collected, so without this the
        // upload started anyway after a cancel.
        checkControl(transfer.id)
        // Pacer/flood wait and TDLib's own start happen before the
        // first progress event; name them instead of leaving the
        // row on the previous stage at 0 B. First progress clears
        // the stage (updateProgress), which is "sending bytes".
        transferDao.setStage(
            transfer.id, TransferStage.WAITING_TELEGRAM, System.currentTimeMillis()
        )
        val startedAt = System.currentTimeMillis()
        val ticker = ProgressTicker().apply { start(0, startedAt) }
        val writeGate = ProgressWriteGate()

        return try {
            var outcome: TransferOutcome =
                TransferOutcome.Failed(messages.uploadEnded)
            telegramClient.uploadDocument(
                chatId = chatId,
                localPath = uploadPath,
                fileName = uploadName,
                mimeType = if (encrypt) "application/octet-stream" else entity.mimeType,
                caption = caption,
                thumbnailPath = previewPath
            ).failWhenIdle(messages.uploadStalled).collectWithControl(transfer.id) { event ->
                currentCoroutineContext().ensureActive()
                when (event) {
                    is TelegramUploadEvent.Started -> Unit
                    is TelegramUploadEvent.Progress -> {
                        val now = System.currentTimeMillis()
                        val speed = ticker.tick(event.transferredBytes, now)
                            ?: ticker.currentSpeed
                        // Throttled: a write per TDLib event was a
                        // database-invalidation storm that flickered
                        // the whole shell during uploads (2.1.6).
                        // Pause/cancel ride the control watcher.
                        if (writeGate.shouldWrite(now)) {
                            transferDao.updateProgress(
                                transfer.id, event.transferredBytes, speed, now
                            )
                        }
                    }

                    is TelegramUploadEvent.Completed -> {
                        // A cancel that landed as the upload finished
                        // wins: never map a cancelled upload into the
                        // folder. The remote copy is removed instead.
                        try {
                            checkControl(transfer.id)
                        } catch (control: TransferControlException) {
                            runCatching {
                                telegramClient.deleteMessages(
                                    event.document.chatId,
                                    listOf(event.document.messageId)
                                )
                            }
                            throw control
                        }
                        val document = event.document
                        // Commit marker FIRST (Q5): if the process
                        // dies before the mapping below lands,
                        // recovery reconciles this message id
                        // instead of posting the file twice.
                        transferDao.setCommitting(
                            transfer.id, document.chatId,
                            document.messageId, document.remoteFileId,
                            System.currentTimeMillis()
                        )
                        fileDao.setRemoteMappingLogged(
                            id = entity.id,
                            chatId = document.chatId,
                            messageId = document.messageId,
                            remoteFileId = document.remoteFileId,
                            remoteUniqueId = document.uniqueFileId,
                            state = BackupState.BACKED_UP,
                            iconFileId = iconFileId
                        )
                        fileDao.setRemoteBase(entity.id, FileBase.of(manifest).toText())
                        if (transfer.type == TransferType.BACKUP) {
                            backupDao.upsertRecord(
                                BackupRecordEntity(
                                    id = UUID.randomUUID().toString(),
                                    sourcePath = localPath,
                                    fileId = entity.id,
                                    sizeBytes = uploadSize,
                                    modifiedAt = sourceFile.lastModified(),
                                    contentHash = contentHash,
                                    backedUpAt = System.currentTimeMillis(),
                                    chatId = document.chatId
                                )
                            )
                        }
                        supersededMessageId
                            ?.takeIf { it != document.messageId }
                            ?.let { stale ->
                                runCatching {
                                    telegramClient.deleteMessages(chatId, listOf(stale))
                                }
                            }
                        releaseLocalCopy(transfer.type, entity, localPath, contentHash)
                        // Keep the local path on the transfer row so
                        // Transfers can offer Show in folder / Open
                        // (field test problem 22: it was never set,
                        // so those menu items never appeared).
                        if (File(localPath).exists()) {
                            transferDao.setLocalPath(transfer.id, localPath)
                        }
                        transferDao.setCompleted(transfer.id, System.currentTimeMillis())
                        outcome = TransferOutcome.Completed
                    }
                }
            }
            outcome
        } catch (e: TransferControlException) {
            fileDao.setBackupStateIfLocalOnly(
                entity.id,
                if (e.paused) BackupState.QUEUED else BackupState.NONE
            )
            if (e.paused) TransferOutcome.Paused else TransferOutcome.Canceled
        } catch (e: TelegramException) {
            fileDao.setBackupStateIfLocalOnly(entity.id, BackupState.FAILED)
            TransferOutcome.Failed(e.message, e.retryAfterSeconds)
        } finally {
            stagingFile?.delete()
        }
    }

    /**
     * Adopt a post Telegram already holds (see COMMITTING above).
     * Returns the settled outcome, or null when the post is gone
     * and the marker was cleared so the upload should run again.
     * A network error never falls through to a blind resend: it
     * waits (retry_after when given) and reconciles again.
     */
    private suspend fun reconcileCommit(
        transfer: TransferEntity,
        entity: FileEntity
    ): TransferOutcome? {
        val chatId = transfer.chatId ?: entity.chatId
            ?: return TransferOutcome.Failed(messages.noFileReference)
        val messageId = transfer.messageId
            ?: return TransferOutcome.Failed(messages.noFileReference)
        val document = try {
            telegramClient.getDocument(chatId, messageId)
        } catch (e: TelegramException) {
            return TransferOutcome.Failed(e.message, e.retryAfterSeconds)
        }
        if (document == null) {
            transferDao.clearCommitMarker(
                transfer.id, System.currentTimeMillis()
            )
            return null
        }
        val manifest = manifestCodec.decode(document.caption)
        if (manifest == null || manifest.fileId != entity.id) {
            // Not this file's post: never adopt it, never resend
            // over it. Fail with the reason on the row.
            return TransferOutcome.Failed(messages.uploadEnded)
        }
        checkControl(transfer.id)
        fileDao.setRemoteMappingLogged(
            id = entity.id,
            chatId = document.chatId,
            messageId = document.messageId,
            remoteFileId = document.remoteFileId,
            remoteUniqueId = document.uniqueFileId,
            state = BackupState.BACKED_UP,
            iconFileId = manifest.iconFileId
        )
        fileDao.setRemoteBase(entity.id, FileBase.of(manifest).toText())
        if (transfer.type == TransferType.BACKUP &&
            entity.localPath != null
        ) {
            backupDao.upsertRecord(
                BackupRecordEntity(
                    id = UUID.randomUUID().toString(),
                    sourcePath = entity.localPath,
                    fileId = entity.id,
                    sizeBytes = manifest.sizeBytes,
                    modifiedAt = entity.modifiedAt,
                    contentHash = manifest.contentHash,
                    backedUpAt = System.currentTimeMillis(),
                    chatId = document.chatId
                )
            )
        }
        entity.localPath?.let { localPath ->
            releaseLocalCopy(
                transfer.type, entity, localPath, manifest.contentHash
            )
            if (File(localPath).exists()) {
                transferDao.setLocalPath(transfer.id, localPath)
            }
        }
        transferDao.setCompleted(transfer.id, System.currentTimeMillis())
        return TransferOutcome.Completed
    }

    /**
     * A file already split stays split; the limit is checked against the sealed size, which grows
     * by a frame header per megabyte.
     */
    private suspend fun splitsIntoParts(
        entity: FileEntity,
        source: File,
        encrypt: Boolean
    ): Boolean {
        if (filePartDao.countOf(entity.id) > 0) return true
        val limit = runCatching { telegramClient.getLimits() }
            .getOrDefault(TelegramLimits.REGULAR)
            .maxFileBytes
        val plainSize = source.length()
        val uploadSize = if (encrypt) streamCrypto.storedSize(plainSize) else plainSize
        return FileParts.splits(uploadSize, limit)
    }

    private suspend fun uploadInParts(
        transfer: TransferEntity,
        entity: FileEntity,
        sourceFile: File,
        localPath: String,
        chatId: Long,
        manifest: RemoteFileManifest,
        encrypt: Boolean,
        contentHash: String?,
        supersededMessageId: Long?,
        previewPath: String?
    ): TransferOutcome {
        transferDao.setStage(
            transfer.id, TransferStage.WAITING_TELEGRAM, System.currentTimeMillis()
        )
        val ticker = ProgressTicker().apply { start(0, System.currentTimeMillis()) }
        val writeGate = ProgressWriteGate()
        var outcome: TransferOutcome =
            TransferOutcome.Failed(messages.uploadEnded)

        return try {
            partUploader.upload(entity, sourceFile, chatId, manifest, encrypt, previewPath)
                // Part uploads had NO idle guard: a dead connection
                // wedged the row RUNNING forever (440 MB stall, B2).
                .failWhenIdle(messages.uploadStalled)
                .collectWithControl(transfer.id) { event ->
                    currentCoroutineContext().ensureActive()
                    when (event) {
                        is PartUploadEvent.Progress -> {
                            val now = System.currentTimeMillis()
                            val speed = ticker.tick(event.transferredBytes, now)
                                ?: ticker.currentSpeed
                            // Throttled writes (see ProgressWriteGate):
                            // a write per event flickered the shell.
                            if (writeGate.shouldWrite(now)) {
                                transferDao.updateProgress(
                                    transfer.id, event.transferredBytes, speed, now
                                )
                            }
                        }

                        is PartUploadEvent.WaitingDisk -> {
                            transferDao.setStage(
                                transfer.id,
                                TransferStage.WAITING_DISK,
                                System.currentTimeMillis()
                            )
                            checkControl(transfer.id)
                        }

                        is PartUploadEvent.Sealing -> {
                            transferDao.setStage(
                                transfer.id,
                                TransferStage.SEALING,
                                System.currentTimeMillis()
                            )
                            checkControl(transfer.id)
                        }

                        is PartUploadEvent.PartDone -> {
                            // Between parts the next send's pacer
                            // wait is Telegram's again, named —
                            // not a stale-speed blank.
                            transferDao.setStage(
                                transfer.id,
                                TransferStage.WAITING_TELEGRAM,
                                System.currentTimeMillis()
                            )
                            checkControl(transfer.id)
                        }

                        is PartUploadEvent.Completed -> {
                            // Cancel at the finish line wins over
                            // mapping the parts into the folder;
                            // the catch below discards them.
                            checkControl(transfer.id)
                            val first = event.parts.firstOrNull()
                                ?: error("Upload finished with no parts")
                            // Commit marker first, as single-file:
                            // recovery resumes recorded parts and
                            // never re-posts them (Q5).
                            transferDao.setCommitting(
                                transfer.id, first.chatId ?: chatId,
                                first.messageId, first.remoteFileId,
                                System.currentTimeMillis()
                            )
                            val finalHash = event.contentHash ?: contentHash
                            if (finalHash != null || first.plainHash != null) {
                                // Heal the first part's durable caption: it was
                                // written before the whole-file hash and the
                                // first part's hash were both known, so re-read
                                // it and rewrite whichever of the two it lacks.
                                // Each value comes from whichever leg has it —
                                // the completed upload, or the caption already
                                // on Telegram (Gate G10: verify by independent
                                // legs, then heal the missing leg permanently).
                                val firstChatId = first.chatId ?: chatId
                                val firstMessageId = first.messageId
                                    ?: error("First part has no Telegram message")
                                val remoteCaption = telegramClient.getDocument(firstChatId, firstMessageId)
                                    ?.let { manifestCodec.decode(it.caption) } ?: manifest
                                val durableCaption = remoteCaption.copy(
                                    version = RemoteFileManifest.PART_VERSION,
                                    partCount = event.parts.size,
                                    partIndex = first.partIndex,
                                    partOffset = first.plainOffset,
                                    partSize = first.plainSize,
                                    contentHash = finalHash ?: remoteCaption.contentHash,
                                    partHash = first.plainHash ?: remoteCaption.partHash
                                )
                                if (durableCaption.contentHash != remoteCaption.contentHash ||
                                    durableCaption.partHash != remoteCaption.partHash
                                ) {
                                    telegramClient.editCaption(
                                        firstChatId,
                                        firstMessageId,
                                        manifestCodec.encode(durableCaption, encrypt)
                                    )
                                }
                            }
                            if (finalHash != null && finalHash != entity.contentHash) {
                                fileDao.setContentHash(entity.id, finalHash)
                            }
                            fileDao.setPartCount(entity.id, event.parts.size)
                            fileDao.setRemoteMappingLogged(
                                id = entity.id,
                                chatId = first.chatId,
                                messageId = first.messageId,
                                remoteFileId = first.remoteFileId,
                                remoteUniqueId = first.remoteUniqueId,
                                state = BackupState.BACKED_UP,
                                iconFileId = manifest.iconFileId
                            )
                            fileDao.setRemoteBase(entity.id, FileBase.of(manifest).toText())
                            if (transfer.type == TransferType.BACKUP) {
                                backupDao.upsertRecord(
                                    BackupRecordEntity(
                                        id = UUID.randomUUID().toString(),
                                        sourcePath = localPath,
                                        fileId = entity.id,
                                        sizeBytes = manifest.sizeBytes,
                                        modifiedAt = sourceFile.lastModified(),
                                        contentHash = finalHash,
                                        backedUpAt = System.currentTimeMillis(),
                                        chatId = first.chatId
                                    )
                                )
                            }
                            supersededMessageId?.let { stale ->
                                runCatching {
                                    telegramClient.deleteMessages(chatId, listOf(stale))
                                }
                            }
                            releaseLocalCopy(transfer.type, entity, localPath, finalHash)
                            if (File(localPath).exists()) {
                                transferDao.setLocalPath(transfer.id, localPath)
                            }
                            transferDao.setCompleted(transfer.id, System.currentTimeMillis())
                            outcome = TransferOutcome.Completed
                        }
                    }
                }
            outcome
        } catch (e: DiskSpaceException) {
            fileDao.setBackupStateIfLocalOnly(entity.id, BackupState.QUEUED)
            TransferOutcome.Failed(
                messages.cacheFull(e.neededBytes),
                retryAfterSeconds = DiskSpaceGuard.RETRY_AFTER_SECONDS
            )
        } catch (e: PartSourceChangedException) {
            fileDao.setBackupStateIfLocalOnly(entity.id, BackupState.FAILED)
            TransferOutcome.Failed(messages.verifyFailed)
        } catch (e: TransferControlException) {
            fileDao.setBackupStateIfLocalOnly(
                entity.id,
                if (e.paused) BackupState.QUEUED else BackupState.NONE
            )
            if (!e.paused && fileDao.byId(entity.id)?.messageId == null) {
                partUploader.discardParts(entity.id)
            }
            if (e.paused) TransferOutcome.Paused else TransferOutcome.Canceled
        } catch (e: TelegramException) {
            fileDao.setBackupStateIfLocalOnly(entity.id, BackupState.FAILED)
            TransferOutcome.Failed(e.message, e.retryAfterSeconds)
        }
    }

    private suspend fun executeDownload(transfer: TransferEntity): TransferOutcome {
        // Same honesty as upload: until the first byte lands the
        // wait is Telegram's, named as such.
        transferDao.setStage(
            transfer.id, TransferStage.WAITING_TELEGRAM, System.currentTimeMillis()
        )
        val fileId = transfer.fileId
            ?: return TransferOutcome.Failed(messages.noFileReference)
        val entity = fileDao.byId(fileId)
            ?: return TransferOutcome.Failed(messages.fileRecordMissing)

        if (filePartDao.countOf(entity.id) > 1) return downloadInParts(transfer, entity)

        val remoteFileId = entity.remoteFileId
            ?: return TransferOutcome.Failed(messages.noRemoteCopy)

        val startedAt = System.currentTimeMillis()
        val ticker = ProgressTicker().apply { start(0, startedAt) }
        val writeGate = ProgressWriteGate()

        return try {
            var outcome: TransferOutcome =
                TransferOutcome.Failed(messages.downloadEnded)
            telegramClient.downloadDocument(remoteFileId)
                .failWhenIdle(messages.downloadStalled)
                .collectWithControl(transfer.id) { event ->
                    currentCoroutineContext().ensureActive()
                    when (event) {
                        is TelegramDownloadEvent.Progress -> {
                            val now = System.currentTimeMillis()
                            val speed = ticker.tick(event.transferredBytes, now)
                                ?: ticker.currentSpeed
                            // Throttled writes (see ProgressWriteGate):
                            // a write per event flickered the shell.
                            if (writeGate.shouldWrite(now)) {
                                transferDao.updateProgress(
                                    transfer.id, event.transferredBytes, speed, now
                                )
                            }
                        }

                        is TelegramDownloadEvent.Completed -> {
                            outcome = finalizeDownload(transfer, entity.id, event.localPath)
                            if (outcome == TransferOutcome.Completed) {
                                runCatching { telegramClient.deleteLocalCopy(remoteFileId) }
                            }
                        }
                    }
                }
            outcome
        } catch (e: TransferControlException) {
            if (e.paused) TransferOutcome.Paused else TransferOutcome.Canceled
        } catch (e: TelegramException) {
            TransferOutcome.Failed(e.message, e.retryAfterSeconds)
        }
    }

    private suspend fun downloadInParts(
        transfer: TransferEntity,
        entity: FileEntity
    ): TransferOutcome {
        val folderPath = folderPathResolver.pathOf(entity.folderId)
        val target = downloadWriter.openPartial(
            fileName = entity.name,
            mimeType = entity.mimeType,
            folderPath = folderPath,
            token = transfer.localPath
        ) ?: return TransferOutcome.Failed(messages.saveFailed)
        transferDao.setLocalPath(transfer.id, target.token)

        // vc254 disk guard: bounded wait for destination/cache space,
        // then fail with retry — never a silent hard-fail losing the
        // queue, never filling the disk mid-download.
        val needed = entity.sizeBytes - target.length()
        val destinationRoom = DiskSpaceGuard.awaitRoom(
            directory = storagePaths.filesDir,
            neededBytes = needed,
            marginBytes = SPACE_MARGIN_BYTES,
            freeBytes = { downloadWriter.freeBytes(folderPath) ?: -1L },
            waitMs = diskWaitMs,
            pollMs = diskPollMs,
            onWaiting = {
                transferDao.setStage(
                    transfer.id,
                    TransferStage.WAITING_DISK,
                    System.currentTimeMillis()
                )
            },
            checkControl = { checkControl(transfer.id) }
        )
        if (!destinationRoom) {
            return TransferOutcome.Failed(
                messages.destinationFull(needed),
                retryAfterSeconds = DiskSpaceGuard.RETRY_AFTER_SECONDS
            )
        }
        val cacheRoom = DiskSpaceGuard.awaitRoom(
            directory = storagePaths.filesDir,
            neededBytes = FileParts.PART_SIZE,
            marginBytes = SPACE_MARGIN_BYTES,
            waitMs = diskWaitMs,
            pollMs = diskPollMs,
            onWaiting = {
                transferDao.setStage(
                    transfer.id,
                    TransferStage.WAITING_DISK,
                    System.currentTimeMillis()
                )
            },
            checkControl = { checkControl(transfer.id) }
        )
        if (!cacheRoom) {
            return TransferOutcome.Failed(
                messages.cacheFull(FileParts.PART_SIZE + SPACE_MARGIN_BYTES),
                retryAfterSeconds = DiskSpaceGuard.RETRY_AFTER_SECONDS
            )
        }

        val ticker = ProgressTicker().apply { start(0, System.currentTimeMillis()) }
        val writeGate = ProgressWriteGate()
        var outcome: TransferOutcome =
            TransferOutcome.Failed(messages.downloadEnded)

        return try {
            partDownloader.download(entity.id, entity.isEncrypted, target)
                .failWhenIdle(messages.downloadStalled)
                .collectWithControl(transfer.id) { event ->
                    currentCoroutineContext().ensureActive()
                    when (event) {
                        is PartDownloadEvent.Progress -> {
                            val now = System.currentTimeMillis()
                            val speed = ticker.tick(event.transferredBytes, now)
                                ?: ticker.currentSpeed
                            // Throttled writes (see ProgressWriteGate):
                            // a write per event flickered the shell.
                            if (writeGate.shouldWrite(now)) {
                                transferDao.updateProgress(
                                    transfer.id, event.transferredBytes, speed, now
                                )
                            }
                        }

                        is PartDownloadEvent.Joining -> {
                            transferDao.setStage(
                                transfer.id,
                                TransferStage.JOINING,
                                System.currentTimeMillis()
                            )
                            checkControl(transfer.id)
                        }

                        is PartDownloadEvent.Completed -> {
                            outcome = finishParts(transfer, entity, target)
                        }
                    }
                }
            outcome
        } catch (e: TransferControlException) {
            if (!e.paused) {
                target.discard()
                transferDao.setLocalPath(transfer.id, null)
            }
            if (e.paused) TransferOutcome.Paused else TransferOutcome.Canceled
        } catch (e: PartIntegrityException) {
            // The partial keeps its verified prefix (PartDownloader rolled it
            // back), so a retry resumes instead of starting over.
            transferDao.setStage(transfer.id, null, System.currentTimeMillis())
            TransferOutcome.Failed(messages.verifyFailed)
        } catch (e: TelegramException) {
            TransferOutcome.Failed(e.message, e.retryAfterSeconds)
        }
    }

    private suspend fun finishParts(
        transfer: TransferEntity,
        entity: FileEntity,
        target: PartialDownload
    ): TransferOutcome {
        transferDao.setStage(transfer.id, TransferStage.VERIFYING, System.currentTimeMillis())
        val intact = withContext(Dispatchers.IO) {
            target.length() == entity.sizeBytes && (
                    entity.contentHash == null ||
                            Hashing.sha256(target.read()) == entity.contentHash
                    )
        }
        transferDao.setStage(transfer.id, null, System.currentTimeMillis())
        if (!intact) {
            target.discard()
            transferDao.setLocalPath(transfer.id, null)
            return TransferOutcome.Failed(messages.verifyFailed)
        }
        val savedPath = target.finish() ?: return TransferOutcome.Failed(messages.saveFailed)
        // The finished file's path stays on the transfer row for
        // Show in folder / Open in Transfers (problem 22); the
        // partial token is replaced by the real saved path.
        transferDao.setLocalPath(transfer.id, savedPath)
        fileDao.setLocalPath(entity.id, savedPath)
        transferDao.setCompleted(transfer.id, System.currentTimeMillis())
        return TransferOutcome.Completed
    }

    private suspend fun finalizeDownload(
        transfer: TransferEntity,
        fileId: String,
        tdlibPath: String,
        alreadyPlain: Boolean = false
    ): TransferOutcome {
        val entity = fileDao.byId(fileId)
            ?: return TransferOutcome.Failed(messages.fileRecordMissing)
        val source = File(tdlibPath)
        if (!source.exists()) return TransferOutcome.Failed(messages.downloadedMissing)

        val key = if (entity.isEncrypted && !alreadyPlain) {
            wrappedKeyRepository.get(CryptoKeys.CONTENT)
                ?: return TransferOutcome.Failed(messages.keyMissing)
        } else {
            null
        }

        if (entity.contentHash != null) {
            // Single-file downloads verify the whole file against the
            // recorded hash before anything is saved under its real name —
            // the same gate finishParts applies to multipart downloads.
            // The hash runs over the plain bytes, so an encrypted file is
            // hashed through decryption, exactly as it will be written.
            val actualHash = try {
                withContext(Dispatchers.IO) {
                    val accumulator = HashAccumulator()
                    val hashingOutput = accumulator.wrap(DiscardingOutputStream)
                    source.inputStream().buffered().use { input ->
                        if (key != null) {
                            streamCrypto.decryptStream(key, input, hashingOutput)
                        } else {
                            input.copyTo(hashingOutput)
                        }
                    }
                    hashingOutput.flush()
                    accumulator.result()
                }
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (_: Exception) {
                return TransferOutcome.Failed(
                    if (key != null) messages.decryptionFailed else messages.verifyFailed
                )
            }
            if (actualHash != entity.contentHash) {
                return TransferOutcome.Failed(messages.verifyFailed)
            }
        }

        val folderPath = folderPathResolver.pathOf(entity.folderId)
        val savedPath = downloadWriter.write(
            fileName = entity.name,
            mimeType = entity.mimeType,
            folderPath = folderPath
        ) { output ->
            source.inputStream().buffered().use { input ->
                if (key != null) {
                    streamCrypto.decryptStream(key, input, output)
                } else {
                    input.copyTo(output)
                }
            }
        } ?: return TransferOutcome.Failed(
            if (entity.isEncrypted) {
                messages.decryptionFailed
            } else {
                messages.saveFailed
            }
        )

        fileDao.setLocalPath(fileId, savedPath)
        transferDao.setLocalPath(transfer.id, savedPath)
        transferDao.setCompleted(transfer.id, System.currentTimeMillis())
        return TransferOutcome.Completed
    }

    /**
     * The user's own file only goes when the setting asks, it is not kept offline, and it still
     * hashes to what was uploaded.
     */
    private suspend fun releaseLocalCopy(
        type: TransferType,
        entity: FileEntity,
        localPath: String,
        contentHash: String?
    ) {
        if (fileImporter.isStaged(localPath)) {
            File(localPath).delete()
            fileDao.setLocalPath(entity.id, null)
            return
        }
        if (type != TransferType.BACKUP) return
        if (!settingsRepository.preferences.first().deleteAfterUpload) return
        if (fileDao.isKeptOffline(entity.id)) return

        val source = File(localPath)
        if (!source.isFile || source.length() != entity.sizeBytes) return
        if (source.length() <= EAGER_HASH_LIMIT &&
            (contentHash == null || Hashing.sha256(source) != contentHash)
        ) {
            return
        }
        val cleanup = localCopyDeleter.delete(listOf(localPath))
        if (cleanup.deletedCount > 0) fileDao.setLocalPath(entity.id, null)
    }

    /**
     * Collects [this] flow while watching the transfer row: pause/cancel
     * abort the collection promptly instead of waiting for the next
     * progress event (a stalled upload emitted none, so Pause appeared to
     * do nothing and the TDLib upload kept running). Cancelling the
     * collection is what stops TDLib — the upload's pending message is
     * deleted, the download is cancelled — per the client contract.
     */
    private suspend fun <T> Flow<T>.collectWithControl(
        transferId: String,
        collector: suspend (T) -> Unit
    ) {
        coroutineScope {
            val control = AtomicReference<Boolean?>(null)
            // async, not launch: a producer/collector failure is
            // captured here instead of racing the watcher through the
            // scope, so the recorded pause/cancel state below always
            // gets the final word on the outcome.
            val collecting = async { collect(collector) }
            val watcher = launch {
                while (collecting.isActive) {
                    when (transferDao.byId(transferId)?.state) {
                        TransferState.PAUSED -> {
                            control.set(true)
                            collecting.cancel()
                            break
                        }
                        TransferState.CANCELLED -> {
                            control.set(false)
                            collecting.cancel()
                            break
                        }
                        else -> delay(CONTROL_POLL_MS)
                    }
                }
            }
            try {
                collecting.await()
            } catch (e: CancellationException) {
                control.get()?.let { throw TransferControlException(paused = it) }
                throw e
            } catch (e: Throwable) {
                if (e is TransferControlException) throw e
                // The row is the user's word: if they paused or
                // cancelled, that is the outcome even when the
                // producer failed at the same moment. Reporting the
                // producer error instead kept a cancelled first
                // upload's already-sent parts on Telegram (2.1.2 CI:
                // source-changed validation masked the cancel).
                when (transferDao.byId(transferId)?.state) {
                    TransferState.PAUSED -> throw TransferControlException(paused = true)
                    TransferState.CANCELLED -> throw TransferControlException(paused = false)
                    else -> throw e
                }
            } finally {
                watcher.cancel()
            }
            // A control abort that landed as the collection ended still
            // reports as pause/cancel, never as a silent finish.
            control.get()?.let { throw TransferControlException(paused = it) }
        }
    }

    /**
     * Runs optional [block] work for at most [budgetMs], answering
     * pause/cancel promptly instead of after the wait. Past the
     * budget the work is abandoned and null returned — the caller
     * proceeds without it.
     *
     * The work runs DETACHED, in its own supervisor scope, never as
     * a child of the upload: [block] can block non-cancellably
     * (VideoFrameThumbnailer.grabFrame waits on a java semaphore
     * and Thread.sleep polling up to its 8 s deadline, longer
     * queued), and a child async inside coroutineScope is joined
     * even after cancel() — the old shape let that blocking grab
     * hold the upload past the budget (guardian F1). Here expiry,
     * pause and cancel only stop the upload WAITING: cancel()
     * still reaches the cancellable parts (semaphore queue, IO),
     * a blocking call already running finishes on its own thread
     * and its result is discarded, and nothing joins it.
     */
    private suspend fun <T> awaitWithControl(
        transferId: String,
        budgetMs: Long,
        block: suspend () -> T
    ): T? {
        val work = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            .async { block() }
        val deadlineNanos = System.nanoTime() + budgetMs * 1_000_000L
        try {
            while (true) {
                when (transferDao.byId(transferId)?.state) {
                    TransferState.PAUSED -> {
                        work.cancel()
                        throw TransferControlException(paused = true)
                    }
                    TransferState.CANCELLED -> {
                        work.cancel()
                        throw TransferControlException(paused = false)
                    }
                    else -> Unit
                }
                val remainingMs =
                    (deadlineNanos - System.nanoTime()) / 1_000_000L
                if (remainingMs <= 0) {
                    work.cancel()
                    return null
                }
                val result = withTimeoutOrNull(
                    minOf(remainingMs, CONTROL_POLL_MS).milliseconds
                ) { work.await() }
                // Null means the poll slice expired OR the block
                // itself returned null; only completion tells apart.
                if (work.isCompleted) return result
            }
        } catch (cancelled: CancellationException) {
            work.cancel()
            throw cancelled
        }
    }

    private suspend fun checkControl(transferId: String) {
        when (transferDao.byId(transferId)?.state) {
            TransferState.PAUSED -> throw TransferControlException(paused = true)
            TransferState.CANCELLED -> throw TransferControlException(paused = false)
            else -> Unit
        }
    }

    private fun stagingDir(): File =
        File(storagePaths.cacheDir, "staging").apply { mkdirs() }

    companion object {
        // Only small files hash before sending. A new import has no
        // stored hash, so the old 512 MB cap meant a few-hundred-MB
        // upload sat in Preparing hashing the whole file before a
        // byte moved (2.1.6: "why isn't it being uploaded?"). The
        // manifest hash is optional; big files start at once.
        private const val EAGER_HASH_LIMIT = 16L * 1024 * 1024

        /**
         * Hash before uploading only when it is cheap. Parted
         * uploads hash while sealing; a large single file starts
         * sending at once with live bytes/speed instead of
         * pinning on Preparing (2.1.5 widget verdict).
         */
        internal fun shouldHashUpFront(
            uploadSize: Long,
            splitsIntoParts: Boolean
        ): Boolean = !splitsIntoParts && uploadSize <= EAGER_HASH_LIMIT
        // Thumbnail/icon budget on the upload path: a cached or
        // healthy grab lands well inside it; a queued one is
        // skipped instead of holding the file at 0 B (D04).
        private const val THUMBNAIL_BUDGET_MS = 5_000L
        private const val SPACE_MARGIN_BYTES = 256L * 1024 * 1024
        private const val STALL_TIMEOUT_MS = 60_000L
        private const val STALL_CODE = 408
        private const val CONTROL_POLL_MS = 400L
    }
}
