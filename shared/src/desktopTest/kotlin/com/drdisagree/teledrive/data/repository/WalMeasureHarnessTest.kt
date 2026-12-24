package com.drdisagree.teledrive.data.repository

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.useReaderConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.common.throttleLatest
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.database.WalMeasure
import com.drdisagree.teledrive.data.local.database.WalMeasureDriver
import com.drdisagree.teledrive.data.local.database.WalSampler
import com.drdisagree.teledrive.data.local.database.inImmediateTransaction
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * WAL measurement harness (measure/pc2116-wal). Gated: runs only with
 * -Dwal.measure=1. Prints EVIDENCE lines; asserts nothing about pass
 * marks (measurement only, no fix). Seeded shape: 19,000 files /
 * 400 folders, sync writes = 100-row immediate transactions (the real
 * SyncRepositoryImpl PAGE_SIZE), Home collectors = aggregates +
 * usage-by-category throttled 300 ms downstream (as HomeViewModel
 * does) + recent(60).
 */
class WalMeasureHarnessTest {
    private val chat = -1001234567890L
    private fun mb(b: Long) = "%.2fMB".format(b / 1048576.0)

    private fun openDb(file: File): TeleDriveDatabase =
        Room.databaseBuilder<TeleDriveDatabase>(name = file.absolutePath)
            .setDriver(WalMeasureDriver(BundledSQLiteDriver()))
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()

    private suspend fun pragma(db: TeleDriveDatabase, sql: String): String =
        db.useReaderConnection { t ->
            t.usePrepared(sql) { st -> if (st.step()) st.getText(0) ?: "null" else "none" }
        }

    /** PASSIVE checkpoint probe on a short-lived raw connection, outside any txn. */
    private fun checkpointProbe(file: File, mode: String = "PASSIVE"): String {
        val conn = BundledSQLiteDriver().open(file.absolutePath)
        return try {
            val st = conn.prepare("PRAGMA wal_checkpoint($mode)")
            val out = if (st.step()) {
                "busy=${st.getLong(0)} log=${st.getLong(1)} checkpointed=${st.getLong(2)}"
            } else "no-row"
            st.close(); out
        } finally { conn.close() }
    }

    private fun fileEntity(i: Int) = FileEntity(
        id = "file-%05d".format(i),
        folderId = "folder-%03d".format(i % 400),
        name = "IMG_2026%04d_%05d holiday photo final version.jpg".format(i % 1231, i),
        sizeBytes = 1_000_000L + i * 137L,
        mimeType = "image/jpeg",
        category = FileCategory.entries[i % FileCategory.entries.size],
        localPath = null,
        contentHash = "sha256:%064x".format(i * 2654435761L),
        chatId = chat,
        messageId = 1_000_000L + i,
        remoteFileId = "AgACAgUAAxkBAAI%020d".format(i),
        remoteUniqueId = "AQAD%016d".format(i),
        backupState = BackupState.BACKED_UP,
        createdAt = 1_700_000_000_000L + i * 1000,
        modifiedAt = 1_700_000_000_000L + i * 1000,
        addedAt = 1_700_000_000_000L + i * 1000,
        manifestExtra = "{\"v\":1,\"name\":\"photo $i\",\"folder\":\"holiday\",\"pad\":\"" +
            "x".repeat(320) + "\"}",
        remoteBase = "{\"name\":\"photo $i\",\"size\":${1_000_000L + i},\"pad\":\"" +
            "y".repeat(240) + "\"}"
    )

    private suspend fun seedFolders(db: TeleDriveDatabase) {
        db.inImmediateTransaction {
            for (f in 0 until 400) db.folderDao().upsert(
                FolderEntity(id = "folder-%03d".format(f), chatId = chat,
                    parentId = null, name = "Folder number $f with a fairly long name",
                    createdAt = 1L, modifiedAt = 1L, changedAt = 1L)
            )
        }
    }

