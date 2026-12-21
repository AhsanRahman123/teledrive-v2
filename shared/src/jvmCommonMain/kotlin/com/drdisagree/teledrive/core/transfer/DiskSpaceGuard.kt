package com.drdisagree.teledrive.core.transfer

import com.drdisagree.teledrive.core.common.SafeLog
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/**
 * vc254 nearly-full-disk guard, PC-shaped. PC import reads originals in
 * place, so what can still fill the disk is growth: split-part scratch,
 * the sealed staging copy, and download cache parts. Before growing,
 * wait in bounded polls for space to free up (another transfer finishing
 * and deleting its scratch is the usual way); after the bound, report
 * truthfully so the caller can fail-with-retry instead of silently
 * hard-failing and losing the queue, or filling the disk mid-write.
 *
 * Unknown free space never blocks: some filesystems report 0 for
 * "unknown", and blocking every transfer on that would be worse than
 * the guard. But 0 on a directory that EXISTS is a genuinely full
 * disk (File.usableSpace returns 0 there too) — guardian F5: the
 * guard waited on a nearly-full disk yet waved transfers through at
 * exactly 0 free, the mid-write failure it exists to prevent. So 0
 * means full when the directory exists, unknown only when it does
 * not (probe cannot run) or the probe reports negative.
 */
object DiskSpaceGuard {

    const val WAIT_MS = 120_000L
    const val POLL_MS = 5_000L
    const val MARGIN_BYTES = 96L * 1024 * 1024
    const val RETRY_AFTER_SECONDS = 120

    fun hasRoom(
        freeBytes: Long,
        neededBytes: Long,
        marginBytes: Long = MARGIN_BYTES,
        directoryExists: Boolean = true
    ): Boolean = when {
        freeBytes < 0 -> true
        freeBytes == 0L && !directoryExists -> true
        else -> freeBytes >= neededBytes + marginBytes
    }

    /**
     * True when [neededBytes] fits in [directory] (now or within the
     * bounded wait), false when the bound expired. [onWaiting] is called
     * once when waiting starts so the row can name its stage truthfully;
     * [checkControl] runs each poll so pause/cancel answer inside the
     * wait. Test seams shorten the bound/poll.
     */
    suspend fun awaitRoom(
        directory: File,
        neededBytes: Long,
        marginBytes: Long = MARGIN_BYTES,
        waitMs: Long = WAIT_MS,
        pollMs: Long = POLL_MS,
        freeBytes: () -> Long = { directory.usableSpace },
        onWaiting: suspend () -> Unit = {},
        checkControl: suspend () -> Unit = {}
    ): Boolean {
        if (hasRoom(freeBytes(), neededBytes, marginBytes, directory.exists())) return true
        SafeLog.w(
            "DiskSpaceGuard",
            "Waiting for disk space: need $neededBytes + margin $marginBytes, " +
                "free ${freeBytes()} in ${directory.absolutePath}"
        )
        onWaiting()
        var waitedMs = 0L
        while (!hasRoom(freeBytes(), neededBytes, marginBytes, directory.exists())) {
            checkControl()
            if (waitedMs >= waitMs) {
                SafeLog.w(
                    "DiskSpaceGuard",
                    "Disk space wait expired after ${waitMs}ms; " +
                        "free ${freeBytes()}, need $neededBytes"
                )
                return false
            }
            delay(pollMs.milliseconds)
            waitedMs += pollMs
        }
        SafeLog.d("DiskSpaceGuard", "Disk space freed; continuing")
        return true
    }
}

/** Bounded disk wait expired; the transfer retries later, queue kept. */
class DiskSpaceException(val neededBytes: Long) :
    Exception("Not enough disk space for $neededBytes bytes")
