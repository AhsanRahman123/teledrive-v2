package com.drdisagree.teledrive.presentation.preview

import com.drdisagree.teledrive.domain.model.DriveFile

data class PreviewUiState(
    val files: List<DriveFile> = emptyList(),
    val initialIndex: Int = 0,
    val ready: Boolean = false,
    val closed: Boolean = false,
    /**
     * 2.1.24 header count: leaf name of the album/files folder
     * this viewer was opened from ("1/168 Tina Kitsune"), or
     * null when the sequence has no folder context (search,
     * recent, collections, selection) or is the drive root —
     * the count then shows without a name, never a faked one.
     */
    val contextFolderName: String? = null
)
