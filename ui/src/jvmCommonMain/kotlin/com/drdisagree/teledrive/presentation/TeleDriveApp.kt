package com.drdisagree.teledrive.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.drdisagree.teledrive.core.common.NotificationDestinations
import com.drdisagree.teledrive.core.files.PendingShare
import com.drdisagree.teledrive.domain.model.AppLanguage
import com.drdisagree.teledrive.domain.model.ResolvedTheme
import com.drdisagree.teledrive.domain.model.ThemeResolution
import com.drdisagree.teledrive.presentation.applock.LockScreen
import com.drdisagree.teledrive.presentation.components.LocalAndroidLayout
import com.drdisagree.teledrive.presentation.components.LocalCompactLayout
import com.drdisagree.teledrive.presentation.components.LocalFileIconColors
import com.drdisagree.teledrive.presentation.components.LocalShowThumbnailPills
import com.drdisagree.teledrive.presentation.components.SessionBrokenDialog
import com.drdisagree.teledrive.presentation.components.UpdateDialog
import com.drdisagree.teledrive.presentation.navigation.AppNavHost
import com.drdisagree.teledrive.presentation.navigation.BottomBarHeight
import com.drdisagree.teledrive.presentation.navigation.LocalBottomBarHeight
import com.drdisagree.teledrive.core.publish.PublishScheduler
import com.drdisagree.teledrive.domain.model.KeyChord
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.model.CustomCommands
import com.drdisagree.teledrive.domain.model.ShortcutCatalog
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.keyboard.FileOperationBus
import com.drdisagree.teledrive.presentation.keyboard.toChord
import com.drdisagree.teledrive.presentation.components.CommandPalette
import com.drdisagree.teledrive.presentation.components.ShellCommand
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.presentation.components.DragOperation
import com.drdisagree.teledrive.presentation.components.ItemDragState
import com.drdisagree.teledrive.presentation.components.LocalItemDragState
import com.drdisagree.teledrive.presentation.components.itemDropTarget
import com.drdisagree.teledrive.presentation.navigation.TopLevelDestination
import com.drdisagree.teledrive.presentation.navigation.rememberedFilesRoute
import com.drdisagree.teledrive.presentation.platform.LocalAppVersion
import com.drdisagree.teledrive.presentation.platform.LocalUpdateNotifier
import com.drdisagree.teledrive.presentation.platform.LocalUrlOpener
import com.drdisagree.teledrive.presentation.theme.TeleDriveTheme
import com.drdisagree.teledrive.presentation.theme.systemDarkTheme
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withTimeoutOrNull
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_storage_channels
import com.drdisagree.teledrive.resources.files_search
import com.drdisagree.teledrive.resources.transfers_clear_finished
import com.drdisagree.teledrive.resources.transfers_pause
import com.drdisagree.teledrive.resources.files_find_duplicates_all
import com.drdisagree.teledrive.resources.transfers_publish_now
import com.drdisagree.teledrive.resources.transfers_resume
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import com.drdisagree.teledrive.presentation.common.platformConfiguration
import com.drdisagree.teledrive.presentation.navigation.navigateOnce
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.mutableLongStateOf
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.presentation.tabs.ShellDetailKind
import com.drdisagree.teledrive.presentation.tabs.ShellRouteKeys
import com.drdisagree.teledrive.presentation.tabs.ShellSession
import com.drdisagree.teledrive.presentation.tabs.ShellSessionCodec
import com.drdisagree.teledrive.presentation.tabs.ShellTab
import com.drdisagree.teledrive.presentation.tabs.shellDetailOf
import com.drdisagree.teledrive.presentation.tabs.shellTabDisplayLabel
import com.drdisagree.teledrive.resources.proxy_title
import com.drdisagree.teledrive.resources.settings_exclusions
import com.drdisagree.teledrive.resources.shell_detail_duplicates
import com.drdisagree.teledrive.resources.shell_detail_empty_items
import com.drdisagree.teledrive.resources.shell_detail_note
import com.drdisagree.teledrive.resources.shell_detail_preview
import com.drdisagree.teledrive.resources.about_update_ready
import com.drdisagree.teledrive.resources.about_update_title
import com.drdisagree.teledrive.resources.keyboard_command_close_tab
import com.drdisagree.teledrive.resources.shell_new_tab
import com.drdisagree.teledrive.resources.shell_split_view
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import com.drdisagree.teledrive.resources.shell_close_split
import com.drdisagree.teledrive.resources.shell_close_all_tabs
import com.drdisagree.teledrive.resources.common_actions
import com.drdisagree.teledrive.resources.shell_drag_copy
import com.drdisagree.teledrive.resources.shell_drag_move
import com.drdisagree.teledrive.resources.shell_status_items
import com.drdisagree.teledrive.resources.shell_status_selected
import com.drdisagree.teledrive.domain.repository.ChannelRepository
import com.drdisagree.teledrive.presentation.components.TooltipIconButton

