package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.WidgetColourSpec
import com.drdisagree.teledrive.domain.model.WidgetFaceTone
import java.io.File
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Q4 contrast matrix: all 16 presets (each fading into the
 * next) on light and dark faces. Words, accent text/graphics,
 * done/failed chips and on-gradient words (with scrim) must
 * pass WCAG thresholds; a named screenshot per cell lands in
 * WIDGET_SHOT_DIR or build/widget-preset-matrix for the gate.
 */
class WidgetPresetContrastMatrixTest {

    @Test
    fun `16 presets light and dark contrast matrix`() {
        val dir = File(
            System.getenv("WIDGET_SHOT_DIR")
                ?: "build/widget-preset-matrix"
        ).apply { mkdirs() }
        for ((index, preset) in WIDGET_PRESET_COLOURS.withIndex()) {
            val fade = WIDGET_PRESET_COLOURS[(index + 1) % 16].argb
            for (dark in listOf(false, true)) {
                val colours = widgetFaceColours(
                    WidgetColourSpec(
                        preset = index,
                        fadeArgb = fade,
                        tone = if (dark) {
                            WidgetFaceTone.DARK
                        } else {
                            WidgetFaceTone.LIGHT
                        }
                    ),
                    appDarkTheme = dark
                )
                val cell = "preset-%02d-%s-%s".format(
                    index, preset.name.lowercase(),
                    if (dark) "dark" else "light"
                )
                assertTrue(
                    "$cell text/face ${argbContrast(colours.textArgb, colours.faceArgb)}",
                    argbContrast(colours.textArgb, colours.faceArgb) >= 4.5
                )
                assertTrue(
                    "$cell text/faceFade",
                    argbContrast(
                        colours.textArgb, colours.faceFadeArgb
                    ) >= 4.5
                )
                assertTrue(
                    "$cell accentText/face",
                    argbContrast(
                        colours.accentTextArgb, colours.faceArgb
                    ) >= 4.5
                )
                assertTrue(
                    "$cell accentGraphic/face",
                    argbContrast(
                        colours.accentGraphicArgb, colours.faceArgb
                    ) >= 3.0
                )
                assertTrue(
                    "$cell doneChip",
                    argbContrast(
                        colours.doneChipTextArgb,
                        colours.doneChipBackgroundArgb
                    ) >= 4.5
                )
                assertTrue(
                    "$cell failedChip",
                    argbContrast(
                        colours.failedChipTextArgb,
                        colours.failedChipBackgroundArgb
                    ) >= 4.5
                )
                val scrim = if (
                    colours.onAccentArgb == 0xFFFFFFFF.toInt()
                ) {
                    0xFF000000.toInt()
                } else {
                    0xFFFFFFFF.toInt()
                }
                val worstOnAccent = gradientSampleArgb(
                    colours.accentArgb, colours.fadeArgb
                ).minOf { sample ->
                    argbContrast(
                        colours.onAccentArgb,
                        mixArgb(sample, scrim, colours.accentScrimAlpha)
                    )
                }
                assertTrue(
                    "$cell onAccent worst $worstOnAccent",
                    worstOnAccent >= 4.5
                )
                renderCell(dir, cell, preset.name, colours)
            }
        }
    }

    private fun renderCell(
        dir: File,
        cell: String,
        name: String,
        colours: WidgetFaceColours
    ) {
        val scene = ImageComposeScene(
            width = 640, height = 360, density = Density(2f)
        ) {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(colours.faceArgb),
                            Color(colours.faceFadeArgb)
                        )
                    )
                ).padding(24.dp)
            ) {
                Column {
                    Text(
                        "$name widget",
                        color = Color(colours.textArgb)
                    )
                    Text(
                        "42% accent words",
                        color = Color(colours.accentTextArgb)
                    )
                    Row(Modifier.padding(top = 12.dp)) {
                        Box(
                            Modifier.width(120.dp).height(44.dp)
                                .background(
                                    Color(
                                        colours.doneChipBackgroundArgb
                                    )
                                )
                                .padding(8.dp)
                        ) {
                            Text(
                                "3 done",
                                color = Color(
                                    colours.doneChipTextArgb
                                )
                            )
                        }
                        Box(
                            Modifier.width(120.dp).height(44.dp)
                                .background(
                                    Color(
                                        colours.failedChipBackgroundArgb
                                    )
                                )
                                .padding(8.dp)
                        ) {
                            Text(
                                "1 failed",
                                color = Color(
                                    colours.failedChipTextArgb
                                )
                            )
                        }
                    }
                    Box(
                        Modifier.padding(top = 12.dp)
                            .width(240.dp).height(52.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(colours.accentArgb),
                                        Color(colours.fadeArgb)
                                    )
                                )
                            )
                            .background(
                                (if (
                                    colours.onAccentArgb ==
                                    0xFFFFFFFF.toInt()
                                ) {
                                    Color.Black
                                } else {
                                    Color.White
                                }).copy(
                                    alpha = colours.accentScrimAlpha
                                )
                            )
                            .padding(10.dp)
                    ) {
                        Text(
                            "On accent",
                            color = Color(colours.onAccentArgb)
                        )
                    }
                }
            }
        }
        try {
            val data = scene.render(0L)
                .encodeToData(EncodedImageFormat.PNG)
            assertTrue("$cell render", data != null)
            File(dir, "$cell.png").writeBytes(data!!.bytes)
        } finally {
            scene.close()
        }
    }
}
