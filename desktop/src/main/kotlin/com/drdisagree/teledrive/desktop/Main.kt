package com.drdisagree.teledrive.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.disk.DiskCache
import coil3.key.Keyer
import coil3.memory.MemoryCache
import coil3.request.Options
import coil3.request.crossfade
import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.files.PendingShare
import com.drdisagree.teledrive.core.media.ThumbnailFetcherFactory
import com.drdisagree.teledrive.core.media.ThumbnailModel
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.core.media.thumbnailCacheKey
import com.drdisagree.teledrive.core.publish.PublishRunState
import com.drdisagree.teledrive.core.publish.PublishScheduler
import com.drdisagree.teledrive.core.transfer.TransferScheduler
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.database.WalPolicy
import com.drdisagree.teledrive.data.local.database.walCheckpoint
import com.drdisagree.teledrive.desktop.di.desktopModule
import com.drdisagree.teledrive.desktop.startup.DeferredStartupAction
import com.drdisagree.teledrive.desktop.startup.readJournalMode
import com.drdisagree.teledrive.desktop.resources.Res
import com.drdisagree.teledrive.desktop.resources.Res as DesktopRes
import com.drdisagree.teledrive.desktop.resources.app_icon
import com.drdisagree.teledrive.desktop.viewer.FrameBudgetMonitor
import com.drdisagree.teledrive.desktop.viewer.FrameBudgetRecorder
import com.drdisagree.teledrive.desktop.viewer.ViewerResourceCaps
import com.drdisagree.teledrive.desktop.directlook.DirectLookHost
import com.drdisagree.teledrive.desktop.directlook.DirectLookHostState
import com.drdisagree.teledrive.desktop.documents.HtmlControllerHostSurface
import com.drdisagree.teledrive.desktop.documents.LocalSwingInteropHost
import com.drdisagree.teledrive.desktop.media.ThumbnailQueueWorker
import com.drdisagree.teledrive.desktop.media.player.IslandHost
import com.drdisagree.teledrive.desktop.media.player.MiniAudioPlayer
import com.drdisagree.teledrive.desktop.media.player.VlcPlayback
import com.drdisagree.teledrive.desktop.media.player.MiniVideoPlayer
import com.drdisagree.teledrive.desktop.media.player.miniVideoVisible
import com.drdisagree.teledrive.desktop.ui.FullscreenController
import com.drdisagree.teledrive.desktop.ui.FullscreenExecutor
import com.drdisagree.teledrive.desktop.ui.FullscreenRestore
import com.drdisagree.teledrive.desktop.ui.FullscreenSource
import com.drdisagree.teledrive.desktop.ui.FullscreenStateHolder
import com.drdisagree.teledrive.desktop.ui.LocalFullscreenController
import com.drdisagree.teledrive.presentation.preview.LocalDirectLookOpener
import com.drdisagree.teledrive.desktop.ui.ProvideDesktopPlatformActions
import com.drdisagree.teledrive.desktop.window.WindowsCaptureBlocker
import com.drdisagree.teledrive.desktop.window.WindowsTitleBar
import com.drdisagree.teledrive.desktop.window.WindowsBorderlessFullscreenController
import com.drdisagree.teledrive.desktop.window.WindowKeyShortcut
import com.drdisagree.teledrive.domain.model.AppTheme
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.core.logging.DebugLogController
import com.drdisagree.teledrive.data.repository.FolderOwnershipRepair
import com.drdisagree.teledrive.domain.repository.CacheRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.SyncRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.desktop.media.player.BackgroundPlayback
import com.drdisagree.teledrive.desktop.media.player.BackgroundVideoReturn
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection
import com.drdisagree.teledrive.presentation.preview.DirectLookRequest
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.presentation.TeleDriveApp
import com.drdisagree.teledrive.presentation.platform.LocalMiniPlayerActive
import com.drdisagree.teledrive.presentation.platform.LocalWindowFullscreen
import com.drdisagree.teledrive.presentation.theme.TeleDriveTheme
import com.drdisagree.teledrive.presentation.theme.systemDarkTheme
import com.drdisagree.teledrive.domain.model.ThemeResolution
import com.drdisagree.teledrive.resources.app_name
import java.awt.Dimension
import java.awt.EventQueue
import java.awt.Frame
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath
import org.jetbrains.compose.resources.painterResource
import org.koin.core.context.startKoin
import org.koin.java.KoinJavaComponent.getKoin

