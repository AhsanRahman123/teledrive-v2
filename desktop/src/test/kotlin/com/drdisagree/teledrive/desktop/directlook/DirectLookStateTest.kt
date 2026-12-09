package com.drdisagree.teledrive.desktop.directlook

import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec Part 4 rules, at the state level: folder-scoped ←/→ navigation
 * that clamps inside the folder, a zoom factor that persists across
 * items and stays inside its bounds, and the key discipline — overlay
 * commands are decided here, everything else (typing, player keys) is
 * NONE and therefore never consumed by the overlay.
 */
class DirectLookStateTest {

    private fun file(id: String) = DriveFile(
        id = id,
        folderId = "folder-1",
        name = "$id.txt",
        sizeBytes = 100,
        mimeType = "text/plain",
        category = FileCategory.DOCUMENT,
        localPath = null,
        contentHash = null,
        chatId = 1L,
        messageId = 1L,
        remoteFileId = "remote-$id",
        remoteUniqueId = null,
        backupState = BackupState.BACKED_UP,
        isHidden = false,
        isArchived = false,
        isFavorite = false,
        isEncrypted = false,
        width = null,
        height = null,
        durationMs = null,
        trashedAt = null,
        createdAt = 0,
        modifiedAt = 0,
        addedAt = 0
    )

    private fun state(count: Int, initial: Int = 0) =
        DirectLookState((1..count).map { file("f$it") }, initial)

    @Test
    fun `navigation walks the folder and clamps at both ends`() {
        val state = state(3)
        assertEquals("f1", state.current?.id)
        assertTrue(state.next())
        assertEquals("f2", state.current?.id)
        assertTrue(state.next())
        assertEquals("f3", state.current?.id)
        assertFalse(state.next())
        assertEquals("f3", state.current?.id)
        assertTrue(state.previous())
        assertTrue(state.previous())
        assertFalse(state.previous())
        assertEquals("f1", state.current?.id)
    }

    @Test
    fun `initial index is coerced into the folder`() {
        assertEquals("f3", state(3, initial = 99).current?.id)
        assertEquals("f1", state(3, initial = -5).current?.id)
        assertNull(state(0).current)
    }

    @Test
    fun `zoom persists across items and stays inside its bounds`() {
        val state = state(3)
        state.zoomIn()
        state.zoomIn()
        val zoomed = state.zoomFactor
        assertTrue(zoomed > 1f)
        state.next()
        assertEquals(zoomed, state.zoomFactor, 0.001f)
        repeat(50) { state.zoomIn() }
        assertEquals(DirectLookState.MAX_ZOOM, state.zoomFactor, 0.001f)
        repeat(100) { state.zoomOut() }
        assertEquals(DirectLookState.MIN_ZOOM, state.zoomFactor, 0.001f)
        state.zoomReset()
        assertEquals(1f, state.zoomFactor, 0.001f)
    }

    @Test
    fun `wheel zoom steps scale multiplicatively`() {
        val state = state(1)
        state.zoomBySteps(2f)
        assertEquals(
            DirectLookState.ZOOM_STEP * DirectLookState.ZOOM_STEP,
            state.zoomFactor,
            0.001f
        )
        state.zoomBySteps(-1f)
        assertEquals(DirectLookState.ZOOM_STEP, state.zoomFactor, 0.001f)
    }

    @Test
    fun `overlay commands are decided`() {
        assertEquals(
            DirectLookAction.CLOSE,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.ESCAPE))
        )
        assertEquals(
            DirectLookAction.CLOSE,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.SPACE))
        )
        assertEquals(
            DirectLookAction.PREVIOUS,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.LEFT))
        )
        assertEquals(
            DirectLookAction.NEXT,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.RIGHT))
        )
        assertEquals(
            DirectLookAction.OPEN_FULL,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.ENTER))
        )
        assertEquals(
            DirectLookAction.ZOOM_IN,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.EQUALS, ctrl = true))
        )
        assertEquals(
            DirectLookAction.ZOOM_IN,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.EQUALS, ctrl = true, shift = true))
        )
        assertEquals(
            DirectLookAction.ZOOM_OUT,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.MINUS, ctrl = true))
        )
        assertEquals(
            DirectLookAction.ZOOM_RESET,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.ZERO, ctrl = true))
        )
    }

    @Test
    fun `typing and player keys are never overlay commands`() {
        // Plain letters (typing, and the player's K / F / M keys) pass through.
        assertEquals(
            DirectLookAction.NONE,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.OTHER))
        )
        // Ctrl+letter chords belong to the shell/commands, not the overlay.
        assertEquals(
            DirectLookAction.NONE,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.OTHER, ctrl = true))
        )
        // Modified arrows are not folder navigation.
        assertEquals(
            DirectLookAction.NONE,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.LEFT, ctrl = true))
        )
        assertEquals(
            DirectLookAction.NONE,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.RIGHT, shift = true))
        )
        // Alt+Esc and friends are the window's business.
        assertEquals(
            DirectLookAction.NONE,
            DirectLookKeys.decide(DirectLookKeyEvent(DirectLookKey.ESCAPE, alt = true))
        )
    }

    @Test
    fun `apply consumes navigation and zoom, not close or open`() {
        val state = state(2)
        assertTrue(state.apply(DirectLookAction.NEXT))
        assertEquals("f2", state.current?.id)
        assertTrue(state.apply(DirectLookAction.ZOOM_IN))
        assertFalse(state.apply(DirectLookAction.CLOSE))
        assertFalse(state.apply(DirectLookAction.OPEN_FULL))
        assertFalse(state.apply(DirectLookAction.NONE))
    }
}
