package com.drdisagree.teledrive.core.transfer

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.media.MediaPart
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.core.telegram.RemoteDocument
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramLimits
import com.drdisagree.teledrive.core.telegram.TelegramUploadEvent
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.data.remote.telegram.ManifestCodec
import com.drdisagree.teledrive.data.repository.ActiveChannel
import com.drdisagree.teledrive.data.repository.FakeSettings
import com.drdisagree.teledrive.data.repository.FolderPathResolver
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.TransferStage
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.testing.unused
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice 2 (upload, D04/D26/D33): "Preparing" was one unnamed bucket
 * covering limits, hashing, thumbnail generation, the pacer/flood
 * wait and the send itself, and thumbnail work could hold an upload
 * for a minute (serialised video frame grabs queued behind tile
 * generation). Every stage is named live, thumbnail work is bounded
 * off the critical path, cancel/pause during it answer promptly,
 * and a file Telegram does not hold yet is not counted in drive
 * usage totals.
 */
class UploadStageTest {

    private val dbFile = File.createTempFile("teledrive-upload-stage", ".db")
    private val database: TeleDriveDatabase =
        Room.databaseBuilder<TeleDriveDatabase>(name = dbFile.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
    private val transfers = database.transferDao()
    private val files = database.fileDao()
    private val source = File.createTempFile("upload-stage", ".mp4").apply {
        writeBytes(ByteArray(1024) { 7 })
    }

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
        source.delete()
    }

    /** Records the row's stage at each step of the upload path. */
    private inner class RecordingTelegram : TelegramClient by unused() {
        val stagesSeen = mutableListOf<TransferStage?>()
        var uploads = 0

        override suspend fun getLimits(): TelegramLimits {
            stagesSeen += transfers.byId(TRANSFER_ID)?.stage
            return TelegramLimits.REGULAR
        }

        override fun uploadDocument(
            chatId: Long,
            localPath: String,
            fileName: String,
            mimeType: String,
            caption: String,
            thumbnailPath: String?
        ): Flow<TelegramUploadEvent> {
            uploads++
            return flowOf(
                TelegramUploadEvent.Completed(
                    RemoteDocument(
                        chatId = chatId,
                        messageId = 4242,
                        remoteFileId = "remote-1",
                        uniqueFileId = "unique-1",
                        fileName = fileName,
                        mimeType = mimeType,
                        sizeBytes = source.length(),
                        caption = caption,
                        dateSeconds = 100
                    )
                )
            )
        }
    }

    private inner class SlowThumbnailStore(
        private val delayMs: Long
    ) : ThumbnailStore {
        var stageAtCall: TransferStage? = null

        override suspend fun thumbnailBytes(fileId: String): ByteArray? = null

        override suspend fun uploadThumbnailFile(fileId: String): File? {
            stageAtCall = transfers.byId(TRANSFER_ID)?.stage
            delay(delayMs)
            return null
        }

        override suspend fun storeFromDecrypted(fileId: String, plain: File) = Unit

        override suspend fun storeFromStream(
            fileId: String,
            parts: List<MediaPart>,
            encrypted: Boolean
        ) = Unit
    }

    /**
     * Blocks NON-cancellably, like the real video frame grab
     * (java semaphore acquire + Thread.sleep polling): coroutine
     * cancellation cannot interrupt it. The delay()-based fake
     * above cannot catch a scope that joins its child on cancel
     * (guardian F1) — this one can.
     */
    private inner class BlockingThumbnailStore : ThumbnailStore {
        val release = CountDownLatch(1)
        var stageAtCall: TransferStage? = null

        override suspend fun thumbnailBytes(fileId: String): ByteArray? = null

        override suspend fun uploadThumbnailFile(fileId: String): File? {
            stageAtCall = transfers.byId(TRANSFER_ID)?.stage
            release.await(60, TimeUnit.SECONDS)
            return null
        }

        override suspend fun storeFromDecrypted(fileId: String, plain: File) = Unit

        override suspend fun storeFromStream(
            fileId: String,
            parts: List<MediaPart>,
            encrypted: Boolean
        ) = Unit
    }

