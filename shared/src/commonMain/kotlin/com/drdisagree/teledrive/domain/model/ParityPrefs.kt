package com.drdisagree.teledrive.domain.model

import com.drdisagree.teledrive.core.files.FileKind
import kotlin.math.abs

/**
 * 2.1.6 slice 4 (Android parity): the preference vocabulary and pure
 * logic behind the vc235 finalisation items ported to PC. Everything
 * here is platform-free so host tests pin the behaviour; Compose and
 * the desktop players only render/apply it.
 */

/** Accent intensity beside the accent colour (Android pref). */
enum class AccentLevel { LIGHT, MEDIUM, DEEP }

/** Player colour variant; AUTO follows the app theme (item 8). */
enum class PlayerTheme { DARK, LIGHT, AUTO, TRANSPARENT }

/** Explicit player glyph colour choice (item 8). */
enum class PlayerIconColor { THEME_DEFAULT, BLACK, WHITE }

/** Albums-tab sort keys (Android pref; PC album model carries name/count/latest). */
enum class AlbumSortField { NAME, SIZE, DATE_MODIFIED, DATE_ADDED, ITEM_COUNT }

/** Archive-entry thumbnail slot steps (Android pref). */
enum class ThumbnailSize(val slotDp: Int) { SMALL(40), MEDIUM(56), BIG(80) }

/** Sort albums by the chosen key; SIZE/DATE_ADDED have no PC album field
 * yet and fall back to latest-activity order rather than pretending. */
fun sortAlbums(albums: List<MediaAlbum>, field: AlbumSortField, direction: SortDirection): List<MediaAlbum> {
    val comparator: Comparator<MediaAlbum> = when (field) {
        AlbumSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name.orEmpty() }
        AlbumSortField.ITEM_COUNT -> compareBy { it.itemCount }
        AlbumSortField.SIZE, AlbumSortField.DATE_MODIFIED, AlbumSortField.DATE_ADDED ->
            compareBy { it.latestAt }
    }
    val sorted = albums.sortedWith(comparator.thenBy { it.folderId.orEmpty() })
    return if (direction == SortDirection.DESCENDING) sorted.reversed() else sorted
}

/**
 * Per-file-type icon customisation (his named example; new on PC, not
 * on Android): one colour per kind, persisted as `KIND=ARGBHEX;...`.
 * Absent kind = the built-in palette. FOLDER rides along although it
 * is not a [FileKind].
 */
enum class FileIconKind(val label: String) {
    PHOTO("Photo"), VIDEO("Video"), AUDIO("Audio"), PDF("PDF"),
    DOCUMENT("Document"), ARCHIVE("Archive"), APK("APK"),
    PROGRAM("Program"), OTHER("Other"), FOLDER("Folder");

    companion object {
        fun of(file: DriveFile): FileIconKind = when (FileKind.of(file)) {
            FileKind.PHOTO -> PHOTO
            FileKind.VIDEO -> VIDEO
            FileKind.AUDIO -> AUDIO
            FileKind.PDF -> PDF
            FileKind.APK, FileKind.XAPK -> APK
            FileKind.ARCHIVE -> ARCHIVE
            FileKind.DOCUMENT -> DOCUMENT
            FileKind.PROGRAM -> PROGRAM
            FileKind.OTHER -> OTHER
        }
    }
}

object FileIconColorsCodec {
    fun parse(stored: String): Map<FileIconKind, Long> {
        if (stored.isBlank()) return emptyMap()
        return stored.split(';').mapNotNull { pair ->
            val kind = FileIconKind.entries.firstOrNull {
                it.name == pair.substringBefore('=', "").trim()
            } ?: return@mapNotNull null
            val value = pair.substringAfter('=', "").trim().toLongOrNull(16)
                ?: return@mapNotNull null
            kind to (value and 0xFFFFFFFFL)
        }.toMap()
    }

    fun serialize(colors: Map<FileIconKind, Long>): String =
        colors.entries.sortedBy { it.key.ordinal }
            .joinToString(";") { (kind, value) ->
                "${kind.name}=${(value and 0xFFFFFFFFL).toString(16).uppercase().padStart(8, '0')}"
            }

    /** Two-way door: set a colour, or pass null to reset that kind. */
    fun withValue(stored: String, kind: FileIconKind, argb: Long?): String {
        val map = parse(stored).toMutableMap()
        if (argb == null) map.remove(kind) else map[kind] = argb and 0xFFFFFFFFL
        return serialize(map)
    }
}

/**
 * Item 12 queue scope: the kinds a preview queue may contain. Albums
 * are image+audio+video only; a kind-filtered Files listing stays in
 * that kind; unscoped queues (a folder) keep everything.
 */
