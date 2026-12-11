package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RubberBandLogicTest {

    @Test
    fun `plain drag on empty space replaces, on item yields to item drag`() {
        assertEquals(
            BandSelectMode.REPLACE,
            classifyBandStart(onItem = false, ctrl = false, shift = false,
                selectionMode = false, itemDragEnabled = true)
        )
        assertNull(
            classifyBandStart(onItem = true, ctrl = false, shift = false,
                selectionMode = false, itemDragEnabled = true)
        )
        // No item-drag on the surface: plain drag from an item bands.
        assertEquals(
            BandSelectMode.REPLACE,
            classifyBandStart(onItem = true, ctrl = false, shift = false,
                selectionMode = false, itemDragEnabled = false)
        )
        // Selection mode (checkbox picks exist): band from an item adds,
        // never wipes the picks; band from empty space still replaces.
        assertEquals(
            BandSelectMode.ADD,
            classifyBandStart(onItem = true, ctrl = false, shift = false,
                selectionMode = true, itemDragEnabled = false)
        )
        assertEquals(
            BandSelectMode.REPLACE,
            classifyBandStart(onItem = false, ctrl = false, shift = false,
                selectionMode = true, itemDragEnabled = false)
        )
    }

    @Test
    fun `ctrl drag toggles and shift drag adds from anywhere`() {
        assertEquals(
            BandSelectMode.TOGGLE,
            classifyBandStart(onItem = true, ctrl = true, shift = false,
                selectionMode = false, itemDragEnabled = true)
        )
        assertEquals(
            BandSelectMode.ADD,
            classifyBandStart(onItem = false, ctrl = false, shift = true,
                selectionMode = false, itemDragEnabled = true)
        )
        // Shift starting on an item still belongs to item-drag.
        assertNull(
            classifyBandStart(onItem = true, ctrl = false, shift = true,
                selectionMode = false, itemDragEnabled = true)
        )
    }

    @Test
    fun `combine is two-way - retreat restores the snapshot`() {
        val base = setOf("a", "c")
        assertEquals(setOf("b"), combineBandSelection(base, setOf("b"), BandSelectMode.REPLACE))
        assertEquals(
            setOf("a", "b", "c"),
            combineBandSelection(base, setOf("b"), BandSelectMode.ADD)
        )
        // Ctrl band over a selected item deselects it; shrinking the
        // band back to nothing restores the snapshot exactly.
        assertEquals(setOf("c"), combineBandSelection(base, setOf("a"), BandSelectMode.TOGGLE))
        assertEquals(base, combineBandSelection(base, emptySet(), BandSelectMode.TOGGLE))
        assertEquals(base, combineBandSelection(base, emptySet(), BandSelectMode.ADD))
        assertEquals(emptySet<String>(), combineBandSelection(base, emptySet(), BandSelectMode.REPLACE))
    }

    @Test
    fun `band hits only items the rectangle actually overlaps`() {
        val items = mapOf(
            0 to Rect(0f, 0f, 100f, 100f),
            1 to Rect(110f, 0f, 210f, 100f),
            2 to Rect(0f, 110f, 100f, 210f),
            3 to Rect(110f, 110f, 210f, 210f)
        )
        // Dragged up-left: rectangle normalises either direction.
        assertEquals(
            setOf(0, 1, 2, 3),
            bandHits(bandRect(Offset(150f, 150f), Offset(50f, 50f)), items)
        )
        // Edge-touching alone is not a hit.
        assertEquals(setOf(0), bandHits(Rect(0f, 0f, 110f, 100f), items))
        assertEquals(emptySet<Int>(), bandHits(Rect(101f, 101f, 109f, 109f), items))
    }

    @Test
    fun `band zone drag bands and adds to existing picks`() {
        // Row background with item-drag present: band, not move.
        assertEquals(
            BandSelectMode.REPLACE,
            classifyBandStart(onItem = false, ctrl = false, shift = false,
                selectionMode = false, itemDragEnabled = true, bandZone = true)
        )
        assertEquals(
            BandSelectMode.ADD,
            classifyBandStart(onItem = false, ctrl = false, shift = false,
                selectionMode = true, itemDragEnabled = true, bandZone = true)
        )
    }

    @Test
    fun `left side of row bands, row body moves, trailing space bands`() {
        // Arke (2026-12-12): band starts from the left side of the
        // rows; dragging the row body still moves the file.
        val row = Size(1000f, 56f)
        assertFalse(isRowMoveZone(Offset(10f, 28f), row))
        assertFalse(isRowMoveZone(Offset(100f, 28f), row))
        assertTrue(isRowMoveZone(Offset(300f, 28f), row))
        assertTrue(isRowMoveZone(Offset(600f, 28f), row))
        assertFalse(isRowMoveZone(Offset(990f, 28f), row))
        val tile = Size(200f, 200f)
        assertTrue(isTileMoveZone(Offset(100f, 60f), tile))
        assertFalse(isTileMoveZone(Offset(10f, 60f), tile))
        assertFalse(isTileMoveZone(Offset(190f, 60f), tile))
        assertFalse(isTileMoveZone(Offset(100f, 190f), tile))
    }

    @Test
    fun `invert flips against the full id set`() {
        assertEquals(
            setOf("b", "d"),
            invertSelection(setOf("a", "c"), setOf("a", "b", "c", "d"))
        )
        assertEquals(emptySet<String>(), invertSelection(setOf("a"), setOf("a")))
    }
}

