package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Draggable divider (2.1.19): clamp math plus a width
 * matrix render — sidebar at min/default/wide/max, cards
 * reflow beside it, content never under the sidebar.
 * Screenshots in ui/build/divider-proof.
 */
@OptIn(ExperimentalTestApi::class)
class DraggableDivider2119Test {

    @Test
    fun dragClampsToMinMax() {
        assertEquals(
            232f, draggedWidthDp(232f, 0f, 1f, 160f, 420f), 0f
        )
        assertEquals(
            160f, draggedWidthDp(232f, -500f, 1f, 160f, 420f), 0f
        )
        assertEquals(
            420f, draggedWidthDp(232f, 900f, 1f, 160f, 420f), 0f
        )
        assertEquals(
            282f, draggedWidthDp(232f, 100f, 2f, 160f, 420f), 0f
        )
    }

    @Test
    fun widthMatrixReflowsWithoutOverlap() {
        val widths = listOf(160f, 232f, 320f, 420f)
        for (width in widths) {
            runDesktopComposeUiTest(width = 1280, height = 720) {
                setContent {
                    MaterialTheme(
                        colorScheme = lightColorScheme()
                    ) {
                        var sidebarWidth by remember {
                            mutableFloatStateOf(width)
                        }
                        Row(Modifier.fillMaxSize()) {
                            Box(
                                Modifier.width(sidebarWidth.dp)
                                    .fillMaxHeight()
                                    .background(Color(0xFFDCE6F7))
                                    .padding(12.dp)
                            ) { Text("Places") }
                            DraggableDivider(
                                currentWidthDp = sidebarWidth,
                                minWidthDp = 160f,
                                maxWidthDp = 420f,
                                defaultWidthDp = 232f,
                                onWidthChange = {
                                    sidebarWidth = it
                                }
                            )
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(
                                    180.dp
                                ),
                                modifier = Modifier.weight(1f)
                                    .fillMaxHeight()
                            ) {
                                items((1..24).toList()) { n ->
                                    Box(
                                        Modifier.padding(6.dp)
                                            .background(
                                                Color(0xFFF2E3C9)
                                            )
                                            .padding(16.dp)
                                    ) { Text("Card $n") }
                                }
                            }
                        }
                    }
                }
                waitForIdle()
                val card = onNodeWithText("Card 1")
                    .fetchSemanticsNode().boundsInRoot
                assertTrue(
                    "content right of sidebar+divider at " +
                        "${width}dp: card left ${card.left}",
                    card.left >= width + 10f
                )
                val image = onRoot().captureToImage()
                val pixels = image.toPixelMap()
                val dir = File("build/divider-proof")
                dir.mkdirs()
                val buffered = BufferedImage(
                    image.width, image.height,
                    BufferedImage.TYPE_INT_RGB
                )
                for (y in 0 until image.height) {
                    for (x in 0 until image.width) {
                        val c = pixels[x, y]
                        buffered.setRGB(
                            x, y,
                            ((c.red * 255).toInt() shl 16) or
                                ((c.green * 255).toInt() shl 8) or
                                (c.blue * 255).toInt()
                        )
                    }
                }
                ImageIO.write(
                    buffered, "png",
                    File(
                        dir,
                        "09-sidebar-${width.toInt()}dp.png"
                    )
                )
            }
        }
    }
}
