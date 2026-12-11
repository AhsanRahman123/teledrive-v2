package com.drdisagree.teledrive.desktop.media.player.audio

/**
 * Track identity for lyrics matching, from what TeleDrive actually
 * knows: the file name, and — once playback starts — the file's own
 * embedded tags (carried on the engine state). Matching is keyed on
 * the track's exact length where the length is known (spec §7.2).
 */
data class TrackMetadata(
    val title: String,
    val artist: String = "",
    val album: String = "",
    val durationMs: Long = 0L
) {
    val searchQuery: String
        get() = listOf(artist, title).filter { it.isNotBlank() }.joinToString(" ")

    /**
     * Query shapes worth trying before a source may say "not
     * found" (Dreamer): full identity, artist + cleaned title
     * (stores index the plain title, not "(Official Audio)"),
     * title alone, cleaned title alone, artist + album.
     * Validation still rejects a wrong song, so a wider net is
     * safe. Best first, duplicates removed.
     */
    fun queryVariants(): List<String> {
        val cleanedTitle = LyricsMatch.normalize(title)
        return listOf(
            searchQuery,
            listOf(artist, cleanedTitle)
                .filter { it.isNotBlank() }.joinToString(" "),
            title,
            cleanedTitle,
            listOf(artist, album)
                .filter { it.isNotBlank() }.joinToString(" ")
        ).map { it.trim() }.filter { it.isNotBlank() }.distinct()
    }

    companion object {

        /**
         * Parses the common file-name shapes:
         *  - `Artist - Title.ext`
         *  - `01. Artist - Title.ext` / `01 - Title.ext`
         *  - `Title.ext`
         * A leading track number is dropped; everything after the first
         * ` - ` separator beyond the artist stays part of the title.
         */
        fun fromFileName(fileName: String, durationMs: Long = 0L): TrackMetadata {
            var base = fileName.substringBeforeLast('.', fileName).trim()
            // Underscore-joined names ("01._Halsey_-_Gasoline") are
            // the same shape with underscores for spaces.
            if (' ' !in base && '_' in base) base = base.replace('_', ' ')
            base = base.replace(Regex("""^\d{1,3}\s*[.\-]\s*"""), "").trim()
            // Download noise that is never part of the song's name:
            // "(Official Audio)", "[320kbps]", "(Lyrics)", "- Topic".
            base = NOISE_BRACKETS.replace(base, " ").replace(Regex("""\s+"""), " ").trim()
            base = base.removeSuffix("- Topic").trim()
            val split = base.indexOf(" - ")
            return if (split > 0) {
                TrackMetadata(
                    title = cleanPart(base.substring(split + 3)),
                    artist = cleanPart(base.substring(0, split)),
                    durationMs = durationMs
                )
            } else {
                TrackMetadata(title = cleanPart(base), durationMs = durationMs)
            }
        }

        private val NOISE_BRACKETS = Regex(
            """(?i)[\(\[][^)\]]*(official|audio|video|lyrics?|remaster(ed)?|""" +
                """hd|hq|4k|mv|visualizer|\d{2,3}\s?kbps|explicit|clean)[^)\]]*[\)\]]"""
        )

        private fun cleanPart(value: String): String =
            value.trim().trim('-', '–', '—', ' ').trim()

        /** Embedded tags win over the file name where they exist. */
        fun merge(fileNameMeta: TrackMetadata, tagTitle: String, tagArtist: String, tagAlbum: String): TrackMetadata =
            TrackMetadata(
                title = tagTitle.ifBlank { fileNameMeta.title },
                artist = tagArtist.ifBlank { fileNameMeta.artist },
                album = tagAlbum.ifBlank { fileNameMeta.album },
                durationMs = fileNameMeta.durationMs
            )
    }
}
