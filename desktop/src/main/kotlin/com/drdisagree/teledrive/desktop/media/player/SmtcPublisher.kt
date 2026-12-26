package com.drdisagree.teledrive.desktop.media.player

import com.drdisagree.teledrive.core.common.SafeLog
import com.sun.jna.Callback
import com.sun.jna.Function
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Platform
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.ptr.LongByReference
import com.sun.jna.ptr.PointerByReference
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicInteger

enum class SmtcPlaybackStatus { CLOSED, STOPPED, PLAYING, PAUSED }
enum class SmtcButton { PLAY, PAUSE, STOP, NEXT, PREVIOUS }

data class SmtcSnapshot(
    val title: String, val artist: String, val album: String,
    val status: SmtcPlaybackStatus, val positionMs: Long,
    val durationMs: Long, val coverPath: String?,
    val coverBytes: ByteArray? = null,
    val canSeek: Boolean, val canNext: Boolean, val canPrevious: Boolean
)

fun smtcSnapshot(
    title: String, artist: String, album: String,
    playing: Boolean, paused: Boolean, positionMs: Long,
    durationMs: Long, coverPath: String?,
    hasNext: Boolean, hasPrevious: Boolean,
    coverBytes: ByteArray? = null
): SmtcSnapshot {
    val dur = durationMs.coerceAtLeast(0)
    return SmtcSnapshot(
        title = title.ifBlank { "Pranto Drive" },
        artist = artist, album = album,
        status = when {
            playing && !paused -> SmtcPlaybackStatus.PLAYING
            paused -> SmtcPlaybackStatus.PAUSED
            else -> SmtcPlaybackStatus.STOPPED
        },
        positionMs = positionMs.coerceIn(0, if (dur > 0) dur else Long.MAX_VALUE),
        durationMs = dur, coverPath = coverPath, coverBytes = coverBytes,
        canSeek = dur > 0, canNext = hasNext, canPrevious = hasPrevious
    )
}

class SmtcHandlers(
    val onPlay: () -> Unit, val onPause: () -> Unit,
    val onNext: () -> Unit, val onPrevious: () -> Unit,
    val onStop: () -> Unit, val onSeek: (Long) -> Unit
)

fun dispatchSmtcButton(button: SmtcButton, h: SmtcHandlers) {
    when (button) {
        SmtcButton.PLAY -> h.onPlay()
        SmtcButton.PAUSE -> h.onPause()
        SmtcButton.STOP -> h.onStop()
        SmtcButton.NEXT -> h.onNext()
        SmtcButton.PREVIOUS -> h.onPrevious()
    }
}

/**
 * Windows SMTC publisher (RustyIsland proof slice, 2.1.26): publishes
 * the audio session to Windows media controls so the stock
 * RustyIsland music card shows cover/title and drives
 * play/pause/prev/next/seek. Volume in the island is Windows system
 * volume, not app volume — no claim otherwise. All WinRT calls run
 * on one dedicated MTA thread owning a hidden top-level window.
 * Any failure leaves playback untouched (logged, publisher off).
 */
object SmtcPublisher {
    private const val TAG = "SmtcPublisher"
    @Volatile private var worker: WindowsSmtc? = null

    fun publish(snapshot: SmtcSnapshot, handlers: SmtcHandlers) {
        if (!Platform.isWindows()) return
        runCatching {
            val w = worker ?: WindowsSmtc().also { worker = it; it.start() }
            w.enqueue(snapshot, handlers)
        }.onFailure { SafeLog.w(TAG, "SMTC publish failed", it) }
    }

    fun clear() {
        worker?.enqueueClear()
    }
}

private class WindowsSmtc {
    private sealed interface Cmd
    private data class Update(val s: SmtcSnapshot, val h: SmtcHandlers) : Cmd
    private object Clear : Cmd
    private val queue = LinkedBlockingQueue<Cmd>()
    @Volatile private var handlers: SmtcHandlers? = null

