package com.drdisagree.teledrive.presentation.transfers

import com.drdisagree.teledrive.domain.model.TransferWidgetKind
import com.drdisagree.teledrive.domain.model.WidgetColourSpec
import com.drdisagree.teledrive.domain.model.WidgetFaceTone
import com.drdisagree.teledrive.domain.model.WidgetPlacement

/**
 * Pure logic for the transfer-widget family (Clean Card, Capsule,
 * Pranto Island): the sixteen preset colours, face tones, honest
 * counts, plain-words headlines and the Island's dot/announce/
 * live/done states. Everything here is decided without Compose
 * so the worst cases (huge counts, long stage words, every
 * colour on every face) are pinned by tests.
 */

/** One preset colour: plain name plus ARGB. */
data class WidgetPresetColour(val name: String, val argb: Int)

/**
 * The sixteen presets in the approved order (colour mock
 * 2026-12-24). Index is what [WidgetColourSpec.preset] stores;
 * never reorder — saved choices point at these positions.
 */
val WIDGET_PRESET_COLOURS: List<WidgetPresetColour> = listOf(
    WidgetPresetColour("Orange", 0xFFF97316.toInt()),
    WidgetPresetColour("Amber", 0xFFF59E0B.toInt()),
    WidgetPresetColour("Yellow", 0xFFEAB308.toInt()),
    WidgetPresetColour("Lime", 0xFF84CC16.toInt()),
    WidgetPresetColour("Green", 0xFF16A34A.toInt()),
    WidgetPresetColour("Teal", 0xFF0D9488.toInt()),
    WidgetPresetColour("Cyan", 0xFF0891B2.toInt()),
    WidgetPresetColour("Blue", 0xFF2563EB.toInt()),
    WidgetPresetColour("Indigo", 0xFF4F46E5.toInt()),
    WidgetPresetColour("Purple", 0xFF9333EA.toInt()),
    WidgetPresetColour("Pink", 0xFFDB2777.toInt()),
    WidgetPresetColour("Red", 0xFFDC2626.toInt()),
    WidgetPresetColour("Brown", 0xFF92400E.toInt()),
    WidgetPresetColour("Slate", 0xFF475569.toInt()),
    WidgetPresetColour("Black", 0xFF1C1917.toInt()),
    WidgetPresetColour("White", 0xFFFFFFFF.toInt())
)

/** The accent colour a spec resolves to (own colour or preset). */
fun widgetAccentArgb(spec: WidgetColourSpec): Int =
    if (spec.preset < 0) {
        if (spec.customArgb != 0) {
            spec.customArgb
        } else {
            WIDGET_PRESET_COLOURS[7].argb
        }
    } else {
        WIDGET_PRESET_COLOURS[spec.preset.coerceIn(0, 15)].argb
    }

/** The fade's second colour, or the accent itself when no fade. */
fun widgetFadeArgb(spec: WidgetColourSpec): Int =
    if (spec.fadeArgb != 0) spec.fadeArgb else widgetAccentArgb(spec)

fun widgetHasFade(spec: WidgetColourSpec): Boolean =
    spec.fadeArgb != 0 && spec.fadeArgb != widgetAccentArgb(spec)

/** Resolved face colours as ARGB ints (Compose-free, testable). */
data class WidgetFaceColours(
    val faceArgb: Int,
    val textArgb: Int,
    val mutedArgb: Int,
    val accentArgb: Int,
    val fadeArgb: Int,
    val darkFace: Boolean,
    /** Gradient partner of [faceArgb] (two-colour fade paints
     *  the whole face, not just a chip). Equals [faceArgb]
     *  when no fade is chosen. */
    val faceFadeArgb: Int = faceArgb
)

/**
 * vc263: the chosen colour PAINTS the face. Light tone mixes the
 * colour into white, dark tone mixes it into near-black, and a
 * two-colour fade gradients the whole face between the two
 * tints. Words are chosen (and the tint deepened if needed) for
 * WCAG AA contrast on both gradient ends; the ring/bar accent
 * is pushed until it reads against the painted face. AUTO
 * follows the app theme. A white/black preset accent on a
 * same-tone face would vanish, so the accent is nudged to a
 * readable slate/near-white in that one clash (face choice wins).
 */
