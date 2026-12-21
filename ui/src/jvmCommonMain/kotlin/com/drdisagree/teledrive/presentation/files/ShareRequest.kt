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
    val text: String? = null,
    /**
     * Called by the screen with what the hand-off actually did,
     * so the confirmation toast comes from the result (2.1.9),
     * never optimistically before the clipboard write.
     */
    val onResult: ((
        com.drdisagree.teledrive.presentation.platform.FileShareResult
    ) -> Unit)? = null
)
