package com.drdisagree.teledrive.presentation.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.components.PaneAction
import com.drdisagree.teledrive.presentation.components.PaneBar
import com.drdisagree.teledrive.presentation.components.TooltipIconButton
import androidx.compose.material3.Icon
import org.junit.Rule
import org.junit.Test

/** Manager/gallery headers at narrow widths (#6, #24). */
@OptIn(ExperimentalTestApi::class)
class ManagerHeaderRenderTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun `selection count stays visible in a narrow pane bar`() {
        rule.setContent {
            Box(Modifier.width(360.dp)) {
                PaneBar(
                    title = "12 selected",
                    navigationIcon = {
                        TooltipIconButton(tooltip = "Clear", onClick = {}) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    },
                    actions = listOf(
                        PaneAction("Select all", Icons.Filled.SelectAll) {},
                        PaneAction("Move", Icons.Filled.SelectAll) {},
                        PaneAction("Trash", Icons.Filled.SelectAll) {},
                        PaneAction("Share", Icons.Filled.SelectAll) {}
                    )
                )
            }
        }
        rule.onNodeWithText("12 selected").assertIsDisplayed()
    }

    @Test
    fun `manager action row scrolls instead of squeezing at narrow width`() {
        rule.setContent {
            Box(Modifier.width(360.dp)) {
                ToolActionRow {
                    listOf("All", "Previews", "Streams", "Temporary", "Thumbnails")
                        .forEach { label ->
                            OutlinedButton(onClick = {}) { Text(label) }
                        }
                }
            }
        }
        rule.onNodeWithText("All").assertIsDisplayed()
        rule.onNodeWithText("Previews").assertIsDisplayed()
    }

    @Test
    fun `summary line is one ellipsised line at narrow width`() {
        rule.setContent {
            Box(Modifier.width(300.dp)) {
                ToolSummaryLine(
                    "Total 21.4 MB · Previews 1 MB · Streams 2 MB · " +
                        "Temporary 3 MB · Thumbnails 4 MB · 5 folders · 9 entries shown"
                )
            }
        }
        rule.onNodeWithText("Total 21.4 MB", substring = true).assertIsDisplayed()
    }
}
