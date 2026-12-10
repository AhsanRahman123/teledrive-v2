package com.drdisagree.teledrive.presentation.files

data class CutItems(
    val fileIds: List<String>,
    val folderIds: List<String>,
    /** True for Ctrl+X (paste moves, once); false for Ctrl+C (paste copies, repeatably). */
    val isCut: Boolean = true
)
