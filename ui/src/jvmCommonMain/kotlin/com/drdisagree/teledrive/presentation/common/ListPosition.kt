package com.drdisagree.teledrive.presentation.common

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle

/**
 * Held in saved state: some devices destroy the activity behind the player, which would reset the
 * list to the top.
 */
class ListPosition(private val state: SavedStateHandle) {

    val index: Int get() = state[KEY_INDEX] ?: 0
    val offset: Int get() = state[KEY_OFFSET] ?: 0

    /**
     * Optional sink for position changes, set by an owner that persists
     * positions beyond saved state (Files uses it for the per-folder view
     * memory, so a folder reopens where it was left even after relaunch).
     */
    var onChange: ((index: Int, offset: Int) -> Unit)? = null

    /**
     * False while an owner is still seeding the position from
     * persisted memory. Restore must wait for the seed: it used to
     * run first, see (0, 0), mark itself restored, and the seeded
     * scroll position then never applied — returning to a folder
     * landed at the top (field test 2.1.0 #5).
     */
    var restoreReady by mutableStateOf(true)

    fun remember(index: Int, offset: Int) {
        state[KEY_INDEX] = index
        state[KEY_OFFSET] = offset
        onChange?.invoke(index, offset)
    }

    private companion object {
        const val KEY_INDEX = "list-index"
        const val KEY_OFFSET = "list-offset"
    }
}

/**
 * Each new page is another chance to reach a deep position, and scrolling to the end asks Paging
 * for the next one.
 */
@Composable
fun LazyGridState.rememberPosition(position: ListPosition, itemCount: Int) {
    var restored by remember { mutableStateOf(false) }

    LaunchedEffect(this, itemCount, restored, position.restoreReady) {
        if (restored || itemCount == 0 || !position.restoreReady) {
            return@LaunchedEffect
        }
        val target = position.index
        if (target == 0 && position.offset == 0) {
            restored = true
            return@LaunchedEffect
        }
        scrollToItem(minOf(target, itemCount - 1), restoredScrollOffset(target, position.offset))
        if (itemCount > target) restored = true
    }

    LaunchedEffect(this) {
        snapshotFlow { firstVisibleItemIndex to firstVisibleItemScrollOffset }
            .collect { (index, offset) -> if (restored) position.remember(index, offset) }
    }
}

@Composable
fun LazyListState.rememberPosition(position: ListPosition, itemCount: Int) {
    var restored by remember { mutableStateOf(false) }

    LaunchedEffect(this, itemCount, restored, position.restoreReady) {
        if (restored || itemCount == 0 || !position.restoreReady) {
            return@LaunchedEffect
        }
        val target = position.index
        if (target == 0 && position.offset == 0) {
            restored = true
            return@LaunchedEffect
        }
        scrollToItem(minOf(target, itemCount - 1), restoredScrollOffset(target, position.offset))
        if (itemCount > target) restored = true
    }

    LaunchedEffect(this) {
        snapshotFlow { firstVisibleItemIndex to firstVisibleItemScrollOffset }
            .collect { (index, offset) -> if (restored) position.remember(index, offset) }
    }
}

/**
 * A restored position at the first item is the top, whole
 * (2.1.5 Files verdict: folder 1222's first row title clipped
 * in half in settled frames). Remembering a partial offset
 * into item 0 reopens the folder mid-row; deeper positions
 * keep their exact offset.
 */
fun restoredScrollOffset(index: Int, offset: Int): Int =
    if (index <= 0) 0 else offset.coerceAtLeast(0)
