package com.drdisagree.teledrive.desktop.media.player.audio

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos

/**
 * The MDX-Net separation pipeline (spec §7.2), a faithful port of the
 * UVR project's published inference path (SeperateMDX in UVR's
 * separate.py + the STFT in its lib_v5/tfc_tdf_v3.py), driven by each
 * model's own published configuration from UVR's model_data.json —
 * the values in [MdxConfig] are keyed by the model file's hash in
 * that file, never guessed:
 *
 *  - the mix is padded with n_fft/2 zeros at the head and out to a
 *    whole number of generation windows at the tail, then processed
 *    in chunks of hop·(dim_t−1) samples stepped by chunk − n_fft
 *    (UVR's "Default" overlap), each chunk Hann-windowed
 *    (np.hanning) and overlap-added with a matching divider;
 *  - each chunk runs: centred STFT (periodic Hann, reflect padding)
 *    cropped to dim_f bins, the first three bins zeroed, the ONNX
 *    model, and the inverse STFT (zero-padded back to n_fft/2+1
 *    bins, squared-window normalised);
 *  - the result is un-padded, truncated to the mix length and scaled
 *    by the model's compensate factor — that is the primary stem;
 *    the secondary stem is the mix minus the primary, exactly as UVR
 *    derives it.
 *
 * The port was validated against UVR's own torch reference
 * implementation (identical output on the same input) and against
 * the real Voc_FT model on real music before it was wired in.
 */

/** Which stem the model itself estimates; the other is derived. */
enum class MdxPrimaryStem { VOCALS, INSTRUMENTAL }

/** One model's published MDX configuration (UVR model_data.json). */
data class MdxConfig(
    val nFft: Int,
    val dimF: Int,
    val dimT: Int,
    val hop: Int = 1024,
    val compensate: Double,
    val primaryStem: MdxPrimaryStem
) {
    val sampleRate: Int get() = 44_100
}

/** Stereo float PCM, one array per channel. */
class StereoPcm(val sampleRate: Int, val left: FloatArray, val right: FloatArray) {
    val frames: Int get() = left.size
}

/** Runs one spectrogram chunk through a separation model:
 *  input and output are packed [4][dimF][dimT] (L-re, L-im, R-re,
 *  R-im), the MDX-Net ONNX signature. */
fun interface MdxModelRunner {
    fun run(input: FloatArray): FloatArray
}

