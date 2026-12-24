package com.drdisagree.teledrive.data.local

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.data.local.database.JournalSizeLimitedDriver
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.database.WalPolicy
import com.drdisagree.teledrive.data.local.database.walCheckpoint
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** WAL fix (2026-12-24): one checkpoint policy + per-connection limit. */
class WalPolicyTest {

    @Test
    fun `policy decides passive idle truncate only post-bulk idle-over shutdown`() {
        assertEquals(
            WalPolicy.Checkpoint.PASSIVE,
            WalPolicy.decide(WalPolicy.Event.IDLE, 10L * 1024 * 1024)
        )
        assertEquals(
            WalPolicy.Checkpoint.PASSIVE,
            WalPolicy.decide(WalPolicy.Event.IDLE, WalPolicy.TRUNCATE_OVER_BYTES)
        )
        assertEquals(
            WalPolicy.Checkpoint.TRUNCATE,
            WalPolicy.decide(WalPolicy.Event.IDLE, WalPolicy.TRUNCATE_OVER_BYTES + 1)
        )
        assertEquals(
            WalPolicy.Checkpoint.NONE,
            WalPolicy.decide(WalPolicy.Event.IDLE, 0L)
        )
        assertEquals(
            WalPolicy.Checkpoint.TRUNCATE,
            WalPolicy.decide(WalPolicy.Event.POST_BULK, 0L)
        )
        assertEquals(
            WalPolicy.Checkpoint.TRUNCATE,
            WalPolicy.decide(WalPolicy.Event.SHUTDOWN, 0L)
        )
        // Guardian HOLD: idle TRUNCATE is gated on no active
        // sync/transfer/publish writer; mid-sync it must PASSIVE
        // however large the WAL, so the tick cannot stall the
        // sync's next page on the writer connection.
        assertEquals(
            WalPolicy.Checkpoint.PASSIVE,
            WalPolicy.decide(
                WalPolicy.Event.IDLE,
                WalPolicy.TRUNCATE_OVER_BYTES + 1,
                writersActive = true
            )
        )
        assertEquals(
            WalPolicy.Checkpoint.PASSIVE,
            WalPolicy.decide(
                WalPolicy.Event.IDLE, 64L * 1024 * 1024, writersActive = true
            )
        )
        assertEquals(
            WalPolicy.Checkpoint.NONE,
            WalPolicy.decide(WalPolicy.Event.IDLE, 0L, writersActive = true)
        )
    }

    @Test
    fun `shutdown checkpoint and close on never-opened database`() {
        // Guardian HOLD: shutdown no longer gates on the startup
        // journal-mode read having succeeded, so the checkpoint +
        // close sequence must be safe when nothing opened the DB
        // yet (and when that read failed part-way).
        val file = File.createTempFile("wal-unopened", ".db")
        file.delete()
        val db = Room.databaseBuilder<TeleDriveDatabase>(name = file.absolutePath)
            .setDriver(JournalSizeLimitedDriver(BundledSQLiteDriver()))
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
        try {
            val result = runBlocking { db.walCheckpoint(WalPolicy.Event.SHUTDOWN) }
            assertEquals(WalPolicy.Checkpoint.TRUNCATE, result?.checkpoint)
            db.close()
            assertTrue("-wal left behind", !File(file.path + "-wal").exists())
        } finally {
            runCatching { db.close() }
            listOf("", "-wal", "-shm").forEach { File(file.path + it).delete() }
        }
    }

    private fun pragmaLong(connection: SQLiteConnection, sql: String): Long {
        val statement = connection.prepare(sql)
        try {
            check(statement.step()) { "no row for $sql" }
            return statement.getLong(0)
        } finally {
            statement.close()
        }
    }

    private fun pragmaText(connection: SQLiteConnection, sql: String): String {
        val statement = connection.prepare(sql)
        try {
            check(statement.step()) { "no row for $sql" }
            return statement.getText(0) ?: "null"
        } finally {
            statement.close()
        }
    }

    @Test
    fun `journal size limit set on every connection and sqlite past wal-reset fix`() {
        val file = File.createTempFile("wal-policy", ".db")
        file.delete()
        val driver = JournalSizeLimitedDriver(BundledSQLiteDriver())
        val connections = List(3) { driver.open(file.absolutePath) }
        try {
            connections.forEach { connection ->
                assertEquals(
                    WalPolicy.JOURNAL_SIZE_LIMIT_BYTES,
                    pragmaLong(connection, "PRAGMA journal_size_limit")
                )
            }
            val version = pragmaText(connections[0], "SELECT sqlite_version()")
            val parts = version.split(".").map { it.toInt() }
            // WAL-reset fix: 3.51.3, backport 3.50.7. Bundled must be
            // on/after one of those lines; 3.50.1 was affected.
            val fixed = (parts[0] > 3) ||
                (parts[1] > 51) ||
                (parts[1] == 51 && parts[2] >= 3) ||
                (parts[1] == 50 && parts[2] >= 7)
            assertTrue("sqlite_version=$version is in WAL-reset range", fixed)
        } finally {
            connections.forEach { it.close() }
            listOf("", "-wal", "-shm").forEach { File(file.path + it).delete() }
        }
    }
}
