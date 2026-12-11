package com.drdisagree.teledrive.presentation.platform

import androidx.compose.runtime.staticCompositionLocalOf

interface PlatformCapabilities {

    val supportsAutoBackup: Boolean

    val requiresPermissions: Boolean

    val supportsPullToRefresh: Boolean

    val supportsAppLock: Boolean

    val supportsScreenCaptureBlocking: Boolean

    val supportsDynamicColor: Boolean

    /** Android file manager exposes a fixed touch-first bulk-selection action bar. */
    val supportsTouchSelectionActionBar: Boolean get() = false

    /** Phase 9 (Part 11.2): the OS accent colour can be read and followed. Windows desktop. */
    val supportsSystemAccent: Boolean get() = false

    /** Phase 9 (Part 11.2): Windows 11 window background materials (Mica/Acrylic). */
    val supportsWindowMaterials: Boolean get() = false

    /**
     * The material control exists here but this machine cannot show
     * it (older Windows): Settings names that state instead of
     * offering dead buttons (field test problem 8).
     */
    val windowMaterialsAvailable: Boolean get() = supportsWindowMaterials

    /** Phase 9 (Part 11.2): the interface-scale control applies to this shell. */
    val supportsInterfaceScale: Boolean get() = false

    /** Phase 9 (Part 11.1/11.2): a system default (external) PDF viewer choice exists here. */
    val supportsPdfEngineChoice: Boolean get() = false

    /**
     * Two upload pickers exist (built-in + native Windows), so the create
     * menu offers each explicitly via the ExplicitPickers locals.
     */
    val supportsExplicitPickerChoice: Boolean get() = false

    /** App lock unlocks with an in-app PIN/password instead of a device gate (desktop). */
    val appLockUsesPin: Boolean get() = false

    /** The OS reports metered connections, so a Wi-Fi-only transfer gate can engage. */
    val supportsMeteredTransferGate: Boolean get() = true
}

val LocalPlatformCapabilities = staticCompositionLocalOf<PlatformCapabilities> {
    error("PlatformCapabilities is not provided")
}
