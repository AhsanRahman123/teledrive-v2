package com.drdisagree.teledrive.core.files

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * "Compress to zip" (spec §3.4): writes the given local files into one
 * zip. A source that cannot be read does not stop the archive — its
 * name comes back in the result so the caller can name the failure,
 * the queue discipline of one bad item never wedging the rest.
 */
object ZipCompressor {

    /** Returns the display names of the sources that could not be added. */
    fun zip(sources: List<Pair<File, String>>, target: File): List<String> {
        val failures = mutableListOf<String>()
        val usedNames = mutableSetOf<String>()
        target.outputStream().buffered().use { raw ->
            ZipOutputStream(raw).use { zip ->
                for ((source, displayName) in sources) {
                    if (!source.isFile) {
                        failures += displayName
                        continue
                    }
                    val entryName = uniqueName(displayName, usedNames)
                    runCatching {
                        zip.putNextEntry(ZipEntry(entryName))
                        source.inputStream().buffered().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }.onFailure { failures += displayName }
                }
            }
        }
        return failures
    }

    private fun uniqueName(name: String, used: MutableSet<String>): String {
        if (used.add(name)) return name
        val dot = name.lastIndexOf('.')
        val stem = if (dot > 0) name.substring(0, dot) else name
        val extension = if (dot > 0) name.substring(dot) else ""
        var counter = 2
        while (true) {
            val candidate = "$stem ($counter)$extension"
            if (used.add(candidate)) return candidate
            counter++
        }
    }
}
