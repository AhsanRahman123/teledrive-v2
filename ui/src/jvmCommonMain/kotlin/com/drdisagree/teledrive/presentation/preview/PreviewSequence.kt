package com.drdisagree.teledrive.presentation.preview

import com.drdisagree.teledrive.domain.model.FileCategory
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
    val minSizeBytes: Long? = null,
    val maxSizeBytes: Long? = null,
    val modifiedAfter: Long? = null,
    val modifiedBefore: Long? = null,
    val sortField: FileSortField = FileSortField.NAME,
    val sortDirection: SortDirection = SortDirection.ASCENDING,
    /** An explicit sequence (a selection opened as one playlist, §3.4); wins over the query fields. */
    val fileIds: List<String> = emptyList()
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
        minSizeBytes = minSizeBytes,
        maxSizeBytes = maxSizeBytes,
        modifiedAfter = modifiedAfter,
        modifiedBefore = modifiedBefore,
        sortField = sortField.name,
        sortDescending = sortDirection == SortDirection.DESCENDING
    )
}

const val CATEGORY_SEPARATOR = ","
