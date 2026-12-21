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

/**
 * Where Clear-search must scroll AFTER the unfiltered list is
 * back (guardian F4): the position of the current item's
 * ORIGINAL index inside the now-visible indices, or null when
 * it is not visible. Scrolling before the filter clears
 * coerces against the filtered list and lands wrong.
 */
internal fun queueRestorePosition(
    visibleIndices: List<Int>,
    currentOriginalIndex: Int
): Int? = visibleIndices.indexOf(currentOriginalIndex)
    .takeIf { it >= 0 }

/**
 * First visible position on queue open: current item with
 * [contextRows] rows of context above it, never pinned to
 * the very top (guardian F4), clamped to the list start.
 */
internal fun queueInitialPosition(
    visibleIndices: List<Int>,
    currentOriginalIndex: Int,
    contextRows: Int = 2
): Int {
    val position = queueRestorePosition(
        visibleIndices, currentOriginalIndex
    ) ?: return 0
    return (position - contextRows).coerceAtLeast(0)
}

/** Keyboard paging target (PgUp/PgDn), clamped to the list. */
internal fun queuePageTarget(
    firstVisible: Int,
    pageSize: Int,
    lastIndex: Int,
    down: Boolean
): Int {
    if (lastIndex < 0) return 0
    val page = pageSize.coerceAtLeast(1)
    return if (down) {
        (firstVisible + page).coerceAtMost(lastIndex)
    } else {
        (firstVisible - page).coerceAtLeast(0)
    }
}
