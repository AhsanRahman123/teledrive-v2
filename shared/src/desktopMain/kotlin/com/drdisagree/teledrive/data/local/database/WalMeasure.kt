package com.drdisagree.teledrive.data.local.database

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * WAL measurement instrumentation (2026-12-24, branch measure/pc2116-wal).
 * REMOVABLE: delete this file + the env-gated wrap in DesktopModules +
 * WalMeasureHarnessTest and nothing else changes. Never wired unless
 * TELEDRIVE_WAL_MEASURE=1 (production) or the harness wraps explicitly.
 *
 * Records, per statement: SQL head, thread, prepare time, first-step
 * time, rows stepped, end mode (close/reset/exhausted). A SELECT that
 * has stepped and not yet closed/reset is an open reader pinning a WAL
 * snapshot; the registry dumps any reader older than 2 s. Write
 * transactions are timed from BEGIN..COMMIT/ROLLBACK with a write mark.
 */
object WalMeasure {
    data class Stmt(
        val id: Long, val connId: Long, val sql: String, val thread: String,
        val prepareNs: Long, val stack: String
    ) {
        @Volatile var firstStepNs: Long = 0
        @Volatile var rows: Long = 0
        @Volatile var endNs: Long = 0
        @Volatile var endMode: String = "open"
        val isRead get() = sql.startsWith("SELECT", true) || sql.startsWith("WITH", true) ||
            sql.startsWith("PRAGMA", true)
        val ageMs get() = ((if (endNs == 0L) System.nanoTime() else endNs) -
            (if (firstStepNs == 0L) prepareNs else firstStepNs)) / 1_000_000
    }

    data class Txn(val connId: Long, val beginNs: Long, val thread: String) {
        @Volatile var writes: Int = 0
        @Volatile var endNs: Long = 0
        val durMs get() = ((if (endNs == 0L) System.nanoTime() else endNs) - beginNs) / 1_000_000
    }

    private val ids = AtomicLong(0)
    val openStatements = ConcurrentHashMap<Long, Stmt>()
    val finished = ConcurrentHashMap<Long, Stmt>()
    val openTxns = ConcurrentHashMap<Long, Txn>()
    val finishedTxns = mutableListOf<Txn>()
    val connections = ConcurrentHashMap<Long, String>()
    @Volatile var dumpCount = 0

    fun reset() {
        openStatements.clear(); finished.clear(); openTxns.clear()
        synchronized(finishedTxns) { finishedTxns.clear() }
        dumpCount = 0 // connections kept: pool opens them once, before any reset
    }

    fun openReaders(): List<Stmt> =
        openStatements.values.filter { it.isRead && it.firstStepNs != 0L }

    /** Spec: dump open-reader registry entries older than 2 s, with stacks. */
    fun dumpOldReaders(thresholdMs: Long = 2_000): List<String> {
        val old = openReaders().filter { it.ageMs > thresholdMs }
        if (old.isNotEmpty()) dumpCount++
        return old.map {
            "reader conn=${it.connId} ageMs=${it.ageMs} rows=${it.rows} " +
                "thread=${it.thread} sql=${it.sql.take(120)} stack=${it.stack}"
        }
    }

    fun summary(): String {
        val bySql = finished.values.groupBy { it.sql.take(60) }
            .entries.sortedByDescending { it.value.size }.take(12)
            .joinToString("\n") { (sql, list) ->
                "  x${list.size} maxAgeMs=${list.maxOf { it.ageMs }} " +
                    "maxRows=${list.maxOf { it.rows }} $sql"
            }
        val txns = synchronized(finishedTxns) { finishedTxns.toList() }
        val writeTxns = txns.filter { it.writes > 0 }
        return buildString {
            appendLine("connections=${connections.size} ${connections.values}")
            appendLine("statements finished=${finished.size} open=${openStatements.size} " +
                "openReaders=${openReaders().size} oldReaderDumps=$dumpCount")
            appendLine("txns=${txns.size} writeTxns=${writeTxns.size} " +
                "maxWriteTxnMs=${writeTxns.maxOfOrNull { it.durMs } ?: 0} " +
                "maxWritesPerTxn=${writeTxns.maxOfOrNull { it.writes } ?: 0}")
            appendLine("top statements:\n$bySql")
        }
    }

