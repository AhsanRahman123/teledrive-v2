package com.drdisagree.teledrive.desktop.documents.books

/**
 * Comic archive page ordering: image entries only, in natural order
 * (page2 before page10). Pure, so the ordering is unit-testable.
 */
object ComicPages {

    val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "gif", "webp", "bmp")

    fun isImageEntry(name: String): Boolean {
        if (name.endsWith("/")) return false
        val extension = name.substringAfterLast('.', "").lowercase()
        return extension in IMAGE_EXTENSIONS
    }

    /**
     * A comparable natural-sort key: digit runs are zero-padded so they
     * compare numerically, text runs compare case-insensitively.
     */
    fun naturalSortKey(name: String): String {
        val parts = mutableListOf<String>()
        var index = 0
        while (index < name.length) {
            if (name[index].isDigit()) {
                var end = index
                while (end < name.length && name[end].isDigit()) end++
                parts += "0" + name.substring(index, end).padStart(12, '0')
                index = end
            } else {
                var end = index
                while (end < name.length && !name[end].isDigit()) end++
                parts += "1" + name.substring(index, end).lowercase()
                index = end
            }
        }
        return parts.joinToString("")
    }

    /** The image entries of [names], filtered and naturally sorted. */
    fun sortedEntries(names: List<String>): List<String> =
        names.filter(::isImageEntry)
            .sortedWith(compareBy({ naturalSortKey(it) }, { it.lowercase() }))
}
