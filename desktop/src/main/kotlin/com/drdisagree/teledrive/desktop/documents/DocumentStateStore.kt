package com.drdisagree.teledrive.desktop.documents

import com.drdisagree.teledrive.desktop.documents.pdfium.PdfAnnotationRecord
import com.drdisagree.teledrive.desktop.documents.pdfium.PdfRectF
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Serializable mirror of [PdfRectF] (keeps the JNA-side models serialization-free). */
@Serializable
data class SerializablePdfRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    fun toModel(): PdfRectF = PdfRectF(left, top, right, bottom)

    companion object {
        fun fromModel(rect: PdfRectF): SerializablePdfRect =
            SerializablePdfRect(rect.left, rect.top, rect.right, rect.bottom)
    }
}

/** Serializable mirror of [PdfAnnotationRecord]. */
@Serializable
data class SerializablePdfAnnotation(
    val pageIndex: Int,
    val rects: List<SerializablePdfRect>,
    val underline: Boolean,
    val colorArgb: Int
) {
    fun toModel(): PdfAnnotationRecord = PdfAnnotationRecord(
        pageIndex = pageIndex,
        rects = rects.map { it.toModel() },
        underline = underline,
        colorArgb = colorArgb
    )

    companion object {
        fun fromModel(record: PdfAnnotationRecord): SerializablePdfAnnotation =
            SerializablePdfAnnotation(
                pageIndex = record.pageIndex,
                rects = record.rects.map { SerializablePdfRect.fromModel(it) },
                underline = record.underline,
                colorArgb = record.colorArgb
            )
    }
}

/** A saved place inside a document (spec Part 8.2 in-document favorites). */
@Serializable
data class DocumentFavorite(
    val page: Int,
    val label: String
)

/**
 * Per-document reading state (spec Part 8.2: page, scroll, zoom, rotation,
 * layout remembered per file — keyed on the Telegram file identity by the
 * caller, never on a disk path). [fitMode] stores the [PdfFitMode] name.
 */
@Serializable
data class DocumentViewState(
    val page: Int = 0,
    val firstVisiblePage: Int = 0,
    val scrollOffsetPx: Int = 0,
    /**
     * In-page resume offset as a fraction of the first visible
     * page's height (2.1.12); -1 = saved by an older build,
     * fall back to [page] + [scrollOffsetPx].
     */
    val scrollOffsetFraction: Float = -1f,
    val zoom: Float = 1f,
    val rotationQuarter: Int = 0,
    val continuous: Boolean = true,
    /** Double + Continuous rows (2.1.13); older saves default off. */
    val continuousDouble: Boolean = false,
    /** PdfSpreadMode name; facing/book must survive reopening. */
    val spreadMode: String = PdfSpreadMode.SINGLE.name,
    // Actual size is the default (2.1.2 verdict: Fit caused the
    // issues; a saved per-file choice still wins on reopen).
    val fitMode: String = PdfFitMode.ACTUAL.name,
    val invertColours: Boolean = false,
    /**
     * Paged pan as a fraction of the pan range (-1..1, +1 =
     * page top/left in view); null = saved by an older build,
     * reopen frames the page top instead of centre-cropping
     * (2026-12-24). Continuous horizontal scroll likewise.
     */
    val panXFraction: Float? = null,
    val panYFraction: Float? = null,
    val scrollXFraction: Float? = null,
    val favorites: List<DocumentFavorite> = emptyList(),
    val annotations: List<SerializablePdfAnnotation> = emptyList()
)

@Serializable
data class BookViewState(
    val firstVisibleItemIndex: Int = 0,
    val fontScale: Float = 1f
)

/** On-disk shape since Slice C: both state maps in the one JSON file. */
@Serializable
private data class DocumentStateFile(
    val documents: Map<String, DocumentViewState> = emptyMap(),
    val books: Map<String, BookViewState> = emptyMap()
)

/**
 * The whole per-document state map in one JSON file. Writes are atomic
 * (write a .tmp sibling, then rename over the target — the Part 1
 * crash-resilient state rule); a corrupt or missing file loads as empty.
 */
class DocumentStateStore(
    private val file: File = File("document-state.json")
) {

    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(String.serializer(), DocumentViewState.serializer())

    private var cache: MutableMap<String, DocumentViewState>? = null
    private var bookCache: MutableMap<String, BookViewState>? = null

    private fun ensureLoaded() {
        if (cache != null && bookCache != null) return
        var documents = mutableMapOf<String, DocumentViewState>()
        var books = mutableMapOf<String, BookViewState>()
        runCatching {
            if (file.isFile) {
                val text = file.readText()
                if (text.isNotBlank()) {
                    val wrapped = runCatching {
                        json.decodeFromString(DocumentStateFile.serializer(), text)
                    }.getOrNull()
                    if (wrapped != null && (wrapped.documents.isNotEmpty() || wrapped.books.isNotEmpty() ||
                            text.contains("\"books\""))
                    ) {
                        documents = wrapped.documents.toMutableMap()
                        books = wrapped.books.toMutableMap()
                    } else {
                        // Legacy shape (Slices A/B): the file was the PDF map alone.
                        documents = json.decodeFromString(serializer, text).toMutableMap()
                    }
                }
            }
        }
        cache = documents
        bookCache = books
    }

    private fun persist() {
        val documents = cache ?: mutableMapOf()
        val books = bookCache ?: mutableMapOf()
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(
                json.encodeToString(
                    DocumentStateFile.serializer(),
                    DocumentStateFile(documents, books)
                )
            )
            runCatching {
                Files.move(
                    tmp.toPath(), file.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING
                )
            }.getOrElse {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        }
    }

    @Synchronized
    fun load(): MutableMap<String, DocumentViewState> {
        ensureLoaded()
        return cache!!
    }

    @Synchronized
    fun stateFor(fileId: String): DocumentViewState =
        load()[fileId] ?: DocumentViewState()

    /** True when this file has a saved state (a real prior open
     * with choices), so first-open defaults must not override. */
    @Synchronized
    fun hasState(fileId: String): Boolean = load().containsKey(fileId)

    @Synchronized
    fun save(fileId: String, state: DocumentViewState) {
        load()[fileId] = state
        persist()
    }

    @Synchronized
    fun loadBooks(): MutableMap<String, BookViewState> {
        ensureLoaded()
        return bookCache!!
    }

    @Synchronized
    fun bookStateFor(fileId: String): BookViewState =
        loadBooks()[fileId] ?: BookViewState()

    @Synchronized
    fun saveBook(fileId: String, state: BookViewState) {
        loadBooks()[fileId] = state
        persist()
    }
}
