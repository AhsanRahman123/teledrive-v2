package com.drdisagree.teledrive.presentation.components

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowSelectAllRegistryTest {

    @After
    fun tearDown() = WindowSelectAllRegistry.clearAll()

    @Test
    fun `the most recently registered surface owns the key`() {
        val calls = mutableListOf<String>()
        WindowSelectAllRegistry.register(false, { false }) { calls += "files"; true }
        WindowSelectAllRegistry.register(false, { false }) { calls += "gallery"; true }

        assertTrue(WindowSelectAllRegistry.dispatchSelectAll(targetIsDialog = false))
        assertEquals(listOf("gallery"), calls)
    }

    @Test
    fun `activating a surface hands it the key - split view panes`() {
        val calls = mutableListOf<String>()
        val main = WindowSelectAllRegistry.register(false, { false }) {
            calls += "main"; true
        }
        WindowSelectAllRegistry.register(false, { false }) { calls += "pane"; true }

        main.activate()

        assertTrue(WindowSelectAllRegistry.dispatchSelectAll(targetIsDialog = false))
        assertEquals(listOf("main"), calls)
    }

    @Test
    fun `a dialog target and a focused text field keep the key`() {
        var calls = 0
        WindowSelectAllRegistry.register(false, { false }) { calls++; true }
        assertFalse(WindowSelectAllRegistry.dispatchSelectAll(targetIsDialog = true))
        assertEquals(0, calls)

        WindowSelectAllRegistry.clearAll()
        WindowSelectAllRegistry.register(false, { true }) { calls++; true }
        assertFalse(WindowSelectAllRegistry.dispatchSelectAll(targetIsDialog = false))
        assertEquals(0, calls)
    }

    @Test
    fun `unregistering restores the surface below`() {
        val calls = mutableListOf<String>()
        WindowSelectAllRegistry.register(false, { false }) { calls += "below"; true }
        val top = WindowSelectAllRegistry.register(false, { false }) {
            calls += "top"; true
        }
        top.unregister()

        assertTrue(WindowSelectAllRegistry.dispatchSelectAll(targetIsDialog = false))
        assertEquals(listOf("below"), calls)
    }

    @Test
    fun `modal picker owns ctrl-a and search focus keeps text`() {
        // Live F6: picker search Ctrl+A selected Files behind.
        val calls = mutableListOf<String>()
        WindowSelectAllRegistry.register(false, { false }) {
            calls += "files"; true
        }
        var searchFocused = true
        WindowSelectAllRegistry.register(
            modal = true,
            isTextInputFocused = { searchFocused }
        ) { calls += "picker"; true }
        // In search: nobody toggles, field keeps select-text.
        assertFalse(
            WindowSelectAllRegistry.dispatchSelectAll(
                targetIsDialog = true
            )
        )
        assertEquals(emptyList<String>(), calls)
        // List focused: picker toggles, never Files.
        searchFocused = false
        assertTrue(
            WindowSelectAllRegistry.dispatchSelectAll(
                targetIsDialog = true
            )
        )
        assertEquals(listOf("picker"), calls)
    }

}
