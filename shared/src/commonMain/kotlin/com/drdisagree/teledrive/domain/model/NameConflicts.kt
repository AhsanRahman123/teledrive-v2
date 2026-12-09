package com.drdisagree.teledrive.domain.model

/**
 * Per-item name-conflict handling for copy/move (spec §3.3): when an
 * incoming item's name already exists in the target folder, the user
 * decides per item — Keep both (the incoming item is renamed), Replace
 * (the existing item goes to Trash and the incoming one takes the
 * name), or Skip (the item stays where it is) — with an apply-to-all
 * choice for the rest of the batch.
 *
 * Replace is offered for files only: replacing a folder would mean
 * destroying its whole subtree, and merging folders is a different
 * operation. Folder conflicts offer Keep both / Skip.
 */
enum class ConflictChoice {
    KEEP_BOTH,
    REPLACE,
    SKIP
}

/** An incoming item whose name collides with a live item in the target folder. */
data class ConflictingItem(
    val id: String,
    val name: String,
    val isFolder: Boolean
)

/** The outcome of a conflict-resolved move: which ids landed, which were skipped. */
data class SettledMove(
    val movedIds: List<String>,
    val skippedIds: List<String>
)

/** The outcome of a conflict-resolved copy: the new copies' ids, and which sources were skipped. */
data class SettledCopy(
    val copiedIds: List<String>,
    val skippedIds: List<String>
)

object NameConflicts {

    /**
     * The incoming items whose names collide (case-insensitively) with
     * [existingNames]. [incoming] pairs item ids with their names.
     */
    fun find(
        incoming: List<Triple<String, String, Boolean>>,
        existingNames: Collection<String>
    ): List<ConflictingItem> {
        val existing = existingNames.map { it.lowercase() }.toSet()
        return incoming
            .filter { (_, name, _) -> name.lowercase() in existing }
            .map { (id, name, isFolder) -> ConflictingItem(id, name, isFolder) }
    }

    /** The choice in force for one item: its own choice, else apply-to-all, else Keep both. */
    fun choiceFor(
        itemId: String,
        choices: Map<String, ConflictChoice>,
        applyToAll: ConflictChoice?
    ): ConflictChoice {
        val chosen = choices[itemId] ?: applyToAll ?: ConflictChoice.KEEP_BOTH
        return chosen
    }

    /** Replace is never in force for a folder, whatever was picked. */
    fun effectiveChoice(item: ConflictingItem, choice: ConflictChoice): ConflictChoice =
        if (item.isFolder && choice == ConflictChoice.REPLACE) {
            ConflictChoice.KEEP_BOTH
        } else {
            choice
        }
}