fun widgetFaceColours(
    spec: WidgetColourSpec,
    appDarkTheme: Boolean
): WidgetFaceColours {
    val darkFace = when (spec.tone) {
        WidgetFaceTone.AUTO -> appDarkTheme
        WidgetFaceTone.LIGHT -> false
        WidgetFaceTone.DARK -> true
    }
    var accent = widgetAccentArgb(spec)
    var fade = widgetFadeArgb(spec)
    if (!darkFace && accent == 0xFFFFFFFF.toInt()) {
        accent = 0xFF475569.toInt()
        if (fade == 0xFFFFFFFF.toInt()) fade = accent
    }
    if (darkFace && accent == 0xFF1C1917.toInt()) {
        accent = 0xFFF8FAFC.toInt()
        if (fade == 0xFF1C1917.toInt()) fade = accent
    }
    val base = if (darkFace) 0xFF10141B.toInt() else 0xFFFFFFFF.toInt()
    val darkText = 0xFF14202E.toInt()
    val lightText = 0xFFF3F6FB.toInt()
    // Deepen the tint toward the base until words read at AA on
    // both gradient ends. Starts visibly painted; only extreme
    // colours (yellow on light, white on dark) need extra steps.
    var mix = if (darkFace) 0.66f else 0.76f
    var face = mixArgb(accent, base, mix)
    var faceFade = mixArgb(fade, base, mix)
    fun bestTextContrast(): Double = maxOf(
        minOf(
            contrastRatioArgb(darkText, face),
            contrastRatioArgb(darkText, faceFade)
        ),
        minOf(
            contrastRatioArgb(lightText, face),
            contrastRatioArgb(lightText, faceFade)
        )
    )
    while (bestTextContrast() < 4.5 && mix < 0.97f) {
        mix += 0.05f
        face = mixArgb(accent, base, mix)
        faceFade = mixArgb(fade, base, mix)
    }
    val text = if (
        minOf(
            contrastRatioArgb(darkText, face),
            contrastRatioArgb(darkText, faceFade)
        ) >= minOf(
            contrastRatioArgb(lightText, face),
            contrastRatioArgb(lightText, faceFade)
        )
    ) {
        darkText
    } else {
        lightText
    }
    // Muted words: text softened toward the face, kept readable.
    var mutedMix = 0.34f
    var muted = mixArgb(text, face, mutedMix)
    while (
        minOf(
            contrastRatioArgb(muted, face),
            contrastRatioArgb(muted, faceFade)
        ) < 3.0 && mutedMix > 0.05f
    ) {
        mutedMix -= 0.06f
        muted = mixArgb(text, face, mutedMix)
    }
    // Ring/bar accent must read against the painted face.
    val pushTarget = if (darkFace) 0xFFFFFFFF.toInt() else 0xFF000000.toInt()
    var readableAccent = accent
    var steps = 0
    while (contrastRatioArgb(readableAccent, face) < 2.8 && steps < 10) {
        readableAccent = mixArgb(readableAccent, pushTarget, 0.14f)
        steps++
    }
    var readableFade = fade
    steps = 0
    while (contrastRatioArgb(readableFade, faceFade) < 2.8 && steps < 10) {
        readableFade = mixArgb(readableFade, pushTarget, 0.14f)
        steps++
    }
    return WidgetFaceColours(
        faceArgb = face,
        textArgb = text,
        mutedArgb = muted,
        accentArgb = readableAccent,
        fadeArgb = readableFade,
        darkFace = darkFace,
        faceFadeArgb = faceFade
    )
}

/**
 * Honest counts, one consistent set on every face: active means
 * actually running (never queued work dressed as running),
 * waiting is the queue, done/failed/paused are their own facts.
 */
data class WidgetCounts(
    val active: Int,
    val waiting: Int,
    val done: Int,
    val failed: Int,
    val paused: Int,
    /** Picked files still being prepared/enqueued (slice E). */
    val preparing: Int = 0
)

fun widgetCounts(summary: TransferStripSummary): WidgetCounts = WidgetCounts(
    active = summary.runningCount,
    waiting = summary.queuedCount,
    done = summary.completedCount,
    failed = summary.failedCount,
    paused = summary.pausedCount,
    preparing = summary.enqueueingCount
)

