package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.core.files.StorageInspector
import com.drdisagree.teledrive.core.media.ThumbnailMemoryCache
import com.drdisagree.teledrive.core.media.ThumbnailQueueProgress
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.data.local.dao.CacheDao
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.FolderDao
import com.drdisagree.teledrive.data.local.dao.ThumbnailDao
import com.drdisagree.teledrive.data.local.dao.ThumbnailJobDao
import com.drdisagree.teledrive.data.local.dao.ThumbnailPolicyDao
import com.drdisagree.teledrive.data.local.entity.CacheEntryType
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.data.local.entity.ThumbnailJobEntity
import com.drdisagree.teledrive.data.local.entity.ThumbnailPolicyEntity
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.ThumbnailPolicy
import com.drdisagree.teledrive.domain.repository.CacheEntryUsage
import com.drdisagree.teledrive.domain.repository.CacheFolderUsage
import com.drdisagree.teledrive.domain.repository.CacheManagerSummary
import com.drdisagree.teledrive.domain.repository.CacheRemovalResult
import com.drdisagree.teledrive.domain.repository.CacheRepository
import com.drdisagree.teledrive.domain.repository.CacheStats
import com.drdisagree.teledrive.domain.repository.ThumbnailEnqueueResult
import com.drdisagree.teledrive.domain.repository.ThumbnailFileUsage
import com.drdisagree.teledrive.domain.repository.ThumbnailFolderUsage
import com.drdisagree.teledrive.domain.repository.ThumbnailManagerSummary
import com.drdisagree.teledrive.domain.repository.ThumbnailQueueItem
import com.drdisagree.teledrive.domain.repository.ThumbnailTargetType
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

