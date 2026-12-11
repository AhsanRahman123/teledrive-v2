package com.drdisagree.teledrive.core.media

import java.io.File
import java.util.zip.ZipFile

/**
 * Reads what an APK says about itself without Android: the binary
 * AndroidManifest.xml (package, version, SDK levels, label/icon
 * resource ids) and resources.arsc (resource id -> file path per
 * density, following references), including adaptive-icon XML whose
 * foreground/background layers are resolved to real entries.
 *
 * This is what lets the desktop preview show the app's true icon:
 * modern APKs keep no plainly-named ic_launcher.png — the icon is an
 * adaptive-icon XML in mipmap-anydpi-v26 pointing at layers whose
 * paths only resources.arsc knows (often obfuscated res/xx.png).
 */
data class ApkInfo(
    val packageName: String? = null,
    val label: String? = null,
    val versionName: String? = null,
    val versionCode: Long? = null,
    val minSdk: Int? = null,
    val targetSdk: Int? = null,
    /** Zip entry holding the best raster icon, when one exists. */
    val iconEntryPath: String? = null,
    /** Adaptive-icon layers, when the icon is an adaptive icon. */
    val adaptiveForegroundPath: String? = null,
    val adaptiveBackgroundPath: String? = null,
    /** Adaptive background as ARGB when it is a plain colour. */
    val adaptiveBackgroundColor: Int? = null,
    /** Declared uses-permission names, in manifest order. */
    val permissions: List<String> = emptyList()
) {
    val hasAdaptiveIcon: Boolean
        get() = adaptiveForegroundPath != null &&
            (adaptiveBackgroundPath != null || adaptiveBackgroundColor != null)
}

object ApkInspector {

    fun inspect(file: File): ApkInfo? = runCatching {
        if (!file.isFile) return null
        ZipFile(file).use { zip ->
            inspectEntries { name ->
                zip.getEntry(name)?.let { entry ->
                    zip.getInputStream(entry).use { stream -> stream.readBytes() }
                }
            }
        }
    }.getOrNull()

    /**
     * The same inspection over an entry-bytes provider — the ranged
     * online path, where only AndroidManifest.xml, resources.arsc and
     * the icon entries are fetched from a several-hundred-MB APK,
     * never the whole file.
     */
    fun inspectEntries(entryBytes: (String) -> ByteArray?): ApkInfo? = runCatching {
        val manifestBytes = entryBytes("AndroidManifest.xml") ?: return null
        val manifest = BinaryXml.parse(manifestBytes) ?: return null
        val resources = entryBytes("resources.arsc")?.let { ResourceTable.parse(it) }

        var info = ApkInfo(
            packageName = manifest.attr("manifest", "package")?.stringValue,
            versionName = manifest.attr("manifest", "versionName")?.let { attr ->
                attr.stringValue ?: attr.reference?.let { resources?.resolveString(it) }
            },
            versionCode = manifest.attr("manifest", "versionCode")?.intValue?.toLong(),
            minSdk = manifest.attr("uses-sdk", "minSdkVersion")?.intValue,
            targetSdk = manifest.attr("uses-sdk", "targetSdkVersion")?.intValue,
            permissions = manifest.elements
                .filter {
                    it.name == "uses-permission" ||
                        it.name == "uses-permission-sdk-23"
                }
                .mapNotNull { it.attr("name")?.stringValue }
                .distinct()
        )
        val application = manifest.element("application")
        val labelAttr = application?.attr("label")
        info = info.copy(
            label = labelAttr?.stringValue
                ?: labelAttr?.reference?.let { resources?.resolveString(it) }
        )

        // android:icon, falling back to android:roundIcon.
        val iconRef = application?.attr("icon")?.reference
            ?: application?.attr("roundIcon")?.reference
        if (iconRef != null && resources != null) {
            info = resolveIcon(entryBytes, resources, iconRef, info)
        }
        info
    }.getOrNull()

    private fun resolveIcon(
        entryBytes: (String) -> ByteArray?,
        resources: ResourceTable,
        iconRef: Int,
        info: ApkInfo
    ): ApkInfo {
        val candidates = resources.resolveAll(iconRef)
        // An adaptive-icon XML (anydpi) is the true modern icon; a
        // raster at the highest density is the classic one.
        val adaptive = candidates
            .filter { it.stringValue?.endsWith(".xml", ignoreCase = true) == true }
            .maxByOrNull { it.density }
        if (adaptive?.stringValue != null) {
            val layers = parseAdaptiveIcon(entryBytes, resources, adaptive.stringValue)
            if (layers != null) return info.copy(
                adaptiveForegroundPath = layers.first,
                adaptiveBackgroundPath = layers.second,
                adaptiveBackgroundColor = layers.third
            )
        }
        val raster = candidates
            .filter { candidate ->
                val path = candidate.stringValue?.lowercase() ?: return@filter false
                path.endsWith(".png") || path.endsWith(".webp") ||
                    path.endsWith(".jpg") || path.endsWith(".jpeg")
            }
            .maxByOrNull { it.density }
        return info.copy(iconEntryPath = raster?.stringValue)
    }