/** Chips for the Clean Card: only facts that exist, labelled. */
fun widgetChips(summary: TransferStripSummary): List<String> {
    val counts = widgetCounts(summary)
    return buildList {
        if (counts.active > 0) add("${counts.active} active")
        if (counts.waiting > 0) add("${counts.waiting} waiting")
        if (counts.preparing > 0) add("${counts.preparing} preparing")
        if (counts.paused > 0) add("${counts.paused} paused")
        if (counts.done > 0) add("${counts.done} done")
        if (counts.failed > 0) add("${counts.failed} failed")
    }
}

/** Seconds left at the live speed, or null when unknowable. */
fun widgetEtaSeconds(summary: TransferStripSummary): Long? {
    val speed = summary.speedBytesPerSecond
    val remaining = summary.totalBytes - summary.transferredBytes
    if (speed <= 0 || remaining <= 0) return null
    return (remaining + speed - 1) / speed
}

/** Plain-words time left: "about 40 sec left", never "00:00:40". */
fun etaPlainWords(seconds: Long?): String? = when {
    seconds == null -> null
    seconds < 5 -> "almost done"
    seconds < 60 -> "about $seconds sec left"
    seconds < 3600 -> {
        val minutes = (seconds + 30) / 60
        if (minutes <= 1L) "about 1 min left" else "about $minutes min left"
    }
    else -> {
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        if (minutes == 0L) {
            "about $hours h left"
        } else {
            "about $hours h $minutes min left"
        }
    }
}

/** What kind of moment the widgets are describing. */
enum class WidgetMoment {
    UPLOADING,
    DOWNLOADING,
    BOTH_WAYS,
    WAITING_STAGE,
    WAITING_QUEUE,
    PREPARING,
    PAUSED,
    ALL_DONE,
    FAILED,
    IDLE
}

fun widgetMoment(summary: TransferStripSummary): WidgetMoment = when {
    summary.uploadingCount > 0 && summary.downloadingCount > 0 ->
        WidgetMoment.BOTH_WAYS
    summary.uploadingCount > 0 -> WidgetMoment.UPLOADING
    summary.downloadingCount > 0 -> WidgetMoment.DOWNLOADING
    summary.stageLabel != null && summary.activeCount > 0 ->
        WidgetMoment.WAITING_STAGE
    summary.queuedCount > 0 -> WidgetMoment.WAITING_QUEUE
    // Slice E honesty: never idle/paused/done while an import
    // is still preparing files that have no transfer row yet.
    summary.enqueueingCount > 0 -> WidgetMoment.PREPARING
    summary.pausedCount > 0 -> WidgetMoment.PAUSED
    summary.failedCount > 0 && summary.activeCount == 0 ->
        WidgetMoment.FAILED
    summary.completedCount > 0 && summary.activeCount == 0 ->
        WidgetMoment.ALL_DONE
    else -> WidgetMoment.IDLE
}

/** Title + one plain subtitle line for a face. */
data class WidgetHeadline(val title: String, val subtitle: String)

/**
 * Headline words. [speedLabel] and [etaLabel] are pre-formatted
 * by the caller; counts in the title are the files in motion
 * (running + waiting in that direction is unknowable per
 * direction, so the title names the direction and the chips
 * carry the exact counts — no invented number).
 */
