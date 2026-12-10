package com.drdisagree.teledrive.desktop.media.player.audio

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import com.drdisagree.teledrive.core.common.SafeLog
import java.io.Closeable
import java.io.File
import java.nio.FloatBuffer

/**
 * An MDX-Net ONNX model running on ONNX Runtime (spec §7.2). On
 * Windows the session is created with the DirectML execution
 * provider first — the artifact's Windows build carries it, and
 * Pranto's Vega 11 is a DirectML GPU; if DirectML cannot start on
 * the machine, the session falls back to the CPU provider, which
 * is the guaranteed floor every tier can run on. [providerName]
 * reports which one actually engaged, so nothing pretends.
 *
 * Sessions are validated against the model's published
 * configuration before use: if the graph's input is not
 * [batch, 4, dimF, dimT] for the tier's [MdxConfig], creation
 * fails and the caller reports the model unusable rather than
 * feeding it the wrong spectrogram.
 */
class OnnxMdxModel private constructor(
    private val env: OrtEnvironment,
    private val session: OrtSession,
    private val config: MdxConfig,
    val providerName: String
) : MdxModelRunner, Closeable {

    private val inputName: String = session.inputNames.first()

    override fun run(input: FloatArray): FloatArray {
        val shape = longArrayOf(1, 4, config.dimF.toLong(), config.dimT.toLong())
        OnnxTensor.createTensor(env, FloatBuffer.wrap(input), shape).use { tensor ->
            session.run(mapOf(inputName to tensor)).use { result ->
                val output = result[0] as OnnxTensor
                val buffer = output.floatBuffer
                val out = FloatArray(buffer.remaining())
                buffer.get(out)
                return out
            }
        }
    }

    override fun close() {
        runCatching { session.close() }
    }

    companion object {

        private const val TAG = "OnnxMdxModel"

        /**
         * Creates a session for [modelFile], or null when the
         * runtime cannot start, the file is not a readable model,
         * or its signature does not match [config].
         */
        fun create(modelFile: File, config: MdxConfig): OnnxMdxModel? = runCatching {
            val env = OrtEnvironment.getEnvironment()
            val isWindows = System.getProperty("os.name").orEmpty().lowercase().contains("win")
            var provider = "CPU"
            val session = if (isWindows) {
                try {
                    val directMl = OrtSession.SessionOptions().apply { addDirectML(0) }
                    env.createSession(modelFile.absolutePath, directMl).also {
                        provider = "DirectML"
                    }
                } catch (e: OrtException) {
                    SafeLog.w(TAG, "DirectML unavailable, falling back to CPU", e)
                    env.createSession(modelFile.absolutePath, OrtSession.SessionOptions())
                }
            } else {
                env.createSession(modelFile.absolutePath, OrtSession.SessionOptions())
            }
            val model = OnnxMdxModel(env, session, config, provider)
            if (!model.matchesConfig()) {
                model.close()
                return null
            }
            model
        }.onFailure {
            SafeLog.w(TAG, "could not create ONNX session for ${modelFile.name}", it)
        }.getOrNull()

        private fun OnnxMdxModel.matchesConfig(): Boolean {
            val info = session.inputInfo.values.firstOrNull() ?: return false
            val tensor = info.info as? ai.onnxruntime.TensorInfo ?: return false
            val shape = tensor.shape
            if (shape.size != 4) return false
            // shape[0] is the batch (-1 when dynamic); the rest are fixed.
            return shape[1] == 4L &&
                    shape[2] == config.dimF.toLong() &&
                    shape[3] == config.dimT.toLong()
        }
    }
}
