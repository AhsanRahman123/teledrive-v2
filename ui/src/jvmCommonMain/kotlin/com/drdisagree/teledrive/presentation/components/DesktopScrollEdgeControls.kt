package com.drdisagree.teledrive.presentation.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Jump controls for long lists. Item 16: the down arrow reaches the
 * TRUE end in one tap, paged or not — it keeps jumping to the last
 * loaded item while paging appends more, with a working indicator,
 * until the count stops growing (end of pagination). Landing is
 * exact (scrollToItem, not an animation that stops short).
 */
@Composable
fun DesktopScrollEdgeControls(
    state: LazyListState,
    modifier: Modifier = Modifier,
    vertical: Boolean = false
) {
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    if (!state.canScrollBackward && !state.canScrollForward && !working) return
    ScrollEdgeControlRow(
        modifier = modifier,
        vertical = vertical,
        working = working,
        onTop = {
            scope.launch {
                if (state.layoutInfo.totalItemsCount > 0) state.scrollToItem(0)
            }
        },
        onBottom = {
            if (working) return@ScrollEdgeControlRow
            scope.launch {
                working = true
                try {
                    var lastCount = -1
                    var guard = 0
                    while (guard++ < MAX_LOAD_ROUNDS) {
                        val count = state.layoutInfo.totalItemsCount
                        if (count <= 0) break
                        state.scrollToItem(count - 1)
                        if (count == lastCount) break
                        lastCount = count
                        // Give paging a chance to append the next page;
                        // if nothing arrives, we are at the true end.
                        delay(PAGE_WAIT_MS)
                        if (state.layoutInfo.totalItemsCount == count) {
                            // One more settle check for a slow page.
                            delay(PAGE_WAIT_MS)
                            if (state.layoutInfo.totalItemsCount == count) break
                        }
                    }
                    val count = state.layoutInfo.totalItemsCount
                    if (count > 0) state.scrollToItem(count - 1)
                } finally {
                    working = false
                }
            }
        }
    )
}

@Composable
fun DesktopScrollEdgeControls(
    state: LazyGridState,
    modifier: Modifier = Modifier,
    vertical: Boolean = false
) {
    val scope = rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    if (!state.canScrollBackward && !state.canScrollForward && !working) return
    ScrollEdgeControlRow(
        modifier = modifier,
        vertical = vertical,
        working = working,
        onTop = {
            scope.launch {
                if (state.layoutInfo.totalItemsCount > 0) state.scrollToItem(0)
            }
        },
        onBottom = {
            if (working) return@ScrollEdgeControlRow
            scope.launch {
                working = true
                try {
                    var lastCount = -1
                    var guard = 0
                    while (guard++ < MAX_LOAD_ROUNDS) {
                        val count = state.layoutInfo.totalItemsCount
                        if (count <= 0) break
                        state.scrollToItem(count - 1)
                        if (count == lastCount) break
                        lastCount = count
                        delay(PAGE_WAIT_MS)
                        if (state.layoutInfo.totalItemsCount == count) {
                            delay(PAGE_WAIT_MS)
                            if (state.layoutInfo.totalItemsCount == count) break
                        }
                    }
                    val count = state.layoutInfo.totalItemsCount
                    if (count > 0) state.scrollToItem(count - 1)
                } finally {
                    working = false
                }
            }
        }
    )
}

@Composable
fun DesktopScrollEdgeControls(
    state: ScrollState,
    modifier: Modifier = Modifier,
    vertical: Boolean = false
) {
    val scope = rememberCoroutineScope()
    if (!state.canScrollBackward && !state.canScrollForward) return
    ScrollEdgeControlRow(
        modifier = modifier,
        vertical = vertical,
        working = false,
        onTop = { scope.launch { state.animateScrollTo(0) } },
        onBottom = { scope.launch { state.animateScrollTo(state.maxValue) } }
    )
}

@Composable
private fun ScrollEdgeControlRow(
    modifier: Modifier,
    working: Boolean,
    onTop: () -> Unit,
    onBottom: () -> Unit,
    vertical: Boolean = false
) {
    // Vertical = reserved right gutter (live F10): the pill
    // never floats over row text/size again.
    val pillModifier = modifier
        .zIndex(2f)
        .clip(RoundedCornerShape(24.dp))
        .background(MaterialTheme.colorScheme.surface)
    if (vertical) {
        Column(
            modifier = pillModifier,
            verticalArrangement = Arrangement.spacedBy(0.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ScrollEdgeButtons(working, onTop, onBottom)
        }
    } else {
        Row(
            modifier = pillModifier,
            horizontalArrangement = Arrangement.spacedBy(0.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScrollEdgeButtons(working, onTop, onBottom)
        }
    }
}

@Composable
private fun ScrollEdgeButtons(
    working: Boolean,
    onTop: () -> Unit,
    onBottom: () -> Unit
) {
        TooltipIconButton(
            tooltip = "Go to first item",
            onClick = onTop
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowUp,
                contentDescription = "Go to first item"
            )
        }
        if (working) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp).padding(2.dp),
                strokeWidth = 2.dp
            )
        } else {
            TooltipIconButton(
                tooltip = "Go to last item",
                onClick = onBottom
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Go to last item"
                )
            }
        }
    }
}

private const val MAX_LOAD_ROUNDS = 200
private const val PAGE_WAIT_MS = 350L
