package com.drdisagree.teledrive.data.repository

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.useReaderConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.common.coalescedQuery
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.files.FileImporter
import com.drdisagree.teledrive.core.files.LocalCopyDeleter
import com.drdisagree.teledrive.core.files.NoteStore
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.database.WalMeasure
import com.drdisagree.teledrive.data.local.database.JournalSizeLimitedDriver
import com.drdisagree.teledrive.data.local.database.WalMeasureDriver
import com.drdisagree.teledrive.data.local.database.WalPolicy
import com.drdisagree.teledrive.data.local.database.walCheckpoint
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.testing.unused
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
 * WAL harness (measure/pc2116-wal, adapted for fix/pc2116-wal).
 * Gated: runs only with WAL_MEASURE=1. Same seeded shape as the
 * measurement: 19,000 files / 400 folders, sync writes = 100-row
 * immediate transactions (real PAGE_SIZE). Collectors are now the
 * production fix shapes: aggregates coalesced upstream (HomeViewModel
 * shape), usage + recent through the real FileRepositoryImpl
 * (coalesced upstream), decoration trigger. Driver is the production
 * JournalSizeLimitedDriver inside the measurement wrap.
 */
class WalMeasureHarnessTest {
    private val chat = -1001234567890L
    private fun mb(b: Long) = "%.2fMB".format(b / 1048576.0)

    private fun openDb(file: File): TeleDriveDatabase =
        Room.databaseBuilder<TeleDriveDatabase>(name = file.absolutePath)
            .setDriver(WalMeasureDriver(JournalSizeLimitedDriver(BundledSQLiteDriver())))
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

    private fun repository(db: TeleDriveDatabase): FileRepositoryImpl {
        val settings = FakeSettings(UserPreferences(storageChatId = chat))
        val activeChannel = ActiveChannel(settings)
        val storagePaths = FakeStoragePaths()
        val codec = com.drdisagree.teledrive.data.remote.telegram.ManifestCodec(
            StreamCrypto(), unused<WrappedKeyRepository>()
        )
        return FileRepositoryImpl(
            fileDao = db.fileDao(),
            folderDao = db.folderDao(),
            filePartDao = db.filePartDao(),
            publishScheduler = CountingScheduler(),
            localCopyDeleter = unused<LocalCopyDeleter>(),
            telegramClient = FakeTelegram(),
            manifestCodec = codec,
            folderPathResolver = FolderPathResolver(
                db.folderDao(), activeChannel, db.folderTombstoneDao()
            ),
            activeChannel = activeChannel,
            noteStore = NoteStore(storagePaths),
            streamCrypto = StreamCrypto(),
            wrappedKeyRepository = unused<WrappedKeyRepository>(),
            settingsRepository = settings,
            fileImporter = unused<FileImporter>()
        )
    }

    private fun homeCollectors(db: TeleDriveDatabase, scope: CoroutineScope): List<Job> {
        val repo = repository(db)
        return listOf(
            scope.launch {
                coalescedQuery(db.fileDao().observeDecorationInvalidation(), 300) {
                    db.fileDao().homeAggregatesOnce(chat)
                }.collect { count("aggregates") }
            },
            scope.launch {
                repo.observeStorageByCategory().collect { count("usage") }
            },
            scope.launch { repo.observeRecent(60).collect { count("recent") } },
            scope.launch {
                db.fileDao().observeDecorationInvalidation().collect { count("decoration") }
            }
        )
    }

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

        // ---- C: idle 60 s, collectors still on, no writes.
        // Production idle tick (30 s in Main) applied at 0/30/60 s.
        val idleStartWal = sampler.walBytes()
        repeat(2) {
            val r = db.walCheckpoint(WalPolicy.Event.IDLE, sampler.walBytes())
            ev("C idleTick checkpoint=$r wal=${mb(sampler.walBytes())}")
            delay(30_000)
        }
        val rIdle = db.walCheckpoint(WalPolicy.Event.IDLE, sampler.walBytes())
        ev("C idleTick60 checkpoint=$rIdle wal=${mb(sampler.walBytes())}")
        ev("C idle60s collectorsOn: wal ${mb(idleStartWal)} -> ${mb(sampler.walBytes())} " +
            "probe=${checkpointProbe(fileA)} walAfterProbe=${mb(sampler.walBytes())}")
        jobs.forEach { it.cancel() }; delay(1_000)
        ev("C collectorsOff+1s: wal=${mb(sampler.walBytes())} " +
            "probe=${checkpointProbe(fileA)} walAfterProbe=${mb(sampler.walBytes())}")
        sampler.stop()

