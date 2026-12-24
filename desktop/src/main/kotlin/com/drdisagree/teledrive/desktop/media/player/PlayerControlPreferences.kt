package com.drdisagree.teledrive.desktop.media.player

import java.util.prefs.Preferences

/**
 * The old app's "Player slider settings", restored: per-slider auto-hide
 * toggles (volume, brightness), auto-hide player buttons, Show player
 * controls, the shared hide delay, and remember-volume with its toggle.
 *
 * Values live in the v2 prefs node. On first read, any value the old app
 * already stored on this machine (its own node) is carried over, so the
 * settings he chose there are the settings he finds here; writes go to
 * the v2 node only, never back into the old app's.
 */
internal data class PlayerControlPreferences(
    val autoHideVolumeSlider: Boolean = false,
    val autoHideBrightnessSlider: Boolean = false,
    val autoHidePlayerControls: Boolean = true,
    val showPlayerControls: Boolean = true,
    val hideDelayMillis: Long = 3_000L,
    val rememberVolume: Boolean = true,
    val volume: Int = 100,
    /**
     * The black gradient/shadow behind the controls. He likes it
     * (2.1.2: "It's black. It's good") and asked for it as a settings
     * option — on by default, switchable off and back on.
     */
    val showBlackOverlay: Boolean = true,
    /**
     * Last brightness the user set (0-100), or -1 when he never set
     * one. Once set it is HIS value: it survives videos and restarts
     * exactly (0% stays 0%), and monitor polling must never overwrite
     * it with whatever the display reports back (2.1.6: set 0%, next
     * video showed 100%). A stored 0 with no explicit-set marker is
     * migrated to -1 on load (2.1.16, see migrateStoredBrightness):
     * builds before the marker could persist a DDC read of 0 as if
     * he had chosen it, and the slider then showed 0% forever.
     */
    val brightness: Int = -1
) {
    fun normalized(): PlayerControlPreferences = copy(
        hideDelayMillis = hideDelayMillis.coerceIn(MIN_HIDE_DELAY_MS, MAX_HIDE_DELAY_MS),
        volume = volume.coerceIn(0, MAX_PLAYER_VOLUME),
        brightness = brightness.coerceIn(-1, 100)
    )

    companion object {
        const val MIN_HIDE_DELAY_MS = 500L
        const val MAX_HIDE_DELAY_MS = 10_000L
        val HIDE_DELAY_CHOICES_MS = listOf(1_000L, 2_000L, 3_000L, 5_000L, 10_000L)
    }
}

/**
 * Volume cap for every player (2.1.11, his order after the
 * 2.1.10 crash + max-volume delay): 150%, not the engine's
 * 200%. The live/start ramp climbs in 10-point readback-paced
 * steps (50 ms/step best case, 150 ms bound), so 100->200 was
 * 10 steps / 0.5-1.5 s of audible delay at max and the crash
 * switch ran at the extreme 512 aout scale. 150 is the
 * highest cap with at most 5 ramp steps (~250 ms typical),
 * and the switch start applies it synchronously at play time
 * (see VolumeStartGuard), so switching at cap has no ramp
 * delay at all. Stored values above the cap clamp to it on
 * load (normalized()).
 */
internal const val MAX_PLAYER_VOLUME = 150

internal object PlayerControlPreferencesStore {

    private val preferences: Preferences by lazy {
        Preferences.userRoot().node("com/drdisagree/teledrive/v2/player-controls")
    }

    /** The old app's node, read once as a carry-over source. */
    private val legacyPreferences: Preferences by lazy {
        Preferences.userRoot().node("com/drdisagree/teledrive/player-controls")
    }

    fun load(): PlayerControlPreferences = load(preferences, legacyPreferences)

    internal fun load(
        source: Preferences,
        legacy: Preferences?
    ): PlayerControlPreferences = runCatching {
        fun bool(key: String, default: Boolean): Boolean =
            if (source.get(key, null) != null) {
                source.getBoolean(key, default)
            } else {
                legacy?.getBoolean(key, default) ?: default
            }
        fun long(key: String, default: Long): Long =
            if (source.get(key, null) != null) {
                source.getLong(key, default)
            } else {
                legacy?.getLong(key, default) ?: default
            }
        fun int(key: String, default: Int): Int =
            if (source.get(key, null) != null) {
                source.getInt(key, default)
            } else {
                legacy?.getInt(key, default) ?: default
            }
        PlayerControlPreferences(
            autoHideVolumeSlider = bool(KEY_AUTO_HIDE_VOLUME, false),
            autoHideBrightnessSlider = bool(KEY_AUTO_HIDE_BRIGHTNESS, false),
            // The one default that differs from the old app: auto-hide
            // starts on (the player hides after stillness);
            // the toggle restores the old always-up behaviour, and a
            // value carried over from the old app wins either way.
            autoHidePlayerControls = bool(KEY_AUTO_HIDE_PLAYER_CONTROLS, true),
            showPlayerControls = bool(KEY_SHOW_PLAYER_CONTROLS, true),
            hideDelayMillis = long(KEY_HIDE_DELAY, 3_000L),
            rememberVolume = bool(KEY_REMEMBER_VOLUME, true),
            volume = int(KEY_VOLUME, 100),
            showBlackOverlay = bool(KEY_BLACK_OVERLAY, true),
            brightness = migrateStoredBrightness(
                stored = int(KEY_BRIGHTNESS, -1),
                explicitSetMarker =
                    source.getBoolean(KEY_BRIGHTNESS_EXPLICIT, false)
            )
        ).normalized()
    }.getOrDefault(PlayerControlPreferences())

