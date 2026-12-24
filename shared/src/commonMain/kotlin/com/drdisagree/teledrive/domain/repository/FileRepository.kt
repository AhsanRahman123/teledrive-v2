package com.drdisagree.teledrive.domain.repository

import androidx.paging.PagingData
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.files.LocalCleanup
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.DuplicateMatch
import com.drdisagree.teledrive.domain.model.ConflictChoice
import com.drdisagree.teledrive.domain.model.FileHashInfo
import com.drdisagree.teledrive.domain.model.SettledCopy
import com.drdisagree.teledrive.domain.model.SettledMove
import com.drdisagree.teledrive.domain.model.FolderSpaceBreakdown
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.LinkMetadata
import com.drdisagree.teledrive.domain.model.MediaAlbum
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.core.files.FileKind
import com.drdisagree.teledrive.core.files.fileKindCounts
import com.drdisagree.teledrive.domain.model.ChannelKindUsage
import com.drdisagree.teledrive.domain.model.SelectionTotals
import com.drdisagree.teledrive.domain.model.SelectionProperties
import com.drdisagree.teledrive.domain.model.SelectionPropertyFile
import com.drdisagree.teledrive.domain.model.selectionPropertiesOf
import com.drdisagree.teledrive.domain.model.StorageSlice
import com.drdisagree.teledrive.domain.model.selectionTotalsOf
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.Flow

interface FileRepository {

    fun pagedFiles(spec: FileQuerySpec): Flow<PagingData<DriveFile>>

    fun observeFiles(spec: FileQuerySpec): Flow<List<DriveFile>>

    /**
     * True total matching [spec] — the one count every screen shows.
     * Never derive a displayed total from paging's loaded count.
     */
    fun observeCount(spec: FileQuerySpec): Flow<Int> =
        observeFiles(spec).map { it.size }

    suspend fun fileIdsInTree(folderId: String): List<String>

    /** Ids of every file matching [spec], including pages not loaded yet. */
    suspend fun fileIds(spec: FileQuerySpec): List<String>

    fun observeFile(id: String): Flow<DriveFile?>

    suspend fun getFile(id: String): DriveFile?

    suspend fun getFiles(ids: List<String>): List<DriveFile>

    /** Records one open of the file (spec §3.2 frequent-first search ranking). */
    suspend fun recordFileOpened(id: String)

    /** Clears all recorded open history (the ranking setting's clear action, §3.2). */
    suspend fun resetOpenHistory()

    /** The catalogue's honest hash knowledge for one file (spec §3.5). */
    suspend fun hashInfo(fileId: String): FileHashInfo

    /** Where a folder's space goes, from catalogue metadata alone (spec §3.5). */
    suspend fun folderSpaceBreakdown(folderId: String): FolderSpaceBreakdown

    fun observeRecent(limit: Int): Flow<List<DriveFile>>

    fun observeAlbums(showHidden: Boolean, showArchived: Boolean): Flow<List<MediaAlbum>>

    /**
     * Albums/folders for one media section: listed iff count of
     * [categories] > 0, count/cover over [categories] alone. Audio
     * Folders uses [FileCategory.AUDIO]; Albums uses IMAGE+VIDEO.
     */
    fun observeAlbums(
        showHidden: Boolean,
        showArchived: Boolean,
        categories: List<FileCategory>
    ): Flow<List<MediaAlbum>> = observeAlbums(showHidden, showArchived)

    /** Whole folder structure of the active drive (audio-folder tree). */
    fun observeAllFolders(): Flow<List<DriveFolder>> = flowOf(emptyList())

    fun observeFolders(
        parentId: String?,
        showHidden: Boolean,
        showArchived: Boolean,
        sortField: FileSortField = FileSortField.NAME,
        sortDirection: SortDirection = SortDirection.ASCENDING
    ): Flow<List<DriveFolder>>

    fun searchFolders(
        nameQuery: String,
        showHidden: Boolean = false,
        showArchived: Boolean = false
    ): Flow<List<DriveFolder>>

    fun observeStorageByCategory(): Flow<List<StorageSlice>>

    /** Item 22: raw per-channel kind usage (trash split). Default: none. */
    fun observeChannelKindUsage(): Flow<List<ChannelKindUsage>> = flowOf(emptyList())

