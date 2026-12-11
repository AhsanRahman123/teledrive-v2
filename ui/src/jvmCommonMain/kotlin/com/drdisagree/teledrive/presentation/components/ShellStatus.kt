package com.drdisagree.teledrive.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow

/**
 * What the shell status bar says about the place on show: how many
 * items it holds and, while a selection exists, how much is
 * selected (Arke status bar: count + selection size). Screens
 * publish; the shell renders. In split view each pane publishes
 * and the bar follows the most recent publisher — the pane the
 * user last touched.
 */
data class ShellStatus(
    val itemCount: Int,
    val selectedCount: Int = 0,
    val selectedBytes: Long = 0L,
    /** Extra truthful note, e.g. a filter is narrowing the list. */
    val note: String? = null
)

class ShellStatusState {
    // Keyed by publisher instance, not by owner name: two composed
    // instances can share an owner (both split panes on the root
    // folder, or the outgoing and incoming screens of a navigation
    // transition), and disposing one must never clear the other's
    // status — the survivor would not recompose to republish, and
    // the bar would go blank over a populated place.
    private val byPublisher = mutableStateMapOf<Any, ShellStatus>()
    private val publishOrder = mutableListOf<Any>()
    private var latestPublisher by mutableStateOf<Any?>(null)

    val current: ShellStatus?
        get() = latestPublisher?.let { byPublisher[it] }
            ?: byPublisher.values.lastOrNull()

    fun publish(publisher: Any, status: ShellStatus) {
        byPublisher[publisher] = status
        publishOrder.remove(publisher)
        publishOrder.add(publisher)
        latestPublisher = publisher
    }

    fun clear(publisher: Any) {
        byPublisher.remove(publisher)
        publishOrder.remove(publisher)
        if (latestPublisher == publisher) {
            latestPublisher = publishOrder.lastOrNull()
        }
    }
}

val LocalShellStatusState = staticCompositionLocalOf<ShellStatusState?> { null }

/**
 * Publishes this screen's counts to the shell status bar while
 * composed. [owner] names the place for readability; the entry is
 * keyed by this composition instance (see [ShellStatusState]).
 *
 * [status] is a lambda, evaluated inside [snapshotFlow], not a
 * value computed by the calling scope. The counts mix inputs that
 * arrive two different ways: StateFlow-backed screen state (folders,
 * selection), which reaches here by recomposition with a fresh
 * lambda, and paging presentation (itemSnapshotList / loadState),
 * which is snapshot state that updates without recomposing the
 * scope this call sits in — the grid scope recomposes when a page
 * lands, this one may not, so a value computed at the call site
 * stayed at the pre-paging count over a populated place
 * (ShellLayoutRenderTest: stuck at "1 items", never "2 items").
 * snapshotFlow subscribes directly to every snapshot read inside
 * the lambda, so a page landing republishes regardless of which
 * scopes recompose; [rememberUpdatedState] feeds it the freshest
 * lambda, so StateFlow-driven changes republish too, and the
 * SideEffect covers the recomposition path directly. Publishing
 * writes only [ShellStatusState], which the lambda never reads,
 * so this cannot loop.
 */
@Composable
fun PublishShellStatus(owner: String, status: () -> ShellStatus) {
    val state = LocalShellStatusState.current ?: return
    val publisher = remember { Any() }
    val currentStatus by rememberUpdatedState(status)
    LaunchedEffect(state, publisher) {
        snapshotFlow { currentStatus() }
            .collect { state.publish(publisher, it) }
    }
    SideEffect { state.publish(publisher, status()) }
    DisposableEffect(state, publisher) {
        onDispose { state.clear(publisher) }
    }
}

/**
 * Flow form: publishes every emission while composed. Prefer this
 * when the counts come from StateFlows — collecting the flow
 * directly cannot go stale the way a lambda capturing a StateFlow
 * value can if the scope holding the lambda does not recompose
 * (rememberUpdatedState only refreshes on recomposition). The
 * flow should be remembered by the caller so collection does not
 * restart on every recomposition.
 */
@Composable
fun PublishShellStatus(owner: String, statusFlow: Flow<ShellStatus>) {
    val state = LocalShellStatusState.current ?: return
    val publisher = remember { Any() }
    LaunchedEffect(state, publisher, statusFlow) {
        statusFlow.collect { state.publish(publisher, it) }
    }
    DisposableEffect(state, publisher) {
        onDispose { state.clear(publisher) }
    }
}
