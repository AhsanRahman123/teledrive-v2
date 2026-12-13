package com.drdisagree.teledrive.desktop.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * One fullscreen state holder (2.1.5 audit): button, F11, Esc and F
 * all read and drive the same phase, so the first cycle —
 * button enter, F11 exit, button enter, F11 exit, the exact
 * reported sequence — cannot desync.
 */
class FullscreenStateTest {

    private class FakeExecutor : FullscreenExecutor {
        override var isFullscreen: Boolean = false
            private set
        var enters = 0
        var exits = 0
        var failEnter = false
        var failExit = false
        var onEnter: (() -> Unit)? = null
        var onExit: (() -> Unit)? = null

        override fun enter() {
            enters++
            onEnter?.invoke()
            if (failEnter) throw IllegalStateException("enter failed")
            isFullscreen = true
        }

        override fun exit() {
            exits++
            onExit?.invoke()
            if (failExit) throw IllegalStateException("exit failed")
            isFullscreen = false
        }
    }

    private fun holderWith(
        executor: FakeExecutor,
        logs: MutableList<String> = mutableListOf()
    ): FullscreenStateHolder {
        val holder = FullscreenStateHolder(log = { logs += it })
        holder.attach("window", executor)
        return holder
    }

    @Test
    fun `reported sequence button F11 button F11 agrees both directions`() {
        val executor = FakeExecutor()
        val holder = holderWith(executor)

        holder.toggle(FullscreenSource.BUTTON)
        assertEquals(FullscreenPhase.FULLSCREEN, holder.phase)
        assertTrue(holder.isFullscreen)

        holder.toggle(FullscreenSource.F11)
        assertEquals(FullscreenPhase.WINDOWED, holder.phase)
        assertFalse(holder.isFullscreen)

        holder.toggle(FullscreenSource.BUTTON)
        assertEquals(FullscreenPhase.FULLSCREEN, holder.phase)

        holder.toggle(FullscreenSource.F11)
        assertEquals(FullscreenPhase.WINDOWED, holder.phase)
        assertEquals(2, executor.enters)
        assertEquals(2, executor.exits)
    }

    @Test
    fun `every enter door pairs with every exit door`() {
        val enters = listOf(
            FullscreenSource.BUTTON, FullscreenSource.F11, FullscreenSource.F_KEY
        )
        val exits = listOf(
            FullscreenSource.BUTTON, FullscreenSource.F11,
            FullscreenSource.ESC, FullscreenSource.F_KEY
        )
        for (enter in enters) {
            for (exit in exits) {
                val executor = FakeExecutor()
                val holder = holderWith(executor)
                repeat(2) {
                    holder.toggle(enter)
                    assertEquals(
                        "enter via $enter",
                        FullscreenPhase.FULLSCREEN, holder.phase
                    )
                    if (exit == FullscreenSource.ESC) {
                        assertTrue(holder.handleEscape())
                    } else {
                        holder.toggle(exit)
                    }
                    assertEquals(
                        "exit via $exit after $enter",
                        FullscreenPhase.WINDOWED, holder.phase
                    )
                }
            }
        }
    }

    @Test
    fun `requesting the current state is a logged no-op`() {
        val executor = FakeExecutor()
        val logs = mutableListOf<String>()
        val holder = holderWith(executor, logs)

        holder.requestFullscreen(false, FullscreenSource.F11)
        assertEquals(0, executor.exits)

        holder.requestFullscreen(true, FullscreenSource.BUTTON)
        holder.requestFullscreen(true, FullscreenSource.F11)
        holder.requestFullscreen(true, FullscreenSource.F_KEY)
        assertEquals(1, executor.enters)
        assertEquals(FullscreenPhase.FULLSCREEN, holder.phase)
        assertTrue(logs.any { it.contains("no-op") })
    }

