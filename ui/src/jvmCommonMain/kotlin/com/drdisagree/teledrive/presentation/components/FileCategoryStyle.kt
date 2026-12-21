package com.drdisagree.teledrive.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import org.jetbrains.compose.resources.stringResource
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_category_archives
import com.drdisagree.teledrive.resources.common_category_audio
import com.drdisagree.teledrive.resources.common_category_documents
import com.drdisagree.teledrive.resources.common_category_other
import com.drdisagree.teledrive.resources.common_category_photos
import com.drdisagree.teledrive.resources.common_category_videos
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.FileIconKind
import com.drdisagree.teledrive.presentation.theme.ChartPalette
import com.drdisagree.teledrive.presentation.theme.harmonizedWithPrimary

@Composable
fun FileCategory.label(): String = stringResource(
    when (this) {
        FileCategory.IMAGE -> Res.string.common_category_photos
        FileCategory.VIDEO -> Res.string.common_category_videos
        FileCategory.AUDIO -> Res.string.common_category_audio
        FileCategory.DOCUMENT -> Res.string.common_category_documents
        FileCategory.ARCHIVE -> Res.string.common_category_archives
        FileCategory.OTHER -> Res.string.common_category_other
    }
)

@Composable
fun FileCategory.chartColor(): Color = when (this) {
    FileCategory.IMAGE -> ChartPalette.Blue
    FileCategory.VIDEO -> ChartPalette.Violet
    FileCategory.AUDIO -> ChartPalette.Teal
    FileCategory.DOCUMENT -> ChartPalette.Amber
    FileCategory.ARCHIVE -> ChartPalette.Rose
    FileCategory.OTHER -> ChartPalette.Slate
}.harmonizedWithPrimary()

/**
 * Colourful kind icons (field test problem 23, Arke-style): one
 * consistent palette so kinds are distinguishable by colour in
 * both themes. Same hues as [chartColor] and the desktop picker,
 * slightly deepened where the chart tone is too light for an icon
 * on a light surface.
 */
fun FileCategory.iconColor(): Color = when (this) {
    FileCategory.IMAGE -> Color(0xFF4F86F7)
    FileCategory.VIDEO -> Color(0xFF9B5DE5)
    FileCategory.AUDIO -> Color(0xFF00A896)
    FileCategory.DOCUMENT -> Color(0xFFD97706)
    FileCategory.ARCHIVE -> Color(0xFFF2617A)
    FileCategory.OTHER -> Color(0xFF8A93A6)
}

/** Folders are amber everywhere, like Arke/Explorer. */
val FolderIconColor: Color = Color(0xFFF4A62A)

/** Android packages read green; Windows programs steel blue. */
val ApkIconColor: Color = Color(0xFF3FA34D)
val ProgramIconColor: Color = Color(0xFF5B7FA6)

/**
 * Icon colour for one file: distinct per type family
 * (PDF red, spreadsheet green, HTML orange…), matching
 * [colorForFamily] everywhere.
 */
fun fileIconColor(name: String, category: FileCategory): Color =
    colorForFamily(
        com.drdisagree.teledrive.core.files.fileIconFamily(
            name,
            com.drdisagree.teledrive.core.files.MimeTypes
                .fromFileName(name),
            category
        )
    )

/** Per-file-type icon colours chosen in Settings (empty = built-in palette). */
val LocalFileIconColors = compositionLocalOf<Map<FileIconKind, Long>> { emptyMap() }

/** Icon colour honouring the user's per-kind choice, else the built-in. */
@Composable
fun fileIconColorFor(file: DriveFile): Color =
    LocalFileIconColors.current[FileIconKind.of(file)]?.let { Color(it) }
        ?: fileIconColor(file.name, file.category)

@Composable
fun folderIconColor(): Color =
    LocalFileIconColors.current[FileIconKind.FOLDER]?.let { Color(it) } ?: FolderIconColor
