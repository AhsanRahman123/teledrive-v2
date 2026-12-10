package com.drdisagree.teledrive.domain.model

/**
 * How the user's favourites are presented (spec Part 10.2, with the
 * Part 2 mechanics): a personal order for the favourite folders and a
 * per-folder display alias — "rename a favourite without renaming the
 * folder". This is presentation only: it lives in a local preference,
 * never in the catalogue, so it cannot disturb sync or the protected
 * Favourites section's contents. Encoded as tolerant lines, in the
 * [FolderViewMemory] style: unknown or malformed lines are ignored.
 *
 * Line forms:
 *   o:<folderId>            one per ordered folder, in display order
 *   a:<folderId>=<alias>    the alias, with '\' and newline escaped
 */
data class FavouritePresentationState(
    val order: List<String> = emptyList(),
    val aliases: Map<String, String> = emptyMap()
)

object FavouritePresentation {

    fun decode(encoded: String): FavouritePresentationState {
        if (encoded.isBlank()) return FavouritePresentationState()
        val order = mutableListOf<String>()
        val aliases = LinkedHashMap<String, String>()
        for (line in encoded.split('\n')) {
            when {
                line.startsWith("o:") -> {
                    val id = line.substring(2)
                    if (id.isNotEmpty() && id !in order) order += id
                }

                line.startsWith("a:") -> {
                    val rest = line.substring(2)
                    val split = rest.indexOf('=')
                    if (split <= 0) continue
                    val alias = unescape(rest.substring(split + 1))
                    if (alias.isNotBlank()) aliases[rest.substring(0, split)] = alias
                }
            }
        }
        return FavouritePresentationState(order, aliases)
    }

    fun encode(state: FavouritePresentationState): String {
        val lines = mutableListOf<String>()
        state.order.distinct()
            .filter { it.none { c -> c == '\n' || c == '=' } }
            .forEach { lines += "o:$it" }
        state.aliases.entries
            .filter { (id, alias) -> alias.isNotBlank() && id.none { it == '\n' || it == '=' } }
            .forEach { (id, alias) -> lines += "a:$id=${escape(alias)}" }
        return lines.joinToString("\n")
    }

    /**
     * [folders] in presentation order: folders the user has ordered come
     * first, in their order; the rest keep their incoming order. Ids in
     * the saved order that no longer favourite anything are ignored.
     */
    fun ordered(encoded: String, folders: List<DriveFolder>): List<DriveFolder> {
        val state = decode(encoded)
        if (state.order.isEmpty()) return folders
        val byId = folders.associateBy { it.id }
        val placed = state.order.mapNotNull { byId[it] }
        val placedIds = placed.map { it.id }.toSet()
        return placed + folders.filter { it.id !in placedIds }
    }

    fun aliasFor(encoded: String, folderId: String): String? =
        decode(encoded).aliases[folderId]

    /** The name a favourite is shown under: its alias, else its real name. */
    fun displayName(encoded: String, folder: DriveFolder): String =
        decode(encoded).aliases[folder.id] ?: folder.name

    /** Returns [encoded] with the favourite order replaced by [idsInOrder]. */
    fun withOrder(encoded: String, idsInOrder: List<String>): String {
        val state = decode(encoded)
        // Aliases for folders no longer in the order are kept: removing a
        // favourite and re-adding it (the drag-out Undo path) must not
        // silently lose the name the user gave it.
        return encode(state.copy(order = idsInOrder.distinct()))
    }

    /** Returns [encoded] with [folderId]'s alias set; a blank alias clears it. */
    fun withAlias(encoded: String, folderId: String, alias: String?): String {
        val state = decode(encoded)
        val aliases = state.aliases.toMutableMap()
        if (alias.isNullOrBlank()) aliases.remove(folderId) else aliases[folderId] = alias.trim()
        return encode(state.copy(aliases = aliases))
    }

    private fun escape(value: String): String =
        value.replace("\\", "\\\\").replace("\n", "\\n")

    private fun unescape(value: String): String {
        val out = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val c = value[i]
            if (c == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    'n' -> {
                        out.append('\n')
                        i += 2
                    }

                    '\\' -> {
                        out.append('\\')
                        i += 2
                    }

                    else -> {
                        out.append(c)
                        i++
                    }
                }
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }
}
