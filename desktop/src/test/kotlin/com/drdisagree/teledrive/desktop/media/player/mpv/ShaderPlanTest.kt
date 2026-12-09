package com.drdisagree.teledrive.desktop.media.player.mpv

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ShaderPlanTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun `none preset resolves to an empty plan`() {
        val plan = buildShaderPlan(ShaderPreset.NONE, emptyList(), listOf(temp.root))
        assertTrue(plan.isEmpty)
        assertTrue(plan.missing.isEmpty())
    }

    @Test
    fun `installed preset files resolve in order, missing ones are named`() {
        File(temp.root, "Anime4K_Restore_CNN_M.glsl").writeText("// shader")
        val plan = buildShaderPlan(ShaderPreset.RESTORE_UPSCALE_M, emptyList(), listOf(temp.root))
        assertEquals(listOf("Anime4K_Restore_CNN_M.glsl"), plan.files.map { it.name })
        assertEquals(listOf("Anime4K_Upscale_CNN_x2_M.glsl"), plan.missing)
        assertTrue(plan.files.single().path.endsWith("Anime4K_Restore_CNN_M.glsl"))
    }

    @Test
    fun `custom shaders in the folder are listed sorted, non-glsl ignored`() {
        File(temp.root, "zeta.glsl").writeText("x")
        File(temp.root, "alpha.glsl").writeText("x")
        File(temp.root, "notes.txt").writeText("x")
        assertEquals(listOf("alpha.glsl", "zeta.glsl"), listCustomShaders(temp.root))
    }

    @Test
    fun `heavy gate stays closed until performance is measured`() {
        val gate = HeavyShaderGate(minFrames = 300L, maxDropRatio = 0.02)
        // Hardware decode on, but nothing measured yet.
        assertFalse(gate.evaluate(hwdecEngaged = true, framesPresented = 0, framesDropped = 0))
        assertFalse(gate.evaluate(hwdecEngaged = true, framesPresented = 100, framesDropped = 0))
    }

    @Test
    fun `heavy gate opens on measured clean playback with hwdec`() {
        val gate = HeavyShaderGate(minFrames = 300L, maxDropRatio = 0.02)
        assertTrue(gate.evaluate(hwdecEngaged = true, framesPresented = 1_000, framesDropped = 5))
    }

    @Test
    fun `heavy gate closed without hwdec or with heavy drops`() {
        val gate = HeavyShaderGate(minFrames = 300L, maxDropRatio = 0.02)
        assertFalse(gate.evaluate(hwdecEngaged = false, framesPresented = 1_000, framesDropped = 0))
        assertFalse(gate.evaluate(hwdecEngaged = true, framesPresented = 900, framesDropped = 100))
    }
}
