package com.drdisagree.teledrive.desktop.archive

import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * One archive extraction job: the entries of one archive into one local
 * folder. [entryPaths] == null extracts every file entry.
 */
data class ArchiveExtractionRequest(
    val archiveFile: File,
    val archiveLabel: String,
    val entryPaths: List<String>?,
    val destinationDir: File,
    val password: String? = null
)

enum class ArchiveJobState { QUEUED, RUNNING, PAUSED, COMPLETED, FAILED, CANCELLED }

/** A finished entry's failure, named with its reason (spec §9.2/§3.3). */
data class ArchiveEntryFailure(val entryPath: String, val reason: String)

data class ArchiveJob(
    val id: Long,
    val request: ArchiveExtractionRequest,
    val state: ArchiveJobState = ArchiveJobState.QUEUED,
    val totalBytes: Long = 0,
    val doneBytes: Long = 0,
    val currentEntry: String? = null,
    val failures: List<ArchiveEntryFailure> = emptyList(),
    val completedEntries: Int = 0,
    val totalEntries: Int = 0,
    val error: String? = null
)

/**
 * The desktop archive job queue: extraction jobs run one at a time, in
 * order, off the UI thread. Its discipline is the operation centre's
 * (§3.3/§9.2): a broken entry fails **by name** in the job's failure list
 * and the rest of the job still goes; a broken archive fails the job with
 * a named reason and the queue moves on to the next job — nothing wedges.
 * Jobs can be paused (between entries, and mid-entry via the guard) and
 * cancelled.
 *
 * It is deliberately a sibling of the Telegram transfer queue, not a new
 * transfer type: TransferTasks move DriveFiles between Telegram and disk,
 * while extraction is a local archive operation (the same split Phase 3's
 * Compress-to-zip used — the job runs here, its outputs are plain files).
 */