    fun enqueue(s: SmtcSnapshot, h: SmtcHandlers) { queue.offer(Update(s, h)) }
    fun enqueueClear() { queue.offer(Clear) }

    fun start() {
        Thread({ runLoop() }, "smtc-publisher").apply { isDaemon = true; start() }
    }

    // ---- WinRT plumbing ----
    private interface Combase : Library {
        fun RoInitialize(initType: Int): Int
        fun WindowsCreateString(src: Pointer, len: Int, out: PointerByReference): Int
        fun WindowsDeleteString(s: Pointer?): Int
        fun RoGetActivationFactory(cls: Pointer, iid: Pointer, out: PointerByReference): Int
        fun RoActivateInstance(cls: Pointer, out: PointerByReference): Int
    }
    private interface User32 : Library {
        fun RegisterClassExW(wc: WndClassEx): Short
        fun CreateWindowExW(
            ex: Int, cls: Pointer, name: Pointer?, style: Int,
            x: Int, y: Int, w: Int, h: Int,
            parent: Pointer?, menu: Pointer?, inst: Pointer?, param: Pointer?
        ): Pointer?
        fun DefWindowProcW(hwnd: Pointer?, msg: Int, wp: Long, lp: Long): Long
        fun PeekMessageW(msg: Msg, hwnd: Pointer?, min: Int, max: Int, remove: Int): Boolean
        fun TranslateMessage(msg: Msg): Boolean
        fun DispatchMessageW(msg: Msg): Long
        fun GetModuleHandleW(name: Pointer?): Pointer?
    }
    private interface WndProcCb : Callback {
        fun invoke(hwnd: Pointer?, msg: Int, wp: Long, lp: Long): Long
    }
    private interface Shell32 : Library {
        fun SetCurrentProcessExplicitAppUserModelID(id: Pointer): Int
    }

    @Structure.FieldOrder(
        "cbSize", "style", "wndProc", "clsExtra", "wndExtra", "instance",
        "icon", "cursor", "background", "menuName", "className", "iconSm"
    )
    class WndClassEx : Structure() {
        @JvmField var cbSize: Int = size()
        @JvmField var style: Int = 0
        @JvmField var wndProc: Pointer? = null
        @JvmField var clsExtra: Int = 0
        @JvmField var wndExtra: Int = 0
        @JvmField var instance: Pointer? = null
        @JvmField var icon: Pointer? = null
        @JvmField var cursor: Pointer? = null
        @JvmField var background: Pointer? = null
        @JvmField var menuName: Pointer? = null
        @JvmField var className: Pointer? = null
        @JvmField var iconSm: Pointer? = null
    }
    @Structure.FieldOrder("hwnd", "message", "wParam", "lParam", "time", "ptX", "ptY")
    class Msg : Structure() {
        @JvmField var hwnd: Pointer? = null
        @JvmField var message: Int = 0
        @JvmField var wParam: Long = 0
        @JvmField var lParam: Long = 0
        @JvmField var time: Int = 0
        @JvmField var ptX: Int = 0
        @JvmField var ptY: Int = 0
    }

    private val combase: Combase by lazy { Native.load("combase", Combase::class.java) }
    private val user32: User32 by lazy { Native.load("user32", User32::class.java) }

    private fun guid(text: String): Memory {
        val parts = text.trim('{', '}').split("-")
        val m = Memory(16)
        m.setInt(0, parts[0].toLong(16).toInt())
        m.setShort(4, parts[1].toInt(16).toShort())
        m.setShort(6, parts[2].toInt(16).toShort())
        val rest = parts[3] + parts[4]
        for (i in 0 until 8) {
            m.setByte(8L + i, rest.substring(i * 2, i * 2 + 2).toInt(16).toByte())
        }
        return m
    }