    /** Item 17: kind counts inside [spec]'s scope, chip order, zeros omitted. */
    fun observeKindCounts(spec: FileQuerySpec): Flow<List<Pair<FileKind, Int>>> =
        observeFiles(spec).map { fileKindCounts(it) }

    /**
     * Folder id -> "Parent/Child" catalogue path for the active drive,
     * built from one folder query. Replaces per-folder ancestor walks
     * (one DAO call per level per folder) on section entry.
     */
    fun observeFolderPaths(): Flow<Map<String, String>> = flowOf(emptyMap())

    fun observeFolder(id: String): Flow<DriveFolder?>

    suspend fun getFolder(id: String): DriveFolder?

    fun observeFavoriteFolders(): Flow<List<DriveFolder>>

    fun observeAvailableOfflineFolders(): Flow<List<DriveFolder>>

    /** Files available offline, directly or through a folder, with no copy on this device. */
    fun observeAvailableOfflineMissingIds(): Flow<List<String>>

    fun observeArchivedFolders(): Flow<List<DriveFolder>>

    fun observeHiddenFolders(): Flow<List<DriveFolder>>

    suspend fun createFolder(parentId: String?, name: String): AppResult<DriveFolder>

    suspend fun folderNamesIn(parentId: String?): List<String>

    /** Live file names directly inside [folderId] (the root when null). */
    suspend fun fileNamesIn(folderId: String?): List<String>

    /**
     * Move with per-item name-conflict decisions (§3.3). [choices] holds
     * a decision for each conflicting id; non-conflicting ids just move.
     * Replace sends the existing target item to Trash first.
     */
    suspend fun moveFilesWithConflicts(
        ids: List<String>,
        targetFolderId: String?,
        choices: Map<String, ConflictChoice>
    ): AppResult<SettledMove>

    /**
     * Copy with per-item name-conflict decisions (§3.3). With no choices
     * this is exactly [copyFiles]' keep-both behaviour.
     */
    suspend fun copyFilesWithConflicts(
        ids: List<String>,
        targetFolderId: String?,
        choices: Map<String, ConflictChoice>
    ): AppResult<SettledCopy>

    suspend fun renameFile(id: String, newName: String): AppResult<Unit>

    suspend fun renameFolder(id: String, newName: String): AppResult<Unit>

    suspend fun moveFiles(ids: List<String>, targetFolderId: String?): AppResult<Unit>

    /**
     * Backed-up files are copied server side without uploading again; returns how many copies were
     * made.
     */
    suspend fun copyFiles(ids: List<String>, targetFolderId: String?): AppResult<Int>

    suspend fun moveFolder(id: String, targetParentId: String?): AppResult<Unit>

    suspend fun setFilesFavorite(ids: List<String>, favorite: Boolean)

    suspend fun setFilesAvailableOffline(ids: List<String>, available: Boolean)

    suspend fun setFilesHidden(ids: List<String>, hidden: Boolean)

    suspend fun setFilesArchived(ids: List<String>, archived: Boolean)

    suspend fun setFolderFavorite(id: String, favorite: Boolean)

    suspend fun setFolderHidden(id: String, hidden: Boolean)

    suspend fun setFolderArchived(id: String, archived: Boolean)

    suspend fun setFolderAvailableOffline(id: String, available: Boolean)

    suspend fun importLocalFile(
        localPath: String,
        folderId: String?,
        displayName: String? = null
    ): AppResult<DriveFile>

    fun observeFilesByIds(ids: List<String>): Flow<List<DriveFile>>

    /**
     * True totals for a mixed file+folder selection (slice 9, D23):
     * distinct files covered, folder contents included, each once.
     * The default unions the folder trees at subscription time; the
     * real implementation observes them live.
     */
    fun observeSelectionTotals(
        fileIds: List<String>,
        folderIds: List<String>
    ): Flow<SelectionTotals> =
        if (fileIds.isEmpty() && folderIds.isEmpty()) {
            flowOf(SelectionTotals())
        } else {
            kotlinx.coroutines.flow.flow {
                val ids = (fileIds + folderIds.flatMap { fileIdsInTree(it) })
                    .distinct()
                emitAll(
                    observeFilesByIds(ids).map { selectionTotalsOf(it) }
                )
            }
        }

