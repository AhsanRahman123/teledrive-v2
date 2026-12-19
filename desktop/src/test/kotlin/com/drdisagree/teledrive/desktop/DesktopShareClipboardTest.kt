package com.drdisagree.teledrive.desktop

import com.drdisagree.teledrive.desktop.ui.DesktopFileSharer
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Slice 3 / D06, code equivalent: the two clipboard payloads Share
 * and Copy files hand to Windows. Share's link text goes through
 * Compose's clipboard manager, whose desktop text payload is an
 * AWT [StringSelection] — plain text flavour, exact link text, one
 * link per line. Copy files offers only the Explorer file-list
 * flavour. Live paste on Pranto's PC stays needs-validation; this
 * pins the formats so a payload mix-up cannot ship silently.
 */
class DesktopShareClipboardTest {

    @Test
    fun `share link payload is plain text with the exact links`() {
        val text = "https://t.me/c/1234567890/41\nhttps://t.me/c/1234567890/42"
        val payload = StringSelection(text)
        assertTrue(payload.isDataFlavorSupported(DataFlavor.stringFlavor))
        assertFalse(payload.isDataFlavorSupported(DataFlavor.javaFileListFlavor))
        assertEquals(text, payload.getTransferData(DataFlavor.stringFlavor))
    }

    @Test
    fun `copy files payload is only the explorer file list`() {
        val file = File.createTempFile("copy-files", ".mp4")
        try {
            val payload = DesktopFileSharer.FileListTransferable(listOf(file))
            assertEquals(
                listOf(DataFlavor.javaFileListFlavor),
                payload.transferDataFlavors.toList()
            )
            assertFalse(payload.isDataFlavorSupported(DataFlavor.stringFlavor))
            assertEquals(
                listOf(file),
                payload.getTransferData(DataFlavor.javaFileListFlavor)
            )
            try {
                payload.getTransferData(DataFlavor.stringFlavor)
                fail("file list must not masquerade as text")
            } catch (expected: UnsupportedFlavorException) {
                // expected
            }
        } finally {
            file.delete()
        }
    }
}
