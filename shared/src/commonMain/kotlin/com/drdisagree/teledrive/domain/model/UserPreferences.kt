package com.drdisagree.teledrive.domain.model

/** vc263/2.1.16: Gallery Audio tab mode. ALL = flat song list (default);
 * FOLDERS = nested audio folder cards. */
enum class AudioGalleryMode { ALL, FOLDERS }

data class UserPreferences(
    val onboardingComplete: Boolean = false,
    val storageChatId: Long? = null,

    val autoBackupEnabled: Boolean = false,
    val instantBackupEnabled: Boolean = true,
    val backupFolders: Set<String> = emptySet(),
    val backupWifiOnly: Boolean = false,
    val downloadDirectory: String? = null,
    val backupChargingOnly: Boolean = false,
    val backupIntervalHours: Int = 24,
    val backupMaxFileSizeMb: Int = 0,

    val maxCacheSizeMb: Int = 1024,
    val trashAutoClearDays: Int = 30,

    val appLockEnabled: Boolean = false,
    /** Salted hash of the desktop app-lock PIN/password; empty when none is set. */
    val appLockPinHash: String = "",
    val blockScreenCapture: Boolean = false,
    val autoLockTimeoutMinutes: Int = 5,
    val encryptFiles: Boolean = false,
    val deleteAfterUpload: Boolean = false,
    val encryptThumbnails: Boolean = false,
    val keyBackupCreated: Boolean = false,
    val folderOwnershipRepaired: Boolean = false,

    val theme: AppTheme = AppTheme.SYSTEM,
    /** Which dark the SYSTEM theme choice wears when the OS is dark (Part 11.2). */
    val darkStyle: DarkStyle = DarkStyle.DARK,
    /** Accent colour as ARGB; 0 keeps the theme's own accent (Part 11.2). */
    val accentColorArgb: Int = 0,
    /** Desktop: take the accent from the Windows accent colour (Part 11.2). */
    val followSystemAccent: Boolean = false,
    /** Interface scale in percent, 80..150, on top of the OS scale (Part 11.2). Desktop-applied. */
    val interfaceScalePercent: Int = 100,
    /** Windows 11 window background material (Part 11.2). Desktop-applied. */
    val windowMaterial: WindowMaterial = WindowMaterial.NONE,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val dynamicColor: Boolean = true,
    val viewMode: ViewMode = ViewMode.GRID,
    val gridSize: Int = 3,
    val galleryViewMode: ViewMode = ViewMode.GRID,
    val galleryGridSize: Int = 6,
    val albumGridSize: Int = 5,
    val layoutDensity: LayoutDensity = LayoutDensity.COMFORTABLE,
    val showHiddenFiles: Boolean = true,
    val showArchivedFiles: Boolean = true,
    val showRecentFiles: Boolean = true,
    val linkPreviews: Boolean = true,
    val textPreviewScale: Float = 1f,
    /** Image/video preview background (parity item 45). */
    val previewBackgroundMode: PreviewBackgroundMode = PreviewBackgroundMode.THEME,

    val sortField: FileSortField = FileSortField.NAME,
    val sortDirection: SortDirection = SortDirection.ASCENDING,
    val gallerySortField: FileSortField = FileSortField.DATE_MODIFIED,
    val gallerySortDirection: SortDirection = SortDirection.DESCENDING,

    val backgroundPlayback: Boolean = false,
    /** 2.1.19: show the video floating/mini bar (off = hidden, still playing, return pill). */
    val showVideoFloatingBar: Boolean = true,
    /** 2.1.19: show the audio mini bar (off = hidden, still playing, return pill). */
    val showAudioMiniBar: Boolean = true,
    /** Cover colour wash/accent from artwork; off = theme only. */
    val adaptColorsToArtwork: Boolean = true,
    /** Draggable main sidebar width (dp), double-click resets. */
    val sidebarWidthDp: Float = 232f,
    /** Draggable viewer side-panel width (dp): PDF/book panels. */
    val viewerSidePanelWidthDp: Float = 264f,
    val streamBeforeDownload: Boolean = true,
    /** Which engine opens PDFs (Part 11.2). Desktop honours SYSTEM; elsewhere built-in. */
    val pdfEngine: PdfEngine = PdfEngine.BUILT_IN,
    val preferredAudioLanguage: String = "",
    val preferredSubtitleLanguage: String = "",

    val backupNotifications: Boolean = true,
    val failureNotifications: Boolean = true,
    /** Desktop tray balloon when a batch of downloads/uploads finishes. */
    val transferNotifications: Boolean = true,
    /** The floating transfer strip over the desktop shell. */
    val showTransferWidget: Boolean = true,
    /** Strip or draggable bubble (old-app carry-over, restored). */
    val transferWidgetStyle: TransferWidgetStyle = TransferWidgetStyle.STRIP,
    /**
     * Widget colour preset index; 0 follows the appearance accent,
     * -1 is the user's custom colour below.
     */
    val transferWidgetColor: Int = 0,
    /** Custom widget colour as ARGB; used when transferWidgetColor is -1. */
    val transferWidgetCustomColorArgb: Int = 0,
    /** Bubble position as "xFraction,yFraction" of the window; empty = default corner. */
    val transferWidgetPosition: String = "",
    /**
     * Strip position along the bottom as a fraction of its travel
     * range (0 = left, 1 = right/default, anywhere between, no
     * snap). Separate from the bubble position so the two faces
     * never clobber each other.
     */
    val transferStripXFraction: Float = 1f,
    /** Show-tab position as "xFraction,yFraction"; empty = right edge centre. */
    val transferShowTabPosition: String = "",
    /**
     * Hidden behind the Show pill (2.1.11): permanent until the
     * user clicks Show. Persisted across restart; navigation,
     * uploads/downloads, viewers, settings, search and music
     * never resurrect the wide bar/bubble by themselves.
     */
    val transferWidgetHidden: Boolean = false,
    /**
     * THE transfer-widget anchor (2.1.12): shared centre
     * "xFraction,yFraction" for strip, Show pill and bubble —
     * one widget, one spot, resting exactly where dropped
     * (2.1.18: no snap). The per-face positions above are
     * legacy migration inputs only and are no longer written.
     */
    val transferStripPosition: String = "",
    /**
     * Transfer-widget family strings (2.1.14-2.1.17 Clean Card /
     * Capsule / Pranto Island), kept only so the read-time
     * migration in [withWidgetFamilyMigrated] can move the
     * choice onto the legacy fields above; cleared after
     * migration and never written again.
     */
    val transferWidgetsEnabled: String = "",
    val transferWidgetColours: String = "",
    val transferWidgetPlacements: String = "",

    /** Legacy combined limit; migrated into the split limits below on read. */
    val transferConcurrency: Int = 2,
    val uploadConcurrency: Int = 2,
    val downloadConcurrency: Int = 2,
    /** Transfers screen sort (STATUS/PRIORITY/LARGEST/SMALLEST/NEWEST/OLDEST/NAME). */
    val transfersSortOrder: String = "STATUS",
    val transferRetryCount: Int = 3,
    val allowMeteredTransfers: Boolean = true,
    val debugLogging: Boolean = false,
    /** Search (§3.2): rank frequently opened items first; clearable in Search. */
    val searchRankFrequentFirst: Boolean = true,
    /** Desktop: true = Windows native picker, false = built-in picker (parity 30).
     * Legacy mirror of [filePickerChoice] for older builds; the enum wins. */
    val useNativeFilePicker: Boolean = false,
    /** Desktop: which folder/file picker everywhere (Ours/Windows/RustyFiles/Arke). */
    val filePickerChoice: FilePickerChoice = FilePickerChoice.OURS,

    /** Per-folder view/sort/scroll memory (Part 2), encoded by [FolderViewMemory]. */
    val folderViewMemory: String = "",

    /** Shortcut overrides (Part 2), encoded by [ShortcutCatalog]. */
    val shortcutOverrides: String = "",

    /** User-defined commands (parity 287), encoded by [CustomCommands]. */
    val customCommands: String = "",

    /** Favourite folder order + display aliases (Part 10.2), encoded by [FavouritePresentation]. */
    val favoritePresentation: String = "",
    /** Files context-menu order + hidden entries, encoded by ContextMenuConfig (Part 11.1). */
    val contextMenuConfig: String = "",

    /** Desktop shell session — open tabs, active tab, split view (Part 2). */
    val shellSession: String = "",

    val updateCheckEnabled: Boolean = true,
    val lastUpdateCheckAt: Long = 0L,
    /** Last completed full channel resync; persisted so a cold start
     *  does not immediately re-run one (section CPU report §3). */
    val lastFullSyncAt: Long = 0L,
    val notifiedUpdateVersion: String = "",
    val skippedUpdateVersion: String = "",

    val proxyEnabled: Boolean = false,
    val activeProxyId: String = "",

    // ---- 2.1.6 slice 4: Android parity (vc235 finalisation) ----
    /** Item 15: number+kind frosted pill on thumbnails. Default on. */
    val showThumbnailPills: Boolean = true,
    /** Per-file-type icon colours, FileIconColorsCodec string; "" = built-in. */
    val fileIconColors: String = "",
    /** Accent intensity beside the accent colour. */
    val accentLevel: AccentLevel = AccentLevel.MEDIUM,
    /** vc233: Gallery header put away by his tap, persistent, never auto-hide. */
    val galleryHeaderCollapsed: Boolean = false,
    /** Item 8 player customisation core. */
    val playerTheme: PlayerTheme = PlayerTheme.AUTO,
    val playerIconColor: PlayerIconColor = PlayerIconColor.THEME_DEFAULT,
    val playerBackingStrength: PlayerBackingStrength = PlayerBackingStrength.SOFT,
    /** PlayerCustomColorsCodec string; "" = theme defaults. */
    val playerCustomColors: String = "",
    /** Album sort + archive thumbnail size (Android prefs). */
    val albumSortField: AlbumSortField = AlbumSortField.DATE_MODIFIED,
    val albumSortDirection: SortDirection = SortDirection.DESCENDING,
    /** Audio tab All/Folders toggle, remembered per device. */
    val audioGalleryMode: AudioGalleryMode = AudioGalleryMode.ALL,
    /** Audio folder cards' own sort, separate from Albums. */
    val audioFolderSortField: AlbumSortField = AlbumSortField.DATE_MODIFIED,
    val audioFolderSortDirection: SortDirection = SortDirection.DESCENDING,
    val archiveThumbnailSize: ThumbnailSize = ThumbnailSize.MEDIUM,
    /** Lyrics Settings surface (Android prefs). */
    val showLyrics: Boolean = true,
    val lyricsSyncOffsetMs: Long = 0L,
    /** Aa lyrics text size, 0.7..1.5 (2.1.19). */
    val lyricsTextScale: Float = 1f,
    val lyricsRomanizationLanguages: Set<String> = emptySet(),
    /** Item 23: Recent entries dismissed/cleared, RecentDismissedCodec string. */
    val recentDismissedIds: String = "",
    /** Item 20: remembered search query + position, SearchMemory string. */
    val searchMemory: String = ""
)
