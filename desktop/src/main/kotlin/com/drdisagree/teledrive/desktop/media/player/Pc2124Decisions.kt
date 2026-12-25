package com.drdisagree.teledrive.desktop.media.player

/**
 * 2.1.24 pure decisions for the vc269 phone findings, applied
 * where the PC surface exists (the PC has one audio face with
 * the shared synced-lyrics panel; the YTM-RS and Metrolist
 * selectable styles are Android surfaces and do not exist on
 * PC, so their sync behaviour lands in this shared panel and
 * the styles themselves stay held back, never faked).
 * Layouts Pranto praised do not move; these are behaviour
 * seams only.
 */

/**
 * Where clicking a lyric line seeks: the line's effective
 * start (offset already in the shipped "add to every stamp"
 * sign), clamped into the track. Untimed/plain lines have no
 * target and must never seek (the old click seeked to
 * -1 + offset for plain lyrics).
 */
internal fun lyricSeekTargetMs(
    lineStartMs: Long,
    offsetMs: Long,
    durationMs: Long
): Long? {
    if (lineStartMs < 0L) return null
    val target = (lineStartMs + offsetMs).coerceAtLeast(0L)
    return if (durationMs > 0L) {
        // Land inside the track, not on its final instant.
        target.coerceAtMost((durationMs - 1_000L).coerceAtLeast(0L))
    } else {
        target
    }
}

/** What a lyric-line click does to playback. */
internal enum class LyricClickAction {
    /** Already playing: seek only, never toggle. */
    SEEK,

    /** Paused: seek to the line, then play that part. */
    SEEK_AND_PLAY,

    /** Finished/idle/failed: reload, land on the line, play. */
    RELOAD_AND_PLAY_AT_LINE,

    /** Plain/untimed line: inert. */
    NONE
}

internal fun lyricClickAction(
    hasTarget: Boolean,
    finished: Boolean,
    idle: Boolean,
    failed: Boolean,
    paused: Boolean,
    intendedPaused: Boolean?
): LyricClickAction = when {
    !hasTarget -> LyricClickAction.NONE
    finished || idle || failed ->
        LyricClickAction.RELOAD_AND_PLAY_AT_LINE
    (intendedPaused ?: paused) -> LyricClickAction.SEEK_AND_PLAY
    else -> LyricClickAction.SEEK
}

/**
 * Animated-sync display clock (ytm-rs/Metrolist behaviour,
 * clean-room): interpolate between engine polls on the frame
 * clock, cap the extrapolation lead so a stalled poll
 * (buffering) never runs the sweep ahead of the audible
 * sound, and never run backwards on poll jitter — a real
 * seek (error past 250 ms) snaps at once.
 */
internal fun lyricsDisplayPositionMs(
    previousMs: Long,
    anchorMs: Long,
    elapsedMs: Long,
    rate: Float,
    playing: Boolean
): Long {
    val leadMs = if (playing) {
        (elapsedMs.coerceAtLeast(0L) * rate.coerceAtLeast(0f))
            .toLong()
            .coerceAtMost(LYRICS_CLOCK_MAX_LEAD_MS)
    } else {
        0L
    }
    return neverBackwardsPosition(previousMs, anchorMs + leadMs)
}

private const val LYRICS_CLOCK_MAX_LEAD_MS = 350L

/** How the lyrics list follows the active line. */
internal enum class LyricsFollowMode { GLIDE, SNAP }

/**
 * Fast-verse lines change faster than a glide can finish;
 * piling animateScroll jobs up made lines ghost over each
 * other. Short lines and multi-line jumps (seek) snap to the
 * same resting offset; normal lines keep the smooth glide.
 */
internal fun lyricsFollowMode(
    activeIndex: Int,
    lastFollowedIndex: Int,
    lineDurationMs: Long
): LyricsFollowMode = when {
    lastFollowedIndex >= 0 &&
        kotlin.math.abs(activeIndex - lastFollowedIndex) > 1 ->
        LyricsFollowMode.SNAP
    lineDurationMs in 1L until 450L -> LyricsFollowMode.SNAP
    else -> LyricsFollowMode.GLIDE
}

/** Which mini-bar face shows: bar, return pill, or nothing. */
internal enum class MiniBarFace { BAR, RETURN_PILL, NONE }

