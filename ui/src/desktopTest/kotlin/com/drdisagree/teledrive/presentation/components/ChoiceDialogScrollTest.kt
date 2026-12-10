package com.drdisagree.teledrive.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNode
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import org.junit.Test

/**
 * 2026-12-10 test finding: the preferred audio/subtitle language picker
 * listed 17 languages in a non-scrolling column; entries below the fold
 * were unreachable. The dialog list must scroll to every option.
 */
@OptIn(ExperimentalTestApi::class)
class ChoiceDialogScrollTest {

    @Test
    fun longOptionListScrollsToLastEntry() = runDesktopComposeUiTest(width = 800, height = 700) {
        val options = (1..17).map { it to "Language $it" }
        setContent {
            MaterialTheme {
                ChoiceDialog(
                    title = "Preferred audio language",
                    options = options,
                    selected = 1,
                    onSelect = {},
                    onDismiss = {}
                )
            }
        }
        onNodeWithText("Language 1").assertIsDisplayed()
        onNodeWithText("Language 17").assertDoesNotExist()
        onNode(hasScrollAction()).performScrollToNode(hasText("Language 17"))
        onNodeWithText("Language 17").assertIsDisplayed()
    }
}
