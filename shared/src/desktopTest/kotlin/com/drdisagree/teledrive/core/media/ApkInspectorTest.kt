package com.drdisagree.teledrive.core.media

import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Builds a synthetic modern APK — binary manifest, resources.arsc,
 * adaptive-icon XML pointing at obfuscated layer paths — and checks
 * the inspector resolves the true icon and facts from it.
 */
class ApkInspectorTest {

    @Test
    fun `adaptive icon and manifest facts resolve through resources arsc`() {
        val apk = syntheticApk()
        val info = ApkInspector.inspect(apk)
        assertNotNull(info)
        info!!
        assertEquals("com.example.app", info.packageName)
        assertEquals("My App", info.label)
        assertEquals("1.2", info.versionName)
        assertEquals(42L, info.versionCode)
        assertEquals(24, info.minSdk)
        assertEquals(34, info.targetSdk)
        assertEquals(
            listOf("android.permission.INTERNET", "android.permission.CAMERA"),
            info.permissions
        )
        assertEquals("res/ab.png", info.adaptiveForegroundPath)
        assertEquals("res/cd.png", info.adaptiveBackgroundPath)
        assertTrue(info.hasAdaptiveIcon)

        // The desktop extractor composites the layers into a PNG.
        val icon = ApkIconExtractor.extractIconBytes(apk)
        assertNotNull(icon)
        val image = ImageIO.read(icon!!.inputStream())
        assertNotNull(image)
        assertTrue(image.width >= 432)
    }

    @Test
    fun `entry provider inspection needs only manifest and resources`() {
        // The ranged online path: only these entries are fetched from
        // a several-hundred-MB APK.
        val apk = syntheticApk()
        val fetched = mutableListOf<String>()
        val info = java.util.zip.ZipFile(apk).use { zip ->
            ApkInspector.inspectEntries { name ->
                fetched += name
                zip.getEntry(name)?.let { entry ->
                    zip.getInputStream(entry).use { it.readBytes() }
                }
            }
        }
        assertNotNull(info)
        assertEquals("com.example.app", info!!.packageName)
        assertEquals(2, info.permissions.size)
        assertTrue(fetched.all { it == "AndroidManifest.xml" || it == "resources.arsc" ||
            it.endsWith(".xml") })
    }

