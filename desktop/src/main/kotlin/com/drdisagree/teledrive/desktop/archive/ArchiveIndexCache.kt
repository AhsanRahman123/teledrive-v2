package com.drdisagree.teledrive.desktop.archive

/**
 * Process-wide parking for opened archive readers (2.1.2 archive
 * verdict: re-opening an archive re-read its index over a long
 * fetch every time).
 *
 * Leaving an archive used to close its reader, so coming back —
 * even seconds later, even to the same archive — paid the whole
 * remote index fetch again. Now a disposed browser parks its
 * reader here instead of closing it; re-opening the same archive
 * takes the parked reader back and the listing is instant, entry
 * bytes included (the reader's chunk cache rides along).
 *
 * Bounded hard: at most [capacity] readers park, the eldest is
 * closed on eviction, and [take] hands ownership back to the
 * caller (a parked reader is never shared by two browsers).
 * Password-opened archives are never parked by the caller — a
 * password must not outlive the browsing session that typed it.
 */
class ArchiveIndexCache<T>(
    private val capacity: Int = DEFAULT_CAPACITY,
    private val close: (T) -> Unit
) {
    private val parked = LinkedHashMap<String, T>(16, 0.75f, true)

    @Synchronized
    fun take(key: String): T? = parked.remove(key)

    @Synchronized
    fun put(key: String, value: T) {
        parked.remove(key)?.let { previous ->
            if (previous !== value) runCatching { close(previous) }
        }
        parked[key] = value
        while (parked.size > capacity.coerceAtLeast(1)) {
            val eldest = parked.entries.first()
            parked.remove(eldest.key)
            runCatching { close(eldest.value) }
        }
    }

    @Synchronized
    fun clear() {
        val held = parked.values.toList()
        parked.clear()
        held.forEach { runCatching { close(it) } }
    }

    companion object {
        /** Two archives: the one you left and the one before it. */
        const val DEFAULT_CAPACITY: Int = 2
    }
}
