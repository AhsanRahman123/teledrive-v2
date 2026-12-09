package com.drdisagree.teledrive.desktop.ui.image

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * EXIF reading against two checked-in fixtures: exif_sample.jpg carries a
 * hand-built TIFF (Make TestMake, Model "TestModel X1", taken 2024:05:06
 * 07:08:09, exposure 1/125, f/2.8, ISO 200, focal 24 mm); plain.jpg has no
 * EXIF at all and must answer honestly empty.
 */
class ImageExifReaderTest {

    private fun fixture(name: String): File =
        File(requireNotNull(javaClass.getResource("/$name")).toURI())

    @Test
    fun readsTheCameraFacts() {
        val entries = ImageExifReader.read(fixture("exif_sample.jpg"))
            .associate { it.kind to it.value }
        assertEquals("TestMake TestModel X1", entries[ImageInfoKind.CAMERA])
        assertEquals("2024-05-06 07:08:09", entries[ImageInfoKind.TAKEN])
        assertEquals("1/125 s", entries[ImageInfoKind.EXPOSURE])
        assertEquals("f/2.8", entries[ImageInfoKind.APERTURE])
        assertEquals("200", entries[ImageInfoKind.ISO])
        assertEquals("24 mm", entries[ImageInfoKind.FOCAL_LENGTH])
    }

    @Test
    fun readsFromBytesToo() {
        val bytes = fixture("exif_sample.jpg").readBytes()
        val entries = ImageExifReader.read(bytes)
        assertTrue(entries.any { it.kind == ImageInfoKind.CAMERA })
    }

    @Test
    fun noExifAnswersEmptyNotInvented() {
        assertTrue(ImageExifReader.read(fixture("plain.jpg")).isEmpty())
        assertTrue(ImageExifReader.read(byteArrayOf(1, 2, 3)).isEmpty())
        assertTrue(ImageExifReader.read(File("does-not-exist.jpg")).isEmpty())
    }
}
