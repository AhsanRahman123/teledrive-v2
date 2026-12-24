package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.DriveFolder
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.presentation.settings.SettingsSwitchRow
import com.drdisagree.teledrive.presentation.theme.TeleDriveTheme
import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Layout slice order 8 proof: pane breakpoints, Adaptive min
 * 120/160/200 with zoom steps, max widths, contrast/target
 * tokens, and the screenshot matrix (360/600/840/1280/1920 x
 * light/dark) composed from real components — PaneBar, the
 * Adaptive grid of real FileGridItem/FolderGridItem tiles with
 * long names, and a real SettingsSwitchRow in the 640dp
 * settings column. PNGs land in build/layout-matrix (or
 * -Dlayout.matrix.dir) for visual inspection.
 */
@OptIn(ExperimentalTestApi::class)
class AdaptiveLayoutTest {

    @Test
    fun `breakpoints and adaptive mins by pane width`() {
        assertEquals(PaneSizeClass.COMPACT, paneSizeClass(360))
        assertEquals(PaneSizeClass.MEDIUM, paneSizeClass(600))
        assertEquals(PaneSizeClass.EXPANDED, paneSizeClass(840))
        assertEquals(PaneSizeClass.LARGE, paneSizeClass(1280))
        assertEquals(PaneSizeClass.EXTRA_LARGE, paneSizeClass(1920))
        assertEquals(120, adaptiveBaseMinTileDp(360))
        assertEquals(160, adaptiveBaseMinTileDp(600))
        assertEquals(160, adaptiveBaseMinTileDp(840))
        assertEquals(200, adaptiveBaseMinTileDp(1280))
        assertEquals(200, adaptiveBaseMinTileDp(1920))
        // First frame / unknown width: no giant-tile paint.
        assertEquals(160f, adaptiveGridMinTileDp(0, 3), 0.01f)
    }

    @Test
    fun `split pane uses pane width not window width`() {
        // Measured defect: window 1920, pane 600 -> old code made
        // 8 columns of 63dp. Pane arithmetic: 3 cols of ~169dp
        // after the 44dp gutter (paddingDp 68).
        assertEquals(
            3, galleryColumns(3, 600, paddingDp = 68)
        )
        assertEquals(
            4, galleryColumns(3, 900, paddingDp = 68)
        )
        // Gallery media keyboard truth at 1920 (default 6).
        assertEquals(
            9,
            galleryColumns(
                6, 1920, defaultGridSize = 6,
                spacingDp = 6, paddingDp = 68
            )
        )
        // Compact phone choice exact for every surface default.
        assertEquals(3, galleryColumns(3, 360, paddingDp = 68))
        assertEquals(
            6,
            galleryColumns(
                6, 360, defaultGridSize = 6,
                spacingDp = 6, paddingDp = 68
            )
        )
    }

    @Test
    fun `max widths tokens contrast and targets`() {
        assertEquals(640, LayoutMaxWidth.SETTINGS_DP)
        assertEquals(720, LayoutMaxWidth.READING_DP)
        assertEquals(280, LayoutMaxWidth.DIALOG_MIN_DP)
        assertEquals(560, LayoutMaxWidth.DIALOG_MAX_DP)
        assertEquals(1100, LayoutMaxWidth.homeDp(840))
        assertEquals(1400, LayoutMaxWidth.homeDp(1920))
        assertTrue(LayoutTargets.TOUCH_DP >= 48)
        assertTrue(LayoutTargets.DESKTOP_POINTER_DP in 32..40)
        assertTrue(LayoutTargets.MINIMUM_DP >= 24)
        assertEquals(21.0, contrastRatio(Color.Black, Color.White), 0.1)
        // Theme body text pairs clear the 4.5:1 floor.
        assertTrue(
            contrastRatio(Color(0xFF1A1B20), Color(0xFFF9F9FF)) >=
                LayoutContrast.TEXT
        )
        assertTrue(
            contrastRatio(Color(0xFFE2E2E9), Color(0xFF111318)) >=
                LayoutContrast.TEXT
        )
    }

    private fun file(id: Int) = DriveFile(
        id = "file-$id", folderId = null,
        name = "A very long file name that must ellipsise " +
            "inside its tile $id.mkv",
        sizeBytes = 4_200_000_000L, mimeType = "video/x-matroska",
        category = FileCategory.VIDEO, localPath = null,
        contentHash = null, chatId = null, messageId = null,
        remoteFileId = null, remoteUniqueId = null,
        backupState = BackupState.BACKED_UP, isHidden = false,
        isArchived = false, isFavorite = false, isEncrypted = false,
        width = 1920, height = 1080, durationMs = 9_600_000L,
        trashedAt = null, createdAt = 1_766_000_000_000L + id,
        modifiedAt = 1_766_000_000_000L + id,
        addedAt = 1_766_000_000_000L + id
    )

