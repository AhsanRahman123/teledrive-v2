package com.drdisagree.teledrive.desktop.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged

/**
 * App-wide guard for viewer shortcut keys (2.1.2 PDF verdict): W/E
 * switch files, Delete trashes, arrows page — none of that may fire
 * while the user is typing in a search/find/page box. A focused
 * Compose text field does not consume plain letter keys in the
 * bubble phase, so the preview shell's key handler used to switch
 * files mid-word ("inside the search box they are also making those
 * commands — don't do that").
 *
 * Every text field inside a viewer reports its focus here through
 * [reportTextInputFocus]; the shell checks [ViewerTextInputFocus]
 * before acting on a shortcut. Counting (not a boolean) keeps two
 * fields handing focus to each other from dropping the guard.
 */
class TextInputFocusGuard {
    // Owner tokens, not a bare counter (viewer overhaul
    // 2026-12-21): a field disposed while focused, or a focus
    // event lost across a native surface, leaked the count and
    // W/E stayed GUARD_BLOCKED in every later viewer. Each
    // field holds one token and releases exactly that token;
    // reset() on a fresh preview session clears any token a
    // previous session leaked (no field of the new session can
    // be focused before it composes).
    private val owners = mutableSetOf<Long>()
    private var nextToken = 0L
    private var focusedCount by mutableIntStateOf(0)

    val isTextInputFocused: Boolean get() = focusedCount > 0
    val focusedFieldCount: Int get() = focusedCount

    @Synchronized
    fun acquire(): Long {
        val token = ++nextToken
        owners += token
        focusedCount = owners.size
        return token
    }

    @Synchronized
    fun release(token: Long) {
        if (owners.remove(token)) focusedCount = owners.size
    }

    @Synchronized
    fun reset() {
        owners.clear()
        focusedCount = 0
    }
}

/** The one guard the preview shell and its viewers share. */
object ViewerTextInputFocus {
    val guard = TextInputFocusGuard()

    val isTextInputFocused: Boolean get() = guard.isTextInputFocused
}

/** Reports this field's focus to [ViewerTextInputFocus] while composed. */
@Composable
fun Modifier.reportTextInputFocus(): Modifier {
    val held = remember { longArrayOf(0L) }
    DisposableEffect(Unit) {
        onDispose {
            if (held[0] != 0L) {
                ViewerTextInputFocus.guard.release(held[0])
                held[0] = 0L
            }
        }
    }
    return onFocusChanged { state ->
        if (state.isFocused && held[0] == 0L) {
            held[0] = ViewerTextInputFocus.guard.acquire()
        } else if (!state.isFocused && held[0] != 0L) {
            ViewerTextInputFocus.guard.release(held[0])
            held[0] = 0L
        }
    }
}
