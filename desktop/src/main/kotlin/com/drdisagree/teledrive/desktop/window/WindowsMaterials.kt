package com.drdisagree.teledrive.desktop.window

import com.drdisagree.teledrive.domain.model.WindowMaterial
import com.sun.jna.Native
import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinReg
import java.awt.Window

/**
 * Windows 11 window background materials (spec Part 11.2): Mica and
 * Acrylic, applied through DWM's system-backdrop attribute. The
 * material shows on the window frame and title bar; the app's client
 * area is painted by Compose as before. On anything older than
 * Windows 11 (build 22000) the call is a no-op — the choice is kept
 * and takes effect if the app ever runs on Windows 11.
 */
internal object WindowsMaterials {

    // DWMWA_SYSTEMBACKDROP_TYPE
    private const val DWMWA_SYSTEMBACKDROP_TYPE = 38

    // DWMSBT values
    private const val BACKDROP_NONE = 1
    private const val BACKDROP_MICA = 2
    private const val BACKDROP_ACRYLIC = 3

    fun apply(window: Window, material: WindowMaterial) {
        if (material == WindowMaterial.NONE && !appliedOnce) return
        if (!isWindows11OrLater()) return
        runCatching {
            val hwnd = WinDef.HWND(Native.getWindowPointer(window))
            val value = when (material) {
                WindowMaterial.NONE -> BACKDROP_NONE
                WindowMaterial.MICA -> BACKDROP_MICA
                WindowMaterial.ACRYLIC -> BACKDROP_ACRYLIC
            }
            DwmApi.INSTANCE.DwmSetWindowAttribute(
                hwnd,
                DWMWA_SYSTEMBACKDROP_TYPE,
                com.sun.jna.ptr.IntByReference(value),
                Int.SIZE_BYTES
            )
            appliedOnce = true
        }
    }

    private var appliedOnce = false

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
