package com.drdisagree.teledrive.desktop.media

import java.io.File
import java.net.HttpURLConnection
import java.net.URI

/**
 * Embedded cover art from a local audio file, read straight from the
 * container headers — no decoder spin-up, so a song without art costs
 * one small header read instead of a multi-second frame grab.
 *
 * Covers the three containers that carry art in practice: MP3 (ID3v2
 * APIC), FLAC (PICTURE metadata block) and M4A/MP4 (covr atom).
 * Anything else, or any malformed header, answers null and the caller
 * falls back to Telegram's thumbnail or the plain icon.
 */
object EmbeddedCoverArt {

    private const val MAX_HEADER_BYTES = 8 * 1024 * 1024

    /**
     * Stream-head read cap (2.1.12): exactly the stream
     * server's probe ceiling, so the cover request is a
     * bounded probe and can never take the main-reader epoch
     * and cut playback off. The old 8 MB range WAS a main
     * reader: opening a song could supersede its own playback
     * connection for cover art. Art whose frame sits past
     * this head falls through to thumbnail/online lookup.
     */
    const val STREAM_HEAD_MAX_BYTES = 256 * 1024
    private const val MAX_ART_BYTES = 16 * 1024 * 1024
    private const val MAX_TAG_BYTES = 32L * 1024 * 1024

    fun extract(file: File): ByteArray? {
        if (!file.isFile || file.length() == 0L) return null
        val head = runCatching {
            file.inputStream().use { input ->
                val first = input.readNBytes(
                    minOf(file.length(), MAX_HEADER_BYTES.toLong()).toInt()
                )
                // A big embedded picture makes the ID3 tag itself
                // larger than the head cap; the APIC frame then
                // sits past the buffer and art read as "none".
                // Local files can afford the whole tag.
                if (first.startsWithAscii("ID3") && first.size >= 10) {
                    val tagSize = synchsafe(first, 6)
                    val wanted = if (tagSize != null) {
                        minOf(file.length(), 10L + tagSize, MAX_TAG_BYTES)
                    } else {
                        first.size.toLong()
                    }
                    if (wanted > first.size) {
                        val rest = input.readNBytes((wanted - first.size).toInt())
                        first + rest
                    } else {
                        first
                    }
                } else {
                    first
                }
            }
        }.getOrNull() ?: return null
        return runCatching {
            when {
                head.startsWithAscii("ID3") -> id3Apic(head)
                head.startsWithAscii("fLaC") -> flacPicture(head)
                head.startsWithAscii("OggS") -> oggPicture(head)
                head.size >= 8 && head.asciiAt(4, 4) == "ftyp" -> mp4Covr(file)
                else -> null
            }
        }.getOrNull()?.takeIf { it.isNotEmpty() && it.size <= MAX_ART_BYTES }
    }

    /**
     * Embedded art from the head of a streamed song (field-test #19):
     * one ranged request for the first bytes, where ID3/FLAC headers
     * live, instead of downloading the song. MP4 covr can sit at the
     * tail, so streamed M4A falls through to the online lookup.
     */
    fun extractFromStreamHead(url: String): ByteArray? {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return null
        val head = runCatching {
            val connection = URI(url).toURL().openConnection() as HttpURLConnection
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty(
                "Range", "bytes=0-${STREAM_HEAD_MAX_BYTES - 1}"
            )
            if (connection.responseCode !in 200..299) return@runCatching null
            connection.inputStream.use {
                it.readNBytes(STREAM_HEAD_MAX_BYTES)
            }
        }.getOrNull() ?: return null
        return extractFromBytes(head)
    }

    /** Embedded art from an in-memory file head (ID3 APIC / FLAC PICTURE). */
    fun extractFromBytes(head: ByteArray): ByteArray? = runCatching {
        when {
            head.startsWithAscii("ID3") -> id3Apic(head)
            head.startsWithAscii("fLaC") -> flacPicture(head)
            head.startsWithAscii("OggS") -> oggPicture(head)
            else -> null
        }
    }.getOrNull()?.takeIf { it.isNotEmpty() && it.size <= MAX_ART_BYTES }

    // -- ID3v2 APIC ----------------------------------------------------

    private fun id3Apic(bytes: ByteArray): ByteArray? {
        if (bytes.size < 10) return null
        val major = bytes[3].toInt() and 0xFF
        val tagSize = synchsafe(bytes, 6) ?: return null
        if (major == 2) return id3v22Pic(bytes, minOf(bytes.size, 10 + tagSize))
        var offset = 10
        val end = minOf(bytes.size, 10 + tagSize)
        while (offset + 10 <= end) {
            val frameId = bytes.asciiAt(offset, 4)
            if (frameId.isBlank() || frameId[0] == '\u0000') break
            val frameSize = if (major >= 4) {
                synchsafe(bytes, offset + 4)
            } else {
                bytes.int32Be(offset + 4)
            } ?: return null
            val frameStart = offset + 10
            if (frameSize <= 0 || frameStart + frameSize > bytes.size) return null
            if (frameId == "APIC") {
                return apicPicture(bytes, frameStart, frameSize)
            }
            offset = frameStart + frameSize
        }
        return null
    }

