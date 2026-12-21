package com.drdisagree.teledrive.desktop.ui

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.presentation.platform.FileShareResult
import com.drdisagree.teledrive.presentation.platform.FileSharer
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.io.File

/**
 * Desktop share: copy the files themselves to the system clipboard as a
 * file list (the same flavour Explorer puts there on Ctrl+C), so they
 * paste straight into Explorer, a mail compose window, or another app.
 * Windows has no share sheet a plain JVM app can call, and opening the
 * parent folder — the old behaviour — shared nothing.
 */
class DesktopFileSharer : FileSharer {

    override fun share(
        paths: List<String>,
        mimeType: String,
        chooserTitle: String
    ): FileShareResult {
        val files = paths.map(::File).filter { it.exists() }
        if (files.isEmpty()) return FileShareResult.Empty
        return runCatching {
            Toolkit.getDefaultToolkit().systemClipboard.setContents(
                FileListTransferable(files),
                null
            )
            FileShareResult.Copied(files.size)
        }.onFailure {
            SafeLog.w(TAG, "Could not copy files to the clipboard", it)
        }.getOrDefault(FileShareResult.Failed)
    }

    internal class FileListTransferable(
        private val files: List<File>
    ) : Transferable {

        override fun getTransferDataFlavors(): Array<DataFlavor> =
            arrayOf(DataFlavor.javaFileListFlavor)

        override fun isDataFlavorSupported(flavor: DataFlavor): Boolean =
            flavor == DataFlavor.javaFileListFlavor

        override fun getTransferData(flavor: DataFlavor): Any {
            if (!isDataFlavorSupported(flavor)) {
                throw UnsupportedFlavorException(flavor)
            }
            return files
        }
    }

    private companion object {
        const val TAG = "DesktopFileSharer"
    }
}