    @Test
    fun `zip fallback prefers the densest launcher icon`() {
        val file = File.createTempFile("fallback", ".apk")
        file.deleteOnExit()
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("res/mipmap-mdpi/ic_launcher.png"))
            zip.write(byteArrayOf(1, 2, 3))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("res/mipmap-xxxhdpi/ic_launcher.png"))
            zip.write(byteArrayOf(9, 9, 9, 9))
            zip.closeEntry()
        }
        val icon = ApkIconExtractor.extractIconBytes(file)
        assertEquals(listOf<Byte>(9, 9, 9, 9), icon?.toList())
    }

    // -- synthetic APK ------------------------------------------------

    private fun syntheticApk(): File {
        val file = File.createTempFile("synthetic", ".apk")
        file.deleteOnExit()
        ZipOutputStream(file.outputStream()).use { zip ->
            fun entry(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            entry("AndroidManifest.xml", manifestXml())
            entry("resources.arsc", resourcesArsc())
            entry("res/mipmap-anydpi-v26/ic_launcher.xml", adaptiveXml())
            entry("res/ab.png", png(Color.RED))
            entry("res/cd.png", png(Color.BLUE))
            entry("res/mipmap-mdpi/ic_launcher.png", png(Color.GREEN))
        }
        return file
    }

    private fun png(color: Color): ByteArray {
        val image = BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        graphics.color = color
        graphics.fillRect(0, 0, 48, 48)
        graphics.dispose()
        return ByteArrayOutputStream().use { output ->
            ImageIO.write(image, "png", output)
            output.toByteArray()
        }
    }

    private data class Attr(val name: String, val type: Int, val data: Int, val raw: String? = null)

    private fun manifestXml(): ByteArray {
        val strings = listOf(
            "manifest", "package", "com.example.app", "versionCode", "versionName", "1.2",
            "uses-sdk", "minSdkVersion", "targetSdkVersion",
            "application", "label", "My App", "icon",
            "uses-permission", "name",
            "android.permission.INTERNET", "android.permission.CAMERA"
        )
        return axml(
            strings,
            listOf(
                "manifest" to listOf(
                    Attr("package", TYPE_STRING, strings.indexOf("com.example.app"), "com.example.app"),
                    Attr("versionCode", TYPE_INT, 42),
                    Attr("versionName", TYPE_STRING, strings.indexOf("1.2"), "1.2")
                ),
                "uses-sdk" to listOf(
                    Attr("minSdkVersion", TYPE_INT, 24),
                    Attr("targetSdkVersion", TYPE_INT, 34)
                ),
                "uses-permission" to listOf(
                    Attr(
                        "name", TYPE_STRING,
                        strings.indexOf("android.permission.INTERNET"),
                        "android.permission.INTERNET"
                    )
                ),
                "uses-permission" to listOf(
                    Attr(
                        "name", TYPE_STRING,
                        strings.indexOf("android.permission.CAMERA"),
                        "android.permission.CAMERA"
                    )
                ),
                "application" to listOf(
                    Attr("label", TYPE_STRING, strings.indexOf("My App"), "My App"),
                    Attr("icon", TYPE_REFERENCE, ICON_RES_ID)
                )
            )
        )
    }

    private fun adaptiveXml(): ByteArray {
        val strings = listOf("adaptive-icon", "background", "foreground", "drawable")
        return axml(
            strings,
            listOf(
                "adaptive-icon" to emptyList(),
                "background" to listOf(Attr("drawable", TYPE_REFERENCE, BACKGROUND_RES_ID)),
                "foreground" to listOf(Attr("drawable", TYPE_REFERENCE, FOREGROUND_RES_ID))
            )
        )
    }

    /** Minimal binary XML: string pool + start-element chunks. */
    private fun axml(
        strings: List<String>,
        elements: List<Pair<String, List<Attr>>>
    ): ByteArray {
        val pool = stringPool(strings)
        val body = ByteArrayOutputStream()
        body.write(pool)
        for ((elementName, attrs) in elements) {
            val chunkSize = 36 + attrs.size * 20
            val chunk = buffer(chunkSize)
            chunk.putShort(0x0102.toShort())
            chunk.putShort(16)
            chunk.putInt(chunkSize)
            chunk.putInt(0) // line
            chunk.putInt(-1) // comment
            chunk.putInt(-1) // namespace
            chunk.putInt(strings.indexOf(elementName))
            chunk.putShort(20) // attributeStart
            chunk.putShort(20) // attributeSize
            chunk.putShort(attrs.size.toShort())
            chunk.putShort(0)
            chunk.putShort(0)
            chunk.putShort(0)
            for (attr in attrs) {
                chunk.putInt(-1)
                chunk.putInt(strings.indexOf(attr.name))
                chunk.putInt(attr.raw?.let { strings.indexOf(it) } ?: -1)
                chunk.putShort(8)
                chunk.put(0)
                chunk.put(attr.type.toByte())
                chunk.putInt(attr.data)
            }
            body.write(chunk.array())
        }
        val file = buffer(8)
        file.putShort(0x0003)
        file.putShort(8)
        file.putInt(8 + body.size())
        return file.array() + body.toByteArray()
    }

    private fun resourcesArsc(): ByteArray {
        val paths = listOf(
            "res/mipmap-anydpi-v26/ic_launcher.xml",
            "res/ab.png",
            "res/cd.png",
            "res/mipmap-mdpi/ic_launcher.png"
        )
        // One type chunk per config; entry index 0 = icon, 1 = fg, 2 = bg.
        fun typeChunk(density: Int, values: Map<Int, Int>): ByteArray {
            val entryCount = 3
            val headerSize = 20 + 64 // chunk header + config
            val entriesStart = headerSize + entryCount * 4
            val entrySize = 16
            val chunkSize = entriesStart + values.size * entrySize
            val chunk = buffer(chunkSize)
            chunk.putShort(0x0201)
            chunk.putShort(headerSize.toShort())
            chunk.putInt(chunkSize)
            chunk.put(0x0d) // type id: mipmap
            chunk.put(0)
            chunk.putShort(0)
            chunk.putInt(entryCount)
            chunk.putInt(entriesStart)
            // config: size then fields; density u16 at config+14
            val configAt = chunk.position()
            chunk.putInt(64)
            chunk.position(configAt + 14)
            chunk.putShort(density.toShort())
            chunk.position(headerSize)
            var nextOffset = 0
            val offsets = IntArray(entryCount) { -1 }
            for (index in values.keys.sorted()) {
                offsets[index] = nextOffset
                nextOffset += entrySize
            }
            offsets.forEach { chunk.putInt(it) }
            for (index in values.keys.sorted()) {
                chunk.putShort(8) // entry size
                chunk.putShort(0) // flags
                chunk.putInt(index) // key index
                chunk.putShort(8) // value size
                chunk.put(0)
                chunk.put(TYPE_STRING.toByte())
                chunk.putInt(values.getValue(index))
            }
            return chunk.array()
        }

        val packageBody = ByteArrayOutputStream()
        packageBody.write(typeChunk(0xFFFE, mapOf(0 to 0)))
        packageBody.write(typeChunk(640, mapOf(1 to 1, 2 to 2)))
        packageBody.write(typeChunk(160, mapOf(0 to 3)))

        val packageHeaderSize = 288
        val packageChunk = buffer(packageHeaderSize)
        packageChunk.putShort(0x0200)
        packageChunk.putShort(packageHeaderSize.toShort())
        packageChunk.putInt(packageHeaderSize + packageBody.size())
        packageChunk.putInt(0x7f)

        val pool = stringPool(paths)
        val header = buffer(12)
        header.putShort(0x0002)
        header.putShort(12)
        header.putInt(12 + pool.size + packageHeaderSize + packageBody.size())
        header.putInt(1)
        return header.array() + pool + packageChunk.array() + packageBody.toByteArray()
    }

    /** UTF-8 string pool chunk. */
    private fun stringPool(strings: List<String>): ByteArray {
        val encoded = strings.map { it.toByteArray(Charsets.UTF_8) }
        val offsets = mutableListOf<Int>()
        val data = ByteArrayOutputStream()
        for ((index, bytes) in encoded.withIndex()) {
            offsets += data.size()
            data.write(strings[index].length)
            data.write(bytes.size)
            data.write(bytes)
            data.write(0)
        }
        while (data.size() % 4 != 0) data.write(0)
        val headerSize = 28
        val stringsStart = headerSize + strings.size * 4
        val chunk = buffer(stringsStart + data.size())
        chunk.putShort(0x0001)
        chunk.putShort(headerSize.toShort())
        chunk.putInt(stringsStart + data.size())
        chunk.putInt(strings.size)
        chunk.putInt(0)
        chunk.putInt(0x100) // UTF-8 flag
        chunk.putInt(stringsStart)
        chunk.putInt(0)
        offsets.forEach { chunk.putInt(it) }
        chunk.put(data.toByteArray())
        return chunk.array()
    }

    private fun buffer(size: Int): ByteBuffer =
        ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)

    private companion object {
        const val TYPE_REFERENCE = 0x01
        const val TYPE_STRING = 0x03
        const val TYPE_INT = 0x10
        const val ICON_RES_ID = 0x7f0d0000
        const val FOREGROUND_RES_ID = 0x7f0d0001
        const val BACKGROUND_RES_ID = 0x7f0d0002
    }
}
