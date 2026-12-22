package com.drdisagree.teledrive.presentation.preview

import androidx.compose.runtime.staticCompositionLocalOf
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection

/**
 * A request to open DirectLook (spec Part 4) over the current folder.
 *
 * DirectLook itself is a desktop surface: the desktop shell provides an
 * opener through [LocalDirectLookOpener] and renders the overlay. Where
 * no opener is provided (Android), the local stays null and Space keeps
 * its existing meaning in the file list — nothing about this type leaks
 * a desktop behaviour into the Android app.
 *
 * The scope is the folder the file was opened from ([folderId] plus the
 * list's current sort), per the folder-scope rule (§0.6): the overlay
 * walks exactly that folder's files, in that order.
 */
class DirectLookRequest(
    val file: DriveFile,
    val folderId: String?,
    /**
     * The section/list scope the file was opened from (Pictures subtype,
     * Gallery filters, search results, Home recent). When present the
     * overlay walks exactly that scope, never the file's whole folder,
     * which leaked unrelated pictures into a GIF/WebP section.
     */
    val sequence: PreviewSequence? = null,
    val sortField: FileSortField,
    val sortDirection: SortDirection,
    /**
     * Open [DriveFile] in the full preview destination instead (the
     * overlay closes first). Null when the opener has no full-preview
     * nav target (the background-video return door): the overlay then
     * hides its open-full button and ignores the Enter key instead of
     * showing a dead control that only closes the preview.
     */
    val onOpenFull: ((DriveFile) -> Unit)?,
    /** Called once when the overlay closes, so the list can take focus back. */
    val onClosed: () -> Unit
)

/** The DirectLook opener provided by the desktop shell; null everywhere else. */
val LocalDirectLookOpener =
    staticCompositionLocalOf<((DirectLookRequest) -> Unit)?> { null }
