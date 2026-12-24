package com.drdisagree.teledrive.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.drdisagree.teledrive.core.common.AppError
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.common.coalescedQuery
import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.FileNameUtils
import com.drdisagree.teledrive.core.files.Hashing
import com.drdisagree.teledrive.core.files.LocalCleanup
import com.drdisagree.teledrive.core.files.LocalCopyDeleter
import com.drdisagree.teledrive.core.files.Markdown
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.core.files.NoteStore
import com.drdisagree.teledrive.core.publish.PublishScheduler
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramDownloadEvent
import com.drdisagree.teledrive.core.telegram.TelegramException
import com.drdisagree.teledrive.data.local.FileQueryBuilder
import com.drdisagree.teledrive.data.local.OffsetRefreshPagingSource
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.FolderDao
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.data.mapper.toDomain
import com.drdisagree.teledrive.data.remote.telegram.ManifestCodec
import com.drdisagree.teledrive.data.remote.telegram.RemoteFileManifest
import com.drdisagree.teledrive.data.local.dao.FilePartDao
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.CategoryShare
import com.drdisagree.teledrive.domain.model.ConflictChoice
import com.drdisagree.teledrive.domain.model.SettledCopy
import com.drdisagree.teledrive.domain.model.SettledMove
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.DuplicateMatch
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileHashInfo
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.FolderSpaceBreakdown
import com.drdisagree.teledrive.domain.model.LinkMetadata
import com.drdisagree.teledrive.domain.model.MediaAlbum
import com.drdisagree.teledrive.domain.model.SelectionTotals
import com.drdisagree.teledrive.domain.model.SelectionProperties
import com.drdisagree.teledrive.domain.model.SelectionPropertyFile
import com.drdisagree.teledrive.domain.model.selectionPropertiesOf
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.domain.model.StorageSlice
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.usecase.FolderCycleCheck
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import java.io.File
import java.net.URI
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class FileRepositoryImpl(
    private val fileDao: FileDao,
    private val folderDao: FolderDao,
    private val filePartDao: FilePartDao,
    private val publishScheduler: PublishScheduler,
    private val localCopyDeleter: LocalCopyDeleter,
    private val telegramClient: TelegramClient,
    private val manifestCodec: ManifestCodec,
    private val folderPathResolver: FolderPathResolver,
    private val activeChannel: ActiveChannel,
    private val noteStore: NoteStore,
    private val streamCrypto: StreamCrypto,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val settingsRepository: SettingsRepository,
    private val fileImporter: FileImporter
) : FileRepository {

    override suspend fun resolveImportFolder(relativePath: String, parentId: String?): String? =
        if (relativePath.isBlank()) {
            parentId
        } else {
            folderPathResolver.resolveOrCreate(relativePath, startParentId = parentId)
        }

    override suspend fun sweepImportOrphans() {
        fileDao.reclaimableLocalCopies()
            .filter { fileImporter.isStaged(it.localPath) }
            .forEach { ref ->
                File(ref.localPath).delete()
                fileDao.setLocalPath(ref.id, null)
            }
        fileImporter.sweepOrphans(fileDao.allLocalPaths().toSet())
    }

    override fun pagedFiles(spec: FileQuerySpec): Flow<PagingData<DriveFile>> =
        activeChannel.observe().flatMapLatest { chatId ->
            Pager(
                config = PagingConfig(
                    pageSize = 60,
                    prefetchDistance = 120,
                    enablePlaceholders = false
                ),
                pagingSourceFactory = {
                    OffsetRefreshPagingSource(
                        fileDao.pagingSource(FileQueryBuilder.build(spec.copy(chatId = chatId)))
                    )
                }
            ).flow.map { paging -> paging.map { it.toDomain() } }
        }

    override fun observeFiles(spec: FileQuerySpec): Flow<List<DriveFile>> =
        activeChannel.observe().flatMapLatest { chatId ->
            fileDao.observeList(FileQueryBuilder.build(spec.copy(chatId = chatId)))
                .map { list -> list.map { it.toDomain() } }
        }

    /**
     * Shared debounced decoration (2.1.15 folder-open fix): first value
     * immediately, then the expensive query re-runs only after a
     * files/folders invalidation burst goes quiet for
     * [DECORATION_QUIET_MS]. Coalescing sits upstream of the SQL: the
     * cheap constant trigger absorbs every write, the aggregate runs
     * once per burst instead of once per write (sync starvation).
     */
    private fun <T> coalescedDecoration(query: suspend () -> T): Flow<T> =
        coalescedQuery(
            invalidation = fileDao.observeDecorationInvalidation(),
            quietMs = DECORATION_QUIET_MS,
            query = query
        )

    override fun observeCount(spec: FileQuerySpec): Flow<Int> =
        activeChannel.observe().flatMapLatest { chatId ->
            coalescedDecoration {
                fileDao.countOnce(FileQueryBuilder.buildCount(spec.copy(chatId = chatId)))
            }
        }

    /**
     * SQL GROUP BY aggregate, classified with the exact FileKind.of
     * rules per bucket. Never materialises file rows (2026-12-24
     * section CPU report §2).
     */
    override fun observeKindCounts(
        spec: FileQuerySpec
    ): Flow<List<Pair<com.drdisagree.teledrive.core.files.FileKind, Int>>> =
        activeChannel.observe().flatMapLatest { chatId ->
            coalescedDecoration {
                fileDao.kindCountsOnce(
                    FileQueryBuilder.buildKindCounts(spec.copy(chatId = chatId))
                )
            }
        }.map { rows ->
            val counts = mutableMapOf<com.drdisagree.teledrive.core.files.FileKind, Int>()
            for (row in rows) {
                val kind = com.drdisagree.teledrive.core.files.FileKind.of(
                    name = row.ext?.let { "file.$it" } ?: "file",
                    mimeType = row.mimeType,
                    category = row.category
                )
                counts[kind] = (counts[kind] ?: 0) + row.tally
            }
            com.drdisagree.teledrive.core.files.FileKind.entries.mapNotNull { kind ->
                counts[kind]?.takeIf { it > 0 }?.let { kind to it }
            }
        }.flowOn(Dispatchers.Default).distinctUntilChanged()

    override fun observeFolderPaths(): Flow<Map<String, String>> =
        activeChannel.observe().flatMapLatest { chatId ->
            coalescedDecoration { folderDao.pathRowsOnce(chatId) }
        }.map { rows ->
            val byId = rows.associateBy { it.id }
            val memo = mutableMapOf<String, String>()
            fun pathOf(id: String, guard: MutableSet<String>): String {
                memo[id]?.let { return it }
                val row = byId[id] ?: return ""
                val parent = row.parentId
                val path = if (parent == null || parent !in byId || !guard.add(id)) {
                    row.name
                } else {
                    val parentPath = pathOf(parent, guard)
                    if (parentPath.isEmpty()) row.name else "$parentPath/${row.name}"
                }
                memo[id] = path
                return path
            }
            rows.associate { it.id to pathOf(it.id, mutableSetOf()) }
        }.flowOn(Dispatchers.Default).distinctUntilChanged()

    override suspend fun fileIdsInTree(folderId: String): List<String> {
        val ids = mutableListOf<String>()
        var frontier = listOf(folderId)
        var guard = 0
        val chatId = activeChannel.id()
        while (frontier.isNotEmpty() && guard++ < MAX_FOLDER_DEPTH) {
            for (id in frontier) {
                ids += fileDao.filesInFolder(id, chatId).map { it.id }
            }
            frontier = frontier.flatMap { parent ->
                folderDao.childrenOf(parent, chatId).map { it.id }
            }
        }
        return ids
    }

    override suspend fun fileIds(spec: FileQuerySpec): List<String> =
        fileDao.idList(FileQueryBuilder.buildIds(spec.copy(chatId = activeChannel.id())))

    override fun observeFile(id: String): Flow<DriveFile?> =
        fileDao.observeById(id).map { it?.toDomain() }

    override suspend fun getFile(id: String): DriveFile? = fileDao.byId(id)?.toDomain()

    override suspend fun getFiles(ids: List<String>): List<DriveFile> =
        fileDao.byIds(ids).map { it.toDomain() }

    override suspend fun recordFileOpened(id: String) {
        fileDao.recordOpened(id, System.currentTimeMillis())
    }

    override suspend fun resetOpenHistory() {
        fileDao.resetOpenHistory()
    }

    override suspend fun hashInfo(fileId: String): FileHashInfo {
        val parts = filePartDao.partsOf(fileId)
        return FileHashInfo(
            wholeFileHash = fileDao.byId(fileId)?.contentHash,
            totalParts = parts.size,
            hashedParts = parts.count { it.plainHash != null }
        )
    }

    override suspend fun folderSpaceBreakdown(folderId: String): FolderSpaceBreakdown {
        val chatId = activeChannel.id()
        var folderCount = 0
        var fileCount = 0
        var totalBytes = 0L
        val byCategory = mutableMapOf<FileCategory, Pair<Int, Long>>()
        var frontier = listOf(folderId)
        var guard = 0
        while (frontier.isNotEmpty() && guard++ < MAX_FOLDER_DEPTH) {
            for (id in frontier) {
                for (file in fileDao.filesInFolder(id, chatId)) {
                    if (file.trashedAt != null) continue
                    fileCount++
                    totalBytes += file.sizeBytes
                    val (count, bytes) = byCategory[file.category] ?: (0 to 0L)
                    byCategory[file.category] = (count + 1) to (bytes + file.sizeBytes)
                }
            }
            val children = frontier.flatMap { parent ->
                folderDao.childrenOf(parent, chatId).map { it.id }
            }
            folderCount += children.size
            frontier = children
        }
        return FolderSpaceBreakdown(
            folderId = folderId,
            fileCount = fileCount,
            folderCount = folderCount,
            totalBytes = totalBytes,
            byCategory = byCategory.entries
                .map { (category, tally) ->
                    CategoryShare(category, tally.first, tally.second)
                }
                .sortedByDescending { it.totalBytes }
        )
    }

    // WAL fix: coalesced upstream of SQL like decoration; the Room
    // flow re-queried on every sync write and re-pinned WAL readers.
    override fun observeRecent(limit: Int): Flow<List<DriveFile>> =
        activeChannel.observe().flatMapLatest { chatId ->
            coalescedDecoration { fileDao.recentOnce(limit, chatId) }
                .map { list -> list.map { it.toDomain() } }
        }

    override fun observeAlbums(
        showHidden: Boolean,
        showArchived: Boolean
    ): Flow<List<MediaAlbum>> = observeAlbums(
        showHidden, showArchived,
        listOf(FileCategory.IMAGE, FileCategory.VIDEO)
    )

    override fun observeAlbums(
        showHidden: Boolean,
        showArchived: Boolean,
        categories: List<FileCategory>
    ): Flow<List<MediaAlbum>> =
        activeChannel.observe().flatMapLatest { chatId ->
            fileDao.observeAlbumsScoped(
                showHidden, showArchived, chatId, categories.map { it.name }
            ).map { list ->
                list.map { it.toDomain() }
            }
        }

    override fun observeAllFolders(): Flow<List<DriveFolder>> =
        activeChannel.observe().flatMapLatest { chatId ->
            folderDao.observeAllInChat(chatId).map { list ->
                list.map { it.toDomain() }
            }
        }

    override fun observeFolders(
        parentId: String?,
        showHidden: Boolean,
        showArchived: Boolean,
        sortField: FileSortField,
        sortDirection: SortDirection
    ): Flow<List<DriveFolder>> =
        activeChannel.observe().flatMapLatest { chatId ->
            folderDao.observeChildrenScoped(parentId, chatId, showHidden, showArchived)
                .map { list -> list.map { it.toDomain() } }
                .withTotalSizes(chatId, showHidden, showArchived)
                .map { list -> list.sortedBy(sortField, sortDirection) }
        }

    /**
     * Attaches recursive total sizes as async decoration (parity
     * restore, 2026-12-10: folder rows show counts AND size).
     *
     * 2.1.15 folder-open fix: children emit IMMEDIATELY with the
     * last-known totals (unknown, never false-zero, for new rows);
     * the recursive totals query then runs once the children stream
     * goes quiet. The old shape gated first paint on the totals CTE
     * and flatMapLatest restarted it on every sync write, so folders
     * never opened while sync wrote. A write burst now only delays
     * the size text, never the rows. Size sort applies to whatever
     * totals are known and re-sorts when decoration lands.
     */
    private fun Flow<List<DriveFolder>>.withTotalSizes(
        chatId: Long?,
        showHidden: Boolean = true,
        showArchived: Boolean = true
    ): Flow<List<DriveFolder>> = flow {
        var lastTotals: Map<String, Long> = emptyMap()
        var lastCounts: Map<String, Pair<Int, Int>> = emptyMap()
        var firstList = true
        emitAll(
            this@withTotalSizes.flatMapLatest { list ->
                flow {
                    fun decorated() = list.map { folder ->
                        val counts = lastCounts[folder.id]
                        folder.copy(
                            fileCount = counts?.first ?: folder.fileCount,
                            folderCount = counts?.second ?: folder.folderCount,
                            totalSizeBytes = lastTotals[folder.id]
                                ?: DriveFolder.UNKNOWN_TOTAL_SIZE
                        )
                    }
                    emit(decorated())
                    val ids = list.map { it.id }
                    if (ids.isNotEmpty()) {
                        // First paint's decoration runs at once; later
                        // bursts coalesce — each new children emission
                        // cancels the pending wait (flatMapLatest), so
                        // the aggregates run once per quiet period.
                        val immediate = firstList; firstList = false
                        if (!immediate) delay(DECORATION_QUIET_MS)
                        if (list.any { it.fileCount == DriveFolder.UNKNOWN_COUNT }) {
                            lastCounts = folderDao.childCountsOnce(
                                ids, chatId, showHidden, showArchived
                            ).associate { it.folderId to (it.fileCount to it.folderCount) }
                        }
                        val sizes = folderDao.folderTotalSizesForRootsOnce(chatId, ids)
                        lastTotals = sizes.associate { it.folderId to it.totalBytes }
                        emit(decorated())
                    }
                }
            }
        )
    }.distinctUntilChanged()

    /**
     * Folders carry a recursive total size; type and backup state fall back
     * to the name while still honouring the chosen direction.
     */
    private fun List<DriveFolder>.sortedBy(
        field: FileSortField,
        direction: SortDirection
    ): List<DriveFolder> {
        val ordered = when (field) {
            FileSortField.DATE_MODIFIED -> sortedBy { it.modifiedAt }
            FileSortField.DATE_ADDED -> sortedBy { it.createdAt }
            FileSortField.SIZE -> sortedBy { it.totalSizeBytes }
            else -> sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        }
        return if (direction == SortDirection.ASCENDING) ordered else ordered.reversed()
    }

    override fun searchFolders(
        nameQuery: String,
        showHidden: Boolean,
        showArchived: Boolean
    ): Flow<List<DriveFolder>> =
        activeChannel.observe().flatMapLatest { chatId ->
            folderDao.observeMatchingWithCountsScoped(
                pattern = "%${escapeLike(nameQuery)}%",
                chatId = chatId,
                showHidden = showHidden,
                showArchived = showArchived,
                limit = FOLDER_SEARCH_LIMIT
            ).map { list -> list.map { it.toDomain() } }.withTotalSizes(chatId)
        }

    // WAL fix: coalesced upstream of SQL (was throttled downstream
    // in HomeViewModel, after Room had already re-queried).
    override fun observeStorageByCategory(): Flow<List<StorageSlice>> =
        activeChannel.observe().flatMapLatest { chatId ->
            coalescedDecoration { fileDao.usageByCategoryOnce(chatId) }
                .map { rows ->
                    rows.map { StorageSlice(it.category, it.fileCount, it.totalBytes) }
                }
        }

    override fun observeChannelKindUsage():
        Flow<List<com.drdisagree.teledrive.domain.model.ChannelKindUsage>> =
        fileDao.observeChannelKindUsage().map { rows ->
            rows.map {
                com.drdisagree.teledrive.domain.model.ChannelKindUsage(
                    chatId = it.chatId,
                    category = it.category,
                    fileCount = it.fileCount,
                    totalBytes = it.totalBytes,
                    trashedCount = it.trashedCount,
                    trashedBytes = it.trashedBytes
                )
            }
        }

    override fun observeFolder(id: String): Flow<DriveFolder?> =
        folderDao.observeById(id).map { it?.toDomain() }

    override suspend fun getFolder(id: String): DriveFolder? = folderDao.byId(id)?.toDomain()

    override fun observeFavoriteFolders(): Flow<List<DriveFolder>> =
        activeChannel.observe().flatMapLatest { chatId ->
            folderDao.observeFavorites(chatId).map { l -> l.map { it.toDomain() } }.withTotalSizes(chatId)
        }

    override fun observeAvailableOfflineFolders(): Flow<List<DriveFolder>> =
        activeChannel.observe().flatMapLatest { chatId ->
            folderDao.observeAvailableOffline(chatId).map { l -> l.map { it.toDomain() } }.withTotalSizes(chatId)
        }

    override fun observeAvailableOfflineMissingIds(): Flow<List<String>> =
        activeChannel.observe().flatMapLatest { chatId ->
            fileDao.observeAvailableOfflineMissingIds(chatId)
        }

    override fun observeArchivedFolders(): Flow<List<DriveFolder>> =
        activeChannel.observe().flatMapLatest { chatId ->
            folderDao.observeArchived(chatId).map { l -> l.map { it.toDomain() } }.withTotalSizes(chatId)
        }

    override fun observeHiddenFolders(): Flow<List<DriveFolder>> =
        activeChannel.observe().flatMapLatest { chatId ->
            folderDao.observeHidden(chatId).map { l -> l.map { it.toDomain() } }.withTotalSizes(chatId)
        }

    override suspend fun folderNamesIn(parentId: String?): List<String> =
        folderDao.namesIn(parentId, activeChannel.id())

    override suspend fun fileNamesIn(folderId: String?): List<String> =
        fileDao.namesInFolder(folderId)

    override suspend fun createFolder(parentId: String?, name: String): AppResult<DriveFolder> {
        val sanitized = FileNameUtils.sanitize(name)
        val siblings = folderDao.namesIn(parentId, activeChannel.id())
        if (siblings.any { it.equals(sanitized, ignoreCase = true) }) {
            return AppResult.Failure(AppError.FolderNameTaken)
        }
        val now = System.currentTimeMillis()
        val folder = FolderEntity(
            id = UUID.randomUUID().toString(),
            chatId = activeChannel.id(),
            parentId = parentId,
            name = sanitized,
            createdAt = now,
            modifiedAt = now,
            changedAt = now
        )
        folderDao.upsert(folder)
        markFolderStateDirty()
        return AppResult.Success(folder.toDomain())
    }

    override suspend fun renameFile(id: String, newName: String): AppResult<Unit> {
        val file = fileDao.byId(id) ?: return AppResult.Failure(AppError.NotFound)
        val sanitized = FileNameUtils.sanitize(newName)
        val siblingNames = fileDao.namesInFolderExcluding(file.folderId, id)
        val unique = FileNameUtils.uniqueName(sanitized) { candidate ->
            siblingNames.any { it.equals(candidate, ignoreCase = true) }
        }
        if (unique == file.name) return AppResult.Success(Unit)
        val now = System.currentTimeMillis()
        fileDao.rename(id, unique, now)

        file.localPath?.let { path ->
            val localFile = File(path)
            if (localFile.exists()) {
                val renamed = File(localFile.parentFile, unique)
                if (localFile.renameTo(renamed)) {
                    fileDao.setLocalPath(id, renamed.absolutePath)
                }
            }
        }
        markFilesDirty(listOf(id))
        return AppResult.Success(Unit)
    }

    override suspend fun renameFolder(id: String, newName: String): AppResult<Unit> {
        val folder = folderDao.byId(id) ?: return AppResult.Failure(AppError.NotFound)
        val sanitized = FileNameUtils.sanitize(newName)
        if (sanitized == folder.name) return AppResult.Success(Unit)
        val siblings = folderDao.namesInExcluding(
            folder.parentId,
            activeChannel.id(),
            id
        )
        if (siblings.any { it.equals(sanitized, ignoreCase = true) }) {
            return AppResult.Failure(AppError.FolderNameTaken)
        }
        folderDao.rename(id, sanitized, System.currentTimeMillis())
        // vc253: folder record + folders index only. Descendant captions
        // carry fid; the caption path is legacy fallback, so a rename
        // enqueues zero descendant caption rewrites.
        markFolderStateDirty()
        return AppResult.Success(Unit)
    }

    override suspend fun moveFiles(ids: List<String>, targetFolderId: String?): AppResult<Unit> {
        if (targetFolderId != null && folderDao.byId(targetFolderId) == null) {
            return AppResult.Failure(AppError.NotFound)
        }
        fileDao.move(ids, targetFolderId, System.currentTimeMillis())
        markFilesDirty(ids)
        return AppResult.Success(Unit)
    }

    override suspend fun moveFilesWithConflicts(
        ids: List<String>,
        targetFolderId: String?,
        choices: Map<String, ConflictChoice>
    ): AppResult<SettledMove> {
        if (targetFolderId != null && folderDao.byId(targetFolderId) == null) {
            return AppResult.Failure(AppError.NotFound)
        }
        val existingNames = fileDao.namesInFolder(targetFolderId).toMutableList()
        val toMove = mutableListOf<String>()
        val skipped = mutableListOf<String>()
        for (source in fileDao.byIds(ids)) {
            if (source.folderId == targetFolderId) {
                // Already in the target: not a conflict and not a move.
                skipped += source.id
                continue
            }
            val conflicts = existingNames.any { it.equals(source.name, ignoreCase = true) }
            when (if (conflicts) choices[source.id] ?: ConflictChoice.KEEP_BOTH else null) {
                ConflictChoice.SKIP -> skipped += source.id

                ConflictChoice.REPLACE -> {
                    trashSameNameIn(targetFolderId, source.name, excluding = source.id)
                    toMove += source.id
                    existingNames.add(source.name)
                }

                ConflictChoice.KEEP_BOTH -> {
                    val name = FileNameUtils.uniqueName(source.name) { candidate ->
                        existingNames.any { it.equals(candidate, ignoreCase = true) }
                    }
                    if (name != source.name) fileDao.upsert(source.copy(name = name))
                    toMove += source.id
                    existingNames.add(name)
                }

                null -> {
                    toMove += source.id
                    existingNames.add(source.name)
                }
            }
        }
        if (toMove.isNotEmpty()) {
            fileDao.move(toMove, targetFolderId, System.currentTimeMillis())
            markFilesDirty(toMove)
        }
        return AppResult.Success(SettledMove(movedIds = toMove, skippedIds = skipped))
    }

    /** Replace semantics (§3.3): live items in [folderId] already wearing [name] go to Trash. */
    private suspend fun trashSameNameIn(folderId: String?, name: String, excluding: String) {
        val victims = fileDao.liveInFolderByName(folderId, name, excluding)
        if (victims.isEmpty()) return
        val victimIds = victims.map { it.id }
        fileDao.moveToTrash(victimIds, System.currentTimeMillis())
        markFilesDirty(victimIds)
    }

    override suspend fun copyFiles(
        ids: List<String>,
        targetFolderId: String?
    ): AppResult<Int> =
        when (val result = copyFilesWithConflicts(ids, targetFolderId, emptyMap())) {
            is AppResult.Success -> AppResult.Success(result.value.copiedIds.size)
            is AppResult.Failure -> result
        }

    override suspend fun copyFilesWithConflicts(
        ids: List<String>,
        targetFolderId: String?,
        choices: Map<String, ConflictChoice>
    ): AppResult<SettledCopy> {
        if (targetFolderId != null && folderDao.byId(targetFolderId) == null) {
            return AppResult.Failure(AppError.NotFound)
        }
        val existingNames = fileDao.namesInFolder(targetFolderId).toMutableList()
        val copiedIds = mutableListOf<String>()
        val skippedIds = mutableListOf<String>()
        var lastError: AppError? = null

        for (source in fileDao.byIds(ids)) {
            val choice = choices[source.id]
            if (choice == ConflictChoice.SKIP) {
                skippedIds += source.id
                continue
            }
            val name = if (choice == ConflictChoice.REPLACE) {
                trashSameNameIn(targetFolderId, source.name, excluding = source.id)
                source.name
            } else {
                FileNameUtils.uniqueName(source.name) { candidate ->
                    existingNames.any { it.equals(candidate, ignoreCase = true) }
                }
            }
            val now = System.currentTimeMillis()
            val copy = source.copy(
                id = UUID.randomUUID().toString(),
                folderId = targetFolderId,
                name = name,
                chatId = null,
                messageId = null,
                remoteFileId = null,
                remoteUniqueId = null,
                backupState = BackupState.NONE,
                localPath = duplicateLocalCopy(source.localPath, name),
                trashedAt = null,
                preTrashFolderId = null,
                addedAt = now,
                modifiedAt = now
            )

            val remoteFileId = source.remoteFileId
            val sourceChatId = source.chatId
            if (remoteFileId != null && sourceChatId != null) {
                when (val result = copyRemote(copy, remoteFileId, sourceChatId)) {
                    is AppResult.Success -> {
                        fileDao.upsert(result.value)
                        existingNames.add(name)
                        copiedIds += copy.id
                    }

                    is AppResult.Failure -> lastError = result.error
                }
            } else {
                fileDao.upsert(copy)
                existingNames.add(name)
                copiedIds += copy.id
            }
        }
        return if (copiedIds.isEmpty() && skippedIds.isEmpty() && lastError != null) {
            AppResult.Failure(lastError)
        } else {
            AppResult.Success(SettledCopy(copiedIds = copiedIds, skippedIds = skippedIds))
        }
    }

    private suspend fun copyRemote(
        copy: FileEntity,
        remoteFileId: String,
        chatId: Long
    ): AppResult<FileEntity> = try {
        val manifest = RemoteFileManifest(
            fileId = copy.id,
            name = copy.name,
            folderPath = folderPathResolver.pathOf(copy.folderId),
            folderId = copy.folderId,
            mimeType = copy.mimeType,
            sizeBytes = copy.sizeBytes,
            contentHash = copy.contentHash,
            hidden = copy.isHidden,
            archived = copy.isArchived,
            favorite = copy.isFavorite,
            encrypted = copy.isEncrypted,
            createdAt = copy.createdAt,
            modifiedAt = copy.modifiedAt,
            width = copy.width,
            height = copy.height,
            durationMs = copy.durationMs
        )
        val document = telegramClient.copyDocument(
            chatId = chatId,
            remoteFileId = remoteFileId,
            fileName = if (copy.isEncrypted) "${copy.id}.tde" else copy.name,
            mimeType = if (copy.isEncrypted) "application/octet-stream" else copy.mimeType,
            caption = manifestCodec.encode(manifest, copy.isEncrypted)
        )
        AppResult.Success(
            copy.copy(
                chatId = document.chatId,
                messageId = document.messageId,
                remoteFileId = document.remoteFileId,
                remoteUniqueId = document.uniqueFileId,
                backupState = BackupState.BACKED_UP
            )
        )
    } catch (e: TelegramException) {
        AppResult.Failure(
            if (e.isRateLimit) AppError.RateLimited(e.retryAfterSeconds ?: 0)
            else AppError.TelegramError(e.code, e.message)
        )
    }

    private fun duplicateLocalCopy(sourcePath: String?, name: String): String? {
        val source = sourcePath?.let(::File)?.takeIf { it.exists() } ?: return null
        val target = File(source.parentFile, name)
        return runCatching { source.copyTo(target, overwrite = false).absolutePath }
            .getOrNull()
    }

    override suspend fun moveFolder(id: String, targetParentId: String?): AppResult<Unit> {
        if (FolderCycleCheck.createsCycle(id, targetParentId, ancestorsOf(targetParentId))) {
            return AppResult.Failure(
                AppError.FolderInsideItself
            )
        }
        folderDao.move(id, targetParentId, System.currentTimeMillis())
        // vc253: folder record + folders index only, zero descendant
        // caption rewrites (see renameFolder).
        markFolderStateDirty()
        return AppResult.Success(Unit)
    }

    override fun observeReclaimableBytes(): Flow<Long> =
        activeChannel.observe().flatMapLatest { chatId ->
            fileDao.observeReclaimableBytes(chatId)
        }

    override suspend fun freeUpSpace(): AppResult<LocalCleanup> =
        deleteLocalCopy(fileDao.reclaimableFileIds(activeChannel.id()))

    private suspend fun ancestorsOf(folderId: String?): List<String> {
        val chain = mutableListOf<String>()
        var cursor = folderId
        var guard = 0
        while (cursor != null && guard++ < MAX_FOLDER_DEPTH) {
            chain += cursor
            cursor = folderDao.byId(cursor)?.parentId
        }
        return chain
    }

    private suspend fun markFilesDirty(ids: List<String>) {
        if (ids.isEmpty()) return
        ids.chunked(SQL_BATCH).forEach { fileDao.markPendingPublish(it) }
        publishScheduler.kick()
    }

    private suspend fun markFolderStateDirty() {
        folderDao.markPendingPublish()
        publishScheduler.kick()
    }

    override suspend fun setFilesAvailableOffline(ids: List<String>, available: Boolean) {
        fileDao.setAvailableOffline(ids, available)
    }

    override suspend fun setFolderAvailableOffline(id: String, available: Boolean) {
        folderDao.setAvailableOffline(id, available)
    }

    override suspend fun setFilesFavorite(ids: List<String>, favorite: Boolean) {
        fileDao.setFavorite(ids, favorite)
        markFilesDirty(ids)
    }

    override suspend fun setFilesHidden(ids: List<String>, hidden: Boolean) {
        fileDao.setHidden(ids, hidden)
        markFilesDirty(ids)
    }

    override suspend fun setFilesArchived(ids: List<String>, archived: Boolean) {
        fileDao.setArchived(ids, archived)
        markFilesDirty(ids)
    }

    override suspend fun setFolderFavorite(id: String, favorite: Boolean) {
        folderDao.setFavorite(id, favorite, System.currentTimeMillis())
        markFolderStateDirty()
    }

    override suspend fun setFolderHidden(id: String, hidden: Boolean) {
        folderDao.setHidden(id, hidden, System.currentTimeMillis())
        markFolderStateDirty()
    }

    override suspend fun setFolderArchived(id: String, archived: Boolean) {
        folderDao.setArchived(id, archived, System.currentTimeMillis())
        markFolderStateDirty()
    }

    override suspend fun importLocalFile(
        localPath: String,
        folderId: String?,
        displayName: String?
    ): AppResult<DriveFile> = importLocalFileInternal(localPath, folderId, displayName, asNew = false)

    override suspend fun importLocalFileAsNew(
        localPath: String,
        folderId: String?,
        displayName: String?
    ): AppResult<DriveFile> = importLocalFileInternal(localPath, folderId, displayName, asNew = true)

    private suspend fun importLocalFileInternal(
        localPath: String,
        folderId: String?,
        displayName: String?,
        asNew: Boolean
    ): AppResult<DriveFile> {
        val source = File(localPath)
        if (!source.exists() || !source.isFile) return AppResult.Failure(AppError.NotFound)
        if (!asNew) {
            fileDao.byLocalPath(localPath, activeChannel.id())
                ?.takeIf { it.trashedAt == null }?.let {
                    return AppResult.Success(it.toDomain())
                }
            reviveTrashedCopy(localPath) { folderId }?.let {
                return AppResult.Success(it)
            }
        }

        val name = displayName ?: source.name
        val mime = MimeTypes.fromFileName(name)
        val now = System.currentTimeMillis()
        val entity = FileEntity(
            id = UUID.randomUUID().toString(),
            chatId = activeChannel.id(),
            folderId = folderId,
            name = name,
            sizeBytes = source.length(),
            mimeType = mime,
            category = FileCategory.fromMimeType(mime),
            localPath = source.absolutePath,
            contentHash = null,
            messageId = null,
            remoteFileId = null,
            remoteUniqueId = null,
            backupState = BackupState.NONE,
            createdAt = source.lastModified().takeIf { it > 0 } ?: now,
            modifiedAt = source.lastModified().takeIf { it > 0 } ?: now,
            addedAt = now
        )
        fileDao.upsert(entity)
        return AppResult.Success(entity.toDomain())
    }

    override fun observeFilesByIds(ids: List<String>): Flow<List<DriveFile>> =
        fileDao.observeByIds(ids).map { rows -> rows.map { it.toDomain() } }

    override fun observeSelectionTotals(
        fileIds: List<String>,
        folderIds: List<String>
    ): Flow<SelectionTotals> =
        if (fileIds.isEmpty() && folderIds.isEmpty()) {
            flowOf(SelectionTotals())
        } else {
            // Sentinel instead of an empty IN list (Room/SQLite).
            fileDao.observeSelectionTotals(
                fileIds.ifEmpty { listOf("") },
                folderIds.ifEmpty { listOf("") }
            ).map { SelectionTotals(it.fileCount, it.totalBytes) }
        }

    override suspend fun selectionProperties(
        fileIds: List<String>,
        folderIds: List<String>
    ): SelectionProperties {
        if (fileIds.isEmpty() && folderIds.isEmpty()) {
            return SelectionProperties()
        }
        val rows = fileDao.selectionPropertyFiles(
            fileIds.ifEmpty { listOf("") },
            folderIds.ifEmpty { listOf("") }
        )
        val folderCount = if (folderIds.isEmpty()) {
            0
        } else {
            fileDao.selectionPropertyFolderCount(folderIds)
        }
        return selectionPropertiesOf(
            rows.map {
                SelectionPropertyFile(it.name, it.sizeBytes, it.category, it.mimeType)
            },
            folderCount = folderCount
        )
    }

    override fun observeTrashedSelectionTotals(
        fileIds: List<String>,
        folderIds: List<String>
    ): Flow<SelectionTotals> =
        if (fileIds.isEmpty() && folderIds.isEmpty()) {
            flowOf(SelectionTotals())
        } else {
            // Sentinel instead of an empty IN list (Room/SQLite).
            fileDao.observeTrashedSelectionTotals(
                fileIds.ifEmpty { listOf("") },
                folderIds.ifEmpty { listOf("") }
            ).map { SelectionTotals(it.fileCount, it.totalBytes) }
        }

    override suspend fun trashedSelectionProperties(
        fileIds: List<String>,
        folderIds: List<String>
    ): SelectionProperties {
        if (fileIds.isEmpty() && folderIds.isEmpty()) {
            return SelectionProperties()
        }
        val rows = fileDao.trashedSelectionPropertyFiles(
            fileIds.ifEmpty { listOf("") },
            folderIds.ifEmpty { listOf("") }
        )
        val folderCount = if (folderIds.isEmpty()) {
            0
        } else {
            fileDao.trashedSelectionPropertyFolderCount(folderIds)
        }
        return selectionPropertiesOf(
            rows.map {
                SelectionPropertyFile(it.name, it.sizeBytes, it.category, it.mimeType)
            },
            folderCount = folderCount
        )
    }

    override fun observeLocalCopiesAllDrives(): Flow<List<DriveFile>> =
        fileDao.observeLocalCopiesAllDrives()
            .map { rows -> rows.map { it.toDomain() } }

    override suspend fun filesByIds(ids: List<String>): List<DriveFile> =
        fileDao.byIds(ids).map { it.toDomain() }

    override suspend fun reconcileLocalCopies(ids: List<String>) {
        fileDao.byIds(ids)
            .filter { entity -> entity.localPath?.let { !File(it).exists() } == true }
            .forEach { entity -> fileDao.setLocalPath(entity.id, null) }
    }

    override suspend fun saveNote(
        fileId: String?,
        folderId: String?,
        title: String,
        body: String
    ): AppResult<String> {
        val name = noteStore.fileName(title.ifBlank { fallbackTitle(body) })
        val existing = fileId?.let { fileDao.byId(it) }
        val file = noteStore.write(name, body, existing?.localPath)
        val now = System.currentTimeMillis()

        if (existing == null) {
            return when (val imported = importLocalFile(file.absolutePath, folderId, name)) {
                is AppResult.Success -> AppResult.Success(imported.value.id)
                is AppResult.Failure -> AppResult.Failure(imported.error)
            }
        }

        val chatId = existing.chatId
        val messageId = existing.messageId
        if (chatId != null && messageId != null) {
            runCatching { telegramClient.deleteMessages(chatId, listOf(messageId)) }
        }
        fileDao.upsert(
            existing.copy(
                name = name,
                localPath = file.absolutePath,
                sizeBytes = file.length(),
                contentHash = null,
                messageId = null,
                remoteFileId = null,
                remoteUniqueId = null,
                backupState = BackupState.NONE,
                modifiedAt = now
            )
        )
        return AppResult.Success(existing.id)
    }

    override suspend fun linkPreview(url: String): LinkMetadata? {
        if (!settingsRepository.preferences.first().linkPreviews) return null
        return telegramClient.linkPreview(url, withImage = true)
    }

    override suspend fun readNote(fileId: String): AppResult<String> {
        val entity = fileDao.byId(fileId) ?: return AppResult.Failure(AppError.NotFound)
        entity.localPath?.let(noteStore::read)?.let { return AppResult.Success(it) }
        val fetched = fetchNoteBody(entity) ?: return AppResult.Failure(AppError.NoRemoteCopy)
        return AppResult.Success(fetched)
    }

    private suspend fun fetchNoteBody(entity: FileEntity): String? {
        val remoteFileId = entity.remoteFileId ?: return null
        var downloaded: String? = null
        telegramClient.downloadDocument(remoteFileId).collect { event ->
            if (event is TelegramDownloadEvent.Completed) downloaded = event.localPath
        }
        val source = downloaded?.let(::File)?.takeIf { it.exists() } ?: return null

        val target = File(source.parentFile, "note-${entity.id}.tmp")
        val body = runCatching {
            if (entity.isEncrypted) {
                val key = wrappedKeyRepository.get(CryptoKeys.CONTENT) ?: return null
                source.inputStream().buffered().use { input ->
                    target.outputStream().buffered().use { output ->
                        streamCrypto.decryptStream(key, input, output)
                    }
                }
                target.readText()
            } else {
                source.readText()
            }
        }.getOrNull()
        target.delete()
        return body
    }

    private fun fallbackTitle(body: String): String {
        val trimmed = body.trim()
        val firstLine = trimmed.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().trim()
        val single = trimmed.lineSequence().count { it.isNotBlank() } == 1
        if (single && firstLine.startsWith("http", ignoreCase = true)) {
            runCatching { URI(firstLine).host }.getOrNull()
                ?.removePrefix("www.")
                ?.takeIf { it.isNotEmpty() }
                ?.let { return it }
        }
        return Markdown.plain(firstLine).take(NOTE_TITLE_LIMIT)
    }

    override suspend fun findDuplicate(localPath: String): DriveFile? {
        val source = File(localPath)
        if (!source.exists() || !source.isFile) return null

        // Rows without a remote copy do not count, so an interrupted upload can be retried.
        fileDao.byLocalPath(source.absolutePath, activeChannel.id())
            ?.takeIf { it.trashedAt == null && it.messageId != null }
            ?.let { return it.toDomain() }

        val candidates = fileDao.liveMatchesBySize(source.length(), activeChannel.id())
        if (candidates.isEmpty()) return null

        val localHash = Hashing.sha256(source) ?: return null
        return candidates.firstOrNull { it.contentHash == localHash }?.toDomain()
    }

    override suspend fun duplicateMatch(localPath: String): DuplicateMatch? {
        val source = File(localPath)
        if (!source.exists() || !source.isFile || source.length() == 0L) return null
        findDuplicate(localPath)?.let { existing ->
            return DuplicateMatch(
                existing = existing,
                locationPath = locationLabel(existing.folderId, trashed = false),
                trashed = false
            )
        }
        val trashedCandidates = fileDao.trashedMatches(
            source.name, source.length(), activeChannel.id()
        )
        if (trashedCandidates.isEmpty()) return null
        val localHash = Hashing.sha256(source) ?: return null
        val match = trashedCandidates.firstOrNull { it.contentHash == localHash }
            ?: return null
        return DuplicateMatch(
            existing = match.toDomain(),
            locationPath = locationLabel(
                match.folderId ?: match.preTrashFolderId, trashed = true
            ),
            trashed = true
        )
    }

    private suspend fun locationLabel(folderId: String?, trashed: Boolean): String {
        val path = folderPathResolver.pathOf(folderId)
            .replace("/", " / ")
            .ifBlank { "Drive root" }
        return if (trashed) "Trash / $path" else path
    }

    override suspend fun reviveTrashedCopy(
        localPath: String,
        folderId: suspend () -> String?
    ): DriveFile? {
        val source = File(localPath)
        if (!source.exists() || !source.isFile) return null

        val candidates = fileDao.trashedMatches(
            source.name,
            source.length(),
            activeChannel.id()
        )
        if (candidates.isEmpty()) return null

        val localHash = Hashing.sha256(source) ?: return null
        val match = candidates.firstOrNull { it.contentHash == localHash } ?: return null

        val now = System.currentTimeMillis()
        fileDao.restoreFromTrash(listOf(match.id))
        fileDao.move(listOf(match.id), folderId(), now)
        fileDao.setLocalPath(match.id, source.absolutePath)
        markFilesDirty(listOf(match.id))
        return fileDao.byId(match.id)?.toDomain()
    }

    override suspend fun deleteLocalCopy(ids: List<String>): AppResult<LocalCleanup> {
        val kept = fileDao.keptOfflineIds(ids).toSet()
        val candidates = fileDao.byIds(ids - kept).filter { entity ->
            entity.localPath != null &&
                    entity.messageId != null &&
                    entity.backupState == BackupState.BACKED_UP
        }
        if (candidates.isEmpty()) {
            return AppResult.Success(LocalCleanup(0, keptOffline = kept.size))
        }

        val cleanup = localCopyDeleter.delete(candidates.mapNotNull { it.localPath })
        if (cleanup.consentRequest != null) return AppResult.Success(cleanup)

        var cleared = 0
        for (entity in candidates) {
            val path = entity.localPath ?: continue
            if (localCopyDeleter.isGone(path)) {
                fileDao.setLocalPath(entity.id, null)
                cleared++
            }
        }
        return AppResult.Success(LocalCleanup(cleared, keptOffline = kept.size))
    }

    companion object {
        private const val MAX_FOLDER_DEPTH = 64
        private const val SQL_BATCH = 500
        private const val FOLDER_SEARCH_LIMIT = 200
        private const val DECORATION_QUIET_MS = 300L
        private const val NOTE_TITLE_LIMIT = 60
    }

    private fun escapeLike(value: String): String =
        value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}
