package com.drdisagree.teledrive.desktop.ui.image

import com.drew.imaging.ImageMetadataReader
import com.drew.metadata.Metadata
import com.drew.metadata.exif.ExifIFD0Directory
import com.drew.metadata.exif.ExifSubIFDDirectory
import com.drew.metadata.exif.GpsDirectory
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.math.roundToLong

/** The EXIF facts the viewer's info panel shows, in display order. */
enum class ImageInfoKind {
    CAMERA,
    LENS,
    TAKEN,
    EXPOSURE,
    APERTURE,
    ISO,
    FOCAL_LENGTH,
    LOCATION,
    SOFTWARE
}

data class ImageInfoEntry(val kind: ImageInfoKind, val value: String)

/**
 * EXIF reading for the image viewer's info panel, via metadata-extractor
 * (pure Java, desktop only). Any failure — no EXIF, an unreadable file, a
 * format the library does not know — answers an empty list: the panel then
 * shows the plain file facts only, never an invented value.
 */
object ImageExifReader {

    fun read(file: File): List<ImageInfoEntry> = runCatching {
        entries(ImageMetadataReader.readMetadata(file))
    }.getOrDefault(emptyList())

    fun read(bytes: ByteArray): List<ImageInfoEntry> = runCatching {
        entries(
            ImageMetadataReader.readMetadata(
                ByteArrayInputStream(bytes),
                bytes.size.toLong()
            )
        )
    }.getOrDefault(emptyList())

    private fun entries(metadata: Metadata): List<ImageInfoEntry> {
        val result = mutableListOf<ImageInfoEntry>()
        val ifd0 = metadata.getFirstDirectoryOfType(ExifIFD0Directory::class.java)
        val sub = metadata.getFirstDirectoryOfType(ExifSubIFDDirectory::class.java)

        val make = ifd0?.getString(ExifIFD0Directory.TAG_MAKE)?.trim().orEmpty()
        val model = ifd0?.getString(ExifIFD0Directory.TAG_MODEL)?.trim().orEmpty()
        val camera = when {
            make.isEmpty() -> model
            model.isEmpty() -> make
            model.startsWith(make) -> model
            else -> "$make $model"
        }
        if (camera.isNotEmpty()) result += ImageInfoEntry(ImageInfoKind.CAMERA, camera)

        sub?.getString(ExifSubIFDDirectory.TAG_LENS_MODEL)?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { result += ImageInfoEntry(ImageInfoKind.LENS, it) }

        sub?.getString(ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL)?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { result += ImageInfoEntry(ImageInfoKind.TAKEN, formatExifDateTime(it)) }

        sub?.getRational(ExifSubIFDDirectory.TAG_EXPOSURE_TIME)?.let { exposure ->
            result += ImageInfoEntry(ImageInfoKind.EXPOSURE, formatExposure(exposure.toDouble()))
        }
        sub?.getRational(ExifSubIFDDirectory.TAG_F_NUMBER)?.let { fNumber ->
            result += ImageInfoEntry(ImageInfoKind.APERTURE, "f/${formatDecimal(fNumber.toDouble())}")
        }
        sub?.getInteger(ExifSubIFDDirectory.TAG_ISO_EQUIVALENT)?.let { iso ->
            result += ImageInfoEntry(ImageInfoKind.ISO, iso.toString())
        }
        sub?.getRational(ExifSubIFDDirectory.TAG_FOCAL_LENGTH)?.let { focal ->
            result += ImageInfoEntry(ImageInfoKind.FOCAL_LENGTH, "${formatDecimal(focal.toDouble())} mm")
        }

        metadata.getFirstDirectoryOfType(GpsDirectory::class.java)
            ?.geoLocation
            ?.let { location ->
                result += ImageInfoEntry(
                    ImageInfoKind.LOCATION,
                    formatCoordinate(location.latitude, "N", "S") + ", " +
                            formatCoordinate(location.longitude, "E", "W")
                )
            }

        ifd0?.getString(ExifIFD0Directory.TAG_SOFTWARE)?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { result += ImageInfoEntry(ImageInfoKind.SOFTWARE, it) }

        return result
    }

    /** EXIF writes "2024:05:06 07:08:09"; the panel shows "2024-05-06 07:08:09". */
    private fun formatExifDateTime(raw: String): String {
        val parts = raw.split(" ", limit = 2)
        val date = parts[0].replace(':', '-')
        return if (parts.size == 2) "$date ${parts[1]}" else date
    }

    private fun formatExposure(seconds: Double): String {
        if (seconds <= 0.0) return "0 s"
        if (seconds < 1.0) {
            val denominator = (1.0 / seconds).roundToLong()
            if (denominator > 0 && kotlin.math.abs(1.0 / denominator - seconds) < 0.001) {
                return "1/$denominator s"
            }
        }
        return "${formatDecimal(seconds)} s"
    }

    private fun formatCoordinate(value: Double, positive: String, negative: String): String =
        "${formatDecimal(kotlin.math.abs(value))}° ${if (value >= 0) positive else negative}"

    /** 2.8 stays "2.8", 24.0 becomes "24", 0.016 stays "0.02" at worst — never "2.8000000001". */
    private fun formatDecimal(value: Double): String {
        val rounded = (value * 100).roundToLong() / 100.0
        return if (rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }
}
