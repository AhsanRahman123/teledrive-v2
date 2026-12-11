package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.unit.dp
import com.drdisagree.teledrive.presentation.platform.LocalPlatformCapabilities
import com.drdisagree.teledrive.presentation.platform.PlatformCapabilities
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * B5 + Arke order: in the managers the band starts from the LEFT
 * side of a row (over the checkbox/icon area, no hunting for empty
 * space), a band over folder rows selects their trees exactly like
 * their checkboxes, shrinking the band deselects (two-way), and
 * Ctrl+drag toggles.
 */
@OptIn(ExperimentalTestApi::class)
class ManagerFolderBandTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun `band from left side over folder rows selects trees two way`() {
        var selected by mutableStateOf<Set<String>>(emptySet())
        val folders = listOf("f1", "f2")
        val trees = mapOf("f1" to setOf("a", "b"), "f2" to setOf("c"))
        val entries = listOf("a", "b", "c", "d")
        rule.setContent {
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
                    bandItemAt = { index -> index in 1..folders.size },
                    idsAt = { index ->
                        folders.getOrNull(index - 1)?.let { trees[it].orEmpty() }
                            ?: entries.getOrNull(index - entryStart)
                                ?.let { setOf(it) }
                            ?: emptySet()
                    }
                )
                LazyColumn(
                    state = listState,
                    modifier = Modifier.size(400.dp, 400.dp).testTag("list")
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
                            Modifier.then(listSelection.rowModifier(entryStart + index))
                                .fillMaxWidth().height(56.dp)
                                .clickable {
                                    selected = if (entry in selected) {
                                        selected - entry
                                    } else {
                                        selected + entry
                                    }
                                }
                        ) {
                            Checkbox(checked = entry in selected, onCheckedChange = {})
                            Text(entry)
                        }
                    }
                }
            }
        }
        // Folder rows: f1 y 40..96, f2 y 96..152. Start at the far
        // LEFT of f1 (x=8, over the checkbox strip) and sweep to f2.
        rule.onNodeWithTag("list").performMouseInput {
            moveTo(Offset(8f, 68f)); press(); moveTo(Offset(8f, 124f))
        }
        rule.waitForIdle()
        assertEquals(setOf("a", "b", "c"), selected)
        // Shrink back into f1 only: f2's tree deselects (two-way).
        rule.onNodeWithTag("list").performMouseInput {
            moveTo(Offset(8f, 80f))
        }
        rule.waitForIdle()
        assertEquals(setOf("a", "b"), selected)
        rule.onNodeWithTag("list").performMouseInput { release() }
        rule.waitForIdle()
        assertEquals(setOf("a", "b"), selected)

        // Ctrl+drag from the left of f1 toggles its tree off.
        rule.onNodeWithTag("list").performKeyInput { keyDown(Key.CtrlLeft) }
        rule.onNodeWithTag("list").performMouseInput {
            moveTo(Offset(8f, 68f)); press(); moveTo(Offset(8f, 80f))
        }
        rule.waitForIdle()
        assertEquals(emptySet<String>(), selected)
        rule.onNodeWithTag("list").performMouseInput { release() }
        rule.onNodeWithTag("list").performKeyInput { keyUp(Key.CtrlLeft) }
        rule.waitForIdle()
        assertEquals(emptySet<String>(), selected)
    }
}
