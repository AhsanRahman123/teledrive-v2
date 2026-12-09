package com.drdisagree.teledrive.presentation.files

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.domain.model.ConflictingItem
import org.junit.Test

/**
 * Phase 3 exit-gate layout evidence for the name-conflict dialog: with
 * many colliding items the item list is bounded and scrollable, so the
 * dialog's Continue/Cancel buttons stay on the window instead of being
 * pushed off it (failure class 1; same pattern as BatchRenameDialog).
 */
@OptIn(ExperimentalTestApi::class)
class NameConflictDialogLayoutTest {

    @Test
    fun buttonsStayReachableWithManyConflicts() =
        runDesktopComposeUiTest(width = 800, height = 600) {
            setContent {
                MaterialTheme {
                    NameConflictDialog(
                        pending = PendingNameConflicts(
                            conflicts = (1..40).map {
                                ConflictingItem(
                                    id = "id-$it",
                                    name = "movie-number-$it.mkv",
                                    isFolder = false
                                )
                            }
                        ),
                        onResolve = {},
                        onCancel = {}
                    )
                }
            }
            onNodeWithText("Name conflicts").assertIsDisplayed()
            onNodeWithText("Continue").assertIsDisplayed()
            onNodeWithText("Cancel").assertIsDisplayed()
        }
}