    /** Sync-shaped writes: 100-row immediate txns, one upsert per row. */
    private suspend fun syncInsert(db: TeleDriveDatabase, from: Int, count: Int) {
        var i = from
        while (i < from + count) {
            val page = (i until minOf(i + 100, from + count)).toList()
            db.inImmediateTransaction { for (n in page) db.fileDao().upsert(fileEntity(n)) }
            i += page.size
        }
    }

    val emissions = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicLong>()
    private fun count(name: String) {
        emissions.computeIfAbsent(name) { java.util.concurrent.atomic.AtomicLong() }
            .incrementAndGet()
    }

    private fun homeCollectors(db: TeleDriveDatabase, scope: CoroutineScope): List<Job> = listOf(
        scope.launch {
            db.fileDao().observeHomeAggregates(chat).throttleLatest(300)
                .collect { count("aggregatesDownstream") }
        },
        scope.launch {
            db.fileDao().observeUsageByCategory(chat).throttleLatest(300)
                .collect { count("usageDownstream") }
        },
        scope.launch { db.fileDao().observeRecent(60, chat).collect { count("recent") } },
        scope.launch {
            db.fileDao().observeDecorationInvalidation().collect { count("decoration") }
        }
    )

    @Test
    fun measure() = runBlocking {
        assumeTrue(System.getenv("WAL_MEASURE") == "1")
        val dir = File(System.getenv("WAL_DIR") ?: "/tmp/wal-measure-run")
            .apply { mkdirs() }
        fun ev(s: String) = println("EVIDENCE $s")

        // ---- A: version + pragmas on a fresh DB, production builder shape
        val fileA = File(dir, "a.db"); listOf("", "-wal", "-shm").forEach {
            File(fileA.path + it).delete()
        }
        WalMeasure.reset()
        var db = openDb(fileA)
        ev("sqlite_version=${pragma(db, "SELECT sqlite_version()")}")
        ev("journal_mode=${pragma(db, "PRAGMA journal_mode")} " +
            "page_size=${pragma(db, "PRAGMA page_size")} " +
            "wal_autocheckpoint=${pragma(db, "PRAGMA wal_autocheckpoint")} " +
            "journal_size_limit=${pragma(db, "PRAGMA journal_size_limit")} " +
            "synchronous=${pragma(db, "PRAGMA synchronous")} " +
            "busy_timeout=${pragma(db, "PRAGMA busy_timeout")}")

        // ---- B: sync insert 19k WITH Home collectors (suspect present)
        seedFolders(db)
        val scope = CoroutineScope(Dispatchers.IO + Job())
        val jobs = homeCollectors(db, scope)
        delay(500)
        WalMeasure.reset()
        val sampler = WalSampler(fileA).apply { start() }
        val t0 = System.nanoTime()
        val probeJob = scope.launch {
            repeat(200) {
                delay(1_000)
                ev("probe t=${(System.nanoTime() - t0) / 1_000_000}ms " +
                    "wal=${mb(sampler.walBytes())} ${checkpointProbe(fileA)} " +
                    "openReaders=${WalMeasure.openReaders().size} " +
                    "old=${WalMeasure.dumpOldReaders()}")
            }
        }
        syncInsert(db, 0, 19_000)
        val syncMs = (System.nanoTime() - t0) / 1_000_000
        delay(2_000) // let collectors drain
        probeJob.cancel()
        ev("B sync+homeCollectors: ${syncMs}ms walPeak=${mb(sampler.peakBytes)} " +
            "walNow=${mb(sampler.walBytes())} db=${mb(fileA.length())} " +
            "probe=${checkpointProbe(fileA)} walAfterProbe=${mb(sampler.walBytes())}")
        ev("B downstreamEmissions=$emissions")
        ev("B registry:\n${WalMeasure.summary()}")
        ev("B oldReaders=${WalMeasure.dumpOldReaders()}")

        // ---- C: idle 60 s, collectors still on, no writes
        val idleStartWal = sampler.walBytes()
        delay(60_000)
        ev("C idle60s collectorsOn: wal ${mb(idleStartWal)} -> ${mb(sampler.walBytes())} " +
            "probe=${checkpointProbe(fileA)} walAfterProbe=${mb(sampler.walBytes())}")
        jobs.forEach { it.cancel() }; delay(1_000)
        ev("C collectorsOff+1s: wal=${mb(sampler.walBytes())} " +
            "probe=${checkpointProbe(fileA)} walAfterProbe=${mb(sampler.walBytes())}")
        sampler.stop()

        // ---- D: never-truncated check: checkpoint fully, file size stays?
        ev("D truncate probe=${checkpointProbe(fileA, "TRUNCATE")} " +
            "walAfter=${mb(File(fileA.path + "-wal").length())}")
        // grow again with one sync page, checkpoint passive: log==checkpointed?
        syncInsert(db, 19_000, 2_000)
        ev("D after +2000 rows wal=${mb(File(fileA.path + "-wal").length())} " +
            "probe=${checkpointProbe(fileA)} " +
            "walAfterPassive=${mb(File(fileA.path + "-wal").length())}")

        // ---- E: oversized single txn (detach-shaped): update all rows at once
        val walBefore = File(fileA.path + "-wal").length()
        val tE = System.nanoTime()
        db.inImmediateTransaction {
            for (i in 0 until 21_000) db.fileDao().upsert(
                fileEntity(i).copy(name = "renamed $i " + "z".repeat(40))
            )
        }
        ev("E oversizedTxn 21000 upserts one txn: ${(System.nanoTime() - tE) / 1_000_000}ms " +
            "wal ${mb(walBefore)} -> ${mb(File(fileA.path + "-wal").length())} " +
            "probe=${checkpointProbe(fileA)}")
        ev("E registry tail:\n${WalMeasure.summary()}")

        // ---- F: long-lived reader pinning (remove/restore suspect)
        val raw = BundledSQLiteDriver().open(fileA.absolutePath)
        val reader = raw.prepare("SELECT id, name FROM files ORDER BY id")
        reader.step() // snapshot pinned here
        val walF0 = File(fileA.path + "-wal").length()
        syncInsert(db, 21_000, 3_000)
        ev("F readerPinned +3000 rows: wal ${mb(walF0)} -> " +
            "${mb(File(fileA.path + "-wal").length())} probe=${checkpointProbe(fileA)}")
        reader.close(); raw.close()
        ev("F readerReleased: probe=${checkpointProbe(fileA)} " +
            "wal=${mb(File(fileA.path + "-wal").length())}")

        // ---- G: control, same sync writes, NO collectors, fresh DB
        db.close()
        ev("G after db.close(): walExists=${File(fileA.path + "-wal").exists()} " +
            "walBytes=${File(fileA.path + "-wal").length()} shmExists=" +
            "${File(fileA.path + "-shm").exists()}")
        val fileG = File(dir, "g.db"); listOf("", "-wal", "-shm").forEach {
            File(fileG.path + it).delete()
        }
        WalMeasure.reset()
        db = openDb(fileG); seedFolders(db)
        val samplerG = WalSampler(fileG).apply { start() }
        val tG = System.nanoTime()
        syncInsert(db, 0, 19_000)
        delay(1_000)
        ev("G control sync noCollectors: ${(System.nanoTime() - tG) / 1_000_000}ms " +
            "walPeak=${mb(samplerG.peakBytes)} walNow=${mb(samplerG.walBytes())} " +
            "db=${mb(fileG.length())} probe=${checkpointProbe(fileG)} " +
            "walAfterProbe=${mb(samplerG.walBytes())}")
        ev("G registry:\n${WalMeasure.summary()}")
        samplerG.stop(); db.close()
        ev("G after close walExists=${File(fileG.path + "-wal").exists()}")
        ev("DONE")
    }
}
