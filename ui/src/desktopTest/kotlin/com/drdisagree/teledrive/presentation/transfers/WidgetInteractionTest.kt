package com.drdisagree.teledrive.presentation.transfers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import com.drdisagree.teledrive.domain.model.TransferWidgetStyle
import com.drdisagree.teledrive.presentation.theme.TeleDriveTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Real-path interaction proof for the restored pair:
 * tap opens Transfers directly, strip buttons act without
 * opening it, bubble right-click hides, Show restores,
 * semantics actions work, suppression removes the faces.
 */
@OptIn(ExperimentalTestApi::class)
class WidgetInteractionTest {

    @Test
    fun bubbleTapOpensTransfersAndRightClickHides() =
        runDesktopComposeUiTest(width = 1100, height = 760) {
            var opened = 0
            var hidden by mutableStateOf(false)
            val repository = FakeWidgetRepository(uploadingSnapshot())
            setContent {
                TeleDriveTheme(darkTheme = false, dynamicColor = false) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            TransferWidget(
                                style = TransferWidgetStyle.BUBBLE,
                                colorIndex = 1,
                                hidden = hidden,
                                onHiddenChange = { hidden = it },
                                anchorPosition = "1.0,1.0",
                                onOpenTransfers = { opened++ },
                                modifier = Modifier.fillMaxSize(),
                                transferRepository = repository
                            )
                        }
                    }
                }
            }
            onNodeWithText("42%", useUnmergedTree = true).assertIsDisplayed()
            onNodeWithContentDescription(
                "Transfer widget", substring = true
            ).performClick()
            assertEquals(1, opened)
            assertFalse(hidden)
            onNodeWithContentDescription(
                "Transfer widget", substring = true
            ).performMouseInput { rightClick() }
            waitForIdle()
            assertTrue("right-click must hide the bubble", hidden)
            assertEquals(1, opened)
            // Show pill restores the bubble.
            onNodeWithContentDescription(
                "Show transfer widget", substring = true
            ).assertIsDisplayed().performClick()
            waitForIdle()
            assertFalse(hidden)
            onNodeWithText("42%", useUnmergedTree = true).assertIsDisplayed()
        }

    @Test
    fun stripTapOpensTransfersButtonsDoNot() =
        runDesktopComposeUiTest(width = 1100, height = 760) {
            var opened = 0
            var hidden by mutableStateOf(false)
            val repository = FakeWidgetRepository(uploadingSnapshot())
            setContent {
                TeleDriveTheme(darkTheme = false, dynamicColor = false) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            TransferWidget(
                                style = TransferWidgetStyle.STRIP,
                                colorIndex = 1,
                                hidden = hidden,
                                onHiddenChange = { hidden = it },
                                anchorPosition = "1.0,1.0",
                                onOpenTransfers = { opened++ },
                                modifier = Modifier.fillMaxSize(),
                                transferRepository = repository
                            )
                        }
                    }
                }
            }
            onNodeWithText(
                "2 running", substring = true
            ).assertIsDisplayed()
            // Pause-all button: acts, does not open Transfers.
            onNodeWithContentDescription("Pause all")
                .performClick()
            waitForIdle()
            assertEquals(1, repository.pauseAllCalls)
            assertEquals(0, opened)
            // Body tap opens Transfers directly.
            onNodeWithText("2 running", substring = true)
                .performClick()
            waitForIdle()
            assertEquals(1, opened)
            // Hide button hides without opening again.
            onNodeWithContentDescription("Hide transfer widget")
                .performClick()
            waitForIdle()
            assertTrue(hidden)
            assertEquals(1, opened)
            onNodeWithText("Show", substring = true, useUnmergedTree = true)
                .assertIsDisplayed()
        }

    @Test
    fun bubbleSemanticsHideActionAndSuppression() =
        runDesktopComposeUiTest(width = 1100, height = 760) {
            var hidden by mutableStateOf(false)
            var suppressed by mutableStateOf(false)
            val repository = FakeWidgetRepository(uploadingSnapshot())
            val session = TransferWidgetSessionState()
            setContent {
                TeleDriveTheme(darkTheme = false, dynamicColor = false) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            TransferWidgetSessionObserver(
                                session = session,
                                suppressed = suppressed,
                                transferRepository = repository
                            )
                            WidgetOverlayHost(
                                suppressions = if (suppressed) {
                                    setOf(
                                        WidgetSuppression.VIEWER_OPEN
                                    )
                                } else {
                                    emptySet()
                                },
                                modifier = Modifier.fillMaxSize()
                            ) {
                                TransferWidget(
                                    style =
                                        TransferWidgetStyle.BUBBLE,
                                    colorIndex = 1,
                                    hidden = hidden,
                                    onHiddenChange = { hidden = it },
                                    anchorPosition = "1.0,1.0",
                                    onOpenTransfers = {},
                                    modifier = Modifier.fillMaxSize(),
                                    transferRepository = repository,
                                    session = session
                                )
                            }
                        }
                    }
                }
            }
            onNodeWithText("42%", useUnmergedTree = true).assertIsDisplayed()
            // Viewer opens: faces gone entirely.
            suppressed = true
            waitForIdle()
            onNodeWithText("42%", useUnmergedTree = true).assertDoesNotExist()
            // Viewer closes: widget returns.
            suppressed = false
            waitForIdle()
            onNodeWithText("42%", useUnmergedTree = true).assertIsDisplayed()
            // Accessibility hide action.
            val node = onNodeWithContentDescription(
                "Transfer widget", substring = true
            ).fetchSemanticsNode()
            node.config[SemanticsActions.CustomActions]
                .first { it.label == "Hide transfer widget" }
                .action()
            waitForIdle()
            assertTrue(hidden)
        }
}
