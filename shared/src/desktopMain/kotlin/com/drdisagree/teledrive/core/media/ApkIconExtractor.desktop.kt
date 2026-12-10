package com.drdisagree.teledrive.core.media

import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipFile
import javax.imageio.ImageIO

/**
 * Desktop has no PackageManager, so the true icon is rebuilt from the
 * APK itself: [ApkInspector] resolves the manifest's icon resource
 * through resources.arsc; a raster entry is returned as-is, and an
 * adaptive icon's background/foreground layers are composited the way
 * Android draws them (foreground over background, both full-bleed).
 */
internal actual fun platformApkIconBytes(file: File): ByteArray? = runCatching {
    val info = ApkInspector.inspect(file) ?: return null
    ZipFile(file).use { zip ->
        fun entryBytes(path: String?): ByteArray? = path
            ?.let { zip.getEntry(it) }
            ?.let { zip.getInputStream(it).use { stream -> stream.readBytes() } }

        if (info.hasAdaptiveIcon) {
            val foreground = entryBytes(info.adaptiveForegroundPath)
                ?.let { ImageIO.read(it.inputStream()) }
            if (foreground != null) {
                val size = maxOf(foreground.width, foreground.height, ADAPTIVE_SIZE)
                val canvas = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
                val graphics = canvas.createGraphics()
                try {
                    graphics.setRenderingHint(
                        RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_BILINEAR
                    )
                    val background = entryBytes(info.adaptiveBackgroundPath)
                        ?.let { ImageIO.read(it.inputStream()) }
                    when {
                        background != null ->
                            graphics.drawImage(background, 0, 0, size, size, null)
                        info.adaptiveBackgroundColor != null -> {
                            graphics.color = java.awt.Color(info.adaptiveBackgroundColor, true)
                            graphics.fillRect(0, 0, size, size)
                        }
                    }
                    graphics.drawImage(foreground, 0, 0, size, size, null)
                } finally {
                    graphics.dispose()
                }
                return ByteArrayOutputStream().use { output ->
                    ImageIO.write(canvas, "png", output)
                    output.toByteArray()
                }
            }
        }
        entryBytes(info.iconEntryPath)
    }
}.getOrNull()

private const val ADAPTIVE_SIZE = 432
