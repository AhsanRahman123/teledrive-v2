package com.drdisagree.teledrive.desktop

import com.drdisagree.teledrive.desktop.window.WindowsMaterials
import com.drdisagree.teledrive.presentation.platform.PlatformCapabilities

class DesktopPlatformCapabilities : PlatformCapabilities {

    override val supportsAutoBackup: Boolean = false

    override val requiresPermissions: Boolean = false

    override val supportsPullToRefresh: Boolean = false

    override val supportsAppLock: Boolean = true

    override val appLockUsesPin: Boolean = true

    // DesktopNetworkMonitor cannot report a metered connection, so the
    // Wi-Fi-only toggle would be dead here; hide it instead.
    override val supportsMeteredTransferGate: Boolean = false

    override val supportsScreenCaptureBlocking: Boolean = true

    override val supportsDynamicColor: Boolean = false

    override val supportsSystemAccent: Boolean = true

    override val supportsWindowMaterials: Boolean = true

    // Honest state on older Windows: the row stays, named as
    // unavailable, instead of buttons that do nothing.
    override val windowMaterialsAvailable: Boolean
        get() = WindowsMaterials.isSupported()

    override val supportsInterfaceScale: Boolean = true

    override val supportsPdfEngineChoice: Boolean = true
    override val supportsExplicitPickerChoice: Boolean = true
}
