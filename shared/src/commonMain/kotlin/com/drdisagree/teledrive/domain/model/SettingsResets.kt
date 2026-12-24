package com.drdisagree.teledrive.domain.model

/** Settings pages that offer a reset (spec Part 11.1). */
enum class ResettableSettingsPage {
    APPEARANCE,
    PLAYBACK,
    STORAGE,
    NOTIFICATIONS,
    ADVANCED,
    KEYBOARD
}

/**
 * Per-page and full settings resets (spec Part 11.1: per-setting /
 * per-page / full reset, with changed settings marked).
 *
 * A page reset restores exactly that page's fields to the shipped
 * defaults. A full reset applies every page reset plus the sort
 * choices — and nothing else: identity and session state (the storage
 * channel binding, onboarding), security state (app lock, encryption
 * choices, key-backup bookkeeping), backup configuration, proxy
 * configuration and per-folder/per-feature presentation memory are
 * never touched by a reset, because silently flipping any of them
 * would break the library, unlock the app, or cut the connection.
 */
object SettingsResets {

    private val defaults = UserPreferences()

    fun resetPage(prefs: UserPreferences, page: ResettableSettingsPage): UserPreferences =
        when (page) {
            ResettableSettingsPage.APPEARANCE -> prefs.copy(
                theme = defaults.theme,
                darkStyle = defaults.darkStyle,
                previewBackgroundMode = defaults.previewBackgroundMode,
                accentColorArgb = defaults.accentColorArgb,
                followSystemAccent = defaults.followSystemAccent,
                interfaceScalePercent = defaults.interfaceScalePercent,
                windowMaterial = defaults.windowMaterial,
                language = defaults.language,
                dynamicColor = defaults.dynamicColor,
                viewMode = defaults.viewMode,
                gridSize = defaults.gridSize,
                galleryViewMode = defaults.galleryViewMode,
                galleryGridSize = defaults.galleryGridSize,
                albumGridSize = defaults.albumGridSize,
                layoutDensity = defaults.layoutDensity,
                // The transfer widget's look lives in Appearance
                // (2.1.2 field test), so its reset lives here too:
                // style, colour and parked position return to
                // defaults, bringing the widget back visibly (B9).
                showTransferWidget = defaults.showTransferWidget,
                transferWidgetStyle = defaults.transferWidgetStyle,
                transferWidgetColor = defaults.transferWidgetColor,
                transferWidgetCustomColorArgb =
                    defaults.transferWidgetCustomColorArgb,
                transferWidgetPosition = defaults.transferWidgetPosition,
                transferStripXFraction = defaults.transferStripXFraction,
                transferShowTabPosition = defaults.transferShowTabPosition,
                transferWidgetHidden = defaults.transferWidgetHidden,
                transferStripPosition = defaults.transferStripPosition,
                transferWidgetsEnabled = defaults.transferWidgetsEnabled,
                transferWidgetColours = defaults.transferWidgetColours,
                transferWidgetPlacements = defaults.transferWidgetPlacements,
                showHiddenFiles = defaults.showHiddenFiles,
                showArchivedFiles = defaults.showArchivedFiles,
                showRecentFiles = defaults.showRecentFiles,
                linkPreviews = defaults.linkPreviews,
                textPreviewScale = defaults.textPreviewScale,
                showThumbnailPills = defaults.showThumbnailPills,
                fileIconColors = defaults.fileIconColors,
                accentLevel = defaults.accentLevel,
                galleryHeaderCollapsed = defaults.galleryHeaderCollapsed,
                albumSortField = defaults.albumSortField,
                albumSortDirection = defaults.albumSortDirection,
                archiveThumbnailSize = defaults.archiveThumbnailSize
            )

            ResettableSettingsPage.PLAYBACK -> prefs.copy(
                backgroundPlayback = defaults.backgroundPlayback,
                streamBeforeDownload = defaults.streamBeforeDownload,
                pdfEngine = defaults.pdfEngine,
                preferredAudioLanguage = defaults.preferredAudioLanguage,
                preferredSubtitleLanguage = defaults.preferredSubtitleLanguage,
                playerTheme = defaults.playerTheme,
                playerIconColor = defaults.playerIconColor,
                playerBackingStrength = defaults.playerBackingStrength,
                playerCustomColors = defaults.playerCustomColors,
                showLyrics = defaults.showLyrics,
                lyricsSyncOffsetMs = defaults.lyricsSyncOffsetMs,
                lyricsRomanizationLanguages = defaults.lyricsRomanizationLanguages
            )

            ResettableSettingsPage.STORAGE -> prefs.copy(
                maxCacheSizeMb = defaults.maxCacheSizeMb,
                trashAutoClearDays = defaults.trashAutoClearDays,
                downloadDirectory = defaults.downloadDirectory,
                useNativeFilePicker = defaults.useNativeFilePicker,
                filePickerChoice = defaults.filePickerChoice
            )

            ResettableSettingsPage.NOTIFICATIONS -> prefs.copy(
                backupNotifications = defaults.backupNotifications,
                failureNotifications = defaults.failureNotifications,
                transferNotifications = defaults.transferNotifications
            )

            ResettableSettingsPage.ADVANCED -> prefs.copy(
                transferConcurrency = defaults.transferConcurrency,
                uploadConcurrency = defaults.uploadConcurrency,
                downloadConcurrency = defaults.downloadConcurrency,
                transferRetryCount = defaults.transferRetryCount,
                allowMeteredTransfers = defaults.allowMeteredTransfers,
                debugLogging = defaults.debugLogging,
                searchRankFrequentFirst = defaults.searchRankFrequentFirst,
                updateCheckEnabled = defaults.updateCheckEnabled
            )

            ResettableSettingsPage.KEYBOARD -> prefs.copy(
                shortcutOverrides = defaults.shortcutOverrides,
                customCommands = defaults.customCommands
            )
        }

    /** Every page reset plus the sort choices; the preserved state above is untouched. */
    fun resetAll(prefs: UserPreferences): UserPreferences {
        var result = prefs
        for (page in ResettableSettingsPage.entries) {
            result = resetPage(result, page)
        }
        return result.copy(
            sortField = defaults.sortField,
            sortDirection = defaults.sortDirection,
            gallerySortField = defaults.gallerySortField,
            gallerySortDirection = defaults.gallerySortDirection,
            // Item 20: remembered search/Recent-dismissals reset too.
            searchMemory = defaults.searchMemory,
            recentDismissedIds = defaults.recentDismissedIds
        )
    }

    /** Whether [page]'s fields differ from the shipped defaults — the "changed" mark. */
    fun pageChanged(prefs: UserPreferences, page: ResettableSettingsPage): Boolean =
        resetPage(prefs, page) != prefs

    fun changedPages(prefs: UserPreferences): Set<ResettableSettingsPage> =
        ResettableSettingsPage.entries.filter { pageChanged(prefs, it) }.toSet()

    /** Whether a full reset would change anything (page fields or sort choices). */
    fun anyChanged(prefs: UserPreferences): Boolean = resetAll(prefs) != prefs
}
