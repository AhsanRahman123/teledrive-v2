package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.desktop.directlook.DirectLookAction
import com.drdisagree.teledrive.desktop.directlook.DirectLookKey
import com.drdisagree.teledrive.desktop.directlook.DirectLookKeyEvent
import com.drdisagree.teledrive.desktop.directlook.DirectLookKeys
import com.drdisagree.teledrive.desktop.window.PreviewArrowAction
import com.drdisagree.teledrive.desktop.window.previewArrowAction
import com.drdisagree.teledrive.desktop.window.switchKeyDirection
import java.awt.event.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 2.1.9 keys: Left/Right seek on video (archive-entry included)
 * and audio, W/E switch unchanged, other pages keep arrow
 * switching, DirectLook same rule.
 */
class Slice219KeysTest {

    @Test
    fun `arrows seek on video and audio pages`() {
        assertEquals(
            PreviewArrowAction.SEEK,
            previewArrowAction(
                isAudioPage = false, isVideoPage = true,
                entryIsAudio = false, entryIsVideo = false,
                typing = false
            )
        )
        assertEquals(
            PreviewArrowAction.SEEK,
            previewArrowAction(
                isAudioPage = true, isVideoPage = false,
                entryIsAudio = false, entryIsVideo = false,
                typing = false
            )
        )
    }

    @Test
    fun `arrows seek inside archive entry video and audio`() {
        assertEquals(
            PreviewArrowAction.SEEK,
            previewArrowAction(
                isAudioPage = false, isVideoPage = false,
                entryIsAudio = false, entryIsVideo = true,
                typing = false
            )
        )
        assertEquals(
            PreviewArrowAction.SEEK,
            previewArrowAction(
                isAudioPage = false, isVideoPage = false,
                entryIsAudio = true, entryIsVideo = false,
                typing = false
            )
        )
    }

    @Test
    fun `arrows still switch image document and archive list pages`() {
        assertEquals(
            PreviewArrowAction.SWITCH,
            previewArrowAction(
                isAudioPage = false, isVideoPage = false,
                entryIsAudio = false, entryIsVideo = false,
                typing = false
            )
        )
    }

    @Test
    fun `typing always passes arrows to the text cursor`() {
        assertEquals(
            PreviewArrowAction.PASS,
            previewArrowAction(
                isAudioPage = false, isVideoPage = true,
                entryIsAudio = false, entryIsVideo = false,
                typing = true
            )
        )
    }

    @Test
    fun `w e switch route unchanged`() {
        assertEquals(
            -1, switchKeyDirection(KeyEvent.VK_W, false, false, false)
        )
        assertEquals(
            1, switchKeyDirection(KeyEvent.VK_E, false, false, false)
        )
        assertNull(switchKeyDirection(KeyEvent.VK_E, true, false, false))
        assertNull(switchKeyDirection(KeyEvent.VK_LEFT, false, false, false))
    }

    @Test
    fun `directlook arrows seek on media and switch elsewhere`() {
        val left = DirectLookKeyEvent(DirectLookKey.LEFT)
        val right = DirectLookKeyEvent(DirectLookKey.RIGHT)
        assertEquals(
            DirectLookAction.NONE, DirectLookKeys.decide(left, seekPage = true)
        )
        assertEquals(
            DirectLookAction.NONE, DirectLookKeys.decide(right, seekPage = true)
        )
        assertEquals(
            DirectLookAction.PREVIOUS,
            DirectLookKeys.decide(left, seekPage = false)
        )
        assertEquals(
            DirectLookAction.NEXT,
            DirectLookKeys.decide(right, seekPage = false)
        )
        // Esc/Space discipline unchanged on seek pages.
        assertEquals(
            DirectLookAction.CLOSE,
            DirectLookKeys.decide(
                DirectLookKeyEvent(DirectLookKey.ESCAPE), seekPage = true
            )
        )
    }
}
