package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.media.MediaPart
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.core.telegram.TelegramCredentials
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.desktop.ui.PreviewHeaderCountText
import com.drdisagree.teledrive.presentation.components.AppSearchField
import com.drdisagree.teledrive.presentation.transfers.IslandTransferCard
import com.drdisagree.teledrive.presentation.transfers.TransferStripSummary
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

/**
 * 2.1.24 mini-bar proof: audio mini hide (x) hides only the
 * bar, the Now Playing pill brings it back, Stop stays
 * distinct — captured as a frame sequence, light and dark,
 * long title included. PNGs land in build/pc2124-screenshots
 * to be looked at before delivery.
 */
@OptIn(ExperimentalTestApi::class)
class Pc2124ScreenshotTest {

    @After
    fun tearDown() {
        runCatching { AudioPlaybackService.instance.stop() }
        stopKoin()
    }

    private fun startFakes(root: File) {
        val paths = object : AppStoragePaths {
            override val filesDir: File =
                File(root, "files").apply { mkdirs() }
            override val cacheDir: File =
                File(root, "cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot: File? = null
        }
        val thumbnails = object : ThumbnailStore {
            override suspend fun thumbnailBytes(
                fileId: String
            ): ByteArray? = null
            override suspend fun uploadThumbnailFile(
                fileId: String
            ): File? = null
            override suspend fun storeFromDecrypted(
                fileId: String, plain: File
            ) {}
            override suspend fun storeFromStream(
                fileId: String,
                parts: List<MediaPart>,
                encrypted: Boolean
            ) {}
        }
        val settings = object : SettingsRepository {
            override val preferences: Flow<UserPreferences> =
                MutableStateFlow(UserPreferences())
            override suspend fun update(
                transform: (UserPreferences) -> UserPreferences
            ) {}
            override suspend fun getTelegramCredentials():
                TelegramCredentials? = null
            override suspend fun setTelegramCredentials(
                credentials: TelegramCredentials
            ) {}
            override suspend fun hasStoredTelegramCredentials():
                Boolean = false
            override suspend fun exportSettingsBackup(): String = ""
            override suspend fun importSettingsBackup(
                json: String
            ): Boolean = false
            override suspend fun clearTelegramCredentials() {}
        }
        startKoin {
            allowOverride(true)
            modules(module {
                single<AppStoragePaths> { paths }
                single<ThumbnailStore> { thumbnails }
                single<SettingsRepository> { settings }
            })
        }
    }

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
        val dir = File("build/pc2124-screenshots").apply { mkdirs() }
        File(dir, "$name.png").writeBytes(out.toByteArray())
    }

    @Composable
    private fun MiniHost(dark: Boolean) {
        MaterialTheme(
            colorScheme = if (dark) darkColorScheme()
            else lightColorScheme()
        ) {
            Box(
                Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                MiniAudioPlayer()
            }
        }
    }

    @Test
    fun `audio mini hide pill restore sequence`() {
        System.setProperty("teledrive.disableMpv", "true")
        val root = Files.createTempDirectory("pc2124-shots").toFile()
        startFakes(root)
        val service = AudioPlaybackService.instance
        service.playQueue(
            listOf(
                AudioQueueItem(
                    "song-2124",
                    "Eminem - Rap God (fast verse) with a very " +
                        "long title that must never clip the " +
                        "hide or stop controls.mp3",
                    364_000
                )
            ),
            0
        )
        runDesktopComposeUiTest(width = 1280, height = 260) {
            setContent { MiniHost(dark = true) }
            waitForIdle()
            // Island collapsed pill first.
            onNodeWithContentDescription(
                    "Expand island", useUnmergedTree = true
                ).assertExists()
            capture("island-audio-01-pill-dark")
            // Tap pill: expanded card with controls/seek/(x).
            onNodeWithContentDescription(
                    "Expand island", useUnmergedTree = true
                ).performClick()
            waitForIdle()
            onNodeWithContentDescription("Hide mini player")
                .assertIsDisplayed()
            capture("island-audio-02-card-dark")
            // (x) hide: island gone, session alive, pill back.
            onNodeWithContentDescription("Hide mini player")
                .performClick()
            waitForIdle()
            onNodeWithText("Now Playing").assertIsDisplayed()
            assertTrue(service.session.value.hasSession)
            capture("island-audio-03-hidden-pill-dark")
            // Pill restores the island.
            onNodeWithContentDescription("Now playing")
                .performClick()
            waitForIdle()
            onNodeWithContentDescription(
                    "Expand island", useUnmergedTree = true
                ).assertExists()
            capture("island-audio-04-restored-pill-dark")
            setContent { }
        }
        runDesktopComposeUiTest(width = 700, height = 260) {
            setContent { MiniHost(dark = false) }
            waitForIdle()
            onNodeWithContentDescription(
                    "Expand island", useUnmergedTree = true
                ).assertExists()
            capture("island-audio-05-pill-light-narrow")
            onNodeWithContentDescription(
                    "Expand island", useUnmergedTree = true
                ).performClick()
            waitForIdle()
            onNodeWithContentDescription("Hide mini player")
                .assertIsDisplayed()
            capture("island-audio-06-card-light-narrow")
            setContent { }
        }
        service.stop()
        root.deleteRecursively()
    }

