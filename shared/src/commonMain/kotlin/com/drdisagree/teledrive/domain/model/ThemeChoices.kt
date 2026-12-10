package com.drdisagree.teledrive.domain.model

/** Which dark the app wears when a dark theme is in force (spec Part 11.2). */
enum class DarkStyle {
    DARK,
    DARK_GRAY
}

/** The theme after the system-following choice has been resolved. */
enum class ResolvedTheme {
    LIGHT,
    DARK,
    DARK_GRAY
}

/** Windows 11 window background material (spec Part 11.2); applied on desktop only. */
enum class WindowMaterial {
    NONE,
    MICA,
    ACRYLIC
}

object ThemeResolution {

    /**
     * Resolves the user's theme choice to the concrete theme to render:
     * an explicit choice wins outright; SYSTEM follows the OS, wearing
     * the user's chosen dark style when the OS is dark.
     */
    fun resolve(theme: AppTheme, darkStyle: DarkStyle, systemDark: Boolean): ResolvedTheme =
        when (theme) {
            AppTheme.LIGHT -> ResolvedTheme.LIGHT
            AppTheme.DARK -> ResolvedTheme.DARK
            AppTheme.DARK_GRAY -> ResolvedTheme.DARK_GRAY
            AppTheme.SYSTEM -> if (systemDark) {
                when (darkStyle) {
                    DarkStyle.DARK -> ResolvedTheme.DARK
                    DarkStyle.DARK_GRAY -> ResolvedTheme.DARK_GRAY
                }
            } else {
                ResolvedTheme.LIGHT
            }
        }
}
