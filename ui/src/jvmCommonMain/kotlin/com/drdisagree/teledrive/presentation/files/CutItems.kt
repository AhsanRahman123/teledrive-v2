package com.drdisagree.teledrive.presentation.files

/**
 * One file-clipboard payload: the items Ctrl+X (move on paste) or
 * Ctrl+C (copy on paste, payload kept for repeated pastes) picked up.
 */
data class CutItems(
    val fileIds: List<String>,
    val folderIds: List<String>,
    /** False for a copy: paste duplicates the files instead of moving them. */
    val isCut: Boolean = true
)
