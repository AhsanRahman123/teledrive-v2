package com.drdisagree.teledrive.desktop.documents

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class BookStateStoreTest {

    private fun tempFile(): File {
        val dir = Files.createTempDirectory("book-state-test").toFile()
        return File(dir, "document-state.json")
    }

    @Test
    fun bookStateRoundTripsAlongsidePdfState() {
        val file = tempFile()
        val store = DocumentStateStore(file)
        store.save("pdf-1", DocumentViewState(page = 4))
        store.saveBook("book-1", BookViewState(firstVisibleItemIndex = 42, fontScale = 1.3f))

        val reloaded = DocumentStateStore(file)
        assertEquals(4, reloaded.stateFor("pdf-1").page)
        assertEquals(
            BookViewState(firstVisibleItemIndex = 42, fontScale = 1.3f),
            reloaded.bookStateFor("book-1")
        )
        assertEquals(BookViewState(), reloaded.bookStateFor("unknown"))
    }

    @Test
    fun legacyPdfOnlyFileStillLoads() {
        val file = tempFile()
        // The Slices A/B on-disk shape: the file is the PDF map alone.
        file.writeText("""{"pdf-9":{"page":9}}""")
        val store = DocumentStateStore(file)
        assertEquals(9, store.stateFor("pdf-9").page)
        assertEquals(BookViewState(), store.bookStateFor("pdf-9"))
        store.saveBook("b", BookViewState(firstVisibleItemIndex = 3))
        val reloaded = DocumentStateStore(file)
        assertEquals(9, reloaded.stateFor("pdf-9").page)
        assertEquals(3, reloaded.bookStateFor("b").firstVisibleItemIndex)
    }
}
