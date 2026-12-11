package com.drdisagree.teledrive.presentation.files

/**
 * A share hand-off: local file [paths] copied as a file list, or
 * [text] (Telegram links) copied as text when nothing is local.
 */
data class ShareRequest(
    val paths: List<String>,
    val mimeType: String,
    val text: String? = null
)
