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
        // Albums is photos/videos viewing only; audio queues are AUDIO-scoped.
        val ALBUM = QueueScope(setOf(FileKind.PHOTO, FileKind.VIDEO))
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
 * The one chrome-token decision for the video player, the audio
 * player AND the Settings preview (2.1.11 theming fix).
 *
 * The controls are INDEPENDENT — each decides exactly one thing
 * and never rewrites another (2.1.10 flipped the panel pole and
 * deepened alpha to make the tint read, so choosing an icon
 * colour changed the panel colour, Light usually showed a black
 * panel, Transparent was neither, and Soft/Strong often looked
 * identical; chips/seek stayed fixed green and all text took
 * the tint):
 *
 * - Theme decides the panel pole only: Dark = black panel,
 *   Light = white panel, Auto = app-theme panel, Transparent =
 *   one soft fill of the app pole at effective alpha
 *   0.45 Soft / 0.65 Strong behind the controls (guardian F3:
 *   a single layer — the old backing-over-scrim double layer
 *   composited to 0.82-0.93, a panel, not transparent). The
 *   pole NEVER flips because of the icon colour.
 * - Backing decides alpha only, fixed: Dark/Light/Auto panel
 *   0.90 Soft / 0.97 Strong (2.1.16: at 0.72 the white tray
 *   over a bright portrait reel ghosted the video's text
 *   through the controls), Transparent effective
 *   0.45 / 0.65 (single layer, scrim alpha 0), glyph halo
 *   0.90 / 0.95. Never auto-deepened.
 * - Icon colour is exact, always: Theme (= panel foreground),
 *   Black, White, or the custom swatch verbatim. Readability
 *   on bright and dark scenes comes from a contrasting halo
 *   drawn around each glyph, not from repainting the panel —
 *   white icons on a Light panel and black icons on a Dark
 *   panel stay as chosen, readable via the halo.
 * - Text is neutral panel foreground, never tinted.
 * - Accent (seek fill/thumb, selected chip, active toggles)
 *   is the chosen tint, or panel foreground for Theme, with
 *   readable on-accent text, a contrasting edge (accentEdge)
 *   so a same-pole accent (white on Light, black on Dark)
 *   still reads, and accentText for accent-coloured words
 *   (Now playing) that falls back to neutral text when the
 *   accent cannot read on the panel. No fixed app primary.
 * - Unselected chips are neutral foreground at 12% alpha.
 *
 * Stored preferences are unchanged; existing selections simply
 * become predictable. Pinned by the token-table matrix test
 * (4 themes x 11 icon choices x 2 backings x bright/dark).
 */
data class PlayerChromeTokens(
    val backingArgb: Long,
    val backingAlpha: Float,
    /** Exact chosen icon colour. */
    val tintArgb: Long,
    /** Neutral panel foreground for all text. */
    val textArgb: Long,
    /** Seek fill/thumb, selected chip, active toggles. */
    val accentArgb: Long,
    /** Readable text/glyph on [accentArgb]. */
    val onAccentArgb: Long,
    /** Contrasting edge around accent fills (F3 same-pole). */
    val accentEdgeArgb: Long = ARGB_BLACK,
    /** Accent for words, or neutral text when unreadable. */
    val accentTextArgb: Long = ARGB_BLACK,
    /** Contrasting halo pole drawn around glyphs. */
    val haloArgb: Long,
    val haloAlpha: Float,
    /** Scrim behind controls (Transparent only; else 0). */
    val scrimArgb: Long,
    val scrimAlpha: Float,
    /** Unselected chip fill alpha over [textArgb]. */
    val chipAlpha: Float = 0.12f,
    /** Kept for callers: the tint is never substituted. */
    val tintSubstituted: Boolean = false,
    /** Kept for callers: the backing never adapts any more. */
    val backingAdjusted: Boolean = false
)

fun playerChromeTokens(
    theme: PlayerTheme,
    iconColor: PlayerIconColor,
    customIconArgb: Long?,
    backing: PlayerBackingStrength,
    appDark: Boolean
): PlayerChromeTokens {
    val darkPanel = when (theme) {
        PlayerTheme.DARK -> true
        PlayerTheme.LIGHT -> false
        PlayerTheme.AUTO, PlayerTheme.TRANSPARENT -> appDark
    }
    val backingArgb = if (darkPanel) ARGB_BLACK else ARGB_WHITE
    val textArgb = if (darkPanel) ARGB_WHITE else ARGB_BLACK
    val strong = backing == PlayerBackingStrength.STRONG
    val backingAlpha = when (theme) {
        // Single layer at the documented effective alpha.
        PlayerTheme.TRANSPARENT -> if (strong) 0.65f else 0.45f
        else -> if (strong) 0.97f else 0.90f
    }
    val tintArgb = customIconArgb ?: when (iconColor) {
        PlayerIconColor.BLACK -> ARGB_BLACK
        PlayerIconColor.WHITE -> ARGB_WHITE
        PlayerIconColor.THEME_DEFAULT -> textArgb
    }
    val themeDefault = customIconArgb == null &&
        iconColor == PlayerIconColor.THEME_DEFAULT
    val accentArgb = if (themeDefault) textArgb else tintArgb
    // Edge/halo pole (F3): a mid tint on a mid-grey effective
    // panel (Soft 0.90 dark over bright scene) reads with
    // neither itself nor a tint-contrasting black halo. Pick
    // the pole maximising the worst of (edge vs glyph) and
    // (glyph-or-edge vs panel over bright/dark scenes).
    val effectiveBehinds =
        listOf(ARGB_WHITE, ARGB_BLACK).map { scene ->
            compositeArgbOver(
                ((backingAlpha * 255).toLong() shl 24) or
                    (backingArgb and 0xFFFFFFL),
                scene
            )
        }
    fun edgePole(glyph: Long): Long {
        val behinds = effectiveBehinds
        fun score(pole: Long): Double = minOf(
            argbContrastRatio(pole, glyph),
            behinds.minOf { behind ->
                maxOf(
                    argbContrastRatio(glyph, behind),
                    argbContrastRatio(pole, behind)
                )
            }
        )
        return if (score(ARGB_BLACK) >= score(ARGB_WHITE)) {
            ARGB_BLACK
        } else {
            ARGB_WHITE
        }
    }
    return PlayerChromeTokens(
        backingArgb = backingArgb,
        backingAlpha = backingAlpha,
        tintArgb = tintArgb,
        textArgb = textArgb,
        accentArgb = accentArgb,
        onAccentArgb = readableGlyphArgb(accentArgb),
        accentEdgeArgb = edgePole(accentArgb),
        // Accent words must read on the effective panel over
        // both scenes, not just the panel pole (green on
        // Transparent-Strong dark over bright: 2.52).
        accentTextArgb = if (
            effectiveBehinds.all {
                argbContrastRatio(accentArgb, it) >= 3.0
            }
        ) {
            accentArgb
        } else {
            textArgb
        },
        // Halo pole contrasts the tint itself: black halo for
        // light tints, white halo for dark tints.
        haloArgb = edgePole(tintArgb),
        // Flat chrome (2.1.12, his order): no halo/edge
        // drawn anywhere. Fields kept for callers; alpha 0
        // means even a stray halo draw paints nothing.
        // Same-pole tint may be invisible — accepted, tint
        // is never clamped/flipped.
        haloAlpha = 0f,
        scrimArgb = backingArgb,
        // No second layer (F3): Transparent's backingAlpha IS
        // the effective alpha; a scrim under it double-counted.
        scrimAlpha = 0f
    )
}
