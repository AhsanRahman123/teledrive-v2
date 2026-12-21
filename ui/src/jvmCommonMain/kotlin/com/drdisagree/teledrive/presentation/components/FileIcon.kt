package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Html
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.files.FileIconFamily
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.core.files.fileIconFamily
import com.drdisagree.teledrive.core.files.fileTypeLabel
import com.drdisagree.teledrive.domain.model.FileCategory

/**
 * The one file-icon component for every surface (2.1.10):
 * each type family has its own distinct shape and colour,
 * and the type label sits on the icon itself, always — the
 * pills toggle governs only the number pill. Archive
 * entries, files list/grid, search, trash, picker, queue,
 * gallery/collections/recent/downloads placeholders all
 * render through here or [iconForFile], never a per-surface
 * generic document icon for a known type.
 */
fun iconForFamily(family: FileIconFamily): ImageVector = when (family) {
    FileIconFamily.VIDEO -> Icons.Filled.VideoFile
    FileIconFamily.AUDIO -> Icons.Filled.AudioFile
    FileIconFamily.IMAGE -> Icons.Filled.Image
    FileIconFamily.PDF -> Icons.Filled.PictureAsPdf
    FileIconFamily.ARCHIVE -> Icons.Filled.Archive
    FileIconFamily.HTML -> Icons.Filled.Html
    FileIconFamily.TEXT -> Icons.Filled.TextSnippet
    FileIconFamily.DOCUMENT -> Icons.Filled.Description
    FileIconFamily.SPREADSHEET -> Icons.Filled.TableChart
    FileIconFamily.PRESENTATION -> Icons.Filled.Slideshow
    FileIconFamily.CODE -> Icons.Filled.Code
    FileIconFamily.SUBTITLE -> Icons.Filled.Subtitles
    FileIconFamily.FONT -> Icons.Filled.FontDownload
    FileIconFamily.APK -> Icons.Filled.Android
    FileIconFamily.PROGRAM -> Icons.Filled.Window
    FileIconFamily.UNKNOWN -> Icons.AutoMirrored.Filled.InsertDriveFile
}

/** Distinct colour per family, readable in both themes. */
fun colorForFamily(family: FileIconFamily): Color = when (family) {
    FileIconFamily.VIDEO -> Color(0xFF9B5DE5)
    FileIconFamily.AUDIO -> Color(0xFF00A896)
    FileIconFamily.IMAGE -> Color(0xFF4F86F7)
    FileIconFamily.PDF -> Color(0xFFD64545)
    FileIconFamily.ARCHIVE -> Color(0xFFF2617A)
    FileIconFamily.HTML -> Color(0xFFE86A17)
    FileIconFamily.TEXT -> Color(0xFF6B7C8D)
    FileIconFamily.DOCUMENT -> Color(0xFF2B579A)
    FileIconFamily.SPREADSHEET -> Color(0xFF217346)
    FileIconFamily.PRESENTATION -> Color(0xFFD24726)
    FileIconFamily.CODE -> Color(0xFF7C4DBE)
    FileIconFamily.SUBTITLE -> Color(0xFF00838F)
    FileIconFamily.FONT -> Color(0xFF8E24AA)
    FileIconFamily.APK -> ApkIconColor
    FileIconFamily.PROGRAM -> ProgramIconColor
    FileIconFamily.UNKNOWN -> Color(0xFF8A93A6)
}

fun iconFor(category: FileCategory): ImageVector =
    iconForFamily(
        fileIconFamily("", "", category)
    )

/** Icon for one file: distinct per type, generic only if unknown. */
fun iconForFile(name: String, category: FileCategory): ImageVector =
    iconForFamily(
        fileIconFamily(name, MimeTypes.fromFileName(name), category)
    )

/**
 * Icon + type label as one unit, sized for a tile/row slot of
 * [tileDp]: the label fits whole at small sizes (fit logic in
 * shared core), never overlapping neighbours.
 */
@Composable
fun FileTypeIcon(
    name: String,
    mimeType: String,
    category: FileCategory,
    tileDp: Float,
    modifier: Modifier = Modifier,
    iconColor: Color? = null,
    contentDescription: String? = null
) {
    val family = fileIconFamily(name, mimeType, category)
    val color = iconColor ?: colorForFamily(family)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
        modifier = modifier.padding(horizontal = 1.dp)
    ) {
        Icon(
            imageVector = iconForFamily(family),
            contentDescription = contentDescription,
            modifier = Modifier.size(
                when {
                    tileDp < 40f -> 18.dp
                    tileDp < 64f -> 24.dp
                    else -> 32.dp
                }
            ),
            tint = color
        )
        FileTypeLabelBadge(
            label = fileTypeLabel(name, mimeType),
            tileDp = tileDp
        )
    }
}
