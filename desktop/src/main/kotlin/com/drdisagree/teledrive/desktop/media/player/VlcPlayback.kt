package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.common.SafeLog
import com.sun.jna.NativeLibrary
import java.io.File
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery

/**
 * Prefers the bundled libVLC (Windows, macOS, Linux AppImage), then the distro or system VLC;
 * without either, previews keep the external player.
 */
object VlcPlayback {

    @Volatile
    private var factoryReady = false

    private val cachedFactory: MediaPlayerFactory? by lazy {
        runCatching { createFactory() }
            .onFailure { SafeLog.w(TAG, "Inline playback unavailable: ${it.message}") }
            .getOrNull()
            .also { factoryReady = true }
    }

    /** True once the (slow, native) factory creation has finished. */
    val isFactoryReady: Boolean get() = factoryReady

    /**
     * Start factory creation on a background thread (2.1.7): first
     * video open used to create libVLC synchronously inside
     * composition — a frozen black Preparing screen — instead of in
     * parallel with the stream resolve/download.
     */
    fun prewarm() {
        if (factoryReady || disabled) return
        Thread({ runCatching { cachedFactory } }, "vlc-prewarm")
            .apply { isDaemon = true }
            .start()
    }

    // The kill switch is checked on every access, not only when the
    // lazy first runs: in a shared test JVM another test may touch
    // the factory before the switch is set, and a cached native
    // factory then wedges the headless viewer-open gate
    // (UncompletedCoroutinesError) depending on test order.
    val factory: MediaPlayerFactory?
        get() = if (disabled) null else cachedFactory

    val available: Boolean get() = factory != null

    private val disabled: Boolean
        get() = System.getProperty("teledrive.disableMpv") == "true"

    /**
     * A dedicated LibVLC instance carrying a subtitle appearance's
     * factory arguments (old app PC-19, restored). Appearance is
     * instance configuration, so an appearance swap builds one of
     * these, proves a player from it live, and only then retires the
     * previous instance (see [PlayerSession]). Null when instance
     * creation fails; the caller keeps the current player untouched.
     */
    fun createAppearanceFactory(appearanceArguments: List<String>): MediaPlayerFactory? {
        if (disabled) return null
        return runCatching { createFactory(LIBVLC_ARGS + appearanceArguments) }
            .onFailure {
                SafeLog.w(TAG, "Appearance instance unavailable: ${it.message}")
            }
            .getOrNull()
    }

    private fun createFactory(): MediaPlayerFactory = createFactory(LIBVLC_ARGS)

    private fun createFactory(arguments: List<String>): MediaPlayerFactory {
        // Same headless-CI kill switch as libmpv (see MpvPlayback).
        check(System.getProperty("teledrive.disableMpv") != "true") {
            "native playback disabled by teledrive.disableMpv"
        }
        val bundle = bundled()
        return if (bundle != null) {
            bundle.plugins?.let { setPluginPath(it) }
            NativeLibrary.addSearchPath("libvlc", bundle.libraries.absolutePath)
            NativeLibrary.addSearchPath("libvlccore", bundle.libraries.absolutePath)
            MediaPlayerFactory(null as NativeDiscovery?, arguments)
        } else {
            MediaPlayerFactory(NativeDiscovery(), arguments)
        }
    }

    private fun bundled(): VlcBundle? {
        appImageBundle()?.let { return it }
        val root = System.getProperty("compose.application.resources.dir")
            ?.let { File(it, "vlc") }
            ?: return null
        if (File(root, "libvlc.dll").exists()) return VlcBundle(root, null)

        val libraries = File(root, "lib")
        if (!File(libraries, "libvlc.dylib").exists()) return null
        return VlcBundle(libraries, File(root, "plugins").takeIf { it.isDirectory })
    }

    private fun appImageBundle(): VlcBundle? {
        val libraries = System.getenv("APPDIR")?.let { File(it, "usr/lib") } ?: return null
        if (!File(libraries, "libvlc.so.5").exists()) return null
        return VlcBundle(libraries, File(libraries, "vlc/plugins").takeIf { it.isDirectory })
    }

    private fun setPluginPath(plugins: File) {
        runCatching { PosixLibC.INSTANCE.setenv(PLUGIN_ENV_NAME, plugins.absolutePath, 1) }
            .onFailure { SafeLog.w(TAG, "Could not point libVLC at the bundled plugins") }
    }

    private val LIBVLC_ARGS = listOf("--no-video-title-show", "--quiet")
    private const val PLUGIN_ENV_NAME = "VLC_PLUGIN_PATH"
    private const val TAG = "VlcPlayback"
}
