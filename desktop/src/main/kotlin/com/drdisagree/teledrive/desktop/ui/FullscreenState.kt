package com.drdisagree.teledrive.desktop.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The one fullscreen phase every door reads (2.1.5 audit). */
enum class FullscreenPhase {
    WINDOWED,
    ENTERING,
    FULLSCREEN,
    EXITING
}

/** Which door asked, for the transition log. */
enum class FullscreenSource {
    BUTTON,
    F11,
    ESC,
    F_KEY,
    OS
}

/**
 * Applies fullscreen to one real window. The executor owns the
 * native snapshot (style/placement/geometry on Windows, the
 * placement triple elsewhere); it never decides direction — the
 * holder does, from its phase alone. [enter]/[exit] may throw;
 * [isFullscreen] must then tell the truth about the window so the
 * holder can settle on the real phase and the next toggle retries.
 */
interface FullscreenExecutor {
    val isFullscreen: Boolean
    fun enter()
    fun exit()
}

/**
 * The single fullscreen state holder, remembered outside the
 * window so it survives any window recreation.
 *
 * Before 2.1.5 "is fullscreen" had five answers (native snapshot,
 * a Compose mirror, windowState.placement, the F11 latch, a plain
 * var wiring the toggle) and the first cycle desynced: button
 * enter worked, F11 would not exit, button exit worked, then F11
 * worked. Now button, F11, Esc and F all call [toggle] /
 * [requestFullscreen] / [handleEscape] here, the button label
 * reads [phase], and every request and settle is logged with its
 * source and generation — a swallowed or doubled toggle can no
 * longer hide.
 *
 * Requests during ENTERING/EXITING coalesce: the last target wins
 * and is applied once the current transition settles, so a
 * snapshot is never taken from a half-transition window.
 */
class FullscreenStateHolder(
    private val log: (String) -> Unit = {}
) {
    var phase: FullscreenPhase by mutableStateOf(FullscreenPhase.WINDOWED)
        private set

    var generation: Long = 0
        private set

    /** True while fullscreen or on the way in — what the button shows. */
    val isFullscreen: Boolean
        get() = phase == FullscreenPhase.FULLSCREEN ||
            phase == FullscreenPhase.ENTERING

    private var executor: FullscreenExecutor? = null
    private var attachedToken: Any? = null
    private var pendingTarget: Boolean? = null
    private val escapeLayers = mutableListOf<() -> Boolean>()

    /**
     * Binds the executor for one window instance. A stale [detach]
     * (an old window disposing after a new one attached) never
     * clears the live attachment — the plain-var wiring bug class.
     */
    fun attach(token: Any, executor: FullscreenExecutor) {
        attachedToken = token
        this.executor = executor
        phase = if (executor.isFullscreen) {
            FullscreenPhase.FULLSCREEN
        } else {
            FullscreenPhase.WINDOWED
        }
        pendingTarget = null
        log("fullscreen attach phase=$phase executorFullscreen=${executor.isFullscreen}")
    }

    fun detach(token: Any) {
        if (attachedToken !== token) {
            log("fullscreen detach ignored (stale window) phase=$phase")
            return
        }
        attachedToken = null
        executor = null
        log("fullscreen detach phase=$phase")
    }

    fun toggle(source: FullscreenSource) {
        // Toggle against the target, not the settled phase: during
        // EXITING the target is windowed, so a toggle asks back in.
        val target = when (phase) {
            FullscreenPhase.FULLSCREEN, FullscreenPhase.ENTERING -> true
            FullscreenPhase.WINDOWED, FullscreenPhase.EXITING -> false
        }
        requestFullscreen(!target, source)
    }

    fun requestFullscreen(want: Boolean, source: FullscreenSource) {
        when (phase) {
            FullscreenPhase.ENTERING, FullscreenPhase.EXITING -> {
                pendingTarget = want
                log(
                    "fullscreen request coalesced source=$source want=$want " +
                        "phase=$phase gen=$generation"
                )
                return
            }

            FullscreenPhase.FULLSCREEN if want -> {
                log("fullscreen request no-op source=$source want=true phase=$phase gen=$generation")
                return
            }

            FullscreenPhase.WINDOWED if !want -> {
                log("fullscreen request no-op source=$source want=false phase=$phase gen=$generation")
                return
            }

            else -> Unit
        }
        val activeExecutor = executor
        if (activeExecutor == null) {
            log("fullscreen request dropped source=$source want=$want: no window attached")
            return
        }
        generation++
        val gen = generation
        val before = phase
        phase = if (want) FullscreenPhase.ENTERING else FullscreenPhase.EXITING
        log(
            "fullscreen transition source=$source gen=$gen $before -> $phase " +
                "executorFullscreen=${activeExecutor.isFullscreen}"
        )
        try {
            if (want) activeExecutor.enter() else activeExecutor.exit()
            phase = if (want) FullscreenPhase.FULLSCREEN else FullscreenPhase.WINDOWED
            log(
                "fullscreen settled source=$source gen=$gen phase=$phase " +
                    "executorFullscreen=${activeExecutor.isFullscreen}"
            )
        } catch (failure: Throwable) {
            // Settle on the window's truth; the next toggle from any
            // door retries the same direction.
            phase = if (activeExecutor.isFullscreen) {
                FullscreenPhase.FULLSCREEN
            } else {
                FullscreenPhase.WINDOWED
            }
            log(
                "fullscreen transition failed source=$source gen=$gen " +
                    "phase=$phase error=${failure.message}"
            )
        }
        val pending = pendingTarget
        pendingTarget = null
        if (pending != null && pending != isFullscreen) {
            requestFullscreen(pending, source)
        }
    }

    /**
     * Registers a viewer layer (info panel, find bar, menu) that
     * gets first claim on Escape. Layers form a stack: the newest
     * is asked first, and a stale unregister never clears a newer
     * layer.
     */
    fun registerEscapeHandler(handler: () -> Boolean): () -> Unit {
        escapeLayers += handler
        return { escapeLayers.remove(handler) }
    }

    /**
     * The one Escape ladder: top viewer layer, then exit
     * fullscreen, then pass through for back handling. Escape
     * during a transition is an exit request, never a pass-through
     * to back-navigation while the window is borderless.
     */
    fun handleEscape(): Boolean {
        for (layer in escapeLayers.asReversed()) {
            if (runCatching { layer() }.getOrDefault(false)) {
                log("fullscreen escape consumed by viewer layer phase=$phase")
                return true
            }
        }
        return if (phase != FullscreenPhase.WINDOWED) {
            requestFullscreen(false, FullscreenSource.ESC)
            true
        } else {
            false
        }
    }
}