    private suspend fun seed() {
        files.upsert(
            FileEntity(
                id = FILE_ID, folderId = null, name = "movie.mp4",
                sizeBytes = source.length(), mimeType = "video/mp4",
                category = FileCategory.VIDEO, localPath = source.absolutePath,
                contentHash = null, chatId = CHAT_ID, messageId = null,
                remoteFileId = null, remoteUniqueId = null,
                backupState = BackupState.NONE, partCount = 0,
                createdAt = 1, modifiedAt = 1, addedAt = 1
            )
        )
        transfers.upsert(
            TransferEntity(
                id = TRANSFER_ID, type = TransferType.UPLOAD, fileId = FILE_ID,
                displayName = "movie.mp4", localPath = null, chatId = CHAT_ID,
                messageId = null, remoteFileId = null,
                sizeBytes = source.length(), state = TransferState.RUNNING,
                createdAt = 1, updatedAt = 1
            )
        )
    }

    private fun executor(
        telegram: TelegramClient,
        thumbnails: ThumbnailStore
    ): TransferExecutor {
        val settings = FakeSettings(UserPreferences())
        val codec = ManifestCodec(StreamCrypto(), unused())
        return TransferExecutor(
            messages = namedErrorMessages(),
            storagePaths = unused(),
            telegramClient = telegram,
            transferDao = transfers,
            fileDao = files,
            backupDao = database.backupDao(),
            manifestCodec = codec,
            folderPathResolver = FolderPathResolver(
                database.folderDao(),
                ActiveChannel(settings),
                database.folderTombstoneDao()
            ),
            thumbnailStore = thumbnails,
            streamCrypto = StreamCrypto(),
            wrappedKeyRepository = unused(),
            downloadWriter = unused(),
            fileImporter = object :
                com.drdisagree.teledrive.core.files.FileImporter by unused() {
                override fun isStaged(path: String): Boolean = false
            },
            settingsRepository = settings,
            filePartDao = database.filePartDao(),
            partUploader = PartUploader(
                unused(), unused(), database.filePartDao(), codec,
                StreamCrypto(), unused(), unused(),
                unused<DispatcherProvider>(),
                ApkIconUploader(unused(), unused(), StreamCrypto(), unused(), unused())
            ),
            partDownloader = PartDownloader(
                unused(), database.filePartDao(), StreamCrypto(), unused(), unused()
            ),
            apkIconUploader = ApkIconUploader(
                telegram, unused(), StreamCrypto(), thumbnails, unused()
            ),
            localCopyDeleter = unused()
        )
    }

    @Test
    fun `slow thumbnail cannot hold the upload and every stage is named`() =
        runBlocking {
            seed()
            val telegram = RecordingTelegram()
            val thumbnails = SlowThumbnailStore(delayMs = 60_000)

            val startedAt = System.currentTimeMillis()
            val outcome = withTimeout(20.seconds) {
                executor(telegram, thumbnails).execute(transfers.byId(TRANSFER_ID)!!)
            }
            val elapsed = System.currentTimeMillis() - startedAt

            assertEquals(TransferOutcome.Completed, outcome)
            assertEquals(1, telegram.uploads)
            assertTrue(
                "upload waited ${elapsed}ms on thumbnail work",
                elapsed < 10_000
            )
            assertEquals(
                listOf(TransferStage.CHECKING),
                telegram.stagesSeen
            )
            assertEquals(TransferStage.THUMBNAIL, thumbnails.stageAtCall)
        }

@Test
    fun `blocking thumbnail grab cannot hold the upload past its budget`() =
        runBlocking {
            seed()
            val telegram = RecordingTelegram()
            val thumbnails = BlockingThumbnailStore()
            try {
                val startedAt = System.currentTimeMillis()
                val outcome = withTimeout(20.seconds) {
                    executor(telegram, thumbnails)
                        .execute(transfers.byId(TRANSFER_ID)!!)
                }
                val elapsed = System.currentTimeMillis() - startedAt

                assertEquals(TransferOutcome.Completed, outcome)
                assertEquals(1, telegram.uploads)
                assertEquals(TransferStage.THUMBNAIL, thumbnails.stageAtCall)
                // Proceeds at the ~5 s budget: not instantly (the
                // budget was really waited) and not when the
                // blocking grab eventually returns (60 s latch).
                assertTrue(
                    "upload left thumbnail stage after ${elapsed}ms",
                    elapsed in 4_000..9_000
                )
            } finally {
                thumbnails.release.countDown()
            }
        }

