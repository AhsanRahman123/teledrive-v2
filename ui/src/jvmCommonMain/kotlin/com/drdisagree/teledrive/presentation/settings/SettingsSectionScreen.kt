package com.drdisagree.teledrive.presentation.settings

import kotlinx.coroutines.launch
import com.drdisagree.teledrive.presentation.components.dialogContentMaxHeight
import androidx.compose.foundation.layout.Column
import com.drdisagree.teledrive.resources.settings_transfer_widget_colour_theme
import com.drdisagree.teledrive.resources.settings_transfer_widget_color_accent
import com.drdisagree.teledrive.resources.settings_transfer_widget_color_custom
import com.drdisagree.teledrive.resources.settings_transfer_widget_colour
import com.drdisagree.teledrive.resources.settings_transfer_widget_bubble
import com.drdisagree.teledrive.resources.settings_transfer_widget_strip
import com.drdisagree.teledrive.resources.settings_transfer_widget_style
import com.drdisagree.teledrive.resources.files_view_details
import com.drdisagree.teledrive.resources.files_view_list
import com.drdisagree.teledrive.resources.files_view_grid
import com.drdisagree.teledrive.resources.shell_default_view_subtitle
import com.drdisagree.teledrive.resources.shell_default_view
import androidx.compose.material3.FilterChip
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.drdisagree.teledrive.domain.model.CustomCommand
import com.drdisagree.teledrive.domain.model.CustomCommands
import com.drdisagree.teledrive.domain.model.ShortcutCatalog
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.presentation.keyboard.toChord
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.collectAsState
import org.koin.compose.koinInject
import com.drdisagree.teledrive.resources.keyboard_category_custom
import com.drdisagree.teledrive.resources.keyboard_custom_add
import com.drdisagree.teledrive.resources.keyboard_custom_delete
import com.drdisagree.teledrive.resources.keyboard_custom_edit
import com.drdisagree.teledrive.resources.keyboard_custom_empty
import com.drdisagree.teledrive.resources.keyboard_custom_folder_hint
import com.drdisagree.teledrive.resources.keyboard_custom_name
import com.drdisagree.teledrive.resources.keyboard_custom_no_folder
import com.drdisagree.teledrive.resources.keyboard_custom_operation
import com.drdisagree.teledrive.resources.keyboard_custom_target_folder
import com.drdisagree.teledrive.resources.keyboard_clear
import com.drdisagree.teledrive.resources.transfers_resume
import com.drdisagree.teledrive.resources.transfers_publish_now
import com.drdisagree.teledrive.resources.transfers_pause
import com.drdisagree.teledrive.resources.transfers_clear_finished
import com.drdisagree.teledrive.resources.transfers
import com.drdisagree.teledrive.resources.nav_settings
import com.drdisagree.teledrive.resources.nav_offline
import com.drdisagree.teledrive.resources.nav_home
import com.drdisagree.teledrive.resources.nav_gallery
import com.drdisagree.teledrive.resources.nav_files
import com.drdisagree.teledrive.resources.keyboard_go_to
import com.drdisagree.teledrive.resources.keyboard_command_toggle_split
import com.drdisagree.teledrive.resources.keyboard_command_open_search
import com.drdisagree.teledrive.resources.keyboard_category_transfers
import com.drdisagree.teledrive.resources.keyboard_category_navigation
import com.drdisagree.teledrive.resources.keyboard_category_general
import com.drdisagree.teledrive.resources.keyboard_add_binding
import com.drdisagree.teledrive.resources.collection_hidden_title
import com.drdisagree.teledrive.resources.collection_favorites_title
import com.drdisagree.teledrive.resources.collection_archived_title
import com.drdisagree.teledrive.resources.keyboard_command_close_tab
import com.drdisagree.teledrive.resources.keyboard_command_new_tab
import com.drdisagree.teledrive.resources.keyboard_command_open_palette
import com.drdisagree.teledrive.resources.keyboard_command_redo
import com.drdisagree.teledrive.resources.keyboard_command_reopen_closed_tab
import com.drdisagree.teledrive.resources.keyboard_command_undo
import com.drdisagree.teledrive.resources.keyboard_conflict
import com.drdisagree.teledrive.resources.keyboard_press_key
import com.drdisagree.teledrive.resources.keyboard_reset_all
import com.drdisagree.teledrive.resources.keyboard_search_hint
import com.drdisagree.teledrive.resources.keyboard_unassigned
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material3.Switch
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import org.jetbrains.compose.resources.StringArrayResource
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import org.koin.compose.viewmodel.koinViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.drdisagree.teledrive.presentation.theme.relativeLuminance
import com.drdisagree.teledrive.domain.model.AppLanguage
import com.drdisagree.teledrive.domain.model.ContextMenuConfig
import com.drdisagree.teledrive.domain.model.ResettableSettingsPage
import com.drdisagree.teledrive.domain.model.SettingsResets
import com.drdisagree.teledrive.domain.model.DarkStyle
import com.drdisagree.teledrive.domain.model.FilePickerChoice
import com.drdisagree.teledrive.domain.model.PdfEngine
import com.drdisagree.teledrive.domain.model.PreviewBackgroundMode
import com.drdisagree.teledrive.resources.settings_delete_after_upload
import com.drdisagree.teledrive.resources.settings_delete_after_upload_summary
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.settings_picker_choice
import com.drdisagree.teledrive.resources.settings_picker_choice_arke
import com.drdisagree.teledrive.resources.settings_picker_choice_arke_subtitle
import com.drdisagree.teledrive.resources.settings_picker_choice_ours
import com.drdisagree.teledrive.resources.settings_picker_choice_ours_subtitle
import com.drdisagree.teledrive.resources.settings_picker_choice_rustyfiles
import com.drdisagree.teledrive.resources.settings_picker_choice_rustyfiles_subtitle
import com.drdisagree.teledrive.resources.settings_picker_choice_windows
import com.drdisagree.teledrive.resources.settings_picker_choice_windows_subtitle
import com.drdisagree.teledrive.resources.common_cancel
import com.drdisagree.teledrive.resources.common_dismiss
import com.drdisagree.teledrive.resources.settings_report_problem
import com.drdisagree.teledrive.resources.settings_report_explainer
import com.drdisagree.teledrive.resources.settings_report_copy
import com.drdisagree.teledrive.resources.settings_diagnostics_storage
import com.drdisagree.teledrive.resources.settings_diagnostics_frames_unavailable
import com.drdisagree.teledrive.resources.settings_diagnostics_frames
import com.drdisagree.teledrive.resources.settings_backup_title
import com.drdisagree.teledrive.resources.settings_backup_save
import com.drdisagree.teledrive.resources.settings_backup_restore
import com.drdisagree.teledrive.resources.settings_backup_explainer
import com.drdisagree.teledrive.resources.language_english
import com.drdisagree.teledrive.resources.language_indonesian
import com.drdisagree.teledrive.resources.language_italian
import com.drdisagree.teledrive.resources.language_labels
import com.drdisagree.teledrive.resources.language_chinese
import com.drdisagree.teledrive.resources.language_spanish
import com.drdisagree.teledrive.resources.language_portuguese_br
import com.drdisagree.teledrive.resources.language_russian
import com.drdisagree.teledrive.resources.language_system
import com.drdisagree.teledrive.resources.settings_reset_page
import com.drdisagree.teledrive.resources.settings_reset_page_message
import com.drdisagree.teledrive.resources.settings_reset_all
import com.drdisagree.teledrive.resources.settings_reset_all_message
import com.drdisagree.teledrive.resources.settings_reset_action
import com.drdisagree.teledrive.resources.settings_context_menu_reset
import com.drdisagree.teledrive.resources.settings_context_menu_explainer
import com.drdisagree.teledrive.resources.common_share
import com.drdisagree.teledrive.resources.common_add_favorites
import com.drdisagree.teledrive.resources.common_download
import com.drdisagree.teledrive.resources.common_rename
import com.drdisagree.teledrive.resources.files_batch_rename
import com.drdisagree.teledrive.resources.files_open_as_playlist
import com.drdisagree.teledrive.resources.files_compress_zip
import com.drdisagree.teledrive.resources.files_add_to_shelf
import com.drdisagree.teledrive.resources.files_copy_files
import com.drdisagree.teledrive.resources.files_copy_link
import com.drdisagree.teledrive.resources.files_copy_path
import com.drdisagree.teledrive.resources.files_copy
import com.drdisagree.teledrive.resources.common_storage_actions
import com.drdisagree.teledrive.resources.common_organize
import com.drdisagree.teledrive.resources.note_edit_action
import com.drdisagree.teledrive.resources.info_details
import com.drdisagree.teledrive.resources.common_move_trash
import com.drdisagree.teledrive.resources.settings_language
import com.drdisagree.teledrive.resources.settings_preview_background
import com.drdisagree.teledrive.resources.settings_preview_background_black
import com.drdisagree.teledrive.resources.settings_preview_background_theme
import com.drdisagree.teledrive.resources.backup_folder_remove_message
import com.drdisagree.teledrive.resources.backup_folder_subtitle
import com.drdisagree.teledrive.resources.backup_interval_labels
import com.drdisagree.teledrive.resources.backup_interval_with_sweep
import com.drdisagree.teledrive.resources.backup_size_limit_labels
import com.drdisagree.teledrive.resources.common_back
import com.drdisagree.teledrive.resources.common_clear
import com.drdisagree.teledrive.resources.common_free_space
import com.drdisagree.teledrive.resources.common_storage_channels
import com.drdisagree.teledrive.resources.lock_timeout_labels
import com.drdisagree.teledrive.resources.rebuild_indexed_files
import com.drdisagree.teledrive.resources.settings_add_another_folder
import com.drdisagree.teledrive.core.security.AppLockPin
import com.drdisagree.teledrive.presentation.applock.AppLockPinDialog
import com.drdisagree.teledrive.resources.settings_app_lock
import com.drdisagree.teledrive.resources.settings_app_lock_change_pin
import com.drdisagree.teledrive.resources.settings_app_lock_pin_summary
import com.drdisagree.teledrive.resources.settings_app_lock_set_pin
import com.drdisagree.teledrive.resources.settings_app_lock_turn_off_pin
import com.drdisagree.teledrive.resources.settings_archived_shortcut
import com.drdisagree.teledrive.resources.settings_auto_clear_trash
import com.drdisagree.teledrive.resources.settings_auto_lock
import com.drdisagree.teledrive.resources.settings_automatic_backup
import com.drdisagree.teledrive.resources.settings_back_new_media_instantly
import com.drdisagree.teledrive.resources.settings_background_playback
import com.drdisagree.teledrive.resources.settings_backup_folders_title
import com.drdisagree.teledrive.resources.settings_backup_interval
import com.drdisagree.teledrive.resources.settings_backup_results
import com.drdisagree.teledrive.resources.settings_block_screenshots
import com.drdisagree.teledrive.resources.settings_cache_current_size
import com.drdisagree.teledrive.resources.settings_cache_limit
import com.drdisagree.teledrive.resources.settings_cached_previews_thumbnails_temporary
import com.drdisagree.teledrive.resources.settings_change_passphrase
import com.drdisagree.teledrive.resources.settings_choose_folder_device
import com.drdisagree.teledrive.resources.settings_clear_cache_action
import com.drdisagree.teledrive.resources.settings_clear_cache_title
import com.drdisagree.teledrive.resources.settings_clear_thumbnails_action
import com.drdisagree.teledrive.resources.settings_clear_thumbnails_title
import com.drdisagree.teledrive.resources.settings_compact_layout
import com.drdisagree.teledrive.resources.settings_confirm_removing_lock
import com.drdisagree.teledrive.resources.settings_debug_logging
import com.drdisagree.teledrive.resources.settings_dynamic_color
import com.drdisagree.teledrive.resources.settings_encrypt_thumbnails
import com.drdisagree.teledrive.resources.settings_encrypt_uploads
import com.drdisagree.teledrive.resources.settings_encryption_stays_off
import com.drdisagree.teledrive.resources.settings_exclusions
import com.drdisagree.teledrive.resources.settings_failures
import com.drdisagree.teledrive.resources.settings_files_folders_skipped_backup
import com.drdisagree.teledrive.resources.settings_files_sealed_leaving_device
import com.drdisagree.teledrive.resources.settings_files_stay_telegram_channel
import com.drdisagree.teledrive.resources.settings_folder_unreadable
import com.drdisagree.teledrive.resources.settings_free_up_space_title
import com.drdisagree.teledrive.resources.settings_gallery_previews_regenerated_browse
import com.drdisagree.teledrive.resources.settings_gallery_grid_columns
import com.drdisagree.teledrive.resources.settings_gallery_grid_view
import com.drdisagree.teledrive.resources.settings_grid_columns
import com.drdisagree.teledrive.resources.settings_grid_view
import com.drdisagree.teledrive.resources.settings_hidden_shortcut
import com.drdisagree.teledrive.resources.settings_hides_app_screenshots_screen
import com.drdisagree.teledrive.resources.settings_key_backup_stored
import com.drdisagree.teledrive.resources.settings_link_previews
import com.drdisagree.teledrive.resources.settings_link_previews_subtitle
import com.drdisagree.teledrive.resources.settings_local_copies_files_already
import com.drdisagree.teledrive.resources.settings_log
import com.drdisagree.teledrive.resources.settings_log_telegram
import com.drdisagree.teledrive.resources.settings_no_folders_selected
import com.drdisagree.teledrive.resources.settings_no_recovery_passphrase
import com.drdisagree.teledrive.resources.settings_only_charging
import com.drdisagree.teledrive.resources.settings_parallel_downloads
import com.drdisagree.teledrive.resources.settings_parallel_uploads
import com.drdisagree.teledrive.resources.settings_show_transfer_bubble
import com.drdisagree.teledrive.resources.settings_show_transfer_bubble_subtitle
import com.drdisagree.teledrive.resources.settings_transfer_notifications
import com.drdisagree.teledrive.resources.settings_play_videos_load_instead
import com.drdisagree.teledrive.resources.settings_protects_cached_previews_device
import com.drdisagree.teledrive.resources.settings_proxy
import com.drdisagree.teledrive.resources.settings_proxy_subtitle
import com.drdisagree.teledrive.resources.settings_reading_channel
import com.drdisagree.teledrive.resources.settings_rebuild_index_telegram
import com.drdisagree.teledrive.resources.settings_recent_files
import com.drdisagree.teledrive.resources.settings_recent_files_subtitle
import com.drdisagree.teledrive.resources.settings_remove
import com.drdisagree.teledrive.resources.settings_remove_backup_folder
import com.drdisagree.teledrive.resources.settings_removes_session_stored_api
import com.drdisagree.teledrive.resources.settings_require_fingerprint_screen_lock
import com.drdisagree.teledrive.resources.settings_required_before_encrypt
import com.drdisagree.teledrive.resources.settings_restore_encryption_key
import com.drdisagree.teledrive.resources.settings_restores_file_list
import com.drdisagree.teledrive.resources.settings_retry_attempts
import com.drdisagree.teledrive.resources.settings_set
import com.drdisagree.teledrive.resources.settings_set_passphrase
import com.drdisagree.teledrive.resources.settings_share_debug_log
import com.drdisagree.teledrive.resources.settings_share_debug_log_subtitle
import com.drdisagree.teledrive.resources.settings_shown_channels_private_owned
import com.drdisagree.teledrive.resources.settings_shows_archived_collection_home
import com.drdisagree.teledrive.resources.settings_shows_hidden_collection_home
import com.drdisagree.teledrive.resources.settings_skip_files_larger_than
import com.drdisagree.teledrive.resources.settings_state_connected
import com.drdisagree.teledrive.resources.settings_state_connecting
import com.drdisagree.teledrive.resources.settings_state_syncing
import com.drdisagree.teledrive.resources.settings_state_waiting_network
import com.drdisagree.teledrive.resources.settings_stream_downloading
import com.drdisagree.teledrive.resources.settings_switch_drives_create_another
import com.drdisagree.teledrive.resources.settings_telegram_account
import com.drdisagree.teledrive.resources.settings_theme
import com.drdisagree.teledrive.resources.settings_tighter_list_rows_without
import com.drdisagree.teledrive.resources.settings_transfers_wi_fi_only
import com.drdisagree.teledrive.resources.settings_transfers_wi_fi_only_summary
import com.drdisagree.teledrive.resources.settings_turn_off_app_lock
import com.drdisagree.teledrive.resources.settings_unlock_files_encrypted_earlier
import com.drdisagree.teledrive.resources.settings_uploads_photos_videos_soon
import com.drdisagree.teledrive.resources.settings_uploads_stay_unencrypted_set
import com.drdisagree.teledrive.resources.settings_use_wallpaper_colors_available
import com.drdisagree.teledrive.resources.settings_wi_fi_only
import com.drdisagree.teledrive.resources.settings_wi_fi_only_summary
import com.drdisagree.teledrive.resources.settings_dark_style
import com.drdisagree.teledrive.resources.settings_accent
import com.drdisagree.teledrive.resources.settings_accent_default
import com.drdisagree.teledrive.resources.settings_accent_follow_system
import com.drdisagree.teledrive.resources.settings_accent_follow_system_subtitle
import com.drdisagree.teledrive.resources.settings_transfer_widget_preview
import com.drdisagree.teledrive.resources.settings_accent_follow_unread
import com.drdisagree.teledrive.resources.settings_accent_follow_current
import com.drdisagree.teledrive.resources.settings_accent_custom
import com.drdisagree.teledrive.resources.settings_accent_custom_title
import com.drdisagree.teledrive.resources.settings_accent_hue
import com.drdisagree.teledrive.resources.settings_accent_hex_hint
import com.drdisagree.teledrive.resources.settings_accent_invalid
import com.drdisagree.teledrive.resources.settings_interface_scale
import com.drdisagree.teledrive.resources.settings_interface_scale_subtitle
import com.drdisagree.teledrive.resources.settings_pdf_engine
import com.drdisagree.teledrive.resources.settings_pdf_engine_built_in
import com.drdisagree.teledrive.resources.settings_pdf_engine_system
import com.drdisagree.teledrive.resources.settings_preferred_audio_language
import com.drdisagree.teledrive.resources.settings_preferred_subtitle_language
import com.drdisagree.teledrive.resources.settings_no_preference
import com.drdisagree.teledrive.resources.theme_dark_gray
import com.drdisagree.teledrive.resources.common_save
import com.drdisagree.teledrive.resources.theme_dark
import com.drdisagree.teledrive.resources.theme_labels
import com.drdisagree.teledrive.resources.theme_light
import com.drdisagree.teledrive.resources.theme_system
import com.drdisagree.teledrive.resources.trash
import com.drdisagree.teledrive.resources.trash_clear_labels
import com.drdisagree.teledrive.core.telegram.TelegramConnectionState
import com.drdisagree.teledrive.domain.model.AppTheme
import com.drdisagree.teledrive.domain.model.LayoutDensity
import com.drdisagree.teledrive.domain.model.ViewMode
import com.drdisagree.teledrive.presentation.platform.LocalDownloadLocationConfigurable
import com.drdisagree.teledrive.resources.settings_download_location
import com.drdisagree.teledrive.resources.settings_download_location_default
import com.drdisagree.teledrive.resources.settings_download_location_reset
import com.drdisagree.teledrive.resources.settings_use_native_file_picker
import com.drdisagree.teledrive.resources.settings_use_native_file_picker_subtitle
import com.drdisagree.teledrive.resources.settings_free_up_none
import com.drdisagree.teledrive.resources.settings_free_up_subtitle
import com.drdisagree.teledrive.presentation.platform.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.LocalStandardFolders
import com.drdisagree.teledrive.presentation.platform.LocalDeviceOwnerGate
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import com.drdisagree.teledrive.presentation.platform.LocalAppVersion
import com.drdisagree.teledrive.presentation.platform.LocalFilePicker
import com.drdisagree.teledrive.presentation.platform.LocalFilePickerStatus
import com.drdisagree.teledrive.presentation.platform.LocalFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.PickResult
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.common.CollectSnackbarMessages
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.presentation.components.ChoiceDialog
import com.drdisagree.teledrive.presentation.components.middleMouseAutoscroll
import com.drdisagree.teledrive.presentation.components.ConfirmDialog
import com.drdisagree.teledrive.presentation.components.LoadingState
import com.drdisagree.teledrive.presentation.components.liftedTopAppBarColors
import com.drdisagree.teledrive.presentation.components.rememberToolbarLift
import com.drdisagree.teledrive.resources.settings_block_screenshots_app_lock
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import com.drdisagree.teledrive.presentation.components.DesktopVerticalScrollContainer

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsSectionScreen(
    section: SettingsSectionType,
    onOpenChannels: () -> Unit,
    onBack: () -> Unit,
    onOpenExclusions: () -> Unit,
    onOpenProxy: () -> Unit,
    onLoggedOut: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var confirmLogout by remember { mutableStateOf(false) }
    var confirmClearCache by remember { mutableStateOf(false) }
    var confirmResetPage by remember { mutableStateOf(false) }
    var confirmResetAll by remember { mutableStateOf(false) }

    val deleteConsentLauncher = LocalDeleteConsentLauncher.current

    CollectSnackbarMessages(viewModel.messages, snackbarHostState)
    val fileSharer = LocalFileSharer.current
    val logChooserTitle = stringResource(Res.string.settings_share_debug_log)
    LaunchedEffect(Unit) {
        viewModel.shareRequests.collect { request ->
            val result = fileSharer.share(
                request.paths, request.mimeType, logChooserTitle
            )
            request.onResult?.invoke(result)
        }
    }
    LaunchedEffect(Unit) {
        viewModel.deleteConsentRequests.collect { request ->
            deleteConsentLauncher.launch(request) { granted ->
                if (granted) viewModel.freeUpSpace()
            }
        }
    }

    // Keyed by section: the same composable serves every
    // section, so an unkeyed scroll state carried the previous
    // page's scroll into the next — headings arrived clipped
    // and pre-scrolled (2.1.6). Every section opens at the top.
    val scrollState = remember(section) {
        androidx.compose.foundation.ScrollState(0)
    }
    val lifted by rememberToolbarLift(scrollState)

    Scaffold(
        snackbarHost = { com.drdisagree.teledrive.presentation.components.BottomBarSnackbarHost(snackbarHostState) },
        topBar = {
            Column {
            TopAppBar(
                colors = liftedTopAppBarColors(lifted),
                title = { Text(stringResource(section.titleRes)) },
                navigationIcon = {
                    TooltipIconButton(
                        tooltip = stringResource(Res.string.common_back),
                        onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(Res.string.common_back)
                        )
                    }
                }
            )
            if (lifted) {
                androidx.compose.material3.HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant
                )
            }
            }
        }
    ) { padding ->
        // Playback renders immediately with the preferences it has
        // (they update in place when the flow lands): gating it on
        // the combined loading state — cache stats, connection, user
        // — showed a blank white spinner for ~2s (2.1.6 verdict).
        if (state.loading && section != SettingsSectionType.PLAYBACK) {
            LoadingState(modifier = Modifier.padding(padding))
            return@Scaffold
        }
        // Restored settings tools (parity items 33-36) own lazy lists,
        // so they render full height instead of inside the scrolling
        // column below.
        val toolSection: (@Composable () -> Unit)? = when (section) {
            SettingsSectionType.CACHE_MANAGER -> ({ CacheManagerSection() })
            SettingsSectionType.STORAGE_EXPLORER -> ({ StorageExplorerSection() })
            SettingsSectionType.LOCAL_COPIES -> ({ LocalCopiesSection() })
            SettingsSectionType.THUMBNAIL_MANAGER -> ({ ThumbnailManagerSection() })
            SettingsSectionType.STORAGE_BY_KIND -> ({ StorageByKindSection(viewModel) })
            else -> null
        }
        if (toolSection != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = padding.calculateTopPadding(),
                        bottom = padding.calculateBottomPadding(),
                        // Same chevron-pill gutter as the
                        // scrolling sections.
                        end = 88.dp
                    )
            ) {
                toolSection()
            }
            return@Scaffold
        }
        DesktopVerticalScrollContainer(
            state = scrollState,
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = padding.calculateTopPadding(),
                    bottom = padding.calculateBottomPadding()
                )
        ) {
        Column(
            modifier = Modifier
                // Settings max width 640dp, centred (Q3). The
                // chevron pill/scrollbar gutter is the scroll
                // container's 44dp at the pane edge; centring
                // keeps toggles clear of it and of the widget.
                .widthIn(
                    max = com.drdisagree.teledrive.presentation
                        .components.LayoutMaxWidth.SETTINGS_DP.dp
                )
                .align(Alignment.TopCenter)
                .fillMaxSize()
                .middleMouseAutoscroll(scrollState)
                .verticalScroll(scrollState)
                .padding(bottom = 24.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            when (section) {
                SettingsSectionType.ACCOUNT -> AccountSection(
                    onPickChannel = onOpenChannels,
                    state = state,
                    viewModel = viewModel,
                    onLogout = { confirmLogout = true }
                )

                SettingsSectionType.BACKUP -> BackupSection(
                    state = state,
                    viewModel = viewModel,
                    onOpenExclusions = onOpenExclusions
                )

                SettingsSectionType.STORAGE -> StorageSection(
                    state = state,
                    viewModel = viewModel,
                    onClearCache = { confirmClearCache = true }
                )

                SettingsSectionType.PERMISSIONS ->
                    PermissionsSection(viewModel.permissionChecker)

                SettingsSectionType.SECURITY -> SecuritySection(state, viewModel)
                SettingsSectionType.APPEARANCE -> AppearanceSection(state, viewModel)
                SettingsSectionType.PLAYBACK -> PlaybackSection(state, viewModel)
                SettingsSectionType.NOTIFICATIONS -> NotificationsSection(state, viewModel)
                SettingsSectionType.ADVANCED -> AdvancedSection(
                    state = state,
                    viewModel = viewModel,
                    onOpenProxy = onOpenProxy
                )
                SettingsSectionType.DIAGNOSTICS -> DiagnosticsSection(viewModel)

                SettingsSectionType.KEYBOARD -> KeyboardShortcutsSection(state, viewModel)

                SettingsSectionType.CONTEXT_MENU -> ContextMenuSection(state, viewModel)

                SettingsSectionType.ABOUT -> AboutSection(state, viewModel)
                // Tool sections return early above; listed for exhaustiveness.
                SettingsSectionType.CACHE_MANAGER,
                SettingsSectionType.STORAGE_EXPLORER,
                SettingsSectionType.LOCAL_COPIES,
                SettingsSectionType.STORAGE_BY_KIND,
                SettingsSectionType.THUMBNAIL_MANAGER -> Unit
            }
            // Part 11.1: per-page reset, offered only while the page
            // actually differs from the defaults (the changed mark);
            // the full reset lives on Advanced beside the other
            // whole-app actions. Keyboard has its own reset-all in-page.
            val resetPage = section.resetPage
                .takeIf { section != SettingsSectionType.KEYBOARD }
            val pageDiffers = resetPage != null &&
                SettingsResets.pageChanged(state.preferences, resetPage)
            val anyDiffers = SettingsResets.anyChanged(state.preferences)
            if (resetPage != null && (pageDiffers || (section == SettingsSectionType.ADVANCED && anyDiffers))) {
                SettingsGroup {
                    add(visible = pageDiffers) {
                        SettingsClickRow(
                            title = stringResource(Res.string.settings_reset_page),
                            titleColor = MaterialTheme.colorScheme.error,
                            onClick = { confirmResetPage = true }
                        )
                    }
                    add(visible = section == SettingsSectionType.ADVANCED && anyDiffers) {
                        SettingsClickRow(
                            title = stringResource(Res.string.settings_reset_all),
                            titleColor = MaterialTheme.colorScheme.error,
                            onClick = { confirmResetAll = true }
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp + padding.calculateBottomPadding()))
        }
        }
    }

    if (confirmLogout) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_log_telegram),
            message = stringResource(Res.string.settings_files_stay_telegram_channel),
            confirmLabel = stringResource(Res.string.settings_log),
            destructive = true,
            onConfirm = {
                confirmLogout = false
                viewModel.logout(onLoggedOut)
            },
            onDismiss = { confirmLogout = false }
        )
    }
    if (confirmResetPage) {
        val page = section.resetPage
        ConfirmDialog(
            title = stringResource(Res.string.settings_reset_page),
            message = stringResource(Res.string.settings_reset_page_message),
            confirmLabel = stringResource(Res.string.settings_reset_action),
            destructive = true,
            onConfirm = {
                confirmResetPage = false
                if (page != null) viewModel.resetPage(page)
            },
            onDismiss = { confirmResetPage = false }
        )
    }

    if (confirmResetAll) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_reset_all),
            message = stringResource(Res.string.settings_reset_all_message),
            confirmLabel = stringResource(Res.string.settings_reset_action),
            destructive = true,
            onConfirm = {
                confirmResetAll = false
                viewModel.resetAllSettings()
            },
            onDismiss = { confirmResetAll = false }
        )
    }

    if (confirmClearCache) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_clear_cache_title),
            message = stringResource(Res.string.settings_cached_previews_thumbnails_temporary),
            confirmLabel = stringResource(Res.string.settings_clear_cache_action),
            onConfirm = {
                confirmClearCache = false
                viewModel.clearCache()
            },
            onDismiss = { confirmClearCache = false }
        )
    }

    // Item 21: exact-replace import confirm, counts first.
    val backupPreview by viewModel.backupImportPreview.collectAsStateWithLifecycle()
    backupPreview?.let { preview ->
        ConfirmDialog(
            title = "Restore settings backup?",
            message = "This replaces your settings exactly: " +
                preview.restoreCount + " settings restored, " +
                preview.removeCount + " current settings removed" +
                if (preview.skippedCount > 0) {
                    ", " + preview.skippedCount + " entries skipped (secrets are never restored)"
                } else {
                    ""
                } + ". Your login is not touched.",
            confirmLabel = "Restore",
            destructive = true,
            onConfirm = viewModel::confirmImportSettingsBackup,
            onDismiss = viewModel::dismissImportSettingsBackup
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AccountSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onPickChannel: () -> Unit,
    onLogout: () -> Unit
) {
    val indexedSoFar by viewModel.indexedSoFar.collectAsStateWithLifecycle()

    SettingsGroup {
        add {
            SettingsInfoRow(
                title = state.user?.let {
                    listOf(it.firstName, it.lastName).filter(String::isNotBlank)
                        .joinToString(" ")
                } ?: stringResource(Res.string.settings_telegram_account),
                subtitle = buildString {
                    state.user?.phoneNumber?.let { append("+$it · ") }
                    append(
                        when (state.connection) {
                            TelegramConnectionState.READY -> stringResource(Res.string.settings_state_connected)
                            TelegramConnectionState.UPDATING -> stringResource(Res.string.settings_state_syncing)
                            TelegramConnectionState.CONNECTING -> stringResource(Res.string.settings_state_connecting)
                            TelegramConnectionState.WAITING_FOR_NETWORK ->
                                stringResource(Res.string.settings_state_waiting_network)
                        }
                    )
                    if (state.user?.isPremium == true) append(" · Premium (4 GB uploads)")
                },
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_rebuild_index_telegram),
                subtitle = when {
                    state.syncing && indexedSoFar > 0 -> pluralStringResource(
                        Res.plurals.rebuild_indexed_files,
                        indexedSoFar,
                        indexedSoFar
                    )
                    state.syncing -> stringResource(Res.string.settings_reading_channel)
                    else -> stringResource(Res.string.settings_restores_file_list)
                },
                onClick = { if (!state.syncing) viewModel.resync() },
                trailing = if (state.syncing) {
                    { LoadingIndicator(modifier = Modifier.size(24.dp)) }
                } else null
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.common_storage_channels),
                subtitle = stringResource(Res.string.settings_switch_drives_create_another),
                onClick = onPickChannel
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_log),
                subtitle = stringResource(Res.string.settings_removes_session_stored_api),
                titleColor = MaterialTheme.colorScheme.error,
                onClick = onLogout
            )
        }
    }
}

