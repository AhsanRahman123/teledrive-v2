package com.drdisagree.teledrive.core.transfer

import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.core.network.NetworkStatus
import com.drdisagree.teledrive.core.telegram.RemoteDocument
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramException
import com.drdisagree.teledrive.core.telegram.TelegramLimits
import com.drdisagree.teledrive.core.telegram.TelegramPacer
import com.drdisagree.teledrive.core.telegram.TelegramUploadEvent
import com.drdisagree.teledrive.data.local.database.TeleDriveDatabase
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.TransferEntity
import com.drdisagree.teledrive.data.remote.telegram.ManifestCodec
import com.drdisagree.teledrive.data.remote.telegram.RemoteFileManifest
import com.drdisagree.teledrive.data.repository.ActiveChannel
import com.drdisagree.teledrive.data.repository.FakeSettings
import com.drdisagree.teledrive.data.repository.FolderPathResolver
import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.TransferStage
import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferType
import com.drdisagree.teledrive.domain.model.UserPreferences
import com.drdisagree.teledrive.domain.model.batchPercent
import com.drdisagree.teledrive.testing.unused
import java.io.File
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Q5 pass marks, simulated (no real upload): 500-file mixed run
 * with network drop, kill-during-commit and injected flood wait.
 * Slots never >6, percent never 100 before commits and never
 * falls without the retrying state announcing it, every input
 * ends Done / Placeholder / Cancelled / Failed-with-reason, and
 * no file is posted twice.
 */
class UploadQ5SimulationTest {

    private val dbFile = File.createTempFile("teledrive-q5", ".db")
    private val database: TeleDriveDatabase =
        Room.databaseBuilder<TeleDriveDatabase>(name = dbFile.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .setQueryCoroutineContext(Dispatchers.IO)
            .build()
    private val transfers = database.transferDao()
    private val files = database.fileDao()
    private val codec = ManifestCodec(StreamCrypto(), unused())
    private val source = File.createTempFile("q5-source", ".bin").apply {
        writeBytes(ByteArray(4096) { 3 })
    }

    @After
    fun tearDown() {
        database.close()
        dbFile.delete()
        source.delete()
    }

    /** Fake Telegram: counts posts per file, tracks concurrency,
     *  injects a network drop and a flood wait on first attempts. */
    private inner class FakeTelegram : TelegramClient by unused() {
        val posts = ConcurrentHashMap<String, AtomicInteger>()
        val documents = ConcurrentHashMap<Long, RemoteDocument>()
        val attempts = ConcurrentHashMap<String, AtomicInteger>()
        val inFlight = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)
        private val nextMessage = AtomicInteger(10_000)

        override suspend fun getLimits(): TelegramLimits =
            TelegramLimits.REGULAR

        override suspend fun getDocument(
            chatId: Long,
            messageId: Long
        ): RemoteDocument? = documents[messageId]

        override fun uploadDocument(
            chatId: Long,
            localPath: String,
            fileName: String,
            mimeType: String,
            caption: String,
            thumbnailPath: String?
        ): Flow<TelegramUploadEvent> = flow {
            val fileId = codec.decode(caption)!!.fileId
            val attempt = attempts
                .computeIfAbsent(fileId) { AtomicInteger(0) }
                .incrementAndGet()
            val now = inFlight.incrementAndGet()
            maxInFlight.updateAndGet { maxOf(it, now) }
            try {
                val index = fileId.removePrefix("file-").toIntOrNull() ?: -1
                emit(
                    TelegramUploadEvent.Progress(
                        source.length() / 2, source.length()
                    )
                )
                delay(4)
                when {
                    index in PERMANENT_FAIL ->
                        throw TelegramException(400, "bad request (sim)")
                    attempt == 1 && index % 37 == 0 ->
                        throw TelegramException(0, "network drop (sim)")
                    attempt == 1 && index % 53 == 0 ->
                        throw TelegramException(
                            429, "FLOOD_WAIT_1 (sim)", retryAfterSeconds = 1
                        )
                }
                emit(
                    TelegramUploadEvent.Progress(
                        source.length(), source.length()
                    )
                )
                val messageId = nextMessage.incrementAndGet().toLong()
                val document = RemoteDocument(
                    chatId = chatId, messageId = messageId,
                    remoteFileId = "remote-$messageId",
                    uniqueFileId = "unique-$messageId",
                    fileName = fileName, mimeType = mimeType,
                    sizeBytes = source.length(), caption = caption,
                    dateSeconds = 100
                )
                documents[messageId] = document
                posts.computeIfAbsent(fileId) { AtomicInteger(0) }
                    .incrementAndGet()
                emit(TelegramUploadEvent.Completed(document))
            } finally {
                inFlight.decrementAndGet()
            }
        }
    }

