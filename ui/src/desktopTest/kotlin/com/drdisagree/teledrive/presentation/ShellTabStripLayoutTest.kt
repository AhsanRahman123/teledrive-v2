package com.drdisagree.teledrive.presentation

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.presentation.tabs.ShellTab
import org.junit.Test

/**
 * Phase 3 exit-gate layout evidence for the desktop tab strip: however
 * many places are open, the strip's own controls (new tab, split view)
 * stay inside the window and visible — the chips scroll instead of
 * pushing the controls off the edge (failure class 1).
 */
@OptIn(ExperimentalTestApi::class)
class ShellTabStripLayoutTest {

    private fun tabs(count: Int): List<ShellTab> =
        (1..count).map { ShellTab(it.toLong(), Route.Files(folderId = "folder-$it")) }

    private val longNames: Map<String, String> = (1..16).associate {
        "folder-$it" to "A very long folder name number $it that keeps going and going"
    }

    @Test
    fun controlsStayVisibleWithManyTabsAtMinimumWidth() =
        runDesktopComposeUiTest(width = 480, height = 200) {
            setContent {
                MaterialTheme {
                    ShellTabStrip(
                        tabs = tabs(12),
                        activeTabId = 1L,
                        folderNames = longNames,
                        splitOpen = false,
                        onActivate = {},
                        onClose = {},
                        onNew = {},
                        onToggleSplit = {}
                    )
                }
            }
            onNodeWithContentDescription("New tab").assertIsDisplayed()
            onNodeWithText("Split view").assertIsDisplayed()
        }

    @Test
    fun stripFitsAtFullHdWidth() = runDesktopComposeUiTest(width = 1920, height = 200) {
        setContent {
            MaterialTheme {
                ShellTabStrip(
                    tabs = tabs(12),
                    activeTabId = 1L,
                    folderNames = longNames,
                    splitOpen = false,
                    onActivate = {},
                    onClose = {},
                    onNew = {},
                    onToggleSplit = {}
                )
            }
        }
        onNodeWithContentDescription("New tab").assertIsDisplayed()
        onNodeWithText("Split view").assertIsDisplayed()
        // The first tab sits at the scroll origin, so it is on screen;
        // later tabs are reached by scrolling the chip row.
        onNodeWithText("A very long folder name number 1 that keeps going and going")
            .assertIsDisplayed()
    }

    /**
     * 2026-12-10 test finding: with a single tab (no close button) the
     * label hugged the left corner of its chip. The label must be
     * centered in the chip.
     */
    @Test
    fun singleTabLabelIsCenteredInItsChip() =
        runDesktopComposeUiTest(width = 800, height = 200) {
            setContent {
                MaterialTheme {
                    ShellTabStrip(
                        tabs = listOf(ShellTab(1L, Route.Home)),
                        activeTabId = 1L,
                        folderNames = emptyMap(),
                        splitOpen = false,
                        onActivate = {},
                        onClose = {},
                        onNew = {},
                        onToggleSplit = {}
                    )
                }
            }
            val chip = onNodeWithContentDescription("shell-tab-chip", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            val label = onNodeWithText("Home", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            val chipCenter = (chip.left + chip.right) / 2f
            val labelCenter = (label.left + label.right) / 2f
            assert(kotlin.math.abs(chipCenter - labelCenter) <= 2f) {
                "Tab label not centered: chip=$chip label=$label"
            }
        }
}
