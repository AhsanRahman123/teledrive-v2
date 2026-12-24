package com.drdisagree.teledrive.presentation.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.StorageSlice
import com.drdisagree.teledrive.presentation.collection.CollectionType
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Parity guard: Home carries the phone's full category tile set with
 * counts and sizes, zero categories included, and a tile opens its
 * category collection.
 */
@OptIn(ExperimentalTestApi::class)
class CategoryTilesRenderTest {

    @Test
    fun tilesRenderWithCountsAndOpenTheirCollection() =
        runDesktopComposeUiTest(width = 900, height = 600) {
            var opened: CollectionType? = null
            setContent {
                MaterialTheme {
                    CategoryTiles(
                        slices = listOf(
                            StorageSlice(FileCategory.IMAGE, 12, 3_145_728),
                            StorageSlice(FileCategory.DOCUMENT, 1, 2048)
                        ),
                        onOpenCollection = { opened = it }
                    )
                }
            }
            // Tile labels/counts come from compose resources,
            // which load asynchronously off the test dispatcher;
            // waitForIdle alone can return before they land on
            // a slow runner (macOS CI flake, 2026-12-24).
            waitUntil(timeoutMillis = 10_000) {
                onAllNodesWithText("Photos")
                    .fetchSemanticsNodes().isNotEmpty() &&
                    onAllNodesWithText("12 files · 3.0 MB")
                        .fetchSemanticsNodes().isNotEmpty()
            }
            waitForIdle()
            // The whole phone set renders, not just non-empty types.
            onNodeWithText("Photos").assertIsDisplayed()
            onNodeWithText("Videos").assertIsDisplayed()
            onNodeWithText("Audio").assertIsDisplayed()
            onNodeWithText("Documents").assertIsDisplayed()
            onNodeWithText("Archives").assertIsDisplayed()
            onNodeWithText("Other").assertIsDisplayed()
            // Counts and sizes ride on the tiles; absent types read zero.
            onNodeWithText("12 files · 3.0 MB").assertIsDisplayed()
            onNodeWithText("1 file · 2.0 KB").assertIsDisplayed()
            onAllNodesWithText("0 files · 0 B").assertCountEquals(4)

            onNodeWithText("Photos").performClick()
            waitUntil(timeoutMillis = 5_000) { opened != null }
            assertEquals(CollectionType.IMAGES, opened)
        }
}
