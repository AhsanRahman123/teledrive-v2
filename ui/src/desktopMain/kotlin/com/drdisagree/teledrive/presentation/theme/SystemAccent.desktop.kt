package com.drdisagree.teledrive.presentation.theme

import com.sun.jna.platform.win32.Advapi32Util
import com.sun.jna.platform.win32.WinReg

/**
 * The Windows accent colour, read from the Explorer Accent key.
 *
 * Field test problem 8: this used to read a value named
 * "AccentColor" under Explorer\Accent, which does not exist there —
 * the real values are AccentColorMenu / StartColorMenu (and
 * DWM\AccentColor), so the read always failed and "Follow Windows
 * accent" never followed anything. The stored DWORD is in ABGR
 * order; Compose colours are ARGB, so red and blue swap and the
 * alpha byte (often zero in the registry) is forced opaque.
 */
actual fun systemAccentColorArgb(): Int? {
    if (!System.getProperty("os.name").orEmpty().contains("Windows", ignoreCase = true)) {
        return null
    }
    val candidates = listOf(
        WinReg.HKEY_CURRENT_USER to
            ("Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\Accent" to "AccentColorMenu"),
        WinReg.HKEY_CURRENT_USER to
            ("Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\Accent" to "StartColorMenu"),
        WinReg.HKEY_CURRENT_USER to
            ("Software\\Microsoft\\Windows\\DWM" to "AccentColor")
    )
    for ((root, keyAndValue) in candidates) {
        val (key, value) = keyAndValue
        val abgr = runCatching {
            Advapi32Util.registryGetIntValue(root, key, value)
        }.getOrNull() ?: continue
        windowsAccentAbgrToArgb(abgr)?.let { return it }
    }
    return null
}

/** Windows accent DWORD (ABGR) to Compose ARGB; null when unset. */
internal fun windowsAccentAbgrToArgb(abgr: Int): Int? {
    if (abgr == 0) return null
    val b = (abgr ushr 16) and 0xFF
    val g = (abgr ushr 8) and 0xFF
    val r = abgr and 0xFF
    if (r == 0 && g == 0 && b == 0) return null
    return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
}