/**
 * The mini-bar (x) hide (vc269): session-hidden hides only
 * the bar — playback continues and the Now Playing return
 * pill is the clear way back. The Settings switch keeps its
 * shipped pill behaviour; a full player stands both down.
 */
internal fun miniBarFace(
    settingsShown: Boolean,
    sessionHidden: Boolean,
    hasSession: Boolean,
    fullPlayerOpen: Boolean
): MiniBarFace = when {
    !hasSession || fullPlayerOpen -> MiniBarFace.NONE
    settingsShown && !sessionHidden -> MiniBarFace.BAR
    else -> MiniBarFace.RETURN_PILL
}

/**
 * Pill tap after the (x) restores the bar itself; pill tap
 * after the Settings switch expands the full player (the
 * shipped behaviour, kept).
 */
internal fun miniReturnPillRestoresBar(
    settingsShown: Boolean,
    sessionHidden: Boolean
): Boolean = settingsShown && sessionHidden

/**
 * Mini video frame size: the parked player's frames arrive
 * at full stage size; converting every one to a full-size
 * bitmap to draw 96x54 dp starved the mini bar on his PC
 * (the picture froze like a thumbnail). Sample down to at
 * most 320x180, aspect kept, never upscale.
 */
internal fun miniVideoSampleSize(
    width: Int,
    height: Int
): Pair<Int, Int> {
    if (width <= 0 || height <= 0) return 0 to 0
    val scale = minOf(
        1f,
        MINI_VIDEO_MAX_WIDTH.toFloat() / width,
        MINI_VIDEO_MAX_HEIGHT.toFloat() / height
    )
    return (width * scale).toInt().coerceAtLeast(1) to
        (height * scale).toInt().coerceAtLeast(1)
}

private const val MINI_VIDEO_MAX_WIDTH = 320
private const val MINI_VIDEO_MAX_HEIGHT = 180

/**
 * Mini video identity: same media re-parked on a new native
 * player is a new mini (the old remember(mediaId) kept the
 * dead player's frame sink, so the mini showed a stale
 * thumbnail/icon while the new player played).
 */
internal fun miniVideoPlayerKey(
    mediaId: String,
    playerIdentity: Int
): String = "$mediaId#$playerIdentity"

/**
 * Point 6 header file count, exact format Pranto gave:
 * "1/168 Tina Kitsune" — position/total, then the folder or
 * album name. [count] never ellipsizes; [contextName] may.
 * Null when there is no truthful position (empty sequence or
 * the displayed file is outside it) — never a faked count.
 */
data class HeaderCountParts(
    val count: String,
    val contextName: String?
)

fun previewHeaderCountParts(
    positionIndex: Int,
    total: Int,
    contextName: String?
): HeaderCountParts? {
    if (total <= 0 || positionIndex !in 0 until total) return null
    return HeaderCountParts(
        count = "${positionIndex + 1}/$total",
        contextName = contextName?.trim()?.takeIf { it.isNotEmpty() }
    )
}

fun previewHeaderCountLabel(
    positionIndex: Int,
    total: Int,
    contextName: String?
): String? = previewHeaderCountParts(positionIndex, total, contextName)
    ?.let { parts ->
        if (parts.contextName == null) {
            parts.count
        } else {
            "${parts.count} ${parts.contextName}"
        }
    }

/**
 * Header position follows the file actually displayed
 * (keep-prior identity), falling back to the current index
 * coerced into the sequence when the displayed file is not
 * in it.
 */
fun previewHeaderPosition(
    displayedFileId: String?,
    sequenceFileIds: List<String>,
    fallbackIndex: Int
): Int {
    val displayed = displayedFileId?.let { sequenceFileIds.indexOf(it) }
        ?: -1
    if (displayed >= 0) return displayed
    if (sequenceFileIds.isEmpty()) return fallbackIndex
    return fallbackIndex.coerceIn(0, sequenceFileIds.lastIndex)
}

/**
 * Point 9 mini-return crash class: an expanded-from-mini
 * player must not outlive its session. When the session ends
 * or the current item vanishes, expanded state resets so the
 * next song never resurrects a stale full player (and the
 * mini bar/pill is the way back, every style — PC has the
 * one mini face; Limusic/YTM-RS/Metrolist styles are absent
 * on PC and held back, not faked).
 */
fun miniExpandedResets(hasSession: Boolean, hasCurrent: Boolean): Boolean =
    !hasSession || !hasCurrent