class ArchiveExtractionQueue(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    private val nextId = AtomicLong(1)
    private val _jobs = MutableStateFlow<List<ArchiveJob>>(emptyList())
    val jobs: StateFlow<List<ArchiveJob>> = _jobs.asStateFlow()

    private val runners = java.util.concurrent.ConcurrentHashMap<Long, Job>()
    private val guards = java.util.concurrent.ConcurrentHashMap<Long, ArchiveGuard>()
    private val pauseFlags =
        java.util.concurrent.ConcurrentHashMap<Long, AtomicBoolean>()

    /**
     * Jobs run ONE at a time (2.1.12): enqueue used to launch every
     * job straight onto the IO scope, so two extractions ran
     * concurrently despite the queue's contract — interleaved
     * writes, progress and pause/cancel stepping on each other.
     */
    private val runMutex = Mutex()

    fun enqueue(request: ArchiveExtractionRequest): Long {
        val id = nextId.getAndIncrement()
        val job = ArchiveJob(id = id, request = request)
        _jobs.update { it + job }
        guards[id] = ArchiveGuard()
        pauseFlags[id] = AtomicBoolean(false)
        runners[id] = scope.launch { runJob(id) }
        return id
    }

    fun pause(id: Long) {
        pauseFlags[id]?.set(true)
        updateJob(id) { if (it.state == ArchiveJobState.RUNNING) it.copy(state = ArchiveJobState.PAUSED) else it }
    }

    fun resume(id: Long) {
        pauseFlags[id]?.set(false)
        updateJob(id) { if (it.state == ArchiveJobState.PAUSED) it.copy(state = ArchiveJobState.RUNNING) else it }
    }

    fun cancel(id: Long) {
        guards[id]?.cancelled = true
        val job = _jobs.value.firstOrNull { it.id == id } ?: return
        if (job.state == ArchiveJobState.QUEUED || job.state == ArchiveJobState.PAUSED) {
            runners[id]?.cancel()
            updateJob(id) { it.copy(state = ArchiveJobState.CANCELLED, currentEntry = null) }
        }
        // A running job notices the guard inside its extraction stream and
        // settles as CANCELLED from runJob.
    }

    fun dismissFinished() {
        _jobs.update { list ->
            list.filter {
                it.state == ArchiveJobState.RUNNING || it.state == ArchiveJobState.QUEUED ||
                    it.state == ArchiveJobState.PAUSED
            }
        }
    }

    private fun updateJob(id: Long, change: (ArchiveJob) -> ArchiveJob) {
        _jobs.update { list -> list.map { if (it.id == id) change(it) else it } }
    }

    private suspend fun runJob(id: Long) {
        try {
            runMutex.withLock { runJobSerial(id) }
        } catch (cancelled: CancellationException) {
            // Cancelled while queued behind the running job.
            updateJob(id) {
                it.copy(state = ArchiveJobState.CANCELLED, currentEntry = null)
            }
            throw cancelled
        }
    }

    private suspend fun runJobSerial(id: Long) {
        val initial = _jobs.value.firstOrNull { it.id == id } ?: return
        val request = initial.request
        val guard = guards.getValue(id)
        val pauseFlag = pauseFlags.getValue(id)
        if (guard.cancelled) {
            updateJob(id) {
                it.copy(state = ArchiveJobState.CANCELLED, currentEntry = null)
            }
            return
        }
        updateJob(id) {
            it.copy(
                state = if (pauseFlag.get()) {
                    ArchiveJobState.PAUSED
                } else {
                    ArchiveJobState.RUNNING
                }
            )
        }
        try {
            val reader = withContext(Dispatchers.IO) {
                ArchiveEngine.open(request.archiveFile, request.password, guard)
            }
            reader.use {
                val wanted = request.entryPaths?.toSet()
                val targets = reader.entries.filter { entry ->
                    !entry.isDirectory && (wanted == null || entry.path in wanted)
                }
                val totalBytes = targets.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                updateJob(id) {
                    it.copy(totalBytes = totalBytes, totalEntries = targets.size)
                }
                var doneBytes = 0L
                var completed = 0
                for (entry in targets) {
                    // Pause gate: checked between entries; a mid-entry
                    // pause lands at the next entry boundary (the guard
                    // still bounds the current one).
                    while (pauseFlag.get() && scope.isActive && !guard.cancelled) {
                        kotlinx.coroutines.delay(150)
                    }
                    if (guard.cancelled) throw ArchiveAbortedException()
                    guard.check()
                    updateJob(id) { it.copy(currentEntry = entry.path) }
                    val dest = File(request.destinationDir, entry.path)
                    // Zip-slip guard: a hostile entry path must never land
                    // outside the folder the user chose (§9.2).
                    val destRoot = request.destinationDir.canonicalFile
                    if (!dest.canonicalFile.path.startsWith(destRoot.path + File.separator)) {
                        updateJob(id) { job ->
                            job.copy(
                                failures = job.failures + ArchiveEntryFailure(
                                    entryPath = entry.path,
                                    reason = "Entry path escapes the destination folder"
                                )
                            )
                        }
                        continue
                    }
                    try {
                        // .part + size verify + rename: a failed or
                        // cancelled entry never destroys a copy the
                        // user already had at dest (2.1.12).
                        // Progress is throttled: per-chunk StateFlow
                        // updates churned the whole job list.
                        val throttle = ArchiveProgressThrottle()
                        val doneBefore = doneBytes
                        withContext(Dispatchers.IO) {
                            extractToDestSafely(dest, entry.sizeBytes) { part ->
                                reader.extract(entry.path, part, guard) {
                                    written, total ->
                                    if (throttle.shouldReport(
                                            written, total,
                                            System.currentTimeMillis()
                                        )
                                    ) {
                                        updateJob(id) { job ->
                                            job.copy(
                                                doneBytes = doneBefore + written
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        completed++
                        doneBytes += entry.sizeBytes.coerceAtLeast(0L)
                        updateJob(id) { job ->
                            job.copy(doneBytes = doneBytes, completedEntries = completed)
                        }
                    } catch (aborted: ArchiveAbortedException) {
                        throw aborted
                    } catch (failure: Exception) {
                        // Named per-entry failure; the rest still goes.
                        updateJob(id) { job ->
                            job.copy(
                                failures = job.failures + ArchiveEntryFailure(
                                    entryPath = entry.path,
                                    reason = failure.message ?: failure.javaClass.simpleName
                                ),
                                completedEntries = completed
                            )
                        }
                        doneBytes += 0 // failed entries do not count as done bytes
                    }
                }
            }
            updateJob(id) { it.copy(state = ArchiveJobState.COMPLETED, currentEntry = null) }
        } catch (aborted: ArchiveAbortedException) {
            updateJob(id) { it.copy(state = ArchiveJobState.CANCELLED, currentEntry = null) }
        } catch (failure: Exception) {
            updateJob(id) {
                it.copy(
                    state = ArchiveJobState.FAILED,
                    currentEntry = null,
                    error = failure.message ?: failure.javaClass.simpleName
                )
            }
        }
    }

    /** For tests and shutdown: wait until no job is queued or running. */
    suspend fun awaitIdle() {
        runners.values.toList().forEach { it.join() }
    }

    fun shutdown() {
        guards.values.forEach { it.cancelled = true }
        scope.launch { runners.values.toList().forEach { it.cancelAndJoin() } }
    }
}
