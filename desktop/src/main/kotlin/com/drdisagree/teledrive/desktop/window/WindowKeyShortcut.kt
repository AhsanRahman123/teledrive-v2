package com.drdisagree.teledrive.desktop.window

import com.drdisagree.teledrive.core.common.SafeLog
import com.sun.jna.platform.win32.User32
import java.awt.Component
import java.awt.EventQueue
import java.awt.KeyboardFocusManager
import java.awt.KeyEventDispatcher
import java.awt.Window
import java.awt.event.KeyEvent
import java.awt.event.WindowEvent
import java.awt.event.WindowFocusListener
import javax.swing.SwingUtilities
import javax.swing.Timer

/**
 * The F11 auto-repeat latch, pure so it can be pinned by tests.
 *
 * A press toggles once per physical hold. The latch clears on a
 * real KEY_RELEASED, or when the native poller sees the key up on
 * two consecutive polls while the window is active. It never
 * clears on a single GetAsyncKeyState reading taken while the
 * window is not foreground — that reading returns 0 when another
 * process holds focus, which is exactly the mid-transition state
 * that swallowed the first F11 exit in 2.1.4. Every swallowed
 * press is reported through [onSwallowed] for the field log.
 */
internal class F11Latch(
    private val onSwallowed: () -> Unit = {}
) {
    var isDown: Boolean = false
        private set
    private var consecutiveUps = 0

    /** True when this press should toggle fullscreen. */
    fun press(): Boolean {
        if (isDown) {
            onSwallowed()
            return false
        }
        isDown = true
        consecutiveUps = 0
        return true
    }

    fun release() {
        isDown = false
        consecutiveUps = 0
    }

    /** Focus gained/lost: a physically-down key arms the latch. */
    fun focusSync(physicallyDown: Boolean) {
        if (physicallyDown) {
            isDown = true
            consecutiveUps = 0
        }
        // Key-up on focus sync never clears: the reading is not
        // trustworthy while focus is moving. The poller (window
        // active, two ups) or a real release clears it.
    }

    /** One native poll. Returns true when the latch just cleared. */
    fun poll(physicallyDown: Boolean, windowActive: Boolean): Boolean {
        if (!isDown) return false
        if (physicallyDown || !windowActive) {
            consecutiveUps = 0
            return false
        }
        consecutiveUps++
        if (consecutiveUps >= 2) {
            release()
            return true
        }
        return false
    }
}

/**
 * Whether an F11/Esc event belongs to this window. A null source
 * is accepted while fullscreen (this is the only app window, and
 * Esc/F11 must never be rejectable in fullscreen — that is the
 * trap shape), otherwise the window must be focused or active.
 */
internal fun keyBelongsToWindow(
    sourceMatchesWindow: Boolean?,
    windowFocused: Boolean,
    windowActive: Boolean,
    fullscreen: Boolean
): Boolean = when (sourceMatchesWindow) {
    true -> true
    false -> false
    null -> fullscreen || windowFocused || windowActive
}

/**
 * Routes F11 and Escape at the AWT window level rather than through
 * the Compose focus tree (restored from the old PC player, where
 * this was learned the hard way; v2 dropped it and 2.1.0's video
 * fullscreen trapped the desktop — F11/Esc died with focus).
 *
 * A KeyEventDispatcher is consulted before the event reaches any
 * component, so neither key can die in the focus chain, whichever
 * child (native canvas, dialog, owned window) currently holds it.
 * Escape is consumed only when [onEscape] claims it (viewer layer
 * or fullscreen exit); otherwise it passes through untouched.
 * Compose's key-up event can also be lost when fullscreen changes
 * or focus moves, so the short native-state poll recovers the F11
 * pressed latch even when KEY_RELEASED is not delivered here.
 *
 * Every F11 press outcome is logged (toggled / swallowed by the
 * latch / rejected by the belongs check): the 2.1.4 first-cycle
 * failure was silent, and a silent swallow must never happen again.
 */
