package com.drdisagree.teledrive.desktop.ui

import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesktopFileSharerTest {

    @Test
    fun `transferable offers the files as a java file list for Explorer paste`() {
        val files = listOf(File("a.txt"), File("b.png"))
        val transferable = DesktopFileSharer.FileListTransferable(files)

        assertTrue(transferable.isDataFlavorSupported(DataFlavor.javaFileListFlavor))
        assertFalse(transferable.isDataFlavorSupported(DataFlavor.stringFlavor))
        assertEquals(
            files,
            transferable.getTransferData(DataFlavor.javaFileListFlavor)
        )
    }

    @Test(expected = UnsupportedFlavorException::class)
    fun `other flavours are refused`() {
        DesktopFileSharer.FileListTransferable(listOf(File("a.txt")))
            .getTransferData(DataFlavor.stringFlavor)
    }
}