    /** ID3v2.2 PIC: 3-char frame id, 3-byte size; body is encoding,
     *  3-char image format, picture type, description, image. */
    private fun id3v22Pic(bytes: ByteArray, end: Int): ByteArray? {
        var offset = 10
        while (offset + 6 <= end) {
            val frameId = bytes.asciiAt(offset, 3)
            if (frameId.isBlank() || frameId[0] == '\u0000') break
            val frameSize = bytes.int24Be(offset + 3) ?: return null
            val frameStart = offset + 6
            if (frameSize <= 0 || frameStart + frameSize > bytes.size) return null
            if (frameId == "PIC") {
                var cursor = frameStart
                val frameEnd = frameStart + frameSize
                if (cursor + 5 > frameEnd) return null
                val encoding = bytes[cursor].toInt() and 0xFF
                cursor += 1 + 3 + 1 // encoding, format, picture type
                if (encoding == 1 || encoding == 2) {
                    while (cursor + 1 < frameEnd &&
                        !(bytes[cursor] == 0.toByte() &&
                            bytes[cursor + 1] == 0.toByte())
                    ) {
                        cursor += 2
                    }
                    cursor += 2
                } else {
                    while (cursor < frameEnd && bytes[cursor] != 0.toByte()) cursor++
                    cursor++
                }
                if (cursor >= frameEnd) return null
                return bytes.copyOfRange(cursor, frameEnd)
            }
            offset = frameStart + frameSize
        }
        return null
    }

    /**
     * Ogg (Vorbis/Opus/FLAC-in-Ogg): the comment header carries
     * METADATA_BLOCK_PICTURE=<base64 of a FLAC PICTURE block>.
     * The head buffer holds the comment packet for typical files;
     * anything past it falls through to the online lookup.
     */
    private fun oggPicture(bytes: ByteArray): ByteArray? {
        val marker = "METADATA_BLOCK_PICTURE=".toByteArray(Charsets.US_ASCII)
        val start = indexOf(bytes, marker) ?: return null
        val valueStart = start + marker.size
        var valueEnd = valueStart
        while (valueEnd < bytes.size && isBase64Byte(bytes[valueEnd])) valueEnd++
        if (valueEnd <= valueStart) return null
        val decoded = runCatching {
            java.util.Base64.getDecoder().decode(
                bytes.copyOfRange(valueStart, valueEnd)
            )
        }.getOrNull() ?: return null
        return flacPictureData(decoded, 0, decoded.size)
    }

    private fun isBase64Byte(byte: Byte): Boolean {
        val c = byte.toInt().toChar()
        return c.isLetterOrDigit() || c == '+' || c == '/' || c == '='
    }

    private fun indexOf(bytes: ByteArray, marker: ByteArray): Int? {
        if (marker.isEmpty() || bytes.size < marker.size) return null
        outer@ for (i in 0..bytes.size - marker.size) {
            for (j in marker.indices) {
                if (bytes[i + j] != marker[j]) continue@outer
            }
            return i
        }
        return null
    }

    /** APIC body: encoding byte, mime (NUL-ended), picture type, description (NUL-ended), image. */
    private fun apicPicture(bytes: ByteArray, start: Int, size: Int): ByteArray? {
        var cursor = start
        val end = start + size
        if (cursor >= end) return null
        val encoding = bytes[cursor].toInt() and 0xFF
        cursor++
        // Mime type is always Latin-1, NUL terminated.
        while (cursor < end && bytes[cursor] != 0.toByte()) cursor++
        cursor++ // mime NUL
        cursor++ // picture type
        // Description terminator width follows the text encoding:
        // UTF-16 (1/2) ends on a double NUL, the rest on a single NUL.
        if (encoding == 1 || encoding == 2) {
            while (cursor + 1 < end &&
                !(bytes[cursor] == 0.toByte() && bytes[cursor + 1] == 0.toByte())
            ) {
                cursor += 2
            }
            cursor += 2
        } else {
            while (cursor < end && bytes[cursor] != 0.toByte()) cursor++
            cursor++
        }
        if (cursor >= end) return null
        return bytes.copyOfRange(cursor, end)
    }

    // -- FLAC PICTURE block --------------------------------------------

    private fun flacPicture(bytes: ByteArray): ByteArray? {
        var offset = 4
        while (offset + 4 <= bytes.size) {
            val header = bytes[offset].toInt() and 0xFF
            val last = header and 0x80 != 0
            val type = header and 0x7F
            val length = bytes.int24Be(offset + 1) ?: return null
            val blockStart = offset + 4
            if (length < 0 || blockStart + length > bytes.size) return null
            if (type == 6) return flacPictureData(bytes, blockStart, length)
            if (last) return null
            offset = blockStart + length
        }
        return null
    }

