package com.drdisagree.teledrive.presentation.files

import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.sync.Mutex

/**
 * One import/transfer batch at a time (guardian F3). Two imports
 * started close together (picker + drag-drop, two drops while the
 * first batch still hashes in its pre-scan) used to race on the
 * single pending duplicate / folder-conflict / name-conflict sheet:
 * the second sheet overwrote the first and that batch never
 * imported and never messaged — silent loss of an upload batch.
 *
 * The permit is held from the first pre-scan until the batch
 * reaches a terminal state, across sheet waits: whichever
 * continuation finishes or cancels the batch releases it. A batch
 * that must wait says so through [acquire]'s onQueued callback —
 * queued is never silent either. Release is token-checked, so a
 * stale or double release can never unlock the next batch's permit.
 */
class SerialBatchGate {

    class Permit internal constructor()

    private val mutex = Mutex()
    private val holder = AtomicReference<Permit?>(null)

    val isBusy: Boolean get() = holder.get() != null

    /**
     * Take the permit, waiting in line if another batch holds it.
     * [onQueued] fires once, only when this batch actually has to
     * wait, so the caller can name the queue truthfully.
     */
    suspend fun acquire(onQueued: () -> Unit = {}): Permit {
        val permit = Permit()
        if (!mutex.tryLock()) {
            onQueued()
            mutex.lock()
        }
        holder.set(permit)
        return permit
    }

    /** Release [permit]; stale, double and null releases are no-ops. */
    fun release(permit: Permit?) {
        if (permit != null && holder.compareAndSet(permit, null)) {
            mutex.unlock()
        }
    }
}
