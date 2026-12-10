package com.drdisagree.teledrive.desktop.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.lifecycle.SavedStateHandle
import com.drdisagree.teledrive.core.files.AppStoragePaths
import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.desktop.di.desktopModule
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.repository.FileRepository
import com.drdisagree.teledrive.domain.repository.SettingsRepository
import com.drdisagree.teledrive.domain.repository.TransferRepository
import com.drdisagree.teledrive.domain.repository.TrashRepository
import com.drdisagree.teledrive.presentation.platform.LocalUrlOpener
import com.drdisagree.teledrive.presentation.platform.UrlOpener
import com.drdisagree.teledrive.presentation.preview.PreviewContentResolver
import com.drdisagree.teledrive.presentation.preview.PreviewViewModel
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

/**
 * Proof gate for the 2026-12-10 "nothing opens" failure: every viewer
 * open crashed resolving ArchiveExtractionQueue from Koin. This test
 * opens each file type through the REAL desktop DI graph and the real
 * DesktopPreviewScreen over a real (temp) catalogue with real local
 * files, and asserts the viewer composes showing the file. It fails
 * on the shipped graph and must never be weakened.
 */
@OptIn(ExperimentalTestApi::class)
class ViewerOpenRenderTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        stopKoin()
    }

    private data class Fixture(
        val id: String,
        val name: String,
        val mime: String,
        val category: FileCategory,
        val localFile: File
    )

    private fun seed(root: File): List<Fixture> {
        val media = File(root, "media").apply { mkdirs() }
        fun write(name: String, bytes: ByteArray): File =
            File(media, name).apply { writeBytes(bytes) }

        val png = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8Xw8AAwMCAO+ip1sAAAAASUVORK5CYII="
        )
        val pdf = (
            "%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n" +
                "2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n" +
                "3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 200 200]>>endobj\n" +
                "trailer<</Root 1 0 R>>\n%%EOF"
            ).toByteArray()
        val zipFile = File(media, "bundle.zip")
        ZipOutputStream(zipFile.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("inside.txt"))
            zip.write("hello from inside".toByteArray())
            zip.closeEntry()
        }
        return listOf(
            Fixture("f-video", "movie.mp4", "video/mp4", FileCategory.VIDEO, write("movie.mp4", ByteArray(1024))),
            Fixture("f-audio", "song.mp3", "audio/mpeg", FileCategory.AUDIO, write("song.mp3", ByteArray(1024))),
            Fixture("f-image", "photo.png", "image/png", FileCategory.IMAGE, write("photo.png", png)),
            Fixture("f-pdf", "report.pdf", "application/pdf", FileCategory.DOCUMENT, write("report.pdf", pdf)),
            Fixture("f-txt", "notes.txt", "text/plain", FileCategory.DOCUMENT, write("notes.txt", "plain notes".toByteArray())),
            Fixture(
                "f-html", "page.html", "text/html", FileCategory.DOCUMENT,
                write("page.html", "<html><body><p>hello</p></body></html>".toByteArray())
            ),
            Fixture("f-zip", "bundle.zip", "application/zip", FileCategory.ARCHIVE, zipFile)
        )
    }

    @Test
    fun everyViewerTypeOpensThroughRealGraph() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        val root = Files.createTempDirectory("teledrive-viewer-test").toFile()
        val fixtures = seed(root)
        val fakePaths = object : AppStoragePaths {
            override val filesDir: File = File(root, "files").apply { mkdirs() }
            override val cacheDir: File = File(root, "cache").apply { mkdirs() }
            override val externalCacheDir: File? = null
            override val externalStorageRoot: File? = null
        }
        val koin = startKoin {
            allowOverride(true)
            modules(desktopModule, module { single<AppStoragePaths> { fakePaths } })
        }.koin
        runBlocking {
            val dao = koin.get<FileDao>()
            fixtures.forEach { fixture ->
                dao.upsert(
                    FileEntity(
                        id = fixture.id,
                        folderId = null,
                        name = fixture.name,
                        sizeBytes = fixture.localFile.length(),
                        mimeType = fixture.mime,
                        category = fixture.category,
                        localPath = fixture.localFile.absolutePath,
                        contentHash = null,
                        chatId = null,
                        messageId = null,
                        remoteFileId = null,
                        remoteUniqueId = null,
                        backupState = BackupState.NONE,
                        createdAt = 1L,
                        modifiedAt = 1L,
                        addedAt = 1L
                    )
                )
            }
        }
        fixtures.forEach { fixture ->
            val viewModel = PreviewViewModel(
                savedStateHandle = SavedStateHandle(mapOf("fileId" to fixture.id)),
                fileRepository = koin.get<FileRepository>(),
                trashRepository = koin.get<TrashRepository>(),
                transferRepository = koin.get<TransferRepository>(),
                settingsRepository = koin.get<SettingsRepository>(),
                contentResolver = koin.get<PreviewContentResolver>()
            )
            println("ViewerOpenRenderTest opening ${fixture.name}")
            runDesktopComposeUiTest(width = 1280, height = 800) {
                setContent {
                    MaterialTheme {
                        ProvideDesktopPlatformActions {
                            DesktopPreviewScreen(onBack = {}, viewModel = viewModel)
                        }
                    }
                }
                // Bounded wait instead of waitForIdle: player panes keep
                // perpetual work (mpv loop, spinners) and never go idle.
                waitUntil(timeoutMillis = 15_000) {
                    onAllNodesWithText(fixture.name, substring = true)
                        .fetchSemanticsNodes().isNotEmpty()
                }
                onNodeWithText(fixture.name, substring = true).assertExists()
                setContent { }
            }
            println("ViewerOpenRenderTest opened ${fixture.name}")
        }
        root.deleteRecursively()
    }
}
