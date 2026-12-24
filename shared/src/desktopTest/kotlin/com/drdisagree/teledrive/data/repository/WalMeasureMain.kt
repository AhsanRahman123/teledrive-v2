package com.drdisagree.teledrive.data.repository

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.useReaderConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.database.JournalSizeLimitedDriver
import com.drdisagree.teledrive.data.local.database.WalMeasureDriver
import com.drdisagree.teledrive.data.local.database.WalPolicy
import com.drdisagree.teledrive.data.local.database.walCheckpoint
import com.drdisagree.teledrive.data.local.database.inImmediateTransaction
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Subprocess entry for WAL measurement scenarios that need a real
 * process boundary (measure/pc2116-wal, removable with the harness):
 *   cold <db>            process/db-open/first-query/first-list timings
 *   exit-no-close <db>   write, exit WITHOUT db.close() (current app shape)
 *   exit-close <db>      write, db.close(), exit
 *   exit-clean <db>      write, bounded TRUNCATE + close, exit
 *                        (production Main shutdown shape)
 *   sync-forever <db>    sync-shaped writes until killed (kill test)
 *   integrity <db>       integrity_check + row count on reopen
 */
fun main(args: Array<String>) {
    val tProcess = System.nanoTime()
    val mode = args[0]
    val file = File(args[1])
    fun ms(since: Long) = (System.nanoTime() - since) / 1_000_000
    val db = Room.databaseBuilder<TeleDriveDatabase>(name = file.absolutePath)
        .setDriver(WalMeasureDriver(JournalSizeLimitedDriver(BundledSQLiteDriver())))
        .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
    runBlocking {
        when (mode) {
            "cold" -> {
                val journal = db.useReaderConnection { t ->
                    t.usePrepared("PRAGMA journal_mode") { st ->
                        if (st.step()) st.getText(0) else "?"
                    }
                }
                val tOpen = ms(tProcess)
                val aggregates = db.fileDao().observeHomeAggregates(-1001234567890L).first()
                val tFirstQuery = ms(tProcess)
                val recent = db.fileDao().observeRecent(60, -1001234567890L).first()
                val tFirstList = ms(tProcess)
                println("COLD journal=$journal dbOpenMs=$tOpen firstQueryMs=$tFirstQuery " +
                    "firstListMs=$tFirstList total=${aggregates.total} recent=${recent.size} " +
                    "walBytes=${File(file.path + "-wal").length()}")
                db.close()
            }
            "exit-no-close", "exit-close", "exit-clean" -> {
                writeBatch(db, 50_000, 2_000)
                println("WROTE walBytes=${File(file.path + "-wal").length()}")
                System.out.flush()
                if (mode == "exit-clean") {
                    val r = kotlinx.coroutines.withTimeoutOrNull(4_000) {
                        db.walCheckpoint(WalPolicy.Event.SHUTDOWN)
                    }
                    println("SHUTDOWN checkpoint=$r walBytes=" +
                        File(file.path + "-wal").length())
                    db.close()
                } else if (mode == "exit-close") db.close()
                // exit-no-close deliberately mirrors Main.kt: no db.close()
            }
            "sync-forever" -> {
                var base = 100_000
                while (true) {
                    writeBatch(db, base, 100)
                    base += 100
                    println("SYNCED $base walBytes=${File(file.path + "-wal").length()}")
                    System.out.flush()
                    delay(20)
                }
            }
            "integrity" -> {
                val result = db.useReaderConnection { t ->
                    t.usePrepared("PRAGMA integrity_check") { st ->
                        if (st.step()) st.getText(0) else "?"
                    }
                }
                val count = db.fileDao().fileCount(-1001234567890L)
                println("INTEGRITY result=$result fileCount=$count " +
                    "walBytes=${File(file.path + "-wal").length()}")
                db.close()
            }
        }
    }
}

private suspend fun writeBatch(db: TeleDriveDatabase, from: Int, count: Int) {
    var i = from
    while (i < from + count) {
        val page = (i until minOf(i + 100, from + count)).toList()
        db.inImmediateTransaction {
            for (n in page) db.fileDao().upsert(
                FileEntity(
                    id = "file-%05d".format(n), folderId = null,
                    name = "subprocess photo $n.jpg", sizeBytes = 2_000_000L + n,
                    mimeType = "image/jpeg", category = FileCategory.IMAGE,
                    localPath = null, contentHash = null, chatId = -1001234567890L,
                    messageId = 2_000_000L + n, remoteFileId = "r$n",
                    remoteUniqueId = "u$n", backupState = BackupState.BACKED_UP,
                    createdAt = n.toLong(), modifiedAt = n.toLong(), addedAt = n.toLong(),
                    manifestExtra = "x".repeat(320), remoteBase = "y".repeat(240)
                )
            )
        }
        i += page.size
    }
}
