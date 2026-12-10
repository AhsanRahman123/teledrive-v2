package com.drdisagree.teledrive.core.media

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

internal expect fun platformApkIconBytes(file: File): ByteArray?

object ApkIconExtractor {

    /**
     * The platform renders the true adaptive icon where it can; elsewhere the best-scoring image in
     * the archive stands in.
     */
    fun extractIconBytes(file: File): ByteArray? {
        if (!file.exists() || !file.isFile) return null
        platformApkIconBytes(file)?.takeIf { it.isNotEmpty() }?.let { return it }
        return zipEntryIconBytes(file)
    }

    private fun zipEntryIconBytes(file: File): ByteArray? = runCatching {
        ZipFile(file).use { zip ->
            var bestEntry: ZipEntry? = null
            var maxScore = -1L
            val entries = zip.entries()
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val name = entry.name.lowercase()
                val isImage = name.endsWith(".png") || name.endsWith(".webp") ||
                        name.endsWith(".jpg") || name.endsWith(".jpeg")
                if (!isImage) continue

                val priority = when {
                    name.contains("ic_launcher_foreground") -> 90
                    name.contains("ic_launcher") && !name.contains("round") -> 100
                    name.contains("ic_launcher") -> 80
                    name.contains("app_icon") -> 50
                    name.contains("icon") -> 20
                    name.contains("res/mipmap") || name.contains("res/drawable") -> 10
                    else -> 1
                }
                // Density breaks ties inside one priority band: the
                // xxxhdpi copy is the sharp one, not the mdpi one.
                val density = when {
                    name.contains("xxxhdpi") -> 640
                    name.contains("xxhdpi") -> 480
                    name.contains("xhdpi") -> 320
                    name.contains("hdpi") -> 240
                    name.contains("mdpi") -> 160
                    name.contains("ldpi") -> 120
                    else -> 0
                }
                val score = priority * 10_000_000L + density * 10_000L +
                    entry.size.coerceAtMost(9_999L)
                if (score > maxScore) {
                    maxScore = score
                    bestEntry = entry
                }
            }
            bestEntry?.let { entry ->
                zip.getInputStream(entry).use { stream -> stream.readBytes() }
            }
        }
    }.getOrNull()
}
