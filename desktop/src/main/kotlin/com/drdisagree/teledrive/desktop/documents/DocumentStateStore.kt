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
    val zoom: Float = 1f,
    val rotationQuarter: Int = 0,
    val continuous: Boolean = true,
    val fitMode: String = PdfFitMode.WIDTH.name,
    val invertColours: Boolean = false,
    val favorites: List<DocumentFavorite> = emptyList(),
    val annotations: List<SerializablePdfAnnotation> = emptyList()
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

    @Synchronized
    fun load(): MutableMap<String, DocumentViewState> {
        cache?.let { return it }
        val loaded = runCatching {
            if (!file.isFile) return@runCatching mutableMapOf<String, DocumentViewState>()
            val text = file.readText()
            if (text.isBlank()) return@runCatching mutableMapOf<String, DocumentViewState>()
            json.decodeFromString(serializer, text).toMutableMap()
        }.getOrElse { mutableMapOf() }
        cache = loaded
        return loaded
    }

    @Synchronized
    fun stateFor(fileId: String): DocumentViewState =
        load()[fileId] ?: DocumentViewState()

    @Synchronized
    fun save(fileId: String, state: DocumentViewState) {
        val map = load()
        map[fileId] = state
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.encodeToString(serializer, map))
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
}
