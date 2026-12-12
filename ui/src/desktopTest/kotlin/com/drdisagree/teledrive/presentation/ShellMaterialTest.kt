package com.drdisagree.teledrive.presentation

import com.drdisagree.teledrive.domain.model.WindowMaterial
import com.drdisagree.teledrive.presentation.components.AutoscrollDirection
import com.drdisagree.teledrive.presentation.components.autoscrollDirection
import com.drdisagree.teledrive.presentation.components.autoscrollVelocityPxPerSec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellMaterialTest {

    @Test
    fun `none is fully opaque, mica and acrylic let the backdrop through`() {
        val none = shellMaterialAlphas(WindowMaterial.NONE)
        assertEquals(1f, none.root, 0f)
        assertEquals(1f, none.content, 0f)

        val mica = shellMaterialAlphas(WindowMaterial.MICA)
        val acrylic = shellMaterialAlphas(WindowMaterial.ACRYLIC)
        // Every layer translucent, acrylic more than mica, content
        // the most solid so text stays readable.
        for (alphas in listOf(mica, acrylic)) {
            assertTrue(alphas.root < 1f)
            assertTrue(alphas.sidebar < alphas.content)
            assertTrue(alphas.chrome < alphas.content)
            assertTrue(alphas.content > 0.7f)
        }
        assertTrue(acrylic.root < mica.root)
        assertTrue(acrylic.content < mica.content)
    }

    @Test
    fun `autoscroll puck direction follows the pointer`() {
        assertEquals(AutoscrollDirection.NONE, autoscrollDirection(0f))
        assertEquals(AutoscrollDirection.NONE, autoscrollDirection(10f))
        assertEquals(AutoscrollDirection.DOWN, autoscrollDirection(80f))
        assertEquals(AutoscrollDirection.UP, autoscrollDirection(-80f))
        assertEquals(0f, autoscrollVelocityPxPerSec(5f), 0f)
        assertTrue(autoscrollVelocityPxPerSec(200f) > 0f)
        assertTrue(autoscrollVelocityPxPerSec(-200f) < 0f)
    }
}