@Composable
private fun BackupSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onOpenExclusions: () -> Unit
) {
    val prefs = state.preferences
    var folderToRemove by remember { mutableStateOf<String?>(null) }
    val folderUnreadableMessage = UiText.Resource(Res.string.settings_folder_unreadable)
    val folderPicker = LocalFolderPicker.current
    val onPickBackupFolder = {
        folderPicker.pick { result ->
            when (result) {
                is PickResult.Canceled -> Unit
                is PickResult.Unreadable -> viewModel.notify(folderUnreadableMessage)
                is PickResult.Picked -> viewModel.addBackupFolder(result.path)
            }
        }
    }
    var showIntervalDialog by remember { mutableStateOf(false) }
    var showSizeLimitDialog by remember { mutableStateOf(false) }

    if (showIntervalDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_backup_interval),
            options = intervalOptions.map { it to intervalLabel(it) },
            selected = prefs.backupIntervalHours,
            onSelect = { hours ->
                showIntervalDialog = false
                viewModel.update { it.copy(backupIntervalHours = hours) }
            },
            onDismiss = { showIntervalDialog = false }
        )
    }
    if (showSizeLimitDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_skip_files_larger_than),
            options = sizeLimitOptions.map { it to sizeLimitLabel(it) },
            selected = prefs.backupMaxFileSizeMb,
            onSelect = { limit ->
                showSizeLimitDialog = false
                viewModel.update { it.copy(backupMaxFileSizeMb = limit) }
            },
            onDismiss = { showSizeLimitDialog = false }
        )
    }

    folderToRemove?.let { folder ->
        ConfirmDialog(
            title = stringResource(Res.string.settings_remove_backup_folder),
            message = stringResource(Res.string.backup_folder_remove_message, folder),
            confirmLabel = stringResource(Res.string.settings_remove),
            destructive = true,
            onConfirm = {
                folderToRemove = null
                viewModel.removeBackupFolder(folder)
            },
            onDismiss = { folderToRemove = null }
        )
    }

    SettingsGroup {
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_automatic_backup),
                checked = prefs.autoBackupEnabled,
                onChange = { value ->
                    viewModel.update { it.copy(autoBackupEnabled = value) }
                }
            )
        }
        add(visible = prefs.autoBackupEnabled) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_back_new_media_instantly),
                subtitle = stringResource(Res.string.settings_uploads_photos_videos_soon),
                checked = prefs.instantBackupEnabled,
                onChange = { value ->
                    viewModel.update { it.copy(instantBackupEnabled = value) }
                }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_backup_interval),
                subtitle = if (prefs.instantBackupEnabled && prefs.autoBackupEnabled) {
                    stringResource(
                        Res.string.backup_interval_with_sweep,
                        intervalLabel(prefs.backupIntervalHours)
                    )
                } else {
                    intervalLabel(prefs.backupIntervalHours)
                },
                onClick = { showIntervalDialog = true }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_wi_fi_only),
                subtitle = stringResource(Res.string.settings_wi_fi_only_summary),
                checked = prefs.backupWifiOnly,
                onChange = { value -> viewModel.update { it.copy(backupWifiOnly = value) } }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_only_charging),
                checked = prefs.backupChargingOnly,
                onChange = { value ->
                    viewModel.update { it.copy(backupChargingOnly = value) }
                }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_skip_files_larger_than),
                subtitle = sizeLimitLabel(prefs.backupMaxFileSizeMb),
                onClick = { showSizeLimitDialog = true }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_exclusions),
                subtitle = stringResource(Res.string.settings_files_folders_skipped_backup),
                onClick = onOpenExclusions
            )
        }
    }
    Spacer(Modifier.height(16.dp))
    SettingsSectionTitle(stringResource(Res.string.settings_backup_folders_title))

    val backupFolders by viewModel.backupFolders.collectAsStateWithLifecycle()

    if (prefs.autoBackupEnabled && backupFolders.isEmpty()) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Text(
                text = stringResource(Res.string.settings_no_folders_selected),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(16.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
    }

    val standardFolders = LocalStandardFolders.current
    val standardPaths = standardFolders.map { it.path }.toSet()
    val customFolders = backupFolders.filterNot { it in standardPaths }
    SettingsGroup {
        standardFolders.forEach { folder ->
            add {
                SettingsSwitchRow(
                    title = stringResource(folder.label),
                    subtitle = folder.path,
                    checked = folder.path in backupFolders,
                    onChange = { checked ->
                        if (checked) {
                            viewModel.addBackupFolder(folder.path)
                        } else {
                            viewModel.removeBackupFolder(folder.path)
                        }
                    }
                )
            }
        }
        customFolders.forEach { folder ->
            add {
                SettingsClickRow(
                    title = folder.substringAfterLast('/'),
                    subtitle = stringResource(Res.string.backup_folder_subtitle, folder),
                    onClick = { folderToRemove = folder }
                )
            }
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_add_another_folder),
                subtitle = stringResource(Res.string.settings_choose_folder_device),
                onClick = { onPickBackupFolder() }
            )
        }
    }
}

