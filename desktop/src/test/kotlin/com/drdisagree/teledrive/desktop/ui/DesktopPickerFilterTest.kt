package com.drdisagree.teledrive.desktop.ui

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Field test problem 10: the upload picker's type chips (Images,
 * Videos, ...) appeared to show only folders. Matching files must
 * come first when a type chip is active, folders stay reachable
 * below them for navigation, and chip counts tell the truth.
 */
class DesktopPickerFilterTest {

    private fun fixture(): List<File> {
        val root = Files.createTempDirectory("picker-filter").toFile()
        val folders = (1..5).map { File(root, "folder$it").apply { mkdirs() } }
        val files = listOf("a.jpg", "b.png", "c.mp4", "d.mp3", "e.pdf", "f.zip", "g.exe")
            .map { File(root, it).apply { writeText("x") } }
        return folders + files
    }

    @Test
    fun `images chip shows image files first, folders after`() {
        val visible = pickerVisibleEntries(
            entries = fixture(),
            search = "",
            filter = DesktopPickerFilter.IMAGES,
            sort = DesktopPickerSort.NAME,
            sortAscending = true
        )
        assertEquals(listOf("a.jpg", "b.png"), visible.take(2).map { it.name })
        assertTrue(visible.drop(2).all { it.isDirectory })
        assertEquals(7, visible.size)
    }

    @Test
    fun `videos chip shows only matching files plus folders`() {
        val visible = pickerVisibleEntries(
            entries = fixture(),
            search = "",
            filter = DesktopPickerFilter.VIDEOS,
            sort = DesktopPickerSort.NAME,
            sortAscending = true
        )
        assertEquals("c.mp4", visible.first().name)
        assertTrue(visible.drop(1).all { it.isDirectory })
    }

    @Test
    fun `all items keeps folders first`() {
        val visible = pickerVisibleEntries(
            entries = fixture(),
            search = "",
            filter = DesktopPickerFilter.ALL,
            sort = DesktopPickerSort.NAME,
            sortAscending = true
        )
        assertTrue(visible.take(5).all { it.isDirectory })
        assertEquals(12, visible.size)
    }

    @Test
    fun `folders chip shows folders only, files chip files only`() {
        val entries = fixture()
        val folders = pickerVisibleEntries(
            entries, "", DesktopPickerFilter.FOLDERS, DesktopPickerSort.NAME, true
        )
        assertTrue(folders.all { it.isDirectory })
        val files = pickerVisibleEntries(
            entries, "", DesktopPickerFilter.FILES, DesktopPickerSort.NAME, true
        )
        assertTrue(files.all { it.isFile })
    }

    @Test
    fun `chip counts count matching files in this folder`() {
        val counts = pickerFilterCounts(fixture())
        assertEquals(7, counts[DesktopPickerFilter.FILES])
        assertEquals(5, counts[DesktopPickerFilter.FOLDERS])
        assertEquals(2, counts[DesktopPickerFilter.IMAGES])
        assertEquals(1, counts[DesktopPickerFilter.VIDEOS])
        assertEquals(1, counts[DesktopPickerFilter.AUDIO])
        assertEquals(1, counts[DesktopPickerFilter.DOCUMENTS])
        assertEquals(1, counts[DesktopPickerFilter.ARCHIVES])
        assertEquals(1, counts[DesktopPickerFilter.OTHER])
        assertEquals(12, counts[DesktopPickerFilter.ALL])
    }

    @Test
    fun `new folder name validation rejects separators and blanks`() {
        assertEquals("My Folder", pickerNewFolderName("  My Folder "))
        assertTrue(pickerNewFolderName("") == null)
        assertTrue(pickerNewFolderName("a/b") == null)
        assertTrue(pickerNewFolderName("a\\b") == null)
        assertTrue(pickerNewFolderName("..") == null)
        assertTrue(pickerNewFolderName("name.") == null)
    }
}