    private fun call(iface: Pointer, slot: Int, vararg args: Any?): Int {
        val vtbl = iface.getPointer(0)
        val fnPtr = vtbl.getPointer(slot.toLong() * Native.POINTER_SIZE)
        val fn = Function.getFunction(fnPtr, Function.ALT_CONVENTION)
        return fn.invokeInt(arrayOf(iface, *args))
    }
    private fun qi(iface: Pointer, iid: String): Pointer? {
        val out = PointerByReference()
        val hr = call(iface, 0, guid(iid), out)
        return if (hr == 0) out.value else null
    }
    private fun release(iface: Pointer?) {
        if (iface != null) runCatching { call(iface, 2) }
    }
    private fun hstring(text: String): Pointer? {
        val mem = Memory((text.length + 1) * 2L)
        mem.setWideString(0, text)
        val out = PointerByReference()
        val hr = combase.WindowsCreateString(mem, text.length, out)
        return if (hr == 0) out.value else null
    }
    private fun putString(iface: Pointer, slot: Int, text: String) {
        val hs = hstring(text) ?: return
        call(iface, slot, hs)
        combase.WindowsDeleteString(hs)
    }
    private fun getPtr(iface: Pointer, slot: Int): Pointer? {
        val out = PointerByReference()
        return if (call(iface, slot, out) == 0) out.value else null
    }

    // Delegate (IUnknown + Invoke) kept alive while registered.
    private interface QiCb : Callback {
        fun invoke(self: Pointer, iid: Pointer, ppv: Pointer): Int
    }
    private interface RefCb : Callback { fun invoke(self: Pointer): Int }
    private interface InvokeCb : Callback {
        fun invoke(self: Pointer, sender: Pointer?, args: Pointer?): Int
    }
    @Structure.FieldOrder("qi", "addRef", "release", "invoke")
    class HandlerVTable : Structure() {
        @JvmField var qi: Callback? = null
        @JvmField var addRef: Callback? = null
        @JvmField var release: Callback? = null
        @JvmField var invoke: Callback? = null
    }
    @Structure.FieldOrder("vtbl")
    class Handler : Structure() {
        @JvmField var vtbl: Pointer? = null
    }

    private val keepAlive = mutableListOf<Any>()
    private fun makeHandler(
        delegateIids: List<String>, onInvoke: (Pointer?) -> Unit
    ): Handler {
        val refs = AtomicInteger(1)
        val handler = Handler()
        val vtbl = HandlerVTable()
        val accepted = (listOf(
            "00000000-0000-0000-c000-000000000046",
            "94ea2b94-e9cc-49e0-c0ff-ee64ca8f5b90"
        ) + delegateIids).map { guid(it) }
        val qi = object : QiCb {
            override fun invoke(self: Pointer, iid: Pointer, ppv: Pointer): Int {
                val wanted = iid.getByteArray(0, 16)
                val ok = accepted.any {
                    it.getByteArray(0, 16).contentEquals(wanted)
                }
                return if (ok) {
                    ppv.setPointer(0, handler.pointer)
                    refs.incrementAndGet()
                    0
                } else {
                    ppv.setPointer(0, null)
                    0x80004002.toInt()
                }
            }
        }
        val addRef = object : RefCb {
            override fun invoke(self: Pointer) = refs.incrementAndGet()
        }
        val rel = object : RefCb {
            override fun invoke(self: Pointer) = refs.decrementAndGet()
        }
        val inv = object : InvokeCb {
            override fun invoke(self: Pointer, sender: Pointer?, args: Pointer?): Int {
                runCatching { onInvoke(args) }
                    .onFailure { SafeLog.w(TAG, "SMTC event failed", it) }
                return 0
            }
        }
        vtbl.qi = qi; vtbl.addRef = addRef; vtbl.release = rel; vtbl.invoke = inv
        vtbl.write()
        handler.vtbl = vtbl.pointer
        handler.write()
        keepAlive.addAll(listOf(handler, vtbl, qi, addRef, rel, inv, accepted))
        return handler
    }