    internal fun onPrepare(connId: Long, sql: String): Stmt {
        val stack = Throwable().stackTrace.drop(4).take(6)
            .joinToString(" <- ") { "${it.className.substringAfterLast('.')}.${it.methodName}" }
        val stmt = Stmt(ids.incrementAndGet(), connId, sql.trim(),
            Thread.currentThread().name, System.nanoTime(), stack)
        openStatements[stmt.id] = stmt
        return stmt
    }

    /**
     * Room caches prepared statements per connection and re-executes
     * them after reset, so one prepare = many execution cycles. Each
     * cycle gets its own record; txn boundaries and write marks are
     * detected on the first step of a cycle, not at prepare.
     */
    internal fun onCycleStart(stmt: Stmt) {
        stmt.firstStepNs = System.nanoTime()
        val head = stmt.sql.uppercase()
        when {
            head.startsWith("BEGIN") ->
                openTxns[stmt.connId] = Txn(stmt.connId, System.nanoTime(), stmt.thread)
            head.startsWith("COMMIT") || head.startsWith("END") ||
                head.startsWith("ROLLBACK") -> openTxns.remove(stmt.connId)?.let {
                it.endNs = System.nanoTime()
                synchronized(finishedTxns) { finishedTxns += it }
            }
            head.startsWith("INSERT") || head.startsWith("UPDATE") ||
                head.startsWith("DELETE") || head.startsWith("REPLACE") ->
                openTxns[stmt.connId]?.let { it.writes++ }
        }
    }

    internal fun onEnd(stmt: Stmt, mode: String) {
        if (stmt.endNs == 0L) {
            stmt.endNs = System.nanoTime(); stmt.endMode = mode
            openStatements.remove(stmt.id); finished[stmt.id] = stmt
        }
    }
}

class WalMeasureDriver(private val delegate: SQLiteDriver) : SQLiteDriver {
    override val hasConnectionPool: Boolean get() = delegate.hasConnectionPool
    override fun open(fileName: String): SQLiteConnection {
        val connId = System.nanoTime()
        WalMeasure.connections[connId] =
            "open ${File(fileName).name} thread=${Thread.currentThread().name}"
        val inner = delegate.open(fileName)
        return object : SQLiteConnection {
            override fun inTransaction(): Boolean = inner.inTransaction()
            override fun prepare(sql: String): SQLiteStatement {
                var rec = WalMeasure.onPrepare(connId, sql)
                val st = inner.prepare(sql)
                return object : SQLiteStatement by st {
                    override fun step(): Boolean {
                        if (rec.endNs != 0L) rec = WalMeasure.onPrepare(connId, sql)
                        if (rec.firstStepNs == 0L) WalMeasure.onCycleStart(rec)
                        val has = st.step()
                        if (has) rec.rows++ else WalMeasure.onEnd(rec, "exhausted")
                        return has
                    }
                    override fun reset() { WalMeasure.onEnd(rec, "reset"); st.reset() }
                    override fun close() { WalMeasure.onEnd(rec, "close"); st.close() }
                }
            }
            override fun close() {
                WalMeasure.connections[connId] = "closed"
                inner.close()
            }
        }
    }
}

/** WAL file sampler: size series + peak; checkpoint probe supplied by caller. */
class WalSampler(private val dbFile: File, private val intervalMs: Long = 250) {
    @Volatile var peakBytes: Long = 0; private set
    @Volatile var lastBytes: Long = 0; private set
    val samples = mutableListOf<Pair<Long, Long>>() // elapsedMs to walBytes
    @Volatile private var running = false
    private var thread: Thread? = null
    private var startNs = 0L

    fun walBytes(): Long = File(dbFile.path + "-wal").let { if (it.exists()) it.length() else 0L }

    fun start() {
        running = true; startNs = System.nanoTime()
        thread = Thread({
            while (running) {
                val b = walBytes(); lastBytes = b
                if (b > peakBytes) peakBytes = b
                synchronized(samples) {
                    samples += (System.nanoTime() - startNs) / 1_000_000 to b
                }
                Thread.sleep(intervalMs)
            }
        }, "wal-sampler").apply { isDaemon = true; start() }
    }

    fun stop(): Long { running = false; thread?.join(2_000); return peakBytes }
}
