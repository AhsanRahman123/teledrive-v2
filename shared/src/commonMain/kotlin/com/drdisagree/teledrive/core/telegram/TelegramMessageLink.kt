package com.drdisagree.teledrive.core.telegram

import com.drdisagree.teledrive.domain.model.DriveFile

/**
 * The t.me link to a file's Telegram message (audit item 235, Copy link).
 *
 * Drive channels are private supergroups, so the link is the internal
 * form `https://t.me/c/<internalChatId>/<serverMessageId>`. Two stored
 * values need unwrapping first:
 *
 * - TDLib chat ids for supergroups/channels are `-100<internalId>`.
 * - TDLib message ids are the server message id shifted left by 20 bits
 *   (the low bits are TDLib's own sub-message space), so the id in a
 *   t.me link is `messageId shr 20`. A stored id too small to carry the
 *   shift is already a server id and is used as-is.
 *
 * Anything else — a local-only file, a basic group, Saved Messages —
 * has no t.me message link and answers null, so callers hide/disable
 * the action instead of copying a dead link.
 */
object TelegramMessageLink {

    private const val SUPERGROUP_PREFIX = "-100"
    private const val TDLIB_MESSAGE_SHIFT = 20

    fun of(chatId: Long?, messageId: Long?): String? {
        if (chatId == null || messageId == null || messageId <= 0) return null
        val chat = chatId.toString()
        if (!chat.startsWith(SUPERGROUP_PREFIX)) return null
        val internalChatId = chat.removePrefix(SUPERGROUP_PREFIX)
        if (internalChatId.isEmpty() || internalChatId.any { !it.isDigit() }) return null
        val serverMessageId = if (messageId >= (1L shl TDLIB_MESSAGE_SHIFT)) {
            messageId shr TDLIB_MESSAGE_SHIFT
        } else {
            messageId
        }
        if (serverMessageId <= 0) return null
        return "https://t.me/c/$internalChatId/$serverMessageId"
    }

    fun of(file: DriveFile): String? = of(file.chatId, file.messageId)
}
