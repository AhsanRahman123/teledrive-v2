package com.drdisagree.teledrive.domain.model

/**
 * The remappable-shortcut system (spec Part 2: fully remappable
 * shortcuts, one registry under every surface).
 *
 * A [KeyChord] is a platform-neutral key combination: a key name
 * ("K", "T", "F5", "1", "Enter", "Space", ...) plus modifiers. The UI
 * layer translates real key events to and from chords; everything else
 * — the catalogue of commands, the user's overrides, conflict
 * detection — is pure data here so it is testable without a UI.
 *
 * Overrides ride in one preferences string: one `commandId=chord` line
 * per binding (a command may carry several bindings — Pranto's
 * 2026-12-10 ask: add as many commands/bindings as he wants), and
 * `commandId=` (empty chord) for a command the user cleared entirely.
 * Commands absent from the string use their default.
 */
data class KeyChord(
    val key: String,
    val ctrl: Boolean = false,
    val alt: Boolean = false,
    val shift: Boolean = false,
    val meta: Boolean = false
) {
    fun display(): String = buildString {
        if (ctrl) append("Ctrl+")
        if (alt) append("Alt+")
        if (shift) append("Shift+")
        if (meta) append("Meta+")
        append(key)
    }

    companion object {
        /** Parses the [display] form; null when the text is not a chord. */
        fun parse(text: String): KeyChord? {
            val parts = text.trim().split('+').map { it.trim() }
            if (parts.isEmpty() || parts.last().isEmpty()) return null
            var ctrl = false
            var alt = false
            var shift = false
            var meta = false
            for (modifier in parts.dropLast(1)) {
                when (modifier.lowercase()) {
                    "ctrl", "control" -> ctrl = true
                    "alt" -> alt = true
                    "shift" -> shift = true
                    "meta", "win", "cmd", "command" -> meta = true
                    else -> return null
                }
            }
            return KeyChord(
                key = parts.last().uppercase(),
                ctrl = ctrl,
                alt = alt,
                shift = shift,
                meta = meta
            )
        }
    }
}

object ShortcutCatalog {

    const val OPEN_PALETTE = "open-palette"
    const val NEW_TAB = "new-tab"
    const val CLOSE_TAB = "close-tab"
    const val REOPEN_CLOSED_TAB = "reopen-closed-tab"
    const val UNDO_FILE_OPERATION = "undo-file-operation"
    const val REDO_FILE_OPERATION = "redo-file-operation"
    const val TOGGLE_SPLIT_VIEW = "toggle-split-view"
    const val OPEN_SEARCH = "open-search"

    const val NAV_HOME = "nav-home"
    const val NAV_FILES = "nav-files"
    const val NAV_FAVORITES = "nav-favorites"
    const val NAV_OFFLINE = "nav-offline"
    const val NAV_ARCHIVED = "nav-archived"
    const val NAV_HIDDEN = "nav-hidden"
    const val NAV_TRANSFERS = "nav-transfers"
    const val NAV_TRASH = "nav-trash"
    const val NAV_GALLERY = "nav-gallery"
    const val NAV_SETTINGS = "nav-settings"
    const val NAV_CHANNELS = "nav-channels"

    const val TRANSFERS_PAUSE_ALL = "transfers-pause-all"
    const val TRANSFERS_RESUME_ALL = "transfers-resume-all"
    const val TRANSFERS_CLEAR_FINISHED = "transfers-clear-finished"
    const val TRANSFERS_PUBLISH_NOW = "transfers-publish-now"

    enum class Category { GENERAL, NAVIGATION, TRANSFERS }

    data class Command(
        val id: String,
        val default: KeyChord?,
        val category: Category = Category.GENERAL
    )