    /**
     * Universal Properties for a selection, from the index: deep
     * counts, exact bytes, content/file-type breakdowns, top 20.
     * The default unions folder trees; the real implementation reads
     * projected rows only.
     */
    suspend fun selectionProperties(
        fileIds: List<String>,
        folderIds: List<String>
    ): SelectionProperties {
        val ids = (fileIds + folderIds.flatMap { fileIdsInTree(it) }).distinct()
        val files = if (ids.isEmpty()) emptyList() else getFiles(ids)
            .filter { it.trashedAt == null }
        return selectionPropertiesOf(
            files.map {
                SelectionPropertyFile(it.name, it.sizeBytes, it.category, it.mimeType)
            },
            folderCount = folderIds.distinct().size
        )
    }

    /**
     * Trash twin of [observeSelectionTotals] (guardian F2):
     * distinct trashed files the selection covers, trashed folder
     * trees included via their pre-trash parent links, each once.
     * The default counts loose trashed files only; the real
     * implementation expands the trees live.
     */
    fun observeTrashedSelectionTotals(
        fileIds: List<String>,
        folderIds: List<String>
    ): Flow<SelectionTotals> =
        if (fileIds.isEmpty() && folderIds.isEmpty()) {
            flowOf(SelectionTotals())
        } else {
            observeFilesByIds(fileIds).map { files ->
                selectionTotalsOf(files.filter { it.trashedAt != null })
            }
        }

    /**
     * Trash twin of [selectionProperties] (guardian F2): deep
     * counts over trashed rows only. The default counts loose
     * trashed files; the real implementation reads projected
     * trashed rows and expands trashed folder trees.
     */
    suspend fun trashedSelectionProperties(
        fileIds: List<String>,
        folderIds: List<String>
    ): SelectionProperties {
        val files = if (fileIds.isEmpty()) {
            emptyList()
        } else {
            getFiles(fileIds).filter { it.trashedAt != null }
        }
        return selectionPropertiesOf(
            files.map {
                SelectionPropertyFile(it.name, it.sizeBytes, it.category, it.mimeType)
            },
            folderCount = folderIds.distinct().size
        )
    }

    /**
     * Local copies across ALL drives (slice 9, D36), never just the
     * active one. The default is the active-drive scope; the real
     * implementation reads every channel's copies.
     */
    fun observeLocalCopiesAllDrives(): Flow<List<DriveFile>> =
        observeFiles(FileQuerySpec(showHidden = true, showArchived = true))
            .map { files ->
                files.filter { it.hasLocalCopy && it.hasRemoteCopy && !it.isTrashed }
            }

    suspend fun filesByIds(ids: List<String>): List<DriveFile>

    /** So a copy deleted outside the app stops looking downloaded. */
    suspend fun reconcileLocalCopies(ids: List<String>)

    /**
     * Editing replaces the stored copy and its message, so the upload path keeps owning encryption
     * and manifests.
     */
    suspend fun saveNote(
        fileId: String?,
        folderId: String?,
        title: String,
        body: String
    ): AppResult<String>

    suspend fun readNote(fileId: String): AppResult<String>

    suspend fun linkPreview(url: String): LinkMetadata?

    suspend fun findDuplicate(localPath: String): DriveFile?

    /**
     * vc255 duplicate pre-scan: exact size+SHA-256 match in the active
     * drive, live copy first, then a trashed name+size+hash copy, with
     * the existing copy's location named. Null when unprobable or no
     * match — an unhashable source is never blocked.
     */
    suspend fun duplicateMatch(localPath: String): DuplicateMatch? = null

    /**
     * vc255 Upload anyway: import as a brand-new file row with its own
     * upload, never reviving a trashed copy and never returning an
     * existing row for the same local path.
     */
    suspend fun importLocalFileAsNew(
        localPath: String,
        folderId: String?,
        displayName: String? = null
    ): AppResult<DriveFile> = importLocalFile(localPath, folderId, displayName)

    suspend fun sweepImportOrphans()

    suspend fun resolveImportFolder(relativePath: String, parentId: String?): String?

    suspend fun reviveTrashedCopy(localPath: String, folderId: suspend () -> String?): DriveFile?

    /** Removes only the local copy; remote copy must be verified first. */
    suspend fun deleteLocalCopy(ids: List<String>): AppResult<LocalCleanup>

    fun observeReclaimableBytes(): Flow<Long>

    suspend fun freeUpSpace(): AppResult<LocalCleanup>
}