    /** Returns (foreground path, background path, background colour). */
    private fun parseAdaptiveIcon(
        entryBytes: (String) -> ByteArray?,
        resources: ResourceTable,
        entryPath: String
    ): Triple<String?, String?, Int?>? {
        val bytes = entryBytes(entryPath) ?: return null
        val xml = BinaryXml.parse(bytes) ?: return null
        fun layer(elementName: String): Pair<String?, Int?> {
            val attr = xml.element(elementName)?.attr("drawable") ?: return null to null
            attr.colorValue?.let { return null to it }
            val ref = attr.reference ?: return null to null
            val candidates = resources.resolveAll(ref)
            val raster = candidates
                .filter { candidate ->
                    val path = candidate.stringValue?.lowercase() ?: return@filter false
                    path.endsWith(".png") || path.endsWith(".webp") ||
                        path.endsWith(".jpg") || path.endsWith(".jpeg")
                }
                .maxByOrNull { it.density }
            if (raster?.stringValue != null) return raster.stringValue to null
            val colour = candidates.firstNotNullOfOrNull { it.colorValue }
            return null to colour
        }
        val (foreground, _) = layer("foreground")
        val (background, backgroundColour) = layer("background")
        if (foreground == null) return null
        return Triple(foreground, background, backgroundColour)
    }
}

/** One typed attribute value from binary XML. */
internal data class XmlAttr(
    val name: String,
    val stringValue: String?,
    val reference: Int?,
    val intValue: Int?,
    val colorValue: Int?
)

internal data class XmlElement(val name: String, val attrs: List<XmlAttr>) {
    fun attr(name: String): XmlAttr? = attrs.firstOrNull { it.name == name }
}

/** Minimal Android binary XML (AXML) reader: elements + typed attrs. */
internal class BinaryXml private constructor(val elements: List<XmlElement>) {

    fun element(name: String): XmlElement? = elements.firstOrNull { it.name == name }

    fun attr(elementName: String, attrName: String): XmlAttr? =
        element(elementName)?.attr(attrName)

    companion object {
        private const val CHUNK_STRING_POOL = 0x0001
        private const val CHUNK_START_ELEMENT = 0x0102
        private const val TYPE_REFERENCE = 0x01
        private const val TYPE_STRING = 0x03
        private const val TYPE_INT_DEC = 0x10
        private const val TYPE_INT_HEX = 0x11
        private const val TYPE_FIRST_COLOR = 0x1c
        private const val TYPE_LAST_COLOR = 0x1f
        private const val NO_INDEX = -1

        fun parse(bytes: ByteArray): BinaryXml? = runCatching {
            val reader = LeReader(bytes)
            if (bytes.size < 8) return null
            var strings: List<String> = emptyList()
            val elements = mutableListOf<XmlElement>()
            var offset = reader.u16(2).toInt() // headerSize of the file chunk
            if (offset <= 0) offset = 8
            while (offset + 8 <= bytes.size) {
                val type = reader.u16(offset).toInt()
                val headerSize = reader.u16(offset + 2).toInt()
                val chunkSize = reader.u32(offset + 4).toInt()
                if (chunkSize < 8 || offset + chunkSize > bytes.size + 8) break
                when (type) {
                    CHUNK_STRING_POOL ->
                        strings = StringPool.parse(bytes, offset)
                    CHUNK_START_ELEMENT -> {
                        val nameIndex = reader.u32(offset + 20).toInt()
                        val attributeStart = reader.u16(offset + 24).toInt()
                        val attributeSize = reader.u16(offset + 26).toInt()
                        val attributeCount = reader.u16(offset + 28).toInt()
                        val attrs = mutableListOf<XmlAttr>()
                        for (i in 0 until attributeCount) {
                            val at = offset + 16 + attributeStart + i * attributeSize
                            if (at + 20 > bytes.size) break
                            val attrName = strings.getOrNull(reader.u32(at + 4).toInt())
                                ?: continue
                            val rawIndex = reader.u32(at + 8).toInt()
                            val dataType = bytes[at + 15].toInt() and 0xFF
                            val data = reader.u32(at + 16).toInt()
                            attrs += XmlAttr(
                                name = attrName,
                                stringValue = when {
                                    rawIndex != NO_INDEX -> strings.getOrNull(rawIndex)
                                    dataType == TYPE_STRING -> strings.getOrNull(data)
                                    else -> null
                                },
                                reference = if (dataType == TYPE_REFERENCE) data else null,
                                intValue = if (dataType == TYPE_INT_DEC ||
                                    dataType == TYPE_INT_HEX
                                ) data else null,
                                colorValue = if (dataType in
                                    TYPE_FIRST_COLOR..TYPE_LAST_COLOR
                                ) data else null
                            )
                        }
                        elements += XmlElement(
                            name = strings.getOrNull(nameIndex).orEmpty(),
                            attrs = attrs
                        )
                    }
                }
                if (chunkSize <= 0) break
                offset += chunkSize
            }
            if (elements.isEmpty()) null else BinaryXml(elements)
        }.getOrNull()
    }
}

