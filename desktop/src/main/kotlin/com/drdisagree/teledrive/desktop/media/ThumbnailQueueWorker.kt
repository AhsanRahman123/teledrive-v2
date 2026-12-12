package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.media.ThumbnailQueueProgress
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.data.local.dao.ThumbnailJobDao
import com.drdisagree.teledrive.data.local.dao.ThumbnailPolicyDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Drains the durable thumbnail queue in the background (audit item 255).
 *
 * The Thumbnail manager's "Generate" only enqueued forced jobs; nothing
 * ever worked them, so the queue grew and no thumbnail appeared until
 * the file happened to be browsed. This worker is the missing half:
 * it takes ready jobs (forced first, then oldest — the DAO's order),
 * generates each through the same [ThumbnailStore] browsing uses, and
 * removes the job on success. A job that produces nothing records an
 * attempt and retries with backoff; after [MAX_ATTEMPTS] it stays in
 * the queue as failed, where the queue screen's Retry resets it.
 *
 * Pause is honoured at both levels the queue screen offers: the global
 * pause stops the worker entirely, and per-item pauses are excluded by
 * the DAO's ready query. Resume needs no signal — the loop polls, so a
 * resumed (or newly queued) job is picked up within one poll interval.
 */
class ThumbnailQueueWorker(
    private val thumbnailJobDao: ThumbnailJobDao,
    private val thumbnailPolicyDao: ThumbnailPolicyDao,
    private val thumbnailStore: ThumbnailStore
) {

    /** Starts the drain loop in [scope]; it runs until the scope ends. */
    fun start(scope: CoroutineScope) {
        scope.launch {
            while (isActive) {
                val processed = runCatching { drainOnce() }
                    .onFailure { SafeLog.w(TAG, "thumbnail queue drain failed", it) }
                    .getOrDefault(0)
                delay(if (processed > 0) BUSY_POLL_MS else IDLE_POLL_MS)
            }
        }
    }

    /**
     * Works one batch of ready jobs and returns how many were attempted.
     * Zero when the queue is globally paused or nothing is ready.
     */
    suspend fun drainOnce(now: Long = System.currentTimeMillis()): Int {
        if (thumbnailPolicyDao.isQueuePaused()) {
            ThumbnailQueueProgress.idle()
            return 0
        }
        // Dead jobs out: files that can never thumbnail (gone, or a
        // type with no thumbnail) and already exhausted retries are
        // pruned instead of sitting in the queue forever looking
        // like work waiting to happen.
        runCatching {
            val dead = thumbnailJobDao.failedUnsupportedFileIds()
            if (dead.isNotEmpty()) thumbnailJobDao.delete(dead)
        }
        val jobs = thumbnailJobDao.nextReady(BATCH_SIZE, now, MAX_ATTEMPTS)
        if (jobs.isEmpty()) {
            ThumbnailQueueProgress.idle()
            return 0
        }
        for (job in jobs) {
            // A pause pressed mid-batch stops the rest of the batch.
            if (thumbnailPolicyDao.isQueuePaused()) {
                ThumbnailQueueProgress.idle()
                break
            }
            // B8: say what is generating, live, and count outcomes.
            ThumbnailQueueProgress.begin(job.fileId, System.currentTimeMillis())
            val bytes = runCatching { thumbnailStore.thumbnailBytes(job.fileId) }
                .onFailure {
                    SafeLog.w(TAG, "thumbnail generation failed for ${job.fileId}", it)
                }
                .getOrNull()
            if (bytes != null) {
                thumbnailJobDao.delete(job.fileId)
                ThumbnailQueueProgress.succeeded(System.currentTimeMillis())
            } else {
                thumbnailJobDao.recordAttempt(
                    job.fileId,
                    retryAt = now + retryDelayMs(job.attempts)
                )
                ThumbnailQueueProgress.failed(System.currentTimeMillis())
            }
        }
        return jobs.size
    }

    companion object {
        /** Matches the queue screen's failed threshold (attempts >= 5). */
        const val MAX_ATTEMPTS = 5

        private const val BATCH_SIZE = 8
        private const val BUSY_POLL_MS = 200L
        private const val IDLE_POLL_MS = 3_000L
        private const val TAG = "ThumbnailQueueWorker"

        /** 1m, 2m, 4m, 8m, 16m — a file that cannot thumbnail is not hammered. */
        internal fun retryDelayMs(attempts: Int): Long =
            60_000L shl attempts.coerceIn(0, 4)
    }
}
