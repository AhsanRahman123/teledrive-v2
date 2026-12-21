package com.drdisagree.teledrive.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.diagnostics.DiagnosticsReport
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.DeleteConsentRequest
import com.drdisagree.teledrive.core.logging.DebugLogRecorder
import com.drdisagree.teledrive.core.permissions.PermissionChecker
import com.drdisagree.teledrive.core.security.AppLockManager
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramUser
import com.drdisagree.teledrive.core.transfer.MaintenanceScheduler
import com.drdisagree.teledrive.core.transfer.TransferScheduler
import com.drdisagree.teledrive.core.update.UpdateChecker
import com.drdisagree.teledrive.data.repository.LocalDataWiper
import com.drdisagree.teledrive.domain.diagnostics.DiagnosticsSnapshot
import com.drdisagree.teledrive.domain.diagnostics.DiagnosticsSource
import com.drdisagree.teledrive.domain.model.BackupTrigger
import com.drdisagree.teledrive.domain.model.ResettableSettingsPage
import com.drdisagree.teledrive.domain.model.SettingsResets
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.BackupRepository
import com.drdisagree.teledrive.domain.repository.CacheRepository
import com.drdisagree.teledrive.domain.repository.ChannelRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.KeyBackupRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.SyncRepository
import com.drdisagree.teledrive.domain.repository.TelegramAuthRepository
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.common.toUiText
import com.drdisagree.teledrive.presentation.files.ShareRequest
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.about_no_update
import com.drdisagree.teledrive.resources.files_removed_local_copies
import com.drdisagree.teledrive.resources.message_backing_up_new_folder
import com.drdisagree.teledrive.resources.message_cache_cleared
import com.drdisagree.teledrive.resources.message_key_backup_saved
import com.drdisagree.teledrive.resources.message_key_restored
import com.drdisagree.teledrive.resources.message_rebuild_done
import com.drdisagree.teledrive.resources.message_thumbnails_cleared
import com.drdisagree.teledrive.resources.message_wrong_passphrase
import com.drdisagree.teledrive.resources.rebuild_locked_files
import com.drdisagree.teledrive.resources.settings_backup_invalid
import com.drdisagree.teledrive.resources.settings_backup_restored
import com.drdisagree.teledrive.resources.settings_backup_saved
import com.drdisagree.teledrive.resources.settings_debug_log_empty
import com.drdisagree.teledrive.resources.settings_free_up_none
import com.drdisagree.teledrive.resources.settings_nothing_to_remove
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val telegramAuthRepository: TelegramAuthRepository,
    private val telegramClient: TelegramClient,
    private val cacheRepository: CacheRepository,
    private val fileRepository: FileRepository,
    private val keyBackupRepository: KeyBackupRepository,
    private val syncRepository: SyncRepository,
    private val localDataWiper: LocalDataWiper,
    private val channelRepository: ChannelRepository,
    private val backupRepository: BackupRepository,
    private val appLockManager: AppLockManager,
    private val maintenanceScheduler: MaintenanceScheduler,
    private val transferScheduler: TransferScheduler,
    val permissionChecker: PermissionChecker,
    private val updateChecker: UpdateChecker,
    private val debugLogRecorder: DebugLogRecorder,
    private val diagnosticsSource: DiagnosticsSource,
    private val storagePaths: AppStoragePaths
) : ViewModel() {

    private val user = MutableStateFlow<TelegramUser?>(null)

    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private val _shareRequests = MutableSharedFlow<ShareRequest>(extraBufferCapacity = 1)
    val shareRequests = _shareRequests.asSharedFlow()

    private val _keyBackupWorking = MutableStateFlow(false)
    val keyBackupWorking: StateFlow<Boolean> = _keyBackupWorking.asStateFlow()

    /** Item 22: per-channel storage by kind, trash split out. */
    val storageByKind: StateFlow<List<com.drdisagree.teledrive.domain.model.ChannelStorageUsage>> =
        combine(
            fileRepository.observeChannelKindUsage(),
            channelRepository.observeChannels()
        ) { rows, channels ->
            com.drdisagree.teledrive.domain.model.aggregateStorageByKind(rows, channels)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.preferences,
        user,
        telegramAuthRepository.connectionState,
        cacheRepository.observeStats(),
        syncRepository.syncing
    ) { prefs, currentUser, connection, cacheStats, syncing ->
        // Remember the last real preferences process-wide: every
        // section creates a fresh ViewModel, and starting each
        // one from a blank loading spinner was the 2.1.6
        // "settings opens blank white" verdict. The next section
        // opens instantly on the true values; the flow then
        // confirms them.
        lastKnownPreferences = prefs
        SettingsUiState(
            preferences = prefs,
            user = currentUser,
            connection = connection,
            cacheStats = cacheStats,
            syncing = syncing,
            loading = false
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        lastKnownPreferences?.let {
            SettingsUiState(preferences = it, loading = false)
        } ?: SettingsUiState()
    )

    companion object {
        @Volatile
        private var lastKnownPreferences: UserPreferences? = null
    }

    init {
        viewModelScope.launch {
            cacheRepository.refreshStats()
            when (val result = telegramAuthRepository.getCurrentUser()) {
                is AppResult.Success -> user.value = result.value
                is AppResult.Failure -> Unit
            }
        }
    }

    /** Part 11.1: restore one settings page to its defaults. */
    fun resetPage(page: ResettableSettingsPage) {
        update { SettingsResets.resetPage(it, page) }
    }

    /** Part 11.1: restore every settings page; account/security/backup/connection state is kept. */
    fun resetAllSettings() {
        update { SettingsResets.resetAll(it) }
    }

    fun update(transform: (UserPreferences) -> UserPreferences) {
        viewModelScope.launch {
            val previous = settingsRepository.preferences.first()
            settingsRepository.update(transform)
            val current = settingsRepository.preferences.first()
            if (current.linkPreviews != previous.linkPreviews) {
                cacheRepository.clearLinkThumbnails()
            }
            if (current.maxCacheSizeMb != previous.maxCacheSizeMb) {
                // The cap is real the moment it changes (Part 11.2), not
                // only at the next startup enforcement.
                cacheRepository.enforceLimit(current.maxCacheSizeMb.toLong() * 1024 * 1024)
                cacheRepository.refreshStats()
            }
            if (current.allowMeteredTransfers != previous.allowMeteredTransfers ||
                current.backupChargingOnly != previous.backupChargingOnly ||
                current.backupWifiOnly != previous.backupWifiOnly
            ) {
                transferScheduler.rekick(current.allowMeteredTransfers)
            }
            if (current.updateCheckEnabled != previous.updateCheckEnabled) {
                maintenanceScheduler.scheduleUpdateCheck(current.updateCheckEnabled)
            }
            backupRepository.syncActiveSessionWithSelection()
            rescheduleWork()
        }
    }

    private suspend fun scanForNewBackupWork() {
        when (val result = backupRepository.startBackup(BackupTrigger.MANUAL)) {
            is AppResult.Success -> result.value?.let {
                _messages.tryEmit(UiText.Resource(Res.string.message_backing_up_new_folder))
            }

            is AppResult.Failure -> Unit
        }
    }

    private suspend fun rescheduleWork() {
        val prefs = settingsRepository.preferences.first()
        maintenanceScheduler.scheduleAll(
            backupEnabled = prefs.autoBackupEnabled && prefs.backupIntervalHours > 0,
            backupIntervalHours = prefs.backupIntervalHours,
            wifiOnly = prefs.backupWifiOnly,
            chargingOnly = prefs.backupChargingOnly,
            instantBackup = prefs.instantBackupEnabled,
            updateChecks = prefs.updateCheckEnabled
        )
    }

    val backupFolders: StateFlow<Set<String>> = settingsRepository.preferences
        .map { it.storageChatId }
        .distinctUntilChanged()
        .flatMapLatest { chatId ->
            channelRepository.observeChannels().map { channels ->
                channels.firstOrNull { it.chatId == chatId }?.backupFolders.orEmpty()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun addBackupFolder(path: String) {
        editBackupFolders { it + path }
    }

    fun removeBackupFolder(path: String) {
        editBackupFolders { it - path }
    }

    private fun editBackupFolders(transform: (Set<String>) -> Set<String>) {
        viewModelScope.launch {
            val chatId = settingsRepository.preferences.first().storageChatId ?: return@launch
            val before = channelRepository.backupFolders(chatId)
            val after = transform(before)
            if (after == before) return@launch
            channelRepository.setBackupFolders(chatId, after)
            backupRepository.syncActiveSessionWithSelection()
            rescheduleWork()
            if ((after - before).isNotEmpty()) scanForNewBackupWork()
        }
    }

    fun notify(message: UiText) {
        _messages.tryEmit(message)
    }

    /**
     * Turns encryption on only after the key backup is saved, so nothing is sealed with an
     * unrecoverable key.
     */
    fun backUpEncryptionKey(passphrase: String, hint: String, enableEncryption: Boolean) {
        _keyBackupWorking.value = true
        viewModelScope.launch {
            val result = keyBackupRepository.createBackup(
                passphrase.toCharArray(),
                hint.takeIf { it.isNotBlank() }
            )
            _keyBackupWorking.value = false
            when (result) {
                is AppResult.Success -> {
                    settingsRepository.update {
                        it.copy(
                            keyBackupCreated = true,
                            encryptFiles = if (enableEncryption) true else it.encryptFiles
                        )
                    }
                    _messages.tryEmit(UiText.Resource(Res.string.message_key_backup_saved))
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    /** Only callable once a key backup exists. */
    fun enableEncryption() {
        update { it.copy(encryptFiles = true) }
    }

    fun disableEncryption() {
        update { it.copy(encryptFiles = false) }
    }

    private val _keyHint = MutableStateFlow<KeyHint>(KeyHint.Unknown)
    val keyHint: StateFlow<KeyHint> = _keyHint.asStateFlow()

    fun loadKeyHint() {
        _keyHint.value = KeyHint.Loading
        viewModelScope.launch {
            _keyHint.value = when (val result = keyBackupRepository.backupHint()) {
                is AppResult.Success -> KeyHint.Loaded(result.value)
                is AppResult.Failure -> KeyHint.Missing
            }
        }
    }

    fun restoreEncryptionKey(passphrase: String) {
        _keyBackupWorking.value = true
        viewModelScope.launch {
            val result = keyBackupRepository.restore(passphrase.toCharArray())
            _keyBackupWorking.value = false
            when (result) {
                is AppResult.Success -> {
                    if (result.value) {
                        settingsRepository.update { it.copy(keyBackupCreated = true) }
                        _messages.tryEmit(UiText.Resource(Res.string.message_key_restored))
                        syncRepository.fullResync()
                    } else {
                        _messages.tryEmit(UiText.Resource(Res.string.message_wrong_passphrase))
                    }
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    val reclaimableBytes: StateFlow<Long> = fileRepository.observeReclaimableBytes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    private val _deleteConsentRequests = MutableSharedFlow<DeleteConsentRequest>(extraBufferCapacity = 1)
    val deleteConsentRequests = _deleteConsentRequests.asSharedFlow()

    val indexedSoFar: StateFlow<Int> = syncRepository.indexedSoFar
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun reportNothingToFree() {
        _messages.tryEmit(UiText.Resource(Res.string.settings_free_up_none))
    }

    fun freeUpSpace() {
        viewModelScope.launch {
            when (val result = fileRepository.freeUpSpace()) {
                is AppResult.Success -> {
                    val consent = result.value.consentRequest
                    if (consent != null) {
                        _deleteConsentRequests.tryEmit(consent)
                    } else {
                        _messages.tryEmit(
                            if (result.value.deletedCount == 0) {
                                UiText.Resource(Res.string.settings_nothing_to_remove)
                            } else {
                                UiText.Resource(
                                    Res.string.files_removed_local_copies,
                                    result.value.deletedCount
                                )
                            }
                        )
                    }
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            cacheRepository.clearAll()
            _messages.tryEmit(UiText.Resource(Res.string.message_cache_cleared))
        }
    }

    fun clearThumbnails() {
        viewModelScope.launch {
            cacheRepository.clearThumbnails()
            _messages.tryEmit(UiText.Resource(Res.string.message_thumbnails_cleared))
        }
    }

    fun checkForUpdates() {
        if (_updateState.value is UpdateState.Checking) return
        viewModelScope.launch {
            _updateState.value = UpdateState.Checking
            val release = updateChecker.newerRelease()
            settingsRepository.update { it.copy(notifiedUpdateVersion = release?.version ?: "") }
            settingsRepository.update { it.copy(lastUpdateCheckAt = System.currentTimeMillis()) }
            _updateState.value = if (release == null) {
                _messages.tryEmit(UiText.Resource(Res.string.about_no_update))
                UpdateState.Idle
            } else {
                UpdateState.Available(release)
            }
        }
    }

    fun dismissUpdate() {
        _updateState.value = UpdateState.Idle
    }

    // Diagnostics & backup (spec §3.7): the storage/frame snapshot, the
    // redacted problem report (exact text shown before copying), and
    // the one-file settings backup (credentials never included).
    private val _diagnostics = MutableStateFlow<DiagnosticsSnapshot?>(null)
    val diagnostics: StateFlow<DiagnosticsSnapshot?> = _diagnostics.asStateFlow()

    private val _reportText = MutableStateFlow<String?>(null)
    val reportText: StateFlow<String?> = _reportText.asStateFlow()

    fun loadDiagnostics() {
        viewModelScope.launch { _diagnostics.value = diagnosticsSource.snapshot() }
    }

    fun buildProblemReport(appVersion: String) {
        viewModelScope.launch {
            val snapshot = diagnosticsSource.snapshot()
            _diagnostics.value = snapshot
            val prefs = settingsRepository.preferences.first()
            _reportText.value = DiagnosticsReport.build(
                appVersion = appVersion,
                platform = listOf(
                    System.getProperty("os.name").orEmpty(),
                    System.getProperty("os.version").orEmpty()
                ).joinToString(" ").trim(),
                snapshot = snapshot,
                settingsSummary = listOf(
                    "Theme" to prefs.theme.name,
                    "Language" to prefs.language.name,
                    "View" to prefs.viewMode.name,
                    "Sort" to prefs.sortField.name,
                    "Stream before download" to prefs.streamBeforeDownload.toString(),
                    "Background playback" to prefs.backgroundPlayback.toString(),
                    "Search ranks frequent first" to prefs.searchRankFrequentFirst.toString(),
                    "Upload concurrency" to prefs.uploadConcurrency.toString(),
                    "Download concurrency" to prefs.downloadConcurrency.toString()
                )
            )
        }
    }

    fun dismissProblemReport() {
        _reportText.value = null
    }

    fun exportSettingsBackup() {
        viewModelScope.launch {
            val json = settingsRepository.exportSettingsBackup()
            val file = File(storagePaths.filesDir, SETTINGS_BACKUP_FILE)
            withContext(Dispatchers.IO) { file.writeText(json) }
            _messages.tryEmit(
                UiText.Resource(Res.string.settings_backup_saved, file.absolutePath)
            )
        }
    }

    /** Item 21: import waits for a confirm showing restore/remove counts. */
    private val _backupImportPreview =
        MutableStateFlow<com.drdisagree.teledrive.domain.repository.SettingsBackupPreview?>(null)
    val backupImportPreview:
        StateFlow<com.drdisagree.teledrive.domain.repository.SettingsBackupPreview?> =
        _backupImportPreview.asStateFlow()
    private var pendingBackupJson: String? = null

    fun importSettingsBackup(path: String) {
        viewModelScope.launch {
            val json = withContext(Dispatchers.IO) {
                runCatching { File(path).readText() }.getOrNull()
            }
            val preview = json?.let { settingsRepository.previewSettingsBackup(it) }
            if (json == null || preview == null) {
                _messages.tryEmit(UiText.Resource(Res.string.settings_backup_invalid))
                return@launch
            }
            pendingBackupJson = json
            _backupImportPreview.value = preview
        }
    }

    fun confirmImportSettingsBackup() {
        val json = pendingBackupJson ?: return
        pendingBackupJson = null
        _backupImportPreview.value = null
        viewModelScope.launch {
            val restored = runCatching { settingsRepository.importSettingsBackup(json) }
                .getOrDefault(false)
            _messages.tryEmit(
                UiText.Resource(
                    if (restored) {
                        Res.string.settings_backup_restored
                    } else {
                        Res.string.settings_backup_invalid
                    }
                )
            )
        }
    }

    fun dismissImportSettingsBackup() {
        pendingBackupJson = null
        _backupImportPreview.value = null
    }

    /** Item 20: reset remembered search/Recent/per-place view state. */
    fun resetRememberedState() {
        update {
            it.copy(searchMemory = "", recentDismissedIds = "", folderViewMemory = "")
        }
        _messages.tryEmit(UiText.Plain("Remembered places and search cleared"))
    }

    fun shareDebugLog() {
        viewModelScope.launch {
            val log = withContext(Dispatchers.IO) { debugLogRecorder.export() }
            if (log == null) {
                _messages.tryEmit(UiText.Resource(Res.string.settings_debug_log_empty))
            } else {
                _shareRequests.tryEmit(
                    ShareRequest(
                        listOf(log.absolutePath), "text/plain",
                        onResult = { result ->
                            // Visible confirmation (2.1.9): Share
                            // log used to copy silently, so it
                            // looked dead even when it worked.
                            _messages.tryEmit(
                                UiText.Plain(
                                    if (result is
                                        com.drdisagree.teledrive
                                            .presentation.platform
                                            .FileShareResult.Copied
                                    ) {
                                        "Log copied — paste it where " +
                                            "you want to send it"
                                    } else {
                                        "Couldn't copy the log"
                                    }
                                )
                            )
                        }
                    )
                )
            }
        }
    }

    fun resync() {
        viewModelScope.launch {
            when (val result = syncRepository.fullResync()) {
                is AppResult.Success -> _messages.tryEmit(
                    if (result.value.lockedFiles > 0) {
                        UiText.PluralResource(Res.plurals.rebuild_locked_files, result.value.lockedFiles,
                            result.value.lockedFiles
                        )
                    } else {
                        UiText.Resource(Res.string.message_rebuild_done,
                            result.value.inserted,
                            result.value.updated,
                            result.value.detachedFromRemote
                        )
                    }
                )

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            when (val result = telegramAuthRepository.logout()) {
                is AppResult.Success -> {
                    withContext(NonCancellable) {
                        localDataWiper.wipe()
                        settingsRepository.clearTelegramCredentials()
                        settingsRepository.update {
                            it.copy(
                                onboardingComplete = false,
                                storageChatId = null,
                                backupFolders = emptySet()
                            )
                        }
                    }
                    onLoggedOut()
                }

                is AppResult.Failure -> _messages.tryEmit(result.error.toUiText())
            }
        }
    }
}

private const val SETTINGS_BACKUP_FILE = "settings-backup.json"
