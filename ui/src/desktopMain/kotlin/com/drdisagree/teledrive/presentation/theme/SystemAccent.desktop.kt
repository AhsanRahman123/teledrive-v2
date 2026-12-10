package com.drdisagree.teledrive.presentation.theme

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg

/**
 * The Windows accent colour, read from the Explorer Accent key. The
 * stored DWORD is in ABGR order (alpha, blue, green, red); Compose
 * colours are ARGB, so the red and blue bytes swap.
 */
actual fun systemAccentColorArgb(): Int? {
    if (!System.getProperty("os.name").orEmpty().contains("Windows", ignoreCase = true)) {
        return null
    }
    return runCatching {
        val abgr = Advapi32Util.registryGetIntValue(
            WinReg.HKEY_CURRENT_USER,
            "Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\Accent",
            "AccentColor"
        )
        val a = (abgr ushr 24) and 0xFF
        val b = (abgr ushr 16) and 0xFF
        val g = (abgr ushr 8) and 0xFF
        val r = abgr and 0xFF
        (a shl 24) or (r shl 16) or (g shl 8) or b
    }.getOrNull()
}
