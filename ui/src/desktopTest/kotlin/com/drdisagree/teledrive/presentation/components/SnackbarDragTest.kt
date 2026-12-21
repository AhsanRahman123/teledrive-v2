package com.drdisagree.teledrive.presentation.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure dismiss-threshold rows for snackbar drag (2.1.10):
 * drag left or right past the threshold dismisses, a short
 * drag snaps back.
 */
class SnackbarDragTest {

    private val threshold = 72f

    @Test
    fun `drag right past threshold dismisses`() {
        assertTrue(snackbarDragDismisses(72f, threshold))
        assertTrue(snackbarDragDismisses(200f, threshold))
    }

    @Test
    fun `drag left past threshold dismisses`() {
        assertTrue(snackbarDragDismisses(-72f, threshold))
        assertTrue(snackbarDragDismisses(-200f, threshold))
    }

    @Test
    fun `small drag snaps back`() {
        assertFalse(snackbarDragDismisses(0f, threshold))
        assertFalse(snackbarDragDismisses(40f, threshold))
        assertFalse(snackbarDragDismisses(-71f, threshold))
    }

    @Test
    fun `degenerate threshold never dismisses`() {
        assertFalse(snackbarDragDismisses(500f, 0f))
        assertFalse(snackbarDragDismisses(500f, -1f))
    }
}
