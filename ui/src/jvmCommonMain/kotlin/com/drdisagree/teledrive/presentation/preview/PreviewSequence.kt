package com.drdisagree.teledrive.presentation.preview

import com.drdisagree.teledrive.core.files.FileKind
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.QueueScope
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.presentation.navigation.Route

/** So paging sideways walks the same files in the same order, not a freshly guessed query. */
data class PreviewSequence(
    val folderId: String? = null,
    val filterByFolder: Boolean = false,
    val nameQuery: String? = null,
    val categories: List<FileCategory> = emptyList(),
    val favoritesOnly: Boolean = false,
    val availableOfflineOnly: Boolean = false,
    val hiddenOnly: Boolean = false,
    val archivedOnly: Boolean = false,
    val backedUpOnly: Boolean = false,
    val notBackedUpOnly: Boolean = false,
    val missingThumbnailOnly: Boolean = false,
    val withThumbnailOnly: Boolean = false,
    val extension: String? = null,
    /** Subtype-section extensions (GIF/WebP inside Pictures); the section scope, carried whole. */
    val extensions: List<String> = emptyList(),
    val minSizeBytes: Long? = null,
    val maxSizeBytes: Long? = null,
    val modifiedAfter: Long? = null,
    val modifiedBefore: Long? = null,
    val sortField: FileSortField = FileSortField.NAME,
    val sortDirection: SortDirection = SortDirection.ASCENDING,
    /** An explicit sequence (a selection opened as one playlist, §3.4); wins over the query fields. */
    val fileIds: List<String> = emptyList(),
    val includeSubfolders: Boolean = false,
    /** Explicitly opened folder: hidden/archived contents are real. */
    val showHidden: Boolean = false,
    val showArchived: Boolean = false,
    val excludeExtensions: List<String> = emptyList(),
    /** Item 12 queue scope; null = unscoped (a whole folder). */
    val queueScope: QueueScope? = null
) {

    fun routeFor(fileId: String): Route.Preview = Route.Preview(
        fileId = fileId,
        fileIds = fileIds.takeIf { it.isNotEmpty() }?.joinToString(CATEGORY_SEPARATOR),
        folderId = folderId,
        filterByFolder = filterByFolder,
        nameQuery = nameQuery,
        categories = categories.takeIf { it.isNotEmpty() }
            ?.joinToString(CATEGORY_SEPARATOR) { it.name },
        favoritesOnly = favoritesOnly,
        availableOfflineOnly = availableOfflineOnly,
        hiddenOnly = hiddenOnly,
        archivedOnly = archivedOnly,
        backedUpOnly = backedUpOnly,
        notBackedUpOnly = notBackedUpOnly,
        missingThumbnailOnly = missingThumbnailOnly,
        withThumbnailOnly = withThumbnailOnly,
        extension = extension,
        extensions = extensions.takeIf { it.isNotEmpty() }?.joinToString(CATEGORY_SEPARATOR),
        minSizeBytes = minSizeBytes,
        maxSizeBytes = maxSizeBytes,
        modifiedAfter = modifiedAfter,
        modifiedBefore = modifiedBefore,
        sortField = sortField.name,
        sortDescending = sortDirection == SortDirection.DESCENDING,
        includeSubfolders = includeSubfolders,
        showHidden = showHidden,
        showArchived = showArchived,
        excludeExtensions = excludeExtensions.takeIf { it.isNotEmpty() }
            ?.joinToString(CATEGORY_SEPARATOR),
        kindScope = queueScope?.kinds?.takeIf { it.isNotEmpty() }
            ?.joinToString(CATEGORY_SEPARATOR) { it.name }
    )
}

const val CATEGORY_SEPARATOR = ","

/**
 * The catalogue query this sequence stands for, resolved against the
 * file it was opened on (hidden/archived visibility follows that file).
 * Explicit fileIds sequences resolve by id instead.
 */
fun PreviewSequence.toQuerySpec(target: DriveFile): FileQuerySpec = FileQuerySpec(
    folderId = folderId,
    filterByFolder = filterByFolder,
    includeSubfolders = includeSubfolders,
    excludeExtensions = excludeExtensions,
    categories = categories,
    nameQuery = nameQuery,
    favoritesOnly = favoritesOnly,
    availableOfflineOnly = availableOfflineOnly,
    hiddenOnly = hiddenOnly,
    archivedOnly = archivedOnly,
    backedUpOnly = backedUpOnly,
    notBackedUpOnly = notBackedUpOnly,
    missingThumbnailOnly = missingThumbnailOnly,
    withThumbnailOnly = withThumbnailOnly,
    extension = extension,
    extensions = extensions,
    minSizeBytes = minSizeBytes,
    maxSizeBytes = maxSizeBytes,
    modifiedAfter = modifiedAfter,
    modifiedBefore = modifiedBefore,
    showHidden = showHidden || hiddenOnly || target.isHidden,
    showArchived = showArchived || archivedOnly || target.isArchived,
    sortField = sortField,
    sortDirection = sortDirection
)
