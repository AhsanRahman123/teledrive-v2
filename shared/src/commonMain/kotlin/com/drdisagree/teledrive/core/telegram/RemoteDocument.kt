package com.drdisagree.teledrive.core.telegram

/** [remoteFileId] can change between sessions; [uniqueFileId] is the stable remote identity. */
data class RemoteDocument(
    val chatId: Long,
    val messageId: Long,
    val remoteFileId: String,
    val uniqueFileId: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val caption: String,
    val dateSeconds: Int,
    val miniThumbnail: ByteArray? = null,
    /** Telegram's own audio/video duration when the message
     *  carries one (MessageAudio/MessageVideo). Recordings
     *  uploaded outside the app have no manifest duration;
     *  this is the stored duration that keeps their player
     *  face off 0:00 (2026-12-24). Null for plain documents. */
    val durationMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null
) {
    override fun equals(other: Any?): Boolean =
        other is RemoteDocument && other.chatId == chatId && other.messageId == messageId

    override fun hashCode(): Int = 31 * chatId.hashCode() + messageId.hashCode()
}
