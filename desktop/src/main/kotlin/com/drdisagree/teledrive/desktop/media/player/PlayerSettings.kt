package com.drdisagree.teledrive.desktop.media.player

import java.util.prefs.Preferences

/**
 * Desktop player settings that are not part of the shared
 * [com.drdisagree.teledrive.domain.model.UserPreferences] model — kept in
 * a desktop-only prefs node so the shared schema (and Android) is
 * untouched. Today: the seek-interval (the −/+ step is a setting, not a
 * fixed 10 s — spec Part 6.2).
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

    const val DEFAULT_SEEK_INTERVAL_SECONDS = 10
    const val MIN_SEEK_INTERVAL_SECONDS = 1
    const val MAX_SEEK_INTERVAL_SECONDS = 120
    val SEEK_INTERVAL_CHOICES = listOf(5, 10, 15, 30, 60)
}
