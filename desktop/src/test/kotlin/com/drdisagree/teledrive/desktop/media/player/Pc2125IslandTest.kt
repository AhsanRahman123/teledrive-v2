package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.media.MediaPart
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.core.telegram.TelegramCredentials
import com.drdisagree.teledrive.desktop.media.player.audio.AudioPlaybackService
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.domain.model.TransferWidgetSnapshot
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.presentation.transfers.IslandTransferCard
import com.drdisagree.teledrive.presentation.transfers.IslandTransfersReturn
import com.drdisagree.teledrive.presentation.transfers.TransferStripSummary
import java.io.File
import java.lang.reflect.Proxy
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import uk.co.caprica.vlcj.player.base.MediaPlayer

/**
 * 2.1.25 island interactivity parity (vc270 class on PC):
 * every island control clicked for real — pill expand/
 * collapse, tabs, transport, seek, volume, sleep countdown,
 * hide + way back, stop, transfer ring/speed/tick, click to
 * Transfers — at wide and narrow widths, dark and light,
 * with screenshots in build/pc2125-screenshots.
 */
@OptIn(ExperimentalTestApi::class)
class Pc2125IslandTest {

    @After
    fun tearDown() {
        runCatching { AudioPlaybackService.instance.stop() }
        runCatching { BackgroundPlayback.stopParked() }
        IslandTransfersReturn.handler.value = null
        stopKoin()
    }