    /** PICTURE body: type, mime, description, dimensions, then the image. */
    private fun flacPictureData(bytes: ByteArray, start: Int, size: Int): ByteArray? {
        var cursor = start
        val end = start + size
        fun skipLengthPrefixed(): Boolean {
            if (cursor + 4 > end) return false
            val length = bytes.int32Be(cursor) ?: return false
            cursor += 4 + length
            return length >= 0 && cursor <= end
        }
        cursor += 4 // picture type
        if (!skipLengthPrefixed()) return null // mime
        if (!skipLengthPrefixed()) return null // description
        cursor += 16 // width, height, depth, colours
        if (cursor + 4 > end) return null
        val dataLength = bytes.int32Be(cursor) ?: return null
        cursor += 4
        if (dataLength <= 0 || cursor + dataLength > end) return null
        return bytes.copyOfRange(cursor, cursor + dataLength)
    }

    // -- MP4/M4A covr atom ---------------------------------------------
    // The covr atom sits inside moov/udta/meta/ilst, which can live at
    // the end of the file, so this walks atoms with seeks instead of
    // trusting the header buffer.

    private fun mp4Covr(file: File): ByteArray? {
        val bytes = runCatching {
            if (file.length() > MAX_HEADER_BYTES) {
                // Whole-file read is too much for a thumbnail; only the
                // common layout (moov near the head) is covered then.
                file.inputStream().use { it.readNBytes(MAX_HEADER_BYTES) }
            } else {
                file.readBytes()
            }
        }.getOrNull() ?: return null
        val covr = findAtom(bytes, 0, bytes.size, "covr") ?: return null
        // covr holds one data atom: size, "data", type flags, locale, image.
        val data = findAtom(bytes, covr.first, covr.second, "data") ?: return null
        val imageStart = data.first + 8
        if (imageStart >= data.second) return null
        return bytes.copyOfRange(imageStart, data.second)
    }

    /** First atom named [name] in [start, end), as (payloadStart, atomEnd), searching containers. */
    private fun findAtom(
        bytes: ByteArray,
        start: Int,
        end: Int,
        name: String
    ): Pair<Int, Int>? {
        var offset = start
        while (offset + 8 <= end) {
            var size = bytes.int32Be(offset)?.toLong() ?: return null
            val type = bytes.asciiAt(offset + 4, 4)
            var headerSize = 8
            if (size == 1L) {
                if (offset + 16 > end) return null
                size = bytes.int64Be(offset + 8) ?: return null
                headerSize = 16
            } else if (size == 0L) {
                size = (end - offset).toLong()
            }
            if (size < headerSize || offset + size > end) return null
            val atomEnd = offset + size.toInt()
            if (type == name) return (offset + headerSize) to atomEnd
            if (type in CONTAINER_ATOMS) {
                // meta carries 4 bytes of version/flags before its children.
                val childStart = offset + headerSize + if (type == "meta") 4 else 0
                findAtom(bytes, childStart, atomEnd, name)?.let { return it }
            }
            offset = atomEnd
        }
        return null
    }

    private val CONTAINER_ATOMS = setOf("moov", "udta", "meta", "ilst", "trak", "mdia")

    // -- Byte helpers ----------------------------------------------------

    private fun ByteArray.startsWithAscii(prefix: String): Boolean =
        size >= prefix.length && asciiAt(0, prefix.length) == prefix

    private fun ByteArray.asciiAt(offset: Int, length: Int): String {
        if (offset < 0 || offset + length > size) return ""
        return String(this, offset, length, Charsets.US_ASCII)
    }

    private fun ByteArray.int32Be(offset: Int): Int? {
        if (offset < 0 || offset + 4 > size) return null
        return ((this[offset].toInt() and 0xFF) shl 24) or
            ((this[offset + 1].toInt() and 0xFF) shl 16) or
            ((this[offset + 2].toInt() and 0xFF) shl 8) or
            (this[offset + 3].toInt() and 0xFF)
    }

    private fun ByteArray.int24Be(offset: Int): Int? {
        if (offset < 0 || offset + 3 > size) return null
        return ((this[offset].toInt() and 0xFF) shl 16) or
            ((this[offset + 1].toInt() and 0xFF) shl 8) or
            (this[offset + 2].toInt() and 0xFF)
    }

    private fun ByteArray.int64Be(offset: Int): Long? {
        if (offset < 0 || offset + 8 > size) return null
        var value = 0L
        for (i in 0 until 8) {
            value = (value shl 8) or (this[offset + i].toInt() and 0xFF).toLong()
        }
        return value
    }

    private fun synchsafe(bytes: ByteArray, offset: Int): Int? {
        if (offset < 0 || offset + 4 > bytes.size) return null
        var value = 0
        for (i in 0 until 4) {
            val byte = bytes[offset + i].toInt() and 0xFF
            if (byte and 0x80 != 0) return null
            value = (value shl 7) or byte
        }
        return value
    }
}
