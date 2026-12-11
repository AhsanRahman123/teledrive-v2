package com.drdisagree.teledrive.desktop.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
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
import com.drdisagree.teledrive.presentation.preview.PreviewContentResolver
import com.drdisagree.teledrive.presentation.preview.PreviewViewModel
import java.io.File
import java.nio.file.Files
import java.util.Base64
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

/**
 * Field-test problem 14 (2026-12-11): next/previous were not at
 * the side corners. Through the real preview screen over two
 * real images, the pager buttons must sit at the left/right
 * edges, vertically centred — not in the top area.
 */
@OptIn(ExperimentalTestApi::class)
class PreviewPagerRenderTest {

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        stopKoin()
    }

    @Test
    fun `pager buttons sit at the vertically centred side edges`() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        System.setProperty("teledrive.disableMpv", "true")
        val root = Files.createTempDirectory("pager-render-test").toFile()
        val png = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8Xw8AAwMCAO+ip1sAAAAASUVORK5CYII="
        )
        val first = File(root, "one.png").apply { writeBytes(png) }
        val second = File(root, "two.png").apply { writeBytes(png) }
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
            listOf("img-1" to first, "img-2" to second).forEachIndexed { i, (id, file) ->
                dao.upsert(
                    FileEntity(
                        id = id,
                        folderId = null,
                        name = file.name,
                        sizeBytes = file.length(),
                        mimeType = "image/png",
                        category = FileCategory.IMAGE,
                        localPath = file.absolutePath,
                        contentHash = null,
                        chatId = null,
                        messageId = null,
                        remoteFileId = null,
                        remoteUniqueId = null,
                        backupState = BackupState.NONE,
                        createdAt = 1L + i,
                        modifiedAt = 1L + i,
                        addedAt = 1L + i
                    )
                )
            }
        }
        val viewModel = PreviewViewModel(
            savedStateHandle = SavedStateHandle(mapOf("fileId" to "img-1")),
            fileRepository = koin.get<FileRepository>(),
            trashRepository = koin.get<TrashRepository>(),
            transferRepository = koin.get<TransferRepository>(),
            settingsRepository = koin.get<SettingsRepository>(),
            contentResolver = koin.get<PreviewContentResolver>()
        )
        runDesktopComposeUiTest(width = 1280, height = 800) {
            setContent {
                MaterialTheme {
                    ProvideDesktopPlatformActions {
                        DesktopPreviewScreen(onBack = {}, viewModel = viewModel)
                    }
                }
            }
            waitUntil(timeoutMillis = 15_000) {
                onAllNodesWithContentDescription("Next file")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            val previous = onNodeWithContentDescription("Previous file")
                .fetchSemanticsNode().boundsInRoot
            val next = onNodeWithContentDescription("Next file")
                .fetchSemanticsNode().boundsInRoot
            // Side edges.
            assertTrue("previous left ${previous.left}", previous.left < 100f)
            assertTrue("next right ${next.right}", next.right > 1180f)
            // Vertically centred, not the top area.
            assertTrue(
                "previous centre y ${previous.center.y}",
                abs(previous.center.y - 400f) <= 60f
            )
            assertTrue(
                "next centre y ${next.center.y}",
                abs(next.center.y - 400f) <= 60f
            )
            setContent { }
        }
        root.deleteRecursively()
    }
}
