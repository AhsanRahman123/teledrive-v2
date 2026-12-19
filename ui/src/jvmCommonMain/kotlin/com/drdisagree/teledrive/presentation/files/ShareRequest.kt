package com.drdisagree.teledrive.presentation.files

/**
 * A clipboard hand-off: [text] (Telegram links from Share / Copy
 * link) copied as text, or local file [paths] copied as a file
 * list by the separate "Copy files" action. Exactly one of the two
 * is set; Share never sets [paths].
 */
data class ShareRequest(
    val paths: List<String>,
    val mimeType: String,
    val text: String? = null
)