class MdxSeparator(
    private val config: MdxConfig,
    private val runner: MdxModelRunner
) : java.io.Closeable {

    /** Releases the model session when the runner holds one. */
    override fun close() {
        (runner as? java.io.Closeable)?.close()
    }

    /** The execution provider the runner engaged (e.g. DirectML
     *  or CPU), when the runner can say — reported so a CPU run
     *  never reads as a DirectML one. */
    val runnerProvider: String?
        get() = (runner as? OnnxMdxModel)?.providerName

    private val stft = MdxStft(config)

    /** The primary stem waveform for [mix] (44.1 kHz stereo). */
    fun demix(mix: StereoPcm, onProgress: (Float) -> Unit = {}): StereoPcm {
        require(mix.sampleRate == config.sampleRate) {
            "MDX models run at ${config.sampleRate} Hz, got ${mix.sampleRate}"
        }
        val n = mix.frames
        val trim = config.nFft / 2
        val chunkSize = config.hop * (config.dimT - 1)
        val genSize = chunkSize - 2 * trim
        val pad = genSize + trim - (n % genSize)
        val total = trim + n + pad

        val mixtureL = FloatArray(total)
        val mixtureR = FloatArray(total)
        mix.left.copyInto(mixtureL, trim)
        mix.right.copyInto(mixtureR, trim)

        val resultL = FloatArray(total)
        val resultR = FloatArray(total)
        val divider = FloatArray(total)

        val step = chunkSize - config.nFft
        var start = 0
        var chunksDone = 0
        val chunksTotal = (total + step - 1) / step
        while (start < total) {
            val end = minOf(start + chunkSize, total)
            val actual = end - start
            val chunkL = FloatArray(chunkSize)
            val chunkR = FloatArray(chunkSize)
            mixtureL.copyInto(chunkL, 0, start, start + actual)
            mixtureR.copyInto(chunkR, 0, start, start + actual)
            val spec = stft.forward(chunkL, chunkR)
            // UVR zeroes the first three frequency bins before the model.
            val frames = config.dimT
            for (c in 0 until 4) {
                for (f in 0 until 3) {
                    val base = (c * config.dimF + f) * frames
                    for (t in 0 until frames) spec[base + t] = 0f
                }
            }
            val predicted = runner.run(spec)
            val wave = stft.inverse(predicted)
            val window = hannSymmetric(actual)
            for (j in 0 until actual) {
                val w = window[j]
                resultL[start + j] += wave[0][j] * w
                resultR[start + j] += wave[1][j] * w
                divider[start + j] += w
            }
            chunksDone++
            onProgress(chunksDone.toFloat() / chunksTotal)
            start += step
        }

        val outL = FloatArray(n)
        val outR = FloatArray(n)
        val compensate = config.compensate.toFloat()
        for (i in 0 until n) {
            val d = divider[trim + i]
            if (d != 0f) {
                outL[i] = resultL[trim + i] / d * compensate
                outR[i] = resultR[trim + i] / d * compensate
            }
        }
        return StereoPcm(config.sampleRate, outL, outR)
    }

    /** Both stems: the model's primary, and the mix minus the
     *  primary for the other — UVR's derivation. */
    fun separate(mix: StereoPcm, onProgress: (Float) -> Unit = {}): Pair<StereoPcm, StereoPcm> {
        val primary = demix(mix, onProgress)
        val secondaryL = FloatArray(mix.frames)
        val secondaryR = FloatArray(mix.frames)
        for (i in 0 until mix.frames) {
            secondaryL[i] = mix.left[i] - primary.left[i]
            secondaryR[i] = mix.right[i] - primary.right[i]
        }
        val secondary = StereoPcm(mix.sampleRate, secondaryL, secondaryR)
        return when (config.primaryStem) {
            MdxPrimaryStem.VOCALS -> primary to secondary
            MdxPrimaryStem.INSTRUMENTAL -> secondary to primary
        }
    }

    /** np.hanning: the symmetric Hann window (1.0 for length 1). */
    private fun hannSymmetric(length: Int): FloatArray {
        if (length == 1) return floatArrayOf(1f)
        return FloatArray(length) { i ->
            (0.5 - 0.5 * cos(2.0 * PI * i / (length - 1))).toFloat()
        }
    }
}

/**
 * The centred STFT pair from UVR's tfc_tdf_v3 STFT class, on
 * torch.stft semantics: periodic Hann window, reflect centre
 * padding, forward output cropped to dim_f bins; the inverse
 * zero-pads the frequency axis back to n_fft/2+1 bins and
 * overlap-adds with squared-window normalisation before the
 * centre trim. Packed layout is [4][dimF][frames] in
 * (L-re, L-im, R-re, R-im) channel order.
 */
internal class MdxStft(private val config: MdxConfig) {

    private val nFft = config.nFft
    private val hop = config.hop
    private val dimF = config.dimF
    private val window = FloatArray(nFft) { i ->
        (0.5 - 0.5 * cos(2.0 * PI * i / nFft)).toFloat()
    }

