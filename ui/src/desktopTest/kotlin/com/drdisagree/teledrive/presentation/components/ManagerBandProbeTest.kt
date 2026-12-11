package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.PlatformCapabilities
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Replicates the cache-manager list shape: folder header + folder rows + entries title + entry rows. */
@OptIn(ExperimentalTestApi::class)
class ManagerBandProbeTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun `band over manager entry rows selects them`() {
        var selected by mutableStateOf<Set<String>>(emptySet())
        val folders = listOf("f1", "f2")
        val entries = listOf("a", "b", "c", "d")
        rule.setContent {
          // rowModifier/selectionClick reads the platform capabilities
          // the app shell provides (desktop: no touch action bar).
          CompositionLocalProvider(
            LocalPlatformCapabilities provides object : PlatformCapabilities {
                override val supportsAutoBackup = false
                override val requiresPermissions = false
                override val supportsPullToRefresh = false
                override val supportsAppLock = false
                override val supportsScreenCaptureBlocking = false
                override val supportsDynamicColor = false
            }
          ) {
            val entryStart = 1 + folders.size + 1
            val listState = rememberLazyListState()
            val listSelection = rememberListSelection(
                listState = listState,
                selected = selected,
                onChange = { selected = it },
                idAt = { index -> entries.getOrNull(index - entryStart) },
                allIds = { entries.toSet() },
                bandItemAt = { index -> index in 1..folders.size }
            )
            val keyboard = rememberKeyboardCollection(listState) {
                entries.getOrNull(it - entryStart) != null
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.size(400.dp, 400.dp).testTag("list")
                    .keyboardCollection(keyboard, entryStart + entries.size + 2, listSelection.shortcuts())
                    .then(listSelection.bandModifier)
            ) {
                item { Box(Modifier.fillMaxWidth().height(40.dp)) { Text("Folders") } }
                itemsIndexed(folders) { _, folder ->
                    Row(Modifier.fillMaxWidth().height(56.dp).clickable {}) {
                        Checkbox(checked = false, onCheckedChange = {})
                        Text(folder)
                    }
                }
                item { Box(Modifier.fillMaxWidth().height(40.dp)) { Text("Entries") } }
                itemsIndexed(entries) { index, entry ->
                    Row(
                        Modifier.keyboardCollectionItem(keyboard, entryStart + index)
                            .then(listSelection.rowModifier(entryStart + index))
                            .fillMaxWidth().height(56.dp)
                            .clickable {
                                selected = if (entry in selected) selected - entry else selected + entry
                            }
                    ) {
                        Checkbox(checked = entry in selected, onCheckedChange = {})
                        Text(entry)
                    }
                }
            }
          }
        }
        // Entries start at y=40+112+40=192. Drag from entry a across b and c.
        rule.onNodeWithTag("list").performMouseInput {
            moveTo(Offset(200f, 210f)); press(); moveTo(Offset(200f, 330f))
        }
        rule.waitForIdle()
        assertEquals(setOf("a", "b", "c"), selected)
        rule.onNodeWithTag("list").performMouseInput { release() }
        rule.waitForIdle()
        assertEquals(setOf("a", "b", "c"), selected)

        // Plain click on a folder row must not clear the selection.
        rule.onNodeWithTag("list").performMouseInput {
            moveTo(Offset(200f, 68f)); press(); release()
        }
        rule.waitForIdle()
        assertEquals(setOf("a", "b", "c"), selected)

        // Band starting on a folder row bands (adding to the
        // existing selection, never wiping checkbox picks).
        rule.onNodeWithTag("list").performMouseInput {
            moveTo(Offset(200f, 68f)); press(); moveTo(Offset(200f, 260f))
        }
        rule.waitForIdle()
        assertEquals(setOf("a", "b", "c"), selected)
        rule.onNodeWithTag("list").performMouseInput { release() }
        rule.waitForIdle()
        assertEquals(setOf("a", "b", "c"), selected)

        // Ctrl+click toggles one entry off and back on (two-way).
        rule.onNodeWithTag("list").performKeyInput { keyDown(Key.CtrlLeft) }
        rule.onNodeWithTag("list").performMouseInput {
            moveTo(Offset(200f, 210f)); press(); release()
        }
        rule.onNodeWithTag("list").performKeyInput { keyUp(Key.CtrlLeft) }
        rule.waitForIdle()
        assertEquals(setOf("b", "c"), selected)
        rule.onNodeWithTag("list").performKeyInput { keyDown(Key.CtrlLeft) }
        rule.onNodeWithTag("list").performMouseInput {
            moveTo(Offset(200f, 210f)); press(); release()
        }
        rule.onNodeWithTag("list").performKeyInput { keyUp(Key.CtrlLeft) }
        rule.waitForIdle()
        assertEquals(setOf("a", "b", "c"), selected)

        // Shift+click ranges from the Ctrl+click anchor (a) to d.
        rule.onNodeWithTag("list").performKeyInput { keyDown(Key.ShiftLeft) }
        rule.onNodeWithTag("list").performMouseInput {
            moveTo(Offset(200f, 385f)); press(); release()
        }
        rule.onNodeWithTag("list").performKeyInput { keyUp(Key.ShiftLeft) }
        rule.waitForIdle()
        assertEquals(setOf("a", "b", "c", "d"), selected)
    }
}