    /**
     * Every operation the shell dispatches through this registry. New
     * commands start unassigned — Pranto binds the keys he wants, as
     * many per command as he wants, in Settings > Keyboard shortcuts.
     */
    val commands: List<Command> = listOf(
        Command(OPEN_PALETTE, KeyChord("K", ctrl = true)),
        Command(OPEN_SEARCH, KeyChord("F", ctrl = true)),
        Command(NEW_TAB, KeyChord("T", ctrl = true)),
        Command(CLOSE_TAB, KeyChord("W", ctrl = true)),
        Command(REOPEN_CLOSED_TAB, KeyChord("T", ctrl = true, shift = true)),
        Command(TOGGLE_SPLIT_VIEW, null),
        Command(UNDO_FILE_OPERATION, KeyChord("Z", ctrl = true)),
        Command(REDO_FILE_OPERATION, KeyChord("Z", ctrl = true, shift = true)),
        Command(NAV_HOME, null, Category.NAVIGATION),
        Command(NAV_FILES, null, Category.NAVIGATION),
        Command(NAV_FAVORITES, null, Category.NAVIGATION),
        Command(NAV_OFFLINE, null, Category.NAVIGATION),
        Command(NAV_ARCHIVED, null, Category.NAVIGATION),
        Command(NAV_HIDDEN, null, Category.NAVIGATION),
        Command(NAV_TRANSFERS, null, Category.NAVIGATION),
        Command(NAV_TRASH, null, Category.NAVIGATION),
        Command(NAV_GALLERY, null, Category.NAVIGATION),
        Command(NAV_SETTINGS, null, Category.NAVIGATION),
        Command(NAV_CHANNELS, null, Category.NAVIGATION),
        Command(TRANSFERS_PAUSE_ALL, null, Category.TRANSFERS),
        Command(TRANSFERS_RESUME_ALL, null, Category.TRANSFERS),
        Command(TRANSFERS_CLEAR_FINISHED, null, Category.TRANSFERS),
        Command(TRANSFERS_PUBLISH_NOW, null, Category.TRANSFERS)
    )

    fun defaultFor(commandId: String): KeyChord? =
        commands.firstOrNull { it.id == commandId }?.default

    /**
     * The bindings in force for every command: the user's override
     * lines when present (possibly several, possibly none when
     * cleared), otherwise the single default.
     */
    fun effective(overridesEncoded: String): Map<String, List<KeyChord>> {
        val overrides = decodeOverrides(overridesEncoded)
        return commands.associate { command ->
            command.id to if (command.id in overrides) {
                overrides.getValue(command.id)
            } else {
                listOfNotNull(command.default)
            }
        }
    }

    /** The command a chord triggers, or null. First match wins. */
    fun commandForChord(effective: Map<String, List<KeyChord>>, chord: KeyChord): String? =
        effective.entries.firstOrNull { chord in it.value }?.key

    /** Chords claimed by more than one command — the conflicts the Settings page shows. */
    fun conflicts(effective: Map<String, List<KeyChord>>): Map<KeyChord, List<String>> =
        effective.entries
            .flatMap { (id, chords) -> chords.map { it to id } }
            .groupBy({ it.first }, { it.second })
            .filterValues { it.distinct().size > 1 }
            .mapValues { (_, ids) -> ids.distinct() }

    /** Adds [chord] as an extra binding for [commandId]. */
    fun withAddedBinding(
        overridesEncoded: String,
        commandId: String,
        chord: KeyChord
    ): String {
        val current = effective(overridesEncoded)[commandId].orEmpty()
        if (chord in current) return overridesEncoded
        return withBindings(overridesEncoded, commandId, current + chord)
    }

    /** Removes [chord] from [commandId]'s bindings. */
    fun withRemovedBinding(
        overridesEncoded: String,
        commandId: String,
        chord: KeyChord
    ): String {
        val current = effective(overridesEncoded)[commandId].orEmpty()
        return withBindings(overridesEncoded, commandId, current - chord)
    }

    /** Replaces [commandId]'s bindings with exactly [chords] (empty clears it). */
    fun withBindings(
        overridesEncoded: String,
        commandId: String,
        chords: List<KeyChord>
    ): String {
        val overrides = decodeOverrides(overridesEncoded).toMutableMap()
        // Back to exactly the default needs no lines at all.
        if (chords == listOfNotNull(defaultFor(commandId))) overrides.remove(commandId)
        else overrides[commandId] = chords.distinct()
        return encodeOverrides(overrides)
    }

    /**
     * Decodes override lines. A command present with an empty chord
     * line was cleared (empty list); repeated lines are extra
     * bindings.
     */
    fun decodeOverrides(encoded: String): Map<String, List<KeyChord>> {
        if (encoded.isBlank()) return emptyMap()
        val known = commands.map { it.id }.toSet()
        val result = LinkedHashMap<String, MutableList<KeyChord>>()
        for (line in encoded.split('\n')) {
            val separator = line.indexOf('=')
            if (separator <= 0) continue
            val id = line.substring(0, separator)
            if (id !in known) continue
            val list = result.getOrPut(id) { mutableListOf() }
            val chordText = line.substring(separator + 1)
            if (chordText.isNotBlank()) {
                KeyChord.parse(chordText)?.let { if (it !in list) list += it }
            }
        }
        return result
    }

    fun encodeOverrides(overrides: Map<String, List<KeyChord>>): String =
        overrides.entries.joinToString("\n") { (id, chords) ->
            if (chords.isEmpty()) "$id="
            else chords.joinToString("\n") { "$id=${it.display()}" }
        }
}
