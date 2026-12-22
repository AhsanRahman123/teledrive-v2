package com.drdisagree.teledrive.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.rememberWindowState
import com.drdisagree.teledrive.desktop.BuildInfo
import com.drdisagree.teledrive.desktop.files.DesktopFileOpener
import com.drdisagree.teledrive.desktop.files.DesktopFileRevealer
import com.drdisagree.teledrive.desktop.notifications.DesktopNotifications
import com.drdisagree.teledrive.domain.model.FilePickerChoice
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.presentation.platform.DeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.DeviceOwnerGate
import com.drdisagree.teledrive.presentation.platform.FilePicker
import com.drdisagree.teledrive.presentation.platform.FolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalAppIcon
import com.drdisagree.teledrive.presentation.platform.LocalAppVersion
import com.drdisagree.teledrive.presentation.platform.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.LocalDeviceOwnerGate
import com.drdisagree.teledrive.presentation.platform.LocalDownloadLocationConfigurable
import com.drdisagree.teledrive.presentation.platform.LocalFileOpener
import com.drdisagree.teledrive.presentation.platform.LocalFilePicker
import com.drdisagree.teledrive.presentation.platform.LocalFilePickerStatus
import com.drdisagree.teledrive.presentation.platform.LocalFileRevealer
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import com.drdisagree.teledrive.presentation.platform.LocalFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalInAppFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalInAppMultiFilePicker
import com.drdisagree.teledrive.presentation.platform.LocalInAppMultiFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalMultiFilePicker
import com.drdisagree.teledrive.presentation.platform.LocalMultiFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalNativeFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalNativeMultiFilePicker
import com.drdisagree.teledrive.presentation.platform.LocalNativeMultiFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalPermissionRequester
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.LocalPlatformScreens
import com.drdisagree.teledrive.presentation.platform.LocalSystemScreens
import com.drdisagree.teledrive.presentation.platform.LocalTelegramLinkOpener
import com.drdisagree.teledrive.presentation.platform.LocalUpdateNotifier
import com.drdisagree.teledrive.presentation.platform.LocalUrlOpener
import com.drdisagree.teledrive.presentation.platform.MultiFilePicker
import com.drdisagree.teledrive.presentation.platform.MultiFolderPicker
import com.drdisagree.teledrive.presentation.platform.PermissionRequester
import com.drdisagree.teledrive.presentation.platform.PickResult
import com.drdisagree.teledrive.presentation.platform.PlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.SystemScreens
import com.drdisagree.teledrive.presentation.platform.UpdateNotifier
import com.drdisagree.teledrive.presentation.platform.UrlOpener
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.ic_launcher
import com.drdisagree.teledrive.resources.picker_arke_bar_file
import com.drdisagree.teledrive.resources.picker_arke_bar_files
import com.drdisagree.teledrive.resources.picker_arke_bar_folder
import com.drdisagree.teledrive.resources.picker_arke_bar_folders
import com.drdisagree.teledrive.resources.picker_arke_bar_title
import com.drdisagree.teledrive.resources.picker_arke_reject_empty
import com.drdisagree.teledrive.resources.picker_arke_reject_not_found
import com.drdisagree.teledrive.resources.picker_arke_reject_too_many
import com.drdisagree.teledrive.resources.picker_arke_reject_unavailable
import com.drdisagree.teledrive.resources.picker_arke_reject_wrong_extension
import com.drdisagree.teledrive.resources.picker_arke_reject_wrong_type
import com.drdisagree.teledrive.resources.picker_arke_use_selected
import com.drdisagree.teledrive.resources.picker_notice_arke_not_installed
import com.drdisagree.teledrive.resources.picker_notice_arke_not_installed_title
import com.drdisagree.teledrive.resources.picker_notice_get_arke
import com.drdisagree.teledrive.resources.picker_notice_get_rustyfiles
import com.drdisagree.teledrive.resources.picker_notice_rustyfiles_broken
import com.drdisagree.teledrive.resources.picker_notice_rustyfiles_broken_title
import com.drdisagree.teledrive.resources.picker_notice_rustyfiles_not_installed
import com.drdisagree.teledrive.resources.picker_notice_rustyfiles_not_installed_title
import com.drdisagree.teledrive.resources.picker_notice_rustyfiles_off
import com.drdisagree.teledrive.resources.picker_notice_rustyfiles_off_title
import com.drdisagree.teledrive.resources.picker_notice_save_name
import com.drdisagree.teledrive.resources.picker_notice_save_name_title
import com.drdisagree.teledrive.resources.picker_notice_use_ours
import com.drdisagree.teledrive.resources.picker_notice_use_windows
import com.drdisagree.teledrive.resources.picker_notice_windows_unavailable
import com.drdisagree.teledrive.resources.picker_notice_windows_unavailable_title
import com.drdisagree.teledrive.resources.picker_status_arke_found
import com.drdisagree.teledrive.resources.picker_status_arke_not_installed
import com.drdisagree.teledrive.resources.picker_status_rustyfiles_broken
import com.drdisagree.teledrive.resources.picker_status_rustyfiles_not_installed
import com.drdisagree.teledrive.resources.picker_status_rustyfiles_off
import com.drdisagree.teledrive.resources.picker_status_rustyfiles_on
import com.drdisagree.teledrive.resources.common_cancel
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlin.coroutines.resume