    private val snapshot = MutableStateFlow(
        TransferWidgetSnapshot(
            activeCount = 3, runningCount = 2, queuedCount = 1,
            completedCount = 5, uploadingCount = 2,
            transferredBytes = 420_000_000,
            totalBytes = 1_000_000_000,
            speedBytesPerSecond = 12_000_000,
            uploadSpeedBytesPerSecond = 12_000_000,
            speedFreshUntilMs = Long.MAX_VALUE / 2,
            movingUploadingCount = 2
        )
    )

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
        val prefs = MutableStateFlow(UserPreferences())
        val settings = object : SettingsRepository {
            override val preferences: Flow<UserPreferences> = prefs
            override suspend fun update(
                transform: (UserPreferences) -> UserPreferences
            ) {
                prefs.value = transform(prefs.value)
            }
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
        val transfers = Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(TransferRepository::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "observeWidgetSnapshot" -> snapshot
                "observeSection" -> MutableStateFlow(emptyList<Any>())
                else -> when (method.returnType) {
                    java.lang.Boolean.TYPE -> false
                    Integer.TYPE -> 0
                    java.lang.Long.TYPE -> 0L
                    else -> null
                }
            }
        } as TransferRepository
        startKoin {
            allowOverride(true)
            modules(module {
                single<AppStoragePaths> { paths }
                single<ThumbnailStore> { thumbnails }
                single<SettingsRepository> { settings }
                single<TransferRepository> { transfers }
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
        val dir = File("build/pc2125-screenshots").apply { mkdirs() }
        File(dir, "$name.png").writeBytes(out.toByteArray())
    }

    @Composable
    private fun Host(dark: Boolean, mediaActive: Boolean = true) {
        MaterialTheme(
            colorScheme = if (dark) darkColorScheme()
            else lightColorScheme()
        ) {
            Column(
                Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                IslandHost(mediaActive = mediaActive) {
                    MiniVideoPlayer()
                    MiniAudioPlayer()
                }
                Text(
                    "Files header",
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }

    private fun playThree() {
        System.setProperty("teledrive.disableMpv", "true")
        AudioPlaybackService.instance.playQueue(
            listOf(
                AudioQueueItem(
                    "song-a",
                    "First song with a long title that must " +
                        "ellipsize and never squeeze controls.mp3",
                    364_000
                ),
                AudioQueueItem("song-b", "Second song.mp3", 200_000),
                AudioQueueItem("song-c", "Third song.mp3", 180_000)
            ),
            0
        )
    }

    @Test
    fun `inactive island takes no strip above the header`() {
        val root = Files.createTempDirectory("pc2125-idle").toFile()
        startFakes(root)
        runDesktopComposeUiTest(width = 900, height = 300) {
            setContent { Host(dark = true, mediaActive = false) }
            waitForIdle()
            val header = onNodeWithText("Files header")
                .fetchSemanticsNode().boundsInRoot
            assertTrue(
                "header pushed down by empty island: $header",
                header.top < 20f
            )
            capture("island-00-inactive-dark")
            setContent { }
        }
        root.deleteRecursively()
    }

    @Test
    fun `audio island every control clicks wide and narrow`() {
        val root = Files.createTempDirectory("pc2125-audio").toFile()
        startFakes(root)
        playThree()
        val service = AudioPlaybackService.instance
        service.setSleepTimer(SleepTimer.Minutes(5))
        runDesktopComposeUiTest(width = 1100, height = 420) {
            setContent { Host(dark = true) }
            waitForIdle()
            // Pill: one merged click target, sleep countdown.
            onNodeWithContentDescription("Expand island")
                .assertHasClickAction()
            onNodeWithText("Sleep in 5:00", substring = true)
                .assertIsDisplayed()
            capture("island-audio-01-pill-dark")
            // Tabs live: transfers percent on the tab.
            onNodeWithText("Transfers · 42%").assertIsDisplayed()
            onNodeWithText("Media").assertIsSelected()
            onNodeWithText("Transfers · 42%").performClick()
            waitForIdle()
            onNodeWithText("Transfers · 42%").assertIsSelected()
            onNodeWithContentDescription("Transfer progress 42%")
                .assertIsDisplayed()
            capture("island-audio-02-transfers-tab-dark")
            onNodeWithText("Media").performClick()
            waitForIdle()
            // Expand, transport, seek, volume.
            onNodeWithContentDescription("Expand island")
                .performClick()
            waitForIdle()
            capture("island-audio-03-card-dark")
            onNodeWithContentDescription("Next").performClick()
            waitForIdle()
            assertEquals(1, service.session.value.currentIndex)
            onNodeWithContentDescription("Previous").performClick()
            waitForIdle()
            assertEquals(0, service.session.value.currentIndex)
            onNodeWithContentDescription("Play or pause")
                .performClick()
            waitForIdle()
            onNodeWithContentDescription("Seek").performClick()
            onNodeWithContentDescription("Volume").performClick()
            waitForIdle()
            capture("island-audio-04-seek-volume-dark")
            // Collapse back to pill, expand again.
            onNodeWithContentDescription("Collapse island")
                .performClick()
            waitForIdle()
            onNodeWithContentDescription("Expand island")
                .assertIsDisplayed()
            onNodeWithContentDescription("Expand island")
                .performClick()
            waitForIdle()
            // Hide (x-class): playback continues, pill way back.
            onNodeWithContentDescription("Hide mini player")
                .performClick()
            waitForIdle()
            onNodeWithText("Now Playing").assertIsDisplayed()
            assertTrue(service.session.value.hasSession)
            capture("island-audio-05-hidden-dark")
            onNodeWithContentDescription("Now playing")
                .performClick()
            waitForIdle()
            onNodeWithContentDescription("Expand island")
                .assertIsDisplayed()
            setContent { }
        }
        // Narrow (interface-scale class): nothing clipped.
        runDesktopComposeUiTest(width = 360, height = 520) {
            setContent { Host(dark = false) }
            waitForIdle()
            onNodeWithContentDescription("Expand island")
                .performClick()
            waitForIdle()
            for (label in listOf(
                "Previous", "Play or pause", "Next",
                "Open the player", "Collapse island",
                "Hide mini player", "Stop playback",
                "Seek", "Volume"
            )) {
                val node = onNodeWithContentDescription(label)
                node.assertIsDisplayed()
                val bounds = node.fetchSemanticsNode().boundsInRoot
                assertTrue(
                    "$label clipped at narrow width: $bounds",
                    bounds.left >= 0f && bounds.right <= 360f &&
                        bounds.width > 0f
                )
            }
            capture("island-audio-06-card-light-narrow")
            // Stop ends the session, island gone.
            onNodeWithContentDescription("Stop playback")
                .performClick()
            waitForIdle()
            assertTrue(!service.session.value.hasSession)
            setContent { }
        }
        root.deleteRecursively()
    }

    @Test
    fun `transfer card ring speed detail click doors`() {
        val opened = AtomicInteger(0)
        val hiddenChanges = mutableListOf<Boolean>()
        val running = TransferStripSummary(
            activeCount = 3, pausedCount = 0, runningCount = 2,
            uploadingCount = 2, downloadingCount = 0,
            transferredBytes = 420_000_000,
            totalBytes = 1_000_000_000,
            speedBytesPerSecond = 12_000_000,
            completedCount = 5,
            movingCount = 2, movingUploadingCount = 2
        )
        runDesktopComposeUiTest(width = 640, height = 300) {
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
                            onHiddenChange = { hiddenChanges += it },
                            onOpenTransfers = {
                                opened.incrementAndGet()
                            }
                        )
                    }
                }
            }
            waitForIdle()
            // Headline said once, detail carries done/left/speed.
            assertEquals(
                1,
                onAllNodesWithText("2 running · 1 waiting")
                    .fetchSemanticsNodes().size
            )
            onNodeWithText("5 of 8", substring = true)
                .assertIsDisplayed()
            onNodeWithText("/s", substring = true)
                .assertIsDisplayed()
            onNodeWithContentDescription("Transfer progress 42%")
                .assertIsDisplayed()
            capture("island-transfers-01-ring-dark")
            // Hide click must not also open Transfers.
            onNodeWithContentDescription("Hide transfers")
                .performClick()
            waitForIdle()
            assertEquals(listOf(true), hiddenChanges)
            assertEquals(0, opened.get())
            // Card click opens Transfers once.
            onNodeWithContentDescription("Open transfers")
                .assertHasClickAction()
                .performClick()
            waitForIdle()
            assertEquals(1, opened.get())
            setContent { }
        }
        // Done tick + show pill way back.
        val done = running.copy(
            activeCount = 0, runningCount = 0,
            transferredBytes = 1_000_000_000,
            speedBytesPerSecond = 0
        )
        runDesktopComposeUiTest(width = 640, height = 300) {
            setContent {
                MaterialTheme(colorScheme = lightColorScheme()) {
                    Box(
                        Modifier.fillMaxSize().background(
                            MaterialTheme.colorScheme.background
                        ).padding(16.dp)
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            IslandTransferCard(
                                summary = done,
                                hidden = false,
                                onHiddenChange = {
                                    hiddenChanges += it
                                },
                                onOpenTransfers = {
                                    opened.incrementAndGet()
                                }
                            )
                            IslandTransferCard(
                                summary = running,
                                hidden = true,
                                onHiddenChange = {
                                    hiddenChanges += it
                                },
                                onOpenTransfers = {}
                            )
                        }
                    }
                }
            }
            waitForIdle()
            onNodeWithContentDescription("Transfers done")
                .assertIsDisplayed()
            capture("island-transfers-02-done-show-light")
            onNodeWithContentDescription("Show transfers")
                .assertHasClickAction()
                .performClick()
            waitForIdle()
            assertEquals(false, hiddenChanges.last())
            setContent { }
        }
    }

