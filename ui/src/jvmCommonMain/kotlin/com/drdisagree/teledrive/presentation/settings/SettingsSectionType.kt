package com.drdisagree.teledrive.presentation.settings

import org.jetbrains.compose.resources.StringResource
import com.drdisagree.teledrive.domain.model.ResettableSettingsPage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.settings_section_about_subtitle
import com.drdisagree.teledrive.resources.settings_section_context_menu_subtitle
import com.drdisagree.teledrive.resources.settings_section_context_menu_title
import com.drdisagree.teledrive.resources.settings_section_about_title
import com.drdisagree.teledrive.resources.settings_section_account_subtitle
import com.drdisagree.teledrive.resources.settings_section_account_title
import com.drdisagree.teledrive.resources.settings_section_advanced_subtitle
import com.drdisagree.teledrive.resources.settings_section_advanced_title
import com.drdisagree.teledrive.resources.settings_section_diagnostics_subtitle
import com.drdisagree.teledrive.resources.settings_section_diagnostics_title
import com.drdisagree.teledrive.resources.settings_section_keyboard_subtitle
import com.drdisagree.teledrive.resources.settings_section_keyboard_title
import com.drdisagree.teledrive.resources.settings_section_appearance_subtitle
import com.drdisagree.teledrive.resources.settings_section_appearance_title
import com.drdisagree.teledrive.resources.settings_section_backup_subtitle
import com.drdisagree.teledrive.resources.settings_section_backup_title
import com.drdisagree.teledrive.resources.settings_section_notifications_subtitle
import com.drdisagree.teledrive.resources.settings_section_notifications_title
import com.drdisagree.teledrive.resources.settings_section_permissions_subtitle
import com.drdisagree.teledrive.resources.settings_section_permissions_title
import com.drdisagree.teledrive.resources.settings_section_playback_subtitle
import com.drdisagree.teledrive.resources.settings_section_playback_title
import com.drdisagree.teledrive.resources.settings_section_security_subtitle
import com.drdisagree.teledrive.resources.settings_section_security_title
import com.drdisagree.teledrive.resources.settings_section_storage_subtitle
import com.drdisagree.teledrive.resources.settings_section_storage_by_kind_subtitle
import com.drdisagree.teledrive.resources.settings_section_storage_by_kind_title
import com.drdisagree.teledrive.resources.settings_section_storage_title
import com.drdisagree.teledrive.resources.settings_section_cache_manager_subtitle
import com.drdisagree.teledrive.resources.settings_section_cache_manager_title
import com.drdisagree.teledrive.resources.settings_section_local_copies_subtitle
import com.drdisagree.teledrive.resources.settings_section_local_copies_title
import com.drdisagree.teledrive.resources.settings_section_storage_explorer_subtitle
import com.drdisagree.teledrive.resources.settings_section_storage_explorer_title
import com.drdisagree.teledrive.resources.settings_section_thumbnail_manager_subtitle
import com.drdisagree.teledrive.resources.settings_section_thumbnail_manager_title

enum class SettingsSectionType(
    val titleRes: StringResource,
    val subtitleRes: StringResource,
    val icon: ImageVector,
    /** The Part 11.1 reset page this section maps to, when it has one. */
    val resetPage: ResettableSettingsPage? = null
) {
    ACCOUNT(
        Res.string.settings_section_account_title,
        Res.string.settings_section_account_subtitle,
        Icons.Filled.AccountCircle
    ),
    BACKUP(
        Res.string.settings_section_backup_title,
        Res.string.settings_section_backup_subtitle,
        Icons.Filled.CloudUpload
    ),
    STORAGE(
        Res.string.settings_section_storage_title,
        Res.string.settings_section_storage_subtitle,
        Icons.Filled.Storage,
        ResettableSettingsPage.STORAGE
    ),
    STORAGE_BY_KIND(
        Res.string.settings_section_storage_by_kind_title,
        Res.string.settings_section_storage_by_kind_subtitle,
        Icons.Filled.Storage
    ),
    CACHE_MANAGER(
        Res.string.settings_section_cache_manager_title,
        Res.string.settings_section_cache_manager_subtitle,
        Icons.Filled.CleaningServices
    ),
    STORAGE_EXPLORER(
        Res.string.settings_section_storage_explorer_title,
        Res.string.settings_section_storage_explorer_subtitle,
        Icons.Filled.SdCard
    ),
    LOCAL_COPIES(
        Res.string.settings_section_local_copies_title,
        Res.string.settings_section_local_copies_subtitle,
        Icons.Filled.FolderOpen
    ),
    THUMBNAIL_MANAGER(
        Res.string.settings_section_thumbnail_manager_title,
        Res.string.settings_section_thumbnail_manager_subtitle,
        Icons.Filled.Photo
    ),
    PERMISSIONS(
        Res.string.settings_section_permissions_title,
        Res.string.settings_section_permissions_subtitle,
        Icons.Filled.Shield
    ),
    SECURITY(
        Res.string.settings_section_security_title,
        Res.string.settings_section_security_subtitle,
        Icons.Filled.Lock
    ),
    APPEARANCE(
        Res.string.settings_section_appearance_title,
        Res.string.settings_section_appearance_subtitle,
        Icons.Filled.Palette,
        ResettableSettingsPage.APPEARANCE
    ),
    PLAYBACK(
        Res.string.settings_section_playback_title,
        Res.string.settings_section_playback_subtitle,
        Icons.Filled.PlayCircle,
        ResettableSettingsPage.PLAYBACK
    ),
    KEYBOARD(
        Res.string.settings_section_keyboard_title,
        Res.string.settings_section_keyboard_subtitle,
        Icons.Filled.Keyboard,
        ResettableSettingsPage.KEYBOARD
    ),
    NOTIFICATIONS(
        Res.string.settings_section_notifications_title,
        Res.string.settings_section_notifications_subtitle,
        Icons.Filled.Notifications,
        ResettableSettingsPage.NOTIFICATIONS
    ),
    ADVANCED(
        Res.string.settings_section_advanced_title,
        Res.string.settings_section_advanced_subtitle,
        Icons.Filled.Tune,
        ResettableSettingsPage.ADVANCED
    ),
    DIAGNOSTICS(
        Res.string.settings_section_diagnostics_title,
        Res.string.settings_section_diagnostics_subtitle,
        Icons.Filled.BugReport
    ),
    CONTEXT_MENU(
        Res.string.settings_section_context_menu_title,
        Res.string.settings_section_context_menu_subtitle,
        Icons.Filled.Menu
    ),
    ABOUT(
        Res.string.settings_section_about_title,
        Res.string.settings_section_about_subtitle,
        Icons.Filled.Info
    )
}
