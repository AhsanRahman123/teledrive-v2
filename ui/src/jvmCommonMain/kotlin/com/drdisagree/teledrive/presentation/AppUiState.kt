package com.drdisagree.teledrive.presentation

import com.drdisagree.teledrive.domain.model.AppTheme
import com.drdisagree.teledrive.domain.model.AppLanguage
import com.drdisagree.teledrive.domain.model.AccentLevel
import com.drdisagree.teledrive.domain.model.DarkStyle
import com.drdisagree.teledrive.domain.model.FileIconKind

data class AppUiState(
    val loading: Boolean = true,
    val onboardingComplete: Boolean = false,
    val theme: AppTheme = AppTheme.SYSTEM,
    val darkStyle: DarkStyle = DarkStyle.DARK,
    val accentColorArgb: Int = 0,
    val followSystemAccent: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val dynamicColor: Boolean = true,
    val compactLayout: Boolean = false,
    val locked: Boolean = false,
    /** Salted app-lock PIN hash (desktop); empty when no PIN is set. */
    val appLockPinHash: String = "",
    val accentLevel: AccentLevel = AccentLevel.MEDIUM,
    val showThumbnailPills: Boolean = true,
    val showTransferWidget: Boolean = false,
    val fileIconColors: Map<FileIconKind, Long> = emptyMap()
)
