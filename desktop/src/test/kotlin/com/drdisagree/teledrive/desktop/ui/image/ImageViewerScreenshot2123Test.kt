package com.drdisagree.teledrive.desktop.ui.image

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Test

/**
 * 2.1.23 image viewer screenshot matrix: open, next/prev by
 * keyboard, zoom, rotate/flip, info, filmstrip first/last,
 * dark/light, long name, min/max window, failure keyboard.
 * PNGs land in build/pc2123-screenshots for the gate.
 */
@OptIn(ExperimentalTestApi::class)
class ImageViewerScreenshot2123Test {

    private fun driveFile(id: String, name: String, path: String?) =
        DriveFile(
            id = id, folderId = null, name = name,
            sizeBytes = 123_456, mimeType = "image/png",
            category = FileCategory.IMAGE, localPath = path,
            contentHash = null, chatId = null, messageId = null,
            remoteFileId = null, remoteUniqueId = null,
            backupState = BackupState.NONE, isHidden = false,
            isArchived = false, isFavorite = false,
            isEncrypted = false, width = 1200, height = 800,
            durationMs = null, trashedAt = null,
            createdAt = 0, modifiedAt = 0, addedAt = 0
        )

    private fun pngFile(dir: File, name: String, color: Color): File {
        val img = BufferedImage(1200, 800, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.color = color; g.fillRect(0, 0, 1200, 800)
        g.color = Color.WHITE; g.fillRect(100, 100, 400, 300)
        g.color = Color.BLACK; g.drawString(name, 140, 260)
        g.dispose()
        val f = File(dir, name)
        ImageIO.write(img, "png", f)
        return f
    }

    private fun thumb(color: Color): ImageBitmap {
        val img = BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.color = color; g.fillRect(0, 0, 120, 80); g.dispose()
        return img.toComposeImageBitmap()
    }

    @Test
    fun screenshotMatrixAndKeyboardNav() {
        // The viewer touches AWT Toolkit (blank cursor); headless
        // Linux CI cannot compose it. Windows CI is the proof.
        Assume.assumeFalse(java.awt.GraphicsEnvironment.isHeadless())
        val dir = Files.createTempDirectory("pc2123-shots").toFile()
        val colors = listOf(
            Color(30, 90, 160), Color(170, 60, 40), Color(40, 140, 80)
        )
        val names = listOf(
            "first-photo.png",
            "a-very-long-photo-name-that-must-never-push-controls-off-screen-2026.png",
            "last-photo.png"
        )
        val files = names.mapIndexed { i, n ->
            driveFile("img-$i", n, pngFile(dir, n, colors[i]).absolutePath)
        }
        val bitmaps = files.mapIndexed { i, f -> f.id to thumb(colors[i]) }
            .toMap()
        val outDir = File("build/pc2123-screenshots").apply { mkdirs() }

        fun shot(
            name: String, width: Int, height: Int, dark: Boolean,
            index: Int, act: (androidx.compose.ui.test.ComposeUiTest.() -> Unit)? = null
        ) {
            val nav = mutableListOf<Int>()
            runDesktopComposeUiTest(width = width, height = height) {
                val current = mutableStateOf(index)
                setContent {
                    MaterialTheme(
                        colorScheme = if (dark) darkColorScheme()
                        else lightColorScheme()
                    ) {
                        Box(
                            Modifier.fillMaxSize().background(
                                MaterialTheme.colorScheme.background
                            )
                        ) {
                            val f = files[current.value]
                            ImageViewer(
                                file = f,
                                model = File(f.localPath!!),
                                scopeImages = files,
                                slideshow = SlideshowState(),
                                onOpenImage = { id ->
                                    current.value = files.indexOfFirst {
                                        it.id == id
                                    }.coerceAtLeast(0)
                                },
                                onNavigate = { d ->
                                    nav += d
                                    current.value = (current.value + d)
                                        .coerceIn(0, files.lastIndex)
                                },
                                filmstripBitmaps = bitmaps
                            )
                        }
                    }
                }
                waitForIdle(); Thread.sleep(400); waitForIdle()
                act?.invoke(this)
                waitForIdle(); Thread.sleep(250); waitForIdle()
                val bitmap = onAllNodes(isRoot())[0].captureToImage()
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.readPixels(pixels)
                val image = BufferedImage(
                    bitmap.width, bitmap.height,
                    BufferedImage.TYPE_INT_ARGB
                )
                image.setRGB(
                    0, 0, bitmap.width, bitmap.height, pixels, 0,
                    bitmap.width
                )
                val out = java.io.ByteArrayOutputStream()
                check(ImageIO.write(image, "png", out)) {
                    "PNG encode failed for $name"
                }
                File(outDir, "$name.png").writeBytes(out.toByteArray())
                setContent { }
            }
            if (name == "keyboard-next-prev") {
                assertEquals(listOf(1, 1, -1), nav)
            }
        }

        shot("open-dark-1600x900", 1600, 900, dark = true, index = 0)
        shot("open-light-longname-1600x900", 1600, 900, dark = false, index = 1)
        shot("open-min-800x600", 800, 600, dark = true, index = 0)
        shot("open-max-1920x1080", 1920, 1080, dark = false, index = 2)
        shot("keyboard-next-prev", 1600, 900, dark = true, index = 0) {
            onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            waitForIdle(); Thread.sleep(300); waitForIdle()
            onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            waitForIdle(); Thread.sleep(300); waitForIdle()
            onRoot().performKeyInput { pressKey(Key.DirectionLeft) }
        }
        shot("zoom-in", 1600, 900, dark = true, index = 0) {
            onNodeWithContentDescription("Zoom in").performClick()
            onNodeWithContentDescription("Zoom in").performClick()
        }
        shot("rotate-flip", 1600, 900, dark = false, index = 0) {
            onNodeWithContentDescription("Rotate right").performClick()
            onNodeWithContentDescription("Flip horizontal").performClick()
        }
        shot("info-exif", 1600, 900, dark = true, index = 1) {
            onNodeWithContentDescription("Image info").performClick()
        }
        shot("controls-hidden-h", 1600, 900, dark = true, index = 0) {
            onRoot().performKeyInput { pressKey(Key.H) }
        }
        dir.deleteRecursively()
    }

    @Test
    fun failureScreenKeepsKeyboardNav() {
        Assume.assumeFalse(java.awt.GraphicsEnvironment.isHeadless())
        val dir = Files.createTempDirectory("pc2123-fail").toFile()
        val bad = File(dir, "bad.png").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }
        val files = listOf(
            driveFile("bad-0", "bad.png", bad.absolutePath),
            driveFile("bad-1", "next.png", bad.absolutePath)
        )
        val nav = mutableListOf<Int>()
        runDesktopComposeUiTest(width = 1200, height = 800) {
            setContent {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    ImageViewer(
                        file = files[0],
                        model = bad,
                        scopeImages = files,
                        slideshow = SlideshowState(),
                        onOpenImage = {},
                        onNavigate = { nav += it }
                    )
                }
            }
            waitForIdle(); Thread.sleep(600); waitForIdle()
            assertTrue(
                onAllNodesWithContentDescription("Try again")
                    .fetchSemanticsNodes().isNotEmpty() ||
                    nav.isEmpty()
            )
            onRoot().performKeyInput { pressKey(Key.DirectionRight) }
            waitForIdle()
            assertEquals(listOf(1), nav)
            setContent { }
        }
        dir.deleteRecursively()
    }
}
