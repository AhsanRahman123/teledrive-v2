package com.drdisagree.teledrive.presentation.files

data class CutItems(
    val fileIds: List<String>,
    val folderIds: List<String>,
    /** False for a copy: paste duplicates the files instead of moving them. */
    val isCut: Boolean = true
)