fun widgetHeadline(
    summary: TransferStripSummary,
    speedLabel: String?,
    etaLabel: String?
): WidgetHeadline {
    val counts = widgetCounts(summary)
    val percent = "${summary.percent}%"
    fun movingSubtitle(): String = listOfNotNull(
        percent.takeIf { summary.totalBytes > 0 },
        speedLabel,
        etaLabel
    ).joinToString(" · ").ifEmpty { "Starting…" }
    return when (widgetMoment(summary)) {
        WidgetMoment.UPLOADING ->
            WidgetHeadline("Uploading", movingSubtitle())
        WidgetMoment.DOWNLOADING ->
            WidgetHeadline("Downloading", movingSubtitle())
        WidgetMoment.BOTH_WAYS ->
            WidgetHeadline("Upload + Download", movingSubtitle())
        WidgetMoment.WAITING_STAGE -> WidgetHeadline(
            title = summary.stageLabel ?: "Waiting…",
            subtitle = "Starts again by itself · $percent"
        )
        WidgetMoment.WAITING_QUEUE -> WidgetHeadline(
            title = "Waiting to start",
            subtitle = "${counts.waiting} waiting · starts by itself"
        )
        WidgetMoment.PREPARING -> WidgetHeadline(
            title = "Preparing ${summary.enqueueingCount}…",
            subtitle = "Getting files ready"
        )
        WidgetMoment.PAUSED -> WidgetHeadline(
            title = "Paused",
            subtitle = "$percent · tap play to continue"
        )
        WidgetMoment.ALL_DONE -> WidgetHeadline(
            title = "All done",
            subtitle = "${counts.done} done · nothing waiting"
        )
        WidgetMoment.FAILED -> WidgetHeadline(
            title = if (counts.failed == 1) {
                "1 file could not finish"
            } else {
                "${counts.failed} files could not finish"
            },
            subtitle = if (counts.done > 0) {
                "${counts.done} done · tap Retry for the ${counts.failed}"
            } else {
                "Tap Retry to try again"
            }
        )
        WidgetMoment.IDLE -> WidgetHeadline(
            title = "Transfers",
            subtitle = "Nothing moving right now"
        )
    }
}

/** Pranto Island faces: dot at rest, stretch to announce, live
 *  pill while work moves, All done, then melt back to the dot. */
enum class IslandFace {
    DOT,
    ANNOUNCE,
    LIVE,
    DONE,
    PANEL
}

/**
 * Island state machine as a pure decision. [announceUntilMs] is
 * set when activity starts (stretch announcement), [doneUntilMs]
 * when the last work finishes (All done, then melt). A paused
 * or failed set is not "activity": the island rests as a dot
 * with the panel one tap away, it does not nag.
 */
fun islandFace(
    summary: TransferStripSummary,
    panelOpen: Boolean,
    announceUntilMs: Long,
    doneUntilMs: Long,
    nowMs: Long
): IslandFace = when {
    panelOpen -> IslandFace.PANEL
    summary.activeCount > 0 && nowMs < announceUntilMs ->
        IslandFace.ANNOUNCE
    summary.activeCount > 0 -> IslandFace.LIVE
    summary.enqueueingCount > 0 -> IslandFace.LIVE
    nowMs < doneUntilMs && summary.completedCount > 0 -> IslandFace.DONE
    else -> IslandFace.DOT
}

/**
 * Activity start = work appeared where there was none. Used to
 * stretch-announce once, not on every count change.
 */
fun activityStarted(previousActive: Int, currentActive: Int): Boolean =
    previousActive == 0 && currentActive > 0

/** Work finished = active emptied into done (not into pause). */
fun activityFinished(
    previousActive: Int,
    currentActive: Int,
    completedCount: Int
): Boolean = previousActive > 0 && currentActive == 0 && completedCount > 0

/**
 * Where a hidden widget tucks: the nearest corner of the
 * content area, from its resting anchor. The corner tab sits
 * there; one tap returns the widget to its anchor. Hiding
 * never touches the transfer itself.
 */
fun tuckedCorner(placement: WidgetPlacement): Pair<Float, Float> =
    (if (placement.centreX < 0.5f) 0f else 1f) to
        (if (placement.centreY < 0.5f) 0f else 1f)

/**
 * Panel width: spacious, capped at 480dp, always leaving side
 * margins inside the safe rect (vc263: min(480, safe - 32)).
 */
fun widgetPanelWidthDp(contentWidthDp: Float): Float =
    minOf(480f, (contentWidthDp - 32f).coerceAtLeast(240f))

/** Clean Card active width: capped card, never a full-width bar. */
fun cleanCardWidthDp(contentWidthDp: Float): Float =
    minOf(340f, (contentWidthDp - 32f).coerceAtLeast(240f))

/** Capsule / Island active pill width: content-width, capped. */
fun pillWidthDp(contentWidthDp: Float): Float =
    minOf(300f, (contentWidthDp - 32f).coerceAtLeast(220f))

