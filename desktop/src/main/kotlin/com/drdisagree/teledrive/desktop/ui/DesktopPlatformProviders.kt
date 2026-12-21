package com.drdisagree.teledrive.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.drdisagree.teledrive.desktop.BuildInfo
import com.drdisagree.teledrive.desktop.files.DesktopFileOpener
import com.drdisagree.teledrive.desktop.files.DesktopFileRevealer
import com.drdisagree.teledrive.presentation.platform.DeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.DeviceOwnerGate
import com.drdisagree.teledrive.presentation.platform.FilePicker
import com.drdisagree.teledrive.presentation.platform.FolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalAppIcon
import com.drdisagree.teledrive.presentation.platform.LocalAppVersion
import com.drdisagree.teledrive.presentation.platform.LocalDeleteConsentLauncher
import com.drdisagree.teledrive.presentation.platform.LocalDeviceOwnerGate
import com.drdisagree.teledrive.presentation.platform.LocalDownloadLocationConfigurable
import com.drdisagree.teledrive.presentation.platform.LocalFilePicker
import com.drdisagree.teledrive.presentation.platform.LocalFileOpener
import com.drdisagree.teledrive.presentation.platform.LocalFileRevealer
import com.drdisagree.teledrive.presentation.platform.LocalFileSharer
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.presentation.platform.LocalFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalInAppFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalInAppMultiFilePicker
import com.drdisagree.teledrive.presentation.platform.LocalNativeFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalMultiFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalInAppMultiFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalNativeMultiFolderPicker
import com.drdisagree.teledrive.presentation.platform.MultiFolderPicker
import com.drdisagree.teledrive.presentation.platform.LocalNativeMultiFilePicker
import com.drdisagree.teledrive.presentation.platform.LocalMultiFilePicker
import com.drdisagree.teledrive.presentation.platform.LocalPermissionRequester
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.LocalPlatformScreens
import com.drdisagree.teledrive.presentation.platform.LocalSystemScreens
import com.drdisagree.teledrive.presentation.platform.LocalTelegramLinkOpener
import com.drdisagree.teledrive.presentation.platform.LocalUpdateNotifier
import com.drdisagree.teledrive.presentation.platform.LocalUrlOpener
import com.drdisagree.teledrive.presentation.platform.UpdateNotifier
import com.drdisagree.teledrive.desktop.notifications.DesktopNotifications
import com.drdisagree.teledrive.presentation.platform.MultiFilePicker
import com.drdisagree.teledrive.presentation.platform.PermissionRequester
import com.drdisagree.teledrive.presentation.platform.PickResult
import com.drdisagree.teledrive.presentation.platform.PlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.SystemScreens
import com.drdisagree.teledrive.presentation.platform.UrlOpener
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.ic_launcher
import org.jetbrains.compose.resources.painterResource
import kotlinx.coroutines.flow.map
import org.koin.compose.koinInject
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.net.URI
import javax.swing.JFileChooser

@Composable
fun ProvideDesktopPlatformActions(content: @Composable () -> Unit) {
    val capabilities = koinInject<PlatformCapabilities>()
    val settingsRepository = koinInject<SettingsRepository>()
    // Parity item 30: the classic pickers follow the "Use Windows native
    // file picker" setting; the explicit variants always use their own.
    val useNativePicker by remember {
        settingsRepository.preferences.map { it.useNativeFilePicker }
    }.collectAsState(initial = false)
    var pendingSinglePick by remember { mutableStateOf<((PickResult) -> Unit)?>(null) }
    var pendingMultiPick by remember { mutableStateOf<((List<String>) -> Unit)?>(null) }
    var pendingFolderPick by remember { mutableStateOf<((PickResult) -> Unit)?>(null) }
    var pendingMultiFolderPick by remember { mutableStateOf<((List<String>) -> Unit)?>(null) }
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
    // Native dialogs run on the AWT event thread, parented to the
    // showing app window, one at a time. They used to run on a raw
    // background thread with a null parent: Swing/AWT dialogs off
    // the EDT can fail to appear at all, and a null-parent dialog
    // can open behind the main window — the "Upload files
    // (Windows) sometimes does nothing" of field test problem 10.
    val nativeFolderPicker = remember {
        FolderPicker { onPicked ->
            showNativeDialogOnce {
                val chooser = JFileChooser().apply {
                    fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                }
                val result = if (
                    chooser.showOpenDialog(showingAppWindow()) ==
                    JFileChooser.APPROVE_OPTION
                ) {
                    PickResult.Picked(chooser.selectedFile.absolutePath)
                } else {
                    PickResult.Canceled
                }
                onPicked(result)
            }
        }
    }
    val nativeMultiFolderPicker = remember {
        MultiFolderPicker { onPicked ->
            showNativeDialogOnce {
                val chooser = JFileChooser().apply {
                    fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                    isMultiSelectionEnabled = true
                }
                val result = if (
                    chooser.showOpenDialog(showingAppWindow()) ==
                    JFileChooser.APPROVE_OPTION
                ) {
                    chooser.selectedFiles.map { it.absolutePath }
                } else {
                    emptyList()
                }
                onPicked(result)
            }
        }
    }
    val nativeFilePicker = remember {
        FilePicker { onPicked ->
            showNativeDialogOnce {
                val dialog = FileDialog(showingAppFrame(), "", FileDialog.LOAD)
                dialog.isVisible = true
                val file = dialog.file
                val result = if (file == null) {
                    PickResult.Canceled
                } else {
                    PickResult.Picked(File(dialog.directory, file).absolutePath)
                }
                onPicked(result)
            }
        }
    }
    val nativeMultiFilePicker = remember {
        MultiFilePicker { onPicked ->
            showNativeDialogOnce {
                val dialog = FileDialog(showingAppFrame(), "", FileDialog.LOAD)
                dialog.isMultipleMode = true
                dialog.isVisible = true
                onPicked(dialog.files.orEmpty().map { it.absolutePath })
            }
        }
    }
    val folderPicker = if (useNativePicker) nativeFolderPicker else inAppFolderPicker
    val multiFolderPicker = if (useNativePicker) nativeMultiFolderPicker else inAppMultiFolderPicker
    val filePicker = if (useNativePicker) nativeFilePicker else inAppFilePicker
    val multiFilePicker = if (useNativePicker) nativeMultiFilePicker else inAppMultiFilePicker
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
    }
}

private val nativeDialogOpen = java.util.concurrent.atomic.AtomicBoolean(false)

/**
 * Runs [block] (a modal native dialog) on the AWT event thread.
 * A second request while one is open is dropped instead of
 * stacking another dialog behind the first.
 */
private fun showNativeDialogOnce(block: () -> Unit) {
    if (!nativeDialogOpen.compareAndSet(false, true)) return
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

private fun pickerStartDirectory(): File =
    System.getProperty("user.home")?.let { File(it) }?.takeIf { it.isDirectory }
        ?: File.listRoots().firstOrNull()
        ?: File("/")
