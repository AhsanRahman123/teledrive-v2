package com.drdisagree.teledrive.desktop.media.player

import java.util.prefs.Preferences

/**
 * Desktop player settings that are not part of the shared
 * [com.drdisagree.teledrive.domain.model.UserPreferences] model — kept in
 * a desktop-only prefs node so the shared schema (and Android) is
 * untouched. Today: the seek-interval (the −/+ step is a setting, not a
 * fixed 10 s — spec Part 6.2), the remembered video volume, and how long
 * the video controls stay up before auto-hiding (0 = never hide).
 */
internal object PlayerSettings {

    private val preferences: Preferences by lazy {
        Preferences.userRoot().node("com/drdisagree/teledrive/v2/player")
    }

    var seekIntervalSeconds: Int
        get() = preferences.getInt("seek_interval_seconds", DEFAULT_SEEK_INTERVAL_SECONDS)
            .coerceIn(MIN_SEEK_INTERVAL_SECONDS, MAX_SEEK_INTERVAL_SECONDS)
        set(value) {
            runCatching {
                preferences.putInt(
                    "seek_interval_seconds",
                    value.coerceIn(MIN_SEEK_INTERVAL_SECONDS, MAX_SEEK_INTERVAL_SECONDS)
                )
                preferences.flush()
            }
        }

    /** Volume the video player starts at, remembered across sessions. */
    var videoVolume: Int
        get() = clampVideoVolume(preferences.getInt("video_volume", DEFAULT_VIDEO_VOLUME))
        set(value) {
            runCatching {
                preferences.putInt("video_volume", clampVideoVolume(value))
                preferences.flush()
            }
        }

    /** Seconds before the video controls auto-hide; 0 keeps them up. */
    var controlsAutoHideSeconds: Int
        get() = clampAutoHideSeconds(
            preferences.getInt("controls_auto_hide_seconds", DEFAULT_AUTO_HIDE_SECONDS)
        )
        set(value) {
            runCatching {
                preferences.putInt("controls_auto_hide_seconds", clampAutoHideSeconds(value))
                preferences.flush()
            }
        }

    /**
     * Audio face controls (old-app parity): auto-hide while playing,
     * and the master show/hide the H key and a left-click toggle.
     * Both are two-way doors — each switch undoes itself.
     */
    var audioAutoHideControls: Boolean
        get() = preferences.getBoolean("audio_auto_hide_controls", false)
        set(value) {
            runCatching {
                preferences.putBoolean("audio_auto_hide_controls", value)
                preferences.flush()
            }
        }

    var audioShowControls: Boolean
        get() = preferences.getBoolean("audio_show_controls", true)
        set(value) {
            runCatching {
                preferences.putBoolean("audio_show_controls", value)
                preferences.flush()
            }
        }

    /** Auto-next: roll into the next queue item at end of video. */
    var autoNext: Boolean
        get() = preferences.getBoolean("auto_next", true)
        set(value) {
            runCatching {
                preferences.putBoolean("auto_next", value)
                preferences.flush()
            }
        }

    /** Manual video brightness (0-100, 50 = neutral), remembered per app. */
    var videoBrightness: Int
        get() = preferences.getInt("video_brightness", 50).coerceIn(0, 100)
        set(value) {
            runCatching {
                preferences.putInt("video_brightness", value.coerceIn(0, 100))
                preferences.flush()
            }
        }

    /** PiP window spot/size (2.1.12); -1 = never placed. */
    var pipX: Int
        get() = preferences.getInt("pip_x", -1)
        set(value) {
            runCatching {
                preferences.putInt("pip_x", value)
                preferences.flush()
            }
        }

    var pipY: Int
        get() = preferences.getInt("pip_y", -1)
        set(value) {
            runCatching {
                preferences.putInt("pip_y", value)
                preferences.flush()
            }
        }

    var pipWidth: Int
        get() = preferences.getInt("pip_width", DEFAULT_PIP_WIDTH)
            .coerceIn(MIN_PIP_WIDTH, MAX_PIP_WIDTH)
        set(value) {
            runCatching {
                preferences.putInt(
                    "pip_width",
                    value.coerceIn(MIN_PIP_WIDTH, MAX_PIP_WIDTH)
                )
                preferences.flush()
            }
        }

    const val DEFAULT_PIP_WIDTH = 480
    const val MIN_PIP_WIDTH = 240
    const val MAX_PIP_WIDTH = 1280

    const val DEFAULT_VIDEO_VOLUME = 100
    const val MAX_VIDEO_VOLUME = MAX_PLAYER_VOLUME
    const val DEFAULT_AUTO_HIDE_SECONDS = 3
    const val MAX_AUTO_HIDE_SECONDS = 30
    val AUTO_HIDE_CHOICES = listOf(0, 2, 3, 5, 10)

    const val DEFAULT_SEEK_INTERVAL_SECONDS = 10
    const val MIN_SEEK_INTERVAL_SECONDS = 1
    const val MAX_SEEK_INTERVAL_SECONDS = 600
    val SEEK_INTERVAL_CHOICES = listOf(5, 10, 15, 30, 60)
}

/**
 * Parses his custom seek-interval value (2.1.2 ask: a custom option,
 * not only presets). Accepts plain seconds ("7", "90") and m:ss
 * ("1:30"); anything else, zero, or out of range answers null so the
 * dialog can say so instead of silently clamping to a wrong step.
 */
internal fun parseCustomSeekIntervalSeconds(text: String): Int? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null
    val seconds = if (':' in trimmed) {
        val parts = trimmed.split(':')
        if (parts.size != 2) return null
        val minutes = parts[0].toIntOrNull() ?: return null
        val rest = parts[1].toIntOrNull() ?: return null
        if (minutes < 0 || rest !in 0..59) return null
        minutes * 60 + rest
    } else {
        trimmed.toIntOrNull() ?: return null
    }
    return seconds.takeIf {
        it in PlayerSettings.MIN_SEEK_INTERVAL_SECONDS..
            PlayerSettings.MAX_SEEK_INTERVAL_SECONDS
    }
}

internal fun clampVideoVolume(volume: Int): Int =
    volume.coerceIn(0, PlayerSettings.MAX_VIDEO_VOLUME)

internal fun clampAutoHideSeconds(seconds: Int): Int =
    seconds.coerceIn(0, PlayerSettings.MAX_AUTO_HIDE_SECONDS)

/** PiP height for [width] at a locked [aspect] (w/h). */
internal fun pipHeightForWidth(width: Int, aspect: Float): Int {
    val safeAspect = aspect.takeIf { it > 0.1f } ?: (16f / 9f)
    return (width.coerceIn(
        PlayerSettings.MIN_PIP_WIDTH, PlayerSettings.MAX_PIP_WIDTH
    ) / safeAspect).toInt().coerceAtLeast(90)
}

/**
 * Clamps a PiP window position fully inside a screen of
 * [screenWidth]x[screenHeight] (drag move clamp, 2.1.12).
 */
internal fun clampPipPosition(
    x: Int, y: Int, width: Int, height: Int,
    screenWidth: Int, screenHeight: Int
): Pair<Int, Int> {
    val maxX = (screenWidth - width).coerceAtLeast(0)
    val maxY = (screenHeight - height).coerceAtLeast(0)
    return x.coerceIn(0, maxX) to y.coerceIn(0, maxY)
}

/** Resize by a horizontal drag delta, aspect locked. */
internal fun pipResizeWidth(startWidth: Int, deltaX: Int): Int =
    (startWidth + deltaX).coerceIn(
        PlayerSettings.MIN_PIP_WIDTH, PlayerSettings.MAX_PIP_WIDTH
    )
