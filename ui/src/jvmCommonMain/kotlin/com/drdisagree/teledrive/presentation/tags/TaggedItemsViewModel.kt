package com.drdisagree.teledrive.presentation.tags

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.TagColour
import com.drdisagree.teledrive.domain.model.TagItemKind
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.TagRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.files.CutItems
import com.drdisagree.teledrive.presentation.files.FileClipboard
import com.drdisagree.teledrive.presentation.files.TrashUndoHistory
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.files_copied_count
import com.drdisagree.teledrive.resources.files_cut_count
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/**
 * The sidebar colour gather (spec §3.6): the files and folders wearing
 * one colour, from across the whole catalogue.
 */
class TaggedItemsViewModel(
    savedStateHandle: SavedStateHandle,
    private val tagRepository: TagRepository,
    private val fileRepository: FileRepository,
    private val trashRepository: TrashRepository,
    private val clipboard: FileClipboard
) : ViewModel() {

    val colour: TagColour? =
        TagColour.fromKey(savedStateHandle.toRoute<Route.TaggedItems>().colourKey)

    val colourName: StateFlow<String> = tagRepository.observeColourNames()
        .map { names -> colour?.let { names[it] } ?: "" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val files: StateFlow<List<DriveFile>> =
        (colour?.let { tagRepository.observeFilesWithColour(it) } ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val folders: StateFlow<List<DriveFolder>> =
        (colour?.let { tagRepository.observeFoldersWithColour(it) } ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // -- Selection: the same model every other destination has ---------
    private val _selection = MutableStateFlow<Set<String>>(emptySet())
    val selection: StateFlow<Set<String>> = _selection.asStateFlow()

    private val _folderSelection = MutableStateFlow<Set<String>>(emptySet())
    val folderSelection: StateFlow<Set<String>> = _folderSelection.asStateFlow()

    private var rangeBase: Pair<Set<String>, Set<String>>? = null
    private val trashHistory = TrashUndoHistory(trashRepository)

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages = _messages

    fun toggleSelection(id: String) =
        _selection.update { if (id in it) it - id else it + id }

    fun toggleFolderSelection(id: String) =
        _folderSelection.update { if (id in it) it - id else it + id }

    fun clearSelection() {
        _selection.value = emptySet()
        _folderSelection.value = emptySet()
    }

    fun selectAll() {
        _selection.value = files.value.map { it.id }.toSet()
        _folderSelection.value = folders.value.map { it.id }.toSet()
    }

    fun startRangeSelection() {
        rangeBase = _selection.value to _folderSelection.value
    }

    fun extendRangeSelection(fileIds: List<String>, folderIds: List<String>) {
        val base = rangeBase ?: return
        _selection.update { base.first + fileIds }
        _folderSelection.update { base.second + folderIds }
    }

    fun endRangeSelection() {
        rangeBase = null
    }

    /** Right-click: select just this item for the context actions, unless already selected. */
    fun selectFileForContext(id: String) {
        if (id !in _selection.value) {
            _selection.value = setOf(id)
            _folderSelection.value = emptySet()
        }
    }

    fun selectFolderForContext(id: String) {
        if (id !in _folderSelection.value) {
            _folderSelection.value = setOf(id)
            _selection.value = emptySet()
        }
    }

    fun cutSelected() {
        val items = CutItems(_selection.value.toList(), _folderSelection.value.toList())
        val total = items.fileIds.size + items.folderIds.size
        if (total == 0) return
        clearSelection()
        clipboard.cut(items)
        _messages.tryEmit(UiText.Resource(Res.string.files_cut_count, total))
    }

    fun copySelected() {
        val ids = _selection.value.toList()
        if (ids.isEmpty()) return
        clipboard.copy(CutItems(ids, emptyList()))
        _messages.tryEmit(UiText.Resource(Res.string.files_copied_count, ids.size))
    }

    fun trashSelected() {
        val ids = _selection.value.toList()
        val folderIds = _folderSelection.value.toList()
        clearSelection()
        trashHistory.recordTrashed(ids, folderIds)
        viewModelScope.launch {
            if (ids.isNotEmpty()) trashRepository.moveFilesToTrash(ids)
            folderIds.forEach { trashRepository.moveFolderToTrash(it) }
        }
    }

    /** Removes this colour from the selection (the items stay where they live). */
    fun removeTagFromSelected() {
        val ids = _selection.value.toList()
        val folderIds = _folderSelection.value.toList()
        clearSelection()
        viewModelScope.launch {
            ids.forEach { tagRepository.setTag(TagItemKind.FILE, it, null) }
            folderIds.forEach { tagRepository.setTag(TagItemKind.FOLDER, it, null) }
        }
    }

    fun undo() {
        viewModelScope.launch { trashHistory.undo() }
    }

    fun redo() {
        viewModelScope.launch { trashHistory.redo() }
    }

    private val _renameTarget = MutableStateFlow<RenameTarget?>(null)
    val renameTarget: StateFlow<RenameTarget?> = _renameTarget.asStateFlow()

    data class RenameTarget(val id: String, val name: String, val isFolder: Boolean)

    fun requestRenameFile(file: DriveFile) {
        _renameTarget.value = RenameTarget(file.id, file.name, isFolder = false)
    }

    fun requestRenameFolder(folder: DriveFolder) {
        _renameTarget.value = RenameTarget(folder.id, folder.name, isFolder = true)
    }

    fun dismissRename() {
        _renameTarget.value = null
    }

    fun confirmRename(newName: String) {
        val target = _renameTarget.value ?: return
        _renameTarget.value = null
        clearSelection()
        viewModelScope.launch {
            if (target.isFolder) {
                fileRepository.renameFolder(target.id, newName)
            } else {
                fileRepository.renameFile(target.id, newName)
            }
        }
    }

    /** Renames this screen's colour (spec §3.6: each colour's name is the user's to change). */
    fun renameColour(name: String) {
        val target = colour ?: return
        viewModelScope.launch { tagRepository.renameColour(target, name) }
    }
}
