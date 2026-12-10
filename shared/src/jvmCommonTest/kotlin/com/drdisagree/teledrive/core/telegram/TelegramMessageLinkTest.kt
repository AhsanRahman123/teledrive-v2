package com.drdisagree.teledrive.core.telegram

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TelegramMessageLinkTest {

    @Test
    fun `private supergroup message unwraps chat prefix and tdlib shift`() {
        // Server message 42 stored the TDLib way: 42 shl 20.
        assertEquals(
            "https://t.me/c/1234567890/42",
            TelegramMessageLink.of(-1001234567890L, 42L shl 20)
        )
    }

    @Test
    fun `small stored message id is already a server id`() {
        assertEquals(
            "https://t.me/c/1234567890/42",
            TelegramMessageLink.of(-1001234567890L, 42L)
        )
    }

    @Test
    fun `local only and non supergroup chats have no link`() {
        assertNull(TelegramMessageLink.of(null, 42L shl 20))
        assertNull(TelegramMessageLink.of(-1001234567890L, null))
        assertNull(TelegramMessageLink.of(-123456789L, 42L shl 20)) // basic group
        assertNull(TelegramMessageLink.of(987654321L, 42L shl 20)) // Saved Messages
        assertNull(TelegramMessageLink.of(-1001234567890L, 0L))
    }
}