    private var smtc: Pointer? = null
    private var smtc2: Pointer? = null
    private var updater: Pointer? = null
    private var buttonToken = 0L
    private var seekToken = 0L
    private var lastCoverKey: String? = null
    private var thumbKeep: List<Pointer?> = emptyList()
    private var lastMetaKey: String? = null
    private var lastPublishMs = 0L

    private fun runLoop() {
        runCatching { init() }
            .onFailure { SafeLog.w(TAG, "SMTC init failed; publisher off", it); return }
        val msg = Msg()
        while (true) {
            while (user32.PeekMessageW(msg, null, 0, 0, 1)) {
                user32.TranslateMessage(msg)
                user32.DispatchMessageW(msg)
            }
            val cmd = queue.poll(50, java.util.concurrent.TimeUnit.MILLISECONDS)
                ?: continue
            // Coalesce bursts: only the newest update matters.
            var latest: Cmd = cmd
            while (true) {
                val next = queue.poll() ?: break
                latest = next
            }
            runCatching {
                when (latest) {
                    is Update -> apply(latest.s, latest.h)
                    Clear -> clearSession()
                }
            }.onFailure { SafeLog.w(TAG, "SMTC update failed", it) }
        }
    }

    private fun init() {
        runCatching {
            val shell = Native.load("shell32", Shell32::class.java)
            val id = Memory(64).apply { setWideString(0, "PrantoDrive.V2") }
            shell.SetCurrentProcessExplicitAppUserModelID(id)
        }
        val hrInit = combase.RoInitialize(1)
        check(hrInit == 0 || hrInit == 1) { "RoInitialize hr=$hrInit" }
        // Hidden top-level anchor window.
        val className = Memory(64).apply { setWideString(0, "PrantoDriveSmtc") }
        val wndProcCb = object : WndProcCb {
            override fun invoke(hwnd: Pointer?, msg: Int, wp: Long, lp: Long): Long =
                user32.DefWindowProcW(hwnd, msg, wp, lp)
        }
        keepAlive.add(wndProcCb)
        val defProc = com.sun.jna.CallbackReference.getFunctionPointer(wndProcCb)
        val wc = WndClassEx().apply {
            wndProc = defProc
            instance = user32.GetModuleHandleW(null)
            this.className = className
        }
        user32.RegisterClassExW(wc)
        val hwnd = user32.CreateWindowExW(
            0, className, null, 0x80000000.toInt(), // WS_POPUP, never shown
            0, 0, 1, 1, null, null, wc.instance, null
        ) ?: error("CreateWindowExW failed")
        keepAlive.addAll(listOf(className, wc))
        val cls = hstring("Windows.Media.SystemMediaTransportControls")
            ?: error("class HSTRING")
        val interopOut = PointerByReference()
        val hrF = combase.RoGetActivationFactory(
            cls, guid("ddb0472d-c911-4a1f-86d9-dc3d71a95f5a"), interopOut
        )
        combase.WindowsDeleteString(cls)
        check(hrF == 0) { "RoGetActivationFactory hr=$hrF" }
        val interop = interopOut.value ?: error("no interop")
        val smtcOut = PointerByReference()
        val hrG = call(
            interop, 6, hwnd,
            guid("99fa3ff4-1742-42a6-902e-087d41f965ec"), smtcOut
        )
        release(interop)
        check(hrG == 0) { "GetForWindow hr=$hrG" }
        smtc = smtcOut.value ?: error("no SMTC")
        smtc2 = qi(smtc!!, "ea98d2f6-7f3c-4af2-a586-72889808efb1")
        updater = getPtr(smtc!!, 8)
        // Buttons.
        val buttonHandler = makeHandler(
            listOf(
                "1c5e12c2-345e-581c-b175-42ed567ccb2c",
                "0557e996-7b23-5bae-aa81-ea0d671143a4"
            )
        ) { args ->
            if (args == null) return@makeHandler
            val out = com.sun.jna.ptr.IntByReference()
            if (call(args, 6, out) == 0) {
                val button = when (out.value) {
                    0 -> SmtcButton.PLAY; 1 -> SmtcButton.PAUSE
                    2 -> SmtcButton.STOP; 6 -> SmtcButton.NEXT
                    7 -> SmtcButton.PREVIOUS; else -> null
                }
                val h = handlers
                if (button != null && h != null) dispatchSmtcButton(button, h)
            }
        }
        val tok = LongByReference()
        if (call(smtc!!, 32, buttonHandler.pointer, tok) == 0) {
            buttonToken = tok.value
        }
        // Seek requests.
        if (smtc2 != null) {
            val seekHandler = makeHandler(
                listOf(
                    "8b4d2fb8-4b11-5648-b287-20fe59891b33",
                    "44e34f15-bdc0-50a7-ace4-39e91fb753f1"
                )
            ) { args ->
                if (args == null) return@makeHandler
                val out = LongByReference()
                if (call(args, 6, out) == 0) {
                    handlers?.onSeek(out.value / 10_000)
                }
            }
            val tok2 = LongByReference()
            if (call(smtc2!!, 13, seekHandler.pointer, tok2) == 0) {
                seekToken = tok2.value
            }
        }
        SafeLog.d(TAG, "SMTC ready (seek=${smtc2 != null})")
    }