/**
 * Diagnostics (spec §3.7): storage use, the frame-budget snapshot, the
 * redacted problem report (the exact text is shown before copying),
 * and the one-file settings backup/restore.
 */
@Composable
private fun DiagnosticsSection(viewModel: SettingsViewModel) {
    val snapshot by viewModel.diagnostics.collectAsStateWithLifecycle()
    val reportText by viewModel.reportText.collectAsStateWithLifecycle()
    val appVersion = LocalAppVersion.current
    val filePicker = LocalFilePicker.current
    val clipboardManager = LocalClipboardManager.current

    LaunchedEffect(Unit) { viewModel.loadDiagnostics() }

    SettingsSectionTitle(stringResource(Res.string.settings_diagnostics_storage))
    SettingsGroup {
        snapshot?.storage?.forEach { use ->
            add {
                SettingsInfoRow(
                    title = use.label,
                    trailing = { Text(Formatters.bytes(use.bytes)) }
                )
            }
        }
    }

    SettingsSectionTitle(stringResource(Res.string.settings_diagnostics_frames))
    SettingsGroup {
        add {
            Text(
                text = snapshot?.frameSummary
                    ?: stringResource(Res.string.settings_diagnostics_frames_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }

    SettingsSectionTitle(stringResource(Res.string.settings_report_problem))
    SettingsGroup {
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_report_problem),
                subtitle = stringResource(Res.string.settings_report_explainer),
                onClick = { viewModel.buildProblemReport(appVersion) }
            )
        }
    }

    SettingsSectionTitle(stringResource(Res.string.settings_backup_title))
    SettingsGroup {
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_backup_save),
                subtitle = stringResource(Res.string.settings_backup_explainer),
                onClick = viewModel::exportSettingsBackup
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_backup_restore),
                onClick = {
                    filePicker.pick { result ->
                        if (result is PickResult.Picked) {
                            viewModel.importSettingsBackup(result.path)
                        }
                    }
                }
            )
        }
    }

    reportText?.let { text ->
        AlertDialog(
            onDismissRequest = viewModel::dismissProblemReport,
            title = { Text(stringResource(Res.string.settings_report_problem)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = dialogContentMaxHeight(fraction = 0.6f, max = 640.dp))
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(stringResource(Res.string.settings_report_explainer))
                    Spacer(Modifier.height(12.dp))
                    SelectionContainer {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(text))
                        viewModel.dismissProblemReport()
                    },
                    shapes = ButtonDefaults.shapes()
                ) { Text(stringResource(Res.string.settings_report_copy)) }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = viewModel::dismissProblemReport,
                    shapes = ButtonDefaults.shapes()
                ) { Text(stringResource(Res.string.common_dismiss)) }
            }
        )
    }
}

