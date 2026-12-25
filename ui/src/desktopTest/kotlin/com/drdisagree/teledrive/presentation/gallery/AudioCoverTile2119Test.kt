package com.drdisagree.teledrive.presentation.gallery

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.LocalImageLoader
import androidx.compose.runtime.CompositionLocalProvider
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.memory.MemoryCache
import com.drdisagree.teledrive.core.media.ThumbnailModel
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.presentation.components.FileThumbnail
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO
import okio.Buffer
import okio.FileSystem
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Audio cards show embedded covers (2.1.19): a song with
 * cover art paints the cover in grid/list tiles, a song
 * truly without one keeps the generic icon. The loader
 * here carries the same hard memory-cache budget shape as
 * production; screenshot lands in ui/build/audio-cover-proof.
 */
@OptIn(ExperimentalTestApi::class)
class AudioCoverTile2119Test {

    private fun song(id: String, name: String) = DriveFile(
        id = id, folderId = null, name = name,
        sizeBytes = 4096L, mimeType = "audio/mpeg",
        category = FileCategory.AUDIO,
        localPath = "/tmp/$name", contentHash = null,
        chatId = -1001L, messageId = 11L,
        remoteFileId = "rf-$id", remoteUniqueId = "ru-$id",
        backupState = BackupState.BACKED_UP,
        isHidden = false, isArchived = false,
        isFavorite = false, isEncrypted = false,
        width = null, height = null, durationMs = 180_000L,
        trashedAt = null, createdAt = 1L, modifiedAt = 1L,
        addedAt = 1L
    )

    private fun coverPng(): ByteArray {
        val image = BufferedImage(
            96, 96, BufferedImage.TYPE_INT_RGB
        )
        for (x in 0 until 96) for (y in 0 until 96) {
            image.setRGB(x, y, 0xC81E1E)
        }
        return ByteArrayOutputStream().also {
            ImageIO.write(image, "png", it)
        }.toByteArray()
    }

    @Test
    fun audioTilePaintsCoverAndCoverlessKeepsIcon() {
        val cover = coverPng()
        runDesktopComposeUiTest(width = 480, height = 240) {
            val loader = ImageLoader.Builder(
                coil3.PlatformContext.INSTANCE
            )
                    .memoryCache {
                        MemoryCache.Builder()
                            .maxSizeBytes(8L * 1024 * 1024)
                            .build()
                    }
                    .components {
                        add(
                            Fetcher.Factory<ThumbnailModel> {
                                    model, _, _ ->
                                Fetcher {
                                    if (model.fileId ==
                                        "song-cover"
                                    ) {
                                        SourceFetchResult(
                                            source = ImageSource(
                                                source = Buffer()
                                                    .write(cover),
                                                fileSystem =
                                                    FileSystem.SYSTEM
                                            ),
                                            mimeType = "image/png",
                                            dataSource =
                                                DataSource.DISK
                                        ) as FetchResult
                                    } else {
                                        null
                                    }
                                }
                            }
                        )
                    }
                    .build()
            setContent {
              CompositionLocalProvider(
                LocalImageLoader provides loader
              ) {
                MaterialTheme(colorScheme = lightColorScheme()) {
                    Row {
                        FileThumbnail(
                            file = song(
                                "song-cover", "with-cover.mp3"
                            ),
                            modifier = Modifier.size(200.dp)
                        )
                        FileThumbnail(
                            file = song(
                                "song-plain", "no-cover.opus"
                            ),
                            modifier = Modifier.size(200.dp)
                        )
                    }
                }
              }
            }
            waitForIdle()
            waitUntil(timeoutMillis = 10_000) {
                val pixels = onRoot().captureToImage()
                    .toPixelMap()
                val c = pixels[100, 100]
                c.red > 0.6f && c.green < 0.3f
            }
            val image = onRoot().captureToImage()
            val pixels = image.toPixelMap()
            val coverCentre = pixels[100, 100]
            assertTrue(
                "cover painted: $coverCentre",
                coverCentre.red > 0.6f &&
                    coverCentre.green < 0.3f
            )
            val plainCentre = pixels[300, 100]
            assertTrue(
                "coverless tile is not the cover: $plainCentre",
                !(plainCentre.red > 0.6f &&
                    plainCentre.green < 0.3f)
            )
            val dir = File("build/audio-cover-proof")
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
                File(dir, "08-audio-cover-tiles.png")
            )
        }
    }
}
