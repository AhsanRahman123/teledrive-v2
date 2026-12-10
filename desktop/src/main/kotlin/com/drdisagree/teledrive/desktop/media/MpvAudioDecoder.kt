package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.desktop.media.player.mpv.LibMpv
import com.drdisagree.teledrive.desktop.media.player.mpv.MpvPlayback
import com.drdisagree.teledrive.desktop.media.player.mpv.mpvArgs
import java.io.File

/**
 * Decodes any local audio file to a 44.1 kHz stereo WAV with a
 * short-lived headless libmpv instance (`ao=pcm`) — the same
 * proven pattern [VideoFrameThumbnailer] uses for video frames,
 * pointed at audio. The UVR separator consumes WAV at exactly
 * that rate; songs arrive as MP3/FLAC/OGG, so this is the bridge.
 * Any failure answers false and the caller reports it; the
 * player's own mpv instance is never touched.
 */
object MpvAudioDecoder {

    private val decodeLock = Any()

    fun decodeToWav(source: File, dest: File): Boolean {
        if (!source.exists()) return false
        val lib = MpvPlayback.library() ?: return false
        synchronized(decodeLock) {
            return runCatching { decode(lib, source, dest) }
                .onFailure { SafeLog.w(TAG, "audio decode failed for ${source.name}", it) }
                .getOrDefault(false)
        }
    }

    private fun decode(lib: LibMpv, source: File, dest: File): Boolean {
        dest.parentFile?.mkdirs()
        dest.delete()
        val context = lib.mpv_create() ?: return false
        try {
            fun option(name: String, value: String) {
                lib.mpv_set_option_string(context, name, value)
            }
            option("vo", "null")
            option("ao", "pcm")
            option("ao-pcm-file", dest.absolutePath)
            option("audio-samplerate", "44100")
            option("audio-channels", "stereo")
            option("really-quiet", "yes")
            if (lib.mpv_initialize(context) != 0) return false
            lib.mpv_command(context, mpvArgs("loadfile", source.absolutePath))

            // ao=pcm is untimed (it writes as fast as the decoder
            // produces), but a wedged stream must not spin forever:
            // finish on EOF, fail if the output stops growing.
            val deadline = System.nanoTime() + MAX_NANOS
            var lastSize = -1L
            var lastGrowthAt = System.nanoTime()
            while (System.nanoTime() < deadline) {
                val size = if (dest.exists()) dest.length() else 0L
                if (size != lastSize) {
                    lastSize = size
                    lastGrowthAt = System.nanoTime()
                }
                if (eofReached(lib, context) && size > WAV_HEADER_BYTES) return true
                if (System.nanoTime() - lastGrowthAt > NO_GROWTH_NANOS) break
                Thread.sleep(POLL_MS)
            }
            return dest.exists() && dest.length() > WAV_HEADER_BYTES && eofReached(lib, context)
        } finally {
            runCatching { lib.mpv_terminate_destroy(context) }
        }
    }

    private fun eofReached(lib: LibMpv, context: com.sun.jna.Pointer): Boolean {
        val value = lib.mpv_get_property_string(context, "eof-reached") ?: return false
        return try {
            value.getString(0) == "yes"
        } finally {
            lib.mpv_free(value)
        }
    }

    private const val TAG = "MpvAudioDecoder"
    private const val POLL_MS = 200L
    private const val WAV_HEADER_BYTES = 44L
    private const val NO_GROWTH_NANOS = 90_000_000_000L
    private const val MAX_NANOS = 1_800_000_000_000L
}