/** Android string-pool chunk (UTF-8 or UTF-16), shared by AXML/arsc. */
internal object StringPool {

    fun parse(bytes: ByteArray, chunkOffset: Int): List<String> {
        val reader = LeReader(bytes)
        val stringCount = reader.u32(chunkOffset + 8).toInt()
        val flags = reader.u32(chunkOffset + 16).toInt()
        val stringsStart = reader.u32(chunkOffset + 20).toInt()
        val utf8 = flags and 0x100 != 0
        val headerSize = reader.u16(chunkOffset + 2).toInt()
        val result = ArrayList<String>(stringCount)
        for (i in 0 until stringCount) {
            val entryOffset = reader.u32(chunkOffset + headerSize + i * 4).toInt()
            val at = chunkOffset + stringsStart + entryOffset
            result += if (at in bytes.indices) {
                if (utf8) readUtf8(bytes, at) else readUtf16(bytes, at)
            } else {
                ""
            }
        }
        return result
    }

    private fun readUtf8(bytes: ByteArray, start: Int): String {
        var at = start
        // UTF-16 length, then UTF-8 length; each is 1-2 bytes with the
        // high bit marking the two-byte form.
        fun length(): Int {
            var value = bytes[at++].toInt() and 0xFF
            if (value and 0x80 != 0) {
                value = ((value and 0x7F) shl 8) or (bytes[at++].toInt() and 0xFF)
            }
            return value
        }
        length()
        val byteLength = length()
        val end = minOf(at + byteLength, bytes.size)
        return String(bytes, at, end - at, Charsets.UTF_8)
    }

    private fun readUtf16(bytes: ByteArray, start: Int): String {
        val reader = LeReader(bytes)
        var at = start
        var length = reader.u16(at).toInt(); at += 2
        if (length and 0x8000 != 0) {
            length = ((length and 0x7FFF) shl 16) or reader.u16(at).toInt()
            at += 2
        }
        val end = minOf(at + length * 2, bytes.size)
        return String(bytes, at, end - at, Charsets.UTF_16LE)
    }
}

/** One resolved resource value in one configuration. */
internal data class ResourceValue(
    val density: Int,
    val stringValue: String?,
    val reference: Int?,
    val colorValue: Int?
)

