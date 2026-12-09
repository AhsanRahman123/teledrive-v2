package com.drdisagree.teledrive.presentation.tags

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.TagColour
import com.drdisagree.teledrive.domain.repository.TagRepository
import com.drdisagree.teledrive.presentation.navigation.Route
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * The sidebar colour gather (spec §3.6): the files and folders wearing
 * one colour, from across the whole catalogue.
 */
class TaggedItemsViewModel(
    savedStateHandle: SavedStateHandle,
    private val tagRepository: TagRepository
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

    /** Renames this screen's colour (spec §3.6: each colour's name is the user's to change). */
    fun renameColour(name: String) {
        val target = colour ?: return
        viewModelScope.launch { tagRepository.renameColour(target, name) }
    }
}
