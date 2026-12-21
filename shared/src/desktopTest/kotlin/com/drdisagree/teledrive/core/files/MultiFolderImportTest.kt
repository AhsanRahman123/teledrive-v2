package com.drdisagree.teledrive.core.files

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiFolderImportTest {

    private fun tempTree(): File {
        val root = File.createTempFile("multi-folder", "").also {
            it.delete(); it.mkdirs()
        }
        return root
    }

    @Test
    fun `parent and child roots keep only the parent`() {
        assertEquals(
            listOf("/a/Alpha", "/b/Beta"),
            minimalFolderRoots(listOf("/a/Alpha", "/a/Alpha/Inner", "/b/Beta", "/a/Alpha"))
        )
        // Windows spelling + case.
        assertEquals(
            listOf("C:\\Data\\Alpha"),
            minimalFolderRoots(listOf("C:\\Data\\Alpha\\Inner", "C:\\Data\\Alpha"))
        )
        // Sibling with a shared prefix is not a child.
        assertEquals(
            listOf("/a/Alpha", "/a/Alpha2"),
            minimalFolderRoots(listOf("/a/Alpha", "/a/Alpha2"))
        )
    }

    @Test
    fun `expansion keeps empty folders and marks zero-byte files`() {
        val base = tempTree()
        val alpha = File(base, "Alpha").apply { mkdirs() }
        File(alpha, "empty/nested").mkdirs()
        File(alpha, "a.txt").writeText("hello")
        File(alpha, "zero.bin").createNewFile()
        val sources = expandDirectory(alpha.absolutePath)!!
        val folders = sources.filter { it.folderOnly }.map { it.relativeFolder }
        assertTrue(folders.containsAll(listOf("Alpha", "Alpha/empty", "Alpha/empty/nested")))
        assertEquals(1, sources.count { it.emptyFile })
        assertEquals(
            listOf("a.txt"),
            sources.filter { !it.folderOnly && !it.emptyFile }
                .map { File(it.reference).name }
        )
        base.deleteRecursively()
    }

    @Test
    fun `same-named batch folders never merge`() {
        val base = tempTree()
        val one = File(base, "one/Alpha").apply { mkdirs() }
        val two = File(base, "two/Alpha").apply { mkdirs() }
        File(one, "a.txt").writeText("1")
        File(two, "b.txt").writeText("22")
        val planned = planImportSources(
            expandDirectory(one.absolutePath)!! + expandDirectory(two.absolutePath)!!
        )
        val tops = planned.map { it.relativeFolder.substringBefore('/') }.distinct()
        assertEquals(listOf("Alpha", "Alpha (2)"), tops)
        assertEquals(
            setOf("Alpha", "Alpha (2)"),
            planned.filter { !it.folderOnly }.map { it.relativeFolder }.toSet()
        )
        base.deleteRecursively()
    }

    @Test
    fun `count preview is truthful and cancellable`() {
        val base = tempTree()
        val alpha = File(base, "Alpha").apply { mkdirs() }
        File(alpha, "empty").mkdirs()
        File(alpha, "a.txt").writeText("12345")
        File(alpha, "zero.bin").createNewFile()
        val count = countFolderSelection(
            listOf(alpha.absolutePath, File(alpha, "empty").absolutePath),
            isCancelled = { false }
        )!!
        assertEquals(2, count.folders)
        assertEquals(1, count.files)
        assertEquals(5L, count.bytes)
        assertEquals(1, count.emptyFiles)
        assertEquals(0, count.unreadable)
        assertNull(
            countFolderSelection(listOf(alpha.absolutePath), isCancelled = { true })
        )
        val missing = countFolderSelection(
            listOf(File(base, "nope").absolutePath), isCancelled = { false }
        )!!
        assertEquals(1, missing.unreadable)
        base.deleteRecursively()
    }
}
