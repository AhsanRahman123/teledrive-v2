package com.drdisagree.teledrive.desktop.media.player.audio

import java.util.prefs.Preferences

/**
 * Named playlists for the audio player (spec §7.3: create, edit,
 * reorder — the queue panel covers reorder; this store is the named,
 * persistent half). Playlists hold TeleDrive file ids + titles, never
 * stream addresses: the playback service's resolver mints a fresh
 * address for a file when the playlist is played.
 *
 * Desktop-only prefs storage, like the other player settings — the
 * shared schema and Android are untouched.
 */
class AudioPlaylistStore(
    private val node: Preferences = Preferences.userRoot()
        .node("com/drdisagree/teledrive/v2/audio-playlists")
) {

    fun names(): List<String> = runCatching {
        node.keys().sorted()
    }.getOrDefault(emptyList())

    fun load(name: String): List<AudioQueueItem> {
        val raw = runCatching { node.get(name.trim(), "") }.getOrDefault("")
        if (raw.isBlank()) return emptyList()
        return raw.split('\n').mapNotNull { line ->
            val parts = line.split('\t')
            if (parts.size < 2) return@mapNotNull null
            AudioQueueItem(
                fileId = parts[0],
                title = parts[1],
                durationMs = parts.getOrNull(2)?.toLongOrNull() ?: 0L
            )
        }
    }

    fun save(name: String, items: List<AudioQueueItem>) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val raw = items.joinToString("\n") { item ->
            listOf(
                item.fileId,
                item.title.replace('\t', ' ').replace('\n', ' '),
                item.durationMs.toString()
            ).joinToString("\t")
        }
        runCatching {
            node.put(clean, raw)
            node.flush()
        }
    }

    fun delete(name: String) {
        runCatching {
            node.remove(name.trim())
            node.flush()
        }
    }
}
