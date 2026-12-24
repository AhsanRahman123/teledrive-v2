package com.drdisagree.teledrive.presentation.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.domain.model.SettingsResets
import com.drdisagree.teledrive.presentation.components.liftedTopAppBarColors
import com.drdisagree.teledrive.presentation.components.middleMouseAutoscroll
import com.drdisagree.teledrive.presentation.components.rememberToolbarLift
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarInset
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.settings_picker_choice_ours
import com.drdisagree.teledrive.resources.settings_picker_choice_windows
import com.drdisagree.teledrive.resources.settings_picker_choice_rustyfiles
import com.drdisagree.teledrive.resources.settings_picker_choice_arke
import com.drdisagree.teledrive.resources.settings_picker_choice
import com.drdisagree.teledrive.resources.settings
import com.drdisagree.teledrive.resources.settings_accent
import com.drdisagree.teledrive.resources.settings_app_lock
import com.drdisagree.teledrive.resources.settings_auto_clear_trash
import com.drdisagree.teledrive.resources.settings_auto_lock
import com.drdisagree.teledrive.resources.settings_automatic_backup
import com.drdisagree.teledrive.resources.settings_background_playback
import com.drdisagree.teledrive.resources.settings_backup_folders_title
import com.drdisagree.teledrive.resources.settings_backup_interval
import com.drdisagree.teledrive.resources.settings_block_screenshots
import com.drdisagree.teledrive.resources.settings_cache_limit
import com.drdisagree.teledrive.resources.settings_change_passphrase
import com.drdisagree.teledrive.resources.settings_clear_cache_title
import com.drdisagree.teledrive.resources.settings_clear_thumbnails_title
import com.drdisagree.teledrive.resources.settings_compact_layout
import com.drdisagree.teledrive.resources.settings_dark_style
import com.drdisagree.teledrive.resources.settings_debug_logging
import com.drdisagree.teledrive.resources.settings_delete_after_upload
import com.drdisagree.teledrive.resources.settings_download_location
import com.drdisagree.teledrive.resources.settings_dynamic_color
import com.drdisagree.teledrive.resources.settings_encrypt_thumbnails
import com.drdisagree.teledrive.resources.settings_encrypt_uploads
import com.drdisagree.teledrive.resources.settings_exclusions
import com.drdisagree.teledrive.resources.settings_free_up_space_title
import com.drdisagree.teledrive.resources.settings_gallery_grid_view
import com.drdisagree.teledrive.resources.settings_grid_view
import com.drdisagree.teledrive.resources.settings_hidden_shortcut
import com.drdisagree.teledrive.resources.settings_archived_shortcut
import com.drdisagree.teledrive.resources.settings_interface_scale
import com.drdisagree.teledrive.resources.settings_language
import com.drdisagree.teledrive.resources.settings_link_previews
import com.drdisagree.teledrive.resources.settings_parallel_transfers
import com.drdisagree.teledrive.resources.settings_pdf_engine
import com.drdisagree.teledrive.resources.settings_preferred_audio_language
import com.drdisagree.teledrive.resources.settings_preferred_subtitle_language
import com.drdisagree.teledrive.resources.settings_preview_background
import com.drdisagree.teledrive.resources.settings_proxy
import com.drdisagree.teledrive.resources.settings_section_cache_manager_title
import com.drdisagree.teledrive.resources.settings_section_local_copies_title
import com.drdisagree.teledrive.resources.settings_section_storage_explorer_title
import com.drdisagree.teledrive.resources.settings_section_thumbnail_manager_title
import com.drdisagree.teledrive.resources.settings_recent_files
import com.drdisagree.teledrive.resources.settings_rebuild_index_telegram
import com.drdisagree.teledrive.resources.settings_report_problem
import com.drdisagree.teledrive.resources.settings_section_context_menu_title
import com.drdisagree.teledrive.resources.settings_retry_attempts
import com.drdisagree.teledrive.resources.settings_search_hint
import com.drdisagree.teledrive.resources.settings_search_no_results
import com.drdisagree.teledrive.resources.settings_changed_mark
import com.drdisagree.teledrive.resources.settings_stream_downloading
import com.drdisagree.teledrive.resources.settings_theme
import com.drdisagree.teledrive.resources.settings_show_transfer_bubble
import com.drdisagree.teledrive.resources.settings_transfer_widget_colour
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: (() -> Unit)?,
    onOpenSection: (SettingsSectionType) -> Unit,
    viewModel: SettingsViewModel = koinViewModel()
) {
    val scrollState = rememberScrollState()
    val lifted by rememberToolbarLift(scrollState)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = liftedTopAppBarColors(lifted),
                title = { Text(stringResource(Res.string.settings)) },
                navigationIcon = {
                    onBack?.let {
                        TooltipIconButton(
                            tooltip = stringResource(Res.string.common_back),
                            onClick = it) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.common_back)
                            )
                        }
                    }
                }
            )
        }
    ) { padding ->
        DesktopVerticalScrollContainer(
            state = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding())
        ) {
        Column(
            modifier = Modifier
                // Settings max width 640dp, centred (Q3): rows no
                // longer stretch the full 1920dp, and the right
                // band stays clear for the transfer widget.
                .widthIn(
                    max = com.drdisagree.teledrive.presentation
                        .components.LayoutMaxWidth.SETTINGS_DP.dp
                )
                .align(Alignment.TopCenter)
                .fillMaxSize()
                .middleMouseAutoscroll(scrollState)
                .verticalScroll(scrollState)
        ) {
            Spacer(Modifier.height(8.dp))
            // Part 11.1: settings search — find any setting by a word in
            // its name, and jump straight to its page.
            com.drdisagree.teledrive.presentation.components
                .AppSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(Res.string.settings_search_hint),
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            )
            Spacer(Modifier.height(8.dp))
            val capabilities = LocalPlatformCapabilities.current
            val hiddenSections = buildSet {
                if (!capabilities.supportsAutoBackup) add(SettingsSectionType.BACKUP)
                if (!capabilities.requiresPermissions) add(SettingsSectionType.PERMISSIONS)
            }
            if (query.isBlank()) {
                val changedPages = SettingsResets.changedPages(state.preferences)
                SettingsGroup {
                    SettingsSectionType.entries.filterNot { it in hiddenSections }
                        .forEach { section ->
                            add {
                                SectionRow(
                                    section = section,
                                    changed = section.resetPage in changedPages,
                                    onClick = { onOpenSection(section) }
                                )
                            }
                        }
                }
            } else {
                val results = settingsSearchIndex()
                    .filter { it.section !in hiddenSections }
                    .filter {
                        it.title.contains(query, ignoreCase = true) ||
                            it.sectionTitle.contains(query, ignoreCase = true)
                    }
                if (results.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.settings_search_no_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                } else {
                    SettingsGroup {
                        results.forEach { result ->
                            add {
                                SearchResultRow(
                                    result = result,
                                    onClick = { onOpenSection(result.section) }
                                )
                            }
                        }
                    }
                }
            }
            Spacer(
                Modifier.height(
                    24.dp + padding.calculateBottomPadding() + LocalBottomBarInset.current
                )
            )
        }
        }
    }
}

