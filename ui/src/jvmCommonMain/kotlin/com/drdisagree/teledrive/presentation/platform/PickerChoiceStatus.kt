package com.drdisagree.teledrive.presentation.platform

import androidx.compose.runtime.staticCompositionLocalOf
import com.drdisagree.teledrive.domain.model.FilePickerChoice

/**
 * Live one-line state per picker choice for the settings
 * row (RustyFiles replacement on/off/not installed, Arke
 * found/not installed), provided by desktop detection.
 * Empty on platforms without the choice; the settings row
 * then shows only the static descriptions.
 */
val LocalFilePickerStatus =
    staticCompositionLocalOf<Map<FilePickerChoice, String>> { emptyMap() }
