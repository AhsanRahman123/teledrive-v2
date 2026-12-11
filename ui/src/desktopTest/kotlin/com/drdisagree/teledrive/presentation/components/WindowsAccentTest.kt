package com.drdisagree.teledrive.presentation.components

import com.drdisagree.teledrive.presentation.theme.windowsAccentAbgrToArgb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Field test problem 8: Follow Windows accent never followed. The
 * Explorer Accent DWORD is ABGR; conversion must swap red/blue and
 * force an opaque alpha (the stored alpha byte is often zero).
 */
class WindowsAccentTest {

    @Test
    fun `abgr dword becomes opaque argb`() {
        // Windows accent blue #0078D4 stored as ABGR 0xFFD47800.
        val abgr = 0xFFD47800.toInt()
        assertEquals(0xFF0078D4.toInt(), windowsAccentAbgrToArgb(abgr))
    }

    @Test
    fun `zero alpha byte is forced opaque`() {
        val abgr = 0x00D47800
        assertEquals(0xFF0078D4.toInt(), windowsAccentAbgrToArgb(abgr))
    }

    @Test
    fun `all-zero dword means no accent`() {
        assertNull(windowsAccentAbgrToArgb(0))
    }
}