private data class SettingsSearchEntry(
    val section: SettingsSectionType,
    val titleRes: StringResource,
    var title: String = "",
    var sectionTitle: String = ""
)

/**
 * The searchable settings (Part 11.1): each entry's page is where the
 * setting lives. Titles resolve in the UI language at composition time.
 */
@Composable
private fun settingsSearchIndex(): List<SettingsSearchEntry> {
    val entries = remember {
        listOf(
            SettingsSearchEntry(SettingsSectionType.BACKUP, Res.string.settings_automatic_backup),
            SettingsSearchEntry(SettingsSectionType.BACKUP, Res.string.settings_backup_folders_title),
            SettingsSearchEntry(SettingsSectionType.BACKUP, Res.string.settings_backup_interval),
            SettingsSearchEntry(SettingsSectionType.BACKUP, Res.string.settings_exclusions),
            SettingsSearchEntry(SettingsSectionType.STORAGE, Res.string.settings_download_location),
            SettingsSearchEntry(SettingsSectionType.STORAGE, Res.string.settings_picker_choice),
            SettingsSearchEntry(SettingsSectionType.STORAGE, Res.string.settings_picker_choice_arke),
            SettingsSearchEntry(SettingsSectionType.STORAGE, Res.string.settings_picker_choice_rustyfiles),
            SettingsSearchEntry(SettingsSectionType.STORAGE, Res.string.settings_picker_choice_windows),
            SettingsSearchEntry(SettingsSectionType.STORAGE, Res.string.settings_picker_choice_ours),
            SettingsSearchEntry(SettingsSectionType.STORAGE, Res.string.settings_cache_limit),
            SettingsSearchEntry(SettingsSectionType.STORAGE, Res.string.settings_auto_clear_trash),
            SettingsSearchEntry(SettingsSectionType.STORAGE, Res.string.settings_clear_cache_title),
            SettingsSearchEntry(SettingsSectionType.STORAGE, Res.string.settings_clear_thumbnails_title),
            SettingsSearchEntry(SettingsSectionType.STORAGE, Res.string.settings_free_up_space_title),
            SettingsSearchEntry(SettingsSectionType.SECURITY, Res.string.settings_app_lock),
            SettingsSearchEntry(SettingsSectionType.SECURITY, Res.string.settings_auto_lock),
            SettingsSearchEntry(SettingsSectionType.SECURITY, Res.string.settings_block_screenshots),
            SettingsSearchEntry(SettingsSectionType.SECURITY, Res.string.settings_encrypt_uploads),
            SettingsSearchEntry(SettingsSectionType.SECURITY, Res.string.settings_encrypt_thumbnails),
            SettingsSearchEntry(SettingsSectionType.SECURITY, Res.string.settings_change_passphrase),
            SettingsSearchEntry(SettingsSectionType.SECURITY, Res.string.settings_delete_after_upload),
            SettingsSearchEntry(SettingsSectionType.CACHE_MANAGER, Res.string.settings_section_cache_manager_title),
            SettingsSearchEntry(SettingsSectionType.STORAGE_EXPLORER, Res.string.settings_section_storage_explorer_title),
            SettingsSearchEntry(SettingsSectionType.LOCAL_COPIES, Res.string.settings_section_local_copies_title),
            SettingsSearchEntry(SettingsSectionType.THUMBNAIL_MANAGER, Res.string.settings_section_thumbnail_manager_title),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_preview_background),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_theme),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_dark_style),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_language),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_accent),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_show_transfer_bubble),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_transfer_widget_colour),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_interface_scale),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_dynamic_color),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_grid_view),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_gallery_grid_view),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_compact_layout),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_link_previews),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_recent_files),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_hidden_shortcut),
            SettingsSearchEntry(SettingsSectionType.APPEARANCE, Res.string.settings_archived_shortcut),
            SettingsSearchEntry(SettingsSectionType.PLAYBACK, Res.string.settings_stream_downloading),
            SettingsSearchEntry(SettingsSectionType.PLAYBACK, Res.string.settings_background_playback),
            SettingsSearchEntry(SettingsSectionType.PLAYBACK, Res.string.settings_pdf_engine),
            SettingsSearchEntry(SettingsSectionType.PLAYBACK, Res.string.settings_preferred_audio_language),
            SettingsSearchEntry(SettingsSectionType.PLAYBACK, Res.string.settings_preferred_subtitle_language),
            SettingsSearchEntry(SettingsSectionType.ADVANCED, Res.string.settings_parallel_transfers),
            SettingsSearchEntry(SettingsSectionType.ADVANCED, Res.string.settings_retry_attempts),
            SettingsSearchEntry(SettingsSectionType.ADVANCED, Res.string.settings_debug_logging),
            SettingsSearchEntry(SettingsSectionType.ADVANCED, Res.string.settings_proxy),
            SettingsSearchEntry(SettingsSectionType.ADVANCED, Res.string.settings_rebuild_index_telegram),
            SettingsSearchEntry(SettingsSectionType.CONTEXT_MENU, Res.string.settings_section_context_menu_title),
            SettingsSearchEntry(SettingsSectionType.DIAGNOSTICS, Res.string.settings_report_problem)
        )
    }
    entries.forEach { entry ->
        entry.title = stringResource(entry.titleRes)
        entry.sectionTitle = stringResource(entry.section.titleRes)
    }
    return entries
}

@Composable
private fun SearchResultRow(result: SettingsSearchEntry, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = result.section.icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(result.title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = result.sectionTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SectionRow(
    section: SettingsSectionType,
    changed: Boolean = false,
    onClick: () -> Unit
) {
    val changedMark = stringResource(Res.string.settings_changed_mark)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = section.icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(section.titleRes), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(section.subtitleRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (changed) {
            // Part 11.1: pages whose settings differ from the defaults
            // are marked, so the user can find and restore them.
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(0.dp),
                contentAlignment = Alignment.Center
            ) {}
            Spacer(Modifier.width(6.dp))
            Text(
                text = changedMark,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(8.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