    /** [left]/[right] are one chunk of hop·(dimT−1) samples; the
     *  output holds exactly dimT frames. */
    fun forward(left: FloatArray, right: FloatArray): FloatArray {
        val samples = left.size
        val frames = samples / hop + 1
        val out = FloatArray(4 * dimF * frames)
        val paddedL = reflectPad(left)
        val paddedR = reflectPad(right)
        val segRe = FloatArray(nFft)
        val segIm = FloatArray(nFft)
        for (frame in 0 until frames) {
            val base = frame * hop
            for (ch in 0 until 2) {
                val padded = if (ch == 0) paddedL else paddedR
                for (i in 0 until nFft) {
                    segRe[i] = padded[base + i] * window[i]
                    segIm[i] = 0f
                }
                Fft.transform(segRe, segIm, nFft, inverse = false)
                val reChannel = ch * 2
                val imChannel = ch * 2 + 1
                for (f in 0 until dimF) {
                    out[(reChannel * dimF + f) * frames + frame] = segRe[f]
                    out[(imChannel * dimF + f) * frames + frame] = segIm[f]
                }
            }
        }
        return out
    }

    /** Inverse of [forward] for a full spectrogram; returns
     *  [2][(frames−1)·hop] channel waveforms. */
    fun inverse(spec: FloatArray): Array<FloatArray> {
        val frames = config.dimT
        val outLength = (frames - 1) * hop
        val totalLength = outLength + nFft
        val outL = FloatArray(totalLength)
        val outR = FloatArray(totalLength)
        val envelope = FloatArray(totalLength)
        val segRe = FloatArray(nFft)
        val segIm = FloatArray(nFft)
        val bins = nFft / 2 + 1
        for (frame in 0 until frames) {
            val base = frame * hop
            for (ch in 0 until 2) {
                val reChannel = ch * 2
                val imChannel = ch * 2 + 1
                for (i in 0 until nFft) {
                    segRe[i] = 0f
                    segIm[i] = 0f
                }
                for (f in 0 until dimF) {
                    segRe[f] = spec[(reChannel * dimF + f) * frames + frame]
                    segIm[f] = spec[(imChannel * dimF + f) * frames + frame]
                }
                // Conjugate symmetry for the bins above the Nyquist half.
                for (f in dimF until bins) {
                    segRe[f] = 0f
                    segIm[f] = 0f
                }
                for (k in 1 until nFft / 2) {
                    segRe[nFft - k] = segRe[k]
                    segIm[nFft - k] = -segIm[k]
                }
                Fft.transform(segRe, segIm, nFft, inverse = true)
                val out = if (ch == 0) outL else outR
                for (i in 0 until nFft) {
                    out[base + i] += segRe[i] * window[i]
                }
            }
            for (i in 0 until nFft) {
                envelope[base + i] += window[i] * window[i]
            }
        }
        val trim = nFft / 2
        val left = FloatArray(outLength)
        val right = FloatArray(outLength)
        for (i in 0 until outLength) {
            val env = envelope[trim + i]
            if (env > ENVELOPE_EPSILON) {
                left[i] = outL[trim + i] / env
                right[i] = outR[trim + i] / env
            }
        }
        return arrayOf(left, right)
    }

    /** Centre padding by reflection, torch.stft's center=True:
     *  index −k reads x[k], index n−1+k reads x[n−1−k]. */
    private fun reflectPad(x: FloatArray): FloatArray {
        val pad = nFft / 2
        val out = FloatArray(x.size + nFft)
        for (i in out.indices) {
            val source = i - pad
            out[i] = when {
                source < 0 -> x[-source]
                source >= x.size -> x[2 * x.size - 2 - source]
                else -> x[source]
            }
        }
        return out
    }

    private companion object {
        const val ENVELOPE_EPSILON = 1e-10f
    }
}

/**
 * Minimal WAV I/O for the separation path: reads PCM integer
 * (8/16/24/32-bit) and float (32/64-bit) WAV, mono or stereo (mono
 * is duplicated, extra channels dropped — UVR's prepare_mix does
 * the same), and writes 16-bit PCM stereo WAV stems.
 */
object WavAudio {

