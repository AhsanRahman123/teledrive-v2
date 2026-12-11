package com.drdisagree.teledrive.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * What the shell status bar says about the place on show: how many
 * items it holds and, while a selection exists, how much is
 * selected (Arke status bar: count + selection size). Screens
 * publish; the shell renders. In split view each pane publishes
 * under its own owner and the bar follows the most recent publisher
 * — the pane the user last touched.
 */
data class ShellStatus(
    val itemCount: Int,
    val selectedCount: Int = 0,
    val selectedBytes: Long = 0L,
    /** Extra truthful note, e.g. a filter is narrowing the list. */
    val note: String? = null
)

class ShellStatusState {
    private val byOwner = mutableStateMapOf<String, ShellStatus>()
    var latestOwner by mutableStateOf<String?>(null)
        private set

    val current: ShellStatus?
        get() = latestOwner?.let { byOwner[it] } ?: byOwner.values.lastOrNull()

    fun publish(owner: String, status: ShellStatus) {
        byOwner[owner] = status
        latestOwner = owner
    }

    fun clear(owner: String) {
        byOwner.remove(owner)
        if (latestOwner == owner) latestOwner = byOwner.keys.lastOrNull()
    }
}

val LocalShellStatusState = staticCompositionLocalOf<ShellStatusState?> { null }

/** Publishes this screen's counts to the shell status bar while composed. */
@Composable
fun PublishShellStatus(owner: String, status: ShellStatus) {
    val state = LocalShellStatusState.current ?: return
    SideEffect { state.publish(owner, status) }
    DisposableEffect(state, owner) {
        onDispose { state.clear(owner) }
    }
}
