package com.drdisagree.teledrive.presentation.platform

import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

actual suspend fun readClipboardImageFile(cacheDir: File): File? =
    withContext(Dispatchers.IO) {
        runCatching {
            val clipboard = Toolkit.getDefaultToolkit().systemClipboard
            if (!clipboard.isDataFlavorAvailable(DataFlavor.imageFlavor)) return@runCatching null
            val image = clipboard.getData(DataFlavor.imageFlavor) as? java.awt.Image
                ?: return@runCatching null
            val buffered = BufferedImage(
                image.getWidth(null),
                image.getHeight(null),
                BufferedImage.TYPE_INT_ARGB
            )
            buffered.createGraphics().apply {
                drawImage(image, 0, 0, null)
                dispose()
            }
            val dir = File(cacheDir, "paste").apply { mkdirs() }
            val target = File(dir, "pasted-image-${System.currentTimeMillis()}.png")
            if (ImageIO.write(buffered, "png", target)) target else null
        }.getOrNull()
    }
