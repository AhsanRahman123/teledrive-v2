package com.drdisagree.teledrive.desktop.viewer

import com.drdisagree.teledrive.core.common.SafeLog
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The heavy viewer families that share the shell's single decode/render pipeline (spec §0.7). */
enum class ViewerKind {
    VIDEO,
    AUDIO,
    IMAGE,
    DOCUMENT,
    TEXT,
    ARCHIVE
}

/**
 * One viewer's tenancy of the heavy pipeline.
 *
 * A session owns a [scope] for the viewer's pending fetch/preview work: the scope is cancelled
 * the moment the session is released, so stale work can never compete with the viewer that
 * replaces it. Owners register teardown steps with [onRelease]; the manager runs them, in
 * reverse registration order, as part of the handover — before the next session is handed out.
 */
class ViewerSession internal constructor(
    val kind: ViewerKind,
    val key: String,
    parentContext: CoroutineContext,
    private val manager: ViewerSessionManager
) {

    private val job = SupervisorJob(parentContext[Job])

    /** Work launched here dies with the session. Never launch viewer work anywhere else. */
    val scope: CoroutineScope = CoroutineScope(job + parentContext.minusKey(Job))

    private val releasers = CopyOnWriteArrayList<suspend () -> Unit>()
    private val releaseStarted = AtomicBoolean(false)
    private val releaseDone = CompletableDeferred<Unit>()

    @Volatile
    internal var releaseJob: Job? = null

    /** True once release has begun; a released session must never be used again. */
    val isReleased: Boolean get() = releaseStarted.get()

    /** Register a teardown step. Steps registered after release has begun are ignored. */
    fun onRelease(action: suspend () -> Unit) {
        if (!releaseStarted.get()) releasers.add(action)
    }

    /** True while this session is the manager's live one. */
    fun isCurrent(): Boolean = manager.active.value === this

    /** Ask the manager to release this session (safe to call from a dispose callback). */
    fun close() = manager.close(this)

    internal suspend fun awaitReleased() = releaseDone.await()

    internal fun beginRelease(): Boolean = releaseStarted.compareAndSet(false, true)

    internal suspend fun performRelease() {
        scope.cancel()
        val actions = releasers.toList().asReversed()
        releasers.clear()
        for (action in actions) {
            runCatching { action() }
                .onFailure { SafeLog.w(TAG, "release step failed for $kind/$key", it) }
        }
        releaseDone.complete(Unit)
    }

    private companion object {
        const val TAG = "ViewerSession"
    }
}

/**
 * The single owner of the desktop shell's heavy decode/render pipeline (spec §0.7, the
 * resource-handover protocol).
 *
 * The law this enforces: **one heavy pipeline alive at a time, and the previous viewer's
 * release completes before the next viewer acquires.** Concretely, [acquire]:
 *
 * 1. detaches the current session and publishes `active = null` first — the outgoing pane
 *    observes that and drops its heavy content in the same recomposition, so its own
 *    dispose-time teardown (e.g. the media player's release) is triggered by the handover,
 *    not by whenever navigation happens to dispose it;
 * 2. cancels the outgoing session's [ViewerSession.scope], killing its pending
 *    fetch/preview work;
 * 3. runs the outgoing session's registered release steps and **waits for them to finish**;
 * 4. only then installs and returns the new session. A pane must not compose heavy content
 *    until its own session is the active one, which cannot happen before step 3 completed.
 *
 * Acquisitions are serialized: a stale acquire queued behind a newer one simply has its
 * session released by the next acquire in turn, so at any settled moment at most one
 * session is alive.
 */
class ViewerSessionManager(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
) {

    private val acquireMutex = Mutex()
    private val stateMutex = Mutex()
    private var current: ViewerSession? = null
    private var detachedRelease: Job? = null

    private val _active = MutableStateFlow<ViewerSession?>(null)

    /** The live session, or null during a handover and when no viewer is open. */
    val active: StateFlow<ViewerSession?> = _active.asStateFlow()

    suspend fun acquire(kind: ViewerKind, key: String): ViewerSession {
        acquireMutex.withLock {
            stateMutex.withLock {
                val existing = current
                if (existing != null && !existing.isReleased &&
                    existing.kind == kind && existing.key == key
                ) {
                    return existing
                }
            }
            var sameKindSwitch = false
            val pending = stateMutex.withLock {
                val prev = current
                current = null
                _active.value = null
                // Photo-to-photo / video-to-video (2.1.6): the same
                // pipeline family replaces itself; waiting for the
                // old release only flashed a full-screen "Closing
                // the previous viewer…" between photos. The old
                // session is still released, in the background, and
                // a switched-away stream still stops (serve() also
                // shuts the previous stream down itself).
                sameKindSwitch = prev != null && prev.kind == kind
                if (prev != null) startReleaseLocked(prev) else detachedRelease
            }
            // Bounded wait (2.1.6): the outgoing pane already lost
            // `active` above and its scope is cancelled, so heavy
            // content is down; a wedged native teardown (stream
            // shutdown blocking in TDLib) must not hold the next
            // viewer on "Closing the previous viewer…" for 16-18 s
            // with nothing running. Release continues in background.
            if (!sameKindSwitch) {
                pending?.let { withTimeoutOrNull(RELEASE_WAIT_MS) { it.join() } }
            }
            val session = ViewerSession(kind, key, scope.coroutineContext, this)
            stateMutex.withLock {
                current = session
                _active.value = session
                detachedRelease = null
            }
            return session
        }
    }

    /** Release whatever session is live and wait until the release has completed. */
    suspend fun releaseCurrent() {
        val pending = stateMutex.withLock {
            val prev = current
            current = null
            _active.value = null
            if (prev != null) startReleaseLocked(prev) else detachedRelease
        }
        pending?.let { withTimeoutOrNull(RELEASE_WAIT_MS) { it.join() } }
    }

    /**
     * Fire-and-forget release for dispose callbacks that cannot suspend. Idempotent and safe
     * to call for a session that is no longer current.
     */
    fun close(session: ViewerSession) {
        scope.launch {
            val pending = stateMutex.withLock {
                if (current === session) {
                    current = null
                    _active.value = null
                }
                startReleaseLocked(session)
            }
            pending.join()
        }
    }

    private companion object {
        /** Long enough for honest teardown, short enough to never stall opening. */
        const val RELEASE_WAIT_MS = 1_500L
    }

    /** Must be called under [stateMutex]. Starts the session's release once; returns its job. */
    private fun startReleaseLocked(session: ViewerSession): Job {
        session.releaseJob?.let { return it }
        if (!session.beginRelease()) {
            // Release was begun without a job (cannot happen today); treat as done.
            return Job().apply { complete() }
        }
        val job = scope.launch { session.performRelease() }
        session.releaseJob = job
        if (current !== session) detachedRelease = job
        return job
    }
}
