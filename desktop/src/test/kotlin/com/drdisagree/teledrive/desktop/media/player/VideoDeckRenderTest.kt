package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposePanel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.awt.BorderLayout
import java.awt.Canvas
import java.awt.Graphics
import java.awt.GraphicsEnvironment
import java.awt.Rectangle
import java.awt.Robot
import java.awt.event.InputEvent
import java.util.concurrent.atomic.AtomicInteger
import javax.swing.JFrame
import javax.swing.JPanel
import javax.swing.SwingUtilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Test

/**
 * Pre-ship gate replacing the overlay-window proof (2.1.1: the
 * overlay mechanism is ditched with the CloudStream face). The
 * restored old-player layout keeps the native mpv canvas in its own
 * stage between solid control decks — nothing Compose-drawn ever
 * sits over the native surface, so controls cannot be buried, and
 * no second window exists to trap fullscreen or fight the OS.
 *
 * This test paints the stage the way libmpv does (direct native
 * painting, bypassing AWT paint/clipping) inside the real
 * [VideoDeckLayout] and proves with a screen capture + real mouse
 * click: the deck control is visible, it receives the click, and
 * the video stage itself is fully uncovered.
 *
 * Needs a display; skipped headless. Run under Xvfb locally; on
 * Windows CI it proves the same over the real compositor.
 */
class VideoDeckRenderTest {

    @Test
    fun deckControlsRenderAndReceiveClicksBesideNativeStage() {
        assumeFalse(GraphicsEnvironment.isHeadless())
        val clicks = AtomicInteger(0)
        var frame: JFrame? = null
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
                val panel = ComposePanel()
                panel.setContent {
                    VideoDeckLayout(
                        controlsVisible = true,
                        topDeck = {
                            Box(
                                modifier = Modifier.fillMaxWidth()
                                    .height(40.dp)
                                    .background(Color(0xFF14161A)),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text("title", color = Color.White)
                            }
                        },
                        stage = {
                            androidx.compose.ui.awt.SwingPanel(
                                factory = {
                                    JPanel(BorderLayout()).apply {
                                        isFocusable = false
                                        add(canvas, BorderLayout.CENTER)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        },
                        bottomDeck = {
                            Box(
                                modifier = Modifier.fillMaxWidth()
                                    .height(96.dp)
                                    .background(Color(0xFF14161A)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier.size(56.dp)
                                        .background(Color(0xFFF59E0B), CircleShape)
                                        .clickable { clicks.incrementAndGet() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("▶", color = Color.White)
                                }
                            }
                        }
                    )
                }
                frame = JFrame("deck-test").apply {
                    setSize(640, 560)
                    setLocation(50, 50)
                    add(panel)
                    isVisible = true
                }
            }
            // Simulate mpv: direct native-style painting at 30fps.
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
            Thread.sleep(1200)

            val robot = Robot()
            val frameLocation = frame!!.locationOnScreen
            val shot = robot.createScreenCapture(
                Rectangle(frameLocation.x, frameLocation.y, frame!!.width, frame!!.height)
            )
            // Stage centre: pure video red, nothing drawn over it.
            val canvasLocation = canvas.locationOnScreen
            val stageCentre = shot.getRGB(
                canvasLocation.x - frameLocation.x + canvas.width / 2,
                canvasLocation.y - frameLocation.y + canvas.height / 2
            )
            // Bottom deck centre: the amber play button, 48dp below
            // the stage's bottom edge.
            val buttonY = canvasLocation.y - frameLocation.y + canvas.height + 48
            val buttonPixel = shot.getRGB(frame!!.width / 2, buttonY)
            println(
                "VideoDeckRenderTest stage=#%06X button=#%06X"
                    .format(stageCentre and 0xFFFFFF, buttonPixel and 0xFFFFFF)
            )
            assertEquals(
                "video stage uncovered",
                0xFF0000, stageCentre and 0xFFFFFF
            )
            assertTrue(
                "deck control visible",
                (buttonPixel and 0xFFFFFF) != 0xFF0000
            )

            robot.mouseMove(
                frameLocation.x + frame!!.width / 2,
                frameLocation.y + buttonY
            )
            Thread.sleep(200)
            robot.mousePress(InputEvent.BUTTON1_DOWN_MASK)
            Thread.sleep(120)
            robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK)
            Thread.sleep(500)
            assertTrue("deck control received the click", clicks.get() >= 1)
            painter.interrupt()
        } finally {
            SwingUtilities.invokeLater { frame?.dispose() }
        }
    }
}
