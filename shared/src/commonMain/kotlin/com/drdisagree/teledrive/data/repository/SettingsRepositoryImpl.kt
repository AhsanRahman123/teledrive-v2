package com.drdisagree.teledrive.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.drdisagree.teledrive.core.crypto.CredentialCipher
import kotlin.io.encoding.Base64
import com.drdisagree.teledrive.core.telegram.TelegramCredentials
import com.drdisagree.teledrive.data.local.preferences.PreferenceKeys
import com.drdisagree.teledrive.data.local.preferences.SettingsBackup
import com.drdisagree.teledrive.domain.repository.SettingsBackupPreview
import com.drdisagree.teledrive.domain.model.AppLanguage
import com.drdisagree.teledrive.domain.model.FilePickerChoice
import com.drdisagree.teledrive.domain.model.filePickerChoiceFromStored
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.model.WindowMaterial
import com.drdisagree.teledrive.domain.model.migratedWindowMaterial
import com.drdisagree.teledrive.domain.model.withWidgetFamilyMigrated
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

class SettingsRepositoryImpl(
    private val dataStore: DataStore<Preferences>,
    private val credentialCipher: CredentialCipher
) : SettingsRepository {

    // distinct: a write that changes nothing the UI reads (e.g. the shell
    // session stamp on every section switch) must not re-emit and
    // re-trigger every section query (2026-12-24 section CPU report §5).
    override val preferences: Flow<UserPreferences> =
        dataStore.data.map { it.toUserPreferences() }.distinctUntilChanged()

    override suspend fun update(transform: (UserPreferences) -> UserPreferences) {
        dataStore.edit { mutable ->
            val updated = transform(mutable.toUserPreferences())
            mutable.write(updated)
        }
    }

    override suspend fun hasStoredTelegramCredentials(): Boolean {
        val data = dataStore.data.first()
        return data[PreferenceKeys.API_ID_ENCRYPTED] != null &&
                data[PreferenceKeys.API_HASH_ENCRYPTED] != null
    }

    override suspend fun getTelegramCredentials(): TelegramCredentials? {
        val data = dataStore.data.first()
        val apiIdEnc = data[PreferenceKeys.API_ID_ENCRYPTED] ?: return null
        val apiHashEnc = data[PreferenceKeys.API_HASH_ENCRYPTED] ?: return null
        return runCatching {
            TelegramCredentials(
                apiId = credentialCipher.decrypt(Base64.decode(apiIdEnc))
                    .decodeToString()
                    .toInt(),
                apiHash = credentialCipher.decrypt(Base64.decode(apiHashEnc)).decodeToString()
            )
        }.getOrNull()
    }

    override suspend fun setTelegramCredentials(credentials: TelegramCredentials) {
        val apiIdEnc = Base64.encode(credentialCipher.encrypt(credentials.apiId.toString().encodeToByteArray()))
        val apiHashEnc = Base64.encode(credentialCipher.encrypt(credentials.apiHash.encodeToByteArray()))
        dataStore.edit {
            it[PreferenceKeys.API_ID_ENCRYPTED] = apiIdEnc
            it[PreferenceKeys.API_HASH_ENCRYPTED] = apiHashEnc
        }
    }

    override suspend fun clearTelegramCredentials() {
        dataStore.edit {
            it.remove(PreferenceKeys.API_ID_ENCRYPTED)
            it.remove(PreferenceKeys.API_HASH_ENCRYPTED)
        }
    }

    private fun Preferences.toUserPreferences(): UserPreferences {
        val defaults = UserPreferences()
        // 2.1.18 widget revert: a saved Clean Card / Capsule /
        // Pranto Island choice migrates onto the old strip /
        // bubble fields at read time (family strings cleared in
        // the returned value, persisted on the next write).
        return UserPreferences(
            onboardingComplete = this[PreferenceKeys.ONBOARDING_COMPLETE]
                ?: defaults.onboardingComplete,
            storageChatId = this[PreferenceKeys.STORAGE_CHAT_ID],
            autoBackupEnabled = this[PreferenceKeys.AUTO_BACKUP_ENABLED]
                ?: defaults.autoBackupEnabled,
            instantBackupEnabled = this[PreferenceKeys.INSTANT_BACKUP_ENABLED]
                ?: defaults.instantBackupEnabled,
            backupFolders = this[PreferenceKeys.BACKUP_FOLDERS] ?: defaults.backupFolders,
            backupWifiOnly = this[PreferenceKeys.BACKUP_WIFI_ONLY] ?: defaults.backupWifiOnly,
            downloadDirectory = this[PreferenceKeys.DOWNLOAD_DIRECTORY],
            backupChargingOnly = this[PreferenceKeys.BACKUP_CHARGING_ONLY]
                ?: defaults.backupChargingOnly,
            backupIntervalHours = this[PreferenceKeys.BACKUP_INTERVAL_HOURS]
                ?: defaults.backupIntervalHours,
            backupMaxFileSizeMb = this[PreferenceKeys.BACKUP_MAX_FILE_SIZE_MB]
                ?: defaults.backupMaxFileSizeMb,
            maxCacheSizeMb = this[PreferenceKeys.MAX_CACHE_SIZE_MB] ?: defaults.maxCacheSizeMb,
            trashAutoClearDays = this[PreferenceKeys.TRASH_AUTO_CLEAR_DAYS]
                ?: defaults.trashAutoClearDays,
            blockScreenCapture = this[PreferenceKeys.BLOCK_SCREEN_CAPTURE]
                ?: defaults.blockScreenCapture,
            appLockEnabled = this[PreferenceKeys.APP_LOCK_ENABLED] ?: defaults.appLockEnabled,
            appLockPinHash = this[PreferenceKeys.APP_LOCK_PIN_HASH] ?: defaults.appLockPinHash,
            autoLockTimeoutMinutes = this[PreferenceKeys.AUTO_LOCK_TIMEOUT_MINUTES]
                ?: defaults.autoLockTimeoutMinutes,
            encryptFiles = this[PreferenceKeys.ENCRYPT_FILES] ?: defaults.encryptFiles,
            deleteAfterUpload = this[PreferenceKeys.DELETE_AFTER_UPLOAD]
                ?: defaults.deleteAfterUpload,
            encryptThumbnails = this[PreferenceKeys.ENCRYPT_THUMBNAILS]
                ?: defaults.encryptThumbnails,
            folderOwnershipRepaired = this[PreferenceKeys.FOLDER_OWNERSHIP_REPAIRED]
                ?: defaults.folderOwnershipRepaired,
            keyBackupCreated = this[PreferenceKeys.KEY_BACKUP_CREATED]
                ?: defaults.keyBackupCreated,
            theme = enumOrDefault(this[PreferenceKeys.THEME], defaults.theme),
            darkStyle = enumOrDefault(this[PreferenceKeys.DARK_STYLE], defaults.darkStyle),
            previewBackgroundMode = enumOrDefault(
                this[PreferenceKeys.PREVIEW_BACKGROUND_MODE],
                defaults.previewBackgroundMode
            ),
            accentColorArgb = this[PreferenceKeys.ACCENT_COLOR_ARGB]
                ?: defaults.accentColorArgb,
            followSystemAccent = this[PreferenceKeys.FOLLOW_SYSTEM_ACCENT]
                ?: defaults.followSystemAccent,
            interfaceScalePercent = this[PreferenceKeys.INTERFACE_SCALE_PERCENT]
                ?: defaults.interfaceScalePercent,
            // 2.1.5: Mica/Acrylic removed; a saved material
            // migrates to the normal decorated window.
            windowMaterial = migratedWindowMaterial(
                enumOrDefault(
                    this[PreferenceKeys.WINDOW_MATERIAL],
                    defaults.windowMaterial
                )
            ),
            language = AppLanguage.fromCode(this[PreferenceKeys.LANGUAGE]),
            dynamicColor = this[PreferenceKeys.DYNAMIC_COLOR] ?: defaults.dynamicColor,
            viewMode = enumOrDefault(this[PreferenceKeys.VIEW_MODE], defaults.viewMode),
            galleryViewMode = enumOrDefault(
                this[PreferenceKeys.GALLERY_VIEW_MODE],
                enumOrDefault(this[PreferenceKeys.VIEW_MODE], defaults.galleryViewMode)
            ),
            galleryGridSize = this[PreferenceKeys.GALLERY_GRID_SIZE]
                ?: this[PreferenceKeys.GRID_SIZE]
                ?: defaults.galleryGridSize,
            gridSize = this[PreferenceKeys.GRID_SIZE] ?: defaults.gridSize,
            albumGridSize = this[PreferenceKeys.ALBUM_GRID_SIZE] ?: defaults.albumGridSize,
            layoutDensity = enumOrDefault(
                this[PreferenceKeys.LAYOUT_DENSITY],
                defaults.layoutDensity
            ),
            showHiddenFiles = this[PreferenceKeys.SHOW_HIDDEN_FILES] ?: defaults.showHiddenFiles,
            showArchivedFiles = this[PreferenceKeys.SHOW_ARCHIVED_FILES]
                ?: defaults.showArchivedFiles,
            showRecentFiles = this[PreferenceKeys.SHOW_RECENT_FILES] ?: defaults.showRecentFiles,
            linkPreviews = this[PreferenceKeys.LINK_PREVIEWS] ?: defaults.linkPreviews,
            updateCheckEnabled = this[PreferenceKeys.UPDATE_CHECK_ENABLED]
                ?: defaults.updateCheckEnabled,
            lastUpdateCheckAt = this[PreferenceKeys.LAST_UPDATE_CHECK_AT]
                ?: defaults.lastUpdateCheckAt,
            lastFullSyncAt = this[PreferenceKeys.LAST_FULL_SYNC_AT]
                ?: defaults.lastFullSyncAt,
            notifiedUpdateVersion = this[PreferenceKeys.NOTIFIED_UPDATE_VERSION]
                ?: defaults.notifiedUpdateVersion,
            skippedUpdateVersion = this[PreferenceKeys.SKIPPED_UPDATE_VERSION]
                ?: defaults.skippedUpdateVersion,
            proxyEnabled = this[PreferenceKeys.PROXY_ENABLED] ?: defaults.proxyEnabled,
            activeProxyId = this[PreferenceKeys.ACTIVE_PROXY_ID] ?: defaults.activeProxyId,
            textPreviewScale = this[PreferenceKeys.TEXT_PREVIEW_SCALE]
                ?: defaults.textPreviewScale,
            sortField = enumOrDefault(this[PreferenceKeys.SORT_FIELD], defaults.sortField),
            sortDirection = enumOrDefault(
                this[PreferenceKeys.SORT_DIRECTION],
                defaults.sortDirection
            ),
            gallerySortField = enumOrDefault(
                this[PreferenceKeys.GALLERY_SORT_FIELD],
                defaults.gallerySortField
            ),
            gallerySortDirection = enumOrDefault(
                this[PreferenceKeys.GALLERY_SORT_DIRECTION],
                defaults.gallerySortDirection
            ),
            backgroundPlayback = this[PreferenceKeys.BACKGROUND_PLAYBACK]
                ?: defaults.backgroundPlayback,
            showVideoFloatingBar = this[PreferenceKeys.SHOW_VIDEO_FLOATING_BAR]
                ?: defaults.showVideoFloatingBar,
            showAudioMiniBar = this[PreferenceKeys.SHOW_AUDIO_MINI_BAR]
                ?: defaults.showAudioMiniBar,
            adaptColorsToArtwork = this[PreferenceKeys.ADAPT_COLORS_TO_ARTWORK]
                ?: defaults.adaptColorsToArtwork,
            streamBeforeDownload = this[PreferenceKeys.STREAM_BEFORE_DOWNLOAD]
                ?: defaults.streamBeforeDownload,
            pdfEngine = enumOrDefault(this[PreferenceKeys.PDF_ENGINE], defaults.pdfEngine),
            preferredAudioLanguage = this[PreferenceKeys.PREFERRED_AUDIO_LANGUAGE]
                ?: defaults.preferredAudioLanguage,
            preferredSubtitleLanguage = this[PreferenceKeys.PREFERRED_SUBTITLE_LANGUAGE]
                ?: defaults.preferredSubtitleLanguage,
            backupNotifications = this[PreferenceKeys.BACKUP_NOTIFICATIONS]
                ?: defaults.backupNotifications,
            failureNotifications = this[PreferenceKeys.FAILURE_NOTIFICATIONS]
                ?: defaults.failureNotifications,
            transferNotifications = this[PreferenceKeys.TRANSFER_NOTIFICATIONS]
                ?: defaults.transferNotifications,
            showTransferWidget =
                this[PreferenceKeys.SHOW_TRANSFER_WIDGET_OPTIN_V2]
                    ?: this[PreferenceKeys.SHOW_TRANSFER_WIDGET]
                    ?: defaults.showTransferWidget,
            transferWidgetStyle = enumOrDefault(
                this[PreferenceKeys.TRANSFER_WIDGET_STYLE], defaults.transferWidgetStyle
            ),
            transferWidgetColor = this[PreferenceKeys.TRANSFER_WIDGET_COLOR]
                ?: defaults.transferWidgetColor,
            transferWidgetCustomColorArgb =
                this[PreferenceKeys.TRANSFER_WIDGET_CUSTOM_COLOR]
                    ?: defaults.transferWidgetCustomColorArgb,
            transferWidgetPosition = this[PreferenceKeys.TRANSFER_WIDGET_POSITION]
                ?: defaults.transferWidgetPosition,
            transferStripXFraction = (
                this[PreferenceKeys.TRANSFER_STRIP_X_FRACTION]
                    ?: defaults.transferStripXFraction
                ).coerceIn(0f, 1f),
            transferShowTabPosition =
                this[PreferenceKeys.TRANSFER_SHOW_TAB_POSITION]
                    ?: defaults.transferShowTabPosition,
            transferWidgetHidden =
                this[PreferenceKeys.TRANSFER_WIDGET_HIDDEN]
                    ?: defaults.transferWidgetHidden,
            transferStripPosition =
                this[PreferenceKeys.TRANSFER_STRIP_POSITION]
                    ?: defaults.transferStripPosition,
            transferWidgetsEnabled =
                this[PreferenceKeys.TRANSFER_WIDGETS_ENABLED_OPTIN_V2]
                    ?: this[PreferenceKeys.TRANSFER_WIDGETS_ENABLED]
                    ?: defaults.transferWidgetsEnabled,
            transferWidgetColours =
                this[PreferenceKeys.TRANSFER_WIDGET_COLOURS]
                    ?: defaults.transferWidgetColours,
            transferWidgetPlacements =
                this[PreferenceKeys.TRANSFER_WIDGET_PLACEMENTS]
                    ?: defaults.transferWidgetPlacements,
            transferConcurrency = this[PreferenceKeys.TRANSFER_CONCURRENCY]
                ?: defaults.transferConcurrency,
            // Migration: installs from before the split have only the
            // combined limit; both directions inherit it until changed.
            uploadConcurrency = this[PreferenceKeys.UPLOAD_CONCURRENCY]
                ?: this[PreferenceKeys.TRANSFER_CONCURRENCY]
                ?: defaults.uploadConcurrency,
            downloadConcurrency = this[PreferenceKeys.DOWNLOAD_CONCURRENCY]
                ?: this[PreferenceKeys.TRANSFER_CONCURRENCY]
                ?: defaults.downloadConcurrency,
            transfersSortOrder = this[PreferenceKeys.TRANSFERS_SORT_ORDER]
                ?: defaults.transfersSortOrder,
            transferRetryCount = this[PreferenceKeys.TRANSFER_RETRY_COUNT]
                ?: defaults.transferRetryCount,
            allowMeteredTransfers = this[PreferenceKeys.ALLOW_METERED_TRANSFERS]
                ?: defaults.allowMeteredTransfers,
            debugLogging = this[PreferenceKeys.DEBUG_LOGGING] ?: defaults.debugLogging,
            searchRankFrequentFirst = this[PreferenceKeys.SEARCH_RANK_FREQUENT_FIRST]
                ?: defaults.searchRankFrequentFirst,
            useNativeFilePicker = this[PreferenceKeys.USE_NATIVE_FILE_PICKER]
                ?: defaults.useNativeFilePicker,
            filePickerChoice = filePickerChoiceFromStored(
                this[PreferenceKeys.FILE_PICKER_CHOICE],
                this[PreferenceKeys.USE_NATIVE_FILE_PICKER]
            ),
            folderViewMemory = this[PreferenceKeys.FOLDER_VIEW_MEMORY]
                ?: defaults.folderViewMemory,
            shortcutOverrides = this[PreferenceKeys.SHORTCUT_OVERRIDES]
                ?: defaults.shortcutOverrides,
            customCommands = this[PreferenceKeys.CUSTOM_COMMANDS]
                ?: defaults.customCommands,
            shellSession = this[PreferenceKeys.SHELL_SESSION]
                ?: defaults.shellSession,
            favoritePresentation = this[PreferenceKeys.FAVORITE_PRESENTATION]
                ?: defaults.favoritePresentation,
            contextMenuConfig = this[PreferenceKeys.CONTEXT_MENU_CONFIG]
                ?: defaults.contextMenuConfig,
            showThumbnailPills = this[PreferenceKeys.SHOW_THUMBNAIL_PILLS]
                ?: defaults.showThumbnailPills,
            fileIconColors = this[PreferenceKeys.FILE_ICON_COLORS]
                ?: defaults.fileIconColors,
            accentLevel = enumOrDefault(this[PreferenceKeys.ACCENT_LEVEL], defaults.accentLevel),
            galleryHeaderCollapsed = this[PreferenceKeys.GALLERY_HEADER_COLLAPSED]
                ?: defaults.galleryHeaderCollapsed,
            playerTheme = enumOrDefault(this[PreferenceKeys.PLAYER_THEME], defaults.playerTheme),
            playerIconColor = enumOrDefault(
                this[PreferenceKeys.PLAYER_ICON_COLOR], defaults.playerIconColor
            ),
            playerBackingStrength = enumOrDefault(
                this[PreferenceKeys.PLAYER_BACKING_STRENGTH], defaults.playerBackingStrength
            ),
            playerCustomColors = this[PreferenceKeys.PLAYER_CUSTOM_COLORS]
                ?: defaults.playerCustomColors,
            albumSortField = enumOrDefault(
                this[PreferenceKeys.ALBUM_SORT_FIELD], defaults.albumSortField
            ),
            albumSortDirection = enumOrDefault(
                this[PreferenceKeys.ALBUM_SORT_DIRECTION], defaults.albumSortDirection
            ),
            audioGalleryMode = enumOrDefault(
                this[PreferenceKeys.AUDIO_GALLERY_MODE], defaults.audioGalleryMode
            ),
            audioFolderSortField = enumOrDefault(
                this[PreferenceKeys.AUDIO_FOLDER_SORT_FIELD],
                defaults.audioFolderSortField
            ),
            audioFolderSortDirection = enumOrDefault(
                this[PreferenceKeys.AUDIO_FOLDER_SORT_DIRECTION],
                defaults.audioFolderSortDirection
            ),
            archiveThumbnailSize = enumOrDefault(
                this[PreferenceKeys.ARCHIVE_THUMBNAIL_SIZE], defaults.archiveThumbnailSize
            ),
            showLyrics = this[PreferenceKeys.SHOW_LYRICS] ?: defaults.showLyrics,
            lyricsSyncOffsetMs = this[PreferenceKeys.LYRICS_SYNC_OFFSET_MS]
                ?: defaults.lyricsSyncOffsetMs,
            lyricsTextScale = (this[PreferenceKeys.LYRICS_TEXT_SCALE]
                ?: defaults.lyricsTextScale).coerceIn(0.7f, 1.5f),
            lyricsRomanizationLanguages = this[PreferenceKeys.LYRICS_ROMANIZATION_LANGUAGES]
                ?: defaults.lyricsRomanizationLanguages,
            recentDismissedIds = this[PreferenceKeys.RECENT_DISMISSED_IDS]
                ?: defaults.recentDismissedIds,
            searchMemory = this[PreferenceKeys.SEARCH_MEMORY] ?: defaults.searchMemory
        ).withWidgetFamilyMigrated()
    }

    private fun androidx.datastore.preferences.core.MutablePreferences.write(prefs: UserPreferences) {
        this[PreferenceKeys.ONBOARDING_COMPLETE] = prefs.onboardingComplete
        prefs.storageChatId?.let { this[PreferenceKeys.STORAGE_CHAT_ID] = it }
            ?: remove(PreferenceKeys.STORAGE_CHAT_ID)
        this[PreferenceKeys.AUTO_BACKUP_ENABLED] = prefs.autoBackupEnabled
        this[PreferenceKeys.INSTANT_BACKUP_ENABLED] = prefs.instantBackupEnabled
        this[PreferenceKeys.BACKUP_FOLDERS] = prefs.backupFolders
        this[PreferenceKeys.BACKUP_WIFI_ONLY] = prefs.backupWifiOnly
        prefs.downloadDirectory?.let { this[PreferenceKeys.DOWNLOAD_DIRECTORY] = it }
            ?: remove(PreferenceKeys.DOWNLOAD_DIRECTORY)
        this[PreferenceKeys.BACKUP_CHARGING_ONLY] = prefs.backupChargingOnly
        this[PreferenceKeys.BACKUP_INTERVAL_HOURS] = prefs.backupIntervalHours
        this[PreferenceKeys.BACKUP_MAX_FILE_SIZE_MB] = prefs.backupMaxFileSizeMb
        this[PreferenceKeys.MAX_CACHE_SIZE_MB] = prefs.maxCacheSizeMb
        this[PreferenceKeys.TRASH_AUTO_CLEAR_DAYS] = prefs.trashAutoClearDays
        this[PreferenceKeys.BLOCK_SCREEN_CAPTURE] = prefs.blockScreenCapture
        this[PreferenceKeys.APP_LOCK_ENABLED] = prefs.appLockEnabled
        this[PreferenceKeys.APP_LOCK_PIN_HASH] = prefs.appLockPinHash
        this[PreferenceKeys.AUTO_LOCK_TIMEOUT_MINUTES] = prefs.autoLockTimeoutMinutes
        this[PreferenceKeys.ENCRYPT_FILES] = prefs.encryptFiles
        this[PreferenceKeys.DELETE_AFTER_UPLOAD] = prefs.deleteAfterUpload
        this[PreferenceKeys.ENCRYPT_THUMBNAILS] = prefs.encryptThumbnails
        this[PreferenceKeys.KEY_BACKUP_CREATED] = prefs.keyBackupCreated
        this[PreferenceKeys.FOLDER_OWNERSHIP_REPAIRED] = prefs.folderOwnershipRepaired
        this[PreferenceKeys.THEME] = prefs.theme.name
        this[PreferenceKeys.DARK_STYLE] = prefs.darkStyle.name
        this[PreferenceKeys.PREVIEW_BACKGROUND_MODE] = prefs.previewBackgroundMode.name
        this[PreferenceKeys.ACCENT_COLOR_ARGB] = prefs.accentColorArgb
        this[PreferenceKeys.FOLLOW_SYSTEM_ACCENT] = prefs.followSystemAccent
        this[PreferenceKeys.INTERFACE_SCALE_PERCENT] = prefs.interfaceScalePercent
        this[PreferenceKeys.WINDOW_MATERIAL] = WindowMaterial.NONE.name
        this[PreferenceKeys.LANGUAGE] = prefs.language.code
        this[PreferenceKeys.DYNAMIC_COLOR] = prefs.dynamicColor
        this[PreferenceKeys.VIEW_MODE] = prefs.viewMode.name
        this[PreferenceKeys.GALLERY_VIEW_MODE] = prefs.galleryViewMode.name
        this[PreferenceKeys.GALLERY_GRID_SIZE] = prefs.galleryGridSize
        this[PreferenceKeys.GRID_SIZE] = prefs.gridSize
        this[PreferenceKeys.ALBUM_GRID_SIZE] = prefs.albumGridSize
        this[PreferenceKeys.LAYOUT_DENSITY] = prefs.layoutDensity.name
        this[PreferenceKeys.SHOW_HIDDEN_FILES] = prefs.showHiddenFiles
        this[PreferenceKeys.SHOW_ARCHIVED_FILES] = prefs.showArchivedFiles
        this[PreferenceKeys.SHOW_RECENT_FILES] = prefs.showRecentFiles
        this[PreferenceKeys.LINK_PREVIEWS] = prefs.linkPreviews
        this[PreferenceKeys.UPDATE_CHECK_ENABLED] = prefs.updateCheckEnabled
        this[PreferenceKeys.LAST_UPDATE_CHECK_AT] = prefs.lastUpdateCheckAt
        this[PreferenceKeys.LAST_FULL_SYNC_AT] = prefs.lastFullSyncAt
        this[PreferenceKeys.NOTIFIED_UPDATE_VERSION] = prefs.notifiedUpdateVersion
        this[PreferenceKeys.SKIPPED_UPDATE_VERSION] = prefs.skippedUpdateVersion
        this[PreferenceKeys.PROXY_ENABLED] = prefs.proxyEnabled
        this[PreferenceKeys.ACTIVE_PROXY_ID] = prefs.activeProxyId
        this[PreferenceKeys.TEXT_PREVIEW_SCALE] = prefs.textPreviewScale
        this[PreferenceKeys.SORT_FIELD] = prefs.sortField.name
        this[PreferenceKeys.SORT_DIRECTION] = prefs.sortDirection.name
        this[PreferenceKeys.GALLERY_SORT_FIELD] = prefs.gallerySortField.name
        this[PreferenceKeys.GALLERY_SORT_DIRECTION] = prefs.gallerySortDirection.name
        this[PreferenceKeys.BACKGROUND_PLAYBACK] = prefs.backgroundPlayback
        this[PreferenceKeys.SHOW_VIDEO_FLOATING_BAR] = prefs.showVideoFloatingBar
        this[PreferenceKeys.SHOW_AUDIO_MINI_BAR] = prefs.showAudioMiniBar
        this[PreferenceKeys.ADAPT_COLORS_TO_ARTWORK] = prefs.adaptColorsToArtwork
        this[PreferenceKeys.STREAM_BEFORE_DOWNLOAD] = prefs.streamBeforeDownload
        this[PreferenceKeys.PDF_ENGINE] = prefs.pdfEngine.name
        this[PreferenceKeys.PREFERRED_AUDIO_LANGUAGE] = prefs.preferredAudioLanguage
        this[PreferenceKeys.PREFERRED_SUBTITLE_LANGUAGE] = prefs.preferredSubtitleLanguage
        this[PreferenceKeys.BACKUP_NOTIFICATIONS] = prefs.backupNotifications
        this[PreferenceKeys.FAILURE_NOTIFICATIONS] = prefs.failureNotifications
        this[PreferenceKeys.TRANSFER_NOTIFICATIONS] = prefs.transferNotifications
        this[PreferenceKeys.SHOW_TRANSFER_WIDGET] = prefs.showTransferWidget
        this[PreferenceKeys.TRANSFER_WIDGET_STYLE] = prefs.transferWidgetStyle.name
        this[PreferenceKeys.TRANSFER_WIDGET_COLOR] = prefs.transferWidgetColor
        this[PreferenceKeys.TRANSFER_WIDGET_CUSTOM_COLOR] =
            prefs.transferWidgetCustomColorArgb
        this[PreferenceKeys.TRANSFER_WIDGET_POSITION] = prefs.transferWidgetPosition
        this[PreferenceKeys.TRANSFER_STRIP_X_FRACTION] =
            prefs.transferStripXFraction.coerceIn(0f, 1f)
        this[PreferenceKeys.TRANSFER_SHOW_TAB_POSITION] =
            prefs.transferShowTabPosition
        this[PreferenceKeys.TRANSFER_WIDGET_HIDDEN] =
            prefs.transferWidgetHidden
        this[PreferenceKeys.TRANSFER_STRIP_POSITION] =
            prefs.transferStripPosition
        this[PreferenceKeys.TRANSFER_WIDGETS_ENABLED] =
            prefs.transferWidgetsEnabled
        this[PreferenceKeys.TRANSFER_WIDGET_COLOURS] =
            prefs.transferWidgetColours
        this[PreferenceKeys.TRANSFER_WIDGET_PLACEMENTS] =
            prefs.transferWidgetPlacements
        // The _optin_v2 mirrors were read-time inputs only;
        // clearing them stops a stale sibling-build choice from
        // overriding the migrated legacy fields on the next read.
        remove(PreferenceKeys.SHOW_TRANSFER_WIDGET_OPTIN_V2)
        remove(PreferenceKeys.TRANSFER_WIDGETS_ENABLED_OPTIN_V2)
        // Keep the legacy key in step (the larger direction) so an older
        // build reading this store still gets a sane combined limit.
        this[PreferenceKeys.TRANSFER_CONCURRENCY] =
            maxOf(prefs.uploadConcurrency, prefs.downloadConcurrency)
        this[PreferenceKeys.UPLOAD_CONCURRENCY] = prefs.uploadConcurrency
        this[PreferenceKeys.DOWNLOAD_CONCURRENCY] = prefs.downloadConcurrency
        this[PreferenceKeys.TRANSFERS_SORT_ORDER] = prefs.transfersSortOrder
        this[PreferenceKeys.TRANSFER_RETRY_COUNT] = prefs.transferRetryCount
        this[PreferenceKeys.ALLOW_METERED_TRANSFERS] = prefs.allowMeteredTransfers
        this[PreferenceKeys.DEBUG_LOGGING] = prefs.debugLogging
        this[PreferenceKeys.SEARCH_RANK_FREQUENT_FIRST] = prefs.searchRankFrequentFirst
        this[PreferenceKeys.FILE_PICKER_CHOICE] = prefs.filePickerChoice.name
        // Legacy mirror so an older build still gets a sane picker.
        this[PreferenceKeys.USE_NATIVE_FILE_PICKER] =
            prefs.filePickerChoice == FilePickerChoice.WINDOWS
        this[PreferenceKeys.FOLDER_VIEW_MEMORY] = prefs.folderViewMemory
        this[PreferenceKeys.SHORTCUT_OVERRIDES] = prefs.shortcutOverrides
        this[PreferenceKeys.CUSTOM_COMMANDS] = prefs.customCommands
        this[PreferenceKeys.SHELL_SESSION] = prefs.shellSession
        this[PreferenceKeys.FAVORITE_PRESENTATION] = prefs.favoritePresentation
        this[PreferenceKeys.CONTEXT_MENU_CONFIG] = prefs.contextMenuConfig
        this[PreferenceKeys.SHOW_THUMBNAIL_PILLS] = prefs.showThumbnailPills
        this[PreferenceKeys.FILE_ICON_COLORS] = prefs.fileIconColors
        this[PreferenceKeys.ACCENT_LEVEL] = prefs.accentLevel.name
        this[PreferenceKeys.GALLERY_HEADER_COLLAPSED] = prefs.galleryHeaderCollapsed
        this[PreferenceKeys.PLAYER_THEME] = prefs.playerTheme.name
        this[PreferenceKeys.PLAYER_ICON_COLOR] = prefs.playerIconColor.name
        this[PreferenceKeys.PLAYER_BACKING_STRENGTH] = prefs.playerBackingStrength.name
        this[PreferenceKeys.PLAYER_CUSTOM_COLORS] = prefs.playerCustomColors
        this[PreferenceKeys.ALBUM_SORT_FIELD] = prefs.albumSortField.name
        this[PreferenceKeys.ALBUM_SORT_DIRECTION] = prefs.albumSortDirection.name
        this[PreferenceKeys.AUDIO_GALLERY_MODE] = prefs.audioGalleryMode.name
        this[PreferenceKeys.AUDIO_FOLDER_SORT_FIELD] = prefs.audioFolderSortField.name
        this[PreferenceKeys.AUDIO_FOLDER_SORT_DIRECTION] =
            prefs.audioFolderSortDirection.name
        this[PreferenceKeys.ARCHIVE_THUMBNAIL_SIZE] = prefs.archiveThumbnailSize.name
        this[PreferenceKeys.SHOW_LYRICS] = prefs.showLyrics
        this[PreferenceKeys.LYRICS_SYNC_OFFSET_MS] = prefs.lyricsSyncOffsetMs
        this[PreferenceKeys.LYRICS_TEXT_SCALE] = prefs.lyricsTextScale
        this[PreferenceKeys.LYRICS_ROMANIZATION_LANGUAGES] = prefs.lyricsRomanizationLanguages
        this[PreferenceKeys.RECENT_DISMISSED_IDS] = prefs.recentDismissedIds
        this[PreferenceKeys.SEARCH_MEMORY] = prefs.searchMemory
    }

    /**
     * Item 21: export in Android's versioned format (SettingsBackup)
     * so one file moves phone<->PC. Secrets excluded there and here.
     */
    override suspend fun exportSettingsBackup(): String {
        val stored = dataStore.data.first()
        val values = stored.asMap().mapNotNull { (key, value) ->
            if (key.name in SettingsBackup.EXCLUDED_KEYS) null
            else toBackupValue(value)?.let { key.name to it }
        }.toMap()
        return SettingsBackup.encode(
            preferences = values,
            extraStores = emptyMap(),
            exportedAtEpochMs = System.currentTimeMillis(),
            appVersion = "2.1.7"
        )
    }

    override suspend fun previewSettingsBackup(json: String): SettingsBackupPreview? {
        val contents = decodeAnyBackup(json) ?: return null
        val current = dataStore.data.first().asMap().keys.map { it.name }
        val removeCount = current.count {
            it !in SettingsBackup.EXCLUDED_KEYS && it !in contents.preferences
        }
        return SettingsBackupPreview(
            restoreCount = contents.preferences.size,
            skippedCount = contents.skippedCount,
            removeCount = removeCount,
            appVersion = contents.appVersion,
            exportedAtEpochMs = contents.exportedAtEpochMs
        )
    }

    /**
     * Exact replace: settings the backup does not carry are removed
     * (credentials/PIN never touched). Legacy PC format still imports.
     */
    override suspend fun importSettingsBackup(json: String): Boolean {
        val contents = decodeAnyBackup(json) ?: return false
        dataStore.edit { mutable ->
            val currentKeys = mutable.asMap().keys.map { it.name }
            currentKeys.forEach { name ->
                if (name !in SettingsBackup.EXCLUDED_KEYS && name !in contents.preferences) {
                    mutable.remove(stringPreferencesKey(name))
                }
            }
            contents.preferences.forEach { (name, value) -> writeBackupValue(mutable, name, value) }
        }
        return true
    }

    private fun decodeAnyBackup(json: String): SettingsBackup.Contents? {
        when (val decoded = SettingsBackup.decode(json)) {
            is SettingsBackup.DecodeResult.Ok -> return decoded.contents
            is SettingsBackup.DecodeResult.Failed -> Unit
        }
        // Legacy PC format ("teledrive-v2-settings", t/v entries).
        val root = runCatching { Json.parseToJsonElement(json).jsonObject }.getOrNull()
            ?: return null
        if (root["format"]?.jsonPrimitive?.content != BACKUP_FORMAT) return null
        val values = root["values"]?.jsonObject ?: return null
        var skipped = 0
        val preferences = LinkedHashMap<String, SettingsBackup.Value>()
        for ((name, element) in values) {
            if (name in SettingsBackup.EXCLUDED_KEYS) { skipped++; continue }
            val entry = element as? JsonObject
            val type = entry?.get("t")?.jsonPrimitive?.content
            val raw = entry?.get("v")
            val value = when (type) {
                "s" -> raw?.jsonPrimitive?.content?.let { SettingsBackup.Value.StringValue(it) }
                "b" -> runCatching { raw?.jsonPrimitive?.boolean }.getOrNull()
                    ?.let { SettingsBackup.Value.Bool(it) }
                "i" -> runCatching { raw?.jsonPrimitive?.int }.getOrNull()
                    ?.let { SettingsBackup.Value.IntValue(it) }
                "l" -> runCatching { raw?.jsonPrimitive?.long }.getOrNull()
                    ?.let { SettingsBackup.Value.LongValue(it) }
                "f" -> runCatching { raw?.jsonPrimitive?.float }.getOrNull()
                    ?.let { SettingsBackup.Value.FloatValue(it) }
                "ss" -> runCatching {
                    raw?.jsonArray?.map { it.jsonPrimitive.content }?.toSet()
                }.getOrNull()?.let { SettingsBackup.Value.StringSetValue(it) }
                else -> null
            }
            if (value == null) skipped++ else preferences[name] = value
        }
        return SettingsBackup.Contents(0L, "", preferences, emptyMap(), skipped)
    }

    private fun toBackupValue(value: Any): SettingsBackup.Value? = when (value) {
        is Boolean -> SettingsBackup.Value.Bool(value)
        is Int -> SettingsBackup.Value.IntValue(value)
        is Long -> SettingsBackup.Value.LongValue(value)
        is Float -> SettingsBackup.Value.FloatValue(value)
        is Double -> SettingsBackup.Value.DoubleValue(value)
        is String -> SettingsBackup.Value.StringValue(value)
        is Set<*> -> value.filterIsInstance<String>()
            .takeIf { it.size == value.size }
            ?.let { SettingsBackup.Value.StringSetValue(it.toSet()) }
        else -> null
    }

    private fun writeBackupValue(
        mutable: androidx.datastore.preferences.core.MutablePreferences,
        name: String,
        value: SettingsBackup.Value
    ) {
        when (value) {
            is SettingsBackup.Value.Bool -> mutable[booleanPreferencesKey(name)] = value.value
            is SettingsBackup.Value.IntValue -> mutable[intPreferencesKey(name)] = value.value
            is SettingsBackup.Value.LongValue -> mutable[longPreferencesKey(name)] = value.value
            is SettingsBackup.Value.FloatValue -> mutable[floatPreferencesKey(name)] = value.value
            is SettingsBackup.Value.DoubleValue ->
                mutable[androidx.datastore.preferences.core.doublePreferencesKey(name)] = value.value
            is SettingsBackup.Value.StringValue -> mutable[stringPreferencesKey(name)] = value.value
            is SettingsBackup.Value.StringSetValue ->
                mutable[stringSetPreferencesKey(name)] = value.value
        }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T =
        name?.let { runCatching { enumValueOf<T>(it) }.getOrNull() } ?: default

    private companion object {
        /** Legacy PC backup format id, still accepted on import. */
        const val BACKUP_FORMAT = "teledrive-v2-settings"
    }
}