class CacheRepositoryImpl(
    private val storagePaths: AppStoragePaths,
    private val telegramClient: TelegramClient,
    private val cacheDao: CacheDao,
    private val thumbnailDao: ThumbnailDao,
    private val storageInspector: StorageInspector,
    private val thumbnailMemoryCache: ThumbnailMemoryCache,
    private val fileDao: FileDao,
    private val folderDao: FolderDao,
    private val thumbnailJobDao: ThumbnailJobDao,
    private val thumbnailPolicyDao: ThumbnailPolicyDao
) : CacheRepository {

    private val stats = MutableStateFlow(CacheStats(0, 0, 0, 0, 0))

    override fun observeStats(): Flow<CacheStats> = stats

    override suspend fun refreshStats() {
        stats.value = CacheStats(
            thumbnailBytes = thumbnailDao.totalSizeBytes(),
            previewBytes = cacheDao.sizeByType(CacheEntryType.PREVIEW),
            streamBytes = cacheDao.sizeByType(CacheEntryType.STREAM),
            tempBytes = cacheDao.sizeByType(CacheEntryType.TEMP) + stagingSize() + partSize(),
            tdlibBytes = storageInspector.directorySize(tdlibFilesDir())
        )
    }

    override suspend fun clearThumbnails() {
        thumbnailDir().deleteRecursively()
        thumbnailDao.deleteAll()
        thumbnailMemoryCache.clear()
        refreshStats()
    }

    override suspend fun clearLinkThumbnails() {
        for (thumbnail in thumbnailDao.textFileThumbnails()) {
            File(thumbnail.path).delete()
            thumbnailDao.delete(thumbnail.fileId)
            thumbnailMemoryCache.remove(thumbnail.fileId)
        }
        refreshStats()
    }

    override suspend fun clearTemp() {
        clearType(CacheEntryType.TEMP)
        stagingDir().deleteRecursively()
        assemblyDir().deleteRecursively()
        refreshStats()
    }

    override suspend fun clearAll() {
        clearThumbnails()
        clearType(CacheEntryType.PREVIEW)
        clearType(CacheEntryType.STREAM)
        clearTemp()
        runCatching { telegramClient.clearDownloadedFiles() }
            .onFailure { SafeLog.w(TAG, "Clearing Telegram's downloads failed", it) }
        refreshStats()
    }

    override suspend fun enforceLimit(maxBytes: Long) {
        refreshStats()
        var total = stats.value.totalBytes
        if (total <= maxBytes) return

        while (total > maxBytes) {
            val victims = cacheDao.leastRecentlyUsed(32)
            if (victims.isEmpty()) break
            for (victim in victims) {
                File(victim.path).delete()
                cacheDao.delete(victim.path)
                total -= victim.sizeBytes
                if (total <= maxBytes) break
            }
        }

        while (total > maxBytes) {
            val victims = thumbnailDao.leastRecentlyUsed(64)
            if (victims.isEmpty()) break
            for (victim in victims) {
                File(victim.path).delete()
                thumbnailDao.delete(victim.fileId)
                total -= victim.sizeBytes
                if (total <= maxBytes) break
            }
        }
        refreshStats()
    }

    // ---- Cache manager (parity item 34) ----
    // Inventories are computed from the existing cache/thumbnail tables
    // plus the file/folder index; no schema change. Personal-library
    // scale makes in-memory aggregation exact and simple.

    override suspend fun cacheManagerSummary(): CacheManagerSummary {
        val entries = cacheDao.all()
        val thumbnails = thumbnailDao.all()
        val tracked = entries.sumOf { it.sizeBytes } + thumbnails.sumOf { it.sizeBytes }
        val onDisk = storageInspector.directorySize(storagePaths.cacheDir) +
            (storagePaths.externalCacheDir?.let { storageInspector.directorySize(it) } ?: 0L)
        return CacheManagerSummary(
            totalBytes = maxOf(tracked, onDisk),
            entryCount = entries.size,
            previewBytes = entries.filter { it.type == CacheEntryType.PREVIEW }
                .sumOf { it.sizeBytes },
            streamBytes = entries.filter { it.type == CacheEntryType.STREAM }
                .sumOf { it.sizeBytes },
            tempBytes = entries.filter { it.type == CacheEntryType.TEMP }
                .sumOf { it.sizeBytes },
            thumbnailBytes = thumbnails.sumOf { it.sizeBytes },
            thumbnailEntries = thumbnails.size,
            untrackedBytes = (onDisk - tracked).coerceAtLeast(0L)
        )
    }

    override suspend fun cacheFolders(
        parentId: String?,
        sortOrder: String,
        typeFilter: String
    ): List<CacheFolderUsage> {
        val folders = folderDao.allFoldersAnyOwner().filter { it.trashedAt == null }
        val filesById = fileDao.allFiles().associateBy { it.id }
        // (fileId, sizeBytes, createdAt) for the active chip, thumbnails included.
        val owned: List<Triple<String?, Long, Long>> = buildList {
            if (typeFilter == "ALL" || typeFilter != "THUMBNAIL") {
                cacheDao.all()
                    .filter { typeFilter == "ALL" || it.type.name == typeFilter }
                    .forEach { add(Triple(it.fileId, it.sizeBytes, it.createdAt)) }
            }
            if (typeFilter == "ALL" || typeFilter == "THUMBNAIL") {
                thumbnailDao.all().forEach {
                    add(Triple(it.fileId, it.sizeBytes, it.generatedAt))
                }
            }
        }
        val children = folders.filter { it.parentId == parentId }
        val usages = children.map { folder ->
            val subtree = subtreeFolderIds(folder.id, folders)
            val mine = owned.filter { (fileId, _, _) ->
                val file = fileId?.let(filesById::get)
                file != null && effectiveFolderId(file) in subtree
            }
            CacheFolderUsage(
                id = folder.id,
                name = folder.name,
                parentId = folder.parentId,
                totalBytes = mine.sumOf { it.second },
                entryCount = mine.size,
                newestAt = mine.maxOfOrNull { it.third } ?: 0L
            )
        }.filter { typeFilter == "ALL" || it.entryCount > 0 }
        // Every sort the UI offers must order the folders too —
        // NEWEST/OLDEST used to fall through to largest, so the
        // folder rows never moved and the sort looked dead.
        return when (sortOrder) {
            "SMALLEST" -> usages.sortedBy { it.totalBytes }
            "NEWEST" -> usages.sortedByDescending { it.newestAt }
            "OLDEST" -> usages.sortedBy { it.newestAt }
            "NAME_ASC" -> usages.sortedBy { it.name.lowercase() }
            "NAME_DESC" -> usages.sortedByDescending { it.name.lowercase() }
            else -> usages.sortedByDescending { it.totalBytes }
        }
    }

    override suspend fun cacheEntries(
        folderId: String?,
        offset: Int,
        limit: Int,
        typeFilter: String,
        searchQuery: String,
        sortOrder: String
    ): List<CacheEntryUsage> =
        matchingCacheEntries(folderId, typeFilter, searchQuery)
            .let { rows ->
                when (sortOrder) {
                    "SMALLEST" -> rows.sortedBy { it.sizeBytes }
                    "NEWEST" -> rows.sortedByDescending { it.createdAt }
                    "OLDEST" -> rows.sortedBy { it.createdAt }
                    "NAME_ASC" -> rows.sortedBy { it.name.lowercase() }
                    "NAME_DESC" -> rows.sortedByDescending { it.name.lowercase() }
                    else -> rows.sortedByDescending { it.sizeBytes }
                }
            }
            .drop(offset.coerceAtLeast(0))
            .take(limit.coerceAtLeast(0))

    override suspend fun cacheEntryPathsMatching(
        folderId: String?,
        typeFilter: String,
        searchQuery: String
    ): List<String> = matchingCacheEntries(folderId, typeFilter, searchQuery).map { it.path }

    override suspend fun cacheEntryPathsInFolderTree(
        folderId: String,
        typeFilter: String,
        searchQuery: String
    ): List<String> {
        val folders = folderDao.allFoldersAnyOwner()
        val subtree = subtreeFolderIds(folderId, folders)
        val filesById = fileDao.allFiles().associateBy { it.id }
        fun inTree(fileId: String?, path: String): Boolean {
            val file = fileId?.let(filesById::get) ?: return false
            if (effectiveFolderId(file) !in subtree) return false
            return searchQuery.isBlank() ||
                file.name.contains(searchQuery, ignoreCase = true) ||
                File(path).name.contains(searchQuery, ignoreCase = true)
        }
        return buildList {
            if (typeFilter == "ALL" || typeFilter != "THUMBNAIL") {
                cacheDao.all()
                    .filter { typeFilter == "ALL" || it.type.name == typeFilter }
                    .filter { inTree(it.fileId, it.path) }
                    .forEach { add(it.path) }
            }
            if (typeFilter == "ALL" || typeFilter == "THUMBNAIL") {
                thumbnailDao.all()
                    .filter { inTree(it.fileId, it.path) }
                    .forEach { add(it.path) }
            }
        }
    }

    override suspend fun removeCacheEntries(paths: List<String>): CacheRemovalResult {
        var removed = 0
        var bytes = 0L
        val byPath = cacheDao.all().associateBy { it.path }
        val thumbnailsByPath = thumbnailDao.all().associateBy { it.path }
        for (path in paths.distinct()) {
            val entry = byPath[path]
            if (entry != null) {
                File(entry.path).delete()
                cacheDao.delete(entry.path)
                removed++
                bytes += entry.sizeBytes
                continue
            }
            // Thumbnail rows ride the same selection; removing one drops
            // the cached preview only, never the original file.
            val thumbnail = thumbnailsByPath[path] ?: continue
            File(thumbnail.path).delete()
            thumbnailDao.delete(thumbnail.fileId)
            thumbnailMemoryCache.remove(thumbnail.fileId)
            removed++
            bytes += thumbnail.sizeBytes
        }
        refreshStats()
        return CacheRemovalResult(removed, bytes)
    }

    override suspend fun clearUntrackedCache() {
        val tracked = cacheDao.all().map { File(it.path).absolutePath }.toSet() +
            thumbnailDao.all().map { File(it.path).absolutePath }.toSet()
        for (root in listOfNotNull(storagePaths.cacheDir, storagePaths.externalCacheDir)) {
            if (!root.exists()) continue
            root.walkBottomUp().forEach { file ->
                if (file.isFile && file.absolutePath !in tracked) file.delete()
            }
        }
        refreshStats()
    }

    private suspend fun matchingCacheEntries(
        folderId: String?,
        typeFilter: String,
        searchQuery: String
    ): List<CacheEntryUsage> {
        val folders = folderDao.allFoldersAnyOwner()
        val foldersById = folders.associateBy { it.id }
        val filesById = fileDao.allFiles().associateBy { it.id }
        val cacheRows = if (typeFilter == "THUMBNAIL") {
            emptyList()
        } else {
            cacheDao.all()
                .filter { typeFilter == "ALL" || it.type.name == typeFilter }
        }
        val thumbnailRows = if (typeFilter == "ALL" || typeFilter == "THUMBNAIL") {
            thumbnailDao.all().map { thumbnail ->
                val file = filesById[thumbnail.fileId]
                CacheEntryUsage(
                    path = thumbnail.path,
                    fileId = thumbnail.fileId,
                    type = "THUMBNAIL",
                    sizeBytes = thumbnail.sizeBytes,
                    encrypted = thumbnail.encrypted,
                    createdAt = thumbnail.generatedAt,
                    lastAccessAt = thumbnail.lastAccessAt,
                    name = file?.name ?: File(thumbnail.path).name,
                    mimeType = file?.mimeType ?: "",
                    category = file?.category?.name ?: "",
                    folderId = file?.let(::effectiveFolderId),
                    folderPath = file?.let {
                        folderPath(effectiveFolderId(it), foldersById)
                    } ?: ""
                )
            }
        } else {
            emptyList()
        }
        return (cacheRows.map { entry ->
                val file = entry.fileId?.let(filesById::get)
                CacheEntryUsage(
                    path = entry.path,
                    fileId = entry.fileId,
                    type = entry.type.name,
                    sizeBytes = entry.sizeBytes,
                    encrypted = entry.encrypted,
                    createdAt = entry.createdAt,
                    lastAccessAt = entry.lastAccessAt,
                    name = file?.name ?: File(entry.path).name,
                    mimeType = file?.mimeType ?: "",
                    category = file?.category?.name ?: "",
                    folderId = file?.let(::effectiveFolderId),
                    folderPath = file?.let {
                        folderPath(effectiveFolderId(it), foldersById)
                    } ?: ""
                )
            } + thumbnailRows)
            .filter { row ->
                // A search looks everywhere; browsing stays in the folder.
                if (searchQuery.isNotBlank()) {
                    row.name.contains(searchQuery, ignoreCase = true) ||
                        row.folderPath.contains(searchQuery, ignoreCase = true)
                } else {
                    row.folderId == folderId
                }
            }
    }

    // ---- Thumbnail manager + queue (parity item 33) ----
    // v2 generates thumbnails on demand when browsing; the durable
    // queue/policy tables from the modified line are the substrate.
    // "Generate" therefore records explicit forced jobs (and the queue
    // view manages them); browsing still materialises previews.

    override suspend fun thumbnailManagerSummary(): ThumbnailManagerSummary {
        val thumbnails = thumbnailDao.all()
        val filesById = fileDao.allFiles().associateBy { it.id }
        val unfiled = thumbnails.filter {
            val file = filesById[it.fileId]
            file != null && effectiveFolderId(file) == null
        }
        val orphaned = thumbnails.filter { it.fileId !in filesById }
        val cachedIds = thumbnails.mapTo(HashSet()) { it.fileId }
        val missing = filesById.values.count { file ->
            file.trashedAt == null && isThumbnailEligible(file) &&
                file.id !in cachedIds
        }
        return ThumbnailManagerSummary(
            totalBytes = thumbnails.sumOf { it.sizeBytes },
            cachedFiles = thumbnails.size,
            pendingJobs = thumbnailJobDao.count(),
            unfiledBytes = unfiled.sumOf { it.sizeBytes },
            unfiledCachedFiles = unfiled.size,
            orphanedBytes = orphaned.sumOf { it.sizeBytes },
            orphanedCachedFiles = orphaned.size,
            missingFiles = missing
        )
    }

    override suspend fun thumbnailFolders(
        parentId: String?,
        sortOrder: String
    ): List<ThumbnailFolderUsage> {
        val folders = folderDao.allFoldersAnyOwner().filter { it.trashedAt == null }
        val foldersById = folders.associateBy { it.id }
        val files = fileDao.allFiles().filter { it.trashedAt == null && isThumbnailEligible(it) }
        val thumbnailsById = thumbnailDao.all().associateBy { it.fileId }
        // A24: aggregate by walking each file's ancestor chain once
        // instead of rebuilding every folder's subtree and rescanning
        // all files per folder (quadratic in folders x files).
        class Agg {
            var eligible = 0
            var generated = 0
            var bytes = 0L
            var directEligible = 0
            var directGenerated = 0
            var directBytes = 0L
        }
        val aggregates = HashMap<String, Agg>()
        for (file in files) {
            val thumbnail = thumbnailsById[file.id]
            var current = effectiveFolderId(file)?.let(foldersById::get)
            var direct = true
            while (current != null) {
                val agg = aggregates.getOrPut(current.id) { Agg() }
                agg.eligible++
                if (thumbnail != null) {
                    agg.generated++
                    agg.bytes += thumbnail.sizeBytes
                }
                if (direct) {
                    agg.directEligible++
                    if (thumbnail != null) {
                        agg.directGenerated++
                        agg.directBytes += thumbnail.sizeBytes
                    }
                }
                direct = false
                current = current.parentId?.let(foldersById::get)
            }
        }
        val folderPolicies = thumbnailPolicyDao.allPolicies()
            .filter { it.targetType == "FOLDER" }
            .associate { it.targetId to it.policy }
        fun policyOf(folderId: String): ThumbnailPolicy =
            parsePolicy(folderPolicies[folderId]) ?: ThumbnailPolicy.INHERIT
        fun effectiveOf(folder: FolderEntity): ThumbnailPolicy {
            var current: FolderEntity? = folder
            while (current != null) {
                parsePolicy(folderPolicies[current.id])?.let { return it }
                current = current.parentId?.let(foldersById::get)
            }
            return ThumbnailPolicy.MANUAL_ONLY
        }
        val usages = folders.filter { it.parentId == parentId }.map { folder ->
            val agg = aggregates[folder.id] ?: Agg()
            ThumbnailFolderUsage(
                id = folder.id,
                name = folder.name,
                parentId = folder.parentId,
                totalBytes = agg.bytes,
                cachedFiles = agg.generated,
                directBytes = agg.directBytes,
                directCachedFiles = agg.directGenerated,
                eligibleFiles = agg.eligible,
                generatedFiles = agg.generated,
                missingFiles = agg.eligible - agg.generated,
                policy = policyOf(folder.id),
                effectivePolicy = effectiveOf(folder),
                isTrashed = folder.trashedAt != null
            )
        }
        return when (sortOrder) {
            "MOST_GENERATED" -> usages.sortedByDescending { it.generatedFiles }
            "CACHE_LARGEST" -> usages.sortedByDescending { it.totalBytes }
            "CACHE_SMALLEST" -> usages.sortedBy { it.totalBytes }
            "NAME_ASC" -> usages.sortedBy { it.name.lowercase() }
            "NAME_DESC" -> usages.sortedByDescending { it.name.lowercase() }
            "GENERATED_FIRST" -> usages.sortedByDescending { it.generatedFiles > 0 }
            "MISSING_FIRST" -> usages.sortedByDescending { it.missingFiles > 0 }
            else -> usages.sortedByDescending { it.missingFiles }
        }
    }

    override suspend fun thumbnailFiles(
        folderId: String?,
        offset: Int,
        limit: Int,
        cacheFilter: String,
        policyFilter: String,
        effectivePolicyFilter: String,
        searchQuery: String,
        sortOrder: String
    ): List<ThumbnailFileUsage> {
        val rows = matchingThumbnailFiles(
            folderId, cacheFilter, policyFilter, effectivePolicyFilter, searchQuery
        )
        val sorted = when (sortOrder) {
            "THUMBNAIL_SMALLEST" -> rows.sortedBy { it.thumbnailSizeBytes ?: Long.MAX_VALUE }
            "SOURCE_LARGEST" -> rows.sortedByDescending { it.fileSizeBytes }
            "SOURCE_SMALLEST" -> rows.sortedBy { it.fileSizeBytes }
            "GENERATED_NEWEST" -> rows.sortedByDescending { it.generatedAt ?: 0L }
            "LAST_VIEWED_OLDEST" -> rows.sortedBy { it.lastAccessAt ?: Long.MAX_VALUE }
            "NAME_ASC" -> rows.sortedBy { it.name.lowercase() }
            "NAME_DESC" -> rows.sortedByDescending { it.name.lowercase() }
            "GENERATED_FIRST" -> rows.sortedByDescending { it.isCached }
            "MISSING_FIRST" -> rows.sortedBy { it.isCached }
            else -> rows.sortedByDescending { it.thumbnailSizeBytes ?: -1L }
        }
        return sorted.drop(offset.coerceAtLeast(0)).take(limit.coerceAtLeast(0))
    }

    override suspend fun thumbnailFileIdsMatching(
        folderId: String?,
        cacheFilter: String,
        policyFilter: String,
        effectivePolicyFilter: String,
        searchQuery: String
    ): List<String> = matchingThumbnailFiles(
        folderId, cacheFilter, policyFilter, effectivePolicyFilter, searchQuery
    ).map { it.fileId }

    override suspend fun thumbnailAllMissingFileIds(): List<String> {
        val cached = thumbnailDao.all().map { it.fileId }.toSet()
        return fileDao.allFiles()
            .filter { it.trashedAt == null && isThumbnailEligible(it) && it.id !in cached }
            .map { it.id }
    }

    override suspend fun thumbnailFileIdsInFolderTree(
        folderId: String,
        cacheFilter: String,
        searchQuery: String
    ): List<String> {
        val folders = folderDao.allFoldersAnyOwner()
        val subtree = subtreeFolderIds(folderId, folders)
        val cached = thumbnailDao.all().map { it.fileId }.toSet()
        return fileDao.allFiles()
            .filter { file ->
                file.trashedAt == null && isThumbnailEligible(file) &&
                    effectiveFolderId(file) in subtree &&
                    (searchQuery.isBlank() ||
                        file.name.contains(searchQuery, ignoreCase = true)) &&
                    when (cacheFilter) {
                        "GENERATED" -> file.id in cached
                        "MISSING" -> file.id !in cached
                        else -> true
                    }
            }
            .map { it.id }
    }

    override suspend fun thumbnailFileIds(
        folderId: String?,
        offset: Int,
        limit: Int
    ): List<String> = fileDao.allFiles()
        .filter {
            it.trashedAt == null && isThumbnailEligible(it) &&
                effectiveFolderId(it) == folderId
        }
        .map { it.id }
        .drop(offset.coerceAtLeast(0))
        .take(limit.coerceAtLeast(0))

    override suspend fun setThumbnailPolicy(
        targetType: ThumbnailTargetType,
        targetId: String,
        policy: ThumbnailPolicy
    ) {
        if (policy == ThumbnailPolicy.INHERIT) {
            thumbnailPolicyDao.delete(targetType.name, targetId)
        } else {
            thumbnailPolicyDao.upsert(
                ThumbnailPolicyEntity(
                    targetType = targetType.name,
                    targetId = targetId,
                    policy = policy.name,
                    changedAt = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun setThumbnailPolicies(
        fileIds: List<String>,
        policy: ThumbnailPolicy
    ) {
        if (policy == ThumbnailPolicy.INHERIT) {
            fileIds.chunked(400).forEach { thumbnailPolicyDao.deleteFileOverrides(it) }
        } else {
            val now = System.currentTimeMillis()
            thumbnailPolicyDao.upsert(
                fileIds.map {
                    ThumbnailPolicyEntity("FILE", it, policy.name, now)
                }
            )
        }
    }

    override suspend fun thumbnailPolicy(
        targetType: ThumbnailTargetType,
        targetId: String
    ): ThumbnailPolicy = parsePolicy(
        thumbnailPolicyDao.policy(targetType.name, targetId)
    ) ?: ThumbnailPolicy.INHERIT

    override suspend fun generateThumbnail(fileId: String) {
        generateThumbnails(listOf(fileId))
    }

    override suspend fun generateThumbnails(
        fileIds: List<String>
    ): ThumbnailEnqueueResult {
        val cached = thumbnailDao.all().map { it.fileId }.toSet()
        val distinct = fileIds.distinct()
        val missing = distinct.filter { it !in cached }
        val alreadyGenerated = distinct.size - missing.size
        val duplicatesSkipped = fileIds.size - distinct.size
        if (missing.isEmpty()) {
            return ThumbnailEnqueueResult(
                alreadyGenerated = alreadyGenerated,
                duplicatesSkipped = duplicatesSkipped
            )
        }
        val already = missing.chunked(400)
            .flatMap { thumbnailJobDao.existingFileIds(it) }
            .toSet()
        val now = System.currentTimeMillis()
        // Only genuinely new jobs are inserted: re-enqueueing with
        // REPLACE used to reset attempts/backoff of jobs already
        // waiting, so a struggling file could retry forever at 0.
        thumbnailJobDao.enqueue(
            missing.filter { it !in already }
                .map { ThumbnailJobEntity(it, now, attempts = 0, force = true) }
        )
        return ThumbnailEnqueueResult(
            newlyQueued = missing.size - already.size,
            alreadyQueued = already.size,
            alreadyGenerated = alreadyGenerated,
            duplicatesSkipped = duplicatesSkipped
        )
    }

    override suspend fun generateFolderThumbnails(
        folderId: String?
    ): ThumbnailEnqueueResult {
        val folders = folderDao.allFoldersAnyOwner()
        val subtree = folderId?.let { subtreeFolderIds(it, folders) }
        val cached = thumbnailDao.all().map { it.fileId }.toSet()
        val missing = fileDao.allFiles()
            .filter { file ->
                file.trashedAt == null && isThumbnailEligible(file) &&
                    file.id !in cached &&
                    (if (subtree == null) {
                        effectiveFolderId(file) == null
                    } else {
                        effectiveFolderId(file) in subtree
                    })
            }
            .map { it.id }
        return generateThumbnails(missing)
    }

    override suspend fun generateAllThumbnails(): ThumbnailEnqueueResult =
        generateThumbnails(thumbnailAllMissingFileIds())

    override suspend fun thumbnailQueue(
        offset: Int,
        limit: Int,
        sortOrder: String
    ): List<ThumbnailQueueItem> {
        val foldersById = folderDao.allFoldersAnyOwner().associateBy { it.id }
        val filesById = fileDao.allFiles().associateBy { it.id }
        val paused = thumbnailPolicyDao.pausedQueueItemIds().toSet()
        val items = thumbnailJobDao.next(MAX_QUEUE_ROWS).map { job ->
            val file = filesById[job.fileId]
            ThumbnailQueueItem(
                fileId = job.fileId,
                name = file?.name ?: job.fileId,
                mimeType = file?.mimeType ?: "",
                fileSizeBytes = file?.sizeBytes ?: 0L,
                folderPath = file?.let {
                    folderPath(effectiveFolderId(it), foldersById)
                } ?: "",
                queuedAt = job.queuedAt,
                attempts = job.attempts,
                isForced = job.force,
                isProcessing = job.fileId ==
                    ThumbnailQueueProgress.state.value.currentFileId,
                isPaused = job.fileId in paused
            )
        }
        val sorted = when (sortOrder) {
            "NEWEST_FIRST" -> items.sortedByDescending { it.queuedAt }
            "NAME_ASC" -> items.sortedBy { it.name.lowercase() }
            "NAME_DESC" -> items.sortedByDescending { it.name.lowercase() }
            "SOURCE_LARGEST" -> items.sortedByDescending { it.fileSizeBytes }
            "SOURCE_SMALLEST" -> items.sortedBy { it.fileSizeBytes }
            "FAILED_FIRST" -> items.sortedByDescending { it.attempts }
            else -> items.sortedBy { it.queuedAt }
        }
        return sorted.drop(offset.coerceAtLeast(0)).take(limit.coerceAtLeast(0))
    }

    override suspend fun thumbnailQueueCount(): Int = thumbnailJobDao.count()

    override suspend fun thumbnailQueueFileIds(offset: Int, limit: Int): List<String> =
        thumbnailJobDao.fileIdsPage(offset, limit)

    override suspend fun thumbnailQueueAllFileIds(): List<String> =
        thumbnailJobDao.allFileIds()

    override suspend fun thumbnailQueueFailedFileIds(): List<String> =
        thumbnailJobDao.failedFileIds()

    override suspend fun thumbnailQueuePaused(): Boolean =
        thumbnailPolicyDao.isQueuePaused()

    override suspend fun pauseThumbnailJobs(fileIds: List<String>) {
        val now = System.currentTimeMillis()
        thumbnailPolicyDao.upsert(
            fileIds.map { ThumbnailPolicyEntity("QUEUE_ITEM", it, "PAUSED", now) }
        )
    }

    override suspend fun resumeThumbnailJobs(fileIds: List<String>) {
        fileIds.chunked(400).forEach { thumbnailPolicyDao.clearQueueItemPauses(it) }
    }

    override suspend fun pauseAllThumbnailJobs() {
        thumbnailPolicyDao.upsert(
            ThumbnailPolicyEntity(
                "QUEUE", "GLOBAL", "PAUSED", System.currentTimeMillis()
            )
        )
    }

    override suspend fun resumeAllThumbnailJobs() {
        thumbnailPolicyDao.clearGlobalQueuePause()
        thumbnailPolicyDao.clearAllQueueItemPauses()
    }

    override suspend fun cancelThumbnailJobs(fileIds: List<String>) {
        fileIds.chunked(400).forEach {
            thumbnailJobDao.delete(it)
            thumbnailPolicyDao.clearQueueItemPauses(it)
        }
    }

    override suspend fun cancelAllThumbnailJobs() {
        thumbnailJobDao.deleteAll()
        thumbnailPolicyDao.clearAllQueueItemPauses()
        thumbnailPolicyDao.clearGlobalQueuePause()
    }

    override suspend fun retryThumbnailJobs(fileIds: List<String>) {
        val now = System.currentTimeMillis()
        fileIds.chunked(400).forEach { chunk ->
            thumbnailJobDao.retry(chunk, now)
            thumbnailPolicyDao.clearQueueItemPauses(chunk)
        }
    }

    override suspend fun removeThumbnail(fileId: String) {
        thumbnailDao.byFileId(fileId)?.let { File(it.path).delete() }
        thumbnailDao.delete(fileId)
        thumbnailMemoryCache.remove(fileId)
        refreshStats()
    }

    override suspend fun removeThumbnails(fileIds: List<String>) {
        val byId = thumbnailDao.all().associateBy { it.fileId }
        for (fileId in fileIds.distinct()) {
            byId[fileId]?.let { File(it.path).delete() }
            thumbnailDao.delete(fileId)
            thumbnailMemoryCache.remove(fileId)
        }
        refreshStats()
    }

    override suspend fun removeFolderThumbnails(folderId: String) {
        val subtree = subtreeFolderIds(folderId, folderDao.allFoldersAnyOwner())
        val ids = fileDao.allFiles()
            .filter { effectiveFolderId(it) in subtree }
            .map { it.id }
        removeThumbnails(ids)
    }

    override suspend fun clearOrphanedThumbnails() {
        val known = fileDao.allFiles().map { it.id }.toSet()
        val orphaned = thumbnailDao.all().filter { it.fileId !in known }
        for (thumbnail in orphaned) {
            File(thumbnail.path).delete()
            thumbnailDao.delete(thumbnail.fileId)
            thumbnailMemoryCache.remove(thumbnail.fileId)
        }
        refreshStats()
    }

    private suspend fun matchingThumbnailFiles(
        folderId: String?,
        cacheFilter: String,
        policyFilter: String,
        effectivePolicyFilter: String,
        searchQuery: String
    ): List<ThumbnailFileUsage> {
        val foldersById = folderDao.allFoldersAnyOwner().associateBy { it.id }
        val thumbnailsById = thumbnailDao.all().associateBy { it.fileId }
        // A24: this used to run two DAO queries per file (explicit +
        // recursive effective) — thousands of round trips and the
        // allocations to match on every manager reload. One read of
        // the (small) policy table, resolved against the folder
        // chain already in memory.
        val policies = thumbnailPolicyDao.allPolicies()
        val filePolicies = policies.filter { it.targetType == "FILE" }
            .associate { it.targetId to it.policy }
        val folderPolicies = policies.filter { it.targetType == "FOLDER" }
            .associate { it.targetId to it.policy }
        fun effectivePolicyFor(file: FileEntity): ThumbnailPolicy {
            parsePolicy(filePolicies[file.id])?.let { return it }
            var current = effectiveFolderId(file)?.let(foldersById::get)
            while (current != null) {
                parsePolicy(folderPolicies[current.id])?.let { return it }
                current = current.parentId?.let(foldersById::get)
            }
            return ThumbnailPolicy.MANUAL_ONLY
        }
        val rows = fileDao.allFiles()
            .filter {
                it.trashedAt == null && isThumbnailEligible(it) &&
                    (searchQuery.isNotBlank() || effectiveFolderId(it) == folderId) &&
                    (searchQuery.isBlank() ||
                        it.name.contains(searchQuery, ignoreCase = true))
            }
            .map { file ->
                val thumbnail = thumbnailsById[file.id]
                val explicit = parsePolicy(filePolicies[file.id])
                    ?: ThumbnailPolicy.INHERIT
                val effective = effectivePolicyFor(file)
                ThumbnailFileUsage(
                    fileId = file.id,
                    name = file.name,
                    mimeType = file.mimeType,
                    category = file.category.name,
                    fileSizeBytes = file.sizeBytes,
                    thumbnailSizeBytes = thumbnail?.sizeBytes,
                    generatedAt = thumbnail?.generatedAt,
                    lastAccessAt = thumbnail?.lastAccessAt,
                    encrypted = thumbnail?.encrypted,
                    policy = explicit,
                    effectivePolicy = effective,
                    isTrashed = file.trashedAt != null
                )
            }
        return rows.filter { row ->
            val cacheOk = when (cacheFilter) {
                "GENERATED" -> row.isCached
                "MISSING" -> !row.isCached
                else -> true
            }
            val policyOk = when (policyFilter) {
                "INHERITED" -> row.policy == ThumbnailPolicy.INHERIT
                "EXPLICIT_AUTOMATIC" -> row.policy == ThumbnailPolicy.AUTOMATIC
                "EXPLICIT_MANUAL_ONLY" -> row.policy == ThumbnailPolicy.MANUAL_ONLY
                else -> true
            }
            val effectiveOk = when (effectivePolicyFilter) {
                "AUTOMATIC" -> row.effectivePolicy == ThumbnailPolicy.AUTOMATIC
                "MANUAL_ONLY" -> row.effectivePolicy == ThumbnailPolicy.MANUAL_ONLY
                else -> true
            }
            cacheOk && policyOk && effectiveOk
        }
    }

    private fun parsePolicy(value: String?): ThumbnailPolicy? =
        value?.let { runCatching { ThumbnailPolicy.valueOf(it) }.getOrNull() }
            ?.takeIf { it != ThumbnailPolicy.INHERIT }

    private fun isThumbnailEligible(file: FileEntity): Boolean =
        file.category == FileCategory.IMAGE ||
            file.category == FileCategory.VIDEO ||
            MimeTypes.isVideo(file.mimeType, file.name) ||
            file.mimeType == "application/vnd.android.package-archive"

    private fun effectiveFolderId(file: FileEntity): String? =
        file.folderId ?: file.preTrashFolderId

    private fun subtreeFolderIds(
        rootId: String,
        folders: List<FolderEntity>
    ): Set<String> {
        val childrenByParent = folders.groupBy { it.parentId }
        val result = mutableSetOf<String>()
        val stack = ArrayDeque<String>()
        stack.add(rootId)
        while (stack.isNotEmpty()) {
            val id = stack.removeLast()
            if (result.add(id)) {
                childrenByParent[id]?.forEach { stack.add(it.id) }
            }
        }
        return result
    }

    private fun folderPath(
        folderId: String?,
        foldersById: Map<String, FolderEntity>
    ): String {
        if (folderId == null) return ""
        val names = mutableListOf<String>()
        var current = foldersById[folderId]
        while (current != null) {
            names.add(current.name)
            current = current.parentId?.let(foldersById::get)
        }
        return names.asReversed().joinToString(" / ")
    }

    private suspend fun clearType(type: CacheEntryType) {
        for (entry in cacheDao.byType(type)) {
            File(entry.path).delete()
            cacheDao.delete(entry.path)
        }
    }

    private fun thumbnailDir(): File = File(storagePaths.cacheDir, "thumbnails")

    private fun stagingDir(): File = File(storagePaths.cacheDir, "staging")

    private fun stagingSize(): Long = storageInspector.directorySize(stagingDir())

    private fun partsDir(): File = File(storagePaths.cacheDir, "parts")

    private fun assemblyDir(): File = File(storagePaths.cacheDir, "assembly")

    private fun partSize(): Long =
        storageInspector.directorySize(partsDir()) +
                storageInspector.directorySize(assemblyDir())

    private fun tdlibFilesDir(): File = File(File(storagePaths.filesDir, "tdlib"), "files")

    private companion object {
        const val TAG = "CacheRepository"
        const val MAX_QUEUE_ROWS = 10_000
    }
}