    private fun apply(s: SmtcSnapshot, h: SmtcHandlers) {
        handlers = h
        val c = smtc ?: return
        val now = System.currentTimeMillis()
        val metaKey = "${s.title}|${s.artist}|${s.album}|${s.coverPath}|" +
            "${s.coverBytes?.size}|${s.canNext}|${s.canPrevious}"
        if (metaKey != lastMetaKey) {
            lastMetaKey = metaKey
            call(c, 13, 1.toByte()) // IsPlayEnabled
            call(c, 17, 1.toByte()) // IsPauseEnabled
            call(c, 15, 1.toByte()) // IsStopEnabled
            call(c, 27, (if (s.canNext) 1 else 0).toByte())
            call(c, 25, (if (s.canPrevious) 1 else 0).toByte())
            updater?.let { up ->
                call(up, 7, 1) // Type = Music
                putString(up, 9, "PrantoDrive.V2")
                getPtr(up, 12)?.let { music ->
                    putString(music, 7, s.title)
                    putString(music, 11, s.artist)
                    putString(music, 9, s.artist)
                    qi(music, "00368462-97d3-44b9-b00f-008afcefaf18")?.let { m2 ->
                        putString(m2, 7, s.album)
                        release(m2)
                    }
                    release(music)
                }
                val coverKey = s.coverPath ?: s.coverBytes?.let { "bytes:${it.size}" }
                if (coverKey != lastCoverKey) {
                    lastCoverKey = coverKey
                    setThumbnail(up, s.coverBytes)
                }
                call(up, 17) // Update
            }
        }
        val status = when (s.status) {
            SmtcPlaybackStatus.PLAYING -> 3
            SmtcPlaybackStatus.PAUSED -> 4
            SmtcPlaybackStatus.STOPPED -> 2
            SmtcPlaybackStatus.CLOSED -> 0
        }
        call(c, 7, status)
        // Timeline at most ~1/s unless metadata changed.
        if (smtc2 != null && (now - lastPublishMs >= 900 || metaKey == lastMetaKey)) {
            lastPublishMs = now
            publishTimeline(s)
        }
        call(c, 11, 1.toByte()) // IsEnabled
    }