@Composable
private fun StorageSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onClearCache: () -> Unit
) {
    val prefs = state.preferences
    val reclaimable by viewModel.reclaimableBytes.collectAsStateWithLifecycle()
    var showTrashDialog by remember { mutableStateOf(false) }
    var showPickerChoiceDialog by remember { mutableStateOf(false) }
    var confirmFreeUpSpace by remember { mutableStateOf(false) }
    var confirmClearThumbnails by remember { mutableStateOf(false) }

    if (confirmClearThumbnails) {
        ConfirmDialog(
            title = stringResource(Res.string.settings_clear_thumbnails_title),
            message = stringResource(Res.string.settings_gallery_previews_regenerated_browse),
            confirmLabel = stringResource(Res.string.common_clear),
            onConfirm = {
                confirmClearThumbnails = false
                viewModel.clearThumbnails()
            },
            onDismiss = { confirmClearThumbnails = false }
        )
    }

    if (confirmFreeUpSpace) {
        ConfirmDialog(
            title = stringResource(
                Res.string.settings_free_up_space_title,
                Formatters.bytes(reclaimable)
            ),
            message = stringResource(Res.string.settings_local_copies_files_already),
            confirmLabel = stringResource(Res.string.common_free_space),
            destructive = true,
            onConfirm = {
                confirmFreeUpSpace = false
                viewModel.freeUpSpace()
            },
            onDismiss = { confirmFreeUpSpace = false }
        )
    }

    if (showTrashDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_auto_clear_trash),
            options = trashDayOptions.map { it to trashDaysLabel(it) },
            selected = prefs.trashAutoClearDays,
            onSelect = { days ->
                showTrashDialog = false
                viewModel.update { it.copy(trashAutoClearDays = days) }
            },
            onDismiss = { showTrashDialog = false }
        )
    }

    if (showPickerChoiceDialog) {
        val pickerStatus = LocalFilePickerStatus.current
        fun pickerLabel(
            choice: FilePickerChoice,
            name: String,
            description: String
        ): String {
            val status = pickerStatus[choice]
            return if (status.isNullOrBlank()) {
                "$name — $description"
            } else {
                "$name — $status"
            }
        }
        ChoiceDialog(
            title = stringResource(Res.string.settings_picker_choice),
            options = listOf(
                FilePickerChoice.OURS to pickerLabel(
                    FilePickerChoice.OURS,
                    stringResource(Res.string.settings_picker_choice_ours),
                    stringResource(
                        Res.string.settings_picker_choice_ours_subtitle
                    )
                ),
                FilePickerChoice.WINDOWS to pickerLabel(
                    FilePickerChoice.WINDOWS,
                    stringResource(Res.string.settings_picker_choice_windows),
                    stringResource(
                        Res.string.settings_picker_choice_windows_subtitle
                    )
                ),
                FilePickerChoice.RUSTYFILES to pickerLabel(
                    FilePickerChoice.RUSTYFILES,
                    stringResource(
                        Res.string.settings_picker_choice_rustyfiles
                    ),
                    stringResource(
                        Res.string.settings_picker_choice_rustyfiles_subtitle
                    )
                ),
                FilePickerChoice.ARKE to pickerLabel(
                    FilePickerChoice.ARKE,
                    stringResource(Res.string.settings_picker_choice_arke),
                    stringResource(
                        Res.string.settings_picker_choice_arke_subtitle
                    )
                )
            ),
            selected = prefs.filePickerChoice,
            onSelect = { choice ->
                showPickerChoiceDialog = false
                viewModel.update {
                    it.copy(
                        filePickerChoice = choice,
                        useNativeFilePicker =
                            choice == FilePickerChoice.WINDOWS
                    )
                }
            },
            onDismiss = { showPickerChoiceDialog = false }
        )
    }

    val downloadLocationConfigurable = LocalDownloadLocationConfigurable.current
    val downloadFolderPicker = LocalFolderPicker.current
    val showNativePickerSetting =
        LocalPlatformCapabilities.current.supportsExplicitPickerChoice
    SettingsGroup {
        add(visible = downloadLocationConfigurable) {
            SettingsClickRow(
                title = stringResource(Res.string.settings_download_location),
                subtitle = prefs.downloadDirectory
                    ?: stringResource(Res.string.settings_download_location_default),
                onClick = {
                    downloadFolderPicker.pick { result ->
                        if (result is PickResult.Picked) {
                            viewModel.update { it.copy(downloadDirectory = result.path) }
                        }
                    }
                }
            )
        }
        add(visible = showNativePickerSetting) {
            val pickerStatus = LocalFilePickerStatus.current
            SettingsClickRow(
                title = stringResource(Res.string.settings_picker_choice),
                subtitle = listOfNotNull(
                    stringResource(
                        when (prefs.filePickerChoice) {
                            FilePickerChoice.OURS ->
                                Res.string.settings_picker_choice_ours
                            FilePickerChoice.WINDOWS ->
                                Res.string.settings_picker_choice_windows
                            FilePickerChoice.RUSTYFILES ->
                                Res.string.settings_picker_choice_rustyfiles
                            FilePickerChoice.ARKE ->
                                Res.string.settings_picker_choice_arke
                        }
                    ),
                    pickerStatus[prefs.filePickerChoice]
                ).joinToString(" — "),
                onClick = { showPickerChoiceDialog = true }
            )
        }
        add(visible = downloadLocationConfigurable && prefs.downloadDirectory != null) {
            SettingsClickRow(
                title = stringResource(Res.string.settings_download_location_reset),
                subtitle = stringResource(Res.string.settings_download_location_default),
                onClick = { viewModel.update { it.copy(downloadDirectory = null) } }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_delete_after_upload),
                subtitle = stringResource(Res.string.settings_delete_after_upload_summary),
                checked = prefs.deleteAfterUpload,
                onChange = { value ->
                    viewModel.update { it.copy(deleteAfterUpload = value) }
                }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.common_free_space),
                subtitle = if (reclaimable > 0) {
                    stringResource(
                        Res.string.settings_free_up_subtitle,
                        Formatters.bytes(reclaimable)
                    )
                } else {
                    stringResource(Res.string.settings_free_up_none)
                },
                onClick = {
                    if (reclaimable > 0) {
                        confirmFreeUpSpace = true
                    } else {
                        viewModel.reportNothingToFree()
                    }
                }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_clear_cache_action),
                // pc2116: measuring first, then clearable cache AND
                // total on this computer — never piles alone.
                subtitle = if (state.cacheStats.measured) {
                    "${Formatters.bytes(state.cacheStats.clearableCacheBytes)} cache · " +
                        "${Formatters.bytes(state.cacheStats.totalOnComputerBytes)} " +
                        "on this computer" +
                        if (state.cacheStats.partial) {
                            " (partial count — part could not be read)"
                        } else {
                            ""
                        }
                } else {
                    "Measuring storage…"
                },
                onClick = onClearCache
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_clear_thumbnails_action),
                subtitle = if (state.cacheStats.measured) {
                    Formatters.bytes(state.cacheStats.thumbnailBytes)
                } else {
                    "Measuring storage…"
                },
                onClick = { confirmClearThumbnails = true }
            )
        }
        add {
            SettingsSliderRow(
                title = stringResource(Res.string.settings_cache_limit),
                value = prefs.maxCacheSizeMb / 256,
                range = 1..16,
                onChange = { value ->
                    viewModel.update { it.copy(maxCacheSizeMb = value * 256) }
                },
                valueLabel = { Formatters.bytes(it * 256L * 1024 * 1024) }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_auto_clear_trash),
                subtitle = trashDaysLabel(prefs.trashAutoClearDays),
                onClick = { showTrashDialog = true }
            )
        }
    }
}

@Composable
private fun SecuritySection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val encryptionOffMessage = UiText.Resource(Res.string.settings_encryption_stays_off)
    val prefs = state.preferences
    val deviceOwnerGate = LocalDeviceOwnerGate.current
    val keyBackupWorking by viewModel.keyBackupWorking.collectAsStateWithLifecycle()
    val lockPromptTitle = stringResource(Res.string.settings_turn_off_app_lock)
    val lockPromptSubtitle = stringResource(Res.string.settings_confirm_removing_lock)
    var showLockTimeoutDialog by remember { mutableStateOf(false) }
    // Desktop app lock: set/change/verify the PIN (see AppLockPinDialog).
    var pinDialog by remember { mutableStateOf<PinDialogMode?>(null) }
    var showKeyBackupDialog by remember { mutableStateOf(false) }
    var showKeyRestoreDialog by remember { mutableStateOf(false) }
    val keyHint by viewModel.keyHint.collectAsStateWithLifecycle()
    var enablingEncryption by remember { mutableStateOf(false) }

    if (showKeyBackupDialog) {
        KeyBackupDialog(
            working = keyBackupWorking,
            onConfirm = { passphrase, hint ->
                showKeyBackupDialog = false
                viewModel.backUpEncryptionKey(passphrase, hint, enablingEncryption)
                enablingEncryption = false
            },
            onDismiss = {
                showKeyBackupDialog = false
                if (enablingEncryption) {
                    enablingEncryption = false
                    viewModel.notify(encryptionOffMessage)
                }
            }
        )
    }
    if (showKeyRestoreDialog) {
        KeyRestoreDialog(
            working = keyBackupWorking,
            hint = keyHint,
            onShowHint = viewModel::loadKeyHint,
            onConfirm = { passphrase ->
                showKeyRestoreDialog = false
                viewModel.restoreEncryptionKey(passphrase)
            },
            onDismiss = { showKeyRestoreDialog = false }
        )
    }

    if (prefs.encryptFiles && !prefs.keyBackupCreated) {
        KeyBackupWarning(
            onSetPassphrase = {
                enablingEncryption = false
                showKeyBackupDialog = true
            }
        )
        Spacer(Modifier.height(12.dp))
    }

    if (showLockTimeoutDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_auto_lock),
            options = lockTimeoutOptions.map { it to lockTimeoutLabel(it) },
            selected = prefs.autoLockTimeoutMinutes,
            onSelect = { minutes ->
                showLockTimeoutDialog = false
                viewModel.update { it.copy(autoLockTimeoutMinutes = minutes) }
            },
            onDismiss = { showLockTimeoutDialog = false }
        )
    }

    val capabilities = LocalPlatformCapabilities.current
    pinDialog?.let { mode ->
        AppLockPinDialog(
            title = stringResource(
                when (mode) {
                    PinDialogMode.SET_AND_ENABLE -> Res.string.settings_app_lock_set_pin
                    PinDialogMode.CHANGE -> Res.string.settings_app_lock_change_pin
                    PinDialogMode.VERIFY_DISABLE ->
                        Res.string.settings_app_lock_turn_off_pin
                }
            ),
            currentPinHash = if (mode == PinDialogMode.SET_AND_ENABLE) {
                ""
            } else {
                prefs.appLockPinHash
            },
            setNewPin = mode != PinDialogMode.VERIFY_DISABLE,
            onConfirmed = { pin ->
                pinDialog = null
                when (mode) {
                    PinDialogMode.SET_AND_ENABLE -> viewModel.update {
                        it.copy(
                            appLockEnabled = true,
                            appLockPinHash = AppLockPin.hash(pin)
                        )
                    }

                    PinDialogMode.CHANGE -> viewModel.update {
                        it.copy(appLockPinHash = AppLockPin.hash(pin))
                    }

                    PinDialogMode.VERIFY_DISABLE -> viewModel.update {
                        it.copy(appLockEnabled = false)
                    }
                }
            },
            onDismiss = { pinDialog = null }
        )
    }
    SettingsGroup {
        add(visible = capabilities.supportsAppLock) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_app_lock),
                subtitle = stringResource(
                    if (capabilities.appLockUsesPin) {
                        Res.string.settings_app_lock_pin_summary
                    } else {
                        Res.string.settings_require_fingerprint_screen_lock
                    }
                ),
                checked = prefs.appLockEnabled,
                onChange = { value ->
                    when {
                        value && capabilities.appLockUsesPin &&
                            prefs.appLockPinHash.isEmpty() ->
                            pinDialog = PinDialogMode.SET_AND_ENABLE

                        value -> viewModel.update { it.copy(appLockEnabled = true) }
                        capabilities.appLockUsesPin &&
                            prefs.appLockPinHash.isNotEmpty() ->
                            pinDialog = PinDialogMode.VERIFY_DISABLE

                        else -> deviceOwnerGate.require(
                            title = lockPromptTitle,
                            subtitle = lockPromptSubtitle,
                            onDenied = { error ->
                                error?.let { viewModel.notify(UiText.Plain(it)) }
                            }
                        ) {
                            viewModel.update { it.copy(appLockEnabled = false) }
                        }
                    }
                }
            )
        }
        add(
            visible = capabilities.supportsAppLock && capabilities.appLockUsesPin &&
                prefs.appLockEnabled && prefs.appLockPinHash.isNotEmpty()
        ) {
            SettingsClickRow(
                title = stringResource(Res.string.settings_app_lock_change_pin),
                onClick = { pinDialog = PinDialogMode.CHANGE }
            )
        }
        add(visible = capabilities.supportsAppLock && prefs.appLockEnabled) {
            SettingsClickRow(
                title = stringResource(Res.string.settings_auto_lock),
                subtitle = lockTimeoutLabel(prefs.autoLockTimeoutMinutes),
                onClick = { showLockTimeoutDialog = true }
            )
        }
        add(visible = capabilities.supportsScreenCaptureBlocking) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_block_screenshots),
                subtitle = if (prefs.appLockEnabled) {
                    stringResource(Res.string.settings_block_screenshots_app_lock)
                } else {
                    stringResource(Res.string.settings_hides_app_screenshots_screen)
                },
                checked = prefs.blockScreenCapture || prefs.appLockEnabled,
                enabled = !prefs.appLockEnabled,
                onChange = { value ->
                    viewModel.update { it.copy(blockScreenCapture = value) }
                }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_encrypt_uploads),
                subtitle = stringResource(Res.string.settings_files_sealed_leaving_device),
                checked = prefs.encryptFiles,
                onChange = { value ->
                    if (value) {
                        if (prefs.keyBackupCreated) {
                            viewModel.enableEncryption()
                        } else {
                            enablingEncryption = true
                            showKeyBackupDialog = true
                        }
                    } else {
                        viewModel.disableEncryption()
                    }
                }
            )
        }
        add(visible = prefs.encryptFiles) {
            SettingsClickRow(
                title = if (prefs.keyBackupCreated) {
                    stringResource(Res.string.settings_change_passphrase)
                } else {
                    stringResource(Res.string.settings_set_passphrase)
                },
                subtitle = if (prefs.keyBackupCreated) {
                    stringResource(Res.string.settings_key_backup_stored)
                } else {
                    stringResource(Res.string.settings_required_before_encrypt)
                },
                onClick = {
                    enablingEncryption = false
                    showKeyBackupDialog = true
                }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_restore_encryption_key),
                subtitle = stringResource(Res.string.settings_unlock_files_encrypted_earlier),
                onClick = { showKeyRestoreDialog = true }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_encrypt_thumbnails),
                subtitle = stringResource(Res.string.settings_protects_cached_previews_device),
                checked = prefs.encryptThumbnails,
                onChange = { value ->
                    viewModel.update { it.copy(encryptThumbnails = value) }
                }
            )
        }
    }
}