    @Test
    fun screenshotMatrix() {
        val dir = File(
            System.getProperty("layout.matrix.dir")
                ?: "build/layout-matrix"
        ).apply { mkdirs() }
        for (width in listOf(360, 600, 840, 1280, 1920)) {
            for (dark in listOf(false, true)) {
                var firstRowColumns = -1
                var tileWidthPx = -1
                var capturedState:
                    androidx.compose.foundation.lazy.grid
                        .LazyGridState? = null
                runDesktopComposeUiTest(width = width, height = 800) {
                    setContent {
                        TeleDriveTheme(darkTheme = dark) {
                            Surface(modifier = Modifier.fillMaxSize()) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    PaneBar(
                                        title = "Files",
                                        actions = (1..13).map {
                                            PaneAction(
                                                "Action $it",
                                                Icons.Filled.Add
                                            )
                                        }
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f)
                                            .padding(end = 44.dp)
                                    ) {
                                        val gridState =
                                            rememberLazyGridState()
                                        capturedState = gridState
                                        val minTile =
                                            adaptiveGridMinTileDp(
                                                width, 3, paddingDp = 68
                                            )
                                        LazyVerticalGrid(
                                            state = gridState,
                                            columns = GridCells.Adaptive(
                                                minTile.dp
                                            ),
                                            contentPadding =
                                                PaddingValues(12.dp),
                                            horizontalArrangement =
                                                Arrangement.spacedBy(10.dp),
                                            verticalArrangement =
                                                Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            itemsIndexed(
                                                (1..24).map { file(it) }
                                            ) { index, f ->
                                                if (index == 0) {
                                                    FolderGridItem(
                                                        folder = DriveFolder(
                                                            id = "folder-1",
                                                            parentId = null,
                                                            name = "Music " +
                                                                "Player Apks",
                                                            isHidden = false,
                                                            isArchived = false,
                                                            isFavorite = false,
                                                            trashedAt = null,
                                                            createdAt = 1L,
                                                            modifiedAt = 1L,
                                                            fileCount = 3
                                                        ),
                                                        onClick = {},
                                                        onLongClick = {},
                                                        pillNumber = 1
                                                    )
                                                } else {
                                                    FileGridItem(
                                                        file = f,
                                                        selected = false,
                                                        onClick = {},
                                                        onLongClick = {},
                                                        generateThumbnail =
                                                            false,
                                                        pillNumber = index + 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .widthIn(
                                                max = LayoutMaxWidth
                                                    .SETTINGS_DP.dp
                                            )
                                            .align(
                                                Alignment.CenterHorizontally
                                            )
                                            .fillMaxWidth()
                                    ) {
                                        Text(
                                            "Settings",
                                            style = MaterialTheme
                                                .typography.titleMedium,
                                            modifier = Modifier
                                                .padding(16.dp)
                                        )
                                        SettingsSwitchRow(
                                            title = "Show transfer " +
                                                "widget",
                                            subtitle = "Never covers " +
                                                "settings actions",
                                            checked = true,
                                            onChange = {}
                                        )
                                    }
                                }
                            }
                        }
                    }
                    waitForIdle()
                    // Read layoutInfo after idle: during
                    // composition it is still the previous frame.
                    val info = capturedState!!.layoutInfo
                    firstRowColumns = info.visibleItemsInfo
                        .count { it.row == 0 }
                    tileWidthPx = info.visibleItemsInfo
                        .first().size.width
                    onNodeWithText("Files").assertExists()
                    val image = onRoot().captureToImage()
                    val out = File(
                        dir,
                        "layout-${width}-${if (dark) "dark" else "light"}.png"
                    )
                    ImageIO.write(image.toAwtImage(), "png", out)
                    assertTrue(out.length() > 0)
                }
                val expected = galleryColumns(3, width, paddingDp = 68)
                assertEquals(
                    "columns at $width dark=$dark",
                    expected, firstRowColumns
                )
                assertTrue(
                    "tile width $tileWidthPx at $width",
                    tileWidthPx in 40..340
                )
            }
        }
    }
}
