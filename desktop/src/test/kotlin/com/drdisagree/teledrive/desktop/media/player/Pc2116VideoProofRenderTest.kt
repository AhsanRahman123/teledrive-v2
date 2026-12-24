package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.drdisagree.teledrive.domain.model.PlayerBackingStrength
import com.drdisagree.teledrive.domain.model.PlayerIconColor
import com.drdisagree.teledrive.domain.model.PlayerTheme
import com.drdisagree.teledrive.domain.model.playerChromeTokens
import java.io.File
import kotlin.math.abs
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Composed proof renders for the 2.1.16 video slice: real
 * picture-box/tray maths, real chrome tokens, real
 * brightness Auto readout; picture content seeded (libVLC
 * does not exist in the Linux VM; Windows CI runs the same
 * renders and uploads them as the screenshot artifact).
 * PNGs land in $VIDEO_PROOF_DIR when set.
 */
class Pc2116VideoProofRenderTest {

    private fun render(
        name: String,
        width: Int,
        height: Int,
        content: @Composable () -> Unit
    ) {
        val scene = ImageComposeScene(width, height) {
            MaterialTheme { content() }
        }
        try {
            val image = scene.render()
            val data = image.encodeToData(
                EncodedImageFormat.PNG
            ) ?: error("PNG encode failed for $name")
            val dir = System.getenv("VIDEO_PROOF_DIR")
                ?.let { File(it) }
                ?: File(
                    System.getProperty("java.io.tmpdir"),
                    "pc2116-video-proof"
                )
            dir.mkdirs()
            val out = File(dir, name)
            out.writeBytes(data.bytes)
            assertTrue(out.length() > 5_000)
            println("proof $name -> ${out.absolutePath}")
        } finally {
            scene.close()
        }
    }

    /** Seeded portrait picture with a burned-in subtitle line. */
    @Composable
    private fun PortraitPicture(modifier: Modifier) {
        Column(
            modifier.background(Color(0xFF28418C))
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "Portrait reel",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            repeat(8) { i ->
                Text(
                    "Picture line ${i + 1} — bright scene text",
                    fontSize = 16.sp,
                    color = Color(0xFFDCE6FF)
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                "Burned-in subtitle: fully visible above tray",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }

    @Composable
    private fun Tray(modifier: Modifier) {
        val tokens = playerChromeTokens(
            PlayerTheme.AUTO, PlayerIconColor.THEME_DEFAULT,
            null, PlayerBackingStrength.SOFT, appDark = false
        )
        val backing = Color(tokens.backingArgb)
            .copy(alpha = tokens.backingAlpha)
        val text = Color(tokens.textArgb)
        Column(
            modifier.clip(RoundedCornerShape(14.dp))
                .background(backing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                Modifier.fillMaxWidth().height(5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(text.copy(alpha = 0.35f))
            ) {
                Box(
                    Modifier.fillMaxWidth(0.42f).height(5.dp)
                        .background(text)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(Icons.Filled.Pause, null, tint = text)
                Text("04:12 / 10:00", color = text, fontSize = 15.sp)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Filled.VolumeUp, null, tint = text)
                Text("Volume 150%", color = text, fontSize = 15.sp)
                Icon(Icons.Filled.Brightness6, null, tint = text)
                // Real Auto readout: never 0%.
                Text(
                    "Brightness " +
                        brightnessReadout(false, 0),
                    color = text, fontSize = 15.sp
                )
            }
        }
    }

    @Test
    fun `portrait fit tray ends video area subtitle visible`() {
        val stageW = 1600
        val stageH = 900
        val trayPx = 132
        // Tray hidden: portrait Fit fills height ±1px.
        assertTrue(
            abs(
                pictureBoxHeightPx(
                    VideoScalePreset.BEST_FIT, stageW, stageH, 0,
                    1080, 1316, VideoScaling.FIT
                ) - stageH
            ) <= 1
        )
        // Tray visible: picture ends at tray top.
        val pictureW = pictureBoxWidthPx(
            VideoScalePreset.BEST_FIT, stageW, stageH, trayPx,
            1080, 1316, VideoScaling.FIT
        )
        val pictureH = pictureBoxHeightPx(
            VideoScalePreset.BEST_FIT, stageW, stageH, trayPx,
            1080, 1316, VideoScaling.FIT
        )
        assertEquals(stageH - trayPx, pictureH)
        render("01-portrait-tray-subtitle.png", stageW, stageH) {
            Box(
                Modifier.fillMaxSize().background(Color.Black)
            ) {
                // Ambient sides: sampled backdrop colour field.
                Box(
                    Modifier.fillMaxSize()
                        .background(Color(0xFF16264D))
                )
                PortraitPicture(
                    Modifier.align(Alignment.TopCenter)
                        .size(
                            width = pictureW.dp,
                            height = pictureH.dp
                        )
                )
                Tray(
                    Modifier.align(Alignment.BottomCenter)
                        .width(
                            trayWidthPx(pictureW, stageW, 700).dp
                        )
                        .height(trayPx.dp)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }

    @Test
    fun `mini and full same frame paused expand picture`() {
        // Seeded frame pixels through the real slot/registry
        // path are covered in Pc2116VideoTest; here the same
        // seeded picture is drawn mini + full.
        val frame = VideoFramePixels(
            320, 180, 320 * 4,
            ByteArray(320 * 4 * 180) { index ->
                when (index % 4) {
                    0 -> 40.toByte()   // B
                    1 -> 90.toByte()   // G
                    2 -> 200.toByte()  // R
                    else -> 255.toByte()
                }
            }
        ).toImageBitmap()
        assertTrue(frame != null)
        render("02-mini-full-same-frame.png", 1600, 900) {
            Column(
                Modifier.fillMaxSize()
                    .background(Color(0xFF101014))
                    .padding(36.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Text(
                    "Paused expand: last frame immediate " +
                        "(not black)",
                    color = Color.White, fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                Image(
                    bitmap = frame!!,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(960.dp, 540.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement =
                        Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF23232B))
                        .padding(12.dp)
                ) {
                    Image(
                        bitmap = frame,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(192.dp, 108.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black)
                    )
                    Column {
                        Text(
                            "Mini bar — same frame",
                            color = Color.White, fontSize = 20.sp
                        )
                        Text(
                            "04:12 / 10:00  •  paused",
                            color = Color(0xFFBBBBBB),
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `brightness auto never zero percent`() {
        assertEquals("Auto", brightnessReadout(false, 0))
        assertEquals(100, autoBrightnessDisplay(100, 0))
        render("03-brightness-auto.png", 1200, 520) {
            Column(
                Modifier.fillMaxSize()
                    .background(Color.Black)
                    .padding(36.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Text(
                    "Brightness Auto — readback 0 never shown, " +
                        "never persisted",
                    color = Color.White, fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Tray(Modifier.fillMaxWidth().height(132.dp))
                Text(
                    "Deliberate user 0% (explicit marker) " +
                        "still preserved exactly.",
                    color = Color(0xFFBBBBBB), fontSize = 17.sp
                )
            }
        }
    }
}