    @Test
    fun `throwing thumbnail work never fails the upload`() = runBlocking {
        seed()
        val telegram = RecordingTelegram()
        val broken = object : ThumbnailStore by unused() {
            override suspend fun uploadThumbnailFile(fileId: String): File? =
                throw IllegalStateException("grab exploded")
        }
        val outcome = withTimeout(20.seconds) {
            executor(telegram, broken).execute(transfers.byId(TRANSFER_ID)!!)
        }
        assertEquals(TransferOutcome.Completed, outcome)
        assertEquals(1, telegram.uploads)
    }

    @Test
    fun `cancel during thumbnail work answers promptly and sends nothing`() =
        runBlocking {
            seed()
            val telegram = RecordingTelegram()
            val thumbnails = SlowThumbnailStore(delayMs = 60_000)
            val running = async {
                executor(telegram, thumbnails).execute(transfers.byId(TRANSFER_ID)!!)
            }
            // Let it reach the thumbnail stage, then cancel like he does.
            withTimeout(10.seconds) {
                while (transfers.byId(TRANSFER_ID)?.stage != TransferStage.THUMBNAIL) {
                    delay(25)
                }
            }
            val cancelledAt = System.currentTimeMillis()
            transfers.setState(TRANSFER_ID, TransferState.CANCELLED, cancelledAt)
            val outcome = withTimeout(10.seconds) { running.await() }

            assertEquals(TransferOutcome.Canceled, outcome)
            assertTrue(
                "cancel took ${System.currentTimeMillis() - cancelledAt}ms",
                System.currentTimeMillis() - cancelledAt < 3_000
            )
            assertEquals(0, telegram.uploads)
        }

    @Test
    fun `pause during thumbnail work answers promptly and sends nothing`() =
        runBlocking {
            seed()
            val telegram = RecordingTelegram()
            val thumbnails = SlowThumbnailStore(delayMs = 60_000)
            val running = async {
                executor(telegram, thumbnails).execute(transfers.byId(TRANSFER_ID)!!)
            }
            withTimeout(10.seconds) {
                while (transfers.byId(TRANSFER_ID)?.stage != TransferStage.THUMBNAIL) {
                    delay(25)
                }
            }
            transfers.setState(TRANSFER_ID, TransferState.PAUSED, System.currentTimeMillis())
            val outcome = withTimeout(10.seconds) { running.await() }

            assertEquals(TransferOutcome.Paused, outcome)
            assertEquals(0, telegram.uploads)
        }

    @Test
    fun `file Telegram does not hold yet is not in drive usage totals`() =
        runBlocking {
            seed()
            // Still preparing/uploading: no remote copy, so drive
            // usage must not claim it (D26).
            assertTrue(files.observeUsageByCategory(CHAT_ID).first().isEmpty())
            assertTrue(
                files.observeChannelKindUsage().first()
                    .all { it.fileCount == 0 && it.totalBytes == 0L }
            )

            // Once Telegram holds it, it counts.
            files.setRemoteMappingLogged(
                id = FILE_ID, chatId = CHAT_ID, messageId = 4242,
                remoteFileId = "remote-1", remoteUniqueId = "unique-1",
                state = BackupState.BACKED_UP, iconFileId = null
            )
            val usage = files.observeUsageByCategory(CHAT_ID).first()
            assertEquals(1, usage.sumOf { it.fileCount })
            assertEquals(source.length(), usage.sumOf { it.totalBytes })
        }

    private companion object {
        const val FILE_ID = "file-1"
        const val TRANSFER_ID = "transfer-1"
        const val CHAT_ID = 77L
    }
}
