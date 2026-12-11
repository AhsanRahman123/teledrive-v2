package com.drdisagree.teledrive.desktop.media.player.mpv

import com.drdisagree.teledrive.desktop.media.player.EDGE_NONE
import com.drdisagree.teledrive.desktop.media.player.EDGE_OUTLINE
import com.drdisagree.teledrive.desktop.media.player.EDGE_SHADOW
import com.drdisagree.teledrive.desktop.media.player.SubtitleAppearance
import kotlin.math.roundToInt

/**
 * Maps [SubtitleAppearance] to libmpv properties. mpv colours are
 * #RRGGBBAA hex strings. The mapping is pure and pinned by tests so the
 * direction of every scale (bigger text scale = bigger subtitles, higher
 * position fraction = lower on screen) cannot silently invert — the
 * failure the VLC line shipped twice (its PC-9 bug).
 *
 * With system defaults on, only size and position are emitted (the two
 * things a user may have changed without leaving default styling); mpv's
 * own font/colour defaults stand.
 */
internal fun SubtitleAppearance.toMpvProperties(): Map<String, String> {
    val value = normalized()
    val properties = linkedMapOf<String, String>()
    properties["sub-scale"] = value.textScale.toString()
    // sub-pos: 0 = top, 100 = bottom. The appearance fraction grows
    // downward the same way, so the mapping is direct.
    properties["sub-pos"] = (value.verticalPosition * 100f).roundToInt().toString()
    if (value.useSystemDefaults) return properties

    properties["sub-font"] = value.fontFamily
    properties["sub-color"] = mpvColor(value.textColor, value.textOpacity)
    properties["sub-border-color"] = mpvColor(value.edgeColor, value.edgeOpacity)
    // mpv has one background-box colour for both the per-line
    // background and the old app's window box; a visible window colour
    // is the more deliberate choice, so it takes precedence.
    val windowVisible = value.windowOpacity > 0.05f
    properties["sub-back-color"] = if (windowVisible) {
        mpvColor(value.windowColor, value.windowOpacity)
    } else {
        mpvColor(value.backgroundColor, value.backgroundOpacity)
    }
    properties["sub-border-style"] = when {
        // A visible background/window box wins over the outline when
        // the user gave it real opacity; otherwise outline/shadow.
        windowVisible || value.backgroundOpacity > 0.05f -> "background-box"
        value.edgeType == EDGE_NONE -> "none"
        value.edgeType == EDGE_SHADOW -> "outline-and-shadow"
        else -> "outline-and-shadow"
    }
    properties["sub-border-size"] = when (value.edgeType) {
        EDGE_NONE -> "0"
        EDGE_OUTLINE, EDGE_SHADOW -> "3"
        else -> "3"
    }
    properties["sub-shadow-offset"] = if (value.edgeType == EDGE_SHADOW) "2" else "0"
    return properties
}

/** ARGB int + opacity -> mpv's #RRGGBBAA string. */
internal fun mpvColor(argb: Int, opacity: Float): String {
    val red = (argb ushr 16) and 0xFF
    val green = (argb ushr 8) and 0xFF
    val blue = argb and 0xFF
    val alpha = (opacity.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
    return "#%02X%02X%02X%02X".format(red, green, blue, alpha)
}