data class QueueScope(val kinds: Set<FileKind>? = null) {
    fun allows(file: DriveFile): Boolean = kinds == null || FileKind.of(file) in kinds
    fun filter(files: List<DriveFile>): List<DriveFile> = files.filter(::allows)

    companion object {
        val ALBUM = QueueScope(setOf(FileKind.PHOTO, FileKind.VIDEO, FileKind.AUDIO))
        fun ofKind(kind: FileKind?) = QueueScope(kind?.let { setOf(it) })
    }
}

/** Item 23 Recent: opened and added merged, newest activity first. */
fun recentActivityAt(file: DriveFile): Long = maxOf(file.lastOpenedAt, file.addedAt)

fun mergeRecent(files: List<DriveFile>, dismissedIds: Set<String>, limit: Int): List<DriveFile> =
    files.filter { it.id !in dismissedIds && it.trashedAt == null }
        .distinctBy { it.id }
        .sortedWith(compareByDescending<DriveFile> { recentActivityAt(it) }.thenBy { it.id })
        .take(limit.coerceAtLeast(0))

/** Dismissed-Recent ids, persisted comma-joined (ids carry no commas). */
object RecentDismissedCodec {
    fun parse(stored: String): Set<String> =
        stored.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    fun serialize(ids: Set<String>): String = ids.sorted().joinToString(",")
}

/**
 * Item 5 speed verify: after committing a rate, read it back; a rate
 * the engine did not take (beyond float noise) is a failure the UI
 * must surface and revert, never silently keep showing.
 */
object SpeedVerify {
    const val TOLERANCE = 0.01f
    fun tookEffect(requested: Float, actual: Float?): Boolean =
        actual != null && actual > 0f && abs(actual - requested) <= TOLERANCE
}

/**
 * Item 6 More-controls order, his exact list. PC maps PiP to
 * fullscreen and drops Rotation (excluded); the rest keep this order.
 */
enum class MoreControl {
    SPEED, SUBTITLES, AUDIO_TRACK, VIDEO_SCALE, VOLUME_BRIGHTNESS,
    SEEK_INTERVAL, SLEEP, BACKGROUND, FULLSCREEN, QUEUE,
    SHUFFLE, REPEAT_ALL, REPEAT_ONE
}

val MORE_CONTROL_ORDER: List<MoreControl> = MoreControl.entries

/**
 * Item 20 remembering, small parts: search query + position and a
 * deleted-place fallback, encoded in one persisted string
 * `query\tindex` (query tabs/newlines flattened).
 */
data class SearchMemory(val query: String = "", val index: Int = 0) {
    fun encode(): String =
        query.replace('\t', ' ').replace('\n', ' ') + "\t" + index.coerceAtLeast(0)

    companion object {
        fun decode(stored: String): SearchMemory {
            if (stored.isBlank()) return SearchMemory()
            val parts = stored.split('\t')
            return SearchMemory(
                query = parts.getOrNull(0).orEmpty(),
                index = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            )
        }
    }
}

/** Where a remembered place lands when its folder was deleted: the
 * nearest surviving ancestor, with a note the UI can show. */
fun deletedPlaceFallback(
    folderId: String?,
    parentOf: (String) -> String?,
    exists: (String) -> Boolean
): Pair<String?, Boolean> {
    var current = folderId
    var fellBack = false
    var guard = 0
    while (current != null && !exists(current) && guard++ < 64) {
        current = parentOf(current)
        fellBack = true
    }
    return current to fellBack
}

/**
 * Player chrome tint (items 14/16): the chosen icon colour, guarded
 * so it reads on BOTH a white scene and a black scene once the
 * backing (colour + alpha) sits between icon and scene. If the
 * chosen colour cannot read on both, black or white wins.
 */
fun playerChromeTintArgb(
    chosenArgb: Long,
    backingArgb: Long,
    backingAlpha: Float
): Long {
    val surface = ((backingAlpha.coerceIn(0f, 1f) * 255).toLong() shl 24) or
        (backingArgb and 0x00FFFFFFL)
    fun readsOnBoth(argb: Long): Boolean = glyphReadsOnAnyScene(argb, surface, 3.0)
    if (readsOnBoth(chosenArgb)) return chosenArgb
    if (readsOnBoth(ARGB_WHITE)) return ARGB_WHITE
    if (readsOnBoth(ARGB_BLACK)) return ARGB_BLACK
    // Fully transparent backing: nothing reads on both scenes;
    // white is the video-scene default and the UI raises the
    // backing alpha in that case (see RestoredVideoPlayer).
    return ARGB_WHITE
}

