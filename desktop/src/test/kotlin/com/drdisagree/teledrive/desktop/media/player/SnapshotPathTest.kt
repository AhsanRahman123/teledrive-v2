package com.drdisagree.teledrive.desktop.media.player

import java.io.File
import java.nio.file.Files
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapshotPathTest {

    @Test
    fun `snapshot lands in Pictures TeleDrive with a safe name`() {
        val home = Files.createTempDirectory("snapshot-home").toFile()
        File(home, "Pictures").mkdirs()
        val path = SnapshotPath.next("My Movie: Part 1.mkv", home, Date(0))
        assertEquals(File(home, "Pictures/TeleDrive"), path.parentFile)
        assertTrue(path.name.startsWith("My Movie_ Part 1 "))
        assertTrue(path.name.endsWith(".png"))
    }

    @Test
    fun `without Pictures it falls back to Downloads and never overwrites`() {
        val home = Files.createTempDirectory("snapshot-home").toFile()
        val first = SnapshotPath.next("clip.mp4", home, Date(0))
        assertEquals(File(home, "Downloads/TeleDrive"), first.parentFile)
        first.writeBytes(byteArrayOf(1))
        val second = SnapshotPath.next("clip.mp4", home, Date(0))
        assertTrue(second.name.contains("(2)"))
    }
}
