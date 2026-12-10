package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.common.SafeLog
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Platform
import com.sun.jna.Structure

/** Transport actions a keyboard's media keys can ask for. */
enum class MediaKeyAction { PLAY_PAUSE, NEXT, PREVIOUS, STOP }

/**
 * Windows media keys for both players (parity 156/286).
 *
 * The playing surface registers its transport handlers here; the most
 * recent registration wins (a video over a background song, the mini
 * player's song otherwise). On Windows the transport keys
 * (play/pause, next, previous, stop) are registered as global
 * hotkeys through JNA, so they reach the app even when another
 * window has focus — background playback included. Volume keys are
 * deliberately not taken over: they belong to the system.
 *
 * This is the hotkey route, not full SMTC: the Windows volume flyout
 * will not show the app, but the keyboard keys work everywhere.
 * In-window media keys are handled by the players themselves.
 */
object MediaKeyHub {

    class Handlers(
        val onPlayPause: () -> Unit,
        val onNext: () -> Unit = {},
        val onPrevious: () -> Unit = {},
        val onStop: () -> Unit = {}
    )

    private val registrations = mutableListOf<Pair<Any, Handlers>>()
    private var hotkeysStarted = false

    /** Registers [handlers] under [owner]; returns the unregister action. */
    @Synchronized
    fun register(owner: Any, handlers: Handlers): () -> Unit {
        registrations.removeAll { it.first === owner }
        registrations += owner to handlers
        startHotkeysLocked()
        return {
            synchronized(this) { registrations.removeAll { it.first === owner } }
        }
    }

    fun dispatch(action: MediaKeyAction) {
        val handlers = synchronized(this) { registrations.lastOrNull()?.second }
            ?: return
        runCatching {
            when (action) {
                MediaKeyAction.PLAY_PAUSE -> handlers.onPlayPause()
                MediaKeyAction.NEXT -> handlers.onNext()
                MediaKeyAction.PREVIOUS -> handlers.onPrevious()
                MediaKeyAction.STOP -> handlers.onStop()
            }
        }.onFailure { SafeLog.w(TAG, "Media key $action failed", it) }
    }

    private fun startHotkeysLocked() {
        if (hotkeysStarted || !Platform.isWindows()) return
        hotkeysStarted = true
        Thread({ WindowsMediaHotkeys.run() }, "media-hotkeys").apply {
            isDaemon = true
            start()
        }
    }

    private const val TAG = "MediaKeys"
}

/** RegisterHotKey + a GetMessage loop on its own thread (Windows). */
private object WindowsMediaHotkeys {

    private const val WM_HOTKEY = 0x0312
    private const val VK_MEDIA_NEXT_TRACK = 0xB0
    private const val VK_MEDIA_PREV_TRACK = 0xB1
    private const val VK_MEDIA_STOP = 0xB2
    private const val VK_MEDIA_PLAY_PAUSE = 0xB3

    private val keys = listOf(
        1 to (VK_MEDIA_PLAY_PAUSE to MediaKeyAction.PLAY_PAUSE),
        2 to (VK_MEDIA_NEXT_TRACK to MediaKeyAction.NEXT),
        3 to (VK_MEDIA_PREV_TRACK to MediaKeyAction.PREVIOUS),
        4 to (VK_MEDIA_STOP to MediaKeyAction.STOP)
    )

    fun run() {
        runCatching {
            val user32 = Native.load("user32", User32Hotkeys::class.java)
            val actionsById = mutableMapOf<Int, MediaKeyAction>()
            for ((id, keyAndAction) in keys) {
                val (virtualKey, action) = keyAndAction
                // No modifiers: the media key itself. If another app
                // already owns one, that key simply stays theirs.
                if (user32.RegisterHotKey(null, id, 0, virtualKey)) {
                    actionsById[id] = action
                } else {
                    SafeLog.w("MediaKeys", "Media key $action already owned elsewhere")
                }
            }
            if (actionsById.isEmpty()) return
            val message = Msg()
            while (user32.GetMessageA(message, null, 0, 0) > 0) {
                if (message.message == WM_HOTKEY) {
                    actionsById[message.wParam.toInt()]?.let { action ->
                        MediaKeyHub.dispatch(action)
                    }
                }
            }
        }.onFailure { SafeLog.w("MediaKeys", "Media hotkeys unavailable", it) }
    }

    @Structure.FieldOrder(
        "hwnd", "message", "wParam", "lParam", "time", "ptX", "ptY"
    )
    class Msg : Structure() {
        @JvmField var hwnd: com.sun.jna.Pointer? = null
        @JvmField var message: Int = 0
        @JvmField var wParam: Long = 0
        @JvmField var lParam: Long = 0
        @JvmField var time: Int = 0
        @JvmField var ptX: Int = 0
        @JvmField var ptY: Int = 0
    }

    interface User32Hotkeys : Library {
        fun RegisterHotKey(
            hwnd: com.sun.jna.Pointer?,
            id: Int,
            modifiers: Int,
            virtualKey: Int
        ): Boolean

        fun GetMessageA(
            message: Msg,
            hwnd: com.sun.jna.Pointer?,
            filterMin: Int,
            filterMax: Int
        ): Int
    }
}