@OptIn(ExperimentalTestApi::class)
class RubberBandPointerTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `mouse drag on empty space rubber-bands and retreat unselects`() {
        var selected by mutableStateOf<Set<Int>>(emptySet())
        var base: Set<Int> = emptySet()
        var mode = BandSelectMode.REPLACE
        rule.setContent {
            val gridState = rememberLazyGridState()
            val band = rememberDragSelect(
                gridState = gridState,
                onStart = {},
                onRange = {},
                onEnd = {},
                selectionMode = selected.isNotEmpty(),
                onBandStart = { m -> mode = m; base = selected },
                onBandHits = { hits ->
                    selected = combineBandSelection(
                        base.map { it.toString() }.toSet(),
                        hits.map { it.toString() }.toSet(),
                        mode
                    ).map { it.toInt() }.toSet()
                },
                onBandEnd = {}
            )
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.size(320.dp, 320.dp).testTag("grid").then(band)
            ) {
                items(9) { index ->
                    Box(
                        Modifier.size(100.dp)
                            .background(if (index in selected) Color.Red else Color.Gray)
                            .clickable {}
                    )
                }
            }
        }
        // Start in the real 10dp gap between tiles (x=105; without
        // spacedBy the cells are 110dp wide with no gap and the band
        // overlaps every tile) and drag over the first two rows,
        // then retreat to one row.
        rule.onNodeWithTag("grid").performMouseInput {
            moveTo(Offset(105f, 50f))
            press()
            moveTo(Offset(315f, 215f))
        }
        rule.waitForIdle()
        assertEquals(setOf(1, 2, 4, 5), selected)
        rule.onNodeWithTag("grid").performMouseInput {
            moveTo(Offset(315f, 90f))
        }
        rule.waitForIdle()
        assertEquals(setOf(1, 2), selected)
        rule.onNodeWithTag("grid").performMouseInput { release() }
        rule.waitForIdle()
        assertEquals(setOf(1, 2), selected)
    }

    @Test
    fun `ctrl click toggles off again - two way door`() {
        var selected by mutableStateOf<Set<Int>>(emptySet())
        rule.setContent {
            // selectionClick reads the platform capabilities the app
            // shell provides (desktop: no touch selection action bar).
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
                Box(
                    Modifier.size(100.dp).testTag("row")
                        .selectionClick(
                            onToggle = {
                                selected = if (0 in selected) selected - 0 else selected + 0
                            },
                            onRange = {}
                        )
                        .clickable {}
                )
            }
        }
        // Plain click does not toggle via selectionClick.
        rule.onNodeWithTag("row").performMouseInput {
            moveTo(center)
            press()
            release()
        }
        rule.waitForIdle()
        assertEquals(emptySet<Int>(), selected)
        // Ctrl+click selects; Ctrl+click again deselects (two-way door).
        // keyDown/keyUp live on KeyInjectionScope, not the mouse scope;
        // the shared input dispatcher carries the held Ctrl into the
        // mouse press's keyboardModifiers.
        rule.onNodeWithTag("row").performKeyInput { keyDown(Key.CtrlLeft) }
        rule.onNodeWithTag("row").performMouseInput {
            press()
            release()
        }
        rule.onNodeWithTag("row").performKeyInput { keyUp(Key.CtrlLeft) }
        rule.waitForIdle()
        assertEquals(setOf(0), selected)
        rule.onNodeWithTag("row").performKeyInput { keyDown(Key.CtrlLeft) }
        rule.onNodeWithTag("row").performMouseInput {
            press()
            release()
        }
        rule.onNodeWithTag("row").performKeyInput { keyUp(Key.CtrlLeft) }
        rule.waitForIdle()
        assertEquals(emptySet<Int>(), selected)
    }

    @Test
    fun `ctrl drag toggles the band against the press snapshot`() {
        var selected by mutableStateOf<Set<Int>>(setOf(0))
        var base: Set<Int> = emptySet()
        var mode = BandSelectMode.REPLACE
        rule.setContent {
            val gridState = rememberLazyGridState()
            val band = rememberDragSelect(
                gridState = gridState,
                onStart = {},
                onRange = {},
                onEnd = {},
                selectionMode = selected.isNotEmpty(),
                onBandStart = { m -> mode = m; base = selected },
                onBandHits = { hits ->
                    selected = combineBandSelection(
                        base.map { it.toString() }.toSet(),
                        hits.map { it.toString() }.toSet(),
                        mode
                    ).map { it.toInt() }.toSet()
                },
                onBandEnd = {}
            )
            LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.size(320.dp, 320.dp).testTag("grid").then(band)
            ) {
                items(9) { index ->
                    Box(
                        Modifier.size(100.dp)
                            .background(if (index in selected) Color.Red else Color.Gray)
                            .clickable {}
                    )
                }
            }
        }
        // Ctrl+drag from tile 0 across tile 1: 0 toggles off, 1 on.
        rule.onNodeWithTag("grid").performMouseInput {
            moveTo(Offset(50f, 50f))
        }
        rule.onNodeWithTag("grid").performKeyInput { keyDown(Key.CtrlLeft) }
        rule.onNodeWithTag("grid").performMouseInput {
            press()
            moveTo(Offset(160f, 50f))
        }
        rule.waitForIdle()
        assertEquals(setOf(1), selected)
        // Retreating to tile 0 alone drops 1 again and keeps 0 off:
        // the band is a pure function of snapshot + rectangle.
        rule.onNodeWithTag("grid").performMouseInput {
            moveTo(Offset(60f, 50f))
        }
        rule.waitForIdle()
        assertEquals(emptySet<Int>(), selected)
        rule.onNodeWithTag("grid").performMouseInput { release() }
        rule.onNodeWithTag("grid").performKeyInput { keyUp(Key.CtrlLeft) }
        rule.waitForIdle()
        assertEquals(emptySet<Int>(), selected)
    }

    @Test
    fun `left side start bands across rows, body drag moves instead`() {
        var selected by mutableStateOf<Set<Int>>(emptySet())
        var base: Set<Int> = emptySet()
        var mode = BandSelectMode.REPLACE
        var moveDrags = 0
        rule.setContent {
            val listState = rememberLazyListState()
            val dragState = remember { ItemDragState() }
            val band = rememberDragSelect(
                listState = listState,
                onStart = {},
                onRange = {},
                onEnd = {},
                selectionMode = selected.isNotEmpty(),
                itemDragEnabled = true,
                onBandStart = { m -> mode = m; base = selected },
                onBandHits = { hits ->
                    selected = combineBandSelection(
                        base.map { it.toString() }.toSet(),
                        hits.map { it.toString() }.toSet(),
                        mode
                    ).map { it.toInt() }.toSet()
                },
                onBandEnd = {},
                moveZone = { _, local, size -> isRowMoveZone(local, size) }
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.size(400.dp, 300.dp).testTag("list").then(band)
            ) {
                items(6) { index ->
                    Box(
                        Modifier.fillMaxWidth().height(50.dp)
                            .background(if (index in selected) Color.Red else Color.Gray)
                            .itemDragSource(
                                state = dragState,
                                moveZone = { local, size -> isRowMoveZone(local, size) }
                            ) {
                                moveDrags++
                                DragPayload("row$index", 1, { _, _ -> }, {})
                            }
                            .clickable {}
                    )
                }
            }
        }
        // Press on the LEFT side of row 0 and sweep down across
        // rows: band selects, count grows, no move-drag starts.
        rule.onNodeWithTag("list").performMouseInput {
            moveTo(Offset(20f, 25f))
            press()
            moveTo(Offset(200f, 125f))
        }
        rule.waitForIdle()
        assertEquals(setOf(0, 1, 2), selected)
        assertEquals(0, moveDrags)
        // Shrink the band: rows fall out again (two-way).
        rule.onNodeWithTag("list").performMouseInput {
            moveTo(Offset(200f, 60f))
        }
        rule.waitForIdle()
        assertEquals(setOf(0, 1), selected)
        rule.onNodeWithTag("list").performMouseInput { release() }
        rule.waitForIdle()
        // Drag from the row BODY: move-drag starts, band does not.
        rule.onNodeWithTag("list").performMouseInput {
            moveTo(Offset(200f, 25f))
            press()
            moveTo(Offset(320f, 90f))
        }
        rule.waitForIdle()
        assertTrue(moveDrags > 0)
        assertEquals(setOf(0, 1), selected)
        rule.onNodeWithTag("list").performMouseInput { release() }
    }
}
