package com.drdisagree.teledrive.desktop.media.player.mpv

import java.io.File

/**
 * Shader selection for the libmpv player (spec Part 6.1 Custom Filters,
 * restored scope): built-in Anime4K presets, an FSR upscale entry, and
 * custom .glsl files from the user's shaders folder.
 *
 * A plan is the full ordered shader list for one selection. Applying a plan
 * is a single engine transaction (clear + appends issued back-to-back on
 * the engine thread), never a drip of partial states.
 *
 * Heavy presets (the VL restore and the x2 upscales) are capability-gated
 * by MEASURED playback performance — see [HeavyShaderGate] — not by
 * hardware guesses: the gate reads the actual frame-drop ratio the running
 * player reports, per Gate G12.
 */
internal enum class ShaderPreset(
    val label: String,
    val heavy: Boolean,
    val shaderFiles: List<String>
) {
    NONE("None (Default)", heavy = false, shaderFiles = emptyList()),
    RESTORE_M(
        "Anime4K Restore CNN M",
        heavy = false,
        shaderFiles = listOf("Anime4K_Restore_CNN_M.glsl")
    ),
    RESTORE_VL(
        "Anime4K Restore CNN VL",
        heavy = true,
        shaderFiles = listOf("Anime4K_Restore_CNN_VL.glsl")
    ),
    UPSCALE_M(
        "Anime4K Upscale CNN x2 M",
        heavy = false,
        shaderFiles = listOf("Anime4K_Upscale_CNN_x2_M.glsl")
    ),
    UPSCALE_VL(
        "Anime4K Upscale CNN x2 VL",
        heavy = true,
        shaderFiles = listOf("Anime4K_Upscale_CNN_x2_VL.glsl")
    ),
    RESTORE_UPSCALE_M(
        "Anime4K Restore + Upscale M",
        heavy = false,
        shaderFiles = listOf(
            "Anime4K_Restore_CNN_M.glsl",
            "Anime4K_Upscale_CNN_x2_M.glsl"
        )
    ),
    FSR(
        "FSR Upscale",
        heavy = true,
        shaderFiles = listOf("FSR.glsl")
    )
}

/** One resolved shader file: absolute path, ready for the engine. */
internal data class ShaderFile(val name: String, val path: String)

/**
 * Resolves a selection (preset + chosen custom files) into the ordered
 * absolute-path list to apply. Files that do not exist on disk are reported
 * in [missing] instead of being handed to the engine, so a preset whose
 * shaders were never installed fails honestly in the UI.
 */
internal data class ShaderPlan(
    val files: List<ShaderFile>,
    val missing: List<String>
) {
    val isEmpty: Boolean get() = files.isEmpty()
}

internal fun buildShaderPlan(
    preset: ShaderPreset,
    customFiles: List<String>,
    shadersDirs: List<File>
): ShaderPlan {
    val wanted = preset.shaderFiles + customFiles
    val files = mutableListOf<ShaderFile>()
    val missing = mutableListOf<String>()
    for (name in wanted) {
        val found = shadersDirs.map { File(it, name) }.firstOrNull { it.isFile }
        if (found != null) {
            files += ShaderFile(name = name, path = found.absolutePath)
        } else {
            missing += name
        }
    }
    return ShaderPlan(files = files, missing = missing)
}

/** Custom .glsl files present in the shaders folder, sorted by name. */
internal fun listCustomShaders(shadersDir: File): List<String> =
    shadersDir.listFiles { file -> file.isFile && file.extension.equals("glsl", ignoreCase = true) }
        ?.map { it.name }
        ?.sorted()
        ?: emptyList()

/**
 * The heavy-shader capability gate. Fed with measured playback samples
 * (frames presented vs frames dropped, from the running engine), it opens
 * only when hardware decode is actually engaged AND the measured drop
 * ratio over a meaningful sample stays under the threshold. Until enough
 * frames have been measured the gate stays closed — heavy modes are
 * earned by proof, per the spec's capability-gating rule.
 */
internal class HeavyShaderGate(
    private val minFrames: Long = DEFAULT_MIN_FRAMES,
    private val maxDropRatio: Double = DEFAULT_MAX_DROP_RATIO
) {

    fun evaluate(hwdecEngaged: Boolean, framesPresented: Long, framesDropped: Long): Boolean {
        if (!hwdecEngaged) return false
        val total = framesPresented + framesDropped
        if (total < minFrames) return false
        if (total <= 0) return false
        return framesDropped.toDouble() / total.toDouble() <= maxDropRatio
    }

    companion object {
        const val DEFAULT_MIN_FRAMES = 300L
        const val DEFAULT_MAX_DROP_RATIO = 0.02
    }
}
