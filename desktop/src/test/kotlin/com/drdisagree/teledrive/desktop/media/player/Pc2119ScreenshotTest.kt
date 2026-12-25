package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.media.MediaPart
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.core.telegram.TelegramCredentials
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

/**
 * 2.1.19 screenshot matrix: Now Playing + lyrics panel + queue
 * panel at PC sizes, light/dark, long titles; mini bar. PNGs land
 * in build/pc2119-screenshots for the delivery gate to look at.
 */
@OptIn(ExperimentalTestApi::class)
class Pc2119ScreenshotTest {

    @After
    fun tearDown() {
        stopKoin()
    }

    private fun startFakes(root: File) {
        val paths = object : AppStoragePaths {
            override val filesDir: File = File(root, "files").apply { mkdirs() }
            override val cacheDir: File = File(root, "cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot: File? = null
        }
        val thumbnails = object : ThumbnailStore {
            override suspend fun thumbnailBytes(fileId: String): ByteArray? = null
            override suspend fun uploadThumbnailFile(fileId: String): File? = null
            override suspend fun storeFromDecrypted(fileId: String, plain: File) {}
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
            override suspend fun getTelegramCredentials(): TelegramCredentials? = null
            override suspend fun setTelegramCredentials(
                credentials: TelegramCredentials
            ) {}
            override suspend fun hasStoredTelegramCredentials(): Boolean = false
            override suspend fun exportSettingsBackup(): String = ""
            override suspend fun importSettingsBackup(json: String): Boolean = false
            override suspend fun clearTelegramCredentials() {}
        }
        val files = java.lang.reflect.Proxy.newProxyInstance(
            javaClass.classLoader,
            arrayOf(FileRepository::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "observeFile" -> flowOf(null)
                else -> null
            }
        } as FileRepository
        startKoin {
            allowOverride(true)
            modules(module {
                single<AppStoragePaths> { paths }
                single<ThumbnailStore> { thumbnails }
                single<SettingsRepository> { settings }
                single<FileRepository> { files }
            })
        }
    }

    private val queue = listOf(
        AudioQueueItem(
            "song-1",
            "Tame Impala - Dracula (feat. JENNIE) (Official Audio) " +
                "with a very long title that must never clip controls.mp3",
            222_000
        ),
        AudioQueueItem("song-2", "JENNIE - Filter.mp3", 180_000),
        AudioQueueItem("song-3", "Doja Cat - Boss Bitch.mp3", 200_000)
    )

    private fun shot(
        name: String,
        width: Int,
        height: Int,
        dark: Boolean,
        mini: Boolean = false
    ) {
        runDesktopComposeUiTest(width = width, height = height) {
            setContent {
                MaterialTheme(
                    colorScheme = if (dark) darkColorScheme()
                    else lightColorScheme()
                ) {
                    if (mini) {
                        androidx.compose.foundation.layout.Box(
                            androidx.compose.ui.Modifier
                                .androidx.compose.foundation.layout
                                .fillMaxSize()
                                .androidx.compose.foundation.background(
                                    MaterialTheme.colorScheme.background
                                )
                        ) {
                            MiniAudioPlayer()
                        }
                    } else {
                        MpvAudioPlayer(
                            fileId = "song-1",
                            title = queue.first().title,
                            queueItems = queue,
                            startIndex = 0
                        )
                    }
                }
            }
            waitForIdle()
            Thread.sleep(300)
            waitForIdle()
            if (!mini) {
                // Heart present; transport present (never auto-hide).
                assertTrue(
                    onAllNodesWithContentDescription("Add to favourites")
                        .fetchSemanticsNodes().isNotEmpty() ||
                        onAllNodesWithContentDescription(
                            "Remove from favourites"
                        ).fetchSemanticsNodes().isNotEmpty()
                )
                assertTrue(
                    onAllNodesWithContentDescription("Play or pause")
                        .fetchSemanticsNodes().isNotEmpty()
                )
            }
            val dir = File("build/pc2119-screenshots").apply { mkdirs() }
            val bitmap = onRoot().captureToImage()
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.readPixels(pixels)
            val image = java.awt.image.BufferedImage(
                bitmap.width, bitmap.height,
                java.awt.image.BufferedImage.TYPE_INT_ARGB
            )
            image.setRGB(0, 0, bitmap.width, bitmap.height, pixels, 0, bitmap.width)
            val out = java.io.ByteArrayOutputStream()
            check(javax.imageio.ImageIO.write(image, "png", out)) {
                "PNG encode failed for $name"
            }
            File(dir, "$name.png").writeBytes(out.toByteArray())
            setContent { }
        }
    }

    @Test
    fun `screenshot matrix light dark wide narrow mini`() {
        System.setProperty("teledrive.disableMpv", "true")
        val root = Files.createTempDirectory("pc2119-shots").toFile()
        startFakes(root)
        shot("now-playing-dark-1920x1080", 1920, 1080, dark = true)
        shot("now-playing-light-1920x1080", 1920, 1080, dark = false)
        shot("now-playing-dark-900x700", 900, 700, dark = true)
        shot("now-playing-light-480x600", 480, 600, dark = false)
        shot("mini-dark-1280x200", 1280, 200, dark = true, mini = true)
        shot("mini-light-700x200", 700, 200, dark = false, mini = true)
        root.deleteRecursively()
    }
}
