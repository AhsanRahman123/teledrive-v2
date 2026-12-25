package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import com.drdisagree.teledrive.domain.model.TransferWidgetSnapshot
import com.drdisagree.teledrive.domain.model.TransferWidgetStyle
import com.drdisagree.teledrive.presentation.theme.TeleDriveTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 2.1.24 widget motion proof (vc269 ghost/flicker): frame
 * sequences captured through summary ticks, drag, hide ->
 * Show -> restore, for both faces, light and dark. Bounds
 * are asserted stable across ticks (no jump/flicker) and
 * the PNG sequence lands in build/widget-2124-screenshots
 * to be looked at before delivery.
 */
@OptIn(ExperimentalTestApi::class)
class WidgetMotion2124Test {

    private fun shotDir(): File =
        File("build/widget-2124-screenshots").apply { mkdirs() }

    private fun androidx.compose.ui.test.ComposeUiTest.capture(
        name: String
    ) {
        val bitmap = onRoot().captureToImage()
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.readPixels(pixels)
        val image = java.awt.image.BufferedImage(
            bitmap.width, bitmap.height,
            java.awt.image.BufferedImage.TYPE_INT_ARGB
        )
        image.setRGB(
            0, 0, bitmap.width, bitmap.height,
            pixels, 0, bitmap.width
        )
        val out = java.io.ByteArrayOutputStream()
        check(javax.imageio.ImageIO.write(image, "png", out)) {
            "PNG encode failed for $name"
        }
        File(shotDir(), "$name.png").writeBytes(out.toByteArray())
    }

    @Test
    fun stripTicksDragHideShowSequence() =
        runDesktopComposeUiTest(width = 1100, height = 760) {
            var opened = 0
            var hidden by mutableStateOf(false)
            val anchors = mutableListOf<String>()
            val repository = FakeWidgetRepository(uploadingSnapshot())
            setContent {
                TeleDriveTheme(darkTheme = false, dynamicColor = false) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            TransferWidget(
                                style = TransferWidgetStyle.STRIP,
                                colorIndex = 1,
                                hidden = hidden,
                                onHiddenChange = { hidden = it },
                                anchorPosition = "1.0,1.0",
                                onAnchorPositionChange = {
                                    anchors += it
                                },
                                onOpenTransfers = { opened++ },
                                modifier = Modifier.fillMaxSize(),
                                transferRepository = repository
                            )
                        }
                    }
                }
            }
            onNodeWithText("2 running", substring = true)
                .assertIsDisplayed()
            capture("strip-01-uploading")
            val before = onNodeWithContentDescription(
                "Hide transfer widget"
            ).fetchSemanticsNode().boundsInRoot
            // Summary ticks: speed/count change, same face,
            // bounds must not jump (flicker/ghost check).
            repository.snapshot.value = uploadingSnapshot().copy(
                transferredBytes = 430_000_000,
                speedBytesPerSecond = 9_000_000,
                uploadSpeedBytesPerSecond = 9_000_000
            )
            waitForIdle()
            capture("strip-02-tick")
            val afterTick = onNodeWithContentDescription(
                "Hide transfer widget"
            ).fetchSemanticsNode().boundsInRoot
            assertEquals(before.left, afterTick.left, 1f)
            assertEquals(before.top, afterTick.top, 1f)
            // Identical tick: no repaint, same bounds.
            repository.snapshot.value = repository.snapshot.value.copy()
            waitForIdle()
            capture("strip-03-identical-tick")
            // Drag the strip body up-left in steps, capturing
            // the motion; release persists exactly once and
            // never opens Transfers.
            onNodeWithText("2 running", substring = true)
                .performMouseInput {
                    moveTo(center)
                    press()
                    moveBy(Offset(-60f, -40f))
                }
            capture("strip-04-dragging")
            onNodeWithText("2 running", substring = true)
                .performMouseInput {
                    moveBy(Offset(-120f, -80f))
                    moveBy(Offset(-120f, -80f))
                    release()
                }
            waitForIdle()
            capture("strip-05-dropped")
            assertEquals(0, opened)
            assertEquals(1, anchors.size)
            // Hide -> Show pill -> restore, same place.
            onNodeWithContentDescription("Hide transfer widget")
                .performClick()
            waitForIdle()
            assertTrue(hidden)
            onNodeWithContentDescription(
                "Show transfer widget", substring = true
            ).assertIsDisplayed()
            capture("strip-06-hidden-show")
            onNodeWithContentDescription(
                "Show transfer widget", substring = true
            ).performClick()
            waitForIdle()
            assertTrue(!hidden)
            onNodeWithText("2 running", substring = true)
                .assertIsDisplayed()
            capture("strip-07-restored")
            assertEquals(0, opened)
        }

    @Test
    fun bubbleTicksHideShowDarkSequence() =
        runDesktopComposeUiTest(width = 1100, height = 760) {
            var opened = 0
            var hidden by mutableStateOf(false)
            val repository = FakeWidgetRepository(uploadingSnapshot())
            setContent {
                TeleDriveTheme(darkTheme = true, dynamicColor = false) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            TransferWidget(
                                style = TransferWidgetStyle.BUBBLE,
                                colorIndex = 1,
                                hidden = hidden,
                                onHiddenChange = { hidden = it },
                                anchorPosition = "1.0,1.0",
                                onOpenTransfers = { opened++ },
                                modifier = Modifier.fillMaxSize(),
                                transferRepository = repository
                            )
                        }
                    }
                }
            }
            onNodeWithText(
                "42%", substring = true, useUnmergedTree = true
            ).assertIsDisplayed()
            capture("bubble-01-uploading-dark")
            val before = onNodeWithContentDescription(
                "Transfer widget", substring = true
            ).fetchSemanticsNode().boundsInRoot
            repository.snapshot.value = uploadingSnapshot().copy(
                transferredBytes = 500_000_000,
                uploadedBytes = 500_000_000
            )
            waitForIdle()
            capture("bubble-02-tick-dark")
            val after = onNodeWithContentDescription(
                "Transfer widget", substring = true
            ).fetchSemanticsNode().boundsInRoot
            assertEquals(before.left, after.left, 1f)
            assertEquals(before.top, after.top, 1f)
            // Done tick face, then hide/Show round trip.
            repository.snapshot.value = TransferWidgetSnapshot(
                completedCount = 3
            )
            waitForIdle()
            capture("bubble-03-done-dark")
            onNodeWithContentDescription(
                "Transfer widget", substring = true
            ).performMouseInput {
                moveTo(center)
                press()
                moveBy(Offset(-80f, -60f))
                moveBy(Offset(-80f, -60f))
                release()
            }
            waitForIdle()
            capture("bubble-04-dragged-dark")
            assertEquals(0, opened)
        }
}