internal class WindowKeyShortcut(
    private val window: Window,
    private val onToggleFullscreen: () -> Unit,
    private val onEscape: () -> Boolean,
    private val isFullscreen: () -> Boolean = { false }
) {
    private var installed = false
    private val latch = F11Latch(
        onSwallowed = {
            SafeLog.w(
                "DesktopWindow",
                "F11 press swallowed by latch " +
                    "(active=${window.isActive} focused=${window.isFocused} " +
                    "fullscreen=${isFullscreen()})"
            )
        }
    )

    private val releasePoller = Timer(RELEASE_POLL_INTERVAL_MS) { event ->
        if (latch.poll(isF11PhysicallyDown(), window.isActive)) {
            (event.source as Timer).stop()
        }
    }.apply {
        isRepeats = true
        isCoalesce = true
    }

    private val dispatcher = KeyEventDispatcher(::dispatchKeyEvent)

    private val focusListener = object : WindowFocusListener {
        override fun windowGainedFocus(event: WindowEvent) {
            synchronizeWithPhysicalKeyState()
        }

        override fun windowLostFocus(event: WindowEvent) {
            // Do not blindly clear the latch on focus loss: the key may still be held.
            // The native poller will re-arm it as soon as Windows reports key-up.
            synchronizeWithPhysicalKeyState()
        }
    }

    fun install() {
        onEventThread {
            if (installed) return@onEventThread
            KeyboardFocusManager.getCurrentKeyboardFocusManager()
                .addKeyEventDispatcher(dispatcher)
            window.addWindowFocusListener(focusListener)
            installed = true
            synchronizeWithPhysicalKeyState()
        }
    }

    fun dispose() {
        onEventThread {
            if (!installed) return@onEventThread
            KeyboardFocusManager.getCurrentKeyboardFocusManager()
                .removeKeyEventDispatcher(dispatcher)
            window.removeWindowFocusListener(focusListener)
            releasePoller.stop()
            latch.release()
            installed = false
        }
    }

    private fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.VK_ESCAPE &&
            event.keyCode != KeyEvent.VK_F11
        ) {
            return false
        }
        if (!belongsToThisWindow(event)) {
            if (event.id == KeyEvent.KEY_PRESSED) {
                SafeLog.w(
                    "DesktopWindow",
                    "Key ${event.keyCode} rejected by belongs check " +
                        "(source=${event.source?.javaClass?.simpleName} " +
                        "active=${window.isActive} focused=${window.isFocused} " +
                        "fullscreen=${isFullscreen()})"
                )
            }
            return false
        }
        if (event.keyCode == KeyEvent.VK_ESCAPE) {
            if (event.id != KeyEvent.KEY_PRESSED) return false
            return runCatching { onEscape() }.getOrElse { failure ->
                SafeLog.w("DesktopWindow", "Escape handling failed", failure)
                false
            }
        }

        return when (event.id) {
            KeyEvent.KEY_PRESSED -> {
                if (latch.press()) {
                    SafeLog.d(
                        "DesktopWindow",
                        "F11 press toggling fullscreen " +
                            "(active=${window.isActive} " +
                            "focused=${window.isFocused} " +
                            "fullscreen=${isFullscreen()})"
                    )
                    try {
                        onToggleFullscreen()
                    } catch (failure: Throwable) {
                        SafeLog.w("DesktopWindow", "F11 toggle failed", failure)
                    }
                }
                startReleasePolling()
                true
            }

            KeyEvent.KEY_RELEASED -> {
                latch.release()
                releasePoller.stop()
                true
            }

            else -> false
        }
    }

    private fun belongsToThisWindow(event: KeyEvent): Boolean {
        val source = event.source as? Component
        val sourceWindow = when (source) {
            is Window -> source
            null -> null
            else -> SwingUtilities.getWindowAncestor(source)
        }
        val matches: Boolean? = if (sourceWindow == null) {
            null
        } else {
            // Include owned dialogs/popups, but never intercept
            // keys from another app window.
            var candidate: Window? = sourceWindow
            var found = false
            while (candidate != null) {
                if (candidate === window) {
                    found = true
                    break
                }
                candidate = candidate.owner
            }
            found
        }
        return keyBelongsToWindow(
            sourceMatchesWindow = matches,
            windowFocused = window.isFocused,
            windowActive = window.isActive,
            fullscreen = isFullscreen()
        )
    }

    private fun synchronizeWithPhysicalKeyState() {
        latch.focusSync(isF11PhysicallyDown())
        if (latch.isDown) startReleasePolling()
    }

    private fun startReleasePolling() {
        if (!releasePoller.isRunning) releasePoller.start()
    }

    private fun isF11PhysicallyDown(): Boolean {
        if (!com.sun.jna.Platform.isWindows()) return false
        return runCatching {
            // Windows sets the high-order bit while the virtual key is physically down.
            User32.INSTANCE.GetAsyncKeyState(KeyEvent.VK_F11).toInt() < 0
        }.getOrDefault(false)
    }

    private fun onEventThread(action: () -> Unit) {
        if (EventQueue.isDispatchThread()) {
            action()
        } else {
            EventQueue.invokeLater { action() }
        }
    }

    private companion object {
        const val RELEASE_POLL_INTERVAL_MS = 25
    }
}
