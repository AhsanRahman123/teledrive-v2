package com.drdisagree.teledrive.desktop.media.player.mpv

import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import java.nio.charset.StandardCharsets

/**
 * Minimal JNA binding for libmpv — only the calls the embedded player uses.
 *
 * The function set mirrors the P1 probe harness (MpvProbe.java), which proved
 * this exact binding shape against the bundled shinchiro libmpv-2.dll on
 * Pranto's PC: create -> set options (wid, hwdec, vo) -> initialize ->
 * command/property calls -> terminate_destroy. Property reads use the string
 * form throughout; the engine polls state instead of consuming the event
 * queue, which keeps every native call on one executor thread.
 */
internal interface LibMpv : Library {

    fun mpv_create(): Pointer?

    fun mpv_initialize(ctx: Pointer): Int

    fun mpv_set_option_string(ctx: Pointer, name: String, data: String): Int

    fun mpv_set_property_string(ctx: Pointer, name: String, data: String): Int

    fun mpv_get_property_string(ctx: Pointer, name: String): Pointer?

    fun mpv_command(ctx: Pointer, args: Pointer): Int

    fun mpv_free(data: Pointer)

    fun mpv_terminate_destroy(ctx: Pointer)

    companion object {
        /** Loads libmpv-2 (Windows) / libmpv (elsewhere); null when absent. */
        fun load(): LibMpv? = runCatching {
            Native.load("libmpv-2", LibMpv::class.java)
        }.recoverCatching {
            Native.load("libmpv", LibMpv::class.java)
        }.getOrNull()
    }
}

/** Builds the NULL-terminated UTF-8 argv array mpv_command expects. */
internal fun mpvArgs(vararg args: String): Pointer {
    val array = Memory((args.size + 1L) * Native.POINTER_SIZE)
    args.forEachIndexed { index, arg ->
        val bytes = arg.toByteArray(StandardCharsets.UTF_8)
        val memory = Memory(bytes.size + 1L)
        memory.write(0, bytes, 0, bytes.size)
        memory.setByte(bytes.size.toLong(), 0)
        array.setPointer(index.toLong() * Native.POINTER_SIZE, memory)
    }
    array.setPointer(args.size.toLong() * Native.POINTER_SIZE, Pointer.NULL)
    return array
}
