package com.drdisagree.teledrive.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Window
import androidx.compose.ui.graphics.vector.ImageVector
import com.drdisagree.teledrive.domain.model.FileCategory

/**
 * Filled kind icons, always paired with [FileCategory.iconColor]
 * (field test problem 23: monochrome outlined icons could not be
 * told apart by colour).
 */
fun iconFor(category: FileCategory): ImageVector = when (category) {
    FileCategory.IMAGE -> Icons.Filled.Image
    FileCategory.VIDEO -> Icons.Filled.VideoFile
    FileCategory.AUDIO -> Icons.Filled.AudioFile
    FileCategory.DOCUMENT -> Icons.Filled.Description
    FileCategory.ARCHIVE -> Icons.Filled.Archive
    FileCategory.OTHER -> Icons.AutoMirrored.Filled.InsertDriveFile
}

/** Icon for one file, splitting APKs/programs out of OTHER. */
fun iconForFile(name: String, category: FileCategory): ImageVector {
    val ext = name.substringAfterLast('.', "").lowercase()
    return when (ext) {
        "apk", "xapk", "apks" -> Icons.Filled.Android
        "exe", "msi", "bat", "cmd", "com", "scr" -> Icons.Filled.Window
        else -> iconFor(category)
    }
}
