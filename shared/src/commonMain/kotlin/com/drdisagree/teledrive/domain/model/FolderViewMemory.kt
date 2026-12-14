package com.drdisagree.teledrive.domain.model

/**
 * Per-folder view state (spec Part 2: per-folder view/sort memory).
 *
 * The global preferences remain the default for any folder the user has
 * never adjusted; the moment a folder's view, sort or scroll position is
 * set while inside it, that folder remembers its own state and later
 * visits restore it. The whole memory rides in one preferences string so
 * it needs no schema change; the encoding is deliberately plain
 * (tab-separated fields, one folder per line) and decoding is tolerant —
 * a malformed line is skipped, never fatal.
 */
data class FolderViewState(
    val viewMode: ViewMode,
    val gridSize: Int,
    val sortField: FileSortField,
    val sortDirection: SortDirection,
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0,
    /** Item 17: Files kind-chip filter for this place (FileKind name; "" = All). */
    val kindFilter: String = "",
    /** Item 17: kind chips gather the whole subtree (default) or this folder only. */
    val kindIncludeSubfolders: Boolean = true
)

object FolderViewMemory {

    const val ROOT_KEY = "root"

    /** The Gallery place's memory key (never a folder id: folder ids carry no colon). */
    const val GALLERY_KEY = "gallery:main"

    /** A collection/category section's memory key, e.g. "collection:VIDEOS". */
    fun collectionKey(typeName: String): String = "collection:$typeName"

    fun key(folderId: String?): String = folderId ?: ROOT_KEY

    /** The remembered state for [folderId], or null when it has none. */
    fun entry(encoded: String, folderId: String?): FolderViewState? =
        decode(encoded)[key(folderId)]

    /** The state a folder should open with: its memory, else the global default. */
    fun resolve(encoded: String, folderId: String?, prefs: UserPreferences): FolderViewState =
        entry(encoded, folderId) ?: FolderViewState(
            viewMode = prefs.viewMode,
            gridSize = prefs.gridSize,
            sortField = prefs.sortField,
            sortDirection = prefs.sortDirection
        )

    /** The remembered state for an arbitrary place [key], or null. */
    fun entryKey(encoded: String, key: String): FolderViewState? = decode(encoded)[key]

    /**
     * The state a place should open with: its own memory, else the
     * global default. One mechanism for folders, collections and the
     * Gallery (field test #5): changing the default in Settings holds
     * everywhere the user has not overridden, and an overridden place
     * keeps its own layout.
     */
    fun resolveKey(encoded: String, key: String, prefs: UserPreferences): FolderViewState =
        entryKey(encoded, key) ?: FolderViewState(
            viewMode = prefs.viewMode,
            gridSize = prefs.gridSize,
            sortField = prefs.sortField,
            sortDirection = prefs.sortDirection
        )

    /** Returns [encoded] with place [key]'s state replaced by [state]. */
    fun withEntryKey(encoded: String, key: String, state: FolderViewState): String {
        val map = decode(encoded).toMutableMap()
        map[key] = state
        return encode(map)
    }

    /** Returns [encoded] with [folderId]'s state replaced by [state]. */
    fun withEntry(encoded: String, folderId: String?, state: FolderViewState): String {
        val map = decode(encoded).toMutableMap()
        map[key(folderId)] = state
        return encode(map)
    }

    /** Returns [encoded] with only [folderId]'s scroll position updated. */
    fun withScroll(
        encoded: String,
        folderId: String?,
        index: Int,
        offset: Int,
        prefs: UserPreferences
    ): String {
        val current = resolve(encoded, folderId, prefs)
        return withEntry(
            encoded,
            folderId,
            current.copy(scrollIndex = index, scrollOffset = offset)
        )
    }

    fun decode(encoded: String): Map<String, FolderViewState> {
        if (encoded.isBlank()) return emptyMap()
        val result = LinkedHashMap<String, FolderViewState>()
        for (line in encoded.split('\n')) {
            val parts = line.split('\t')
            if (parts.size != 7 && parts.size != 9) continue
            val viewMode = runCatching { ViewMode.valueOf(parts[1]) }.getOrNull() ?: continue
            val gridSize = parts[2].toIntOrNull() ?: continue
            val sortField = runCatching { FileSortField.valueOf(parts[3]) }.getOrNull() ?: continue
            val direction = runCatching { SortDirection.valueOf(parts[4]) }.getOrNull() ?: continue
            val index = parts[5].toIntOrNull() ?: continue
            val offset = parts[6].toIntOrNull() ?: continue
            result[parts[0]] = FolderViewState(
                viewMode = viewMode,
                gridSize = gridSize,
                sortField = sortField,
                sortDirection = direction,
                scrollIndex = index,
                scrollOffset = offset,
                kindFilter = parts.getOrNull(7).orEmpty(),
                kindIncludeSubfolders = parts.getOrNull(8)?.toBooleanStrictOrNull() ?: true
            )
        }
        return result
    }

    fun encode(map: Map<String, FolderViewState>): String =
        map.entries
            // A key carrying a separator would corrupt the line format; such
            // ids cannot occur in the catalogue, and are dropped defensively.
            .filter { (key, _) -> key.none { it == '\t' || it == '\n' } }
            .joinToString("\n") { (key, state) ->
                listOf(
                    key,
                    state.viewMode.name,
                    state.gridSize.toString(),
                    state.sortField.name,
                    state.sortDirection.name,
                    state.scrollIndex.toString(),
                    state.scrollOffset.toString(),
                    state.kindFilter,
                    state.kindIncludeSubfolders.toString()
                ).joinToString("\t")
            }
}
