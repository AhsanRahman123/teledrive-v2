package com.drdisagree.teledrive.presentation.components

import androidx.compose.runtime.Composable
import com.drdisagree.teledrive.core.files.MimeTypes
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.SelectionTotals
import com.drdisagree.teledrive.presentation.common.Formatters
import com.drdisagree.teledrive.resources.Res
import com.drdisagree.teledrive.resources.common_selection_count
import com.drdisagree.teledrive.resources.common_selection_count_size
import com.drdisagree.teledrive.resources.file_count
import com.drdisagree.teledrive.resources.folder_count
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

data class SelectionCapabilities(
    val canUpload: Boolean = false,
    val canDownload: Boolean = false,
    val canFreeUpSpace: Boolean = false,
    val anyNotAvailableOffline: Boolean = false,
    val anyUnfavorited: Boolean = false,
    val canEditNote: Boolean = false,
    val soleLocalPath: String? = null,
    /**
     * True selection size for header/status: distinct files covered
     * (folder contents included) and their bytes. Replaced by the
     * repository totals wherever folders can be selected; the plain
     * file sum below is only the files-only fallback (slice 9).
     */
    val selectedBytes: Long = 0L,
    val selectedFileCount: Int = 0
) {
    companion object {
        fun of(files: List<DriveFile>): SelectionCapabilities = SelectionCapabilities(
            canUpload = files.any { !it.hasRemoteCopy },
            // Re-download is allowed (2.1.2 image verdict problem 5):
            // a local copy never removes the Download action.
            canDownload = files.any { it.hasRemoteCopy },
            canFreeUpSpace = files.any { it.hasRemoteCopy && it.hasLocalCopy },
            anyNotAvailableOffline = files.any { !it.isAvailableOffline },
            anyUnfavorited = files.any { !it.isFavorite },
            canEditNote = files.singleOrNull()?.let { MimeTypes.isText(it.mimeType) } == true,
            soleLocalPath = files.singleOrNull()?.localPath,
            selectedBytes = files.sumOf { it.sizeBytes },
            selectedFileCount = files.size
        )
    }
}

/** What the selection header says, in true units (slice 9, D23). */
data class SelectionHeaderParts(
    val fileCount: Int,
    val folderCount: Int,
    val totalBytes: Long,
    val showBytes: Boolean
)

fun selectionHeaderParts(
    folderCount: Int,
    totals: SelectionTotals
): SelectionHeaderParts = SelectionHeaderParts(
    fileCount = totals.fileCount,
    folderCount = folderCount,
    totalBytes = totals.totalBytes,
    // Empty folders have no size to claim.
    showBytes = totals.totalBytes > 0
)

/**
 * The one selection header line every surface shows. Files-only
 * keeps the plain "N selected · size"; with folders it names the
 * true units — distinct files covered (inside folders included),
 * folder count, true bytes — never items counted one way and
 * bytes summed another.
 */
@Composable
fun selectionHeaderText(parts: SelectionHeaderParts, selectedItems: Int): String =
    if (parts.folderCount == 0) {
        if (parts.showBytes) {
            stringResource(
                Res.string.common_selection_count_size,
                selectedItems,
                Formatters.bytes(parts.totalBytes)
            )
        } else {
            stringResource(Res.string.common_selection_count, selectedItems)
        }
    } else {
        buildString {
            append(
                pluralStringResource(
                    Res.plurals.file_count, parts.fileCount, parts.fileCount
                )
            )
            append(" + ")
            append(
                pluralStringResource(
                    Res.plurals.folder_count, parts.folderCount, parts.folderCount
                )
            )
            if (parts.showBytes) {
                append(" · ")
                append(Formatters.bytes(parts.totalBytes))
            }
        }
    }
