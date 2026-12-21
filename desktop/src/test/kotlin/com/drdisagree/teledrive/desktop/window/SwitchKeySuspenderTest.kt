package com.drdisagree.teledrive.desktop.window

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * W/E dead in the music player (2.1.10): the audio face's
 * suspension leaked on every overflow-menu / lyrics-dialog
 * close because the dispose closure read a
 * rememberUpdatedState delegate that already read false.
 * The lease owns the pairing; these pins walk the exact
 * open/close cycle the face drives, plus the real registry.
 */
class SwitchKeySuspenderTest {

    @Test
    fun `open close cycles pair suspend and resume exactly`() {
        var suspensions = 0
        val lease = SwitchKeySuspender(
            suspend = { suspensions += 1 },
            resume = { suspensions -= 1 }
        )
        // Menu opens, closes; dialog opens, closes; menu again.
        repeat(3) {
            lease.setOpen(true)
            assertEquals(1, suspensions)
            lease.setOpen(false)
            assertEquals(0, suspensions)
        }
        lease.close()
        assertEquals(0, suspensions)
    }

    @Test
    fun `repeated setOpen is idempotent`() {
        var suspensions = 0
        val lease = SwitchKeySuspender(
            suspend = { suspensions += 1 },
            resume = { suspensions -= 1 }
        )
        lease.setOpen(false)
        lease.setOpen(true)
        lease.setOpen(true)
        assertEquals(1, suspensions)
        lease.setOpen(false)
        lease.setOpen(false)
        assertEquals(0, suspensions)
    }

    @Test
    fun `close while open releases once and stays closed`() {
        var suspensions = 0
        val lease = SwitchKeySuspender(
            suspend = { suspensions += 1 },
            resume = { suspensions -= 1 }
        )
        lease.setOpen(true)
        lease.close()
        assertEquals(0, suspensions)
        lease.close()
        lease.setOpen(true)
        assertEquals(0, suspensions)
    }

    @Test
    fun `nested leases need every owner to release`() {
        var suspensions = 0
        val suspend = { suspensions += 1 }
        val resume = { suspensions -= 1 }
        val audioFace = SwitchKeySuspender(suspend, resume)
        val directLook = SwitchKeySuspender(suspend, resume)
        audioFace.setOpen(true)
        directLook.setOpen(true)
        audioFace.setOpen(false)
        assertEquals(1, suspensions)
        directLook.close()
        assertEquals(0, suspensions)
    }

    @Test
    fun `w e route again after the audio layer closes`() {
        val handler: (Int) -> SwitchKeyOutcome =
            { SwitchKeyOutcome.SWITCHED }
        PreviewSwitchKeys.register(handler)
        val lease = SwitchKeySuspender()
        try {
            assertEquals(
                SwitchKeyOutcome.SWITCHED,
                PreviewSwitchKeys.dispatch(1)
            )
            // Overflow menu opens: W/E stand down behind it.
            lease.setOpen(true)
            assertEquals(
                SwitchKeyOutcome.OVERLAY_OPEN,
                PreviewSwitchKeys.dispatch(1)
            )
            // Menu closes: the leaked-suspension shape — W/E
            // must switch again, in both directions, every time.
            repeat(3) {
                lease.setOpen(false)
                assertEquals(
                    SwitchKeyOutcome.SWITCHED,
                    PreviewSwitchKeys.dispatch(-1)
                )
                assertEquals(
                    SwitchKeyOutcome.SWITCHED,
                    PreviewSwitchKeys.dispatch(1)
                )
                lease.setOpen(true)
                assertEquals(
                    SwitchKeyOutcome.OVERLAY_OPEN,
                    PreviewSwitchKeys.dispatch(1)
                )
            }
            lease.close()
            assertEquals(
                SwitchKeyOutcome.SWITCHED,
                PreviewSwitchKeys.dispatch(1)
            )
        } finally {
            lease.close()
            PreviewSwitchKeys.unregister(handler)
        }
    }

    @Test
    fun `owner leases block only while a live owner holds one`() {
        val handler: (Int) -> SwitchKeyOutcome =
            { SwitchKeyOutcome.SWITCHED }
        PreviewSwitchKeys.register(handler)
        val directLook = SwitchKeySuspender()
        val audio = SwitchKeySuspender()
        try {
            directLook.setOpen(true)
            audio.setOpen(true)
            assertEquals(2, PreviewSwitchKeys.suspensionCount())
            assertEquals(
                SwitchKeyOutcome.OVERLAY_OPEN,
                PreviewSwitchKeys.dispatch(1, "test")
            )
            // One owner disposing releases only its own lease.
            directLook.close()
            assertEquals(1, PreviewSwitchKeys.suspensionCount())
            audio.setOpen(false)
            assertEquals(0, PreviewSwitchKeys.suspensionCount())
            assertEquals(
                SwitchKeyOutcome.SWITCHED,
                PreviewSwitchKeys.dispatch(-1, "compose")
            )
            assertEquals(
                SwitchKeyOutcome.SWITCHED,
                PreviewSwitchKeys.dispatch(1, "html-bridge")
            )
        } finally {
            directLook.close()
            audio.close()
            PreviewSwitchKeys.unregister(handler)
        }
    }
}
