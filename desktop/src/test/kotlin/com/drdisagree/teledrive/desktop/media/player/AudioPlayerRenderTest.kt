package com.drdisagree.teledrive.desktop.media.player

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.core.media.MediaPart
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.desktop.media.player.audio.AudioQueueItem
import com.drdisagree.teledrive.core.telegram.TelegramCredentials
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import java.io.File
import java.nio.file.Files
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

/**
 * Field-test problem 20 render gate: the audio bottom bar at
 * his 1920x1080 window and at narrow widths. The transport
 * controls must sit in one row inside the bar, play must be the
 * 36 dp circle, nothing may overlap, and nothing may be cut off
 * at the window edge. Engine playback is not under test (mpv
 * disabled); the face layout is.
 */
@OptIn(ExperimentalTestApi::class)
class AudioPlayerRenderTest {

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
            arrayOf(
                com.drdisagree.teledrive.domain.repository
                    .FileRepository::class.java
            )
        ) { _, method, _ ->
            when (method.name) {
                "observeFile" -> kotlinx.coroutines.flow.flowOf(null)
                else -> null
            }
        } as com.drdisagree.teledrive.domain.repository.FileRepository
        startKoin {
            allowOverride(true)
            modules(module {
                single<AppStoragePaths> { paths }
                single<ThumbnailStore> { thumbnails }
                single<SettingsRepository> { settings }
                single<com.drdisagree.teledrive.domain.repository
                    .FileRepository> { files }
            })
        }
    }

    private fun assertBarFits(width: Int, height: Int) {
        runDesktopComposeUiTest(width = width, height = height) {
            setContent {
                MaterialTheme {
                    MpvAudioPlayer(
                        fileId = "song-1",
                        title = "Bruno Mars - Grenade.mp3",
                        queueItems = listOf(
                            AudioQueueItem("song-1", "Bruno Mars - Grenade.mp3", 222_000)
                        ),
                        startIndex = 0
                    )
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithContentDescription("Play or pause")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            fun bounds(description: String): Rect =
                onNodeWithContentDescription(description)
                    .fetchSemanticsNode().boundsInRoot

            val play = bounds("Play or pause")
            val previous = bounds("Previous")
            val next = bounds("Next")
            val lyrics = bounds("Lyrics")

            // Play is the one 44 dp filled circle (density 1 in
            // the offscreen scene; 2.1.3 roomier controls).
            assertTrue(
                "play size ${play.width}x${play.height} at ${width}x$height",
                abs(play.width - 44f) <= 2f && abs(play.height - 44f) <= 2f
            )
            // One transport row: centres aligned, ordered, disjoint.
            assertTrue(abs(previous.center.y - play.center.y) <= 2f)
            assertTrue(abs(next.center.y - play.center.y) <= 2f)
            assertTrue(previous.right <= play.left)
            assertTrue(play.right <= next.left)
            // Inside the window, inside the bottom bar.
            for (rect in listOf(play, previous, next, lyrics)) {
                assertTrue("left ${rect.left}", rect.left >= 0f)
                assertTrue("right ${rect.right} > $width", rect.right <= width + 1f)
                assertTrue("bottom ${rect.bottom} > $height", rect.bottom <= height + 1f)
                assertTrue(
                    "bar top ${rect.top} above ${height - 88}",
                    rect.top >= height - 88f - 1f
                )
            }
            // Lyrics utility does not overlap the transport.
            assertTrue(lyrics.left >= next.right)
            setContent { }
        }
    }

    @Test
    fun `bottom bar fits at his window size and narrow widths`() {
        System.setProperty("teledrive.disableMpv", "true")
        val root = Files.createTempDirectory("audio-render-test").toFile()
        startFakes(root)
        assertBarFits(width = 1920, height = 1080)
        // Short windows: the art card must not squeeze the bar
        // or push play/pause out of sight (problem 9).
        assertBarFits(width = 1280, height = 480)
        assertBarFits(width = 900, height = 700)
        assertBarFits(width = 480, height = 600)
        // 480 px minimum window at 150% interface scale.
        assertBarFits(width = 320, height = 600)
        root.deleteRecursively()
    }

    /**
     * The 2.1.5 screenshots as a render gate: at his window the
     * panel opens by default, its Queue|Lyrics pill sits fully
     * below the reserved 64 dp header region, the artwork card
     * never touches the panel or the bar, and the panel is a
     * real region beside the stage — nothing overlays anything.
     */
    @Test
    fun `panel pill and artwork never overlap header panel or bar`() {
        System.setProperty("teledrive.disableMpv", "true")
        val root = Files.createTempDirectory("audio-face-render-test").toFile()
        startFakes(root)
        runDesktopComposeUiTest(width = 1920, height = 1080) {
            setContent {
                MaterialTheme {
                    MpvAudioPlayer(
                        fileId = "face-song",
                        title = "Face Song.mp3",
                        queueItems = listOf(
                            AudioQueueItem("face-song", "Face Song.mp3", 200_000)
                        ),
                        startIndex = 0
                    )
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithContentDescription("Play or pause")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            fun bounds(description: String): Rect =
                onNodeWithContentDescription(description)
                    .fetchSemanticsNode().boundsInRoot
            val pill = onNodeWithText("Lyrics").fetchSemanticsNode().boundsInRoot
            val panel = bounds("Lyrics and queue panel")
            val artwork = bounds("Album artwork")
            val play = bounds("Play or pause")
            // Pill fully below the reserved header region and
            // inside the panel region.
            assertTrue("pill top ${pill.top}", pill.top >= 64f)
            assertTrue(pill.left >= panel.left && pill.right <= panel.right)
            assertTrue(pill.top >= panel.top && pill.bottom <= panel.bottom)
            // Panel is the right region: 400 dp, header-bottom to
            // bar-top, opaque surface of its own.
            assertTrue("panel width ${panel.width}", abs(panel.width - 400f) <= 2f)
            assertTrue("panel top ${panel.top}", abs(panel.top - 64f) <= 2f)
            // Bar is 98 dp since AUD-1 (88 + the 10 dp gap he
            // asked for between seek slider and play/pause row);
            // the panel ends exactly at the bar's top.
            assertTrue(
                "panel bottom ${panel.bottom}",
                abs(panel.bottom - (1080f - 98f)) <= 2f
            )
            // Artwork card: PC-sized, clear of panel, header, bar.
            assertTrue(
                "artwork ${artwork.width}x${artwork.height}",
                artwork.width in 380f..420f &&
                    abs(artwork.width - artwork.height) <= 2f
            )
            assertTrue(artwork.top >= 64f)
            assertTrue(artwork.right <= panel.left)
            assertTrue(artwork.bottom <= 1080f - 88f)
            assertTrue(play.top >= panel.bottom - 1f)
            setContent { }
        }
        root.deleteRecursively()
    }

    /**
     * Header identity: the shell header reads the same
     * session.currentItem the player plays (AudioFaceIdentity),
     * so advancing the queue renames the header in the same
     * recomposition — the stuck "DAN DA DAN" title cannot recur.
     */
    @Test
    fun `header title follows the playing song after next`() {
        System.setProperty("teledrive.disableMpv", "true")
        val root = Files.createTempDirectory("audio-header-test").toFile()
        startFakes(root)
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent {
                MaterialTheme {
                    val service =
                        com.drdisagree.teledrive.desktop.media.player.audio
                            .AudioPlaybackService.instance
                    val session by service.session.collectAsState()
                    Column {
                        Text(
                            "HEADER:" + AudioFaceIdentity.headerTitle(
                                entryName = null,
                                openedName = "Opened Song.mp3",
                                isAudioPage = true,
                                currentItemTitle = session.currentItem?.title
                            )
                        )
                        MpvAudioPlayer(
                            fileId = "header-a",
                            title = "Opened Song.mp3",
                            queueItems = listOf(
                                AudioQueueItem("header-a", "Opened Song.mp3", 100_000),
                                AudioQueueItem("header-b", "Next Song.mp3", 100_000)
                            ),
                            startIndex = 0
                        )
                    }
                }
            }
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithContentDescription("Next")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("HEADER:Opened Song.mp3").assertExists()
            onNodeWithContentDescription("Next").performClick()
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithContentDescription("Next Song.mp3")
                    .fetchSemanticsNodes().isNotEmpty() ||
                    runCatching {
                        onNodeWithText("HEADER:Next Song.mp3")
                            .fetchSemanticsNode()
                    }.isSuccess
            }
            onNodeWithText("HEADER:Next Song.mp3").assertExists()
            setContent { }
        }
        root.deleteRecursively()
    }
}