/**
 * The one chrome-token decision for the video player AND its Settings
 * preview (2.1.7): theme, icon colour (custom wins only while set),
 * and backing strength resolve to exactly the backing + glyph colours
 * both surfaces render, so the preview can never promise a look the
 * player does not deliver (2.1.6: preview alphas .55/.90 vs player
 * .45/.80, Transparent and Auto ignored in preview, a stale custom
 * colour silently overriding the Black/White chips).
 *
 * Backing alphas have a floor: at the old Soft 0.45 the surface over
 * the opposite scene was mid-grey and NO glyph colour read on both a
 * white and a black scene — Light looked washed out and only one
 * combination was acceptable. Soft 0.78 / Strong 0.95 /
 * Transparent 0.55 keep the three looks visibly different while the
 * chosen tint can always read at >= 3:1 (WCAG non-text) on
 * both scenes once the backing adapts (2.1.10: the tint itself
 * is never substituted — Light/Transparent icon choices used
 * to silently stay black/white).
 */
data class PlayerChromeTokens(
    val backingArgb: Long,
    val backingAlpha: Float,
    val tintArgb: Long,
    /** Kept for callers: the tint is never substituted any more. */
    val tintSubstituted: Boolean,
    /**
     * True when the backing pole/alpha had to move so the exact
     * chosen icon colour reads on bright and dark scenes alike.
     */
    val backingAdjusted: Boolean = false
)

fun playerChromeTokens(
    theme: PlayerTheme,
    iconColor: PlayerIconColor,
    customIconArgb: Long?,
    backing: PlayerBackingStrength,
    appDark: Boolean
): PlayerChromeTokens {
    val darkChrome = when (theme) {
        PlayerTheme.DARK -> true
        PlayerTheme.LIGHT -> false
        PlayerTheme.AUTO, PlayerTheme.TRANSPARENT -> appDark
    }
    val themeBackingArgb = if (darkChrome) ARGB_BLACK else ARGB_WHITE
    val baseAlpha = when (theme) {
        // Transparent still honours backing strength (Soft lighter
        // than Strong) — a control that changes nothing is for show.
        PlayerTheme.TRANSPARENT -> when (backing) {
            PlayerBackingStrength.SOFT -> 0.55f
            PlayerBackingStrength.STRONG -> 0.70f
        }
        else -> when (backing) {
            PlayerBackingStrength.SOFT -> 0.78f
            PlayerBackingStrength.STRONG -> 0.95f
        }
    }
    // 2.1.10: the chosen icon colour is honoured EXACTLY in every
    // mode. The old guard substituted black/white whenever the
    // choice could not read on both scenes, so in Light mode the
    // White chip (and most custom colours) silently stayed black,
    // and in Transparent mode Black stayed white — the icons
    // "did not change colours". Now the BACKING adapts instead:
    // its pole flips and/or its alpha deepens just enough for the
    // exact chosen tint to read >= 3:1 over a white scene and a
    // black scene. One pole always works (contrast vs black and
    // vs white multiply to 21, so the better pole is >= 4.58:1
    // at full alpha).
    val chosen = customIconArgb ?: when (iconColor) {
        PlayerIconColor.BLACK -> ARGB_BLACK
        PlayerIconColor.WHITE -> ARGB_WHITE
        PlayerIconColor.THEME_DEFAULT ->
            if (darkChrome) ARGB_WHITE else ARGB_BLACK
    }
    fun reads(backingArgb: Long, alpha: Float): Boolean {
        val surface = ((alpha.coerceIn(0f, 1f) * 255).toLong() shl 24) or
            (backingArgb and 0x00FFFFFFL)
        return glyphReadsOnAnyScene(chosen, surface, 3.0)
    }
    // Prefer the theme's own backing; only move when needed.
    val poles = listOf(themeBackingArgb, if (darkChrome) ARGB_WHITE else ARGB_BLACK)
    for (pole in poles) {
        var alpha = baseAlpha
        while (alpha <= 0.98f) {
            if (reads(pole, alpha)) {
                return PlayerChromeTokens(
                    backingArgb = pole,
                    backingAlpha = alpha,
                    tintArgb = chosen,
                    tintSubstituted = false,
                    backingAdjusted = pole != themeBackingArgb ||
                        alpha != baseAlpha
                )
            }
            alpha += 0.03f
        }
    }
    // Unreachable by the contrast argument above; stay readable.
    return PlayerChromeTokens(
        backingArgb = if (chosen == ARGB_WHITE) ARGB_BLACK else ARGB_WHITE,
        backingAlpha = 0.98f,
        tintArgb = chosen,
        tintSubstituted = false,
        backingAdjusted = true
    )
}