    /** Fake parked VLC player: records transport/volume. */
    private class FakeVideo {
        var playing = true
        var positionMs = 30_000L
        var durationMs = 120_000L
        var volume = 80
        var seeks = mutableListOf<Long>()
        var toggles = 0

        private fun proxy(iface: Class<*>): Any =
            Proxy.newProxyInstance(
                javaClass.classLoader, arrayOf(iface)
            ) { _, method, args ->
                when (method.name) {
                    "isPlaying" -> playing
                    "time" -> positionMs
                    "length" -> durationMs
                    "volume" -> volume
                    "setVolume" -> {
                        volume = args[0] as Int; null
                    }
                    "setTime" -> {
                        positionMs = args[0] as Long
                        seeks += positionMs; null
                    }
                    "pause" -> { playing = false; toggles++; null }
                    "play" -> { playing = true; toggles++; null }
                    "submit" -> {
                        (args[0] as Runnable).run(); null
                    }
                    "status", "controls", "audio" ->
                        proxy(method.returnType)
                    "hashCode" -> System.identityHashCode(this)
                    "equals" -> false
                    "toString" -> "FakeVideoPlayer"
                    else -> when (method.returnType) {
                        java.lang.Boolean.TYPE -> false
                        Integer.TYPE -> 0
                        java.lang.Long.TYPE -> 0L
                        java.lang.Float.TYPE -> 0f
                        java.lang.Double.TYPE -> 0.0
                        else -> if (method.returnType.isInterface) {
                            proxy(method.returnType)
                        } else {
                            null
                        }
                    }
                }
            }

