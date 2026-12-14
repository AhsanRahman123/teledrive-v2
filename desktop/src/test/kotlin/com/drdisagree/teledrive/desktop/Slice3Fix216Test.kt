package com.drdisagree.teledrive.desktop

import com.drdisagree.teledrive.desktop.media.player.audio.EngineIdentity
import com.drdisagree.teledrive.desktop.ui.archiveEntryCacheName
import com.drdisagree.teledrive.desktop.ui.archiveKindWord
import com.drdisagree.teledrive.desktop.ui.openExternally
import com.drdisagree.teledrive.desktop.window.WindowsTitleBar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.6 slice 3 pure rules: archive entry cache names, pill kind
 * words, audio resume readout, title-bar colour conversion.
 */
class Slice3Fix216Test {

    @Test
    fun `archive entry cache name is short ascii and keeps extension`() {
        val deep = "a/very/deep/nested/folder/with a long name/" +
            "বাংলা বই অধ্যায় ১২.pdf"
        val name = archiveEntryCacheName(deep)
        assertTrue(name, name.length <= 40)
        assertTrue(name, name.all { it.code < 128 })
        assertTrue(name, name.endsWith(".pdf"))
        assertEquals(name, archiveEntryCacheName(deep))
        assertNotEquals(
            name,
            archiveEntryCacheName("a/very/deep/nested/folder/other.pdf")
        )
        assertTrue(
            archiveEntryCacheName("folder/PAGE.HTML").endsWith(".html")
        )
        assertFalse(archiveEntryCacheName("folder/README").contains('.'))
    }

    @Test
    fun `archive pill kind word is the extension or FILE`() {
        assertEquals("PDF", archiveKindWord("docs/book.pdf"))
        assertEquals("HTML", archiveKindWord("bookmarks.html"))
        assertEquals("FILE", archiveKindWord("folder/README"))
        assertEquals("FILE", archiveKindWord("folder/.hidden"))
    }

    @Test
    fun `resume readout shows resumed position before engine owns song`() {
        assertEquals(
            97_000L,
            EngineIdentity.displayPositionMs(
                engineFileId = "old",
                currentFileId = "new",
                enginePositionMs = 0L,
                resumedPositionMs = 97_000L
            )
        )
        assertEquals(
            0L,
            EngineIdentity.displayPositionMs(
                engineFileId = "old",
                currentFileId = "new",
                enginePositionMs = 0L,
                resumedPositionMs = null
            )
        )
        // Once the engine owns the song its position wins.
        assertEquals(
            98_500L,
            EngineIdentity.displayPositionMs(
                engineFileId = "new",
                currentFileId = "new",
                enginePositionMs = 98_500L,
                resumedPositionMs = 97_000L
            )
        )
    }

    @Test
    fun `title bar colour converts argb to colorref`() {
        // Light theme background F9F9FF -> 0x00FFF9F9.
        assertEquals(0x00FFF9F9, WindowsTitleBar.colorRef(0xFFF9F9FFL))
        // Dark theme background 111318 -> 0x00181311.
        assertEquals(0x00181311, WindowsTitleBar.colorRef(0xFF111318L))
        assertEquals(0x00000000, WindowsTitleBar.colorRef(0xFF000000L))
        assertEquals(0x00FFFFFF, WindowsTitleBar.colorRef(0xFFFFFFFFL))
    }

    @Test
    fun `open externally refuses a missing file`() {
        assertFalse(openExternally("/no/such/file-216-slice3.pdf"))
    }
}