/** Minimal resources.arsc reader: resource id -> values per config. */
internal class ResourceTable private constructor(
    private val values: Map<Int, List<ResourceValue>>
) {

    /** All values for [resId], following reference chains. */
    fun resolveAll(resId: Int, depth: Int = 0): List<ResourceValue> {
        if (depth > 8) return emptyList()
        val direct = values[resId].orEmpty()
        val resolved = mutableListOf<ResourceValue>()
        for (value in direct) {
            val ref = value.reference
            if (ref != null && ref != resId) {
                resolved += resolveAll(ref, depth + 1).map {
                    it.copy(density = if (it.density == 0) value.density else it.density)
                }
            } else {
                resolved += value
            }
        }
        return resolved
    }

    fun resolveString(resId: Int): String? =
        resolveAll(resId).firstNotNullOfOrNull { it.stringValue }

    companion object {
        private const val CHUNK_STRING_POOL = 0x0001
        private const val CHUNK_TABLE = 0x0002
        private const val CHUNK_PACKAGE = 0x0200
        private const val CHUNK_TYPE = 0x0201
        private const val TYPE_REFERENCE = 0x01
        private const val TYPE_STRING = 0x03
        private const val TYPE_FIRST_COLOR = 0x1c
        private const val TYPE_LAST_COLOR = 0x1f
        private const val FLAG_COMPLEX = 0x0001
        private const val NO_ENTRY = -1

        fun parse(bytes: ByteArray): ResourceTable? = runCatching {
            val reader = LeReader(bytes)
            if (bytes.size < 12 || reader.u16(0).toInt() != CHUNK_TABLE) return null
            var globalStrings: List<String> = emptyList()
            val values = mutableMapOf<Int, MutableList<ResourceValue>>()
            var offset = reader.u16(2).toInt().takeIf { it > 0 } ?: 12
            while (offset + 8 <= bytes.size) {
                val type = reader.u16(offset).toInt()
                val chunkSize = reader.u32(offset + 4).toInt()
                if (chunkSize < 8) break
                when (type) {
                    CHUNK_STRING_POOL -> globalStrings = StringPool.parse(bytes, offset)
                    CHUNK_PACKAGE -> parsePackage(
                        bytes, offset, chunkSize, globalStrings, values
                    )
                }
                offset += chunkSize
            }
            if (values.isEmpty()) null else ResourceTable(values)
        }.getOrNull()

        private fun parsePackage(
            bytes: ByteArray,
            packageOffset: Int,
            packageSize: Int,
            globalStrings: List<String>,
            values: MutableMap<Int, MutableList<ResourceValue>>
        ) {
            val reader = LeReader(bytes)
            val headerSize = reader.u16(packageOffset + 2).toInt()
            val packageId = reader.u32(packageOffset + 8).toInt()
            var offset = packageOffset + headerSize
            val end = minOf(packageOffset + packageSize, bytes.size)
            while (offset + 8 <= end) {
                val type = reader.u16(offset).toInt()
                val chunkSize = reader.u32(offset + 4).toInt()
                if (chunkSize < 8) break
                if (type == CHUNK_TYPE) {
                    parseTypeChunk(
                        bytes, offset, packageId, globalStrings, values
                    )
                }
                offset += chunkSize
            }
        }

        private fun parseTypeChunk(
            bytes: ByteArray,
            chunkOffset: Int,
            packageId: Int,
            globalStrings: List<String>,
            values: MutableMap<Int, MutableList<ResourceValue>>
        ) {
            val reader = LeReader(bytes)
            val headerSize = reader.u16(chunkOffset + 2).toInt()
            val typeId = bytes[chunkOffset + 8].toInt() and 0xFF
            val entryCount = reader.u32(chunkOffset + 12).toInt()
            val entriesStart = reader.u32(chunkOffset + 16).toInt()
            // ResTable_config follows at +20; density is its u16 at +14.
            val configSize = if (chunkOffset + 24 <= bytes.size) {
                reader.u32(chunkOffset + 20).toInt()
            } else {
                0
            }
            val density = if (configSize >= 16 && chunkOffset + 36 <= bytes.size) {
                reader.u16(chunkOffset + 20 + 14).toInt()
            } else {
                0
            }
            for (index in 0 until entryCount) {
                val offsetAt = chunkOffset + headerSize + index * 4
                if (offsetAt + 4 > bytes.size) break
                val entryOffset = reader.u32(offsetAt).toInt()
                if (entryOffset == NO_ENTRY) continue
                val entryAt = chunkOffset + entriesStart + entryOffset
                if (entryAt + 16 > bytes.size) continue
                val entryFlags = reader.u16(entryAt + 2).toInt()
                if (entryFlags and FLAG_COMPLEX != 0) continue
                val valueAt = entryAt + 8
                val dataType = bytes[valueAt + 3].toInt() and 0xFF
                val data = reader.u32(valueAt + 4).toInt()
                val resId = (packageId shl 24) or (typeId shl 16) or index
                values.getOrPut(resId) { mutableListOf() } += ResourceValue(
                    density = density,
                    stringValue = if (dataType == TYPE_STRING) {
                        globalStrings.getOrNull(data)
                    } else {
                        null
                    },
                    reference = if (dataType == TYPE_REFERENCE) data else null,
                    colorValue = if (dataType in TYPE_FIRST_COLOR..TYPE_LAST_COLOR) {
                        data
                    } else {
                        null
                    }
                )
            }
        }
    }
}

/** Little-endian reads over a byte array; out-of-range reads as 0. */
internal class LeReader(private val bytes: ByteArray) {
    fun u16(at: Int): Int =
        if (at < 0 || at + 2 > bytes.size) 0
        else (bytes[at].toInt() and 0xFF) or ((bytes[at + 1].toInt() and 0xFF) shl 8)

    fun u32(at: Int): Long =
        if (at < 0 || at + 4 > bytes.size) 0L
        else (bytes[at].toLong() and 0xFF) or
            ((bytes[at + 1].toLong() and 0xFF) shl 8) or
            ((bytes[at + 2].toLong() and 0xFF) shl 16) or
            ((bytes[at + 3].toLong() and 0xFF) shl 24)
}