@Composable
fun TeleDriveApp(
    pendingShare: PendingShare,
    notificationDestination: String? = null,
    onDestinationHandled: () -> Unit = {},
    viewModel: AppViewModel = koinViewModel(),
    // Hoisted by the desktop host (guardian HOLD 2026-12-24) so
    // the DirectLook overlay, which Main renders above this
    // tree, raises the SAME viewer-open signal the widget gate
    // reads here. Hosts without an outside viewer (Android)
    // leave it null and get a private instance as before.
    hoistedViewerOpenState: com.drdisagree.teledrive.presentation
        .platform.ViewerOpenState? = null
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> viewModel.onAppStopped()
                Lifecycle.Event.ON_START -> viewModel.onAppStarted()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val resolvedTheme = ThemeResolution.resolve(
        theme = state.theme,
        darkStyle = state.darkStyle,
        systemDark = systemDarkTheme()
    )
    val darkTheme = resolvedTheme != ResolvedTheme.LIGHT

    val pendingUpdate by viewModel.pendingUpdate.collectAsStateWithLifecycle()
    val sessionBroken by viewModel.sessionBroken.collectAsStateWithLifecycle()
    val urlOpener = LocalUrlOpener.current

    val systemLocaleList = LocalLocaleList.current
    val targetLocaleList = remember(state.language, systemLocaleList) {
        when (state.language) {
            AppLanguage.SYSTEM -> systemLocaleList
            AppLanguage.ENGLISH -> LocaleList(Locale("en"))
            AppLanguage.RUSSIAN -> LocaleList(Locale("ru"))
            AppLanguage.PORTUGUESE_BR -> LocaleList(Locale("pt-BR"))
            AppLanguage.CHINESE_SIMPLIFIED -> LocaleList(Locale("zh-CN"))
            AppLanguage.SPANISH -> LocaleList(Locale("es"))
            AppLanguage.INDONESIAN -> LocaleList(Locale("id"))
            AppLanguage.ITALIAN -> LocaleList(Locale("it"))
        }
    }

    val systemDefault = remember { java.util.Locale.getDefault() }
    val configuration = platformConfiguration()
    remember(state.language, configuration) {
        java.util.Locale.setDefault(
            when (state.language) {
                AppLanguage.SYSTEM -> systemDefault
                AppLanguage.ENGLISH -> java.util.Locale.forLanguageTag("en")
                AppLanguage.RUSSIAN -> java.util.Locale.forLanguageTag("ru")
                AppLanguage.PORTUGUESE_BR -> java.util.Locale.forLanguageTag("pt-BR")
                AppLanguage.CHINESE_SIMPLIFIED -> java.util.Locale.forLanguageTag("zh-CN")
                AppLanguage.SPANISH -> java.util.Locale.forLanguageTag("es")
                AppLanguage.INDONESIAN -> java.util.Locale.forLanguageTag("id")
                AppLanguage.ITALIAN -> java.util.Locale.forLanguageTag("it")
            }
        )
        true
    }

    TeleDriveTheme(
        resolvedTheme = resolvedTheme,
        dynamicColor = state.dynamicColor,
        accentColorArgb = state.accentColorArgb,
        followSystemAccent = state.followSystemAccent,
        accentLevel = state.accentLevel
    ) {
        CompositionLocalProvider(
            (LocalLocaleList as ProvidableCompositionLocal<LocaleList>) provides targetLocaleList,
            LocalCompactLayout provides state.compactLayout,
            LocalShowThumbnailPills provides state.showThumbnailPills,
            com.drdisagree.teledrive.presentation.common
                .LocalTransferWidgetEnabled provides state.showTransferWidget,
            LocalFileIconColors provides state.fileIconColors,
            com.drdisagree.teledrive.presentation.platform
                .LocalViewerOpenState provides (
                    hoistedViewerOpenState ?: remember {
                        com.drdisagree.teledrive.presentation.platform
                            .ViewerOpenState()
                    }
                    )
        ) {
            when {
                state.loading -> Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                )
                state.locked -> LockScreen(
                    pinHash = state.appLockPinHash,
                    onUnlockWithPin = viewModel::unlockWithPin,
                    onUnlocked = viewModel::unlock
                )                else -> MainScaffold(
                    pendingShare = pendingShare,
                    onboardingComplete = state.onboardingComplete,
                    notificationDestination = notificationDestination,
                    onDestinationHandled = onDestinationHandled,
                    onUpdateRequested = { viewModel.checkForUpdate(force = true) },
                    driveMissing = viewModel.driveMissing
                )
            }
            if (sessionBroken) {
                SessionBrokenDialog(onSignInAgain = viewModel::resetSession)
            }
            // Tray balloon for a found update (desktop; a no-op elsewhere),
            // once per version, alongside the in-app dialog below.
            val updateNotifier = LocalUpdateNotifier.current
            var notifiedUpdateVersion by remember { mutableStateOf("") }
            val updateTrayTitle = pendingUpdate?.let {
                stringResource(Res.string.about_update_title, it.version)
            }
            val updateTrayMessage = pendingUpdate?.let {
                stringResource(Res.string.about_update_ready, it.version)
            }
            LaunchedEffect(pendingUpdate?.version) {
                val release = pendingUpdate ?: return@LaunchedEffect
                if (release.version == notifiedUpdateVersion) return@LaunchedEffect
                notifiedUpdateVersion = release.version
                if (updateTrayTitle != null && updateTrayMessage != null) {
                    updateNotifier.notifyUpdate(updateTrayTitle, updateTrayMessage)
                }
            }
            pendingUpdate?.takeIf { !state.loading && !state.locked }?.let { release ->
                UpdateDialog(
                    currentVersion = LocalAppVersion.current,
                    onOpenUrl = urlOpener::open,
                    release = release,
                    onDownload = {
                        viewModel.dismissUpdate()
                        urlOpener.open(release.pageUrl)
                    },
                    onDismiss = viewModel::dismissUpdate
                )
            }
        }
    }
}

/**
 * The desktop rail shell: destinations in the rail, the tab strip
 * and the navigation host beside it. Extracted from MainScaffold so
 * a render test can compose the real shell — the first delivered v2
 * build rendered every destination off-screen because a since-removed
 * rail section's divider expanded the rail to the full window width
 * (see RailShellRenderTest).
 */
