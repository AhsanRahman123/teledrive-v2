package com.drdisagree.teledrive.desktop.window

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.domain.model.WindowMaterial
import com.sun.jna.Native
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinReg
import java.awt.Window

/** What actually happened when a window material was requested. */
internal enum class WindowMaterialResult {
    APPLIED,
    /** Not Windows 11 (build 22000+): DWM has no system backdrop. */
    UNSUPPORTED_WINDOWS,
    /** DWM refused the attribute; the HRESULT is logged. */
    FAILED
}

/**
 * Windows 11 window background materials (spec Part 11.2): Mica and
 * Acrylic through DWM's system-backdrop attribute.
 *
 * Field test problem 8: cycling None/Mica/Acrylic changed nothing
 * visible. Two causes: the HRESULT was never checked, and the frame
 * was never extended into the client area, so DWM had no surface to
 * paint the backdrop on beyond the title bar. Applying now sets the
 * backdrop AND extends the frame over the whole client area
 * (margins of -1); choosing None restores both. The app's own
 * surfaces stay opaque, so the material shows on the frame/title
 * bar and wherever the shell background is translucent — it is not
 * a full-window glass effect, and Settings says so.
 */
internal object WindowsMaterials {

    private const val TAG = "WindowsMaterials"

    // DWMWA_SYSTEMBACKDROP_TYPE
    private const val DWMWA_SYSTEMBACKDROP_TYPE = 38

    // DWMSBT values
    private const val BACKDROP_NONE = 1
    private const val BACKDROP_MICA = 2
    private const val BACKDROP_ACRYLIC = 3

    /** True when this machine can show Mica/Acrylic at all. */
    fun isSupported(): Boolean = isWindows11OrLater()

    fun apply(window: Window, material: WindowMaterial): WindowMaterialResult {
        if (!isWindows11OrLater()) return WindowMaterialResult.UNSUPPORTED_WINDOWS
        return runCatching {
            val hwnd = WinDef.HWND(Native.getWindowPointer(window))
            val value = when (material) {
                WindowMaterial.NONE -> BACKDROP_NONE
                WindowMaterial.MICA -> BACKDROP_MICA
                WindowMaterial.ACRYLIC -> BACKDROP_ACRYLIC
            }
            val backdropHr = DwmApi.INSTANCE.DwmSetWindowAttribute(
                hwnd,
                DWMWA_SYSTEMBACKDROP_TYPE,
                com.sun.jna.ptr.IntByReference(value),
                Int.SIZE_BYTES
            )
            // -1 margins: the glass frame covers the whole window,
            // which is what lets the backdrop render. None restores
            // the ordinary frame.
            val extend = if (material == WindowMaterial.NONE) 0 else -1
            val frameHr = DwmApi.INSTANCE.DwmExtendFrameIntoClientArea(
                hwnd,
                DwmApi.Margins(extend, extend, extend, extend)
            )
            if (backdropHr != 0 || frameHr != 0) {
                SafeLog.w(
                    TAG,
                    "Material $material refused: backdropHr=$backdropHr frameHr=$frameHr"
                )
                WindowMaterialResult.FAILED
            } else {
                WindowMaterialResult.APPLIED
            }
        }.onFailure { SafeLog.w(TAG, "Material $material failed", it) }
            .getOrDefault(WindowMaterialResult.FAILED)
    }

    private fun isWindows11OrLater(): Boolean {
        if (!System.getProperty("os.name").orEmpty().contains("Windows", ignoreCase = true)) {
            return false
        }
        val build = runCatching {
            Advapi32Util.registryGetStringValue(
                WinReg.HKEY_LOCAL_MACHINE,
                "SOFTWARE\\Microsoft\\Windows NT\\CurrentVersion",
                "CurrentBuildNumber"
            ).toInt()
        }.getOrDefault(0)
        return build >= 22000
    }
}
