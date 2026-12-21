package com.drdisagree.teledrive.desktop.media.player.audio

import java.text.Normalizer

/**
 * Queue/playlist search matching (2.1.9), pure for tests.
 * Case- and diacritic-insensitive contains, so "cafe" finds
 * "Café" and "DEXTER" finds "dexter". The queue filter returns
 * ORIGINAL queue indices — rows act on jump/move/remove by
 * queue index, so a filtered position must never be handed to
 * those actions.
 */
internal fun normalizeQueueSearchText(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
        .trim()

internal fun queueSearchMatches(title: String, query: String): Boolean {
    val needle = normalizeQueueSearchText(query)
    if (needle.isEmpty()) return true
    return normalizeQueueSearchText(title).contains(needle)
}

/** Original indices of the queue rows matching [query], in order. */
internal fun filterQueueIndices(
    titles: List<String>,
    query: String
): List<Int> {
    if (normalizeQueueSearchText(query).isEmpty()) {
        return titles.indices.toList()
    }
    return titles.indices.filter { queueSearchMatches(titles[it], query) }
}

/** Saved-playlist names matching the same query. */
internal fun filterPlaylistNames(
    names: List<String>,
    query: String
): List<String> = names.filter { queueSearchMatches(it, query) }