    @Test
    fun `toggle during entering coalesces to the last target`() {
        val executor = FakeExecutor()
        val holder = holderWith(executor)
        executor.onEnter = { holder.toggle(FullscreenSource.F11) }

        holder.toggle(FullscreenSource.BUTTON)

        assertEquals(FullscreenPhase.WINDOWED, holder.phase)
        assertEquals(1, executor.enters)
        assertEquals(1, executor.exits)
    }

    @Test
    fun `toggle during exiting re-enters after settle`() {
        val executor = FakeExecutor()
        val holder = holderWith(executor)
        holder.toggle(FullscreenSource.BUTTON)
        executor.onExit = { holder.toggle(FullscreenSource.F11) }

        holder.toggle(FullscreenSource.BUTTON)

        assertEquals(FullscreenPhase.FULLSCREEN, holder.phase)
        assertEquals(2, executor.enters)
        assertEquals(1, executor.exits)
    }

    @Test
    fun `executor failure keeps the true phase and the next toggle retries`() {
        val executor = FakeExecutor()
        val holder = holderWith(executor)

        executor.failEnter = true
        holder.toggle(FullscreenSource.BUTTON)
        assertEquals(FullscreenPhase.WINDOWED, holder.phase)

        executor.failEnter = false
        holder.toggle(FullscreenSource.F11)
        assertEquals(FullscreenPhase.FULLSCREEN, holder.phase)

        executor.failExit = true
        holder.toggle(FullscreenSource.F11)
        assertEquals(FullscreenPhase.FULLSCREEN, holder.phase)
        assertTrue(holder.isFullscreen)

        executor.failExit = false
        holder.toggle(FullscreenSource.BUTTON)
        assertEquals(FullscreenPhase.WINDOWED, holder.phase)
    }

    @Test
    fun `stale detach never clears the live attachment`() {
        val first = FakeExecutor()
        val second = FakeExecutor()
        val holder = FullscreenStateHolder()
        holder.attach("window-1", first)
        holder.attach("window-2", second)
        holder.detach("window-1")

        holder.toggle(FullscreenSource.F11)

        assertEquals(0, first.enters)
        assertEquals(1, second.enters)
        assertEquals(FullscreenPhase.FULLSCREEN, holder.phase)
    }

    @Test
    fun `escape ladder layer first then exit then pass through`() {
        val executor = FakeExecutor()
        val holder = holderWith(executor)
        holder.toggle(FullscreenSource.BUTTON)

        var layerOpen = true
        val unregister = holder.registerEscapeHandler {
            if (layerOpen) {
                layerOpen = false
                true
            } else {
                false
            }
        }
        // First Esc closes the layer, fullscreen stays.
        assertTrue(holder.handleEscape())
        assertEquals(FullscreenPhase.FULLSCREEN, holder.phase)
        // Second Esc exits fullscreen.
        assertTrue(holder.handleEscape())
        assertEquals(FullscreenPhase.WINDOWED, holder.phase)
        // Windowed with nothing open: pass through for back handling.
        assertFalse(holder.handleEscape())
        unregister()
    }

    @Test
    fun `escape stack is top first and stale unregister keeps newer layer`() {
        val executor = FakeExecutor()
        val holder = holderWith(executor)
        val order = mutableListOf<String>()
        val unregisterOld = holder.registerEscapeHandler {
            order += "old"
            false
        }
        holder.registerEscapeHandler {
            order += "new"
            true
        }
        unregisterOld()

        assertTrue(holder.handleEscape())
        assertEquals(listOf("new"), order)
    }

    @Test
    fun `every transition is logged with source and generation`() {
        val executor = FakeExecutor()
        val logs = mutableListOf<String>()
        val holder = holderWith(executor, logs)

        holder.toggle(FullscreenSource.BUTTON)
        holder.toggle(FullscreenSource.F11)

        assertTrue(logs.any { it.contains("source=BUTTON") && it.contains("gen=") })
        assertTrue(logs.any { it.contains("source=F11") && it.contains("gen=") })
    }
}