/** One pick waiting on a route, notice, or Arke confirm. */
private class PendingPick(
    val request: PickerRequest,
    val onResult: (List<String>) -> Unit
)

private class ArkeConfirm(
    val exePath: String,
    val pending: PendingPick,
    val error: ArkeValidation.Rejected? = null
)

@Composable
fun ProvideDesktopPlatformActions(content: @Composable () -> Unit) {
    val capabilities = koinInject<PlatformCapabilities>()
    val settingsRepository = koinInject<SettingsRepository>()
    val scope = rememberCoroutineScope()
    // Picker choice (2.1.10): Ours / Windows / RustyFiles /
    // Arke, for file AND folder picking everywhere. Ours is
    // the default and the fallback that is never removed.
    val pickerChoice by remember {
        settingsRepository.preferences.map { it.filePickerChoice }
    }.collectAsState(initial = FilePickerChoice.OURS)
    var detection by remember {
        mutableStateOf<Pair<RustyFilesState, ArkeState>?>(null)
    }
    LaunchedEffect(pickerChoice) {
        // Re-detect while composed (G4): installing Arke /
        // RustyFiles with Settings open must update the status
        // label without a choice change. Registry/file checks
        // only, every 30 s; routePick still detects live.
        while (true) {
            detection = withContext(Dispatchers.IO) {
                DesktopPickerDetection.rustyFilesState() to
                    DesktopPickerDetection.arkeState()
            }
            kotlinx.coroutines.delay(30_000L)
        }
    }
    val pickerStatus: Map<FilePickerChoice, String> =
        detection?.let { (rusty, arke) ->
            mapOf(
                FilePickerChoice.RUSTYFILES to stringResource(
                    when (rusty) {
                        RustyFilesState.REPLACEMENT_ON ->
                            Res.string.picker_status_rustyfiles_on
                        RustyFilesState.REPLACEMENT_OFF ->
                            Res.string.picker_status_rustyfiles_off
                        RustyFilesState.REPLACEMENT_BROKEN ->
                            Res.string.picker_status_rustyfiles_broken
                        RustyFilesState.NOT_INSTALLED ->
                            Res.string.picker_status_rustyfiles_not_installed
                    }
                ),
                FilePickerChoice.ARKE to if (arke.exePath != null) {
                    stringResource(
                        Res.string.picker_status_arke_found, arke.exePath
                    )
                } else {
                    stringResource(
                        Res.string.picker_status_arke_not_installed
                    )
                }
            )
        }.orEmpty()

    var pendingSinglePick by remember { mutableStateOf<((PickResult) -> Unit)?>(null) }
    var pendingMultiPick by remember { mutableStateOf<((List<String>) -> Unit)?>(null) }
    var pendingFolderPick by remember { mutableStateOf<((PickResult) -> Unit)?>(null) }
    var pendingMultiFolderPick by remember { mutableStateOf<((List<String>) -> Unit)?>(null) }
    // A fallback notice waiting for his word: the pick behind
    // it proceeds only as he chooses, never silently.
    var noticePick by remember {
        mutableStateOf<Pair<PickerNotice, PendingPick>?>(null)
    }
    var arkeConfirm by remember { mutableStateOf<ArkeConfirm?>(null) }

    // Slot displacement answers the displaced caller (G3): a
    // second pick overwriting noticePick/arkeConfirm used to
    // hang the first caller forever. Same-pending reassign
    // (Arke error retry) never answers.
    fun replaceNoticePick(next: Pair<PickerNotice, PendingPick>?) {
        val old = noticePick
        if (old != null && pickerPendingDisplaced(old.second, next?.second)) {
            old.second.onResult(emptyList())
        }
        noticePick = next
    }

    fun replaceArkeConfirm(next: ArkeConfirm?) {
        val old = arkeConfirm
        if (old != null && pickerPendingDisplaced(old.pending, next?.pending)) {
            old.pending.onResult(emptyList())
        }
        arkeConfirm = next
    }

    // A new pick request while one is open answers the old caller
    // with Canceled instead of silently replacing its callback
    // (that caller waited forever and its surface looked dead).
    val inAppFilePicker = remember {
        FilePicker { onPicked ->
            pendingSinglePick?.invoke(PickResult.Canceled)
            pendingSinglePick = onPicked
        }
    }
    val inAppMultiFilePicker = remember {
        MultiFilePicker { onPicked ->
            pendingMultiPick?.invoke(emptyList())
            pendingMultiPick = onPicked
        }
    }
    val inAppFolderPicker = remember {
        FolderPicker { onPicked ->
            pendingFolderPick?.invoke(PickResult.Canceled)
            pendingFolderPick = onPicked
        }
    }
    val inAppMultiFolderPicker = remember {
        MultiFolderPicker { onPicked ->
            pendingMultiFolderPick?.invoke(emptyList())
            pendingMultiFolderPick = onPicked
        }
    }
    val urlOpener = remember {
        UrlOpener { url ->
            runCatching { Desktop.getDesktop().browse(URI(url)) }
        }
    }

    fun openInApp(pending: PendingPick) {
        when {
            pending.request.kind == PickerKind.FILES &&
                pending.request.multiSelect ->
                inAppMultiFilePicker.pick(pending.onResult)
            pending.request.kind == PickerKind.FILES ->
                inAppFilePicker.pick { result ->
                    pending.onResult(
                        if (result is PickResult.Picked) {
                            listOf(result.path)
                        } else {
                            emptyList()
                        }
                    )
                }
            pending.request.multiSelect ->
                inAppMultiFolderPicker.pickMultiple(pending.onResult)
            else -> inAppFolderPicker.pick { result ->
                pending.onResult(
                    if (result is PickResult.Picked) {
                        listOf(result.path)
                    } else {
                        emptyList()
                    }
                )
            }
        }
    }

    fun openWindowsDialog(pending: PendingPick) {
        showNativeDialogOnce(
            onBusy = {
                // A native dialog is already open: answer this
                // caller (cancelled) instead of dropping it
                // into a hang (G3).
                pending.onResult(emptyList())
            }
        ) {
            val result = runCatching {
                windowsDialogPick(pending.request)
            }.getOrNull()
            if (result == null) {
                // The Windows dialog could not run at all
                // (including a throwing AWT dialog, G3): our
                // picker, with a notice, never silent/hung.
                replaceNoticePick(
                    PickerNotice.WINDOWS_DIALOG_UNAVAILABLE to pending
                )
            } else {
                pending.onResult(result)
            }
        }
    }

    fun openArke(pending: PendingPick, exePath: String) {
        scope.launch(Dispatchers.IO) {
            ArkeApiClient.openFolder(
                exePath,
                PickerMemory.lastDirectory() ?: pickerStartDirectory()
            )
        }
        replaceArkeConfirm(ArkeConfirm(exePath, pending))
    }

    fun actOnRoute(route: PickerRoute, pending: PendingPick) {
        if (route.notice != PickerNotice.NONE) {
            replaceNoticePick(route.notice to pending)
            return
        }
        when (route.kind) {
            PickerRouteKind.OURS -> openInApp(pending)
            PickerRouteKind.WINDOWS_DIALOG -> openWindowsDialog(pending)
            PickerRouteKind.ARKE_CONFIRM ->
                openArke(pending, route.arkeExePath.orEmpty())
        }
    }

    // Every classic pick and the lyrics router go through
    // here: read the current choice, detect live state off
    // the UI thread, decide the route, act.
    fun routePick(request: PickerRequest, onResult: (List<String>) -> Unit) {
        val pending = PendingPick(request, onResult)
        scope.launch {
            val route = withContext(Dispatchers.IO) {
                val choice = settingsRepository.preferences
                    .first().filePickerChoice
                decidePickerRoute(
                    choice = choice,
                    request = request,
                    rustyFiles = DesktopPickerDetection.rustyFilesState(),
                    arke = DesktopPickerDetection.arkeState()
                )
            }
            actOnRoute(route, pending)
        }
    }

    val filePicker = remember {
        FilePicker { onPicked ->
            routePick(PickerRequest(PickerKind.FILES, false)) { paths ->
                onPicked(
                    paths.firstOrNull()
                        ?.let { PickResult.Picked(it) }
                        ?: PickResult.Canceled
                )
            }
        }
    }
    val multiFilePicker = remember {
        MultiFilePicker { onPicked ->
            routePick(PickerRequest(PickerKind.FILES, true), onPicked)
        }
    }
    val folderPicker = remember {
        FolderPicker { onPicked ->
            routePick(PickerRequest(PickerKind.FOLDERS, false)) { paths ->
                onPicked(
                    paths.firstOrNull()
                        ?.let { PickResult.Picked(it) }
                        ?: PickResult.Canceled
                )
            }
        }
    }
    val multiFolderPicker = remember {
        MultiFolderPicker { onPicked ->
            routePick(PickerRequest(PickerKind.FOLDERS, true), onPicked)
        }
    }
    // Explicit (Windows) entries: the real Windows dialog
    // directly — folder through IFileDialog FOS_PICKFOLDERS,
    // so RustyFiles replacement intercepts it too.
    val nativeFolderPicker = remember {
        FolderPicker { onPicked ->
            openWindowsDialog(
                PendingPick(PickerRequest(PickerKind.FOLDERS, false)) { paths ->
                    onPicked(
                        paths.firstOrNull()
                            ?.let { PickResult.Picked(it) }
                            ?: PickResult.Canceled
                    )
                }
            )
        }
    }
    val nativeMultiFolderPicker = remember {
        MultiFolderPicker { onPicked ->
            openWindowsDialog(
                PendingPick(PickerRequest(PickerKind.FOLDERS, true), onPicked)
            )
        }
    }
    val nativeFilePicker = remember {
        FilePicker { onPicked ->
            openWindowsDialog(
                PendingPick(PickerRequest(PickerKind.FILES, false)) { paths ->
                    onPicked(
                        paths.firstOrNull()
                            ?.let { PickResult.Picked(it) }
                            ?: PickResult.Canceled
                    )
                }
            )
        }
    }
    val nativeMultiFilePicker = remember {
        MultiFilePicker { onPicked ->
            openWindowsDialog(
                PendingPick(PickerRequest(PickerKind.FILES, true), onPicked)
            )
        }
    }
    val pickerRouter = remember {
        DesktopPickerRouter { request ->
            suspendCancellableCoroutine { continuation ->
                routePick(request) { paths ->
                    if (continuation.isActive) {
                        continuation.resume(paths)
                    }
                }
            }
        }
    }
    // Share copies the files to the clipboard as a file list, ready to
    // paste into Explorer or another app (see DesktopFileSharer).
    val fileSharer = remember { DesktopFileSharer() }
    val desktopNotifications = koinInject<DesktopNotifications>()
    val updateNotifier = remember(desktopNotifications) {
        UpdateNotifier { title, message ->
            desktopNotifications.notifyUpdate(title, message)
        }
    }
    val deleteConsentLauncher = remember {
        DeleteConsentLauncher { _, onResult -> onResult(true) }
    }
    val fileRevealer = remember { DesktopFileRevealer() }
    val fileOpener = remember { DesktopFileOpener() }
    val telegramLinkOpener = remember { DesktopTelegramLinkOpener() }
    val permissionRequester = remember {
        PermissionRequester { _, onDone -> onDone() }
    }
    val systemScreens = remember {
        object : SystemScreens {
            override fun openAppSettings() = Unit
            override fun openAllFilesAccess() = Unit
            override fun openBatteryOptimization() = Unit
        }
    }
    val deviceOwnerGate = remember {
        DeviceOwnerGate { _, _, _, onConfirmed -> onConfirmed() }
    }

    val appIcon: @Composable (Modifier) -> Unit = { modifier ->
        Image(
            painter = painterResource(Res.drawable.ic_launcher),
            contentDescription = null,
            modifier = modifier
        )
    }

    CompositionLocalProvider(
        LocalAppIcon provides appIcon,
        LocalUrlOpener provides urlOpener,
        LocalTelegramLinkOpener provides telegramLinkOpener,
        LocalFolderPicker provides folderPicker,
        LocalFilePicker provides filePicker,
        LocalMultiFilePicker provides multiFilePicker,
        LocalInAppMultiFilePicker provides inAppMultiFilePicker,
        LocalInAppFolderPicker provides inAppFolderPicker,
        LocalNativeMultiFilePicker provides nativeMultiFilePicker,
        LocalNativeFolderPicker provides nativeFolderPicker,
        LocalMultiFolderPicker provides multiFolderPicker,
        LocalInAppMultiFolderPicker provides inAppMultiFolderPicker,
        LocalNativeMultiFolderPicker provides nativeMultiFolderPicker,
        LocalFilePickerStatus provides pickerStatus,
        LocalDesktopPickerRouter provides pickerRouter,
        LocalFileSharer provides fileSharer,
        LocalUpdateNotifier provides updateNotifier,
        LocalDeleteConsentLauncher provides deleteConsentLauncher,
        LocalPermissionRequester provides permissionRequester,
        LocalSystemScreens provides systemScreens,
        LocalDeviceOwnerGate provides deviceOwnerGate,
        LocalAppVersion provides BuildInfo.VERSION,
        LocalDownloadLocationConfigurable provides true,
        LocalPlatformScreens provides DesktopPlatformScreens,
        LocalFileRevealer provides fileRevealer,
        LocalFileOpener provides fileOpener,
        LocalPlatformCapabilities provides capabilities
    ) {
        content()

        pendingSinglePick?.let { onPicked ->
            DesktopUploadPickerDialog(
                mode = DesktopPickerMode.FILES,
                multiSelect = false,
                initialDirectory = pickerStartDirectory(),
                onPicked = { files ->
                    pendingSinglePick = null
                    val file = files.firstOrNull()
                    onPicked(
                        if (file == null) PickResult.Canceled
                        else PickResult.Picked(file.absolutePath)
                    )
                },
                onCancel = {
                    pendingSinglePick = null
                    onPicked(PickResult.Canceled)
                }
            )
        }
        pendingMultiPick?.let { onPicked ->
            DesktopUploadPickerDialog(
                mode = DesktopPickerMode.FILES,
                multiSelect = true,
                initialDirectory = pickerStartDirectory(),
                onPicked = { files ->
                    pendingMultiPick = null
                    onPicked(files.map { it.absolutePath })
                },
                onCancel = {
                    pendingMultiPick = null
                    onPicked(emptyList())
                }
            )
        }
        pendingFolderPick?.let { onPicked ->
            DesktopUploadPickerDialog(
                mode = DesktopPickerMode.FOLDER,
                multiSelect = false,
                initialDirectory = pickerStartDirectory(),
                onPicked = { files ->
                    pendingFolderPick = null
                    val folder = files.firstOrNull()
                    onPicked(
                        if (folder == null) PickResult.Canceled
                        else PickResult.Picked(folder.absolutePath)
                    )
                },
                onCancel = {
                    pendingFolderPick = null
                    onPicked(PickResult.Canceled)
                }
            )
        }
        pendingMultiFolderPick?.let { onPicked ->
            DesktopUploadPickerDialog(
                mode = DesktopPickerMode.FOLDER,
                multiSelect = true,
                initialDirectory = pickerStartDirectory(),
                onPicked = { folders ->
                    pendingMultiFolderPick = null
                    onPicked(folders.map { it.absolutePath })
                },
                onCancel = {
                    pendingMultiFolderPick = null
                    onPicked(emptyList())
                }
            )
        }

        noticePick?.let { (notice, pending) ->
            PickerNoticeDialog(
                notice = notice,
                onUseOurs = {
                    noticePick = null
                    openInApp(pending)
                },
                onUseWindows = {
                    noticePick = null
                    openWindowsDialog(pending)
                },
                onGetApp = { url -> urlOpener.open(url) },
                onCancel = {
                    noticePick = null
                    pending.onResult(emptyList())
                }
            )
        }

        arkeConfirm?.let { confirm ->
            Window(
                onCloseRequest = {
                    arkeConfirm = null
                    confirm.pending.onResult(emptyList())
                },
                title = stringResource(Res.string.picker_arke_bar_title),
                alwaysOnTop = true,
                state = rememberWindowState(width = 440.dp, height = 220.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        stringResource(
                            when {
                                confirm.pending.request.kind ==
                                    PickerKind.FILES &&
                                    confirm.pending.request.multiSelect ->
                                    Res.string.picker_arke_bar_files
                                confirm.pending.request.kind ==
                                    PickerKind.FILES ->
                                    Res.string.picker_arke_bar_file
                                confirm.pending.request.multiSelect ->
                                    Res.string.picker_arke_bar_folders
                                else -> Res.string.picker_arke_bar_folder
                            }
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    confirm.error?.let { error ->
                        Text(
                            arkeRejectText(error),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = {
                            arkeConfirm = null
                            confirm.pending.onResult(emptyList())
                        }) {
                            Text(stringResource(Res.string.common_cancel))
                        }
                        Button(onClick = {
                            scope.launch {
                                val validation = withContext(Dispatchers.IO) {
                                    val state = ArkeApiClient.state(
                                        confirm.exePath
                                    ) ?: return@withContext ArkeValidation.Rejected(
                                        ArkeRejectReason.ARKE_UNAVAILABLE
                                    )
                                    validateArkeSelection(
                                        state = state,
                                        request = confirm.pending.request,
                                        exists = { File(it).exists() },
                                        isDirectory = {
                                            File(it).isDirectory
                                        }
                                    )
                                }
                                when (validation) {
                                    is ArkeValidation.Accepted -> {
                                        arkeConfirm = null
                                        rememberPickerDirectory(
                                            validation.paths
                                        )
                                        confirm.pending.onResult(
                                            validation.paths
                                        )
                                    }
                                    is ArkeValidation.Rejected ->
                                        arkeConfirm = ArkeConfirm(
                                            confirm.exePath,
                                            confirm.pending,
                                            validation
                                        )
                                }
                            }
                        }) {
                            Text(
                                stringResource(
                                    Res.string.picker_arke_use_selected
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun arkeRejectText(error: ArkeValidation.Rejected): String {
    val offending = error.offending.joinToString(", ")
    return when (error.reason) {
        ArkeRejectReason.EMPTY_SELECTION ->
            stringResource(Res.string.picker_arke_reject_empty)
        ArkeRejectReason.TOO_MANY ->
            stringResource(Res.string.picker_arke_reject_too_many)
        ArkeRejectReason.WRONG_TYPE -> stringResource(
            Res.string.picker_arke_reject_wrong_type, offending
        )
        ArkeRejectReason.NOT_FOUND -> stringResource(
            Res.string.picker_arke_reject_not_found, offending
        )
        ArkeRejectReason.WRONG_EXTENSION -> stringResource(
            Res.string.picker_arke_reject_wrong_extension, offending
        )
        ArkeRejectReason.ARKE_UNAVAILABLE ->
            stringResource(Res.string.picker_arke_reject_unavailable)
    }
}

/**
 * The never-silent fallback notice: what is missing, the
 * exact switch or official install page, and his choice of
 * how this pick proceeds. Missing app never blocks picking.
 */
@Composable
private fun PickerNoticeDialog(
    notice: PickerNotice,
    onUseOurs: () -> Unit,
    onUseWindows: () -> Unit,
    onGetApp: (String) -> Unit,
    onCancel: () -> Unit
) {
    val title = stringResource(
        when (notice) {
            PickerNotice.RUSTYFILES_NOT_INSTALLED ->
                Res.string.picker_notice_rustyfiles_not_installed_title
            PickerNotice.RUSTYFILES_REPLACEMENT_OFF ->
                Res.string.picker_notice_rustyfiles_off_title
            PickerNotice.RUSTYFILES_REPLACEMENT_BROKEN ->
                Res.string.picker_notice_rustyfiles_broken_title
            PickerNotice.ARKE_NOT_INSTALLED ->
                Res.string.picker_notice_arke_not_installed_title
            PickerNotice.SAVE_NAME_NEEDS_WINDOWS ->
                Res.string.picker_notice_save_name_title
            PickerNotice.WINDOWS_DIALOG_UNAVAILABLE ->
                Res.string.picker_notice_windows_unavailable_title
            PickerNotice.NONE ->
                Res.string.picker_notice_windows_unavailable_title
        }
    )
    val body = stringResource(
        when (notice) {
            PickerNotice.RUSTYFILES_NOT_INSTALLED ->
                Res.string.picker_notice_rustyfiles_not_installed
            PickerNotice.RUSTYFILES_REPLACEMENT_OFF ->
                Res.string.picker_notice_rustyfiles_off
            PickerNotice.RUSTYFILES_REPLACEMENT_BROKEN ->
                Res.string.picker_notice_rustyfiles_broken
            PickerNotice.ARKE_NOT_INSTALLED ->
                Res.string.picker_notice_arke_not_installed
            PickerNotice.SAVE_NAME_NEEDS_WINDOWS ->
                Res.string.picker_notice_save_name
            PickerNotice.WINDOWS_DIALOG_UNAVAILABLE ->
                Res.string.picker_notice_windows_unavailable
            PickerNotice.NONE ->
                Res.string.picker_notice_windows_unavailable
        }
    )
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            when (notice) {
                PickerNotice.RUSTYFILES_REPLACEMENT_OFF,
                PickerNotice.SAVE_NAME_NEEDS_WINDOWS -> Button(
                    onClick = onUseWindows
                ) {
                    Text(stringResource(Res.string.picker_notice_use_windows))
                }
                else -> Button(onClick = onUseOurs) {
                    Text(stringResource(Res.string.picker_notice_use_ours))
                }
            }
        },
        dismissButton = {
            Row {
                when (notice) {
                    PickerNotice.RUSTYFILES_NOT_INSTALLED -> TextButton(
                        onClick = { onGetApp(RUSTYFILES_RELEASES_URL) }
                    ) {
                        Text(
                            stringResource(
                                Res.string.picker_notice_get_rustyfiles
                            )
                        )
                    }
                    PickerNotice.ARKE_NOT_INSTALLED -> TextButton(
                        onClick = { onGetApp(ARKE_RELEASES_URL) }
                    ) {
                        Text(
                            stringResource(Res.string.picker_notice_get_arke)
                        )
                    }
                    PickerNotice.RUSTYFILES_REPLACEMENT_OFF,
                    PickerNotice.RUSTYFILES_REPLACEMENT_BROKEN ->
                        TextButton(onClick = onUseOurs) {
                            Text(
                                stringResource(
                                    Res.string.picker_notice_use_ours
                                )
                            )
                        }
                    else -> Unit
                }
                TextButton(onClick = onCancel) {
                    Text(stringResource(Res.string.common_cancel))
                }
            }
        }
    )
}

private val nativeDialogOpen = java.util.concurrent.atomic.AtomicBoolean(false)

/**
 * Runs [block] (a modal native dialog) on the AWT event thread.
 * A second request while one is open is dropped instead of
 * stacking another dialog behind the first.
 */
private fun showNativeDialogOnce(
    onBusy: () -> Unit = {},
    block: () -> Unit
) {
    if (!nativeDialogOpen.compareAndSet(false, true)) {
        onBusy()
        return
    }
    javax.swing.SwingUtilities.invokeLater {
        try {
            block()
        } finally {
            nativeDialogOpen.set(false)
        }
    }
}

private fun showingAppWindow(): java.awt.Window? =
    java.awt.Window.getWindows().firstOrNull { it.isShowing && it.isDisplayable }

private fun showingAppFrame(): Frame? =
    showingAppWindow() as? Frame
        ?: java.awt.Window.getWindows().filterIsInstance<Frame>()
            .firstOrNull { it.isShowing }

/**
 * One Windows-dialog pick on the AWT event thread (2.1.12):
 * folders AND files AND save-name through the real COM
 * IFileOpenDialog/IFileSaveDialog, so RustyFiles' Open/Save
 * replacement intercepts every one. The AWT dialog is only
 * the fallback when COM cannot run at all (null) — never
 * after a cancel (empty). Null means no dialog could run;
 * empty means cancelled. The picked folder is remembered
 * after every native pick.
 */
private fun windowsDialogPick(request: PickerRequest): List<String>? {
    val startDirectory = PickerMemory.lastDirectory()
        ?: pickerStartDirectory()
    val comResult = when {
        request.kind == PickerKind.FOLDERS ->
            WindowsFolderDialog.pickFolders(
                owner = showingAppWindow(),
                multiSelect = request.multiSelect,
                startDirectory = startDirectory
            )
        request.saveName -> WindowsFolderDialog.saveFile(
            owner = showingAppWindow(),
            extensions = request.extensions,
            startDirectory = startDirectory
        )
        else -> WindowsFolderDialog.pickFiles(
            owner = showingAppWindow(),
            multiSelect = request.multiSelect,
            extensions = request.extensions,
            startDirectory = startDirectory
        )
    }
    if (comResult != null) {
        rememberPickerDirectory(comResult)
        return comResult
    }
    // COM unavailable only: AWT fallback.
    if (request.kind == PickerKind.FOLDERS) return null
    val dialog = FileDialog(
        showingAppFrame(),
        "",
        if (request.saveName) FileDialog.SAVE else FileDialog.LOAD
    )
    if (request.multiSelect && !request.saveName) {
        dialog.isMultipleMode = true
    }
    if (request.extensions.isNotEmpty()) {
        dialog.filenameFilter = java.io.FilenameFilter { _, name ->
            name.substringAfterLast('.', "").lowercase() in
                request.extensions
        }
    }
    dialog.directory = startDirectory.absolutePath
    dialog.isVisible = true
    val awtResult = if (request.multiSelect && !request.saveName) {
        dialog.files.orEmpty().map { it.absolutePath }
    } else {
        val file = dialog.file ?: return emptyList()
        listOf(File(dialog.directory, file).absolutePath)
    }
    rememberPickerDirectory(awtResult)
    return awtResult
}

/** PickerMemory write after a native pick (2.1.12). */
private fun rememberPickerDirectory(paths: List<String>) {
    val first = paths.firstOrNull() ?: return
    val file = File(first)
    val directory = if (file.isDirectory) file else file.parentFile
    directory?.takeIf { it.isDirectory }
        ?.let { PickerMemory.remember(it) }
}

private fun pickerStartDirectory(): File =
    System.getProperty("user.home")?.let { File(it) }?.takeIf { it.isDirectory }
        ?: File.listRoots().firstOrNull()
        ?: File("/")
