package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.awt.Canvas
import java.awt.Graphics
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Robot
import java.awt.event.InputEvent
import java.util.concurrent.atomic.AtomicInteger
import javax.swing.JFrame
import javax.swing.SwingUtilities
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test

/**
 * Pre-ship gate for the buried-controls failure: a heavyweight canvas
 * that paints itself directly (the way libmpv's `wid` surface does,
 * bypassing AWT paint/clipping) with the real [VideoOverlayWindow]
 * above it. The control must be visible in a screen capture from the
 * first frames and must receive a real mouse click.
 *
 * Needs a display; skipped headless. Run under Xvfb locally, and on
 * Windows it additionally proves the transparent area composites over
 * the video instead of covering it.
 */
class VideoOverlayRenderTest {

    @Test
    fun controlsRenderAndReceiveClicksAboveNativeSurface() {
        assumeFalse(GraphicsEnvironment.isHeadless())
        val clicks = AtomicInteger(0)
        var frame: JFrame? = null
        var overlay: VideoOverlayWindow? = null
        try {
            lateinit var canvas: Canvas
            SwingUtilities.invokeAndWait {
                canvas = object : Canvas() {
                    override fun paint(g: Graphics) {
                        g.color = java.awt.Color.RED
                        g.fillRect(0, 0, width, height)
                    }
                }
                canvas.background = java.awt.Color.RED
                canvas.isFocusable = false
                frame = JFrame("overlay-test").apply {
                    setSize(640, 480)
                    setLocation(50, 50)
                    add(canvas)
                    isVisible = true
                }
            }
            // Simulate mpv: direct native-style painting at 30fps,
            // bypassing paint() and any lightweight overlay.
            val painter = Thread {
                while (!Thread.currentThread().isInterrupted) {
                    val g = runCatching { canvas.graphics }.getOrNull()
                    if (g != null) {
                        g.color = java.awt.Color.RED
                        g.fillRect(0, 0, canvas.width, canvas.height)
                        g.dispose()
                    }
                    Thread.sleep(33)
                }
            }.apply { isDaemon = true; start() }

            var attached = false
            repeat(40) {
                if (!attached) {
                    SwingUtilities.invokeAndWait {
                        if (overlay == null) overlay = VideoOverlayWindow(canvas)
                        attached = overlay!!.attach {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 24.dp)
                                        .size(72.dp)
                                        .background(Color(0xFF14161A), CircleShape)
                                        .clickable { clicks.incrementAndGet() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("▶", color = Color.White)
                                }
                            }
                        }
                    }
                    if (!attached) Thread.sleep(50)
                }
            }
            assertTrue("overlay attached", attached)
            Thread.sleep(900)

            val robot = Robot()
            val location = canvas.locationOnScreen
            val shot = robot.createScreenCapture(
                Rectangle(location.x, location.y, canvas.width, canvas.height)
            )
            val buttonPixel = shot.getRGB(canvas.width / 2, canvas.height - 60)
            val centrePixel = shot.getRGB(canvas.width / 2, 80)
            println(
                "VideoOverlayRenderTest button=#%06X centre=#%06X"
                    .format(buttonPixel and 0xFFFFFF, centrePixel and 0xFFFFFF)
            )
            // The control is visible above the red surface: its dark
            // glass is not the video red.
            assertTrue(
                "control visible above native surface",
                (buttonPixel and 0xFFFFFF) != 0xFF0000
            )
            if (System.getProperty("os.name").startsWith("Windows")) {
                // On Windows the transparent overlay area must composite
                // over the video, never cover it with black.
                assertTrue(
                    "video visible through transparent overlay",
                    (centrePixel and 0xFFFFFF) == 0xFF0000
                )
            }

            robot.mouseMove(
                location.x + canvas.width / 2,
                location.y + canvas.height - 60
            )
            Thread.sleep(200)
            robot.mousePress(InputEvent.BUTTON1_DOWN_MASK)
            Thread.sleep(120)
            robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK)
            Thread.sleep(500)
            assertTrue("control received the click", clicks.get() >= 1)
            painter.interrupt()
        } finally {
            SwingUtilities.invokeLater {
                overlay?.dispose()
                frame?.dispose()
            }
        }
    }
}
