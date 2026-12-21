package com.drdisagree.teledrive.presentation.recent

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.drdisagree.teledrive.core.files.FileKind
import com.drdisagree.teledrive.core.files.fileKindCounts
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.RecentDismissedCodec
import com.drdisagree.teledrive.domain.model.mergeRecent
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.presentation.components.FileListItem
import com.drdisagree.teledrive.presentation.components.PaneBar
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.preview.PreviewSequence
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

/**
 * Item 23 Recent: opened + added merged (the repository query orders
 * by max(lastOpenedAt, addedAt)), kind chips, dismiss one / clear all
 * with Undo, ordered queue. Dismissals persist in settings; the files
 * themselves are never touched.
 */
class RecentViewModel(
    private val fileRepository: FileRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val files: StateFlow<List<DriveFile>> = combine(
        fileRepository.observeRecent(500),
        settingsRepository.preferences
    ) { recents, prefs ->
        mergeRecent(recents, RecentDismissedCodec.parse(prefs.recentDismissedIds), 500)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Returns the previous dismissed set, for Undo. */
    suspend fun dismiss(ids: Collection<String>): String {
        var previous = ""
        settingsRepository.update { prefs ->
            previous = prefs.recentDismissedIds
            val next = RecentDismissedCodec.parse(prefs.recentDismissedIds) + ids
            prefs.copy(recentDismissedIds = RecentDismissedCodec.serialize(next))
        }
        return previous
    }

    fun restoreDismissed(previous: String) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(recentDismissedIds = previous) }
        }
    }
}

@Composable
fun RecentScreen(
    onBack: () -> Unit,
    onOpenFile: (String, PreviewSequence) -> Unit,
    viewModel: RecentViewModel = koinViewModel()
) {
    val files by viewModel.files.collectAsStateWithLifecycle()
    var kindFilter by remember { mutableStateOf<FileKind?>(null) }
    val counts = remember(files) { fileKindCounts(files) }
    val visible = remember(files, kindFilter) {
        if (kindFilter == null) files else files.filter { FileKind.of(it) == kindFilter }
    }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun dismissWithUndo(ids: Collection<String>, label: String) {
        scope.launch {
            val previous = viewModel.dismiss(ids)
            val result = snackbar.showSnackbar(
                message = label,
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreDismissed(previous)
            }
        }
    }

    Scaffold(
        snackbarHost = {
            com.drdisagree.teledrive.presentation.components.BottomBarSnackbarHost(snackbar)
        },
        topBar = {
            PaneBar(
                title = "Recent",
                navigationIcon = {
                    TooltipIconButton(tooltip = "Back", onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = emptyList()
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())
        ) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = kindFilter == null,
                    onClick = { kindFilter = null },
                    label = { Text("All " + files.size) }
                )
                counts.forEach { (kind, count) ->
                    FilterChip(
                        selected = kindFilter == kind,
                        onClick = { kindFilter = if (kindFilter == kind) null else kind },
                        label = { Text(kind.pluralLabel + " " + count) }
                    )
                }
                if (visible.isNotEmpty()) {
                    TextButton(onClick = {
                        dismissWithUndo(visible.map { it.id }, "Recent cleared")
                    }) { Text("Clear") }
                }
            }
            if (visible.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.Close,
                    title = "Nothing recent",
                    description = "Files you open or add will show here."
                )
            } else {
                val listState = androidx.compose.foundation.lazy.rememberLazyListState()
                DesktopVerticalScrollContainer(
                    state = listState,
                    modifier = Modifier.fillMaxSize()
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        itemsIndexed(visible, key = { _, it -> it.id }) { index, file ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FileListItem(
                                    file = file,
                                    pillNumber = index + 1,
                                    selected = false,
                                    selectionMode = false,
                                    location = "Opened/added " +
                                        Formatters.date(
                                            maxOf(file.lastOpenedAt, file.addedAt)
                                        ),
                                    onClick = {
                                        onOpenFile(
                                            file.id,
                                            PreviewSequence(
                                                fileIds = visible.map { it.id }
                                            )
                                        )
                                    },
                                    onLongClick = {},
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    dismissWithUndo(listOf(file.id), "Removed from Recent")
                                }) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = "Remove from Recent"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