@Composable
private fun KeyBackupWarning(onSetPassphrase: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.settings_no_recovery_passphrase),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = stringResource(Res.string.settings_uploads_stay_unencrypted_set),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Spacer(Modifier.width(12.dp))
            TextButton(onClick = onSetPassphrase) {
                Text(
                    text = stringResource(Res.string.settings_set),
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun AppearanceSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val prefs = state.preferences
    val capabilities = LocalPlatformCapabilities.current
    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showDarkStyleDialog by remember { mutableStateOf(false) }
    var showAccentDialog by remember { mutableStateOf(false) }
    var widgetColourPicker by remember {
        mutableStateOf<Pair<
            com.drdisagree.teledrive.domain.model.TransferWidgetKind,
            Boolean
        >?>(null)
    }
    var showPreviewBackgroundDialog by remember { mutableStateOf(false) }

    if (showThemeDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_theme),
            options = AppTheme.entries.zip(stringArrayResource(Res.array.theme_labels)),
            selected = prefs.theme,
            onSelect = { choice ->
                showThemeDialog = false
                viewModel.update { it.copy(theme = choice) }
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showDarkStyleDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_dark_style),
            options = listOf(
                DarkStyle.DARK to stringResource(Res.string.theme_dark),
                DarkStyle.DARK_GRAY to stringResource(Res.string.theme_dark_gray)
            ),
            selected = prefs.darkStyle,
            onSelect = { choice ->
                showDarkStyleDialog = false
                viewModel.update { it.copy(darkStyle = choice) }
            },
            onDismiss = { showDarkStyleDialog = false }
        )
    }

    if (showAccentDialog) {
        CustomAccentDialog(
            initialArgb = prefs.accentColorArgb,
            onConfirm = { argb ->
                showAccentDialog = false
                viewModel.update { it.copy(accentColorArgb = argb, followSystemAccent = false) }
            },
            onDismiss = { showAccentDialog = false }
        )
    }

    widgetColourPicker?.let { (pickerKind, pickerFade) ->
        val pickerSpec = com.drdisagree.teledrive.domain.model
            .widgetColourFor(
                prefs.transferWidgetColours, pickerKind,
                com.drdisagree.teledrive.domain.model
                    .legacyWidgetColourSpec(
                        prefs.transferWidgetColor,
                        prefs.transferWidgetCustomColorArgb
                    ),
                when (prefs.transferWidgetStyle) {
                    com.drdisagree.teledrive.domain.model
                        .TransferWidgetStyle.STRIP ->
                        com.drdisagree.teledrive.domain.model
                            .TransferWidgetKind.CLEAN_CARD
                    com.drdisagree.teledrive.domain.model
                        .TransferWidgetStyle.BUBBLE ->
                        com.drdisagree.teledrive.domain.model
                            .TransferWidgetKind.CAPSULE
                }
            )
        CustomAccentDialog(
            initialArgb = (if (pickerFade) {
                pickerSpec.fadeArgb
            } else {
                pickerSpec.customArgb
            }).takeIf { it != 0 } ?: prefs.accentColorArgb,
            onConfirm = { argb ->
                widgetColourPicker = null
                viewModel.update { current ->
                    current.copy(
                        transferWidgetColours =
                            com.drdisagree.teledrive.domain.model
                                .withWidgetColour(
                                    current.transferWidgetColours,
                                    pickerKind,
                                    if (pickerFade) {
                                        pickerSpec.copy(fadeArgb = argb)
                                    } else {
                                        pickerSpec.copy(
                                            preset = -1, customArgb = argb
                                        )
                                    }
                                )
                    )
                }
            },
            onDismiss = { widgetColourPicker = null }
        )
    }

    if (showPreviewBackgroundDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_preview_background),
            options = listOf(
                PreviewBackgroundMode.THEME to
                    stringResource(Res.string.settings_preview_background_theme),
                PreviewBackgroundMode.BLACK to
                    stringResource(Res.string.settings_preview_background_black)
            ),
            selected = prefs.previewBackgroundMode,
            onSelect = { mode ->
                showPreviewBackgroundDialog = false
                viewModel.update { it.copy(previewBackgroundMode = mode) }
            },
            onDismiss = { showPreviewBackgroundDialog = false }
        )
    }

    if (showLanguageDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_language),
            options = AppLanguage.entries.zip(stringArrayResource(Res.array.language_labels)),
            selected = prefs.language,
            onSelect = { choice ->
                showLanguageDialog = false
                viewModel.update { it.copy(language = choice) }
            },
            onDismiss = { showLanguageDialog = false }
        )
    }

    SettingsGroup {
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_theme),
                subtitle = when (prefs.theme) {
                    AppTheme.LIGHT -> stringResource(Res.string.theme_light)
                    AppTheme.DARK -> stringResource(Res.string.theme_dark)
                    AppTheme.DARK_GRAY -> stringResource(Res.string.theme_dark_gray)
                    AppTheme.SYSTEM -> stringResource(Res.string.theme_system)
                },
                onClick = { showThemeDialog = true }
            )
        }
        add(visible = prefs.theme == AppTheme.SYSTEM) {
            SettingsClickRow(
                title = stringResource(Res.string.settings_dark_style),
                subtitle = when (prefs.darkStyle) {
                    DarkStyle.DARK -> stringResource(Res.string.theme_dark)
                    DarkStyle.DARK_GRAY -> stringResource(Res.string.theme_dark_gray)
                },
                onClick = { showDarkStyleDialog = true }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_language),
                subtitle = when (prefs.language) {
                    AppLanguage.SYSTEM -> stringResource(Res.string.language_system)
                    AppLanguage.ENGLISH -> stringResource(Res.string.language_english)
                    AppLanguage.RUSSIAN -> stringResource(Res.string.language_russian)
                    AppLanguage.PORTUGUESE_BR -> stringResource(Res.string.language_portuguese_br)
                    AppLanguage.CHINESE_SIMPLIFIED -> stringResource(Res.string.language_chinese)
                    AppLanguage.SPANISH -> stringResource(Res.string.language_spanish)
                    AppLanguage.INDONESIAN -> stringResource(Res.string.language_indonesian)
                    AppLanguage.ITALIAN -> stringResource(Res.string.language_italian)
                },
                onClick = { showLanguageDialog = true }
            )
        }
        add(visible = capabilities.supportsDynamicColor) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_dynamic_color),
                subtitle = stringResource(Res.string.settings_use_wallpaper_colors_available),
                checked = prefs.dynamicColor,
                onChange = { value -> viewModel.update { it.copy(dynamicColor = value) } }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_preview_background),
                subtitle = when (prefs.previewBackgroundMode) {
                    PreviewBackgroundMode.THEME ->
                        stringResource(Res.string.settings_preview_background_theme)
                    PreviewBackgroundMode.BLACK ->
                        stringResource(Res.string.settings_preview_background_black)
                },
                onClick = { showPreviewBackgroundDialog = true }
            )
        }
        add {
            // The global default layout (field test #5): every
            // folder/section without its own remembered view follows
            // this; changing it holds everywhere not overridden.
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = stringResource(Res.string.shell_default_view),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = stringResource(Res.string.shell_default_view_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = prefs.viewMode == ViewMode.GRID,
                        onClick = {
                            viewModel.update { it.copy(viewMode = ViewMode.GRID) }
                        },
                        label = { Text(stringResource(Res.string.files_view_grid)) }
                    )
                    FilterChip(
                        selected = prefs.viewMode == ViewMode.LIST,
                        onClick = {
                            viewModel.update { it.copy(viewMode = ViewMode.LIST) }
                        },
                        label = { Text(stringResource(Res.string.files_view_list)) }
                    )
                    FilterChip(
                        selected = prefs.viewMode == ViewMode.DETAILS,
                        onClick = {
                            viewModel.update { it.copy(viewMode = ViewMode.DETAILS) }
                        },
                        label = { Text(stringResource(Res.string.files_view_details)) }
                    )
                }
            }
        }
        add(visible = prefs.viewMode == ViewMode.GRID) {
            SettingsSliderRow(
                title = stringResource(Res.string.settings_grid_columns),
                value = prefs.gridSize,
                range = 2..6,
                onChange = { value -> viewModel.update { it.copy(gridSize = value) } }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_gallery_grid_view),
                checked = prefs.galleryViewMode == ViewMode.GRID,
                onChange = { value ->
                    viewModel.update {
                        it.copy(galleryViewMode = if (value) ViewMode.GRID else ViewMode.LIST)
                    }
                }
            )
        }
        add(visible = prefs.galleryViewMode == ViewMode.GRID) {
            SettingsSliderRow(
                title = stringResource(Res.string.settings_gallery_grid_columns),
                value = prefs.galleryGridSize,
                range = 2..6,
                onChange = { value -> viewModel.update { it.copy(galleryGridSize = value) } }
            )
        }
        add(visible = prefs.viewMode == ViewMode.LIST || prefs.galleryViewMode == ViewMode.LIST) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_compact_layout),
                subtitle = stringResource(Res.string.settings_tighter_list_rows_without),
                checked = prefs.layoutDensity == LayoutDensity.COMPACT,
                onChange = { value ->
                    viewModel.update {
                        it.copy(
                            layoutDensity = if (value) LayoutDensity.COMPACT
                            else LayoutDensity.COMFORTABLE
                        )
                    }
                }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_link_previews),
                subtitle = stringResource(Res.string.settings_link_previews_subtitle),
                checked = prefs.linkPreviews,
                onChange = { value -> viewModel.update { it.copy(linkPreviews = value) } }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_recent_files),
                subtitle = stringResource(Res.string.settings_recent_files_subtitle),
                checked = prefs.showRecentFiles,
                onChange = { value -> viewModel.update { it.copy(showRecentFiles = value) } }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_hidden_shortcut),
                subtitle = stringResource(Res.string.settings_shows_hidden_collection_home),
                checked = prefs.showHiddenFiles,
                onChange = { value -> viewModel.update { it.copy(showHiddenFiles = value) } }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_archived_shortcut),
                subtitle = stringResource(Res.string.settings_shows_archived_collection_home),
                checked = prefs.showArchivedFiles,
                onChange = { value ->
                    viewModel.update { it.copy(showArchivedFiles = value) }
                }
            )
        }
        add(visible = capabilities.supportsInterfaceScale) {
            InterfaceScaleRow(
                percent = prefs.interfaceScalePercent,
                onChange = { value ->
                    viewModel.update { it.copy(interfaceScalePercent = value) }
                }
            )
        }
    }

    SettingsSectionTitle(stringResource(Res.string.settings_accent))
    SettingsGroup {
        add {
            AccentSwatchRow(
                selectedArgb = prefs.accentColorArgb,
                followingSystem = prefs.followSystemAccent,
                onSelect = { argb ->
                    viewModel.update { it.copy(accentColorArgb = argb, followSystemAccent = false) }
                },
                onCustom = { showAccentDialog = true }
            )
        }
        add(visible = capabilities.supportsSystemAccent) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_accent_follow_system),
                // Say plainly whether it is working (A21: unclear).
                subtitle = when {
                    !prefs.followSystemAccent ->
                        stringResource(Res.string.settings_accent_follow_system_subtitle)
                    com.drdisagree.teledrive.presentation.theme
                        .systemAccentColorArgb() != null ->
                        stringResource(Res.string.settings_accent_follow_current)
                    else ->
                        stringResource(Res.string.settings_accent_follow_unread)
                },
                checked = prefs.followSystemAccent,
                onChange = { value ->
                    // Turning follow on clears any preset/custom pick,
                    // or the old colour would keep winning and the
                    // toggle would look dead (field test problem 8).
                    viewModel.update {
                        if (value) {
                            it.copy(followSystemAccent = true, accentColorArgb = 0)
                        } else {
                            it.copy(followSystemAccent = false)
                        }
                    }
                }
            )
        }
    }

    // Transfer widget look lives in Appearance (2.1.2: "Why is it
    // in the advanced section? It should be in appearance").
    SettingsSectionTitle(
        stringResource(Res.string.settings_transfer_widget_style)
    )
    SettingsGroup {
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_show_transfer_bubble),
                subtitle = stringResource(Res.string.settings_show_transfer_bubble_subtitle),
                checked = prefs.showTransferWidget,
                onChange = { value ->
                    viewModel.update { it.copy(showTransferWidget = value) }
                }
            )
        }
        add(visible = prefs.showTransferWidget) {
            // Widget family (2026-12-24): enable one, two or all
            // three; each has its own colour (16 presets, own
            // colour, two-colour fade, light/dark face), or match
            // all three. The live widgets on this screen are the
            // ones being styled — no preview duplicate.
            val enabledKinds = com.drdisagree.teledrive.domain.model
                .decodeEnabledWidgets(
                    prefs.transferWidgetsEnabled, prefs.transferWidgetStyle
                )
            val legacyKind = when (prefs.transferWidgetStyle) {
                com.drdisagree.teledrive.domain.model
                    .TransferWidgetStyle.STRIP ->
                    com.drdisagree.teledrive.domain.model
                        .TransferWidgetKind.CLEAN_CARD
                com.drdisagree.teledrive.domain.model
                    .TransferWidgetStyle.BUBBLE ->
                    com.drdisagree.teledrive.domain.model
                        .TransferWidgetKind.CAPSULE
            }
            val legacyColour = com.drdisagree.teledrive.domain.model
                .legacyWidgetColourSpec(
                    prefs.transferWidgetColor,
                    prefs.transferWidgetCustomColorArgb
                )
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    text = "Turn on one, two or all three. Drag each " +
                        "one where you like; the round button hides " +
                        "it to a corner and one tap brings it back. " +
                        "They never show inside a viewer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                for (kind in com.drdisagree.teledrive.domain.model
                    .TransferWidgetKind.entries) {
                    val kindName = when (kind) {
                        com.drdisagree.teledrive.domain.model
                            .TransferWidgetKind.CLEAN_CARD -> "Clean Card"
                        com.drdisagree.teledrive.domain.model
                            .TransferWidgetKind.CAPSULE -> "Capsule"
                        com.drdisagree.teledrive.domain.model
                            .TransferWidgetKind.ISLAND -> "Pranto Island"
                    }
                    val kindAbout = when (kind) {
                        com.drdisagree.teledrive.domain.model
                            .TransferWidgetKind.CLEAN_CARD ->
                            "Bottom card — small and quiet when " +
                                "idle, bar and counts while moving."
                        com.drdisagree.teledrive.domain.model
                            .TransferWidgetKind.CAPSULE ->
                            "Side pill — small when idle, ring " +
                                "and percent while moving."
                        com.drdisagree.teledrive.domain.model
                            .TransferWidgetKind.ISLAND ->
                            "Top pill — quiet dot when idle, " +
                                "percent and speeds while moving."
                    }
                    // 2.1.16: live state said out loud — hidden
                    // is never a trap.
                    val widgetForms by com.drdisagree.teledrive
                        .presentation.transfers.WidgetChromePresence
                        .forms.collectAsState()
                    val placement = com.drdisagree.teledrive.domain
                        .model.widgetPlacementFor(
                            prefs.transferWidgetPlacements, kind,
                            legacyHidden = prefs.transferWidgetHidden,
                            legacyKind = legacyKind
                        )
                    val stateLabel = com.drdisagree.teledrive
                        .presentation.transfers
                        .widgetSettingsStateLabel(
                            enabled = kind in enabledKinds,
                            hidden = placement.hidden,
                            form = widgetForms[kind]
                                ?: com.drdisagree.teledrive.presentation
                                    .transfers.WidgetForm.IDLE_MINIMAL
                        )
                    val spec = com.drdisagree.teledrive.domain.model
                        .widgetColourFor(
                            prefs.transferWidgetColours, kind,
                            legacyColour, legacyKind
                        )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingsSwitchRow(
                            title = kindName,
                            subtitle = kindAbout + "\n" + stateLabel,
                            checked = kind in enabledKinds,
                            onChange = { on ->
                                viewModel.update { current ->
                                    val currentEnabled =
                                        com.drdisagree.teledrive.domain.model
                                            .decodeEnabledWidgets(
                                                current.transferWidgetsEnabled,
                                                current.transferWidgetStyle
                                            )
                                    current.copy(
                                        transferWidgetsEnabled =
                                            com.drdisagree.teledrive.domain
                                                .model.encodeEnabledWidgets(
                                                    if (on) {
                                                        currentEnabled + kind
                                                    } else {
                                                        currentEnabled - kind
                                                    }
                                                ),
                                        // Re-enabling unhides: the
                                        // face shows, never a
                                        // name-only corner tab.
                                        transferWidgetPlacements =
                                            if (on) {
                                                com.drdisagree.teledrive
                                                    .domain.model
                                                    .withWidgetPlacement(
                                                        current
                                                            .transferWidgetPlacements,
                                                        kind,
                                                        placement.copy(
                                                            hidden = false
                                                        )
                                                    )
                                            } else {
                                                current
                                                    .transferWidgetPlacements
                                            },
                                        transferWidgetHidden =
                                            if (on) {
                                                false
                                            } else {
                                                current
                                                    .transferWidgetHidden
                                            }
                                    )
                                }
                            }
                        )
                        if (kind in enabledKinds) {
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = {
                                        viewModel.update { current ->
                                            current.copy(
                                                transferWidgetPlacements =
                                                    com.drdisagree
                                                        .teledrive.domain
                                                        .model
                                                        .withWidgetPlacement(
                                                            current
                                                                .transferWidgetPlacements,
                                                            kind,
                                                            placement.copy(
                                                                hidden =
                                                                    !placement
                                                                        .hidden
                                                            )
                                                        ),
                                                transferWidgetHidden = false
                                            )
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(
                                        if (placement.hidden) {
                                            "Show"
                                        } else {
                                            "Hide"
                                        }
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        viewModel.update { current ->
                                            current.copy(
                                                transferWidgetPlacements =
                                                    com.drdisagree
                                                        .teledrive.domain
                                                        .model
                                                        .withWidgetPlacement(
                                                            current
                                                                .transferWidgetPlacements,
                                                            kind,
                                                            com.drdisagree
                                                                .teledrive
                                                                .domain.model
                                                                .defaultWidgetPlacement(
                                                                    kind
                                                                )
                                                        ),
                                                transferWidgetHidden = false
                                            )
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Reset place")
                                }
                            }
                            // Live preview of the painted face.
                            val previewColours = com.drdisagree
                                .teledrive.presentation.transfers
                                .widgetFaceColours(
                                    spec,
                                    MaterialTheme.colorScheme.background
                                        .relativeLuminance() < 0.5f
                                )
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        androidx.compose.ui.graphics
                                            .Brush.horizontalGradient(
                                                listOf(
                                                    Color(
                                                        previewColours
                                                            .faceArgb
                                                    ),
                                                    Color(
                                                        previewColours
                                                            .faceFadeArgb
                                                    )
                                                )
                                            )
                                    )
                                    .padding(16.dp)
                            ) {
                                Row(
                                    verticalAlignment =
                                        Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "Uploading",
                                            fontWeight =
                                                androidx.compose.ui.text
                                                    .font.FontWeight
                                                    .SemiBold,
                                            color = Color(
                                                previewColours.textArgb
                                            )
                                        )
                                        Text(
                                            "42% · 3 active",
                                            color = Color(
                                                previewColours.mutedArgb
                                            )
                                        )
                                    }
                                    Text(
                                        "42%",
                                        fontWeight = androidx.compose.ui
                                            .text.font.FontWeight.Bold,
                                        color = Color(
                                            previewColours.accentArgb
                                        )
                                    )
                                }
                            }
                            // 16 presets + own colour.
                            androidx.compose.foundation.layout.FlowRow(
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp),
                                verticalArrangement =
                                    Arrangement.spacedBy(8.dp)
                            ) {
                                for ((index, preset) in
                                    com.drdisagree.teledrive.presentation
                                        .transfers.WIDGET_PRESET_COLOURS
                                        .withIndex()) {
                                    val swatch = Color(preset.argb)
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(swatch)
                                            .then(
                                                if (spec.preset == index) {
                                                    Modifier.border(
                                                        2.dp,
                                                        MaterialTheme
                                                            .colorScheme
                                                            .onSurface,
                                                        CircleShape
                                                    )
                                                } else if (
                                                    preset.name == "White"
                                                ) {
                                                    Modifier.border(
                                                        1.dp,
                                                        MaterialTheme
                                                            .colorScheme
                                                            .outline,
                                                        CircleShape
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable {
                                                viewModel.update { current ->
                                                    val currentSpec =
                                                        com.drdisagree
                                                            .teledrive.domain
                                                            .model
                                                            .widgetColourFor(
                                                                current
                                                                    .transferWidgetColours,
                                                                kind,
                                                                legacyColour,
                                                                legacyKind
                                                            )
                                                    current.copy(
                                                        transferWidgetColours =
                                                            com.drdisagree
                                                                .teledrive
                                                                .domain.model
                                                                .withWidgetColour(
                                                                    current
                                                                        .transferWidgetColours,
                                                                    kind,
                                                                    currentSpec
                                                                        .copy(
                                                                            preset =
                                                                                index
                                                                        )
                                                                )
                                                    )
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (spec.preset == index) {
                                            Icon(
                                                Icons.Filled.Check,
                                                contentDescription = preset.name,
                                                tint = if (
                                                    swatch.relativeLuminance() >
                                                        0.35f
                                                ) {
                                                    Color.Black
                                                } else {
                                                    Color.White
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                // Own colour picker.
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (spec.customArgb != 0) {
                                                Color(spec.customArgb)
                                            } else {
                                                MaterialTheme.colorScheme
                                                    .surfaceContainerHigh
                                            }
                                        )
                                        .then(
                                            if (spec.preset == -1) {
                                                Modifier.border(
                                                    2.dp,
                                                    MaterialTheme.colorScheme
                                                        .onSurface,
                                                    CircleShape
                                                )
                                            } else {
                                                Modifier.border(
                                                    1.dp,
                                                    MaterialTheme.colorScheme
                                                        .outline,
                                                    CircleShape
                                                )
                                            }
                                        )
                                        .clickable {
                                            widgetColourPicker =
                                                kind to false
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "+",
                                        style = MaterialTheme.typography
                                            .titleMedium,
                                        color = if (spec.customArgb != 0) {
                                            val custom = Color(spec.customArgb)
                                            if (custom.relativeLuminance() >
                                                0.35f
                                            ) {
                                                Color.Black
                                            } else {
                                                Color.White
                                            }
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Two-colour fade: pick the second
                                // colour, or turn the fade off.
                                FilterChip(
                                    selected = spec.fadeArgb != 0,
                                    onClick = {
                                        if (spec.fadeArgb != 0) {
                                            viewModel.update { current ->
                                                current.copy(
                                                    transferWidgetColours =
                                                        com.drdisagree
                                                            .teledrive.domain
                                                            .model
                                                            .withWidgetColour(
                                                                current
                                                                    .transferWidgetColours,
                                                                kind,
                                                                spec.copy(
                                                                    fadeArgb = 0
                                                                )
                                                            )
                                                )
                                            }
                                        } else {
                                            widgetColourPicker = kind to true
                                        }
                                    },
                                    label = { Text("Two-colour fade") }
                                )
                                if (spec.fadeArgb != 0) {
                                    Box(
                                        Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(Color(spec.fadeArgb))
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme
                                                    .outline,
                                                CircleShape
                                            )
                                            .clickable {
                                                widgetColourPicker =
                                                    kind to true
                                            }
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(6.dp)
                            ) {
                                for (tone in com.drdisagree.teledrive
                                    .domain.model.WidgetFaceTone.entries) {
                                    FilterChip(
                                        selected = spec.tone == tone,
                                        onClick = {
                                            viewModel.update { current ->
                                                current.copy(
                                                    transferWidgetColours =
                                                        com.drdisagree
                                                            .teledrive.domain
                                                            .model
                                                            .withWidgetColour(
                                                                current
                                                                    .transferWidgetColours,
                                                                kind,
                                                                spec.copy(
                                                                    tone = tone
                                                                )
                                                            )
                                                )
                                            }
                                        },
                                        label = {
                                            Text(
                                                when (tone) {
                                                    com.drdisagree.teledrive
                                                        .domain.model
                                                        .WidgetFaceTone.AUTO ->
                                                        "Face: app theme"
                                                    com.drdisagree.teledrive
                                                        .domain.model
                                                        .WidgetFaceTone.LIGHT ->
                                                        "Light face"
                                                    com.drdisagree.teledrive
                                                        .domain.model
                                                        .WidgetFaceTone.DARK ->
                                                        "Dark face"
                                                }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                if (enabledKinds.size > 1) {
                    TextButton(onClick = {
                        viewModel.update { current ->
                            val first = com.drdisagree.teledrive.domain
                                .model.TransferWidgetKind.entries
                                .first { it in enabledKinds }
                            val firstSpec = com.drdisagree.teledrive
                                .domain.model.widgetColourFor(
                                    current.transferWidgetColours, first,
                                    legacyColour, legacyKind
                                )
                            var encoded = current.transferWidgetColours
                            for (kind in enabledKinds) {
                                encoded = com.drdisagree.teledrive.domain
                                    .model.withWidgetColour(
                                        encoded, kind, firstSpec
                                    )
                            }
                            current.copy(transferWidgetColours = encoded)
                        }
                    }) {
                        Text("Match all colours")
                    }
                }
            }
        }
    }
    AppearanceParitySection(prefs) { transform -> viewModel.update(transform) }
}

@Composable
private fun PlaybackSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val prefs = state.preferences
    val capabilities = LocalPlatformCapabilities.current
    var showPdfDialog by remember { mutableStateOf(false) }
    var showAudioLanguageDialog by remember { mutableStateOf(false) }
    var showSubtitleLanguageDialog by remember { mutableStateOf(false) }
    val noPreference = stringResource(Res.string.settings_no_preference)
    val languageOptions = remember(noPreference) { playbackLanguageOptions(noPreference) }

    if (showPdfDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_pdf_engine),
            options = listOf(
                PdfEngine.BUILT_IN to stringResource(Res.string.settings_pdf_engine_built_in),
                PdfEngine.SYSTEM to stringResource(Res.string.settings_pdf_engine_system)
            ),
            selected = prefs.pdfEngine,
            onSelect = { choice ->
                showPdfDialog = false
                viewModel.update { it.copy(pdfEngine = choice) }
            },
            onDismiss = { showPdfDialog = false }
        )
    }
    if (showAudioLanguageDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_preferred_audio_language),
            options = languageOptions,
            selected = prefs.preferredAudioLanguage,
            onSelect = { choice ->
                showAudioLanguageDialog = false
                viewModel.update { it.copy(preferredAudioLanguage = choice) }
            },
            onDismiss = { showAudioLanguageDialog = false }
        )
    }
    if (showSubtitleLanguageDialog) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_preferred_subtitle_language),
            options = languageOptions,
            selected = prefs.preferredSubtitleLanguage,
            onSelect = { choice ->
                showSubtitleLanguageDialog = false
                viewModel.update { it.copy(preferredSubtitleLanguage = choice) }
            },
            onDismiss = { showSubtitleLanguageDialog = false }
        )
    }

    SettingsGroup {
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_stream_downloading),
                subtitle = stringResource(Res.string.settings_play_videos_load_instead),
                checked = prefs.streamBeforeDownload,
                onChange = { value ->
                    viewModel.update { it.copy(streamBeforeDownload = value) }
                }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_background_playback),
                checked = prefs.backgroundPlayback,
                onChange = { value ->
                    viewModel.update { it.copy(backgroundPlayback = value) }
                }
            )
        }
        // 2.1.19: two independent bar switches. Off hides only
        // that bar; playback keeps going with a return pill.
        add {
            SettingsSwitchRow(
                title = "Video floating bar",
                subtitle = "Off hides the bar; the video keeps playing",
                checked = prefs.showVideoFloatingBar,
                onChange = { value ->
                    viewModel.update { it.copy(showVideoFloatingBar = value) }
                }
            )
        }
        add {
            SettingsSwitchRow(
                title = "Colours from cover",
                subtitle = "Off keeps the theme colours while a song plays",
                checked = prefs.adaptColorsToArtwork,
                onChange = { value ->
                    viewModel.update { it.copy(adaptColorsToArtwork = value) }
                }
            )
        }
        add {
            SettingsSwitchRow(
                title = "Audio mini bar",
                subtitle = "Off hides the bar; the song keeps playing",
                checked = prefs.showAudioMiniBar,
                onChange = { value ->
                    viewModel.update { it.copy(showAudioMiniBar = value) }
                }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_preferred_audio_language),
                subtitle = languageOptions.firstOrNull {
                    it.first == prefs.preferredAudioLanguage
                }?.second ?: noPreference,
                onClick = { showAudioLanguageDialog = true }
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_preferred_subtitle_language),
                subtitle = languageOptions.firstOrNull {
                    it.first == prefs.preferredSubtitleLanguage
                }?.second ?: noPreference,
                onClick = { showSubtitleLanguageDialog = true }
            )
        }
        // The PDF engine choice lives with Playback (Part 11.2): the
        // built-in PDFium reader, or the system's default PDF app.
        add(visible = capabilities.supportsPdfEngineChoice) {
            SettingsClickRow(
                title = stringResource(Res.string.settings_pdf_engine),
                subtitle = when (prefs.pdfEngine) {
                    PdfEngine.BUILT_IN ->
                        stringResource(Res.string.settings_pdf_engine_built_in)

                    PdfEngine.SYSTEM ->
                        stringResource(Res.string.settings_pdf_engine_system)
                },
                onClick = { showPdfDialog = true }
            )
        }
    }
    PlaybackParitySection(prefs) { transform -> viewModel.update(transform) }
}

