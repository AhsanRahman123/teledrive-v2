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

    const val DEFAULT_VIDEO_VOLUME = 100
    const val MAX_VIDEO_VOLUME = 200
    const val DEFAULT_AUTO_HIDE_SECONDS = 3
    const val MAX_AUTO_HIDE_SECONDS = 30
    val AUTO_HIDE_CHOICES = listOf(0, 2, 3, 5, 10)

    const val DEFAULT_SEEK_INTERVAL_SECONDS = 10
    const val MIN_SEEK_INTERVAL_SECONDS = 1
    const val MAX_SEEK_INTERVAL_SECONDS = 120
    val SEEK_INTERVAL_CHOICES = listOf(5, 10, 15, 30, 60)
}

internal fun clampVideoVolume(volume: Int): Int =
    volume.coerceIn(0, PlayerSettings.MAX_VIDEO_VOLUME)

internal fun clampAutoHideSeconds(seconds: Int): Int =
    seconds.coerceIn(0, PlayerSettings.MAX_AUTO_HIDE_SECONDS)