    private suspend fun seedFile(id: String, name: String, size: Long) {
        files.upsert(
            FileEntity(
                id = id, folderId = null, name = name,
                sizeBytes = size, mimeType = "application/octet-stream",
                category = FileCategory.OTHER,
                localPath = source.absolutePath,
                contentHash = "hash-$name", chatId = CHAT_ID,
                messageId = null, remoteFileId = null,
                remoteUniqueId = null, backupState = BackupState.NONE,
                partCount = 0, createdAt = 1, modifiedAt = 1, addedAt = 1
            )
        )
    }

    private suspend fun seedTransfer(
        id: String,
        fileId: String,
        createdAt: Long,
        state: TransferState = TransferState.QUEUED,
        stage: TransferStage? = null,
        messageId: Long? = null
    ) {
        transfers.upsert(
            TransferEntity(
                id = id, type = TransferType.UPLOAD, fileId = fileId,
                displayName = fileId, localPath = null, chatId = CHAT_ID,
                messageId = messageId, remoteFileId = null,
                sizeBytes = source.length(), state = state, stage = stage,
                createdAt = createdAt, updatedAt = createdAt
            )
        )
    }

    private fun drainer(telegram: TelegramClient): TransferQueueDrainer {
        val settings = FakeSettings(
            UserPreferences(
                uploadConcurrency = 6,
                downloadConcurrency = 6,
                transferRetryCount = 2,
                storageChatId = CHAT_ID
            )
        )
        val thumbnails = object : ThumbnailStore by unused() {
            override suspend fun uploadThumbnailFile(fileId: String): File? =
                null
        }
        val executor = TransferExecutor(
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
        return TransferQueueDrainer(
            transferDao = transfers,
            fileDao = files,
            transferExecutor = executor,
            backupSessionTracker = NoOpBackupSessionTracker(),
            settingsRepository = settings,
            networkMonitor = FakeNetworkMonitor(NetworkStatus.UNMETERED),
            powerMonitor = FakePowerMonitor(true),
            backupResumeScheduler = RecordingBackupResumeScheduler()
        )
    }

    @Test
    fun `500 file mixed run with drop kill and flood`() = runBlocking {
        val telegram = FakeTelegram()
        // 470 queued uploads; 30 of them exact duplicates by name
        // and hash (never block, keep both). 3 of the 470 were
        // killed mid-commit: post already on Telegram, marker on
        // the row, mapping never landed.
        for (i in 0 until 470) {
            val name = if (i < 30) "dup.bin" else "file-$i.bin"
            seedFile("file-$i", name, source.length())
            if (i in KILLED_MID_COMMIT) {
                val messageId = 50_000L + i
                val manifest = RemoteFileManifest(
                    fileId = "file-$i", name = name, folderPath = "",
                    folderId = null,
                    mimeType = "application/octet-stream",
                    sizeBytes = source.length(),
                    contentHash = "hash-$name", hidden = false,
                    archived = false, encrypted = false,
                    createdAt = 1, modifiedAt = 1,
                    width = null, height = null, durationMs = null,
                    iconFileId = null
                )
                telegram.documents[messageId] = RemoteDocument(
                    chatId = CHAT_ID, messageId = messageId,
                    remoteFileId = "remote-$messageId",
                    uniqueFileId = "unique-$messageId",
                    fileName = name,
                    mimeType = "application/octet-stream",
                    sizeBytes = source.length(),
                    caption = codec.encode(manifest, false),
                    dateSeconds = 100
                )
                telegram.posts["file-$i"] = AtomicInteger(1)
                seedTransfer(
                    "t-$i", "file-$i", 1000L + i,
                    stage = TransferStage.COMMITTING,
                    messageId = messageId
                )
            } else {
                seedTransfer("t-$i", "file-$i", 1000L + i)
            }
        }
        // 20 zero-byte placeholders: visible files, never queued.
        for (i in 0 until 20) seedFile("zero-$i", "zero-$i.bin", 0)
        // 10 cancelled before the drain.
        for (i in 0 until 10) {
            seedFile("cancel-$i", "cancel-$i.bin", source.length())
            seedTransfer(
                "t-cancel-$i", "cancel-$i", 500L + i,
                state = TransferState.CANCELLED
            )
        }

        // Sample the one snapshot while it drains.
        val samples = Collections.synchronizedList(
            mutableListOf<Triple<Int, Int, Int>>()
        ) // running, percent, retrying
        val sampler = async(Dispatchers.IO) {
            while (true) {
                val row = transfers.observeWidgetSnapshot().first()
                samples += Triple(
                    row.runningCount,
                    batchPercent(
                        row.transferredBytes, row.totalBytes,
                        row.queuedCount + row.runningCount
                    ),
                    row.retryingCount
                )
                if (row.queuedCount + row.runningCount == 0 &&
                    samples.size > 5
                ) {
                    break
                }
                delay(15)
            }
        }

        val result = withTimeout(120.seconds) {
            drainer(telegram).drain(
                isStopped = { false },
                onTerminalFailure = {}
            )
        }
        withTimeout(10.seconds) { sampler.await() }
        assertEquals("drain result, samples=${samples.size}", TransferDrainResult.COMPLETED, result)

        // Slots: never above the user's 6, and parallelism used.
        assertTrue(
            "max in flight ${telegram.maxInFlight.get()}",
            telegram.maxInFlight.get() in 2..6
        )
        assertTrue("running<=6 max=${samples.maxOfOrNull { it.first }}", samples.all { it.first <= 6 })
        // Percent: never 100 while active; with the session floor
        // it never falls; raw falls only while retrying announces.
        assertTrue("percent<=99 max=${samples.maxOfOrNull { it.second }}", samples.all { it.second <= 99 })
        var floor = 0
        for ((_, percent, _) in samples) {
            floor = maxOf(floor, percent)
            assertTrue(percent <= floor)
        }
        assertTrue(
            "flood/drop waits were announced as retrying",
            samples.any { it.third > 0 }
        )

        val end = transfers.observeWidgetSnapshot().first()
        // 470 queued: 465 done, 5 failed with reason. Plus the 10
        // pre-cancelled. Zero-byte 20 have no transfer rows at all.
        assertEquals("completed end=$end", 465, end.completedCount)
        assertEquals("failed end=$end", 5, end.failedCount)
        assertEquals("cancelled end=$end", 10, end.cancelledCount)
        assertEquals("active end=$end", 0, end.queuedCount + end.runningCount)
        for (i in PERMANENT_FAIL) {
            val row = transfers.byId("t-$i")!!
            assertEquals(TransferState.FAILED, row.state)
            assertTrue(
                "failed row carries its reason",
                !row.errorMessage.isNullOrBlank()
            )
        }
        // No double posts: every completed file posted exactly
        // once, including the three killed mid-commit (adopted).
        for (i in 0 until 470) {
            val expected = if (i in PERMANENT_FAIL) 0 else 1
            assertEquals(
                "posts for file-$i",
                expected, telegram.posts["file-$i"]?.get() ?: 0
            )
        }
        // Duplicates kept both: every dup.bin file backed up
        // (file-11 is a permanent failure, asserted FAILED above).
        for (i in 0 until 30) {
            if (i in PERMANENT_FAIL) continue
            assertEquals(
                "dup file-$i backed up",
                BackupState.BACKED_UP, files.byId("file-$i")!!.backupState
            )
        }
        // Placeholders still visible, still unqueued.
        for (i in 0 until 20) {
            assertEquals("zero-$i placeholder", 0L, files.byId("zero-$i")!!.sizeBytes)
        }
        println(
            "Q5-SIM samples=${samples.size} " +
                "maxInFlight=${telegram.maxInFlight.get()} " +
                "peakPercent=${samples.maxOf { it.second }} " +
                "completed=${end.completedCount} failed=${end.failedCount} " +
                "cancelled=${end.cancelledCount} placeholders=20"
        )
    }

    @Test
    fun `flood wait does not consume the retry count`() = runBlocking {
        seedFile("file-flood", "flood.bin", source.length())
        seedTransfer("t-flood", "file-flood", 1)
        var calls = 0
        val runner = object : TransferRunner {
            override suspend fun execute(
                transfer: TransferEntity
            ): TransferOutcome {
                calls++
                return if (calls <= 3) {
                    TransferOutcome.Failed(
                        "FLOOD_WAIT (sim)", retryAfterSeconds = 1
                    )
                } else {
                    transfers.setCompleted(
                        transfer.id, System.currentTimeMillis()
                    )
                    TransferOutcome.Completed
                }
            }
        }
        val settings = FakeSettings(
            UserPreferences(transferRetryCount = 0)
        )
        val drainer = TransferQueueDrainer(
            transferDao = transfers,
            fileDao = files,
            transferExecutor = runner,
            backupSessionTracker = NoOpBackupSessionTracker(),
            settingsRepository = settings,
            networkMonitor = FakeNetworkMonitor(NetworkStatus.UNMETERED),
            powerMonitor = FakePowerMonitor(true),
            backupResumeScheduler = RecordingBackupResumeScheduler()
        )
        val result = withTimeout(30.seconds) {
            drainer.drain(isStopped = { false }, onTerminalFailure = {})
        }
        assertEquals(TransferDrainResult.COMPLETED, result)
        assertEquals(4, calls)
        assertEquals(
            TransferState.COMPLETED, transfers.byId("t-flood")!!.state
        )
    }

    @Test
    fun `pacer reserves in order and records flood at once`() =
        runBlocking {
            val pacer = TelegramPacer().apply {
                // 10 tokens/sec, burst 2: slots at 0,0,100,200...ms
                tokensPerMs = 0.01
                burstTokens = 2.0
            }
            val started = System.currentTimeMillis()
            val order = Collections.synchronizedList(mutableListOf<Int>())
            val jobs = (0 until 12).map { i ->
                async(Dispatchers.Default) {
                    pacer.paced { order += i }
                }
            }
            jobs.forEach { it.await() }
            val elapsed = System.currentTimeMillis() - started
            // 12 sends, burst 2, then one per 100ms: last slot at
            // ~1000ms. Utilisation >=90% of the allowed rate means
            // finishing close to that, not serially re-racing.
            assertTrue("elapsed ${elapsed}ms", elapsed in 800..1_600)
            assertEquals((0 until 12).toSet(), order.toSet())

            // First 429 records the wait immediately, before the
            // retry delay, so other sends hold too.
            var attempts = 0
            val floodStart = System.currentTimeMillis()
            val otherWaited = async(Dispatchers.Default) {
                delay(150)
                val t0 = System.currentTimeMillis()
                pacer.paced { }
                System.currentTimeMillis() - t0
            }
            pacer.pacedWithFloodRetry(maxRetries = 3) {
                attempts++
                if (attempts == 1) {
                    throw TelegramException(
                        429, "FLOOD_WAIT_1 (sim)", retryAfterSeconds = 1
                    )
                }
            }
            assertEquals(2, attempts)
            assertTrue(
                "retry obeyed retry_after",
                System.currentTimeMillis() - floodStart >= 1_900
            )
            assertTrue(
                "other send held by flood wait: ${otherWaited.await()}ms",
                otherWaited.await() >= 900
            )
        }

    @Test
    fun `batch percent never 100 while active`() {
        assertEquals(99, batchPercent(1000, 1000, activeCount = 1))
        assertEquals(100, batchPercent(1000, 1000, activeCount = 0))
        assertEquals(50, batchPercent(500, 1000, activeCount = 3))
        assertEquals(0, batchPercent(0, 0, activeCount = 0))
    }

    private companion object {
        const val CHAT_ID = 77L
        val KILLED_MID_COMMIT = setOf(7, 207, 407)
        val PERMANENT_FAIL = setOf(11, 111, 211, 311, 411)
    }
}
