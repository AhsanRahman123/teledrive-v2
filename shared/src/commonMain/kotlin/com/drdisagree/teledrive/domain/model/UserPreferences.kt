package com.drdisagree.teledrive.domain.model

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
    /** Desktop: true = Windows native picker, false = built-in picker (parity 30). */
    val useNativeFilePicker: Boolean = false,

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
    val notifiedUpdateVersion: String = "",
    val skippedUpdateVersion: String = "",

    val proxyEnabled: Boolean = false,
    val activeProxyId: String = ""
)