/** Language choices for the preferred audio/subtitle rows: no preference, then common track languages. */
private fun playbackLanguageOptions(noPreference: String): List<Pair<String, String>> {
    val codes = listOf(
        "en", "bn", "hi", "ur", "ar", "es", "fr", "de", "ru", "pt",
        "id", "zh", "ja", "ko", "it", "tr"
    )
    val locale = java.util.Locale.getDefault()
    return listOf("" to noPreference) + codes.map { code ->
        code to java.util.Locale(code).getDisplayLanguage(locale)
            .replaceFirstChar { it.uppercase() }
    }
}

/**
 * Settings > Keyboard shortcuts (spec Part 2): every shell command in
 * the one registry, searchable, each binding recordable, clearable, and
 * resettable; chords claimed by two commands are shown as conflicts.
 */
@Composable
private fun KeyboardShortcutsSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val prefs = state.preferences
    val customCommands = remember(prefs.customCommands) {
        CustomCommands.decode(prefs.customCommands)
    }
    val effective = remember(prefs.shortcutOverrides, customCommands) {
        ShortcutCatalog.effective(prefs.shortcutOverrides, customCommands)
    }
    val conflicts = remember(effective) { ShortcutCatalog.conflicts(effective) }
    val labels = mapOf(
        ShortcutCatalog.OPEN_PALETTE to stringResource(Res.string.keyboard_command_open_palette),
        ShortcutCatalog.OPEN_SEARCH to stringResource(Res.string.keyboard_command_open_search),
        ShortcutCatalog.NEW_TAB to stringResource(Res.string.keyboard_command_new_tab),
        ShortcutCatalog.CLOSE_TAB to stringResource(Res.string.keyboard_command_close_tab),
        ShortcutCatalog.REOPEN_CLOSED_TAB to
            stringResource(Res.string.keyboard_command_reopen_closed_tab),
        ShortcutCatalog.TOGGLE_SPLIT_VIEW to
            stringResource(Res.string.keyboard_command_toggle_split),
        ShortcutCatalog.UNDO_FILE_OPERATION to stringResource(Res.string.keyboard_command_undo),
        ShortcutCatalog.REDO_FILE_OPERATION to stringResource(Res.string.keyboard_command_redo),
        ShortcutCatalog.NAV_HOME to
            stringResource(Res.string.keyboard_go_to, stringResource(Res.string.nav_home)),
        ShortcutCatalog.NAV_FILES to
            stringResource(Res.string.keyboard_go_to, stringResource(Res.string.nav_files)),
        ShortcutCatalog.NAV_FAVORITES to stringResource(
            Res.string.keyboard_go_to,
            stringResource(Res.string.collection_favorites_title)
        ),
        ShortcutCatalog.NAV_OFFLINE to
            stringResource(Res.string.keyboard_go_to, stringResource(Res.string.nav_offline)),
        ShortcutCatalog.NAV_ARCHIVED to stringResource(
            Res.string.keyboard_go_to,
            stringResource(Res.string.collection_archived_title)
        ),
        ShortcutCatalog.NAV_HIDDEN to stringResource(
            Res.string.keyboard_go_to,
            stringResource(Res.string.collection_hidden_title)
        ),
        ShortcutCatalog.NAV_TRANSFERS to
            stringResource(Res.string.keyboard_go_to, stringResource(Res.string.transfers)),
        ShortcutCatalog.NAV_TRASH to
            stringResource(Res.string.keyboard_go_to, stringResource(Res.string.trash)),
        ShortcutCatalog.NAV_GALLERY to
            stringResource(Res.string.keyboard_go_to, stringResource(Res.string.nav_gallery)),
        ShortcutCatalog.NAV_SETTINGS to
            stringResource(Res.string.keyboard_go_to, stringResource(Res.string.nav_settings)),
        ShortcutCatalog.NAV_CHANNELS to stringResource(
            Res.string.keyboard_go_to,
            stringResource(Res.string.common_storage_channels)
        ),
        ShortcutCatalog.TRANSFERS_PAUSE_ALL to stringResource(Res.string.transfers_pause),
        ShortcutCatalog.TRANSFERS_RESUME_ALL to stringResource(Res.string.transfers_resume),
        ShortcutCatalog.TRANSFERS_CLEAR_FINISHED to
            stringResource(Res.string.transfers_clear_finished),
        ShortcutCatalog.TRANSFERS_PUBLISH_NOW to stringResource(Res.string.transfers_publish_now)
    ) + customCommands.associate { it.id to it.name }
    var query by remember { mutableStateOf("") }
    var recordingId by remember { mutableStateOf<String?>(null) }
    val visible = ShortcutCatalog.commands.filter { command ->
        query.isBlank() || labels[command.id]?.contains(query, ignoreCase = true) == true
    }

    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        com.drdisagree.teledrive.presentation.components
            .AppSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(Res.string.keyboard_search_hint),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        ShortcutCatalog.Category.entries.forEach { category ->
            val inCategory = visible.filter { it.category == category }
            if (inCategory.isEmpty()) return@forEach
            Text(
                text = stringResource(
                    when (category) {
                        ShortcutCatalog.Category.GENERAL -> Res.string.keyboard_category_general
                        ShortcutCatalog.Category.NAVIGATION ->
                            Res.string.keyboard_category_navigation
                        ShortcutCatalog.Category.TRANSFERS ->
                            Res.string.keyboard_category_transfers
                        ShortcutCatalog.Category.CUSTOM ->
                            Res.string.keyboard_category_custom
                    }
                ),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 6.dp)
            )
            SettingsGroup {
                inCategory.forEach { command ->
                    add {
                        val chords = effective[command.id].orEmpty()
                        val conflictNames = chords
                            .flatMap { conflicts[it].orEmpty() }
                            .filter { it != command.id }
                            .distinct()
                            .mapNotNull { labels[it] }
                        val recording = recordingId == command.id
                        val focusRequester = remember(command.id) { FocusRequester() }
                        LaunchedEffect(recording) {
                            if (recording) focusRequester.requestFocus()
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = labels[command.id] ?: command.id,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (chords.isEmpty() && !recording) {
                                    Text(
                                        text = stringResource(Res.string.keyboard_unassigned),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                chords.forEach { chord ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .border(
                                                1.dp,
                                                if (conflictNames.isNotEmpty()) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.outline
                                                },
                                                MaterialTheme.shapes.small
                                            )
                                            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                                    ) {
                                        Text(
                                            text = chord.display(),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        TooltipIconButton(
                                            tooltip = stringResource(Res.string.keyboard_clear),
                                            onClick = {
                                                viewModel.update { current ->
                                                    current.copy(
                                                        shortcutOverrides =
                                                        ShortcutCatalog.withRemovedBinding(
                                                            current.shortcutOverrides,
                                                            command.id,
                                                            chord,
                                                            customCommands
                                                        )
                                                    )
                                                }
                                            },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                Icons.Filled.Close,
                                                contentDescription =
                                                stringResource(Res.string.keyboard_clear),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .focusRequester(focusRequester)
                                        .focusable()
                                        .onPreviewKeyEvent { event ->
                                            if (!recording || event.type != KeyEventType.KeyDown) {
                                                false
                                            } else if (event.key == Key.Escape) {
                                                recordingId = null
                                                true
                                            } else {
                                                val captured = event.toChord()
                                                if (captured == null) {
                                                    false
                                                } else {
                                                    viewModel.update { current ->
                                                        current.copy(
                                                            shortcutOverrides =
                                                            ShortcutCatalog.withAddedBinding(
                                                                current.shortcutOverrides,
                                                                command.id,
                                                                captured,
                                                                customCommands
                                                            )
                                                        )
                                                    }
                                                    recordingId = null
                                                    true
                                                }
                                            }
                                        }
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant,
                                            MaterialTheme.shapes.small
                                        )
                                        .clickable { recordingId = command.id }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (recording) {
                                            stringResource(Res.string.keyboard_press_key)
                                        } else {
                                            "+ " + stringResource(Res.string.keyboard_add_binding)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (conflictNames.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = stringResource(
                                        Res.string.keyboard_conflict,
                                        conflictNames.joinToString(", ")
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        CustomCommandsSection(
            viewModel = viewModel,
            customCommands = customCommands,
            operationLabels = labels,
            effective = effective,
            conflicts = conflicts,
            query = query
        )
        TextButton(
            onClick = { viewModel.update { it.copy(shortcutOverrides = "") } }
        ) { Text(stringResource(Res.string.keyboard_reset_all)) }
    }
}

/**
 * Your commands (parity 287): create as many commands as you want —
 * a name, one operation from the app's operation list, an optional
 * target folder — then bind keys to each exactly like the built-in
 * commands above. They also appear in the command palette.
 */
@Composable
private fun CustomCommandsSection(
    viewModel: SettingsViewModel,
    customCommands: List<CustomCommand>,
    operationLabels: Map<String, String>,
    effective: Map<String, List<com.drdisagree.teledrive.domain.model.KeyChord>>,
    conflicts: Map<com.drdisagree.teledrive.domain.model.KeyChord, List<String>>,
    query: String
) {
    var editing by remember { mutableStateOf<CustomCommand?>(null) }
    var creating by remember { mutableStateOf(false) }
    var recordingId by remember { mutableStateOf<String?>(null) }
    val visible = customCommands.filter { command ->
        query.isBlank() || command.name.contains(query, ignoreCase = true)
    }

    Text(
        text = stringResource(Res.string.keyboard_category_custom),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 6.dp)
    )
    if (visible.isEmpty()) {
        Text(
            text = stringResource(Res.string.keyboard_custom_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
        )
    } else {
        SettingsGroup {
            visible.forEach { command ->
                add {
                    val chords = effective[command.id].orEmpty()
                    val conflictNames = chords
                        .flatMap { conflicts[it].orEmpty() }
                        .filter { it != command.id }
                        .distinct()
                        .mapNotNull { operationLabels[it] }
                    val recording = recordingId == command.id
                    val focusRequester = remember(command.id) { FocusRequester() }
                    LaunchedEffect(recording) {
                        if (recording) focusRequester.requestFocus()
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = command.name,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = buildString {
                                append(operationLabels[command.operationId] ?: command.operationId)
                                command.targetFolderName?.let { folder ->
                                    append(" · ")
                                    append(folder)
                                }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (chords.isEmpty() && !recording) {
                                Text(
                                    text = stringResource(Res.string.keyboard_unassigned),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            chords.forEach { chord ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .border(
                                            1.dp,
                                            if (conflictNames.isNotEmpty()) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.outline
                                            },
                                            MaterialTheme.shapes.small
                                        )
                                        .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp)
                                ) {
                                    Text(
                                        text = chord.display(),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    IconButton(
                                        onClick = {
                                            viewModel.update { current ->
                                                current.copy(
                                                    shortcutOverrides =
                                                    ShortcutCatalog.withRemovedBinding(
                                                        current.shortcutOverrides,
                                                        command.id,
                                                        chord,
                                                        customCommands
                                                    )
                                                )
                                            }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription =
                                            stringResource(Res.string.keyboard_clear),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .focusRequester(focusRequester)
                                    .focusable()
                                    .onPreviewKeyEvent { event ->
                                        if (!recording || event.type != KeyEventType.KeyDown) {
                                            false
                                        } else if (event.key == Key.Escape) {
                                            recordingId = null
                                            true
                                        } else {
                                            val captured = event.toChord()
                                            if (captured == null) {
                                                false
                                            } else {
                                                viewModel.update { current ->
                                                    current.copy(
                                                        shortcutOverrides =
                                                        ShortcutCatalog.withAddedBinding(
                                                            current.shortcutOverrides,
                                                            command.id,
                                                            captured,
                                                            customCommands
                                                        )
                                                    )
                                                }
                                                recordingId = null
                                                true
                                            }
                                        }
                                    }
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outlineVariant,
                                        MaterialTheme.shapes.small
                                    )
                                    .clickable { recordingId = command.id }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (recording) {
                                        stringResource(Res.string.keyboard_press_key)
                                    } else {
                                        "+ " + stringResource(Res.string.keyboard_add_binding)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { editing = command }) {
                                Text(stringResource(Res.string.keyboard_custom_edit))
                            }
                            TextButton(onClick = {
                                viewModel.update { current ->
                                    current.copy(
                                        customCommands = CustomCommands.encode(
                                            customCommands.filterNot { it.id == command.id }
                                        ),
                                        shortcutOverrides = ShortcutCatalog.withBindings(
                                            current.shortcutOverrides,
                                            command.id,
                                            emptyList(),
                                            customCommands
                                        )
                                    )
                                }
                            }) {
                                Text(stringResource(Res.string.keyboard_custom_delete))
                            }
                        }
                        if (conflictNames.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(
                                    Res.string.keyboard_conflict,
                                    conflictNames.joinToString(", ")
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    OutlinedButton(onClick = { creating = true }) {
        Text(stringResource(Res.string.keyboard_custom_add))
    }
    Spacer(Modifier.height(8.dp))

    val dialogTarget = editing
    if (creating || dialogTarget != null) {
        CustomCommandDialog(
            existing = dialogTarget,
            operationLabels = operationLabels,
            onDismiss = {
                creating = false
                editing = null
            },
            onSave = { name, operationId, folderId, folderName ->
                viewModel.update { current ->
                    val updated = if (dialogTarget == null) {
                        customCommands + CustomCommand(
                            id = CustomCommands.newId(customCommands),
                            name = name,
                            operationId = operationId,
                            targetFolderId = folderId,
                            targetFolderName = folderName
                        )
                    } else {
                        customCommands.map { command ->
                            if (command.id == dialogTarget.id) {
                                command.copy(
                                    name = name,
                                    operationId = operationId,
                                    targetFolderId = folderId,
                                    targetFolderName = folderName
                                )
                            } else {
                                command
                            }
                        }
                    }
                    current.copy(customCommands = CustomCommands.encode(updated))
                }
                creating = false
                editing = null
            }
        )
    }
}

@Composable
private fun CustomCommandDialog(
    existing: CustomCommand?,
    operationLabels: Map<String, String>,
    onDismiss: () -> Unit,
    onSave: (name: String, operationId: String, folderId: String?, folderName: String?) -> Unit
) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var operationId by remember(existing?.id) {
        mutableStateOf(existing?.operationId ?: ShortcutCatalog.NAV_FILES)
    }
    var folderId by remember(existing?.id) { mutableStateOf(existing?.targetFolderId) }
    var folderName by remember(existing?.id) { mutableStateOf(existing?.targetFolderName) }
    var operationMenuOpen by remember { mutableStateOf(false) }
    var folderMenuOpen by remember { mutableStateOf(false) }
    val fileRepository = koinInject<FileRepository>()
    val folders by remember {
        fileRepository.searchFolders("", showHidden = true, showArchived = true)
    }.collectAsState(initial = emptyList())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.keyboard_custom_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(Res.string.keyboard_custom_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Box {
                    OutlinedButton(
                        onClick = { operationMenuOpen = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(Res.string.keyboard_custom_operation) +
                                ": " + (operationLabels[operationId] ?: operationId)
                        )
                    }
                    DropdownMenu(
                        expanded = operationMenuOpen,
                        onDismissRequest = { operationMenuOpen = false }
                    ) {
                        ShortcutCatalog.commands.forEach { operation ->
                            DropdownMenuItem(
                                text = {
                                    Text(operationLabels[operation.id] ?: operation.id)
                                },
                                onClick = {
                                    operationId = operation.id
                                    operationMenuOpen = false
                                }
                            )
                        }
                    }
                }
                Box {
                    OutlinedButton(
                        onClick = { folderMenuOpen = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(Res.string.keyboard_custom_target_folder) +
                                ": " + (folderName
                                    ?: stringResource(Res.string.keyboard_custom_no_folder))
                        )
                    }
                    DropdownMenu(
                        expanded = folderMenuOpen,
                        onDismissRequest = { folderMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(stringResource(Res.string.keyboard_custom_no_folder))
                            },
                            onClick = {
                                folderId = null
                                folderName = null
                                folderMenuOpen = false
                            }
                        )
                        folders.forEach { folder ->
                            DropdownMenuItem(
                                text = { Text(folder.name) },
                                onClick = {
                                    folderId = folder.id
                                    folderName = folder.name
                                    folderMenuOpen = false
                                }
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(Res.string.keyboard_custom_folder_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), operationId, folderId, folderName) },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(Res.string.common_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.common_cancel))
            }
        }
    )
}

@Composable
private fun NotificationsSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val prefs = state.preferences
    SettingsGroup {
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_backup_results),
                checked = prefs.backupNotifications,
                onChange = { value ->
                    viewModel.update { it.copy(backupNotifications = value) }
                }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_failures),
                checked = prefs.failureNotifications,
                onChange = { value ->
                    viewModel.update { it.copy(failureNotifications = value) }
                }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_transfer_notifications),
                checked = prefs.transferNotifications,
                onChange = { value ->
                    viewModel.update { it.copy(transferNotifications = value) }
                }
            )
        }
    }
}

@Composable
private fun AdvancedSection(
    state: SettingsUiState,
    viewModel: SettingsViewModel,
    onOpenProxy: () -> Unit
) {
    val prefs = state.preferences
    val capabilities = LocalPlatformCapabilities.current
    SettingsGroup {
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_proxy),
                subtitle = stringResource(Res.string.settings_proxy_subtitle),
                onClick = onOpenProxy
            )
        }
        add {
            SettingsSliderRow(
                title = stringResource(Res.string.settings_parallel_uploads),
                value = prefs.uploadConcurrency,
                range = 1..6,
                onChange = { value ->
                    viewModel.update { it.copy(uploadConcurrency = value) }
                }
            )
        }
        add {
            SettingsSliderRow(
                title = stringResource(Res.string.settings_parallel_downloads),
                value = prefs.downloadConcurrency,
                range = 1..6,
                onChange = { value ->
                    viewModel.update { it.copy(downloadConcurrency = value) }
                }
            )
        }
        add {
            SettingsSliderRow(
                title = stringResource(Res.string.settings_retry_attempts),
                value = prefs.transferRetryCount,
                range = 0..10,
                onChange = { value ->
                    viewModel.update { it.copy(transferRetryCount = value) }
                }
            )
        }
        // Hidden where the OS cannot report a metered connection
        // (desktop): the gate could never engage there.
        add(visible = capabilities.supportsMeteredTransferGate) {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_transfers_wi_fi_only),
                subtitle = stringResource(Res.string.settings_transfers_wi_fi_only_summary),
                checked = !prefs.allowMeteredTransfers,
                onChange = { value ->
                    viewModel.update { it.copy(allowMeteredTransfers = !value) }
                }
            )
        }
        add {
            SettingsSwitchRow(
                title = stringResource(Res.string.settings_debug_logging),
                checked = prefs.debugLogging,
                onChange = { value -> viewModel.update { it.copy(debugLogging = value) } }
            )
        }
        if (prefs.debugLogging) {
            add {
                SettingsClickRow(
                    title = stringResource(Res.string.settings_share_debug_log),
                    subtitle = stringResource(Res.string.settings_share_debug_log_subtitle),
                    onClick = viewModel::shareDebugLog
                )
            }
        }
    }

    // Item 21 settings backup (same file format as the phone) and
    // item 20 remembering reset.
    val filePicker = LocalFilePicker.current
    SettingsSectionTitle(stringResource(Res.string.settings_backup_title))
    SettingsGroup {
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_backup_save),
                subtitle = stringResource(Res.string.settings_backup_explainer),
                onClick = viewModel::exportSettingsBackup
            )
        }
        add {
            SettingsClickRow(
                title = stringResource(Res.string.settings_backup_restore),
                subtitle = "Replaces settings exactly; counts shown before anything changes",
                onClick = {
                    filePicker.pick { result ->
                        if (result is PickResult.Picked) {
                            viewModel.importSettingsBackup(result.path)
                        }
                    }
                }
            )
        }
        add {
            SettingsClickRow(
                title = "Reset remembered places and search",
                subtitle = "Per-folder view/sort/filter, search and Recent dismissals",
                onClick = viewModel::resetRememberedState
            )
        }
    }
}

private val intervalOptions = listOf(1, 2, 4, 6, 12, 24, 48)

@Composable
private fun intervalLabel(hours: Int): String =
    labelFor(Res.array.backup_interval_labels, intervalOptions, hours) { "$it h" }

private val sizeLimitOptions = listOf(0, 100, 500, 1000, 2000, 4000)

@Composable
private fun sizeLimitLabel(mb: Int): String =
    labelFor(Res.array.backup_size_limit_labels, sizeLimitOptions, mb) { "$it MB" }

private val lockTimeoutOptions = listOf(0, 1, 5, 10, 15, 30)

@Composable
private fun lockTimeoutLabel(minutes: Int): String =
    labelFor(Res.array.lock_timeout_labels, lockTimeoutOptions, minutes) { "$it min" }

private val trashDayOptions = listOf(0, 1, 7, 30, 90, 365)

@Composable
private fun trashDaysLabel(days: Int): String =
    labelFor(Res.array.trash_clear_labels, trashDayOptions, days) { "$it d" }

/**
 * Labels live in arrays.xml so translations can reword them; a value outside the set shows as a
 * number.
 */
@Composable
private fun labelFor(
    arrayId: StringArrayResource,
    values: List<Int>,
    value: Int,
    fallback: (Int) -> String
): String {
    val labels = stringArrayResource(arrayId)
    val index = values.indexOf(value)
    return labels.getOrNull(index) ?: fallback(value)
}

@Composable
private fun ChannelCriteria() {
    Text(
        text = stringResource(Res.string.settings_shown_channels_private_owned),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Preset accent colours offered beside Default and Custom (Part 11.2). */
private val ACCENT_PRESETS: List<Int> = listOf(
    0xFF1B6EF3, 0xFF00677E, 0xFF1E7A46, 0xFFE65100,
    0xFFC62828, 0xFF6A1FBF, 0xFFC2185B, 0xFF5D4037
).map { it.toInt() }

@Composable
private fun AccentSwatchRow(
    selectedArgb: Int,
    followingSystem: Boolean,
    onSelect: (Int) -> Unit,
    onCustom: () -> Unit
) {
    val customSelected = !followingSystem && selectedArgb != 0 && selectedArgb !in ACCENT_PRESETS
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AccentSwatch(
            selected = !followingSystem && selectedArgb == 0,
            color = null,
            onClick = { onSelect(0) }
        )
        Spacer(Modifier.width(10.dp))
        ACCENT_PRESETS.forEach { argb ->
            AccentSwatch(
                selected = !followingSystem && selectedArgb == argb,
                color = Color(argb),
                onClick = { onSelect(argb) }
            )
            Spacer(Modifier.width(10.dp))
        }
        AccentSwatch(
            selected = customSelected,
            color = null,
            brush = Brush.horizontalGradient(
                listOf(
                    Color(0xFFF44336), Color(0xFFFFEB3B), Color(0xFF4CAF50),
                    Color(0xFF2196F3), Color(0xFF9C27B0), Color(0xFFF44336)
                )
            ),
            onClick = onCustom
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = when {
                followingSystem -> stringResource(Res.string.settings_accent_follow_system)
                selectedArgb == 0 -> stringResource(Res.string.settings_accent_default)
                customSelected -> "#" + "%06X".format(selectedArgb and 0xFFFFFF)
                else -> ""
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AccentSwatch(
    selected: Boolean,
    color: Color?,
    brush: Brush? = null,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .then(
                when {
                    brush != null -> Modifier.background(brush)
                    color != null -> Modifier.background(color)
                    // Default accent dot shows the colour it
                    // actually gives: the theme primary. A
                    // surfaceVariant fill was an invisible
                    // near-white swatch on the light card.
                    else -> Modifier.background(MaterialTheme.colorScheme.primary)
                }
            )
            .border(
                width = if (selected) 2.5.dp else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = CircleShape
            )
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = when {
                    color != null && color.relativeLuminance() > 0.35f -> Color.Black
                    color != null -> Color.White
                    brush != null -> Color.White
                    else -> MaterialTheme.colorScheme.onPrimary
                },
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CustomAccentDialog(
    initialArgb: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var hue by remember {
        mutableFloatStateOf(if (initialArgb != 0) hueOf(Color(initialArgb)) else 210f)
    }
    var hexText by remember {
        mutableStateOf(if (initialArgb != 0) "%06X".format(initialArgb and 0xFFFFFF) else "")
    }
    val hexArgb = parseHexColor(hexText)
    val preview = if (hexArgb != null) Color(hexArgb) else Color.hsv(hue, 0.65f, 0.92f)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(Res.string.settings_accent_custom_title)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = dialogContentMaxHeight(fraction = 0.68f, max = 720.dp))
                    .verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(preview)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(Res.string.settings_accent_hue),
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = hue,
                    onValueChange = {
                        hue = it
                        hexText = ""
                    },
                    valueRange = 0f..360f
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = hexText,
                    onValueChange = { input ->
                        hexText = input.filter { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
                            .take(6)
                    },
                    label = { Text(stringResource(Res.string.settings_accent_hex_hint)) },
                    singleLine = true,
                    isError = hexText.isNotEmpty() && hexArgb == null,
                    modifier = Modifier.fillMaxWidth()
                )
                if (hexText.isNotEmpty() && hexArgb == null) {
                    Text(
                        stringResource(Res.string.settings_accent_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(preview.toArgb()) },
                enabled = hexText.isEmpty() || hexArgb != null
            ) { Text(stringResource(Res.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.common_cancel))
            }
        }
    )
}

/** Parses a 6-digit hex colour (no '#') to an opaque ARGB int, or null when it isn't one. */
private fun parseHexColor(text: String): Int? {
    if (text.length != 6) return null
    val rgb = text.toIntOrNull(16) ?: return null
    return (0xFF shl 24) or rgb
}

/** The HSL hue of a colour, 0..360; 0 for grays. */
private fun hueOf(color: Color): Float {
    val r = color.red
    val g = color.green
    val b = color.blue
    val maxC = maxOf(r, g, b)
    val minC = minOf(r, g, b)
    if (maxC == minC) return 0f
    val delta = maxC - minC
    var hue = when (maxC) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    if (hue < 0f) hue += 360f
    return hue
}

@Composable
private fun InterfaceScaleRow(percent: Int, onChange: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stringResource(Res.string.settings_interface_scale),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    stringResource(Res.string.settings_interface_scale_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                "$percent%",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Slider(
            value = percent.toFloat(),
            onValueChange = { onChange((it / 5f).roundToInt() * 5) },
            valueRange = 80f..150f,
            steps = 13
        )
    }
}

/** Display labels for the context-menu entries, keyed by ContextMenuConfig id. */
private fun contextMenuLabelRes(id: String) = when (id) {
    ContextMenuConfig.SHARE -> Res.string.common_share
    ContextMenuConfig.DOWNLOAD -> Res.string.common_download
    ContextMenuConfig.FAVORITE -> Res.string.common_add_favorites
    ContextMenuConfig.RENAME -> Res.string.common_rename
    ContextMenuConfig.BATCH_RENAME -> Res.string.files_batch_rename
    ContextMenuConfig.PLAYLIST -> Res.string.files_open_as_playlist
    ContextMenuConfig.COMPRESS -> Res.string.files_compress_zip
    ContextMenuConfig.SHELF -> Res.string.files_add_to_shelf
    ContextMenuConfig.COPY_PATH -> Res.string.files_copy_path
    ContextMenuConfig.COPY_LINK -> Res.string.files_copy_link
    ContextMenuConfig.COPY_FILES -> Res.string.files_copy_files
    ContextMenuConfig.COPY -> Res.string.files_copy
    ContextMenuConfig.STORAGE -> Res.string.common_storage_actions
    ContextMenuConfig.ORGANIZE -> Res.string.common_organize
    ContextMenuConfig.EDIT_NOTE -> Res.string.note_edit_action
    ContextMenuConfig.DETAILS -> Res.string.info_details
    else -> Res.string.common_move_trash
}

/**
 * Settings > Context menu (spec Part 11.1): the Files selection menu's
 * top-level entries, reorderable by dragging, individually hideable,
 * with a Reset back to the built-in order.
 */
@Composable
private fun ContextMenuSection(state: SettingsUiState, viewModel: SettingsViewModel) {
    val prefs = state.preferences
    val encoded = prefs.contextMenuConfig
    val ids = ContextMenuConfig.allIdsInOrder(encoded)
    Text(
        text = stringResource(Res.string.settings_context_menu_explainer),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
    SettingsGroup {
        ids.forEachIndexed { index, id ->
            add {
                ContextMenuEntryRow(
                    label = stringResource(contextMenuLabelRes(id)),
                    index = index,
                    count = ids.size,
                    hidden = ContextMenuConfig.isHidden(encoded, id),
                    onMove = { target ->
                        val reordered = ids.toMutableList()
                        reordered.removeAt(index)
                        reordered.add(target.coerceIn(0, reordered.size), id)
                        viewModel.update {
                            it.copy(
                                contextMenuConfig = ContextMenuConfig.withOrder(
                                    encoded, reordered
                                )
                            )
                        }
                    },
                    onHiddenChange = { hidden ->
                        viewModel.update {
                            it.copy(
                                contextMenuConfig = ContextMenuConfig.withHidden(
                                    encoded, id, hidden
                                )
                            )
                        }
                    }
                )
            }
        }
        add(visible = encoded.isNotBlank()) {
            SettingsClickRow(
                title = stringResource(Res.string.settings_context_menu_reset),
                titleColor = MaterialTheme.colorScheme.error,
                onClick = { viewModel.update { it.copy(contextMenuConfig = "") } }
            )
        }
    }
}

@Composable
private fun ContextMenuEntryRow(
    label: String,
    index: Int,
    count: Int,
    hidden: Boolean,
    onMove: (Int) -> Unit,
    onHiddenChange: (Boolean) -> Unit
) {
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val rowHeightPx = with(LocalDensity.current) { 56.dp.toPx() }
    val dragging = dragOffsetPx != 0f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer { translationY = dragOffsetPx }
            .background(
                if (dragging) MaterialTheme.colorScheme.surfaceContainerHigh
                else Color.Transparent
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Filled.DragHandle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(22.dp)
                .pointerInput(index, count) {
                    detectDragGestures(
                        onDragEnd = {
                            val steps = (dragOffsetPx / rowHeightPx).roundToInt()
                            dragOffsetPx = 0f
                            if (steps != 0) onMove(index + steps)
                        },
                        onDragCancel = { dragOffsetPx = 0f },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetPx = (dragOffsetPx + dragAmount.y).coerceIn(
                                -index * rowHeightPx,
                                (count - 1 - index) * rowHeightPx
                            )
                        }
                    )
                }
        )
        Spacer(Modifier.width(14.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (hidden) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = !hidden,
            onCheckedChange = { visible -> onHiddenChange(!visible) }
        )
    }
}

private enum class PinDialogMode { SET_AND_ENABLE, CHANGE, VERIFY_DISABLE }