    @Composable
    private fun HeaderCountHost(
        dark: Boolean,
        parts: HeaderCountParts,
        fileName: String
    ) {
        MaterialTheme(
            colorScheme = if (dark) darkColorScheme()
            else lightColorScheme()
        ) {
            Box(
                Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // The shared preview header title row shape:
                // count + folder, then the filename ellipsizing
                // in its own space.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    PreviewHeaderCountText(
                        parts = parts,
                        modifier = Modifier.weight(0.45f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    @Test
    fun `header count exact format portrait wide long names`() {
        // Portrait narrow, dark: the exact album example.
        runDesktopComposeUiTest(width = 420, height = 120) {
            setContent {
                HeaderCountHost(
                    dark = true,
                    parts = previewHeaderCountParts(
                        0, 168, "Tina Kitsune"
                    )!!,
                    fileName = "IMG_20261226_0211_portrait.jpg"
                )
            }
            waitForIdle()
            onNodeWithText("1/168").assertIsDisplayed()
            onNodeWithText("Tina Kitsune").assertIsDisplayed()
            capture("header-count-01-portrait-dark")
            setContent { }
        }
        // Long folder + long filename, narrow, light: count
        // stays whole, names ellipsize, nothing overlaps.
        runDesktopComposeUiTest(width = 420, height = 120) {
            setContent {
                HeaderCountHost(
                    dark = false,
                    parts = previewHeaderCountParts(
                        167, 168,
                        "A very long album folder name that must " +
                            "ellipsize without clipping the count"
                    )!!,
                    fileName = "a-very-long-file-name-that-must-" +
                        "ellipsize-in-the-header-row.mp4"
                )
            }
            waitForIdle()
            onNodeWithText("168/168").assertIsDisplayed()
            capture("header-count-02-long-names-light")
            setContent { }
        }
        // Wide, count-only sequence (search/recent shape).
        runDesktopComposeUiTest(width = 1280, height = 120) {
            setContent {
                HeaderCountHost(
                    dark = false,
                    parts = previewHeaderCountParts(2, 42, null)!!,
                    fileName = "document.pdf"
                )
            }
            waitForIdle()
            onNodeWithText("3/42").assertIsDisplayed()
            capture("header-count-03-wide-count-only")
            setContent { }
        }
    }

    @Composable
    private fun SearchContrastHost(dark: Boolean) {
        MaterialTheme(
            colorScheme = if (dark) darkColorScheme()
            else lightColorScheme()
        ) {
            // Hostile inherited content colour: a light player
            // panel (dark content) over a dark dialog, and the
            // reverse — the dark-on-dark Title/Artist search.
            CompositionLocalProvider(
                LocalContentColor provides
                    if (dark) Color.Black else Color.White
            ) {
                Box(
                    Modifier.fillMaxSize()
                        .background(
                            MaterialTheme.colorScheme.surface
                        )
                        .padding(16.dp)
                ) {
                    var query by remember {
                        mutableStateOf("Eminem Rap God")
                    }
                    var empty by remember { mutableStateOf("") }
                    androidx.compose.foundation.layout.Column {
                        AppSearchField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = "Title or artist",
                            label = "Title or artist",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(
                            Modifier.width(8.dp)
                        )
                        AppSearchField(
                            value = empty,
                            onValueChange = { empty = it },
                            placeholder = "Title or artist",
                            label = "Title or artist",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `lyrics search text visible dark and light`() {
        runDesktopComposeUiTest(width = 640, height = 260) {
            setContent { SearchContrastHost(dark = true) }
            waitForIdle()
            // Prefilled + placeholder fields both present;
            // the captures are the contrast evidence.
            onAllNodes(hasSetTextAction())
                .fetchSemanticsNodes().let {
                    assertTrue(it.size == 2)
                }
            capture("lyrics-search-01-dark-prefilled")
            // Typed text path.
            onAllNodes(hasSetTextAction())[0]
                .performTextReplacement(
                    "Eminem Rap God fast verse"
                )
            waitForIdle()
            capture("lyrics-search-02-dark-typed")
            setContent { }
        }
        runDesktopComposeUiTest(width = 640, height = 260) {
            setContent { SearchContrastHost(dark = false) }
            waitForIdle()
            onAllNodes(hasSetTextAction())
                .fetchSemanticsNodes().let {
                    assertTrue(it.size == 2)
                }
            capture("lyrics-search-03-light-prefilled")
            setContent { }
        }
    }

    @Test
    fun `island transfers card percent counts tick hide`() {
        val running = TransferStripSummary(
            activeCount = 3, pausedCount = 0, runningCount = 2,
            uploadingCount = 2, downloadingCount = 0,
            transferredBytes = 420_000_000,
            totalBytes = 1_000_000_000,
            speedBytesPerSecond = 12_000_000,
            movingCount = 2, movingUploadingCount = 2
        )
        runDesktopComposeUiTest(width = 640, height = 220) {
            setContent {
                MaterialTheme(colorScheme = darkColorScheme()) {
                    Box(
                        Modifier.fillMaxSize().background(
                            MaterialTheme.colorScheme.background
                        ).padding(16.dp)
                    ) {
                        IslandTransferCard(
                            summary = running,
                            hidden = false,
                            onHiddenChange = {},
                            onOpenTransfers = {}
                        )
                    }
                }
            }
            waitForIdle()
            onNodeWithText("42%").assertIsDisplayed()
            onNodeWithContentDescription("Hide transfers")
                .assertIsDisplayed()
            capture("island-transfers-01-card-dark")
            setContent { }
        }
        runDesktopComposeUiTest(width = 640, height = 220) {
            setContent {
                MaterialTheme(colorScheme = lightColorScheme()) {
                    Box(
                        Modifier.fillMaxSize().background(
                            MaterialTheme.colorScheme.background
                        ).padding(16.dp)
                    ) {
                        IslandTransferCard(
                            summary = running,
                            hidden = true,
                            onHiddenChange = {},
                            onOpenTransfers = {}
                        )
                    }
                }
            }
            waitForIdle()
            onNodeWithContentDescription("Show transfers")
                .assertIsDisplayed()
            capture("island-transfers-02-show-pill-light")
            setContent { }
        }
    }
}
