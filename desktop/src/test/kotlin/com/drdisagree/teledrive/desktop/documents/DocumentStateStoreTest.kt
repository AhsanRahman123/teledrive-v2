package com.drdisagree.teledrive.desktop.documents

import java.io.File
import java.nio.file.Files
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentStateStoreTest {

    private fun tempFile(): File {
        val dir = Files.createTempDirectory("doc-state-test").toFile()
        return File(dir, "document-state.json")
    }

    @Test
    fun roundTripThroughDisk() {
        val file = tempFile()
        val state = DocumentViewState(
            page = 7,
            firstVisiblePage = 6,
            scrollOffsetPx = 1234,
            zoom = 1.75f,
            rotationQuarter = 1,
            continuous = false,
            fitMode = PdfFitMode.PAGE.name,
            invertColours = true,
            favorites = listOf(DocumentFavorite(page = 3, label = "Chapter 2")),
            annotations = listOf(
                SerializablePdfAnnotation(
                    pageIndex = 7,
                    rects = listOf(SerializablePdfRect(10f, 20f, 110f, 32f)),
                    underline = false,
                    colorArgb = 0xFFFFFF00.toInt()
                )
            )
        )
        DocumentStateStore(file).save("file-id-1", state)

        // A fresh store over the same file must see the same state.
        val reloaded = DocumentStateStore(file)
        assertEquals(state, reloaded.stateFor("file-id-1"))
        assertEquals(DocumentViewState(), reloaded.stateFor("unknown-id"))
    }

    @Test
    fun corruptFileIsToleratedAsEmpty() {
        val file = tempFile()
        file.writeText("{ this is not json !!")
        val store = DocumentStateStore(file)
        assertTrue(store.load().isEmpty())
        assertEquals(DocumentViewState(), store.stateFor("anything"))
        // And saving still works afterwards.
        store.save("id", DocumentViewState(page = 2))
        assertEquals(2, DocumentStateStore(file).stateFor("id").page)
    }

    @Test
    fun missingFileIsEmpty() {
        val store = DocumentStateStore(tempFile())
        assertTrue(store.load().isEmpty())
    }

    @Test
    fun saveLeavesValidJsonAndNoTmpBehind() {
        val file = tempFile()
        DocumentStateStore(file).save("id", DocumentViewState(page = 5))
        assertTrue(file.isFile)
        assertFalse(File(file.parentFile, file.name + ".tmp").exists())
        // The on-disk content parses as JSON.
        Json.parseToJsonElement(file.readText())
    }
}
