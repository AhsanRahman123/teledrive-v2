package com.drdisagree.teledrive.desktop

import java.io.File
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.StandardOpenOption
import kotlin.concurrent.thread

/**
 * Two instances sharing the database and TDLib session deadlock; the lock releases with the
 * process, even after a crash.
 *
 * A second launch does not just complain: it stamps a focus-request file
 * the running instance watches, so the existing window comes to the
 * front — what double-clicking the app icon again should do.
 */
class SingleInstanceLock(private val directory: File) {

    private var channel: FileChannel? = null

    @Volatile
    private var watching = false

    fun acquire(): Boolean = runCatching {
        directory.mkdirs()
        val opened = FileChannel.open(
            File(directory, LOCK_FILE).toPath(),
            StandardOpenOption.CREATE,
            StandardOpenOption.WRITE
        )
        // tryLock returns null across processes and throws within one JVM.
        val lock = try {
            opened.tryLock()
        } catch (e: OverlappingFileLockException) {
            null
        }
        if (lock == null) {
            opened.close()
            false
        } else {
            channel = opened
            true
        }
    }.getOrDefault(true)

    /** Called by a second launch that failed to acquire: ask the owner to surface. */
    fun requestFocusOfRunningInstance() {
        runCatching {
            directory.mkdirs()
            File(directory, FOCUS_FILE).writeText(System.currentTimeMillis().toString())
        }
    }

    /**
     * Called by the owning instance once its window exists. Polls the
     * focus-request file (a stamp a second launch rewrites) and invokes
     * [onFocusRequested] on the watcher thread for each new request.
     * Returns a stop function.
     */
    fun watchFocusRequests(onFocusRequested: () -> Unit): () -> Unit {
        watching = true
        val focusFile = File(directory, FOCUS_FILE)
        var lastStamp = runCatching { focusFile.readText() }.getOrDefault("")
        val watcher = thread(name = "single-instance-focus", isDaemon = true) {
            while (watching) {
                Thread.sleep(POLL_MS)
                val stamp = runCatching { focusFile.readText() }.getOrDefault(lastStamp)
                if (stamp.isNotEmpty() && stamp != lastStamp) {
                    lastStamp = stamp
                    runCatching { onFocusRequested() }
                }
            }
        }
        return {
            watching = false
            watcher.interrupt()
        }
    }

    private companion object {
        const val LOCK_FILE = "app.lock"
        const val FOCUS_FILE = "app.focus-request"
        const val POLL_MS = 400L
    }
}
