package com.drdisagree.teledrive.desktop.ui.image

import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO

/**
 * Pixel dimensions of an image model (file path, [File] or bytes) read from
 * the format header only — no full decode.
 *
 * WebP is parsed by hand: the JVM ships no ImageIO reader for it, and that
 * gap was field-test problem 5 — a WebP whose catalogue row had no recorded
 * size never produced dimensions, so the viewer's zoom/mode/wheel controls
 * stayed dead for exactly those files while PNG/JPEG worked. The three
 * WebP chunk forms (VP8X extended, VP8L lossless, VP8 lossy) all carry the
 * canvas size in their first bytes. Formats with neither an ImageIO reader
 * nor a parser here (AVIF, camera RAW) answer null; the viewer then learns
 * the size from the decoded bitmap instead of gating its controls on it.
 */
object ImageSizeReader {

    fun read(model: Any): Pair<Int, Int>? = runCatching {
        val header = when (model) {
            is File -> readHeader(model)
            is String -> readHeader(File(model))
            is ByteArray -> model.copyOf(minOf(model.size, HEADER_BYTES))
            else -> null
        }
        if (header != null) {
            webpDimensions(header)?.let { return@runCatching it }
        }
        val stream = when (model) {
            is File -> ImageIO.createImageInputStream(model)
            is String -> ImageIO.createImageInputStream(File(model))
            is ByteArray -> ImageIO.createImageInputStream(ByteArrayInputStream(model))
            else -> null
        } ?: return@runCatching null
        stream.use { input ->
            val readers = ImageIO.getImageReaders(input)
            if (!readers.hasNext()) return@runCatching null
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

    private fun readHeader(file: File): ByteArray? =
        if (!file.isFile) {
            null
        } else {
            file.inputStream().use { it.readNBytes(HEADER_BYTES) }
        }

    /** Canvas size from a RIFF/WEBP header, or null when it is not WebP. */
    internal fun webpDimensions(header: ByteArray): Pair<Int, Int>? {
        if (header.size < 21) return null
        if (!header.matchesAscii(0, "RIFF") || !header.matchesAscii(8, "WEBP")) {
            return null
        }
        return when {
            header.matchesAscii(12, "VP8X") -> {
                if (header.size < 30) return null
                val width = header.le24(24) + 1
                val height = header.le24(27) + 1
                width to height
            }

            header.matchesAscii(12, "VP8L") -> {
                if (header.size < 25 || header[20] != 0x2F.toByte()) return null
                val bits = header.le32(21)
                val width = (bits and 0x3FFF) + 1
                val height = ((bits shr 14) and 0x3FFF) + 1
                width to height
            }

            header.matchesAscii(12, "VP8 ") -> {
                if (header.size < 30) return null
                if (header[23] != 0x9D.toByte() ||
                    header[24] != 0x01.toByte() ||
                    header[25] != 0x2A.toByte()
                ) {
                    return null
                }
                val width = header.le16(26) and 0x3FFF
                val height = header.le16(28) and 0x3FFF
                if (width > 0 && height > 0) width to height else null
            }

            else -> null
        }
    }

    private fun ByteArray.matchesAscii(offset: Int, text: String): Boolean {
        if (size < offset + text.length) return false
        return text.indices.all { this[offset + it] == text[it].code.toByte() }
    }

    private fun ByteArray.le16(offset: Int): Int =
        (this[offset].toInt() and 0xFF) or ((this[offset + 1].toInt() and 0xFF) shl 8)

    private fun ByteArray.le24(offset: Int): Int =
        le16(offset) or ((this[offset + 2].toInt() and 0xFF) shl 16)

    private fun ByteArray.le32(offset: Int): Int =
        le16(offset) or (le16(offset + 2) shl 16)

    private const val HEADER_BYTES = 64
}
