package com.drdisagree.teledrive.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.presentation.components.EmptyState
import com.drdisagree.teledrive.presentation.components.FolderRow
import java.io.File
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.junit.Test

/**
 * Q2 screenshot proof: composed folder rows in the unknown-count
 * ("…", never 0/"Empty"), known-count and truly-empty states, plus
 * the distinct Error state. PNG lands in build/folder-states.png.
 */
@OptIn(ExperimentalTestApi::class)
class FolderStatesRenderTest {

    private fun folder(name: String, files: Int, folders: Int, size: Long) = DriveFolder(
        id = name, parentId = null, name = name,
        isHidden = false, isArchived = false, isFavorite = false,
        trashedAt = null, createdAt = 1L, modifiedAt = 1L,
        fileCount = files, folderCount = folders, totalSizeBytes = size
    )

    @Test
    fun folderStatesRenderAndCapture() = runDesktopComposeUiTest(width = 900, height = 700) {
        setContent {
            MaterialTheme {
                Column {
                    Text("Sections / folder — Q2 states")
                    FolderRow(
                        folder("Big folder (counts loading)", -1, -1, -1L),
                        onClick = {}
                    )
                    FolderRow(
                        folder("Music", 12, 2, 350_000_000L),
                        onClick = {}
                    )
                    FolderRow(
                        folder("Truly empty", 0, 0, 0L),
                        onClick = {}
                    )
                    EmptyState(
                        icon = Icons.Outlined.FolderOff,
                        title = "Could not load this folder",
                        description = "database is locked",
                        actionLabel = "Retry",
                        onAction = {}
                    )
                }
            }
        }
        onNodeWithText("…").assertIsDisplayed()
        onNodeWithText("Could not load this folder").assertIsDisplayed()
        onNodeWithText("Retry").assertIsDisplayed()
        val bitmap = onRoot().captureToImage().asSkiaBitmap()
        val data = Image.makeFromBitmap(bitmap).encodeToData(EncodedImageFormat.PNG)
        val out = File("build/folder-states.png")
        out.parentFile.mkdirs()
        out.writeBytes(data!!.bytes)
    }
}