    private fun publishTimeline(s: SmtcSnapshot) {
        val cls = hstring(
            "Windows.Media.SystemMediaTransportControlsTimelineProperties"
        ) ?: return
        val out = PointerByReference()
        val hr = combase.RoActivateInstance(cls, out)
        combase.WindowsDeleteString(cls)
        if (hr != 0) return
        val raw = out.value ?: return
        val tl = qi(raw, "5125316a-c3a2-475b-8507-93534dc88f15") ?: run {
            release(raw); return
        }
        val ticks = { ms: Long -> ms * 10_000 }
        call(tl, 7, 0L)                       // StartTime
        call(tl, 9, ticks(s.durationMs))      // EndTime
        call(tl, 11, 0L)                      // MinSeekTime
        call(tl, 13, ticks(s.durationMs))     // MaxSeekTime
        call(tl, 15, ticks(s.positionMs))     // Position
        call(smtc2!!, 12, tl)
        release(tl); release(raw)
    }

    private fun setThumbnail(updater: Pointer, bytes: ByteArray?) {
        if (bytes == null || bytes.isEmpty()) {
            call(updater, 11, null as Pointer?)
            return
        }
        runCatching {
            val cls = hstring("Windows.Storage.Streams.InMemoryRandomAccessStream")
                ?: return
            val streamOut = PointerByReference()
            val hr = combase.RoActivateInstance(cls, streamOut)
            combase.WindowsDeleteString(cls)
            if (hr != 0) return
            val stream = streamOut.value ?: return
            // DataWriter factory.
            val dwCls = hstring("Windows.Storage.Streams.DataWriter") ?: return
            val facOut = PointerByReference()
            val hrF = combase.RoGetActivationFactory(
                dwCls, guid("338c67c2-8b84-4c2b-9c50-7b8767847a1f"), facOut
            )
            combase.WindowsDeleteString(dwCls)
            if (hrF != 0) { release(stream); return }
            val factory = facOut.value ?: return
            val writerOut = PointerByReference()
            val hrW = call(factory, 6, stream, writerOut)
            release(factory)
            if (hrW != 0) { release(stream); return }
            val writer = writerOut.value ?: return
            val data = Memory(bytes.size.toLong()).apply { write(0, bytes, 0, bytes.size) }
            call(writer, 12, bytes.size, data) // WriteBytes
            val opOut = PointerByReference()
            if (call(writer, 29, opOut) == 0) { // StoreAsync
                val op = opOut.value
                if (op != null) {
                    waitAsync(op)
                    release(op)
                }
            }
            // RandomAccessStreamReference.CreateFromStream
            val refCls = hstring(
                "Windows.Storage.Streams.RandomAccessStreamReference"
            ) ?: return
            val statOut = PointerByReference()
            val hrS = combase.RoGetActivationFactory(
                refCls, guid("857309dc-3fbf-4e7d-986f-ef3b1a07a964"), statOut
            )
            combase.WindowsDeleteString(refCls)
            if (hrS != 0) { release(writer); release(stream); return }
            val statics = statOut.value ?: return
            val refOut = PointerByReference()
            val hrR = call(statics, 8, stream, refOut) // CreateFromStream
            release(statics)
            if (hrR == 0 && refOut.value != null) {
                call(updater, 11, refOut.value)
                thumbKeep.forEach { release(it) }
                thumbKeep = listOf(refOut.value, writer, stream)
                keepAlive += data
            } else {
                release(writer); release(stream)
            }
        }.onFailure { SafeLog.w(TAG, "SMTC thumbnail failed", it) }
    }

    private fun waitAsync(op: Pointer) {
        val info = qi(op, "00000036-0000-0000-c000-000000000046") ?: return
        val deadline = System.currentTimeMillis() + 3_000
        while (System.currentTimeMillis() < deadline) {
            val status = com.sun.jna.ptr.IntByReference()
            if (call(info, 7, status) != 0) break
            if (status.value != 0) break // not Started
            Thread.sleep(10)
        }
        release(info)
    }

    private fun clearSession() {
        handlers = null
        lastMetaKey = null
        lastCoverKey = null
        smtc?.let { c ->
            call(c, 7, 0) // Closed
            call(c, 11, 0.toByte())
        }
        updater?.let { up ->
            call(up, 16) // ClearAll
            call(up, 17) // Update
        }
    }

    private companion object { const val TAG = "SmtcPublisher" }
}
