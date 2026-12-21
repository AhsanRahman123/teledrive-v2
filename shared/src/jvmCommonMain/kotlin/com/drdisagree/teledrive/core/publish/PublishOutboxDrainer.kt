package com.drdisagree.teledrive.core.publish

import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.telegram.RemoteDocument
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramException
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.FolderDao
import com.drdisagree.teledrive.data.local.dao.FolderTombstoneDao
import com.drdisagree.teledrive.data.local.dao.PendingDeleteDao
import com.drdisagree.teledrive.data.local.dao.TransferDao
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.database.inImmediateTransaction
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.repository.FileBase
import com.drdisagree.teledrive.data.repository.FileManifestPublisher
import com.drdisagree.teledrive.data.repository.FolderStateSynchronizer
import com.drdisagree.teledrive.data.repository.RemoteMessageResolver
import com.drdisagree.teledrive.domain.model.BackupState
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Rows keep their flag until the caption is accepted, so a failed edit is retried rather than
 * reverted by the next sync.
 */
class PublishOutboxDrainer(
    private val fileDao: FileDao,
    private val folderDao: FolderDao,
    private val pendingDeleteDao: PendingDeleteDao,
    private val telegramClient: TelegramClient,
    private val manifestPublisher: FileManifestPublisher,
    private val folderStateSynchronizer: FolderStateSynchronizer,
    private val tombstoneDao: FolderTombstoneDao,
    private val database: TeleDriveDatabase,
    private val transferDao: TransferDao,
    private val resolver: RemoteMessageResolver,
    private val reuploadEnqueuer: ReuploadEnqueuer
) {

    /** Test seam: shorten the upload-yield bound/poll. Production defaults stand. */
    internal var uploadYieldMs: Long = UPLOAD_YIELD_MS
    internal var uploadYieldPollMs: Long = UPLOAD_YIELD_POLL_MS

    /** True while this drain started with a bulk genuine backlog (vc253). */
    @Volatile
    private var bulkDrain: Boolean = false

    suspend fun drain(
        isStopped: () -> Boolean,
        onProgress: suspend (published: Int, total: Int) -> Unit = { _, _ -> },
        onWaiting: suspend (secondsLeft: Int) -> Unit = {},
        onFailure: suspend (fileId: String, error: AppError) -> Unit = { _, _ -> }
    ): Boolean {
        // A delete replay that cannot settle defers the drain's verdict, not its
        // work: publishing still proceeds, and the drain reports not-settled so
        // the scheduler retries the deletes later (poison-pill corpus).
        // vc253 first-open quarantine, before any caption edit: seal
        // path-only rows locally (see quarantinePathOnlyRows). A stale
        // backlog from past folder moves leaves in seconds with zero
        // Telegram edits; genuine rows stay pending and publish.
        val quarantined = quarantinePathOnlyRows()
        if (isStopped()) return false
        // vc253: folders index before file captions — fid + folders.json
        // are authoritative, it is one small upload, and a stale index
        // must never wait behind a bulk file backlog. A failed push does
        // not block the file phase; the end-of-drain phase retries.
        runFolderPhase()
        if (isStopped()) return false

        val deletesSettled = replayDeletes(isStopped)
        if (isStopped()) return false

        var published = quarantined
        if (quarantined > 0) {
            onProgress(published, published + fileDao.pendingPublishCount())
        }
        bulkDrain = fileDao.pendingPublishCount() > BULK_DRAIN_THRESHOLD
        var deferred = false
        val deferredIds = mutableSetOf<String>()
        // PC-37: mis-bound rows met during this drain share one repair
        // context — the ladder runs at most once per file, and the
        // channel scan behind it is built once per chat, not per file.
        val repairContext = RepairContext()
        while (true) {
            if (isStopped()) return false
            // vc253 upload priority: bulk caption backlog yields the
            // network to active uploads in bounded windows. Rows are
            // durable; stopping here loses nothing.
            if (!awaitUploadWindow(isStopped)) return false
            val batch = fileDao.pendingPublish(BATCH_SIZE).filter { it.id !in deferredIds }
            if (batch.isEmpty()) break
            onProgress(published, published + fileDao.pendingPublishCount())

            for (entity in batch) {
                if (isStopped()) return false
                // The row as currently bound. A repair-ladder adoption
                // replaces it, and the loop's one retry publishes
                // against the fresh binding.
                var current = entity
                var rowDone = false
                while (!rowDone) {
                    if (isStopped()) return false
                    // A row that blows up the publisher, or fails in a way that is not
                    // proven permanent, is set aside for the rest of this run: the rows
                    // behind it still publish, and the drain reports not-settled so the
                    // scheduler retries the row later. Only a proven-permanent rejection
                    // drops a row outright.
                    val result = try {
                        manifestPublisher.publish(current)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        SafeLog.w(TAG, "Publish blew up for ${entity.id}; deferring it", e)
                        deferred = true
                        deferredIds += entity.id
                        null
                    }
                    when (result) {
                        null -> rowDone = true
                        is AppResult.Success -> {
                            clearIfUnchanged(current, accepted = true)
                            onProgress(++published, published + fileDao.pendingPublishCount())
                            rowDone = true
                        }
                        is AppResult.Failure -> {
                            val error = result.error
                            when {
                                error is AppError.RateLimited -> {
                                    if (error.retryAfterSeconds > INLINE_WAIT_LIMIT) return false
                                    if (!waitOut(error.retryAfterSeconds + 1, isStopped, onWaiting)) {
                                        return false
                                    }
                                    // Waited out: the loop retries the same row.
                                }

                                error is AppError.MisboundRemote && bulkDrain -> {
                                    // vc253: repair (channel scan / re-upload)
                                    // is deferred in bulk drains so a mass
                                    // queue cannot eat network/disk per row;
                                    // a later small drain runs the ladder.
                                    deferred = true
                                    deferredIds += entity.id
                                    rowDone = true
                                }

                                error is AppError.MisboundRemote -> {
                                    // PC-37: the stored message id is not
                                    // this file's own editable message —
                                    // retrying the same binding can never
                                    // succeed, so run the repair ladder
                                    // (probe → re-resolve → re-upload /
                                    // remote-missing), once per file per
                                    // drain. A ladder that concludes
                                    // nothing defers the row like any
                                    // not-yet-settled failure: it is
                                    // never dropped on incomplete
                                    // evidence.
                                    if (entity.id in repairContext.attemptedIds) {
                                        deferred = true
                                        deferredIds += entity.id
                                        rowDone = true
                                    } else {
                                        repairContext.attemptedIds += entity.id
                                        when (
                                            val outcome = repairMisbound(
                                                current, repairContext, isStopped, onFailure
                                            )
                                        ) {
                                            is RepairOutcome.Adopted -> {
                                                current = outcome.entity
                                                // Loop retries the publish
                                                // against the fresh binding.
                                            }

                                            RepairOutcome.Handled -> {
                                                // Concluded for this drain (a
                                                // re-upload is queued, the row
                                                // is marked remote-missing, or
                                                // an upload is already in
                                                // flight): never refetch it
                                                // into a later batch.
                                                deferredIds += entity.id
                                                rowDone = true
                                            }

                                            RepairOutcome.Unresolved -> {
                                                deferred = true
                                                deferredIds += entity.id
                                                rowDone = true
                                            }
                                        }
                                    }
                                }

                                !isPermanent(error) -> {
                                    SafeLog.w(TAG, "Deferring not-yet-publishable manifest: $error")
                                    deferred = true
                                    deferredIds += entity.id
                                    rowDone = true
                                }

                                else -> {
                                    SafeLog.w(TAG, "Dropping unpublishable manifest: $error")
                                    clearIfUnchanged(current, accepted = false)
                                    onProgress(++published, published + fileDao.pendingPublishCount())
                                    rowDone = true
                                }
                            }
                        }
                    }
                }
            }
        }

        val foldersSettled = runFolderPhase()
        return deletesSettled && !deferred && foldersSettled
    }


    /**
     * vc253 quarantine of obsolete path-only publish rows. A folder
     * move/rename used to mark every descendant pending because the
     * caption carries a folder path; the caption also carries fid and
     * folders.json carries the tree, so for a row whose
     * name/folder/hidden/archived/favorite/trashedAt still equal the
     * last-published baseline, only the legacy path is stale. Seal it
     * locally, no Telegram edit. Genuine rows stay pending: any baseline
     * difference, no baseline (never guess), split files, local-only.
     * Bounded keyset scan over capped projections, chunked writes,
     * idempotent, nothing deleted. Returns the number sealed.
     */
    private suspend fun quarantinePathOnlyRows(): Int {
        var sealed = 0
        var kept = 0
        var afterAddedAt = Long.MIN_VALUE
        var afterId = ""
        while (true) {
            val batch = fileDao.pendingPublishRefs(afterAddedAt, afterId, QUARANTINE_BATCH)
            if (batch.isEmpty()) break
            afterAddedAt = batch.last().addedAt
            afterId = batch.last().id
            val pathOnly = batch.filter { row ->
                row.chatId != null && row.messageId != null && row.partCount <= 1 &&
                    FileBase.fromText(row.remoteBase)?.let { baseline ->
                        baseline == FileBase(
                            name = row.name,
                            folderId = row.folderId ?: row.preTrashFolderId,
                            hidden = row.isHidden,
                            archived = row.isArchived,
                            favorite = row.isFavorite,
                            trashedAt = row.trashedAt
                        )
                    } == true
            }
            kept += batch.size - pathOnly.size
            pathOnly.map { it.id }.chunked(SQL_BATCH).forEach { ids ->
                fileDao.clearPendingPublishBatch(ids)
                sealed += ids.size
            }
            if (batch.size < QUARANTINE_BATCH) break
        }
        if (sealed > 0 || kept > BULK_DRAIN_THRESHOLD) {
            SafeLog.w(
                TAG,
                "Publish quarantine: sealed $sealed path-only rows " +
                    "(folder tree/index authoritative, zero caption edits), " +
                    "kept $kept genuine rows pending, nothing deleted"
            )
        }
        return sealed
    }

    /** Push the folders index if dirty; true when none remains. */
    private suspend fun runFolderPhase(): Boolean {
        var foldersSettled = folderDao.pendingPublishCount() == 0
        repeat(MAX_FOLDER_PUSHES) {
            if (foldersSettled) return@repeat
            val before = folderSnapshot()
            val pushed = runCatching { folderStateSynchronizer.push() }
                .onFailure { SafeLog.w(TAG, "Folder state push failed", it) }
                .isSuccess
            if (!pushed) return false
            database.inImmediateTransaction {
                if (folderSnapshot() == before) folderDao.clearPendingPublish()
            }
            foldersSettled = folderDao.pendingPublishCount() == 0
        }
        return foldersSettled
    }

    /**
     * vc253 upload priority. While a bulk backlog and an upload is
     * active, wait in short polls up to [uploadYieldMs] per batch
     * window; false stops this drain (durable queue resumes later).
     */
    private suspend fun awaitUploadWindow(isStopped: () -> Boolean): Boolean {
        if (fileDao.pendingPublishCount() <= BULK_DRAIN_THRESHOLD) return true
        if (transferDao.activeUploadCount() == 0) return true
        SafeLog.d(TAG, "Bulk publish yielding to active upload")
        var waitedMs = 0L
        while (transferDao.activeUploadCount() > 0) {
            if (isStopped()) return false
            if (waitedMs >= uploadYieldMs) return false
            delay(uploadYieldPollMs.milliseconds)
            waitedMs += uploadYieldPollMs
        }
        SafeLog.d(TAG, "Upload finished; bulk publish resuming")
        return true
    }

    /**
     * Per-drain repair state (PC-37): the ladder runs at most once per
     * file per drain, and the channel scan behind it is built once per
     * chat and shared by every mis-bound file in the drain — one
     * channel pass, not one per file.
     */
    private class RepairContext {
        val attemptedIds: MutableSet<String> =
            java.util.Collections.synchronizedSet(mutableSetOf())
        private val scans = mutableMapOf<Long, RemoteMessageResolver.ChannelIndex>()
        private val scanMutex = Mutex()

        suspend fun scan(
            resolver: RemoteMessageResolver,
            chatId: Long,
            isStopped: () -> Boolean
        ): RemoteMessageResolver.ChannelIndex = scanMutex.withLock {
            scans.getOrPut(chatId) { resolver.scanChannel(chatId, isStopped) }
        }
    }

    private sealed interface RepairOutcome {
        /** The row was re-bound to its real message; retry the publish once with [entity]. */
        data class Adopted(val entity: FileEntity) : RepairOutcome

        /** The ladder fully handled the row (re-upload queued, remote-missing marked, or an upload already in flight). */
        data object Handled : RepairOutcome

        /** No repair concluded this drain; the caller defers the row to the next drain. */
        data object Unresolved : RepairOutcome
    }

    /**
     * The mis-binding repair ladder (PC-37), run once per file per
     * drain from the publish loop's MisboundRemote branch. The stored
     * message id of a mis-bound row points at nothing
     * (`MESSAGE_ID_INVALID`) or at a message that is not the file's
     * own editable post (`Message can't be edited`); retrying the
     * edit against it can never succeed, so the ladder re-establishes
     * the binding from evidence, in order:
     *
     * (a) probe the stored message — if it resolves and its caption
     *     names this file, the binding is right and the message
     *     itself refuses edits: skip to (d);
     * (b) re-resolve by the td1 caption uuid over one shared channel
     *     scan (see [RemoteMessageResolver]);
     * (c) re-resolve by Telegram unique id — only a caption-less
     *     document may be adopted this way, since a document whose
     *     manifest names a file is spoken for;
     * (d) [repairUnrecoverable]: re-upload from the local copy, or
     *     mark the row durably remote-missing when there is none.
     *
     * A scan MISS is only conclusive over a complete scan: concluding
     * "gone" from a partial pass could mark a live file
     * remote-missing, or re-upload a duplicate of a message the scan
     * never reached.
     *
     * Throughout the ladder, the message at the OLD stored id is never
     * edited or deleted: the consecutive id blocks in the field data
     * mean it likely belongs to another file, and touching it would
     * corrupt that file. Rebinding changes only this row's mapping.
     */
    private suspend fun repairMisbound(
        entity: FileEntity,
        repairContext: RepairContext,
        isStopped: () -> Boolean,
        onFailure: suspend (fileId: String, error: AppError) -> Unit
    ): RepairOutcome {
        val chatId = entity.chatId ?: return RepairOutcome.Unresolved
        val messageId = entity.messageId ?: return RepairOutcome.Unresolved

        // (a) Probe.
        val probed = try {
            telegramClient.getDocument(chatId, messageId)
        } catch (e: TelegramException) {
            SafeLog.w(
                TAG,
                "Repair probe failed for ${entity.id} (message $messageId): ${e.message}"
            )
            return RepairOutcome.Unresolved
        }
        if (probed != null && resolver.manifestOf(probed)?.fileId == entity.id) {
            SafeLog.w(
                TAG,
                "Repair: message $messageId IS ${entity.id}'s own message " +
                    "but Telegram refuses to edit it"
            )
            return repairUnrecoverable(entity, onFailure)
        }

        // (b) + (c) Re-resolve over the shared scan.
        val index = repairContext.scan(resolver, chatId, isStopped)
        val byUuid = index.byUuid[entity.id]
        if (byUuid != null) {
            val foundManifest = resolver.manifestOf(byUuid)
            // Split files: every part message carries the parent uuid,
            // but only part 0's message is the row's binding. A later
            // part is not adoptable — and its presence proves nothing
            // about part 0, so this is a miss, not a hit.
            val adoptable = foundManifest != null &&
                !(foundManifest.isPart && foundManifest.partIndex != 0)
            if (adoptable) {
                if (byUuid.messageId == messageId) {
                    // Our manifest sits at the stored id after all (the
                    // probe raced a caption write): own message, edit
                    // refused — same conclusion as a probe hit.
                    return repairUnrecoverable(entity, onFailure)
                }
                SafeLog.w(
                    TAG,
                    "Repair: found ${entity.id}'s manifest at message " +
                        "${byUuid.messageId} (stored binding said $messageId); adopting it"
                )
                return adopt(entity, byUuid)
            }
        }
        val uniqueId = entity.remoteUniqueId
        if (uniqueId != null) {
            val byUnique = index.byUniqueId[uniqueId]
            if (byUnique != null && resolver.manifestOf(byUnique) == null) {
                if (byUnique.messageId == messageId) {
                    // The stored message carries this file's content
                    // (unique id) but no manifest: it is the file's own
                    // message in caption-less form, and it refuses the
                    // edit — re-upload is the repair.
                    return repairUnrecoverable(entity, onFailure)
                }
                SafeLog.w(
                    TAG,
                    "Repair: found a caption-less message ${byUnique.messageId} " +
                        "carrying ${entity.id}'s unique id " +
                        "(stored binding said $messageId); adopting it"
                )
                return adopt(entity, byUnique)
            }
        }

        if (!index.complete) {
            SafeLog.w(
                TAG,
                "Repair: channel scan incomplete; deferring repair of " +
                    "${entity.id} to the next drain"
            )
            return RepairOutcome.Unresolved
        }
        return repairUnrecoverable(entity, onFailure)
    }

    /**
     * Rebinds [entity] to [document] — this row's mapping only. A
     * different row claiming the found message is detached, never
     * deleted: its caption does not name that row, so its claim is the
     * stale one, but the row itself may still heal through its own
     * ladder (or be a duplicate the sync merge sweep settles).
     */
    private suspend fun adopt(entity: FileEntity, document: RemoteDocument): RepairOutcome {
        database.inImmediateTransaction {
            val claimants = fileDao.byMessageIds(document.chatId, listOf(document.messageId))
                .filter { it.id != entity.id }
            for (claimant in claimants) {
                SafeLog.w(
                    TAG,
                    "Repair adoption conflict: message ${document.messageId} in chat " +
                        "${document.chatId} is claimed by row ${claimant.id} but its " +
                        "caption names ${entity.id}; detaching the claimant's " +
                        "mapping (row kept)"
                )
                fileDao.detachRemote(claimant.id)
            }
            fileDao.setRemoteMappingLogged(
                id = entity.id,
                chatId = document.chatId,
                messageId = document.messageId,
                remoteFileId = document.remoteFileId,
                remoteUniqueId = document.uniqueFileId,
                state = BackupState.BACKED_UP
            )
        }
        SafeLog.w(
            TAG,
            "Repair: file ${entity.id} re-bound to message ${document.messageId} " +
                "in chat ${document.chatId}"
        )
        val fresh = fileDao.byId(entity.id) ?: return RepairOutcome.Unresolved
        return RepairOutcome.Adopted(fresh)
    }

    /**
     * Ladder step (d): the file's Telegram message is gone or not
     * editable and no reference finds it.
     *
     * With a local copy, the repair is a re-upload through the normal
     * transfer path: a fresh message with the correct td1 caption is
     * created, the row binds to it on completion, and the row's
     * pending change — including its trashed state — then publishes
     * against the new message on the next drain, so the file's content
     * exists in the channel again and Trash stays restorable. The
     * stale binding is detached BEFORE enqueueing, because the
     * transfer executor deletes the message at the row's stored id
     * after a successful re-upload (its superseded-message cleanup) —
     * and here that id likely belongs to another file. Detached first,
     * the executor sees no superseded message and deletes nothing.
     *
     * Without a local copy, the Telegram copy was the only copy and it
     * is gone: the row is marked durably remote-missing (its pending
     * flag is cleared only together with that mark), taken out of the
     * retry cycle, and surfaced by name. The row is never deleted and
     * never counted as saved.
     */
    private suspend fun repairUnrecoverable(
        entity: FileEntity,
        onFailure: suspend (fileId: String, error: AppError) -> Unit
    ): RepairOutcome {
        val localPath = entity.localPath
        if (localPath != null && File(localPath).exists()) {
            // An upload already in flight for this file may BE the
            // repair (or the user's own retry): it captured the row
            // when it started, so detaching under it could still let
            // its completion delete the old message. Step aside; the
            // next drain re-evaluates with the transfer settled.
            if (transferDao.unfinishedIdsForFiles(listOf(entity.id)).isNotEmpty()) {
                SafeLog.w(
                    TAG,
                    "Repair: an upload is already in flight for ${entity.id}; " +
                        "leaving its repair to the next drain"
                )
                return RepairOutcome.Handled
            }
            fileDao.detachRemote(entity.id)
            return when (val result = reuploadEnqueuer.enqueue(entity.id)) {
                is AppResult.Success -> {
                    SafeLog.w(
                        TAG,
                        "Repair: re-upload queued for ${entity.id} " +
                            "('${entity.name}') as transfer ${result.value}; its " +
                            "pending change publishes against the new message " +
                            "once the upload lands"
                    )
                    RepairOutcome.Handled
                }

                is AppResult.Failure -> {
                    SafeLog.w(
                        TAG,
                        "Repair: re-upload could not be queued for " +
                            "${entity.id}: ${result.error}"
                    )
                    onFailure(entity.id, result.error)
                    RepairOutcome.Handled
                }
            }
        }
        fileDao.markRemoteMissing(entity.id)
        SafeLog.w(
            TAG,
            "Repair: Telegram copy of ${entity.id} ('${entity.name}') is " +
                "unrecoverable and no local copy exists; marked " +
                "remote-missing (row kept, out of the publish cycle)"
        )
        onFailure(entity.id, AppError.RemoteMissing(entity.name))
        return RepairOutcome.Handled
    }

    private suspend fun waitOut(
        seconds: Int,
        isStopped: () -> Boolean,
        onWaiting: suspend (Int) -> Unit
    ): Boolean {
        var left = seconds
        while (left > 0) {
            if (isStopped()) return false
            onWaiting(left)
            val step = minOf(left, WAIT_TICK_SECONDS)
            delay((step * 1000L).milliseconds)
            left -= step
        }
        return true
    }

    private suspend fun clearIfUnchanged(published: FileEntity, accepted: Boolean) {
        database.inImmediateTransaction {
            val current = fileDao.byId(published.id) ?: return@inImmediateTransaction
            if (accepted && published.messageId != null) {
                fileDao.setRemoteBase(published.id, FileBase.of(published).toText())
            }
            val unchanged = current.copy(
                pendingPublish = published.pendingPublish,
                remoteBase = published.remoteBase
            ) == published
            if (unchanged) {
                fileDao.clearPendingPublish(published.id)
            }
        }
    }

    private suspend fun folderSnapshot() = Pair(
        folderDao.allFoldersAnyOwner().map { it.copy(pendingPublish = false) }.sortedBy { it.id },
        tombstoneDao.all().sortedBy { it.id }
    )

    /**
     * Deleting a message that is already gone is accepted, so replaying after a crash costs
     * nothing.
     */
    private suspend fun replayDeletes(isStopped: () -> Boolean): Boolean {
        while (true) {
            if (isStopped()) return false
            val batch = pendingDeleteDao.oldest(BATCH_SIZE)
            if (batch.isEmpty()) return true

            for ((chatId, pending) in batch.groupBy { it.chatId }) {
                val messageIds = pending.map { it.messageId }
                try {
                    telegramClient.deleteMessages(chatId, messageIds)
                } catch (e: TelegramException) {
                    if (e.code !in PERMANENT_CODES) {
                        SafeLog.w(TAG, "Replaying ${messageIds.size} deletes failed", e)
                        return false
                    }
                    SafeLog.w(TAG, "Dropping unrepeatable delete: ${e.message}")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    SafeLog.w(TAG, "Replaying ${messageIds.size} deletes blew up", e)
                    return false
                }
                fileDao.deleteByIds(pending.map { it.fileId })
                pendingDeleteDao.clear(chatId, messageIds)
            }
        }
    }

    /** A rejected edit never succeeds on retry, unlike a rate limit or an outage. */
    private fun isPermanent(error: AppError): Boolean =
        error is AppError.TelegramError && error.code in PERMANENT_CODES

    private companion object {
        const val TAG = "PublishOutbox"
        const val BATCH_SIZE = 100
        const val INLINE_WAIT_LIMIT = 900
        const val WAIT_TICK_SECONDS = 15
        const val MAX_FOLDER_PUSHES = 3
        const val BULK_DRAIN_THRESHOLD = 20
        const val QUARANTINE_BATCH = 500
        const val SQL_BATCH = 400
        const val UPLOAD_YIELD_MS = 120_000L
        const val UPLOAD_YIELD_POLL_MS = 5_000L
        val PERMANENT_CODES = 400..499
    }
}
