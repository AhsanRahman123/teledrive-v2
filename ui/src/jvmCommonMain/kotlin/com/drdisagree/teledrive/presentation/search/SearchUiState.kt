package com.drdisagree.teledrive.presentation.search

import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.TagColour
import com.drdisagree.teledrive.domain.model.TagItemRef
import com.drdisagree.teledrive.domain.search.SearchToken
import com.drdisagree.teledrive.presentation.components.SelectionCapabilities

data class SearchUiState(
    val query: String = "",
    /** The filter tokens parsed out of [query] (§3.2), shown as removable chips. */
    val tokens: List<SearchToken> = emptyList(),
    val filters: SearchFilters = SearchFilters(),
    val results: List<DriveFile> = emptyList(),
    val folders: List<DriveFolder> = emptyList(),
    val searching: Boolean = false,
    val searched: Boolean = false,
    val selection: Set<String> = emptySet(),
    val scope: SearchScope = SearchScope.EVERYWHERE,
    /** The folder this search was opened from, when any; enables the folder scopes. */
    val scopeFolderId: String? = null,
    val scopeFolderName: String? = null,
    /** A `content:` token is active: matches come from local text copies only. */
    val contentSearchActive: Boolean = false,
    val rankFrequentFirst: Boolean = true,
    val itemTags: Map<TagItemRef, TagColour> = emptyMap()
) {
    val selectionMode: Boolean get() = selection.isNotEmpty()
    val selectedFiles: List<DriveFile> get() = results.filter { it.id in selection }
    val capabilities: SelectionCapabilities get() = SelectionCapabilities.of(selectedFiles)
    val allSelectedAvailableOffline: Boolean get() = selectionMode && !capabilities.anyNotAvailableOffline
    val soleFolderId: String? get() = selectedFiles.singleOrNull()?.folderId
}