        val player: MediaPlayer =
            proxy(MediaPlayer::class.java) as MediaPlayer
    }

    @Test
    fun `video island live card volume return hide stop`() {
        val root = Files.createTempDirectory("pc2125-video").toFile()
        startFakes(root)
        val fake = FakeVideo()
        val returned = mutableListOf<String>()
        BackgroundPlayback.returnHandler.value =
            BackgroundVideoReturn { returned += it }
        BackgroundPlayback.park(
            fake.player, null,
            "A very long video title that must ellipsize " +
                "without squeezing the island controls.mp4",
            "video-2125"
        )
        runDesktopComposeUiTest(width = 900, height = 640) {
            setContent { Host(dark = true) }
            waitForIdle()
            onNodeWithContentDescription("Expand island")
                .assertHasClickAction()
            capture("island-video-01-pill-dark")
            onNodeWithContentDescription("Expand island")
                .performClick()
            waitForIdle()
            // Live card: seek + volume + return doors.
            onNodeWithContentDescription("Seek").assertIsDisplayed()
            onNodeWithContentDescription("Volume")
                .assertIsDisplayed()
            capture("island-video-02-card-dark")
            onNodeWithContentDescription(
                "Play or pause background video"
            ).performClick()
            waitForIdle()
            assertTrue(fake.toggles >= 1)
            onNodeWithContentDescription("Seek").performClick()
            waitForIdle()
            assertTrue("seek reached player", fake.seeks.isNotEmpty())
            onNodeWithContentDescription("Volume").performClick()
            waitForIdle()
            assertTrue(
                "volume reached player: ${fake.volume}",
                fake.volume != 80
            )
            // Title click returns to the full player.
            onNodeWithContentDescription(
                "Return to full video player"
            ).assertIsDisplayed()
            onNodeWithText("A very long video", substring = true)
                .performClick()
            waitForIdle()
            assertEquals(listOf("video-2125"), returned)
            // Collapse, expand, hide + way back.
            onNodeWithContentDescription("Collapse island")
                .performClick()
            waitForIdle()
            onNodeWithContentDescription("Expand island")
                .performClick()
            waitForIdle()
            onNodeWithContentDescription("Hide mini player")
                .performClick()
            waitForIdle()
            onNodeWithText("Now Playing").assertIsDisplayed()
            capture("island-video-03-hidden-dark")
            onNodeWithContentDescription("Now playing video")
                .performClick()
            waitForIdle()
            onNodeWithContentDescription("Expand island")
                .assertIsDisplayed()
            // Stop ends it.
            onNodeWithContentDescription("Expand island")
                .performClick()
            waitForIdle()
            onNodeWithContentDescription("Stop background video")
                .performClick()
            waitForIdle()
            assertTrue(BackgroundPlayback.state.value == null)
            setContent { }
        }
        BackgroundPlayback.returnHandler.value = null
        root.deleteRecursively()
    }

    @Test
    fun `video island narrow nothing clipped`() {
        val root = Files.createTempDirectory("pc2125-vn").toFile()
        startFakes(root)
        val fake = FakeVideo()
        BackgroundPlayback.returnHandler.value =
            BackgroundVideoReturn { }
        BackgroundPlayback.park(
            fake.player, null, "Narrow video.mp4", "video-narrow"
        )
        runDesktopComposeUiTest(width = 360, height = 640) {
            setContent { Host(dark = false) }
            waitForIdle()
            onNodeWithContentDescription("Expand island")
                .performClick()
            waitForIdle()
            for (label in listOf(
                "Play or pause background video",
                "Return to full video player",
                "Collapse island", "Hide mini player",
                "Stop background video", "Seek", "Volume"
            )) {
                val node = onNodeWithContentDescription(label)
                node.assertIsDisplayed()
                val bounds = node.fetchSemanticsNode().boundsInRoot
                assertTrue(
                    "$label clipped narrow: $bounds",
                    bounds.left >= 0f && bounds.right <= 360f &&
                        bounds.width > 0f
                )
            }
            capture("island-video-04-card-light-narrow")
            setContent { }
        }
        BackgroundPlayback.stopParked()
        BackgroundPlayback.returnHandler.value = null
        root.deleteRecursively()
    }
}