@Composable
internal fun RailShell(
    navController: NavHostController,
    paneController: NavHostController,
    backStackEntry: NavBackStackEntry?,
    startDestination: Route,
    tabsReady: Boolean,
    shellTabs: List<ShellTab>,
    activeTabId: Long?,
    folderNames: Map<String, String>,
    splitOpen: Boolean,
    onActivateTab: (ShellTab) -> Unit,
    onCloseTab: (ShellTab) -> Unit,
    onNewTab: () -> Unit,
    onToggleSplit: () -> Unit,
    channels: List<com.drdisagree.teledrive.domain.model.DriveChannel> = emptyList(),
    onOpenChannel: (com.drdisagree.teledrive.domain.model.DriveChannel) -> Unit = {},
    onCloseAllTabs: () -> Unit = {},
    paneRoute: Route? = null,
    lastFilesFolderId: String? = null,
    hasLastFilesPlace: Boolean = false,
    shelfCount: Int = 0,
    onOpenShelf: () -> Unit = {},
    /**
     * Transfer-widget overlay, hosted INSIDE the content column
     * (right of the sidebar, below the tab strip, above the
     * status bar) so widget anchors can never park over the
     * sidebar/tab strip/status bar (empty-space D1/D4). Hosting
     * inside the column excludes the sidebar by construction, so
     * the video slice's sidebar-width reporting / leftInset clamp
     * for the old full-shell widget is no longer needed here;
     * TransferWidget.leftInset stays for any full-shell host.
     */
    widgetOverlay: @Composable () -> Unit = {},
    sidebarWidthDp: Float = 232f,
    onSidebarWidthCommit: (Float) -> Unit = {}
) {
    // Drag a file/folder onto a tab, folder, pane or sidebar place
    // (audit item 54, field test #21). The state lives in the shell:
    // sources are the file lists, targets are everywhere a drop
    // means something. Plain drag moves, Ctrl+drag copies.
    val itemDragState = remember { ItemDragState() }
    val shellStatusState = remember {
        com.drdisagree.teledrive.presentation.components.ShellStatusState()
    }
    var sidebarExpanded by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(true)
    }
    var splitFraction by androidx.compose.runtime.saveable.rememberSaveable {
        mutableFloatStateOf(0.5f)
    }
    // Draggable sidebar divider (2.1.19): live width here,
    // persisted by the caller on drag end / double-click reset.
    var sidebarWidth by remember(sidebarWidthDp) {
        mutableFloatStateOf(sidebarWidthDp)
    }
    val currentRoute = shellRouteOf(backStackEntry)
    CompositionLocalProvider(
        LocalItemDragState provides itemDragState,
        com.drdisagree.teledrive.presentation.components.LocalShellStatusState
            provides shellStatusState
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // Narrow window: the sidebar becomes an icon column on its
        // own, so panes keep a readable title (field test #16).
        val effectiveExpanded = sidebarExpanded && maxWidth >= 760.dp
    Box(modifier = Modifier.fillMaxSize()) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // The sidebar's width is fixed by the shell, never by its
        // content: a fillMaxWidth divider inside a wrap-content rail
        // once expanded it to the full window width, pushing every
        // destination off-screen (the first delivered v2 build).
        ShellSidebar(
            expanded = effectiveExpanded,
            currentRoute = currentRoute,
            channels = channels,
            itemDragState = itemDragState,
            onNavigate = { route ->
                // Files returns to the folder it was left in (#5),
                // not the drive root.
                val target = if (route is Route.Files) {
                    rememberedFilesRoute(
                        currentRoute, lastFilesFolderId, hasLastFilesPlace
                    )
                } else {
                    route
                }
                navController.navigateOnce(target) {
                    // Keep-alive (2026-12-24 section-switch CPU): save the
                    // section being left and restore it on return, in the
                    // same single declarative transaction. Without this
                    // every switch destroyed the section and repaid its
                    // whole-library load.
                    // Never inclusive: Home itself stays alive under the
                    // sections; popping it would discard the saved state
                    // of the section being left on the way home.
                    popUpTo(Route.Home) { saveState = true }
                    launchSingleTop = true
                    // Collection guard (guardian HOLD 2026-12-24,
                    // Android slice F parity): Favourites/Offline/
                    // Archived/Hidden share Route.Collection, so
                    // restoring could resurrect a different
                    // collection's saved entry over the one tapped.
                    restoreState = topLevelRestoreState(target)
                }
            },
            onOpenChannel = onOpenChannel,
            shelfCount = shelfCount,
            onOpenShelf = onOpenShelf,
            onToggleExpanded = { sidebarExpanded = !sidebarExpanded },
            widthDp = sidebarWidth
        )
        if (effectiveExpanded) {
            com.drdisagree.teledrive.presentation.components
                .DraggableDivider(
                    currentWidthDp = sidebarWidth,
                    minWidthDp = 160f,
                    maxWidthDp = 420f,
                    defaultWidthDp = 232f,
                    onWidthChange = { sidebarWidth = it },
                    onWidthCommit = onSidebarWidthCommit
                )
        }
        // weight, not fillMaxSize: inside a Row, fillMaxSize measures
        // at the full row width and shifts the content past the right
        // edge by the sidebar's width.
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            if (tabsReady && shellTabs.isNotEmpty()) {
                ShellTabStrip(
                    tabs = shellTabs,
                    activeTabId = activeTabId,
                    folderNames = folderNames,
                    activeDetailLabel = shellDetailLabel(currentRoute),
                    splitOpen = splitOpen,
                    onActivate = onActivateTab,
                    onClose = onCloseTab,
                    onNew = onNewTab,
                    onToggleSplit = onToggleSplit,
                    onCloseAll = onCloseAllTabs
                )
            }
            var splitRowWidthPx by remember { mutableFloatStateOf(0f) }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxSize()
                    .onGloballyPositioned { splitRowWidthPx = it.size.width.toFloat() }
            ) {
                // Each pane is a drop target for its own current
                // folder, so dragging between split panes copies or
                // moves into the folder on show there (#21). Folder
                // rows inside register smaller targets and win hover.
                val mainFolderId = (currentRoute as? Route.Files)?.folderId
                Box(
                    modifier = Modifier
                        .weight(if (splitOpen) splitFraction else 1f)
                        .fillMaxHeight()
                        .itemDropTarget(itemDragState, "pane-main") { payload ->
                            payload.onDropFolder(mainFolderId, itemDragState.operation)
                        }
                ) {
                    AppNavHost(
                        navController = navController,
                        startDestination = startDestination,
                        modifier = Modifier
                            .fillMaxSize()
                            .consumeWindowInsets(
                                WindowInsets.systemBars.only(WindowInsetsSides.Start)
                            ),
                        verticalTabMotion = true
                    )
                }
                if (splitOpen) {
                    // Split view: a second, independent navigation
                    // stack beside the main one — its own Files view
                    // models, its own place — so two folders can be
                    // worked side by side, with drag copy/move
                    // between the panes.
                    // Draggable divider: panes resize both ways,
                    // clamped so neither can vanish by accident.
                    Box(
                        modifier = Modifier
                            .width(10.dp)
                            .fillMaxHeight()
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    change.consume()
                                    val totalPx = splitRowWidthPx
                                    if (totalPx > 0f) {
                                        splitFraction = (splitFraction +
                                            dragAmount / totalPx).coerceIn(0.25f, 0.75f)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        VerticalDivider()
                    }
                    val paneFolderId = (paneRoute as? Route.Files)?.folderId
                    Column(
                        modifier = Modifier
                            .weight(1f - splitFraction)
                            .fillMaxHeight()
                    ) {
                        // The pane can disappear like mobile (A22):
                        // a close button on the pane itself, not
                        // only the tab-strip toggle.
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(Res.string.shell_split_view),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            com.drdisagree.teledrive.presentation.components
                                .TooltipIconButton(
                                    tooltip = stringResource(
                                        Res.string.shell_close_split
                                    ),
                                    onClick = onToggleSplit,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription = stringResource(
                                            Res.string.shell_close_split
                                        ),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .itemDropTarget(itemDragState, "pane-split") { payload ->
                                    payload.onDropFolder(
                                        paneFolderId, itemDragState.operation
                                    )
                                }
                        ) {
                            AppNavHost(
                                navController = paneController,
                                startDestination = Route.Files(),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
            widgetOverlay()
            }
            ShellStatusBar(shellStatusState)
        }
    }
    // The drag ghost follows the pointer above everything, naming
    // the operation the drop will perform.
    itemDragState.payload?.let { payload ->
        val density = LocalDensity.current
        val operationLabel = stringResource(
            if (itemDragState.operation ==
                com.drdisagree.teledrive.presentation.components.DragOperation.COPY
            ) {
                Res.string.shell_drag_copy
            } else {
                Res.string.shell_drag_move
            }
        )
        Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.primaryContainer,
            shadowElevation = 6.dp,
            modifier = Modifier.offset(
                x = with(density) { itemDragState.pointer.x.toDp() } + 12.dp,
                y = with(density) { itemDragState.pointer.y.toDp() } + 12.dp
            )
        ) {
            Text(
                text = if (payload.count > 1) {
                    "$operationLabel: ${payload.label} +${payload.count - 1}"
                } else {
                    "$operationLabel: ${payload.label}"
                },
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
    }
    }
    }
}

/** The route a shell entry is showing, for sidebar selection and pane drops. */
private fun shellRouteOf(entry: NavBackStackEntry?): Route? {
    val destination = entry?.destination ?: return null
    return when {
        destination.hasRoute(Route.Files::class) -> entry.toRoute<Route.Files>()
        destination.hasRoute(Route.Home::class) -> Route.Home
        destination.hasRoute(Route.Gallery::class) -> Route.Gallery
        destination.hasRoute(Route.GalleryAlbum::class) ->
            entry.toRoute<Route.GalleryAlbum>()
        destination.hasRoute(Route.Trash::class) -> Route.Trash
        destination.hasRoute(Route.Channels::class) -> Route.Channels
        destination.hasRoute(Route.Transfers::class) -> Route.Transfers
        destination.hasRoute(Route.Settings::class) -> Route.Settings
        destination.hasRoute(Route.SettingsSection::class) ->
            entry.toRoute<Route.SettingsSection>()
        destination.hasRoute(Route.Collection::class) -> entry.toRoute<Route.Collection>()
        destination.hasRoute(Route.Search::class) -> entry.toRoute<Route.Search>()
        destination.hasRoute(Route.DuplicateManager::class) ->
            entry.toRoute<Route.DuplicateManager>()
        destination.hasRoute(Route.EmptyItems::class) ->
            entry.toRoute<Route.EmptyItems>()
        destination.hasRoute(Route.Exclusions::class) -> Route.Exclusions
        destination.hasRoute(Route.Proxy::class) -> Route.Proxy
        destination.hasRoute(Route.Preview::class) ->
            entry.toRoute<Route.Preview>()
        destination.hasRoute(Route.NoteEditor::class) ->
            entry.toRoute<Route.NoteEditor>()
        destination.hasRoute(Route.Onboarding::class) -> Route.Onboarding
        else -> null
    }
}

/**
 * The status bar under the panes: item count for the place on show
 * and, while a selection exists, its count and size. Screens
 * publish through PublishShellStatus; nothing here invents numbers.
 */
@Composable
private fun ShellStatusBar(
    state: com.drdisagree.teledrive.presentation.components.ShellStatusState
) {
    val status = state.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (status != null) {
                Text(
                    text = stringResource(Res.string.shell_status_items, status.itemCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                if (status.selectedCount > 0) {
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = stringResource(
                            Res.string.shell_status_selected,
                            status.selectedCount,
                            com.drdisagree.teledrive.presentation.common.Formatters
                                .bytes(status.selectedBytes)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
                status.note?.let { note ->
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MainScaffold(
    pendingShare: PendingShare,
    onboardingComplete: Boolean,
    notificationDestination: String?,
    onDestinationHandled: () -> Unit,
    onUpdateRequested: () -> Unit,
    driveMissing: Flow<Unit>
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    // Last Files place, so leaving Files and coming back returns to
    // the same folder (scroll rides the per-folder view memory).
    var lastFilesFolderId by remember { mutableStateOf<String?>(null) }
    var hasLastFilesPlace by remember { mutableStateOf(false) }
    val currentShellRoute = shellRouteOf(backStackEntry)
    LaunchedEffect(currentShellRoute) {
        if (currentShellRoute is Route.Files) {
            lastFilesFolderId = currentShellRoute.folderId
            hasLastFilesPlace = true
        }
    }
    fun navigateTopLevelRemembering(destination: TopLevelDestination) {
        if (destination == TopLevelDestination.FILES) {
            navController.navigateOnce(
                rememberedFilesRoute(
                    currentShellRoute, lastFilesFolderId, hasLastFilesPlace
                )
            ) {
                popUpTo(Route.Home) { saveState = true }
                launchSingleTop = true
                restoreState = topLevelRestoreState(Route.Files())
            }
        } else {
            navigateTopLevel(navController, destination)
        }
    }

    val isTopLevel = TopLevelDestination.entries.any { destination ->
        destination.matches(backStackEntry)
    }
    // Ported from the modified line (Phase 1 item 6): Android intentionally
    // keeps the floating bottom navigation in both orientations — the
    // adaptive width class can transiently report medium/expanded after the
    // video player forces an orientation change, and switching to a rail
    // there creates a mixed portrait layout. Desktop always uses the rail:
    // below the medium breakpoint the floating bar would only offer its four
    // pinned destinations and leave Transfers, Trash and the collections
    // unreachable, and the desktop window can be 480dp wide.
    val useRail = !LocalAndroidLayout.current

    val startDestination: Route = if (onboardingComplete) Route.Home else Route.Onboarding

    LaunchedEffect(Unit) {
        driveMissing.collect {
            val graphReady = withTimeoutOrNull(NAV_READY_TIMEOUT_MS.milliseconds) {
                while (navController.currentBackStackEntry == null) delay(NAV_READY_POLL_MS.milliseconds)
                true
            } == true
            if (graphReady) navController.navigate(Route.Channels)
        }
    }

    LaunchedEffect(onboardingComplete) {
        if (onboardingComplete) return@LaunchedEffect
        val graphReady = withTimeoutOrNull(NAV_READY_TIMEOUT_MS.milliseconds) {
            while (navController.currentBackStackEntry == null) delay(NAV_READY_POLL_MS.milliseconds)
            true
        } == true
        if (!graphReady) return@LaunchedEffect
        if (navController.currentDestination?.hasRoute(Route.Onboarding::class) == true) {
            return@LaunchedEffect
        }
        navController.navigate(Route.Onboarding) { popUpTo(0) { inclusive = true } }
    }

    LaunchedEffect(notificationDestination, onboardingComplete) {
        val target = notificationDestination ?: return@LaunchedEffect
        if (!onboardingComplete) return@LaunchedEffect

        val graphReady = withTimeoutOrNull(NAV_READY_TIMEOUT_MS.milliseconds) {
            while (navController.currentBackStackEntry == null) delay(NAV_READY_POLL_MS.milliseconds)
            true
        } == true
        if (!graphReady) return@LaunchedEffect

        when (target) {
            NotificationDestinations.TRANSFERS -> navController.navigate(Route.Transfers)
            NotificationDestinations.FILES -> navController.navigate(Route.Files())
            NotificationDestinations.NOTE -> navController.navigate(
                Route.NoteEditor(sharedText = pendingShare.text.value)
            )

            NotificationDestinations.UPDATE -> onUpdateRequested()

            else -> Unit
        }
        onDestinationHandled()
    }

    // Command palette (spec Part 2): one registry under the Ctrl+K and
    // Ctrl+Shift+P surfaces. Desktop only — the gate is the rail layout,
    // and the shortcuts are keyboard-chord based. Commands are built
    // here because this is where the NavController and the queue live.
    var showPalette by remember { mutableStateOf(false) }
    val settingsRepository = koinInject<SettingsRepository>()
    // Null until the persisted preferences land (guardian F6):
    // the transfer widget renders nothing before that, so a
    // hidden Show pill never flashes the wide strip on cold
    // start. Other shell readers keep the default meanwhile.
    val loadedPreferences by settingsRepository.preferences
        .collectAsState(initial = null)
    val appPreferences = loadedPreferences ?: UserPreferences()
    val customCommands = remember(appPreferences.customCommands) {
        CustomCommands.decode(appPreferences.customCommands)
    }
    val shortcutMap = remember(appPreferences.shortcutOverrides, customCommands) {
        ShortcutCatalog.effective(appPreferences.shortcutOverrides, customCommands)
    }
    val transferRepository = koinInject<TransferRepository>()
    val shelfRepository = koinInject<com.drdisagree.teledrive.domain.repository.ShelfRepository>()
    val shelfFiles by shelfRepository.observeShelf().collectAsState(emptyList())
    var showShelfPanel by remember { mutableStateOf(false) }
    val publishScheduler = koinInject<PublishScheduler>()
    val paletteScope = rememberCoroutineScope()
    val paletteCommands = buildList {
        TopLevelDestination.entries.forEach { destination ->
            add(
                ShellCommand(
                    id = "nav-${destination.name}",
                    label = stringResource(destination.labelRes)
                ) { navigateTopLevelRemembering(destination) }
            )
        }
        add(
            ShellCommand(
                id = "transfers-pause-all",
                label = stringResource(Res.string.transfers_pause)
            ) { paletteScope.launch { transferRepository.pauseAll() } }
        )
        add(
            ShellCommand(
                id = "transfers-resume-all",
                label = stringResource(Res.string.transfers_resume)
            ) { paletteScope.launch { transferRepository.resumeAll() } }
        )
        add(
            ShellCommand(
                id = "transfers-clear-finished",
                label = stringResource(Res.string.transfers_clear_finished)
            ) { paletteScope.launch { transferRepository.clearFinished() } }
        )
        // Duplicate finder by name in the palette too (field test
        // problem 11: he searched for it and found nothing).
        add(
            ShellCommand(
                id = "find-duplicates",
                label = stringResource(Res.string.files_find_duplicates_all)
            ) { navController.navigateOnce(Route.DuplicateManager()) }
        )
        add(
            ShellCommand(
                id = "transfers-publish-now",
                label = stringResource(Res.string.transfers_publish_now)
            ) { publishScheduler.kick() }
        )
    }

    // Tabs, split view and session restore (Part 2; desktop rail shell
    // only — Android keeps its single-stack shell). A tab is a place:
    // landing on a place another tab holds activates that tab, and the
    // active tab follows its own navigation, so there is never more
    // than one tab per folder. The session (tabs, active tab, closed
    // stack, split state) is persisted and restored on relaunch;
    // per-folder view/sort/scroll state rides the per-folder view
    // memory, keyed by the same folder ids.
    val fileRepository = koinInject<FileRepository>()
    val channelRepository = koinInject<ChannelRepository>()
    val shellChannels by channelRepository.observeChannels()
        .collectAsState(emptyList())
    var shellTabs by remember { mutableStateOf<List<ShellTab>>(emptyList()) }
    var activeTabId by remember { mutableStateOf<Long?>(null) }
    var closedTabKeys by remember { mutableStateOf<List<String>>(emptyList()) }
    var splitOpen by remember { mutableStateOf(false) }
    val paneController = rememberNavController()
    val paneEntry by paneController.currentBackStackEntryAsState()
    var tabsReady by remember { mutableStateOf(false) }
    var nextTabId by remember { mutableLongStateOf(1L) }
    var folderNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    fun tabRouteOf(entry: NavBackStackEntry?): Route? {
        val destination = entry?.destination ?: return null
        return when {
            destination.hasRoute(Route.Files::class) -> entry.toRoute<Route.Files>()
            destination.hasRoute(Route.Home::class) -> Route.Home
            destination.hasRoute(Route.Gallery::class) -> Route.Gallery
            destination.hasRoute(Route.Trash::class) -> Route.Trash
            destination.hasRoute(Route.Channels::class) -> Route.Channels
            destination.hasRoute(Route.Transfers::class) -> Route.Transfers
            destination.hasRoute(Route.Settings::class) -> Route.Settings
            destination.hasRoute(Route.Collection::class) -> entry.toRoute<Route.Collection>()
            destination.hasRoute(Route.Search::class) -> entry.toRoute<Route.Search>()
            else -> null
        }
    }
    val currentTabRoute = tabRouteOf(backStackEntry)
    val paneTabRoute = tabRouteOf(paneEntry)

    fun activateTab(tab: ShellTab) {
        activeTabId = tab.id
        navController.navigateOnce(tab.route) { launchSingleTop = true }
    }

    fun openNewTab() {
        // Live F11: + opened a duplicate Files tab beside the
        // existing one. An existing Files-root tab is
        // activated instead; a new tab only when none exists.
        val existing = shellTabs.firstOrNull {
            it.route == Route.Files()
        }
        if (existing != null) {
            activateTab(existing)
            return
        }
        val tab = ShellTab(nextTabId++, Route.Files())
        shellTabs = shellTabs + tab
        activeTabId = tab.id
        navController.navigateOnce(Route.Files()) { launchSingleTop = true }
    }

    fun closeTab(tab: ShellTab) {
        if (shellTabs.size <= 1) return
        val wasActive = tab.id == activeTabId
        ShellRouteKeys.key(tab.route)?.let { closedTabKeys = closedTabKeys + it }
        shellTabs = shellTabs.filterNot { it.id == tab.id }
        if (wasActive) {
            val next = shellTabs.lastOrNull()
            activeTabId = next?.id
            next?.let { navController.navigateOnce(it.route) { launchSingleTop = true } }
        }
    }

    /** Close every tab back to one Home tab (old-app carry-over). */
    fun closeAllTabs() {
        if (shellTabs.size <= 1 && shellTabs.firstOrNull()?.route == Route.Home) return
        shellTabs.forEach { tab ->
            ShellRouteKeys.key(tab.route)?.let { closedTabKeys = closedTabKeys + it }
        }
        val home = ShellTab(nextTabId++, Route.Home)
        shellTabs = listOf(home)
        activeTabId = home.id
        splitOpen = false
        navController.navigateOnce(Route.Home) {
            popUpTo(Route.Home) { inclusive = true }
            launchSingleTop = true
        }
    }

    fun reopenClosedTab() {
        val key = closedTabKeys.lastOrNull() ?: return
        closedTabKeys = closedTabKeys.dropLast(1)
        val route = ShellRouteKeys.route(key) ?: return
        val existing = shellTabs.firstOrNull { ShellRouteKeys.key(it.route) == key }
        if (existing != null) {
            activateTab(existing)
            return
        }
        val tab = ShellTab(nextTabId++, route)
        shellTabs = shellTabs + tab
        activeTabId = tab.id
        navController.navigateOnce(route) { launchSingleTop = true }
    }

    /**
     * Runs one operation from the app's operation list — a built-in
     * command or the operation behind a custom command (parity 287).
     * A target folder applies where it means something: Files opens
     * that folder, Search scopes to it, a new tab lands in it.
     * Returns false for an operation the shell does not own.
     */
    fun runShellOperation(operationId: String, targetFolderId: String? = null): Boolean {
        when (operationId) {
            ShortcutCatalog.OPEN_PALETTE -> showPalette = true
            ShortcutCatalog.OPEN_SEARCH ->
                navController.navigateOnce(Route.Search(targetFolderId))
            ShortcutCatalog.NEW_TAB -> {
                if (targetFolderId == null) {
                    openNewTab()
                } else {
                    val tab = ShellTab(nextTabId++, Route.Files(targetFolderId))
                    shellTabs = shellTabs + tab
                    activeTabId = tab.id
                    navController.navigateOnce(Route.Files(targetFolderId)) {
                        launchSingleTop = true
                    }
                }
            }
            ShortcutCatalog.CLOSE_TAB ->
                shellTabs.firstOrNull { it.id == activeTabId }?.let { closeTab(it) }
            ShortcutCatalog.REOPEN_CLOSED_TAB -> reopenClosedTab()
            ShortcutCatalog.TOGGLE_SPLIT_VIEW -> splitOpen = !splitOpen
            ShortcutCatalog.UNDO_FILE_OPERATION -> {
                if (!FileOperationBus.undo()) {
                    navigateTopLevelRemembering(TopLevelDestination.FILES)
                    paletteScope.launch {
                        delay(350)
                        FileOperationBus.undo()
                    }
                }
            }
            ShortcutCatalog.REDO_FILE_OPERATION -> {
                if (!FileOperationBus.redo()) {
                    navigateTopLevelRemembering(TopLevelDestination.FILES)
                    paletteScope.launch {
                        delay(350)
                        FileOperationBus.redo()
                    }
                }
            }
            ShortcutCatalog.NAV_HOME ->
                navigateTopLevelRemembering(TopLevelDestination.HOME)
            ShortcutCatalog.NAV_FILES -> {
                if (targetFolderId == null) {
                    navigateTopLevelRemembering(TopLevelDestination.FILES)
                } else {
                    navController.navigateOnce(Route.Files(targetFolderId)) {
                        launchSingleTop = true
                    }
                }
            }
            ShortcutCatalog.NAV_FAVORITES ->
                navigateTopLevelRemembering(TopLevelDestination.FAVORITES)
            ShortcutCatalog.NAV_OFFLINE ->
                navigateTopLevelRemembering(TopLevelDestination.OFFLINE)
            ShortcutCatalog.NAV_ARCHIVED ->
                navigateTopLevelRemembering(TopLevelDestination.ARCHIVED)
            ShortcutCatalog.NAV_HIDDEN ->
                navigateTopLevelRemembering(TopLevelDestination.HIDDEN)
            ShortcutCatalog.NAV_TRANSFERS ->
                navigateTopLevelRemembering(TopLevelDestination.TRANSFERS)
            ShortcutCatalog.NAV_TRASH ->
                navigateTopLevelRemembering(TopLevelDestination.TRASH)
            ShortcutCatalog.NAV_GALLERY ->
                navigateTopLevelRemembering(TopLevelDestination.GALLERY)
            ShortcutCatalog.NAV_SETTINGS ->
                navigateTopLevelRemembering(TopLevelDestination.SETTINGS)
            ShortcutCatalog.NAV_CHANNELS ->
                navController.navigateOnce(Route.Channels)
            ShortcutCatalog.TRANSFERS_PAUSE_ALL ->
                paletteScope.launch { transferRepository.pauseAll() }
            ShortcutCatalog.TRANSFERS_RESUME_ALL ->
                paletteScope.launch { transferRepository.resumeAll() }
            ShortcutCatalog.TRANSFERS_CLEAR_FINISHED ->
                paletteScope.launch { transferRepository.clearFinished() }
            ShortcutCatalog.TRANSFERS_PUBLISH_NOW -> publishScheduler.kick()
            else -> return false
        }
        return true
    }

    // Custom commands join the palette under Pranto's own names.
    val allPaletteCommands = paletteCommands + customCommands.map { custom ->
        ShellCommand(id = custom.id, label = custom.name) {
            runShellOperation(custom.operationId, custom.targetFolderId)
        }
    }

    var pendingPaneKey by remember { mutableStateOf<String?>(null) }
    var paneRestored by remember { mutableStateOf(false) }

    LaunchedEffect(useRail, onboardingComplete) {
        if (!useRail || !onboardingComplete || tabsReady) return@LaunchedEffect
        val session = ShellSessionCodec.decode(appPreferences.shellSession)
        if (session != null) {
            shellTabs = session.tabs.map { ShellTab(nextTabId++, it) }
            activeTabId = shellTabs.firstOrNull {
                ShellRouteKeys.key(it.route) == session.activeKey
            }?.id ?: shellTabs.firstOrNull()?.id
            closedTabKeys = session.closedKeys
            splitOpen = session.splitOpen
            pendingPaneKey = session.paneKey
            val active = shellTabs.firstOrNull { it.id == activeTabId }
            if (active != null && active.route != Route.Home) {
                val graphReady = withTimeoutOrNull(NAV_READY_TIMEOUT_MS.milliseconds) {
                    while (navController.currentBackStackEntry == null) {
                        delay(NAV_READY_POLL_MS.milliseconds)
                    }
                    true
                } == true
                if (graphReady) {
                    navController.navigateOnce(active.route) { launchSingleTop = true }
                }
            }
        }
        tabsReady = true
    }

    // The pane's NavHost only exists once split view composes, so the
    // restored pane place is applied when its first entry appears.
    LaunchedEffect(splitOpen, paneEntry) {
        if (!splitOpen || paneRestored || paneEntry == null) return@LaunchedEffect
        paneRestored = true
        val key = pendingPaneKey
        pendingPaneKey = null
        key?.let { ShellRouteKeys.route(it) }?.let { paneRoute ->
            if (paneRoute != Route.Files()) {
                paneController.navigateOnce(paneRoute) { launchSingleTop = true }
            }
        }
    }

    LaunchedEffect(currentTabRoute, tabsReady) {
        if (!useRail || !tabsReady) return@LaunchedEffect
        val route = currentTabRoute ?: return@LaunchedEffect
        val key = ShellRouteKeys.key(route) ?: return@LaunchedEffect
        val existing = shellTabs.firstOrNull { ShellRouteKeys.key(it.route) == key }
        when {
            existing != null -> activeTabId = existing.id
            shellTabs.isEmpty() -> {
                val tab = ShellTab(nextTabId++, route)
                shellTabs = listOf(tab)
                activeTabId = tab.id
            }
            else -> shellTabs = shellTabs.map {
                if (it.id == activeTabId) it.copy(route = route) else it
            }
        }
    }

    LaunchedEffect(shellTabs) {
        val missing = shellTabs.mapNotNull { (it.route as? Route.Files)?.folderId }
            .filter { it !in folderNames }
            .distinct()
        for (id in missing) {
            fileRepository.getFolder(id)?.let { folder ->
                folderNames = folderNames + (id to folder.name)
            }
        }
    }

    LaunchedEffect(shellTabs, activeTabId, closedTabKeys, splitOpen, paneTabRoute) {
        if (!useRail || !tabsReady || shellTabs.isEmpty()) return@LaunchedEffect
        delay(350)
        val session = ShellSession(
            tabs = shellTabs.map { it.route },
            activeKey = shellTabs.firstOrNull { it.id == activeTabId }
                ?.let { ShellRouteKeys.key(it.route) },
            closedKeys = closedTabKeys,
            splitOpen = splitOpen,
            paneKey = paneTabRoute?.let { ShellRouteKeys.key(it) }
        )
        val encoded = ShellSessionCodec.encode(session)
        if (encoded != appPreferences.shellSession) {
            paletteScope.launch {
                settingsRepository.update { it.copy(shellSession = encoded) }
            }
        }
    }

    // Transfer-widget gate: shell routes
    // only, never inside any viewer (route gate + viewer-open
    // signal), never over a mini player or fullscreen, never on
    // Transfers itself, nothing before preferences load.
    val viewerOpenState = com.drdisagree.teledrive.presentation.platform
        .LocalViewerOpenState.current
    // Split pane (guardian HOLD 2026-12-25): the overlay spans
    // both panes, so the pane's own route suppresses too — a
    // Transfers/Gallery/viewer in the pane while the main pane
    // sits in Files must not get widgets painted over it. A
    // closed split ignores the pane controller's stale route.
    val widgetSuppressions = com.drdisagree.teledrive.presentation
        .transfers.widgetSuppressions(
            route = currentShellRoute,
            enabled = appPreferences.showTransferWidget,
            miniPlayerActive = com.drdisagree.teledrive.presentation
                .platform.LocalMiniPlayerActive.current,
            fullscreen = com.drdisagree.teledrive.presentation
                .platform.LocalWindowFullscreen.current,
            preferencesLoaded = loadedPreferences != null,
            viewerOpen = viewerOpenState.open,
            splitOpen = splitOpen,
            paneRoute = if (splitOpen) {
                shellRouteOf(paneEntry)
            } else {
                null
            }
        )
    // Widget session state lives above the overlay host:
    // suppression disposes the faces, never the batch
    // baseline / done count.
    val widgetSession = com.drdisagree.teledrive.presentation
        .transfers.rememberTransferWidgetSession()
    // One overlay host: while any suppression token/reason
    // holds, the widget is not composed at all. The host
    // sits inside the content rect (sidebar/tab strip/status bar
    // excluded by the shell) and below dialogs/menus/toasts.
    // The non-visual session observer sits outside the host so
    // the session stays truthful while the faces are away.
    val widgetOverlay: @Composable () -> Unit = {
        com.drdisagree.teledrive.presentation.transfers
            .TransferWidgetSessionObserver(
                session = widgetSession,
                suppressed = widgetSuppressions.isNotEmpty()
            )
        com.drdisagree.teledrive.presentation.transfers
            .WidgetOverlayHost(
                suppressions = widgetSuppressions,
                modifier = Modifier.fillMaxSize()
            ) {
                com.drdisagree.teledrive.presentation.transfers
                    .TransferWidget(
                        style = appPreferences.transferWidgetStyle,
                        colorIndex = appPreferences.transferWidgetColor,
                        customColorArgb =
                            appPreferences.transferWidgetCustomColorArgb,
                        hidden = appPreferences.transferWidgetHidden,
                        onHiddenChange = { hidden ->
                            paletteScope.launch {
                                settingsRepository.update {
                                    it.copy(
                                        transferWidgetHidden = hidden
                                    )
                                }
                            }
                        },
                        anchorPosition =
                            appPreferences.transferStripPosition,
                        onAnchorPositionChange = { anchor ->
                            paletteScope.launch {
                                settingsRepository.update {
                                    it.copy(
                                        transferStripPosition = anchor
                                    )
                                }
                            }
                        },
                        legacyStripPosition =
                            appPreferences.transferStripPosition,
                        legacyShowTabPosition =
                            appPreferences.transferShowTabPosition,
                        legacyBubblePosition =
                            appPreferences.transferWidgetPosition,
                        legacyStripXFraction =
                            appPreferences.transferStripXFraction,
                        onOpenTransfers = {
                            navController.navigateOnce(Route.Transfers)
                        },
                        modifier = Modifier.fillMaxSize(),
                        session = widgetSession
                    )
            }
    }

    Box(
        modifier = Modifier.onPreviewKeyEvent { event ->
            if (!useRail || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val chord = event.toChord() ?: return@onPreviewKeyEvent false
            // Dispatch through the remappable registry (Part 2). The
            // palette also keeps its second named surface, Ctrl+Shift+P.
            // Every catalogue command dispatches here (2026-12-10: the
            // full operation list is bindable, several keys per command).
            val commandId = ShortcutCatalog.commandForChord(shortcutMap, chord)
            val custom = customCommands.firstOrNull { it.id == commandId }
            when {
                custom != null ->
                    runShellOperation(custom.operationId, custom.targetFolderId)
                commandId != null -> runShellOperation(commandId)
                chord == PALETTE_ALIAS_CHORD -> {
                    showPalette = true
                    true
                }
                else -> false
            }
        }
    ) {
    if (useRail && (isTopLevel || isShellDestination(backStackEntry))) {
        RailShell(
            navController = navController,
            paneController = paneController,
            backStackEntry = backStackEntry,
            startDestination = startDestination,
            tabsReady = tabsReady,
            shellTabs = shellTabs,
            activeTabId = activeTabId,
            folderNames = folderNames,
            splitOpen = splitOpen,
            onActivateTab = ::activateTab,
            onCloseTab = ::closeTab,
            onNewTab = ::openNewTab,
            onToggleSplit = { splitOpen = !splitOpen },
            channels = shellChannels,
            onOpenChannel = { channel ->
                paletteScope.launch {
                    channelRepository.switchTo(channel.chatId)
                    navController.navigateOnce(Route.Files()) { launchSingleTop = true }
                }
            },
            onCloseAllTabs = ::closeAllTabs,
            paneRoute = paneTabRoute,
            lastFilesFolderId = lastFilesFolderId,
            hasLastFilesPlace = hasLastFilesPlace,
            shelfCount = shelfFiles.size,
            onOpenShelf = { showShelfPanel = true },
            widgetOverlay = widgetOverlay,
            sidebarWidthDp = loadedPreferences?.sidebarWidthDp
                ?: 232f,
            onSidebarWidthCommit = { width ->
                paletteScope.launch {
                    settingsRepository.update {
                        it.copy(sidebarWidthDp = width)
                    }
                }
            }
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            CompositionLocalProvider(
                LocalBottomBarHeight provides BottomBarHeight
            ) {
                AppNavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // Android parity: same widget family, same gate,
            // territory above the floating navigation bar.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(bottom = BottomBarHeight)
            ) {
                widgetOverlay()
            }
            var navSlots by remember { mutableStateOf(emptyMap<Int, DpRect>()) }
            val bottomDestinations = remember {
                TopLevelDestination.entries.filter { it.showInBottomBar }
            }
            val topLevelIndex = bottomDestinations.indexOfFirst { destination ->
                destination.matches(backStackEntry)
            }
            var selectedNavIndex by remember { mutableIntStateOf(0) }
            LaunchedEffect(topLevelIndex) {
                if (topLevelIndex >= 0) selectedNavIndex = topLevelIndex
            }
            AnimatedVisibility(
                visible = topLevelIndex >= 0,
                // No fade/overlap surfaces (ghosting class fix):
                // the bar lands in one frame.
                enter = androidx.compose.animation.EnterTransition.None,
                exit = androidx.compose.animation.ExitTransition.None,
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                FloatingNavigationBar(
                    entries = bottomDestinations,
                    selectedIndex = selectedNavIndex,
                    onNavigate = { navigateTopLevelRemembering(it) },
                    slots = navSlots,
                    onSlotMeasured = { index, slot ->
                        if (navSlots[index] != slot) navSlots = navSlots + (index to slot)
                    }
                )
            }
        }
    }
        if (showShelfPanel) {
            ShelfPanel(onDismiss = { showShelfPanel = false })
        }
        if (showPalette) {
            CommandPalette(
                commands = allPaletteCommands,
                onDismiss = { showPalette = false }
            )
        }
    }
}

/** A single pill slides between items instead of each item drawing its own indicator. */
@Composable
private fun FloatingNavigationBar(
    entries: List<TopLevelDestination>,
    selectedIndex: Int,
    onNavigate: (TopLevelDestination) -> Unit,
    slots: Map<Int, DpRect>,
    onSlotMeasured: (Int, DpRect) -> Unit
) {
    val density = LocalDensity.current
    val selectedSlot = slots[selectedIndex]

    val pillX by animateDpAsState(
        targetValue = selectedSlot?.left ?: 0.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "pillX"
    )
    val pillWidth by animateDpAsState(
        targetValue = selectedSlot?.width ?: 0.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "pillWidth"
    )

    Surface(
        shape = RoundedCornerShape(BAR_CORNER),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = BAR_MARGIN, vertical = BAR_MARGIN)
    ) {
        Box(
            modifier = Modifier
                .height(BAR_HEIGHT)
                .padding(horizontal = BAR_PADDING),
            contentAlignment = Alignment.CenterStart
        ) {
            if (selectedSlot != null) {
                Box(
                    modifier = Modifier
                        .offset(x = pillX)
                        .width(pillWidth)
                        .height(PILL_HEIGHT)
                        .background(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = CircleShape
                        )
                )
            }
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                entries.forEachIndexed { index, destination ->
                    NavigationPillItem(
                        destination = destination,
                        selected = index == selectedIndex,
                        onClick = { if (index != selectedIndex) onNavigate(destination) },
                        modifier = Modifier.onGloballyPositioned { coordinates ->
                            val left = with(density) {
                                coordinates.positionInParent().x.toDp()
                            }
                            val width = with(density) { coordinates.size.width.toDp() }
                            onSlotMeasured(index, DpRect(left, width))
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NavigationPillItem(
    destination: TopLevelDestination,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "navItemColor"
    )
    Row(
        modifier = modifier
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = ITEM_PADDING, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(
            visible = selected,
            enter = expandHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) +
                    fadeIn(spring(stiffness = Spring.StiffnessMediumLow)),
            exit = shrinkHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = destination.selectedIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
        }
        Text(
            text = stringResource(destination.labelRes),
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
            maxLines = 1
        )
    }
}

/** One spec for both directions so the bar leaves exactly the way it arrives. */
private fun barSlideSpec() = tween<IntOffset>(
    durationMillis = BAR_SLIDE_MS,
    easing = FastOutSlowInEasing
)

private val BAR_CORNER = 32.dp
private val BAR_MARGIN = 12.dp
private val BAR_HEIGHT = 64.dp
private val PILL_HEIGHT = 44.dp
private val BAR_PADDING = (BAR_HEIGHT - PILL_HEIGHT) / 2
private val ITEM_PADDING = 12.dp

/**
 * Ported from the modified line (Phase 1 item 6): class-level route matching
 * cannot tell the collection destinations apart (they all share
 * [Route.Collection]), so a collection destination only matches when the
 * current back-stack entry's collection type also matches.
 */
private fun TopLevelDestination.matches(entry: NavBackStackEntry?): Boolean {
    val currentEntry = entry ?: return false
    val current = currentEntry.destination
    return when (val target = route) {
        is Route.Collection ->
            current.hasRoute(Route.Collection::class) &&
                    runCatching {
                        currentEntry.toRoute<Route.Collection>().type == target.type
                    }.getOrDefault(false)

        else -> current.hasRoute(target::class)
    }
}

/**
 * Places that keep the sidebar even though they are not rail
 * destinations: category collections, albums, search, channels and
 * settings sections are part of the shell, not modal screens.
 * Preview and the note editor stay full-window.
 */
private fun isShellDestination(entry: NavBackStackEntry?): Boolean {
    val destination = entry?.destination ?: return false
    return destination.hasRoute(Route.Collection::class) ||
        destination.hasRoute(Route.GalleryAlbum::class) ||
        destination.hasRoute(Route.Search::class) ||
        destination.hasRoute(Route.Channels::class) ||
        destination.hasRoute(Route.SettingsSection::class) ||
        destination.hasRoute(Route.DuplicateManager::class) ||
        destination.hasRoute(Route.EmptyItems::class) ||
        destination.hasRoute(Route.Exclusions::class) ||
        destination.hasRoute(Route.Proxy::class)
}

private fun navigateTopLevel(
    navController: NavHostController,
    destination: TopLevelDestination
) {
    // Ported from the modified line (Phase 1 item 6): the stable build's tab
    // switch — one navigate with a declarative popUpTo(Home). Upstream 1.6
    // replaced this with a manual popBackStack() loop plus
    // saveState/restoreState; on device that loop fires a back-stack
    // transaction per popped entry on every tab tap and the switch felt
    // broken next to the stable build's single transaction.
    // 2026-12-24: keep the single transaction, but declare save/restore
    // on it — section switching was destroying each section (composition,
    // ViewModel, loaded data) and reloading it from whole-library queries
    // on every return (section CPU report §1).
    navController.navigateOnce(destination.route) {
        popUpTo(Route.Home) { saveState = true }
        launchSingleTop = true
        // Collection guard (guardian HOLD 2026-12-24, Android
        // slice F parity): see topLevelRestoreState.
        restoreState = topLevelRestoreState(destination.route)
    }
}

/**
 * Keep-alive restore rule for top-level sections (guardian
 * HOLD 2026-12-24): every section restores its saved stack on
 * return EXCEPT the collections. Favourites, Offline, Archived
 * and Hidden are one shared Route.Collection destination with
 * a type argument, so a restore can resurrect whichever
 * collection was saved last over the one just tapped —
 * tapping Offline after Favourites would reopen Favourites.
 * Collections stay fresh (their list reload is one indexed
 * query); every other section keeps its keep-alive win.
 * Mirrors the Android slice F guard exactly.
 */
internal fun topLevelRestoreState(route: Route): Boolean =
    route !is Route.Collection

/** The command palette's second named surface (spec Part 2), beside its remappable binding. */
private val PALETTE_ALIAS_CHORD = KeyChord("P", ctrl = true, shift = true)

/**
 * The desktop tab strip (Part 2): one chip per open place, the active
 * place highlighted, a close button per tab (never on the last tab),
 * a new-tab button, and the split-view toggle.
 */
@Composable
internal fun ShellTabStrip(
    tabs: List<ShellTab>,
    activeTabId: Long?,
    folderNames: Map<String, String>,
    splitOpen: Boolean,
    activeDetailLabel: String? = null,
    onActivate: (ShellTab) -> Unit,
    onClose: (ShellTab) -> Unit,
    onNew: () -> Unit,
    onToggleSplit: () -> Unit,
    onCloseAll: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The chips live in their own horizontally scrolling row: however
        // many places are open, the strip itself never overflows the
        // window — the chips scroll, while the new-tab button and the
        // split toggle stay pinned and visible at the right edge.
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val itemDragState = LocalItemDragState.current
            tabs.forEach { tab ->
                val active = tab.id == activeTabId
                val tabFolderId = (tab.route as? Route.Files)?.folderId
                val isDropTarget = tab.route is Route.Files
                val hovered = itemDragState?.hoverTargetId == "tab-${tab.id}"
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = when {
                        hovered -> MaterialTheme.colorScheme.primaryContainer
                        active -> MaterialTheme.colorScheme.secondaryContainer
                        else -> MaterialTheme.colorScheme.surfaceContainer
                    },
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .semantics {
                            contentDescription = "shell-tab-chip"
                        }
                        .then(
                            if (isDropTarget) {
                                Modifier.itemDropTarget(
                                    itemDragState, "tab-${tab.id}"
                                ) { payload ->
                                    payload.onDropFolder(
                                        tabFolderId,
                                        itemDragState?.operation
                                            ?: DragOperation.MOVE
                                    )
                                }
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onActivate(tab) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        // Symmetric padding when there is no close button, so
                        // the label sits in the middle of its chip instead of
                        // hugging the left corner (2026-12-10 test finding).
                        modifier = Modifier.padding(
                            start = 12.dp,
                            end = if (tabs.size > 1) 2.dp else 12.dp,
                            top = 5.dp,
                            bottom = 5.dp
                        )
                    ) {
                        Text(
                            text = if (active) {
                                shellTabDisplayLabel(
                                    shellTabLabel(tab, folderNames),
                                    activeDetailLabel
                                )
                            } else {
                                shellTabLabel(tab, folderNames)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelLarge,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            modifier = Modifier.widthIn(
                                min = 48.dp,
                                // Detail labels ("Transfers ›
                                // Appearance") need the room or
                                // the truth ellipsises away.
                                max = if (active && activeDetailLabel != null) {
                                    240.dp
                                } else {
                                    180.dp
                                }
                            )
                        )
                        if (tabs.size > 1) {
                            TooltipIconButton(
                                tooltip = stringResource(
                                    Res.string.keyboard_command_close_tab
                                ),
                                onClick = { onClose(tab) },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = stringResource(
                                        Res.string.keyboard_command_close_tab
                                    ),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        TooltipIconButton(
            tooltip = stringResource(Res.string.shell_new_tab),
            onClick = onNew) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(Res.string.shell_new_tab))
        }
        if (tabs.size > 1) {
            var tabMenuExpanded by remember { mutableStateOf(false) }
            Box {
                TooltipIconButton(
                    tooltip = stringResource(Res.string.common_actions),
                    onClick = { tabMenuExpanded = true }
                ) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = stringResource(Res.string.common_actions)
                    )
                }
                com.drdisagree.teledrive.presentation.components.ActionMenu(
                    expanded = tabMenuExpanded,
                    onDismissRequest = { tabMenuExpanded = false },
                    actions = listOf(
                        com.drdisagree.teledrive.presentation.components.MenuAction(
                            label = stringResource(Res.string.shell_close_all_tabs),
                            icon = androidx.compose.material.icons.Icons.Filled.Close
                        ) { onCloseAll() }
                    )
                )
            }
        }
        TextButton(onClick = onToggleSplit) {
            Text(
                text = stringResource(Res.string.shell_split_view),
                color = if (splitOpen) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

/**
 * The detail screen covering the active tab, named truthfully
 * (slice 9, D25): Appearance over Transfers reads
 * "Transfers › Appearance", never just "Transfers".
 */
@Composable
private fun shellDetailLabel(route: Route?): String? {
    val detail = shellDetailOf(route) ?: return null
    return when (detail.kind) {
        ShellDetailKind.SETTINGS_SECTION -> detail.title
            ?.let { name ->
                runCatching {
                    com.drdisagree.teledrive.presentation.settings
                        .SettingsSectionType.valueOf(name)
                }.getOrNull()
            }
            ?.let { stringResource(it.titleRes) }
            ?: detail.title
        ShellDetailKind.PREVIEW -> stringResource(Res.string.shell_detail_preview)
        ShellDetailKind.NOTE -> detail.title?.takeIf { it.isNotBlank() }
            ?: stringResource(Res.string.shell_detail_note)
        ShellDetailKind.ALBUM -> detail.title
        ShellDetailKind.DUPLICATES ->
            stringResource(Res.string.shell_detail_duplicates)
        ShellDetailKind.EMPTY_ITEMS ->
            stringResource(Res.string.shell_detail_empty_items)
        ShellDetailKind.EXCLUSIONS -> stringResource(Res.string.settings_exclusions)
        ShellDetailKind.PROXY -> stringResource(Res.string.proxy_title)
    }
}

@Composable
private fun shellTabLabel(tab: ShellTab, folderNames: Map<String, String>): String =
    when (val route = tab.route) {
        is Route.Files -> route.folderId?.let { folderNames[it] }
            ?: stringResource(TopLevelDestination.FILES.labelRes)
        Route.Home -> stringResource(TopLevelDestination.HOME.labelRes)
        Route.Gallery -> stringResource(TopLevelDestination.GALLERY.labelRes)
        Route.Trash -> stringResource(TopLevelDestination.TRASH.labelRes)
        Route.Transfers -> stringResource(TopLevelDestination.TRANSFERS.labelRes)
        Route.Settings -> stringResource(TopLevelDestination.SETTINGS.labelRes)
        Route.Channels -> stringResource(Res.string.common_storage_channels)
        is Route.Collection -> TopLevelDestination.entries
            .firstOrNull { it.name == route.type }
            ?.let { stringResource(it.labelRes) } ?: route.type
        is Route.Search -> stringResource(Res.string.files_search)
        else -> "Tab"
    }

private const val BAR_SLIDE_MS = 450

private const val NAV_READY_TIMEOUT_MS = 5_000L
private const val NAV_READY_POLL_MS = 50L
