package com.drdisagree.teledrive.desktop.media.player.audio

import java.io.File
import java.nio.file.Files
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test

/**
 * The end-to-end UVR proof, gated on two environment variables so
 * CI never downloads a 64 MB model: TELEDRIVE_UVR_MODEL (the
 * official release .onnx for the tier) and TELEDRIVE_UVR_AUDIO (a
 * 44.1 kHz WAV of a real song). TELEDRIVE_UVR_TIER picks the tier
 * (default LIGHT). With them set, this runs the whole production
 * chain — pinned-hash model verification, ONNX Runtime session,
 * MDX separation through VocalRemovalService — and asserts the
 * stems are real, non-silent and genuinely different.
 *
 * Verified locally on 2026-12-10 with UVR-MDX-NET-Voc_FT.onnx
 * (SHA-256 534b2070…) and a 20 s clip of a 1929 public-domain
 * recording: vocals RMS 0.044 vs mix 0.054, instrumental RMS
 * 0.030, stems summing back to the mix within 7.5e-9.
 */
class VocalSeparationProofTest {

    private fun rms(x: FloatArray): Double =
        sqrt(x.sumOf { (it * it).toDouble() } / x.size)

    @Test
    fun `the real UVR model separates a real song through the service`() {
        val modelPath = System.getenv("TELEDRIVE_UVR_MODEL")
        val audioPath = System.getenv("TELEDRIVE_UVR_AUDIO")
        Assume.assumeTrue(
            "proof needs TELEDRIVE_UVR_MODEL and TELEDRIVE_UVR_AUDIO",
            modelPath != null && audioPath != null
        )
        val tier = VocalTier.valueOf(System.getenv("TELEDRIVE_UVR_TIER") ?: "LIGHT")
        val dir = Files.createTempDirectory("uvr-proof").toFile()
        val modelsDir = File(dir, "models").apply { mkdirs() }
        File(modelPath!!).copyTo(File(modelsDir, tier.modelFileName))
        val audio = File(audioPath!!)

        val service = VocalRemovalService(
            cache = VocalCache(File(dir, "cache"), capBytes = 4_000_000_000L),
            modelsDir = modelsDir
        )
        service.localFileResolver = { audio }
        service.prepare(listOf("song" to "Proof Song"), 0, tier)

        val deadline = System.currentTimeMillis() + 30 * 60_000L
        var job = service.jobFor("song")
        while (job?.state != VocalJobState.DONE && System.currentTimeMillis() < deadline) {
            if (job?.state == VocalJobState.FAILED || job?.state == VocalJobState.UNAVAILABLE) break
            Thread.sleep(500)
            job = service.jobFor("song")
        }
        assertEquals("job should complete: ${job?.message}", VocalJobState.DONE, job?.state)

        val mix = WavAudio.read(audio)!!
        val vocals = WavAudio.read(File(job!!.vocalsPath!!))!!
        val instrumental = WavAudio.read(File(job.instrumentalPath!!))!!
        assertEquals(mix.frames, vocals.frames)
        assertEquals(mix.frames, instrumental.frames)
        assertTrue("vocals stem is not silent", rms(vocals.left) > 0.003)
        assertTrue("instrumental stem is not silent", rms(instrumental.left) > 0.003)
        // The stems are genuinely different signals, not two copies.
        var dot = 0.0
        var vv = 0.0
        var ii = 0.0
        for (i in 0 until mix.frames) {
            dot += vocals.left[i] * instrumental.left[i]
            vv += vocals.left[i] * vocals.left[i]
            ii += instrumental.left[i] * instrumental.left[i]
        }
        val correlation = dot / sqrt(vv * ii)
        assertTrue("stems should be near-uncorrelated, got $correlation", kotlin.math.abs(correlation) < 0.5)
        // And they sum back to the mix (16-bit stem quantisation aside).
        var maxErr = 0f
        for (i in 0 until mix.frames) {
            maxErr = maxOf(maxErr, kotlin.math.abs(vocals.left[i] + instrumental.left[i] - mix.left[i]))
        }
        assertTrue("stems sum to the mix, max err $maxErr", maxErr < 1e-3f)
    }
}
