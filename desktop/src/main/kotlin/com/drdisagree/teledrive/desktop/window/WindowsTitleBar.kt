package com.drdisagree.teledrive.desktop.window

import com.sun.jna.Native
import com.sun.jna.Platform
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.ptr.IntByReference
import java.awt.Window

/**
 * Windows keeps the title bar its own colour whatever the app
 * draws: immersive dark mode (attribute 20, 19 before 20H1)
 * only flips light/dark, so his Windows accent colour — orange
 * — sat against the light UI in every windowed frame (2.1.5
 * ghosting verdict). Windows 11 caption attributes colour the
 * bar itself: 35 caption, 36 text, 34 border. Older Windows
 * ignores them silently and keeps the dark-mode behaviour.
 */
object WindowsTitleBar {

    private const val USE_IMMERSIVE_DARK_MODE = 20
    private const val USE_IMMERSIVE_DARK_MODE_LEGACY = 19
    private const val BORDER_COLOR = 34
    private const val CAPTION_COLOR = 35
    private const val TEXT_COLOR = 36

    /** ARGB -> COLORREF (0x00BBGGRR), the DWM colour layout. */
    internal fun colorRef(argb: Long): Int {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return ((b shl 16) or (g shl 8) or r).toInt()
    }

    /**
     * Paint caption, text and border in the app theme's colours
     * so the title bar matches the window under it.
     */
    fun setCaptionColors(window: Window, captionArgb: Long, textArgb: Long) {
        if (!Platform.isWindows()) return
        val pointer = Native.getComponentPointer(window) ?: return
        val hwnd = WinDef.HWND(pointer)
        fun set(attribute: Int, argb: Long) {
            runCatching {
                DwmApi.INSTANCE.DwmSetWindowAttribute(
                    hwnd, attribute,
                    IntByReference(colorRef(argb)), Int.SIZE_BYTES
                )
            }
        }
        set(CAPTION_COLOR, captionArgb)
        set(TEXT_COLOR, textArgb)
        set(BORDER_COLOR, captionArgb)
        window.repaint()
    }

    fun setDark(window: Window, dark: Boolean) {
        if (!Platform.isWindows()) return
        val pointer = Native.getComponentPointer(window) ?: return
        val hwnd = WinDef.HWND(pointer)
        val value = IntByReference(if (dark) 1 else 0)
        val result = DwmApi.INSTANCE.DwmSetWindowAttribute(
            hwnd,
            USE_IMMERSIVE_DARK_MODE,
            value,
            Int.SIZE_BYTES
        )
        if (result != 0) {
            DwmApi.INSTANCE.DwmSetWindowAttribute(
                hwnd,
                USE_IMMERSIVE_DARK_MODE_LEGACY,
                value,
                Int.SIZE_BYTES
            )
        }
        window.repaint()
    }
}
