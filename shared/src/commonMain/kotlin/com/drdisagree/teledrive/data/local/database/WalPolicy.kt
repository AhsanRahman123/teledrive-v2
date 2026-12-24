package com.drdisagree.teledrive.data.local.database

import androidx.room.RoomDatabase
import androidx.room.useWriterConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver

/**
 * The one WAL checkpoint policy (2026-12-24, wal-measure/REPORT.md).
 * Measured failure: journal_size_limit=-1 (unlimited), no checkpoint
 * anywhere, no db.close() on exit, so the WAL high-water mark (282 MB
 * on his PC) was retained forever across restarts.
 *
 * Policy, and only this:
 * - Every connection (writer and readers) gets
 *   journal_size_limit = 32 MB at open, so a completed checkpoint
 *   truncates the file back to at most 32 MB.
 * - Idle tick: PASSIVE checkpoint (never blocks readers/writer);
 *   TRUNCATE only when idle, no sync/transfer/publish writer is
 *   active, and the file is over the 32 MB limit. A TRUNCATE runs
 *   on the writer connection, so mid-sync it queues ahead of the
 *   sync's next page and stalls it (guardian HOLD 2026-12-24).
 *   (First cut used 64 MB here; measured idle 60 s stayed 43.59 MB
 *   because journal_size_limit truncates only at WAL restart, i.e.
 *   the next writer, and PASSIVE never shortens the file. Idle over
 *   the limit therefore needs TRUNCATE to meet idle <= 32 MB.)
 * - After a bulk (full) sync: TRUNCATE.
 * - Shutdown: bounded TRUNCATE, then close (see desktop Main).
 * Never on UI/startup paths, never delete -wal by hand.
 */
object WalPolicy {
    const val JOURNAL_SIZE_LIMIT_BYTES: Long = 32L * 1024 * 1024
    const val TRUNCATE_OVER_BYTES: Long = JOURNAL_SIZE_LIMIT_BYTES

    enum class Event { IDLE, POST_BULK, SHUTDOWN }
    enum class Checkpoint { NONE, PASSIVE, TRUNCATE }

    fun decide(
        event: Event,
        walBytes: Long,
        writersActive: Boolean = false
    ): Checkpoint = when (event) {
        Event.POST_BULK, Event.SHUTDOWN -> Checkpoint.TRUNCATE
        Event.IDLE -> when {
            walBytes > TRUNCATE_OVER_BYTES && !writersActive ->
                Checkpoint.TRUNCATE
            walBytes > 0L -> Checkpoint.PASSIVE
            else -> Checkpoint.NONE
        }
    }
}

/**
 * Applies [WalPolicy.JOURNAL_SIZE_LIMIT_BYTES] to every connection the
 * pool opens. journal_size_limit is per-connection in SQLite, so
 * setting it once (e.g. in a Room callback) leaves the other pool
 * connections unlimited; the driver is the one place all of them pass
 * through. The pragma runs before Room sees the connection, outside
 * any transaction.
 */
class JournalSizeLimitedDriver(
    private val delegate: SQLiteDriver
) : SQLiteDriver {
    override val hasConnectionPool: Boolean get() = delegate.hasConnectionPool

    override fun open(fileName: String): SQLiteConnection {
        val connection = delegate.open(fileName)
        try {
            val statement = connection.prepare(
                "PRAGMA journal_size_limit=${WalPolicy.JOURNAL_SIZE_LIMIT_BYTES}"
            )
            try {
                statement.step()
            } finally {
                statement.close()
            }
        } catch (t: Throwable) {
            runCatching { connection.close() }
            throw t
        }
        return connection
    }
}

data class WalCheckpointResult(
    val checkpoint: WalPolicy.Checkpoint,
    /** wal_checkpoint row: busy / log pages / checkpointed pages. */
    val busy: Long,
    val logPages: Long,
    val checkpointedPages: Long
)

/**
 * Runs the policy checkpoint for [event] on the writer connection.
 * [walBytes] is the caller's -wal file size (0 when unknown/absent);
 * only the idle decision needs it. Bounded by the connection's
 * busy_timeout (Room sets 3000 ms): a pinned reader makes TRUNCATE
 * return busy instead of blocking. Returns null when policy says no
 * checkpoint is due.
 */
suspend fun RoomDatabase.walCheckpoint(
    event: WalPolicy.Event,
    walBytes: Long = 0L,
    writersActive: Boolean = false
): WalCheckpointResult? {
    val checkpoint = WalPolicy.decide(event, walBytes, writersActive)
    if (checkpoint == WalPolicy.Checkpoint.NONE) return null
    return useWriterConnection { transactor ->
        transactor.usePrepared("PRAGMA wal_checkpoint(${checkpoint.name})") { statement ->
            if (statement.step()) {
                WalCheckpointResult(
                    checkpoint = checkpoint,
                    busy = statement.getLong(0),
                    logPages = statement.getLong(1),
                    checkpointedPages = statement.getLong(2)
                )
            } else {
                WalCheckpointResult(checkpoint, busy = -1, logPages = -1, checkpointedPages = -1)
            }
        }
    }
}