    fun read(file: File): StereoPcm? = runCatching {
        val bytes = file.readBytes()
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(readTag(buffer, 0) == "RIFF" && readTag(buffer, 8) == "WAVE")
        var formatTag = -1
        var channels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var dataStart = -1
        var dataLength = 0
        var offset = 12
        while (offset + 8 <= bytes.size) {
            val tag = readTag(buffer, offset)
            val size = buffer.getInt(offset + 4)
            val body = offset + 8
            when (tag) {
                "fmt " -> {
                    formatTag = buffer.getShort(body).toInt() and 0xFFFF
                    channels = buffer.getShort(body + 2).toInt() and 0xFFFF
                    sampleRate = buffer.getInt(body + 4)
                    bitsPerSample = buffer.getShort(body + 14).toInt() and 0xFFFF
                    if (formatTag == FORMAT_EXTENSIBLE && size >= 40) {
                        // The real format tag is the SubFormat GUID's first field.
                        formatTag = buffer.getShort(body + 24).toInt() and 0xFFFF
                    }
                }
                "data" -> {
                    dataStart = body
                    dataLength = minOf(size, bytes.size - body)
                }
            }
            offset = body + size + (size and 1)
        }
        require(dataStart >= 0 && channels >= 1 && sampleRate > 0)
        val bytesPerSample = when (formatTag) {
            FORMAT_FLOAT -> bitsPerSample / 8
            else -> bitsPerSample / 8
        }
        require(bytesPerSample in 1..8)
        val frameBytes = bytesPerSample * channels
        val frames = dataLength / frameBytes
        val left = FloatArray(frames)
        val right = FloatArray(frames)
        for (frame in 0 until frames) {
            val at = dataStart + frame * frameBytes
            left[frame] = readSample(buffer, at, formatTag, bitsPerSample)
            right[frame] = if (channels >= 2) {
                readSample(buffer, at + bytesPerSample, formatTag, bitsPerSample)
            } else {
                left[frame]
            }
        }
        StereoPcm(sampleRate, left, right)
    }.getOrNull()

    private fun readSample(buffer: ByteBuffer, at: Int, formatTag: Int, bits: Int): Float {
        return when {
            formatTag == FORMAT_FLOAT && bits == 32 -> buffer.getFloat(at)
            formatTag == FORMAT_FLOAT && bits == 64 -> buffer.getDouble(at).toFloat()
            bits == 8 -> ((buffer.get(at).toInt() and 0xFF) - 128) / 128f
            bits == 16 -> buffer.getShort(at) / 32768f
            bits == 24 -> {
                val v = (buffer.get(at).toInt() and 0xFF) or
                        ((buffer.get(at + 1).toInt() and 0xFF) shl 8) or
                        ((buffer.get(at + 2).toInt()) shl 16)
                v / 8388608f
            }
            bits == 32 -> buffer.getInt(at) / 2147483648f
            else -> 0f
        }
    }

    fun write(file: File, pcm: StereoPcm) {
        val frames = pcm.frames
        val dataBytes = frames * 4
        val buffer = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt(36 + dataBytes)
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16)
        buffer.putShort(1) // PCM
        buffer.putShort(2) // stereo
        buffer.putInt(pcm.sampleRate)
        buffer.putInt(pcm.sampleRate * 4)
        buffer.putShort(4)
        buffer.putShort(16)
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(dataBytes)
        for (i in 0 until frames) {
            buffer.putShort(toPcm16(pcm.left[i]))
            buffer.putShort(toPcm16(pcm.right[i]))
        }
        file.parentFile?.mkdirs()
        file.writeBytes(buffer.array())
    }

    private fun toPcm16(sample: Float): Short =
        (sample.coerceIn(-1f, 1f) * 32767f).toInt().toShort()

    private fun readTag(buffer: ByteBuffer, offset: Int): String {
        val bytes = ByteArray(4)
        for (i in 0 until 4) bytes[i] = buffer.get(offset + i)
        return bytes.toString(Charsets.US_ASCII)
    }

    private const val FORMAT_FLOAT = 3
    private const val FORMAT_EXTENSIBLE = 0xFFFE
}
