package com.drdisagree.teledrive.desktop.media.player.mpv

import com.drdisagree.teledrive.core.common.SafeLog
import com.sun.jna.NativeLibrary
import java.io.File

/**
 * Availability of the libmpv engine (Phase 5, Option A — the engine the
 * P1/P2 probes chose on Pranto's PC).
 *
 * The player renders through the `wid` window handle, which libmpv supports
 * on Windows (and X11). macOS has no wid path in libmpv, so the engine only
 * reports available on Windows/Linux; elsewhere the desktop player keeps the
 * libVLC path. Prefers the bundled libmpv-2.dll from the app resources
 * (packaged from the shinchiro build the P1 probe used), then a system
 * install discoverable by JNA.
 */
object MpvPlayback {

    private val cachedLib: LibMpv? by lazy {
        runCatching { createLib() }
            .onFailure { SafeLog.w(TAG, "libmpv unavailable: ${it.message}") }
            .getOrNull()
    }

    // Kill switch checked on every access, not only at lazy init:
    // a shared test JVM may load the native lib before the switch
    // is set, after which it must still report unavailable (see
    // VlcPlayback).
    private val disabled: Boolean
        get() = System.getProperty("teledrive.disableMpv") == "true"

    val available: Boolean get() = !disabled && cachedLib != null

    internal fun library(): LibMpv? = if (disabled) null else cachedLib

    private fun createLib(): LibMpv? {
        // Diagnostics / headless-CI kill switch: native load can wedge
        // on machines without a usable GPU/audio stack.
        if (System.getProperty("teledrive.disableMpv") == "true") return null
        if (!widSupported()) return null
        bundledDir()?.let { dir ->
            NativeLibrary.addSearchPath("libmpv-2", dir.absolutePath)
            NativeLibrary.addSearchPath("libmpv", dir.absolutePath)
        }
        return LibMpv.load()
    }

    private fun widSupported(): Boolean {
        val os = System.getProperty("os.name").lowercase()
        return os.contains("win") || os.contains("linux")
    }

    private fun bundledDir(): File? {
        val root = System.getProperty("compose.application.resources.dir")
            ?.let { File(it, "mpv") }
            ?: return null
        val dll = File(root, "libmpv-2.dll")
        val so = File(root, "libmpv.so.2")
        return root.takeIf { dll.exists() || so.exists() }
    }

    private const val TAG = "MpvPlayback"
}
