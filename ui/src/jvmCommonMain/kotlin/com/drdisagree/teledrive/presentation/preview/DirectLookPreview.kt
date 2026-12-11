package com.drdisagree.teledrive.presentation.preview

import androidx.compose.runtime.Composable
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection

/**
 * Space-to-preview for a destination list, the way Files does it: where
 * the shell provides a DirectLook opener (desktop), Space on a file
 * opens the instant preview scoped to that file's folder in the list's
 * sort order; Space on anything else (a folder, a header) keeps its
 * toggle-select meaning. Where no opener exists (Android) this returns
 * null and Space toggles selection as before.
 */
@Composable
fun rememberDirectLookPreview(
    fileAt: (Int) -> DriveFile?,
    sortField: FileSortField,
    sortDirection: SortDirection,
    onOpenFull: (DriveFile) -> Unit,
    onClosed: () -> Unit,
    toggleAt: (Int) -> Unit,
    sequence: () -> PreviewSequence? = { null }
): ((Int) -> Unit)? {
    val opener = LocalDirectLookOpener.current ?: return null
    return { index ->
        val file = fileAt(index)
        if (file == null) {
            toggleAt(index)
        } else {
            opener(
                DirectLookRequest(
                    file = file,
                    folderId = file.folderId,
                    sequence = sequence(),
                    sortField = sortField,
                    sortDirection = sortDirection,
                    onOpenFull = onOpenFull,
                    onClosed = onClosed
                )
            )
        }
    }
}
