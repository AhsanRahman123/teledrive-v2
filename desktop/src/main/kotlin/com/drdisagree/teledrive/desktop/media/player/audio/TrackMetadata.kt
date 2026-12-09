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
            base = base.replace(Regex("""^\d{1,3}\s*[.\-]\s*"""), "").trim()
            val split = base.indexOf(" - ")
            return if (split > 0) {
                TrackMetadata(
                    title = base.substring(split + 3).trim(),
                    artist = base.substring(0, split).trim(),
                    durationMs = durationMs
                )
            } else {
                TrackMetadata(title = base, durationMs = durationMs)
            }
        }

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