    fun save(value: PlayerControlPreferences) = save(preferences, value)

    /**
     * Persist only the last volume value. Called by the debounced IO
     * writer, never by the slider callback or keyboard handler.
     */
    fun saveVolume(value: Int) = saveVolume(preferences, value)

    /**
     * Persist only the last brightness; debounced writer, like
     * volume. This is the user-set path, so it also writes the
     * explicit-set marker: a 0 saved here is HIS 0 and is never
     * migrated away.
     */
    fun saveBrightness(value: Int) {
        runCatching {
            preferences.putInt(KEY_BRIGHTNESS, value.coerceIn(0, 100))
            preferences.putBoolean(KEY_BRIGHTNESS_EXPLICIT, true)
            preferences.flush()
        }
    }

    internal fun saveVolume(target: Preferences, value: Int) {
        runCatching {
            target.putInt(KEY_VOLUME, value.coerceIn(0, MAX_PLAYER_VOLUME))
            target.flush()
        }
    }

    internal fun save(target: Preferences, value: PlayerControlPreferences) {
        val normalized = value.normalized()
        runCatching {
            target.putBoolean(KEY_AUTO_HIDE_VOLUME, normalized.autoHideVolumeSlider)
            target.putBoolean(KEY_AUTO_HIDE_BRIGHTNESS, normalized.autoHideBrightnessSlider)
            target.putBoolean(KEY_AUTO_HIDE_PLAYER_CONTROLS, normalized.autoHidePlayerControls)
            target.putBoolean(KEY_SHOW_PLAYER_CONTROLS, normalized.showPlayerControls)
            target.putLong(KEY_HIDE_DELAY, normalized.hideDelayMillis)
            target.putBoolean(KEY_REMEMBER_VOLUME, normalized.rememberVolume)
            target.putInt(KEY_VOLUME, normalized.volume)
            target.putBoolean(KEY_BLACK_OVERLAY, normalized.showBlackOverlay)
            target.putInt(KEY_BRIGHTNESS, normalized.brightness)
            // A snapshot brightness >= 0 is his live chosen
            // value (persistControlPreferences carries it only
            // when set by user; in Auto the snapshot carries
            // the loaded -1 and a monitor readback never
            // enters preferences at all), so a snapshot 0 is
            // deliberate and mints the marker — 0% stays 0%
            // (VideoFix217 regression). Legacy stored 0 with
            // no marker still migrates to Auto on load.
            target.putBoolean(
                KEY_BRIGHTNESS_EXPLICIT,
                normalized.brightness >= 0
            )
            target.flush()
        }
    }

    private const val KEY_AUTO_HIDE_VOLUME = "auto_hide_volume_slider"
    private const val KEY_AUTO_HIDE_BRIGHTNESS = "auto_hide_brightness_slider_v2"
    private const val KEY_AUTO_HIDE_PLAYER_CONTROLS = "auto_hide_player_controls_v2"
    private const val KEY_SHOW_PLAYER_CONTROLS = "show_player_controls"
    private const val KEY_HIDE_DELAY = "slider_hide_delay_ms"
    private const val KEY_REMEMBER_VOLUME = "remember_volume_across_media"
    private const val KEY_VOLUME = "last_player_volume"
    private const val KEY_BLACK_OVERLAY = "show_black_overlay"
    private const val KEY_BRIGHTNESS = "last_player_brightness"
    private const val KEY_BRIGHTNESS_EXPLICIT =
        "last_player_brightness_explicit"
}

/**
 * Stored-brightness migration (2.1.16, noted not silent):
 * a stored 0% with no explicit-set marker is treated as
 * never-set (-1), because pre-marker builds could persist a
 * monitor DDC read of 0 (unsupported/ignored DDC reporting
 * minimum) as if he had dragged the slider there — after
 * which polling stood down forever and every video opened
 * at Brightness 0%. The slider then starts at 100 and syncs
 * from the monitor until he sets a value; the first value
 * he sets (including a deliberate 0) writes the marker and
 * is preserved exactly from then on. Any stored value above
 * 0 is his and is never touched.
 */
internal fun migrateStoredBrightness(
    stored: Int,
    explicitSetMarker: Boolean
): Int = if (stored == 0 && !explicitSetMarker) -1 else stored
