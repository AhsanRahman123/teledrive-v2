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
 * per changed command, `commandId=` (empty chord) for a command the
 * user cleared. Commands absent from the string use their default.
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

    data class Command(val id: String, val default: KeyChord?)

    /** Every command the shell dispatches through this registry. */
    val commands: List<Command> = listOf(
        Command(OPEN_PALETTE, KeyChord("K", ctrl = true)),
        Command(NEW_TAB, KeyChord("T", ctrl = true)),
        Command(CLOSE_TAB, KeyChord("W", ctrl = true)),
        Command(REOPEN_CLOSED_TAB, KeyChord("T", ctrl = true, shift = true)),
        Command(UNDO_FILE_OPERATION, KeyChord("Z", ctrl = true)),
        Command(REDO_FILE_OPERATION, KeyChord("Z", ctrl = true, shift = true))
    )

    fun defaultFor(commandId: String): KeyChord? =
        commands.firstOrNull { it.id == commandId }?.default

    /** The binding in force for every command: overrides over defaults. */
    fun effective(overridesEncoded: String): Map<String, KeyChord?> {
        val overrides = decodeOverrides(overridesEncoded)
        return commands.associate { command ->
            command.id to if (command.id in overrides) overrides[command.id] else command.default
        }
    }

    /** Chords claimed by more than one command — the conflicts the Settings page shows. */
    fun conflicts(effective: Map<String, KeyChord?>): Map<KeyChord, List<String>> =
        effective.entries
            .filter { it.value != null }
            .groupBy { it.value!! }
            .filterValues { it.size > 1 }
            .mapValues { (_, entries) -> entries.map { it.key } }

    /** Returns [overridesEncoded] with [commandId] set to [chord] (null clears the binding). */
    fun withOverride(overridesEncoded: String, commandId: String, chord: KeyChord?): String {
        val overrides = decodeOverrides(overridesEncoded).toMutableMap()
        // Back to the default needs no line at all.
        if (chord == defaultFor(commandId)) overrides.remove(commandId)
        else overrides[commandId] = chord
        return encodeOverrides(overrides)
    }

    fun decodeOverrides(encoded: String): Map<String, KeyChord?> {
        if (encoded.isBlank()) return emptyMap()
        val known = commands.map { it.id }.toSet()
        val result = LinkedHashMap<String, KeyChord?>()
        for (line in encoded.split('\n')) {
            val separator = line.indexOf('=')
            if (separator <= 0) continue
            val id = line.substring(0, separator)
            if (id !in known) continue
            val chordText = line.substring(separator + 1)
            result[id] = if (chordText.isBlank()) null else KeyChord.parse(chordText)
        }
        return result
    }

    fun encodeOverrides(overrides: Map<String, KeyChord?>): String =
        overrides.entries.joinToString("\n") { (id, chord) -> "$id=${chord?.display().orEmpty()}" }
}
