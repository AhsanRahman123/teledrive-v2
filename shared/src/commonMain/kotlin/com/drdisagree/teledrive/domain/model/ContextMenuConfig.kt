package com.drdisagree.teledrive.domain.model

/**
 * The Files selection (context) menu's user configuration (spec Part
 * 11.1: entries reorderable, individually hideable, Reset). Stored as
 * one encoded preference string, applied to the menu's top-level
 * entries only — submenu contents keep their built-in order.
 *
 * Line format (unknown lines are ignored on decode, so a newer or
 * older build never loses the rest):
 * - `o:<entryId>` — one line per entry, in the user's order
 * - `h:<entryId>` — the entry is hidden
 */
object ContextMenuConfig {

    // The Files selection menu's top-level entry ids, in built-in order.
    const val SHARE = "share"
    const val DOWNLOAD = "download"
    const val FAVORITE = "favorite"
    const val RENAME = "rename"
    const val BATCH_RENAME = "batch_rename"
    const val PLAYLIST = "playlist"
    const val COMPRESS = "compress"
    const val SHELF = "shelf"
    const val COPY_PATH = "copy_path"
    const val COPY_LINK = "copy_link"
    const val COPY_FILES = "copy_files"
    const val COPY = "copy"
    const val STORAGE = "storage"
    const val ORGANIZE = "organize"
    const val EDIT_NOTE = "edit_note"
    const val DETAILS = "details"
    const val TRASH = "trash"

    // Sane built-in order (field test A19): the everyday actions
    // first — Share, Download, Favorite, Shelf — not buried in
    // Storage/Organize submenus.
    val ENTRY_IDS: List<String> = listOf(
        SHARE, DOWNLOAD, FAVORITE, SHELF, COPY_LINK, COPY_FILES, COPY, COMPRESS, RENAME,
        BATCH_RENAME, PLAYLIST, COPY_PATH, STORAGE, ORGANIZE, EDIT_NOTE,
        DETAILS, TRASH
    )

    data class State(
        val order: List<String> = emptyList(),
        val hidden: Set<String> = emptySet()
    )

    fun decode(encoded: String): State {
        if (encoded.isBlank()) return State()
        val order = mutableListOf<String>()
        val hidden = mutableSetOf<String>()
        for (line in encoded.split('\n')) {
            when {
                line.startsWith("o:") -> {
                    val id = line.substring(2)
                    if (id in ENTRY_IDS && id !in order) order.add(id)
                }

                line.startsWith("h:") -> {
                    val id = line.substring(2)
                    if (id in ENTRY_IDS) hidden.add(id)
                }
            }
        }
        return State(order, hidden)
    }

    fun encode(state: State): String = buildString {
        for (id in state.order) append("o:").append(id).append('\n')
        for (id in state.hidden) append("h:").append(id).append('\n')
    }.trimEnd('\n')

    /** Entries in the user's order (unlisted keep [ENTRY_IDS] order), hidden ones removed. */
    fun orderedIds(encoded: String): List<String> {
        val state = decode(encoded)
        val ordered = state.order + ENTRY_IDS.filter { it !in state.order }
        return ordered.filter { it !in state.hidden }
    }

    /** All entries in display order for the settings page, hidden ones included. */
    fun allIdsInOrder(encoded: String): List<String> {
        val state = decode(encoded)
        return state.order + ENTRY_IDS.filter { it !in state.order }
    }

    fun isHidden(encoded: String, id: String): Boolean = id in decode(encoded).hidden

    fun withOrder(encoded: String, orderedIds: List<String>): String {
        val state = decode(encoded)
        return encode(state.copy(order = orderedIds.filter { it in ENTRY_IDS }))
    }

    fun withHidden(encoded: String, id: String, hidden: Boolean): String {
        val state = decode(encoded)
        return encode(
            state.copy(hidden = if (hidden) state.hidden + id else state.hidden - id)
        )
    }

    /** Applies the configuration to a built menu: reorder by id, drop hidden. Untagged actions keep their place at the end. */
    fun <T> applied(encoded: String, actions: List<T>, idOf: (T) -> String): List<T> {
        val visible = orderedIds(encoded).toSet()
        val rank = orderedIds(encoded).withIndex().associate { (index, id) -> id to index }
        return actions
            .filter { action -> idOf(action).isEmpty() || idOf(action) in visible }
            .sortedBy { action -> rank[idOf(action)] ?: Int.MAX_VALUE }
    }
}
