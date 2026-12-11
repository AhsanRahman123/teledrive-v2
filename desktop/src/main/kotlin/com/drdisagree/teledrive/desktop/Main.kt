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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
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
import com.drdisagree.teledrive.core.publish.PublishScheduler
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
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
import com.drdisagree.teledrive.desktop.documents.LocalSwingInteropHost
import com.drdisagree.teledrive.desktop.media.ThumbnailQueueWorker
import com.drdisagree.teledrive.desktop.media.player.MiniAudioPlayer
import com.drdisagree.teledrive.desktop.media.player.MiniVideoPlayer
import com.drdisagree.teledrive.desktop.ui.FullscreenController
import com.drdisagree.teledrive.desktop.ui.FullscreenRestore
import com.drdisagree.teledrive.desktop.ui.LocalFullscreenController
import com.drdisagree.teledrive.presentation.preview.LocalDirectLookOpener
import com.drdisagree.teledrive.desktop.ui.ProvideDesktopPlatformActions
import com.drdisagree.teledrive.desktop.window.WindowsCaptureBlocker
import com.drdisagree.teledrive.desktop.window.WindowsMaterials
import com.drdisagree.teledrive.desktop.window.WindowsTitleBar
import com.drdisagree.teledrive.domain.model.AppTheme
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.core.logging.DebugLogController
import com.drdisagree.teledrive.data.repository.FolderOwnershipRepair
import com.drdisagree.teledrive.domain.repository.CacheRepository
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.presentation.TeleDriveApp
import com.drdisagree.teledrive.presentation.theme.systemDarkTheme
import com.drdisagree.teledrive.resources.app_name
import java.awt.Dimension
import java.awt.EventQueue
import java.awt.Frame
import java.io.File
import kotlin.system.exitProcess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okio.Path.Companion.toOkioPath
import org.jetbrains.compose.resources.painterResource
import org.koin.core.context.startKoin
import org.koin.java.KoinJavaComponent.getKoin

fun main() {
    // Offscreen ComposePanel rendering (renders into Swing graphics
    // with alpha) is what lets the video overlay's transparent area
    // composite over the native mpv surface instead of covering it
    // with an opaque rectangle on Windows. Read once by Compose, so
    // it is set before any window or panel exists. The overlay also
    // asks for it per-panel and shapes its window to the control
    // zones, so no single mechanism carries the whole fix.
    System.setProperty("compose.swing.render.on.graphics", "true")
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
    getKoin().get<DebugLogController>().start(backgroundScope, alwaysVerbose = true)
    // Ported from the modified line (Phase 1 item 8): log the live journal
    // mode once at startup. The read opens the database if nothing else has
    // yet, so it doubles as the "DB open done" point.
    backgroundScope.launch {
        runCatching {
            val mode = getKoin().get<TeleDriveDatabase>().readJournalMode()
            SafeLog.d("Startup", "journal_mode=$mode")
        }
    }
    // Ported from the modified line (Phase 1 item 8): the repository startup
    // block (transfer recovery, orphan sweeps, trash repair) no longer runs
    // during process/window bring-up, where it competed with the window and
    // TDLib start. It is triggered once, after the first frame is on screen
    // (see the effect inside the Window below).
    val startupAction = DeferredStartupAction(backgroundScope) {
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
        // The thumbnail queue's worker (audit item 255): Generate in
        // the Thumbnail manager enqueues durable jobs; this drains
        // them in the background, honouring pause/resume.
        runCatching { getKoin().get<ThumbnailQueueWorker>().start(backgroundScope) }
    }
    application {
        val windowState = rememberWindowState(width = 1200.dp, height = 800.dp)
        // F11 (and the players' fullscreen buttons) toggle the whole
        // window; leaving fullscreen returns to the placement the
        // window had before — a maximised window stays maximised.
        // Exact-restore bookkeeping is pure and unit-tested
        // (FullscreenRestore): entering twice never overwrites the
        // saved rectangle with the fullscreen one, and F11 / Esc /
        // the viewer button all land in this one toggle.
        val fullscreenRestore = remember {
            FullscreenRestore<Triple<WindowPlacement, DpSize, WindowPosition>>()
        }
        val toggleFullscreen = {
            if (windowState.placement == WindowPlacement.Fullscreen) {
                val saved = fullscreenRestore.exit()
                if (saved != null) {
                    val (placement, size, position) = saved
                    // Size/position first, placement last: restoring
                    // a maximised window must not be undone by a
                    // size write landing after the placement.
                    windowState.size = size
                    windowState.position = position
                    windowState.placement = placement
                } else {
                    // Fullscreen was entered outside this toggle
                    // (OS gesture): fall back to floating rather
                    // than trapping the window fullscreen.
                    windowState.placement = WindowPlacement.Floating
                }
            } else if (
                fullscreenRestore.enter(
                    Triple(
                        windowState.placement,
                        windowState.size,
                        windowState.position
                    )
                )
            ) {
                windowState.placement = WindowPlacement.Fullscreen
            }
        }
        val fullscreenController = remember {
            FullscreenController(
                isFullscreen = { windowState.placement == WindowPlacement.Fullscreen },
                toggle = toggleFullscreen
            )
        }
        Window(
            onCloseRequest = ::exitApplication,
            // Desktop window identity is "Pranto Drive v2" (Phase 1 item 9's
            // separate-install rule). The shared app_name stays "TeleDrive":
            // it is also Android's label, so the v2 name is a desktop-layer
            // constant here, never the shared resource.
            title = APP_TITLE,
            icon = painterResource(Res.drawable.app_icon),
            state = windowState,
            onPreviewKeyEvent = { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.F11) {
                    toggleFullscreen()
                    true
                } else {
                    false
                }
            }
        ) {
            window.minimumSize = Dimension(MIN_WINDOW_WIDTH, MIN_WINDOW_HEIGHT)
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
                    .crossfade(true)
                    .build()
            }
            val settingsRepository = remember { getKoin().get<SettingsRepository>() }
            val prefs by remember { settingsRepository.preferences }
                .collectAsState(initial = UserPreferences())
            val theme = prefs.theme
            val systemDark = systemDarkTheme()
            val darkTitleBar = when (theme) {
                AppTheme.LIGHT -> false
                AppTheme.DARK, AppTheme.DARK_GRAY -> true
                AppTheme.SYSTEM -> systemDark
            }
            LaunchedEffect(darkTitleBar) { WindowsTitleBar.setDark(window, darkTitleBar) }
            // Windows 11 material (Part 11.2): Mica/Acrylic on the
            // window frame, chosen in Settings > Appearance.
            LaunchedEffect(prefs.windowMaterial) {
                WindowsMaterials.apply(window, prefs.windowMaterial)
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
            CompositionLocalProvider(
                LocalFullscreenController provides fullscreenController,
                LocalDirectLookOpener provides directLookHost::open,
                LocalDensity provides scaledDensity,
                // This is a real AWT window: SwingPanel interop (the
                // HTML viewer's JavaFX surface) can host here. Hosts
                // that do not declare this get HtmlViewer's named
                // fallback instead of an interop crash.
                LocalSwingInteropHost provides true
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    ProvideDesktopPlatformActions {
                        TeleDriveApp(
                            pendingShare = getKoin().get<PendingShare>(),
                            notificationDestination = null,
                            onDestinationHandled = {}
                        )
                    }
                    DirectLookHost(directLookHost)
                    // Background audio (Phase 5B): the mini player is
                    // how a song playing behind the app is reached
                    // again; it renders only while a session exists.
                    androidx.compose.foundation.layout.Column(
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        MiniVideoPlayer()
                        MiniAudioPlayer()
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
