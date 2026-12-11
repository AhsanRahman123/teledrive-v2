package com.drdisagree.teledrive.desktop.media

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmbeddedCoverArtTest {

    private val art = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 4)

    private fun tempFile(bytes: ByteArray): File {
        val file = Files.createTempFile("cover-art-test", ".bin").toFile()
        file.writeBytes(bytes)
        file.deleteOnExit()
        return file
    }

    private fun synchsafe(value: Int): ByteArray = byteArrayOf(
        ((value shr 21) and 0x7F).toByte(),
        ((value shr 14) and 0x7F).toByte(),
        ((value shr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte()
    )

    private fun int32(value: Int): ByteArray = byteArrayOf(
        (value shr 24).toByte(), (value shr 16).toByte(),
        (value shr 8).toByte(), value.toByte()
    )

    @Test
    fun `id3v2 apic art is extracted`() {
        val body = ByteArrayOutputStream().apply {
            write(0) // Latin-1
            write("image/jpeg".toByteArray(Charsets.US_ASCII))
            write(0)
            write(3) // front cover
            write(0) // empty description
            write(art)
        }.toByteArray()
        val frame = ByteArrayOutputStream().apply {
            write("APIC".toByteArray(Charsets.US_ASCII))
            write(int32(body.size)) // ID3v2.3 frame size
            write(byteArrayOf(0, 0))
            write(body)
        }.toByteArray()
        val tag = ByteArrayOutputStream().apply {
            write("ID3".toByteArray(Charsets.US_ASCII))
            write(byteArrayOf(3, 0, 0))
            write(synchsafe(frame.size))
            write(frame)
        }.toByteArray()

        assertArrayEquals(art, EmbeddedCoverArt.extract(tempFile(tag)))
    }

    @Test
    fun `flac picture block art is extracted`() {
        val picture = ByteArrayOutputStream().apply {
            write(int32(3))
            write(int32(10)); write("image/jpeg".toByteArray(Charsets.US_ASCII))
            write(int32(0))
            write(ByteArray(16))
            write(int32(art.size)); write(art)
        }.toByteArray()
        val flac = ByteArrayOutputStream().apply {
            write("fLaC".toByteArray(Charsets.US_ASCII))
            write(0x86) // last block, type 6 (PICTURE)
            write(byteArrayOf(
                (picture.size shr 16).toByte(),
                (picture.size shr 8).toByte(),
                picture.size.toByte()
            ))
            write(picture)
        }.toByteArray()

        assertArrayEquals(art, EmbeddedCoverArt.extract(tempFile(flac)))
    }

    @Test
    fun `m4a covr art is extracted`() {
        fun atom(type: String, payload: ByteArray): ByteArray =
            ByteArrayOutputStream().apply {
                write(int32(payload.size + 8))
                write(type.toByteArray(Charsets.US_ASCII))
                write(payload)
            }.toByteArray()

        val data = atom(
            "data",
            ByteArrayOutputStream().apply {
                write(int32(13)) // jpeg type flag
                write(int32(0))
                write(art)
            }.toByteArray()
        )
        val file = ByteArrayOutputStream().apply {
            write(atom("ftyp", "M4A ".toByteArray(Charsets.US_ASCII)))
            write(atom("moov", atom("udta", atom(
                "meta",
                ByteArrayOutputStream().apply {
                    write(ByteArray(4)) // version/flags
                    write(atom("ilst", atom("covr", data)))
                }.toByteArray()
            ))))
        }.toByteArray()

        assertArrayEquals(art, EmbeddedCoverArt.extract(tempFile(file)))
    }

    @Test
    fun `no art answers null instead of garbage`() {
        assertNull(EmbeddedCoverArt.extract(tempFile(byteArrayOf(1, 2, 3))))
        assertNull(
            EmbeddedCoverArt.extract(
                tempFile("ID3".toByteArray(Charsets.US_ASCII) + ByteArray(20))
            )
        )
    }

    @Test
    fun `id3v2_2 pic art is extracted`() {
        val body = ByteArrayOutputStream().apply {
            write(0) // Latin-1
            write("JPG".toByteArray(Charsets.US_ASCII))
            write(3) // front cover
            write(0) // empty description
            write(art)
        }.toByteArray()
        val frame = ByteArrayOutputStream().apply {
            write("PIC".toByteArray(Charsets.US_ASCII))
            write(byteArrayOf(
                (body.size shr 16).toByte(),
                (body.size shr 8).toByte(),
                body.size.toByte()
            ))
            write(body)
        }.toByteArray()
        val tag = ByteArrayOutputStream().apply {
            write("ID3".toByteArray(Charsets.US_ASCII))
            write(byteArrayOf(2, 0, 0))
            write(synchsafe(frame.size))
            write(frame)
        }.toByteArray()
        assertArrayEquals(art, EmbeddedCoverArt.extract(tempFile(tag)))
    }

    @Test
    fun `ogg metadata block picture art is extracted`() {
        val picture = ByteArrayOutputStream().apply {
            write(int32(3))
            write(int32(10)); write("image/jpeg".toByteArray(Charsets.US_ASCII))
            write(int32(0))
            write(ByteArray(16))
            write(int32(art.size)); write(art)
        }.toByteArray()
        val encoded = java.util.Base64.getEncoder().encodeToString(picture)
        val ogg = ByteArrayOutputStream().apply {
            write("OggS".toByteArray(Charsets.US_ASCII))
            write(ByteArray(40))
            write("METADATA_BLOCK_PICTURE=".toByteArray(Charsets.US_ASCII))
            write(encoded.toByteArray(Charsets.US_ASCII))
            write(0)
        }.toByteArray()
        assertArrayEquals(art, EmbeddedCoverArt.extract(tempFile(ogg)))
        assertArrayEquals(art, EmbeddedCoverArt.extractFromBytes(ogg))
    }
}
