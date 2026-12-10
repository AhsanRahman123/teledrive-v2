package com.drdisagree.teledrive.desktop.media.player.audio

import java.io.File
import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test

class FftTest {

    private fun naiveDft(re: FloatArray, im: FloatArray, inverse: Boolean): Pair<DoubleArray, DoubleArray> {
        val n = re.size
        val sign = if (inverse) 1.0 else -1.0
        val outRe = DoubleArray(n)
        val outIm = DoubleArray(n)
        for (k in 0 until n) {
            var sumRe = 0.0
            var sumIm = 0.0
            for (t in 0 until n) {
                val angle = sign * 2.0 * PI * t * k / n
                val c = cos(angle)
                val s = sin(angle)
                sumRe += re[t] * c - im[t] * s
                sumIm += re[t] * s + im[t] * c
            }
            outRe[k] = sumRe
            outIm[k] = sumIm
        }
        return outRe to outIm
    }

    @Test
    fun `matches naive dft on mixed radix sizes`() {
        for (n in listOf(6, 12, 30, 60, 64, 512)) {
            val random = Random(42 + n)
            val re = FloatArray(n) { random.nextFloat() * 2 - 1 }
            val im = FloatArray(n) { random.nextFloat() * 2 - 1 }
            val (expRe, expIm) = naiveDft(re.copyOf(), im.copyOf(), inverse = false)
            Fft.transform(re, im, n, inverse = false)
            for (k in 0 until n) {
                assertEquals("n=$n bin $k re", expRe[k], re[k].toDouble(), 1e-3)
                assertEquals("n=$n bin $k im", expIm[k], im[k].toDouble(), 1e-3)
            }
        }
    }

    @Test
    fun `round trips the model fft sizes`() {
        // The published model sizes: 5120, 6144, 7680 — none a power of two.
        for (n in listOf(5120, 6144, 7680)) {
            val random = Random(7 + n)
            val re = FloatArray(n) { random.nextFloat() * 2 - 1 }
            val im = FloatArray(n) { random.nextFloat() * 2 - 1 }
            val origRe = re.copyOf()
            val origIm = im.copyOf()
            Fft.transform(re, im, n, inverse = false)
            Fft.transform(re, im, n, inverse = true)
            var maxErr = 0.0
            for (k in 0 until n) {
                maxErr = maxOf(maxErr, kotlin.math.abs(re[k] - origRe[k]).toDouble())
                maxErr = maxOf(maxErr, kotlin.math.abs(im[k] - origIm[k]).toDouble())
            }
            assertTrue("n=$n round trip max err $maxErr", maxErr < 5e-4)
        }
    }
}

class MdxStftTest {

    private fun config(dimF: Int) = MdxConfig(
        nFft = 512, dimF = dimF, dimT = 8, hop = 128,
        compensate = 1.0, primaryStem = MdxPrimaryStem.VOCALS
    )

    @Test
    fun `stft inverse reconstructs the chunk when no bins are cropped`() {
        val stft = MdxStft(config(dimF = 257))
        val chunk = 128 * 7
        val random = Random(11)
        val left = FloatArray(chunk) { random.nextFloat() * 2 - 1 }
        val right = FloatArray(chunk) { random.nextFloat() * 2 - 1 }
        val spec = stft.forward(left, right)
        assertEquals(4 * 257 * 8, spec.size)
        val back = stft.inverse(spec)
        var maxErr = 0f
        for (i in 0 until chunk) {
            maxErr = maxOf(maxErr, kotlin.math.abs(back[0][i] - left[i]))
            maxErr = maxOf(maxErr, kotlin.math.abs(back[1][i] - right[i]))
        }
        assertTrue("max err $maxErr", maxErr < 2e-3f)
    }

    @Test
    fun `channels pack as left real imag then right real imag`() {
        val stft = MdxStft(config(dimF = 257))
        val chunk = 128 * 7
        val left = FloatArray(chunk) { if (it == chunk / 2) 1f else 0f }
        val right = FloatArray(chunk)
        val spec = stft.forward(left, right)
        val frames = 8
        var rightEnergy = 0f
        var leftEnergy = 0f
        for (f in 0 until 257) {
            for (t in 0 until frames) {
                leftEnergy += kotlin.math.abs(spec[(0 * 257 + f) * frames + t])
                rightEnergy += kotlin.math.abs(spec[(2 * 257 + f) * frames + t])
                rightEnergy += kotlin.math.abs(spec[(3 * 257 + f) * frames + t])
            }
        }
        assertTrue(leftEnergy > 0f)
        assertEquals(0f, rightEnergy, 0f)
    }
}

class MdxSeparatorTest {

    private fun config(primary: MdxPrimaryStem, compensate: Double = 1.0) = MdxConfig(
        nFft = 256, dimF = 100, dimT = 8, hop = 64,
        compensate = compensate, primaryStem = primary
    )

    private fun sineMix(frames: Int): StereoPcm {
        val left = FloatArray(frames) { 0.4f * sin(2.0 * PI * 1000.0 * it / 44100.0).toFloat() }
        val right = FloatArray(frames) { 0.3f * sin(2.0 * PI * 1000.0 * it / 44100.0).toFloat() }
        return StereoPcm(44100, left, right)
    }