        // ---- D: never-truncated check: checkpoint fully, file size stays?
        ev("D postBulk policy=${db.walCheckpoint(WalPolicy.Event.POST_BULK)} " +
            "walAfter=${mb(File(fileA.path + "-wal").length())}")
        // grow again with one sync page, checkpoint passive: log==checkpointed?
        syncInsert(db, 19_000, 2_000)
        ev("D after +2000 rows wal=${mb(File(fileA.path + "-wal").length())} " +
            "probe=${checkpointProbe(fileA)} " +
            "walAfterPassive=${mb(File(fileA.path + "-wal").length())}")

        // ---- E: detach-shaped update, chunked PAGE_SIZE txns (fix)
        val walBefore = File(fileA.path + "-wal").length()
        val tE = System.nanoTime()
        WalMeasure.reset()
        for (chunk in (0 until 21_000).chunked(100)) {
            db.inImmediateTransaction {
                for (i in chunk) db.fileDao().upsert(
                    fileEntity(i).copy(name = "renamed $i " + "z".repeat(40))
                )
            }
        }
        ev("E chunkedDetach 21000 upserts PAGE_SIZE txns: ${(System.nanoTime() - tE) / 1_000_000}ms " +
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

        // ---- H: end-to-end idle tick on final code (guardian HOLD):
        // WAL forced >32 MB, Home collectors ON, idle tick must
        // PASSIVE (never TRUNCATE) while writers are active, then
        // TRUNCATE to <=32 MB once writers stop. Growth uses a
        // pinned reader so autocheckpoint cannot reset the WAL
        // mid-burst (the variance that left run2 idle at 18 MB);
        // the reader is released before the truncating tick, as a
        // finished sync leaves it.
        val jobsH = homeCollectors(db, scope)
        delay(500)
        val rawH = BundledSQLiteDriver().open(fileA.absolutePath)
        val readerH = rawH.prepare("SELECT id, name FROM files ORDER BY id")
        readerH.step() // snapshot pinned
        var pass = 0
        while (File(fileA.path + "-wal").length() <= 40L * 1024 * 1024 && pass < 4) {
            pass++
            for (chunk in (0 until 24_000).chunked(100)) {
                db.inImmediateTransaction {
                    for (i in chunk) db.fileDao().upsert(
                        fileEntity(i).copy(
                            name = "wal-grow pass$pass $i " + "g".repeat(60),
                            manifestExtra = "{\"pad\":\"" + "x".repeat(2_000) + "\"}"
                        )
                    )
                }
                // Stop as soon as the mark is crossed: a full pass
                // overshoots to ~300 MB and filled the tmpfs.
                if (File(fileA.path + "-wal").length() > 40L * 1024 * 1024) break
            }
            ev("H grow pass=$pass wal=${mb(File(fileA.path + "-wal").length())}")
        }
        val walH = File(fileA.path + "-wal").length()
        check(walH > WalPolicy.TRUNCATE_OVER_BYTES) {
            "H setup failed: wal=${mb(walH)} not over 32MB"
        }
        val gated = db.walCheckpoint(
            WalPolicy.Event.IDLE, walH, writersActive = true
        )
        ev("H idleTick writersActive=true: checkpoint=$gated " +
            "wal=${mb(File(fileA.path + "-wal").length())} emissions=$emissions")
        check(gated?.checkpoint == WalPolicy.Checkpoint.PASSIVE) {
            "idle TRUNCATE not gated while writers active: $gated"
        }
        readerH.close(); rawH.close()
        delay(1_000) // collectors drain, no writes
        val walBeforeTick = File(fileA.path + "-wal").length()
        val tick = db.walCheckpoint(
            WalPolicy.Event.IDLE, walBeforeTick, writersActive = false
        )
        val walAfterTick = File(fileA.path + "-wal").length()
        ev("H idleTick writersActive=false collectorsOn: " +
            "wal ${mb(walBeforeTick)} -> ${mb(walAfterTick)} " +
            "checkpoint=$tick emissions=$emissions")
        check(tick?.checkpoint == WalPolicy.Checkpoint.TRUNCATE && tick.busy == 0L) {
            "idle tick did not truncate: $tick"
        }
        check(walAfterTick <= WalPolicy.TRUNCATE_OVER_BYTES) {
            "idle wal ${mb(walAfterTick)} over 32MB after tick"
        }
        jobsH.forEach { it.cancel() }; delay(500)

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
