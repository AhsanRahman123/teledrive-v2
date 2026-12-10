package com.drdisagree.teledrive.domain.model

import org.junit.Test
import org.junit.Assert.assertEquals

/** Spec Part 11.2: theme resolution, including the system-following dark style. */
class ThemeResolutionTest {

    @Test
    fun explicitChoicesWinOutright() {
        assertEquals(
            ResolvedTheme.LIGHT,
            ThemeResolution.resolve(AppTheme.LIGHT, DarkStyle.DARK_GRAY, systemDark = true)
        )
        assertEquals(
            ResolvedTheme.DARK,
            ThemeResolution.resolve(AppTheme.DARK, DarkStyle.DARK_GRAY, systemDark = false)
        )
        assertEquals(
            ResolvedTheme.DARK_GRAY,
            ThemeResolution.resolve(AppTheme.DARK_GRAY, DarkStyle.DARK, systemDark = false)
        )
    }

    @Test
    fun systemFollowsTheOsAndWearsTheChosenDarkStyle() {
        assertEquals(
            ResolvedTheme.LIGHT,
            ThemeResolution.resolve(AppTheme.SYSTEM, DarkStyle.DARK_GRAY, systemDark = false)
        )
        assertEquals(
            ResolvedTheme.DARK,
            ThemeResolution.resolve(AppTheme.SYSTEM, DarkStyle.DARK, systemDark = true)
        )
        assertEquals(
            ResolvedTheme.DARK_GRAY,
            ThemeResolution.resolve(AppTheme.SYSTEM, DarkStyle.DARK_GRAY, systemDark = true)
        )
    }
}