fun main() {
    // NOTE: never set compose.swing.render.on.graphics here. 2.1.0
    // did, to make the video overlay composite; it forced the WHOLE
    // app into software offscreen rendering (46.7% CPU / 1.5 GB in
    // his field test). The overlay is gone; the restored player
    // keeps controls in solid decks in this window, hardware
    // rendered like everything else.
    SafeLog.verbose = true
    startKoin {
        modules(desktopModule)
    }
    val storagePaths = getKoin().get<AppStoragePaths>()
    val singleInstance = SingleInstanceLock(storagePaths.filesDir)
    if (!singleInstance.acquire()) {
        // Already running: bring that window to the front instead of
        // showing a dialog from a second process.
        singleInstance.requestFocusOfRunningInstance()
        exitProcess(0)
    }
    val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // WAL policy (2026-12-24): the app never checkpointed or closed
    // the DB, so the -wal high-water mark survived every restart.
    // One policy: idle PASSIVE tick (TRUNCATE only idle >32 MB and
    // no sync/transfer/publish writer active — a TRUNCATE queued on
    // the writer connection mid-sync stalls the sync's next page),
    // post-bulk TRUNCATE in SyncRepositoryImpl, and shutdown =
    // stop+await writers -> bounded TRUNCATE -> close -> exit.
    val walFile = File(storagePaths.filesDir, "teledrive.db-wal")
    // Gates only the idle tick. Shutdown closes unconditionally:
    // gating it on this flag leaked the close whenever the startup
    // journal-mode read failed or had not run yet while UI
    // collectors had already opened the DB (guardian HOLD).
    val dbOpened = AtomicBoolean(false)
    val shuttingDown = AtomicBoolean(false)
    suspend fun writersActive(): Boolean =
        getKoin().get<SyncRepository>().writersActive.first() ||
            getKoin().get<TransferScheduler>().draining.value ||
            getKoin().get<PublishScheduler>().runState.value.let {
                it is PublishRunState.Running || it is PublishRunState.WaitingRetry
            }
    fun shutdownDatabase() {
        if (!shuttingDown.compareAndSet(false, true)) return
        backgroundScope.cancel()
        val db = getKoin().get<TeleDriveDatabase>()
        runBlocking {
            // Stop and await the real writers first (sync runs in
            // viewModelScopes, transfers/publish in their own
            // scopes — cancelling backgroundScope alone stopped
            // none of them). Each wait is bounded; on timeout the
            // checkpoint/close still runs and SQLite recovery on
            // next open covers any torn-down transaction.
            val syncStopped = runCatching {
                getKoin().get<SyncRepository>().stopWritersAndAwait(3_000)
            }.getOrDefault(false)
            val transferStopped = runCatching {
                getKoin().get<TransferScheduler>().stopAndAwait(3_000)
            }.getOrDefault(false)
            val publish = getKoin().get<PublishScheduler>()
            runCatching { publish.cancel() }
            val publishStopped = withTimeoutOrNull(2_000) {
                publish.runState.first {
                    it !is PublishRunState.Running &&
                        it !is PublishRunState.WaitingRetry
                }
            } != null
            SafeLog.d("WalPolicy", "shutdown writers sync=$syncStopped " +
                "transfer=$transferStopped publish=$publishStopped")
            withTimeoutOrNull(4_000) {
                runCatching { db.walCheckpoint(WalPolicy.Event.SHUTDOWN) }
                    .onFailure { SafeLog.w("WalPolicy", "shutdown checkpoint failed", it) }
            }
        }
        runCatching { db.close() }
            .onFailure { SafeLog.w("WalPolicy", "db close failed", it) }
        SafeLog.d("WalPolicy", "shutdown walBytes=" +
            if (walFile.exists()) walFile.length() else -1L)
    }
    // OS shutdown / SIGTERM backstop; the window-close path below is
    // the normal route and the guard makes the second call a no-op.
    Runtime.getRuntime().addShutdownHook(Thread { shutdownDatabase() })
    backgroundScope.launch {
        while (true) {
            delay(30_000)
            if (!dbOpened.get() || shuttingDown.get()) continue
            val walBytes = if (walFile.exists()) walFile.length() else 0L
            if (walBytes <= 0L) continue
            runCatching {
                getKoin().get<TeleDriveDatabase>()
                    .walCheckpoint(
                        WalPolicy.Event.IDLE, walBytes,
                        writersActive = writersActive()
                    )
            }.onSuccess { result ->
                if (result != null &&
                    result.checkpoint == WalPolicy.Checkpoint.TRUNCATE
                ) {
                    SafeLog.d("WalPolicy", "idle truncate walBytes=$walBytes " +
                        "busy=${result.busy}")
                }
            }.onFailure { SafeLog.w("WalPolicy", "idle checkpoint failed", it) }
        }
    }
    getKoin().get<DebugLogController>().start(backgroundScope, alwaysVerbose = true)
    // Ported from the modified line (Phase 1 item 8): log the live journal
    // mode once at startup. The read opens the database if nothing else has
    // yet, so it doubles as the "DB open done" point.
    backgroundScope.launch {
        runCatching {
            val mode = getKoin().get<TeleDriveDatabase>().readJournalMode()
            dbOpened.set(true)
            SafeLog.d("Startup", "journal_mode=$mode")
        }.onFailure {
            // Idle tick stays off; shutdown still closes (above).
            SafeLog.w("Startup", "journal_mode read failed", it)
        }
    }
    // Ported from the modified line (Phase 1 item 8): the repository startup
    // block (transfer recovery, orphan sweeps, trash repair) no longer runs
    // during process/window bring-up, where it competed with the window and
    // TDLib start. It is triggered once, after the first frame is on screen
    // (see the effect inside the Window below).
    val startupAction = DeferredStartupAction(backgroundScope) {
        // pc2116 storage: age-gated sweep of loose cache-root temps.
        runCatching {
            val paths = getKoin().get<AppStoragePaths>()
            val now = System.currentTimeMillis()
            paths.cacheDir.listFiles()
                ?.filter {
                    com.drdisagree.teledrive.data.repository
                        .isStartupSweepTemp(it, now)
                }
                ?.forEach { it.delete() }
        }
        runCatching { getKoin().get<TransferRepository>().recoverOrphanedTransfers() }
        runCatching { getKoin().get<FileRepository>().sweepImportOrphans() }
        runCatching { getKoin().get<FolderOwnershipRepair>().refileStrayFiles() }
        runCatching { getKoin().get<PublishScheduler>().kick() }
        runCatching { getKoin().get<TrashRepository>().repairTrashTree() }
        // Phase 2 caps discipline (see ViewerResourceCaps): the shared
        // stores' user-set size limit was only ever enforced by Android's
        // cleanup worker — nothing on desktop called enforceLimit. This
        // deferred startup pass is the desktop enforcement point.
        runCatching {
            val prefs = getKoin().get<SettingsRepository>().preferences.first()
            getKoin().get<CacheRepository>()
                .enforceLimit(prefs.maxCacheSizeMb.toLong() * 1024 * 1024)
        }
        // pc2116 storage: enforce again when the transfer queue
        // drains (async; uploads never blocked by enforcement).
        runCatching {
            getKoin().get<com.drdisagree.teledrive.core.transfer.TransferQueueDrainer>()
                .onQueueDrained = {
                    backgroundScope.launch {
                        runCatching {
                            val prefs = getKoin().get<SettingsRepository>()
                                .preferences.first()
                            getKoin().get<CacheRepository>().enforceLimit(
                                prefs.maxCacheSizeMb.toLong() * 1024 * 1024
                            )
                        }
                    }
                }
        }
        // The thumbnail queue's worker (audit item 255): Generate in
        // the Thumbnail manager enqueues durable jobs; this drains
        // them in the background, honouring pause/resume.
        runCatching { getKoin().get<ThumbnailQueueWorker>().start(backgroundScope) }
        // Video engine prewarm (2.1.7): libVLC factory creation is
        // slow native work; doing it here, after the first frame,
        // means the first video open never pays it on a black
        // Preparing screen. Background thread, cached after.
        runCatching { VlcPlayback.prewarm() }
    }
    application {
        val windowState = rememberWindowState(width = 1200.dp, height = 800.dp)
        // The one fullscreen state holder (2.1.5 audit), remembered
        // outside the window: button, F11, Esc and F all drive it,
        // the button label reads it, and every transition is
        // logged with source and generation. Windows uses the
        // restored old player's borderless fullscreen (exact
        // style/placement/geometry snapshot, maximised included);
        // other platforms use FullscreenRestore exact-restore
        // bookkeeping in the executor below.
        val fullscreenHolder = remember {
            FullscreenStateHolder(
                log = { message -> SafeLog.d("DesktopWindow", message) }
            )
        }
        val fullscreenController = remember(fullscreenHolder) {
            FullscreenController(fullscreenHolder)
        }
        val settingsRepository = remember { getKoin().get<SettingsRepository>() }
        val prefs by remember { settingsRepository.preferences }
            .collectAsState(initial = UserPreferences())
        // One window, created once, always decorated and opaque:
        // Mica/Acrylic were removed in 2.1.5 (his Arke-fast-or-
        // remove rule). The native frame gives Arke's own move,
        // resize, snap, half-screen and maximise/restore, because
        // it is the same OS machinery. A saved material migrates
        // to NONE on load (SettingsRepositoryImpl).
        Window(
            onCloseRequest = {
                // Stop+await sync/transfer/publish writers, bounded
                // TRUNCATE + close, then exit. Never delete -wal.
                shutdownDatabase()
                exitApplication()
            },
            // Desktop window identity is "Pranto Drive v2" (Phase 1 item 9's
            // separate-install rule). The shared app_name stays "TeleDrive":
            // it is also Android's label, so the v2 name is a desktop-layer
            // constant here, never the shared resource.
            title = APP_TITLE,
            icon = painterResource(Res.drawable.app_icon),
            state = windowState
        ) {
            window.minimumSize = Dimension(MIN_WINDOW_WIDTH, MIN_WINDOW_HEIGHT)
            // Fullscreen, the old PC player's way (restored 2.1.1):
            // on Windows a borderless NORMAL top-level window sized
            // to the monitor — never WindowPlacement.Fullscreen,
            // which Skiko maps to exclusive fullscreen and traps
            // task switching (2.1.0: F11 would not exit, the whole
            // desktop felt stuck). Exact style/placement/geometry
            // snapshot restores on exit. F11 and Escape route at
            // the AWT level, before the Compose focus chain, so
            // they work whichever child holds focus.
            val borderlessFullscreen = remember(window) {
                if (com.sun.jna.Platform.isWindows()) {
                    WindowsBorderlessFullscreenController(window, windowState)
                } else {
                    null
                }
            }
            // Non-Windows fallback exact restore (viewers slice):
            // entering twice never overwrites the saved rectangle
            // with the fullscreen one; a maximised window returns
            // maximised. Windows never reaches this — the borderless
            // controller snapshots native placement itself.
            val fullscreenRestore = remember {
                FullscreenRestore<Triple<WindowPlacement, DpSize, WindowPosition>>()
            }
            // The executor applies the holder's decision to this
            // window and reports the window's truth back. It never
            // decides direction itself.
            val fullscreenExecutor = remember(window, borderlessFullscreen) {
                object : FullscreenExecutor {
                    override val isFullscreen: Boolean
                        get() = borderlessFullscreen?.isFullscreen
                            ?: (windowState.placement ==
                                WindowPlacement.Fullscreen)

                    override fun enter() = applyOnEdt {
                        if (borderlessFullscreen != null) {
                            borderlessFullscreen.setFullscreen(true)
                        } else if (
                            fullscreenRestore.enter(
                                Triple(
                                    windowState.placement,
                                    windowState.size,
                                    windowState.position
                                )
                            )
                        ) {
                            windowState.placement =
                                WindowPlacement.Fullscreen
                        }
                        reactivate()
                    }

                    override fun exit() = applyOnEdt {
                        if (borderlessFullscreen != null) {
                            borderlessFullscreen.setFullscreen(false)
                        } else {
                            val saved = fullscreenRestore.exit()
                            if (saved != null) {
                                val (placement, size, position) = saved
                                // Size/position first, placement
                                // last, so a maximised restore is
                                // not undone by a late size write.
                                windowState.size = size
                                windowState.position = position
                                windowState.placement = placement
                            } else {
                                // Entered outside this toggle (OS
                                // gesture): fall back to floating
                                // rather than trapping fullscreen.
                                windowState.placement =
                                    WindowPlacement.Floating
                            }
                        }
                        reactivate()
                    }

                    private fun applyOnEdt(action: () -> Unit) {
                        if (EventQueue.isDispatchThread()) {
                            action()
                        } else {
                            var failure: Throwable? = null
                            EventQueue.invokeAndWait {
                                runCatching { action() }
                                    .onFailure { failure = it }
                            }
                            failure?.let { throw it }
                        }
                    }

                    // After every transition the window takes focus
                    // back explicitly, identically for button, F11,
                    // Esc and F entry (the image toolbar's immediate
                    // post-toggle refocus raced the native
                    // transition and F11 then never arrived).
                    // Activation is verified and logged: a failed
                    // activation is the smoking gun, never silent.
                    private fun reactivate() {
                        window.toFront()
                        window.requestFocus()
                        EventQueue.invokeLater {
                            SafeLog.d(
                                "DesktopWindow",
                                "fullscreen activation check " +
                                    "active=${window.isActive} " +
                                    "focused=${window.isFocused} " +
                                    "placement=${windowState.placement}"
                            )
                        }
                    }
                }
            }
            DisposableEffect(window, fullscreenExecutor) {
                fullscreenHolder.attach(window, fullscreenExecutor)
                val keyShortcut = WindowKeyShortcut(
                    window = window,
                    onToggleFullscreen = {
                        fullscreenController.toggle(FullscreenSource.F11)
                    },
                    onEscape = {
                        // Snackbar Esc first (G2), never while
                        // typing: Esc then belongs to the field
                        // (find close / clear), not the toast.
                        if (!com.drdisagree.teledrive.desktop.ui.ViewerTextInputFocus.isTextInputFocused &&
                            com.drdisagree.teledrive.presentation.components.SnackbarEscRegistry.dismissActive()
                        ) {
                            true
                        } else {
                            fullscreenController.handleEscape()
                        }
                    },
                    isFullscreen = { fullscreenHolder.isFullscreen }
                )
                keyShortcut.install()
                onDispose {
                    keyShortcut.dispose()
                    fullscreenHolder.detach(window)
                }
            }
            // Transfer-finished notification click (2.1.24):
            // surface the window and open Transfers.
            DisposableEffect(window) {
                val notifications = getKoin().get<
                    com.drdisagree.teledrive.desktop.notifications
                        .DesktopNotifications>()
                val handler: () -> Unit = {
                    EventQueue.invokeLater {
                        if (window.extendedState and
                            Frame.ICONIFIED != 0
                        ) {
                            window.extendedState =
                                window.extendedState and
                                    Frame.ICONIFIED.inv()
                        }
                        window.isVisible = true
                        window.toFront()
                        window.requestFocus()
                        com.drdisagree.teledrive.presentation
                            .transfers.IslandTransfersReturn
                            .handler.value?.invoke()
                    }
                }
                notifications.onNotificationClick = handler
                onDispose {
                    if (notifications.onNotificationClick ===
                        handler
                    ) {
                        notifications.onNotificationClick = null
                    }
                }
            }
            // A second launch stamps a focus request; surface this window.
            DisposableEffect(window) {
                val stopWatching = singleInstance.watchFocusRequests {
                    EventQueue.invokeLater {
                        if (window.extendedState and Frame.ICONIFIED != 0) {
                            window.extendedState = window.extendedState and
                                Frame.ICONIFIED.inv()
                        }
                        window.isVisible = true
                        // Brief always-on-top beats Windows' foreground
                        // lock when another app currently has focus.
                        window.isAlwaysOnTop = true
                        window.toFront()
                        window.requestFocus()
                        window.isAlwaysOnTop = false
                    }
                }
                onDispose { stopWatching() }
            }
            setSingletonImageLoaderFactory { context ->
                ImageLoader.Builder(context)
                    .components {
                        // SVG joins the decoder set (spec Part 5 format
                        // breadth); formats with no decoder (camera RAW,
                        // AVIF, JXL) honestly land in the viewer's
                        // cannot-display state instead of a fake preview.
                        add(coil3.svg.SvgDecoder.Factory())
                        add(ThumbnailFetcherFactory(getKoin().get<ThumbnailStore>()))
                        add(Keyer<ThumbnailModel> { data, _: Options ->
                            thumbnailCacheKey(data.fileId)
                        })
                    }
                    // Phase 2 caps discipline (see ViewerResourceCaps): the
                    // loader previously ran on Coil's defaults — an unbounded-
                    // feeling 25%-of-heap memory cache and a percentage-of-disk
                    // cache nobody had chosen. Both are now explicit caps.
                    .memoryCache {
                        MemoryCache.Builder()
                            .maxSizeBytes(ViewerResourceCaps.COIL_MEMORY_CACHE_BYTES)
                            .build()
                    }
                    .diskCache {
                        DiskCache.Builder()
                            .directory(
                                File(storagePaths.cacheDir, "coil-images").toOkioPath()
                            )
                            .maxSizeBytes(ViewerResourceCaps.COIL_DISK_CACHE_BYTES)
                            .build()
                    }
                    // No crossfade: old art ghosting through the
                    // new song/image was a named 2.1.5 fault.
                    .crossfade(false)
                    .build()
            }
            val theme = prefs.theme
            val systemDark = systemDarkTheme()
            val darkTitleBar = when (theme) {
                AppTheme.LIGHT -> false
                AppTheme.DARK, AppTheme.DARK_GRAY -> true
                AppTheme.SYSTEM -> systemDark
            }
            LaunchedEffect(darkTitleBar) { WindowsTitleBar.setDark(window, darkTitleBar) }
            // The caption itself in theme colours, not the Windows
            // accent (orange bar, 2.1.5). Values mirror Color.kt.
            val (captionArgb, captionTextArgb) = when (theme) {
                AppTheme.LIGHT -> 0xFFF9F9FFL to 0xFF1A1B20L
                AppTheme.DARK -> 0xFF111318L to 0xFFE2E2E9L
                AppTheme.DARK_GRAY -> 0xFF1B1B1BL to 0xFFE8E8E8L
                AppTheme.SYSTEM -> if (systemDark) {
                    0xFF111318L to 0xFFE2E2E9L
                } else {
                    0xFFF9F9FFL to 0xFF1A1B20L
                }
            }
            LaunchedEffect(captionArgb, captionTextArgb) {
                WindowsTitleBar.setCaptionColors(
                    window, captionArgb, captionTextArgb
                )
            }
            // Block screenshots (parity item 49): WDA_EXCLUDEFROMCAPTURE
            // on Windows; app lock implies it, matching the settings row.
            val blockCapture = prefs.blockScreenCapture || prefs.appLockEnabled
            LaunchedEffect(blockCapture) {
                WindowsCaptureBlocker.setBlocked(window, blockCapture)
            }
            LaunchedEffect(Unit) {
                withFrameNanos { }
                startupAction.trigger()
            }
            val frameBudgetMonitor = remember { getKoin().get<FrameBudgetMonitor>() }
            FrameBudgetRecorder(frameBudgetMonitor)
            // DirectLook (spec Part 4): the desktop shell provides the
            // opener the Files list claims Space through, and renders
            // the overlay above the whole app — the list underneath is
            // never navigated away from.
            val directLookHost = remember { DirectLookHostState() }
            // One viewer-open signal for the whole window
            // (guardian HOLD 2026-12-24): TeleDriveApp's widget
            // gate reads it and DirectLookHost below raises it,
            // so widgets never show inside a Space preview or
            // the back-to-video expand.
            val viewerOpenState = remember {
                com.drdisagree.teledrive.presentation.platform
                    .ViewerOpenState()
            }
            // Background-video return door (2.1.12): the mini
            // bar's expand/title reopens a preview for the
            // parked video, and the player inside adopts the
            // parked native player (same stream/position, no
            // reload — see PlayerSession.adoptParked). The
            // full-preview nav route lives inside TeleDriveApp's
            // NavHost, unreachable from Main, so the return
            // opens the DirectLook preview surface Main owns.
            // onOpenFull is null (no nav target from here), so
            // the overlay hides its open-full button and ignores
            // Enter instead of showing a dead control. The
            // parked state carries no list sequence/sort, so
            // W/E walks the file's folder by name. Registered
            // for the window's life and
            // cleared on dispose so the bar never shows a dead
            // expand button.
            DisposableEffect(directLookHost) {
                val handler = BackgroundVideoReturn { mediaId ->
                    backgroundScope.launch {
                        val file = runCatching {
                            getKoin().get<FileRepository>()
                                .getFile(mediaId)
                        }.getOrNull() ?: return@launch
                        EventQueue.invokeLater {
                            directLookHost.open(
                                DirectLookRequest(
                                    file = file,
                                    folderId = file.folderId,
                                    sortField = FileSortField.NAME,
                                    sortDirection =
                                        SortDirection.ASCENDING,
                                    onOpenFull = null,
                                    onClosed = {}
                                )
                            )
                        }
                    }
                }
                BackgroundPlayback.returnHandler.value = handler
                onDispose {
                    if (BackgroundPlayback.returnHandler.value ===
                        handler
                    ) {
                        BackgroundPlayback.returnHandler.value = null
                    }
                }
            }
            // Interface scale (Part 11.2): 80–150% on top of the OS
            // scale, applied to every window and control through the
            // density the whole tree measures with.
            val baseDensity = LocalDensity.current
            val scaledDensity = remember(baseDensity, prefs.interfaceScalePercent) {
                val factor = prefs.interfaceScalePercent.coerceIn(80, 150) / 100f
                Density(
                    density = baseDensity.density * factor,
                    fontScale = baseDensity.fontScale * factor
                )
            }
            // Widget gate facts (2.1.5): the transfer widget never
            // sits over a mini player or in fullscreen.
            val audioService = remember { AudioPlaybackService.instance }
            val audioSession by audioService.session.collectAsState()
            val fullPlayerSurfaces by audioService.fullPlayerSurfaces
                .collectAsState()
            val backgroundVideo by BackgroundPlayback.state.collectAsState()
            // 2.1.19: no mini video bar while the full viewer
            // claims a file (switch target resolving, re-expand).
            val viewerClaim by BackgroundPlayback.viewerClaim.collectAsState()
            val miniVideoShown = miniVideoVisible(
                hasParkedVideo = backgroundVideo != null,
                claimFileId = viewerClaim
            )
            val miniPlayerActive =
                (audioSession.hasSession && fullPlayerSurfaces == 0) ||
                    miniVideoShown
            CompositionLocalProvider(
                LocalFullscreenController provides fullscreenController,
                LocalWindowFullscreen provides fullscreenHolder.isFullscreen,
                LocalMiniPlayerActive provides miniPlayerActive,
                LocalDirectLookOpener provides directLookHost::open,
                LocalDensity provides scaledDensity,
                // This is a real AWT window: SwingPanel interop (the
                // HTML viewer's WebView2 surface) can host here. Hosts
                // that do not declare this get HtmlViewer's named
                // fallback instead of an interop crash.
                LocalSwingInteropHost provides true
            ) {
              // The platform-actions provider wraps the WHOLE shell,
              // DirectLookHost included (2026-12-24): the host used to
              // sit as a sibling outside it, so the pane's unconditional
              // LocalUrlOpener/LocalFileSharer reads threw
              // "UrlOpener is not provided" on every back-to-video
              // expand (and every Space preview) before the player
              // could compose, leaving the grey scrim stuck over the
              // list. The pane embeds the same viewers as the full
              // preview and needs the full provider set.
              ProvideDesktopPlatformActions {
              Box(modifier = Modifier.fillMaxSize()) {
                // The island mini players take real layout
                // space at the top instead of floating over
                // the app: they never cover list rows or
                // header controls. They render inside the app
                // theme — outside it they wore the default
                // Material purple instead of his accent.
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Dynamic island (2.1.24): mini players live
                    // top-centre in real layout space — content
                    // pads down by the island height, so it
                    // never overlaps header controls or rows.
                    TeleDriveTheme(
                        resolvedTheme = ThemeResolution.resolve(
                            theme = prefs.theme,
                            darkStyle = prefs.darkStyle,
                            systemDark = systemDark
                        ),
                        dynamicColor = prefs.dynamicColor,
                        accentColorArgb = prefs.accentColorArgb,
                        followSystemAccent = prefs.followSystemAccent,
                        accentLevel = prefs.accentLevel
                    ) {
                        IslandHost(mediaActive = miniPlayerActive) {
                            if (miniVideoShown) MiniVideoPlayer()
                            MiniAudioPlayer()
                        }
                    }
                    Box(
                        modifier = Modifier.weight(1f)
                            .fillMaxSize()
                    ) {
                        TeleDriveApp(
                            pendingShare = getKoin().get<PendingShare>(),
                            notificationDestination = null,
                            onDestinationHandled = {},
                            hoistedViewerOpenState = viewerOpenState
                        )
                    }
                }
                DirectLookHost(directLookHost, viewerOpenState)
                // The one HTML controller host: permanently attached
                // in this window, follows the viewer's rect, hides
                // by visibility only (2.1.16 HTML contract).
                HtmlControllerHostSurface()
              }
              }
            }
        }
    }
}

/** The v2 desktop app's display name (packaging uses the same name; see desktop build config). */
private const val APP_TITLE = "Pranto Drive v2"

private const val MIN_WINDOW_WIDTH = 480
private const val MIN_WINDOW_HEIGHT = 600