    private fun rms(x: FloatArray): Double =
        sqrt(x.sumOf { (it * it).toDouble() } / x.size)

    @Test
    fun `identity model returns the mix scaled by compensate and stems sum to the mix`() {
        val separator = MdxSeparator(config(MdxPrimaryStem.VOCALS, compensate = 1.05)) { it.copyOf() }
        val mix = sineMix(44100)
        val (vocals, instrumental) = separator.separate(mix)
        assertEquals(mix.frames, vocals.frames)
        assertEquals(mix.frames, instrumental.frames)
        // Identity model: the primary (vocals) is the mix x compensate.
        val expected = rms(mix.left) * 1.05
        assertEquals(expected, rms(vocals.left), expected * 0.05)
        // And the pair always sums back to the mix exactly.
        var maxErr = 0f
        for (i in 0 until mix.frames) {
            maxErr = maxOf(maxErr, kotlin.math.abs(vocals.left[i] + instrumental.left[i] - mix.left[i]))
        }
        assertEquals(0f, maxErr, 1e-6f)
    }

    @Test
    fun `instrumental primary swaps which stem the model output lands in`() {
        val separator = MdxSeparator(config(MdxPrimaryStem.INSTRUMENTAL)) { it.copyOf() }
        val mix = sineMix(20000)
        val (vocals, instrumental) = separator.separate(mix)
        assertEquals(rms(mix.left), rms(instrumental.left), rms(mix.left) * 0.05)
        assertTrue(rms(vocals.left) < rms(mix.left) * 0.05)
    }

    @Test
    fun `silent model leaves the whole mix in the secondary stem`() {
        val separator = MdxSeparator(config(MdxPrimaryStem.VOCALS)) { FloatArray(it.size) }
        val mix = sineMix(20000)
        val (vocals, instrumental) = separator.separate(mix)
        assertEquals(0.0, rms(vocals.left), 1e-9)
        assertEquals(rms(mix.left), rms(instrumental.left), 1e-6)
    }
}

class WavAudioTest {

    @Test
    fun `written stems read back`() {
        val dir = Files.createTempDirectory("wav-test").toFile()
        val file = File(dir, "stem.wav")
        val frames = 5000
        val pcm = StereoPcm(
            44100,
            FloatArray(frames) { sin(it * 0.1).toFloat() * 0.5f },
            FloatArray(frames) { cos(it * 0.05).toFloat() * 0.25f }
        )
        WavAudio.write(file, pcm)
        val back = WavAudio.read(file)
        assertNotNull(back)
        assertEquals(44100, back!!.sampleRate)
        assertEquals(frames, back.frames)
        // 16-bit quantisation is the only loss (write truncates toward
        // zero on the 32767 scale, read divides by 32768).
        assertEquals(pcm.left[100].toDouble(), back.left[100].toDouble(), 2.0 / 32768)
        assertEquals(pcm.right[200].toDouble(), back.right[200].toDouble(), 2.0 / 32768)
    }
}

/**
 * The real-runtime tests are gated on TELEDRIVE_ONNX_TEST=1 (set by
 * the Windows and macOS CI jobs): loading the ONNX Runtime native
 * library segfaults the shared Linux CI test JVM (SIGSEGV in
 * libstdc++, reproduced twice on the ubuntu-latest runner), while
 * the same tests pass on Windows, macOS, and local Linux runs. The
 * gate keeps the runtime covered where the test JVM survives it;
 * the full real-model separation proof is VocalSeparationProofTest.
 */
class OnnxMdxModelTest {

    private fun assumeRuntimeEnabled() {
        Assume.assumeTrue(
            "ONNX Runtime tests need TELEDRIVE_ONNX_TEST=1",
            System.getenv("TELEDRIVE_ONNX_TEST") == "1"
        )
    }

    private fun tinyModelFile(): File {
        val url = javaClass.getResource("/mdx/tiny_gain.onnx") ?: error("tiny model resource missing")
        return File(url.toURI())
    }

    @Test
    fun `tiny onnx model runs through the real runtime`() {
        assumeRuntimeEnabled()
        val config = MdxConfig(
            nFft = 16, dimF = 8, dimT = 4, hop = 4,
            compensate = 1.0, primaryStem = MdxPrimaryStem.VOCALS
        )
        val model = OnnxMdxModel.create(tinyModelFile(), config)
        assertNotNull("ONNX Runtime should start in the test environment", model)
        model!!.use { runner ->
            val input = FloatArray(4 * 8 * 4) { 2f }
            val out = runner.run(input)
            assertEquals(input.size, out.size)
            assertTrue(out.all { it == 1f })
        }
    }

    @Test
    fun `model whose signature mismatches the config is refused`() {
        assumeRuntimeEnabled()
        val wrong = MdxConfig(
            nFft = 7680, dimF = 3072, dimT = 256, hop = 1024,
            compensate = 1.0, primaryStem = MdxPrimaryStem.VOCALS
        )
        assertNull(OnnxMdxModel.create(tinyModelFile(), wrong))
    }
}
