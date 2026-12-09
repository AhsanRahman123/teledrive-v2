package com.drdisagree.teledrive.core.diagnostics

import com.drdisagree.teledrive.core.files.ZipCompressor
import com.drdisagree.teledrive.domain.diagnostics.DiagnosticsSnapshot
import com.drdisagree.teledrive.domain.diagnostics.StorageUse
import java.io.File
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsReportTest {

    @Test
    fun `report carries versions frames storage settings and log tail`() {
        val report = DiagnosticsReport.build(
            appVersion = "2.0.0",
            platform = "Windows 11",
            snapshot = DiagnosticsSnapshot(
                frameSummary = "  frames: 1200",
                storage = listOf(StorageUse("Cache", 2048)),
                recentLogLines = listOf("12:00:01 I Sync sync pass complete")
            ),
            settingsSummary = listOf("Theme" to "DARK")
        )
        assertTrue(report.contains("App version: 2.0.0"))
        assertTrue(report.contains("frames: 1200"))
        assertTrue(report.contains("Cache: 2.0 KB"))
        assertTrue(report.contains("Theme: DARK"))
        assertTrue(report.contains("sync pass complete"))
    }

    @Test
    fun `report states unavailable pieces plainly`() {
        val report = DiagnosticsReport.build(
            appVersion = "2.0.0",
            platform = "Android 14",
            snapshot = DiagnosticsSnapshot(),
            settingsSummary = emptyList()
        )
        assertTrue(report.contains("not available on this platform"))
        assertTrue(report.contains("(no log lines)"))
        assertFalse(report.contains("null"))
    }
}

class ZipCompressorTest {

    @Test
    fun `zip holds every readable file and names the missing one`() {
        val dir = File.createTempFile("zip-test", "").apply {
            delete()
            mkdirs()
        }
        try {
            val a = File(dir, "a.txt").apply { writeText("hello") }
            val b = File(dir, "b.txt").apply { writeText("world") }
            val target = File(dir, "out.zip")
            val failures = ZipCompressor.zip(
                listOf(a to "a.txt", b to "a.txt", File(dir, "gone.txt") to "gone.txt"),
                target
            )
            assertEquals(listOf("gone.txt"), failures)
            ZipFile(target).use { zip ->
                val names = zip.entries().toList().map { it.name }.sorted()
                // The duplicate display name is de-duplicated, not dropped.
                assertEquals(listOf("a (2).txt", "a.txt"), names)
            }
        } finally {
            dir.deleteRecursively()
        }
    }
}
