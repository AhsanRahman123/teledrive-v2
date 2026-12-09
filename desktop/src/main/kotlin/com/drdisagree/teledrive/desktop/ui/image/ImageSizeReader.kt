package com.drdisagree.teledrive.desktop.ui.image

import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO

/**
 * Pixel dimensions of an image model (file path, [File] or bytes) read from
 * the format header only — no full decode. Formats with no ImageIO reader on
 * the JVM (WebP, AVIF, camera RAW) answer null; the viewer then falls back
 * to the catalogue's recorded dimensions, and if those are missing too it
 * stays in plain fit mode instead of guessing.
 */
object ImageSizeReader {

    fun read(model: Any): Pair<Int, Int>? = runCatching {
        val stream = when (model) {
            is File -> ImageIO.createImageInputStream(model)
            is String -> ImageIO.createImageInputStream(File(model))
            is ByteArray -> ImageIO.createImageInputStream(ByteArrayInputStream(model))
            else -> null
        } ?: return null
        stream.use { input ->
            val readers = ImageIO.getImageReaders(input)
            if (!readers.hasNext()) return null
            val reader = readers.next()
            try {
                reader.input = input
                val width = reader.getWidth(0)
                val height = reader.getHeight(0)
                if (width > 0 && height > 0) width to height else null
            } finally {
                reader.dispose()
            }
        }
    }.getOrNull()
}
