package com.drdisagree.teledrive.desktop.media.player.audio

import java.util.prefs.Preferences

/**
 * Audio effects as one mpv `af` chain (spec §7.1: tempo/pitch/reverb
 * presets incl. Slowed+reverb and Nightcore, user-saved presets —
 * the Option A filter surface). Everything the
 * player applies composes into a single chain string, written to the
 * engine in one property set, so effects never fight each other.
 *
 * Filter syntax is libavfilter's, which libmpv exposes through `af`.
 */
enum class AudioEffectPreset(val label: String, val chain: String) {
    FLAT("Flat", ""),
    BASS("Bass", "equalizer=f=60:width_type=o:width=2:g=6,equalizer=f=230:width_type=o:width=2:g=3"),
    VOCAL("Vocal", "equalizer=f=300:width_type=o:width=2:g=-3,equalizer=f=1000:width_type=o:width=2:g=4,equalizer=f=3000:width_type=o:width=2:g=3"),
    CINEMA("Cinema", "equalizer=f=60:width_type=o:width=2:g=4,equalizer=f=8000:width_type=o:width=2:g=2,acompressor=threshold=0.5:ratio=2"),
    SLOWED_REVERB("Slowed + reverb", "rubberband=pitch-scale=0.89,aecho=0.8:0.85:60:0.22"),
    NIGHTCORE("Nightcore", "rubberband=pitch-scale=1.1225")
}

object AudioFilterChain {

    /**
     * Builds the one chain for the engine. [savedChain] (a user-saved
     * preset) replaces the built-in preset's chain; the quick
     * karaoke reducer composes around whichever base is chosen.
     * [pitchPercent] is an independent pitch shift (100 = none).
     *
     * Loudness normalisation was removed at his order (2.1.6:
     * "doesn't work — remove this one"); a preset saved while it
     * existed may still carry its `loudnorm` filter, which is
     * stripped here so the removed feature cannot ride back in
     * through an old preset.
     */
    fun build(
        preset: AudioEffectPreset = AudioEffectPreset.FLAT,
        savedChain: String? = null,
        karaokeQuick: Boolean = false,
        pitchPercent: Int = 100
    ): String {
        val parts = mutableListOf<String>()
        val base = (savedChain ?: preset.chain)
            .split(',')
            .filter {
                val token = it.trim()
                token.isNotBlank() && token != "loudnorm" &&
                    !token.startsWith("loudnorm=") &&
                    !token.startsWith("loudnorm:")
            }
            .joinToString(",")
        if (base.isNotBlank()) parts += base
        if (pitchPercent != 100) {
            parts += "rubberband=pitch-scale=${pitchPercent / 100.0}"
        }
        if (karaokeQuick) parts += KARAOKE_FILTER
        return parts.joinToString(",")
    }

    /** libavfilter's centre-channel vocal reducer — the guaranteed CPU
     *  floor for karaoke (spec §7.2: CPU tiers are the floor). The UVR
     *  separation path is the quality tier above this; see VocalRemoval. */
    const val KARAOKE_FILTER = "karaoke"
}

/** User-saved effect presets (spec §7.1), in the desktop prefs node —
 *  the same desktop-only storage discipline as [com.drdisagree.teledrive
 *  .desktop.media.player.PlayerSettings]. */
class AudioPresetStore(
    private val node: Preferences = Preferences.userRoot()
        .node("com/drdisagree/teledrive/v2/audio-presets")
) {

    fun save(name: String, chain: String) {
        val clean = name.trim()
        if (clean.isEmpty() || chain.isBlank()) return
        runCatching {
            node.put(clean, chain)
            node.flush()
        }
    }

    fun delete(name: String) {
        runCatching {
            node.remove(name.trim())
            node.flush()
        }
    }

    fun all(): Map<String, String> = runCatching {
        node.keys().sorted().associateWith { key -> node.get(key, "") }
            .filterValues { it.isNotEmpty() }
    }.getOrDefault(emptyMap())
}
