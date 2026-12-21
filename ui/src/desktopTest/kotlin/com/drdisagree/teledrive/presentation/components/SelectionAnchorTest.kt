package com.drdisagree.teledrive.presentation.components

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Guardian 2.1.10 F5: the upload picker's Shift anchor
 * survived folder/search changes, so a Shift+click ranged
 * from a stale index into the new list and silently selected
 * the wrong upload set. reset() must forget the anchor: the
 * next Shift+click toggles only itself.
 */
class SelectionAnchorTest {

    @Test
    fun `shift click ranges from the ctrl clicked anchor`() {
        val anchor = SelectionAnchor()
        val toggled = mutableListOf<Int>()
        var range: IntRange? = null
        anchor.toggle(20) { toggled += it }
        anchor.range(2, { toggled += it }) { range = it }
        assertEquals(listOf(20), toggled)
        assertEquals(2..20, range)
    }

    @Test
    fun `reset forgets the anchor so shift click only toggles`() {
        val anchor = SelectionAnchor()
        val toggled = mutableListOf<Int>()
        var range: IntRange? = null
        // Ctrl+click item 20 in folder A, navigate to folder B
        // (picker resets), Shift+click item 2: only item 2
        // toggles, items 2..20 of B are not selected.
        anchor.toggle(20) { toggled += it }
        anchor.reset()
        anchor.range(2, { toggled += it }) { range = it }
        assertEquals(listOf(20, 2), toggled)
        assertEquals(null, range)
    }
}
