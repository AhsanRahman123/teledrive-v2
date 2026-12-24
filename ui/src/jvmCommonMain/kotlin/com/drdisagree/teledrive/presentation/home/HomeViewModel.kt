package com.drdisagree.teledrive.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.drdisagree.teledrive.core.common.AppResult
import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.common.coalescedQuery
import com.drdisagree.teledrive.core.network.NetworkMonitor
import com.drdisagree.teledrive.core.network.NetworkStatus
import com.drdisagree.teledrive.core.permissions.PermissionChecker
import com.drdisagree.teledrive.core.power.PowerMonitor
import com.drdisagree.teledrive.core.publish.PublishScheduler
import com.drdisagree.teledrive.core.security.AppLockManager
import com.drdisagree.teledrive.core.transfer.BackupGate
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.FolderDao
import com.drdisagree.teledrive.data.repository.ActiveChannel
import com.drdisagree.teledrive.domain.model.BackupTrigger
import com.drdisagree.teledrive.domain.model.DriveChannel
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FavouritePresentation
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.BackupRepository
import com.drdisagree.teledrive.domain.repository.ChannelRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.SyncRepository
import com.drdisagree.teledrive.domain.repository.TelegramAuthRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.common.UiText
import com.drdisagree.teledrive.presentation.common.toUiText
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.home_backing_up_new_files
import com.drdisagree.teledrive.resources.home_nothing_new_to_back_up
import com.drdisagree.teledrive.resources.home_queued_files
import com.drdisagree.teledrive.resources.home_switched_drive
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val fileRepository: FileRepository,
    private val transferRepository: TransferRepository,
    private val backupRepository: BackupRepository,
    private val syncRepository: SyncRepository,
    private val telegramAuthRepository: TelegramAuthRepository,
    private val networkMonitor: NetworkMonitor,
    private val permissionChecker: PermissionChecker,
    private val appLockManager: AppLockManager,
    private val settingsRepository: SettingsRepository,
    private val fileDao: FileDao,
    private val activeChannel: ActiveChannel,
    private val channelRepository: ChannelRepository,
    private val powerMonitor: PowerMonitor,
    private val folderDao: FolderDao,
    private val publishScheduler: PublishScheduler,
    private val dropImporter: com.drdisagree.teledrive.presentation.files.DropImporter
) : ViewModel() {

    private val missingPermissions = MutableStateFlow(permissionChecker.missingCritical())
    private val _scanning = MutableStateFlow(false)
    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)

    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()
    val messages: SharedFlow<UiText> = _messages.asSharedFlow()

    private val activeDrive: Flow<DriveChannel?> = activeChannel.observe()
        .flatMapLatest { chatId ->
            channelRepository.observeChannels().map { channels ->
                channels.firstOrNull { it.chatId == chatId }
            }
        }

    val driveCount: StateFlow<Int> = channelRepository.observeChannels()
        .map { it.size }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 1)

    fun cycleDrive(direction: Int) {
        viewModelScope.launch {
            val channels = channelRepository.observeChannels().first()
            if (channels.size < 2) return@launch
            val index = channels.indexOfFirst { it.isActive }
            if (index < 0) return@launch
            val target = channels[(index + direction).mod(channels.size)]
            if (channelRepository.switchTo(target.chatId) is AppResult.Success) {
                _messages.tryEmit(
                    UiText.Resource(Res.string.home_switched_drive, target.displayName)
                )
            }
        }
    }

    // WAL fix: coalescing upstream of SQL. The old throttleLatest sat
    // downstream of the Room flow, so the aggregate re-ran on every
    // sync write and readers re-pinned the WAL (28-74 MB peak).
    private val counts: Flow<HomeCounts> = activeChannel.observe().flatMapLatest { chatId ->
        coalescedQuery(
            invalidation = fileDao.observeDecorationInvalidation(),
            quietMs = COUNTS_THROTTLE_MS
        ) { fileDao.homeAggregatesOnce(chatId) }
            .distinctUntilChanged()
            .map { aggregates ->
                HomeCounts(
                    total = aggregates.total,
                    remoteBytes = aggregates.remoteBytes,
                    backedUp = aggregates.backedUp,
                    pending = aggregates.queued,
                    failed = aggregates.failed,
                    localOnly = aggregates.localOnly,
                    offlineBytes = aggregates.offlineBytes
                )
            }
    }

    /**
     * Favourite folders in the user's own presentation order, with their
     * display aliases (spec Part 10.2): the catalogue order is only the
     * starting point; the saved order and aliases are local presentation.
     */
    private val presentedFavorites: Flow<Pair<List<DriveFolder>, Map<String, String>>> =
        combine(
            fileRepository.observeFavoriteFolders(),
            settingsRepository.preferences
                .map { it.favoritePresentation }
                .distinctUntilChanged()
        ) { folders, encoded ->
            FavouritePresentation.ordered(encoded, folders) to
                    FavouritePresentation.decode(encoded).aliases
        }

    /**
     * Paint first, count live (D16/D38). The old state was one combine
     * of ~13 flows: Home showed a skeleton until the slowest leg
     * (counting a huge index) emitted, ~27 s on his data. Now the
     * initial state is the real Home and every source updates only
     * its own slice as it arrives — counting never gates paint or
     * scroll, and unknown numbers are labelled counting, never zero.
     * First-arrival times are logged per source so a cold start can
     * be read from the log instead of guessed.
     */
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val openedAtMs = System.currentTimeMillis()
    private val firstArrivals = mutableSetOf<String>()

    private fun logFirstArrival(source: String) {
        synchronized(firstArrivals) {
            if (firstArrivals.add(source)) {
                SafeLog.d(
                    TAG,
                    "Home $source arrived in " +
                        "${System.currentTimeMillis() - openedAtMs} ms"
                )
            }
        }
    }

    init {
        viewModelScope.launch {
            counts.collect { totals ->
                logFirstArrival("counts")
                _uiState.update {
                    it.copy(
                        countsKnown = true,
                        totalFiles = totals.total,
                        remoteBytes = totals.remoteBytes,
                        backedUpCount = totals.backedUp,
                        pendingCount = totals.pending,
                        localOnlyCount = totals.localOnly,
                        failedCount = totals.failed,
                        offlineBytes = totals.offlineBytes
                    )
                }
            }
        }
        viewModelScope.launch {
            // Coalesced upstream in the repository (WAL fix); no
            // downstream throttle, it only hid re-queries already run.
            fileRepository.observeStorageByCategory()
                .distinctUntilChanged()
                .collect { slices ->
                    logFirstArrival("storage")
                    _uiState.update {
                        it.copy(storageKnown = true, storage = slices)
                    }
                }
        }
        viewModelScope.launch {
            backupRepository.observeLastBackupAt().collect { lastBackupAt ->
                _uiState.update { it.copy(lastBackupAt = lastBackupAt) }
            }
        }
        viewModelScope.launch {
            combine(
                fileRepository.observeRecent(60),
                settingsRepository.preferences
            ) { recents, prefs ->
                com.drdisagree.teledrive.domain.model.mergeRecent(
                    recents,
                    com.drdisagree.teledrive.domain.model.RecentDismissedCodec
                        .parse(prefs.recentDismissedIds),
                    12
                )
            }.collect { recents ->
                logFirstArrival("recents")
                _uiState.update { it.copy(recentFiles = recents) }
            }
        }
        viewModelScope.launch {
            presentedFavorites.collect { favorites ->
                logFirstArrival("favorites")
                _uiState.update {
                    it.copy(
                        favoriteFolders = favorites.first,
                        favoriteAliases = favorites.second
                    )
                }
            }
        }
        viewModelScope.launch {
            transferRepository.observeActiveCount().collect { active ->
                _uiState.update { it.copy(activeTransferCount = active) }
            }
        }
        viewModelScope.launch {
            combine(
                backupRepository.observeActiveSession(),
                telegramAuthRepository.connectionState,
                networkMonitor.status,
                missingPermissions,
                combine(
                    settingsRepository.preferences,
                    syncRepository.syncing,
                    powerMonitor.charging,
                    ::HomeSettings
                )
            ) { session, connection, network, missing, settings ->
                val (prefs, syncing, charging) = settings
                HomeMisc(
                    syncing,
                    session,
                    connection,
                    network,
                    missing,
                    prefs.autoBackupEnabled,
                    prefs.appLockEnabled,
                    prefs.showArchivedFiles,
                    prefs.showHiddenFiles,
                    prefs.showRecentFiles,
                    BackupGate.hold(prefs, network, charging)
                )
            }.collect { misc ->
                logFirstArrival("status")
                _uiState.update {
                    it.copy(
                        connectionKnown = true,
                        connection = misc.connection,
                        offline = misc.network == NetworkStatus.UNAVAILABLE,
                        activeBackup = misc.session,
                        missingPermissions = misc.missing,
                        autoBackupEnabled = misc.autoBackupEnabled,
                        appLockEnabled = misc.appLockEnabled,
                        rebuilding = misc.syncing,
                        showArchivedSection = misc.showArchivedSection,
                        showHiddenSection = misc.showHiddenSection,
                        showRecentSection = misc.showRecentSection,
                        backupHold = misc.backupHold
                    )
                }
            }
        }
        // The drive slice rides the live-counts channel flow; kept
        // separate so its counting pass can never gate status paint.
        viewModelScope.launch {
            activeDrive.collect { drive ->
                logFirstArrival("drive")
                _uiState.update {
                    it.copy(
                        activeChannel = drive,
                        backupFoldersSelected =
                            drive?.backupFolders?.isNotEmpty() == true
                    )
                }
            }
        }
    }

    /** A folder scan never reaches files added by hand, or canceled or failed on their way up. */
    fun backUpPending() {
        if (_scanning.value) return
        viewModelScope.launch {
            _scanning.value = true
            val message = when (val result = transferRepository.enqueuePendingUploads()) {
                is AppResult.Success -> if (result.value == 0) {
                    UiText.Resource(Res.string.home_nothing_new_to_back_up)
                } else {
                    UiText.PluralResource(
                        Res.plurals.home_queued_files, result.value,
                        result.value
                    )
                }

                is AppResult.Failure -> result.error.toUiText()
            }
            _scanning.value = false
            _messages.tryEmit(message)
        }
    }

    val pendingSync: StateFlow<PendingSync> = combine(
        fileDao.observePendingPublishCount(),
        folderDao.observePendingPublishCount()
    ) { files, folders -> PendingSync(files, folders > 0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PendingSync())

    fun syncNow() = publishScheduler.kick()

    fun cancelSync() = publishScheduler.cancel()

    /**
     * The Home sync card's whole input: the live backlog plus the
     * publish run's state and last finished outcome, so the card can
     * show progress, a rate-limit wait, a sticky failure, or the
     * resting "All synced" instead of vanishing at a zero backlog.
     */
    val syncCardState: StateFlow<SyncCardState> = combine(
        pendingSync,
        publishScheduler.runState,
        publishScheduler.lastOutcome,
        publishScheduler.lastFinishedAtMs
    ) { pending, runState, lastOutcome, lastFinishedAtMs ->
        SyncCardState(pending, runState, lastOutcome, lastFinishedAtMs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncCardState())

    /** Moves a favourite folder to [toIndex] in the user's own order (Part 10.2 drag-reorder). */
    fun moveFavorite(folderId: String, toIndex: Int) {
        val current = uiState.value.favoriteFolders.map { it.id }
        val from = current.indexOf(folderId)
        if (from < 0) return
        val target = toIndex.coerceIn(0, current.lastIndex)
        if (target == from) return
        val reordered = current.toMutableList().apply {
            removeAt(from)
            add(target, folderId)
        }
        viewModelScope.launch {
            settingsRepository.update {
                it.copy(
                    favoritePresentation = FavouritePresentation.withOrder(
                        it.favoritePresentation,
                        reordered
                    )
                )
            }
        }
    }

    /** Renames a favourite without renaming the folder (Part 10.2); blank clears the alias. */
    fun setFavoriteAlias(folderId: String, alias: String?) {
        viewModelScope.launch {
            settingsRepository.update {
                it.copy(
                    favoritePresentation = FavouritePresentation.withAlias(
                        it.favoritePresentation,
                        folderId,
                        alias
                    )
                )
            }
        }
    }

    /** Drag-out removal (Part 10.2); the screen offers Undo, which calls [restoreFavorite]. */
    fun removeFavorite(folderId: String) {
        viewModelScope.launch { fileRepository.setFolderFavorite(folderId, false) }
    }

    fun restoreFavorite(folderId: String) {
        viewModelScope.launch { fileRepository.setFolderFavorite(folderId, true) }
    }

    /** Download the Recent selection made on Home. */
    fun downloadFiles(fileIds: List<String>) {
        viewModelScope.launch {
            fileIds.forEach { transferRepository.enqueueDownload(it) }
        }
    }

    val sections: StateFlow<HomeSections> = settingsRepository.preferences
        .map(HomeSections::of)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeSections.of(UserPreferences()))

    fun claimFirstConnect(): Boolean = firstConnectClaimed.compareAndSet(false, true)

    private val lockedPromptDismissed = MutableStateFlow(false)

    val lockedFilesPrompt: StateFlow<Int> = combine(
        activeChannel.observe(),
        syncRepository.lockedFileCounts,
        lockedPromptDismissed
    ) { chatId, counts, dismissed ->
        if (dismissed || chatId == null) 0 else counts[chatId] ?: 0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun dismissLockedFilesPrompt() {
        lockedPromptDismissed.value = true
    }

    fun scanNow() {
        if (_scanning.value) return
        viewModelScope.launch {
            _scanning.value = true
            val message = when (val result = backupRepository.startBackup(BackupTrigger.MANUAL)) {
                is AppResult.Success ->
                    if (result.value == null) {
                        UiText.Resource(Res.string.home_nothing_new_to_back_up)
                    } else {
                        UiText.Resource(Res.string.home_backing_up_new_files)
                    }

                is AppResult.Failure -> result.error.toUiText()
            }
            _scanning.value = false
            _messages.tryEmit(message)
        }
    }

    fun pauseBackup(sessionId: String) {
        viewModelScope.launch { backupRepository.pauseBackup(sessionId) }
    }

    fun resumeBackup(sessionId: String) {
        viewModelScope.launch { backupRepository.resumeBackup(sessionId) }
    }

    fun cancelBackup(sessionId: String) {
        viewModelScope.launch { backupRepository.cancelBackup(sessionId) }
    }

    /** Drag-and-drop onto Home uploads into the drive root. */
    fun importDropped(uris: List<String>) {
        viewModelScope.launch {
            dropImporter.import(uris)?.let { _messages.tryEmit(it) }
        }
    }

    fun lockNow() = appLockManager.lockNow()

    fun refreshPermissions() {
        missingPermissions.value = permissionChecker.missingCritical()
    }

    private companion object {
        const val TAG = "Home"
        const val COUNTS_THROTTLE_MS = 300L
        val firstConnectClaimed = AtomicBoolean(false)
    }
}
