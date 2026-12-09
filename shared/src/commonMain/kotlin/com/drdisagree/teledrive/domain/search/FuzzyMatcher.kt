package com.drdisagree.teledrive.domain.search

/**
 * Fuzzy name matching for the this-folder search scope (spec §3.2):
 * a plain substring hit is the strongest signal, then a prefix hit on
 * any word, then a subsequence hit (the query's characters appearing
 * in order inside the name). Scores are only ever compared against
 * each other for ranking; zero means no match.
 */
object FuzzyMatcher {

    fun score(query: String, candidate: String): Int {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return 0
        val c = candidate.lowercase()
        return when {
            c == q -> 100
            c.startsWith(q) -> 80
            c.contains(q) -> 60
            c.split(WORD_SPLIT).any { it.startsWith(q) } -> 50
            isSubsequence(q, c) -> 25
            else -> 0
        }
    }

    fun matches(query: String, candidate: String): Boolean = score(query, candidate) > 0

    private fun isSubsequence(needle: String, haystack: String): Boolean {
        var i = 0
        for (ch in haystack) {
            if (i < needle.length && ch == needle[i]) i++
        }
        return i == needle.length
    }

    private val WORD_SPLIT = Regex("[\\s_\\-.]+")
}
