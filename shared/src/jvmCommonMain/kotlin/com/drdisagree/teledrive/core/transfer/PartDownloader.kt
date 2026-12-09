package com.drdisagree.teledrive.core.transfer

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.crypto.CryptoKeys
import com.drdisagree.teledrive.core.crypto.KeyUnavailableException
import com.drdisagree.teledrive.core.crypto.StreamCrypto
import com.drdisagree.teledrive.core.crypto.WrappedKeyRepository
import com.drdisagree.teledrive.core.files.DiscardingOutputStream
import com.drdisagree.teledrive.core.files.HashAccumulator
import com.drdisagree.teledrive.core.files.PartialDownload
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramDownloadEvent
import com.drdisagree.teledrive.data.local.dao.FilePartDao
import com.drdisagree.teledrive.data.local.entity.FilePartEntity
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File
import com.drdisagree.teledrive.core.dispatchers.DispatcherProvider
import kotlinx.coroutines.withContext

/**
 * The partly built file is kept between attempts, so a download resumes from the part it reached.
 */
class PartDownloader(
    private val telegramClient: TelegramClient,
    private val filePartDao: FilePartDao,
    private val streamCrypto: StreamCrypto,
    private val wrappedKeyRepository: WrappedKeyRepository,
    private val dispatchers: DispatcherProvider
) {

    fun download(
        fileId: String,
        encrypted: Boolean,
        target: PartialDownload
    ): Flow<PartDownloadEvent> = flow {
        val parts = filePartDao.partsOf(fileId).sortedBy { it.partIndex }
        if (parts.isEmpty()) error("File has no parts on record")

        val resumeFrom = withContext(dispatchers.io) { resumePoint(target, parts) }
        var written = resumeFrom.second
        emit(PartDownloadEvent.Progress(written))

        for (part in parts.drop(resumeFrom.first)) {
            val remoteFileId = part.remoteFileId ?: error("Part ${part.partIndex + 1} is missing")
            var downloaded: String? = null
            telegramClient.downloadDocument(remoteFileId).collect { event ->
                when (event) {
                    is TelegramDownloadEvent.Progress ->
                        emit(PartDownloadEvent.Progress(written + event.transferredBytes.coerceAtMost(part.plainSize)))

                    is TelegramDownloadEvent.Completed -> downloaded = event.localPath
                }
            }

            val source = downloaded?.let(::File)?.takeIf { it.exists() }
                ?: error("Part ${part.partIndex + 1} did not download")

            emit(PartDownloadEvent.Joining(part.partIndex))
            try {
                withContext(dispatchers.io) {
                    appendPart(source, target, encrypted, part)
                    if (target.length() != written + part.plainSize) {
                        error("Part ${part.partIndex + 1} was not written completely")
                    }
                }
            } catch (error: Throwable) {
                // A part that fails verification (or writing) must not leave
                // its bytes in the partial: roll back to the last verified
                // offset, under NonCancellable so the rollback itself cannot
                // be cancelled away. Earlier verified parts stay resumable.
                withContext(NonCancellable + dispatchers.io) { target.truncate(written) }
                throw error
            } finally {
                runCatching { telegramClient.deleteLocalCopy(remoteFileId) }
                    .onFailure { SafeLog.w(TAG, "Could not free part ${part.partIndex + 1}", it) }
            }

            written += part.plainSize
            emit(PartDownloadEvent.Progress(written))
        }

        emit(PartDownloadEvent.Completed(target.token))
    }

    private fun appendPart(
        source: File,
        target: PartialDownload,
        encrypted: Boolean,
        part: FilePartEntity
    ) {
        val hasher = part.plainHash?.let { HashAccumulator() }
        target.append { output ->
            val hashedOutput = hasher?.wrap(output) ?: output
            val buffered = hashedOutput.buffered()
            if (encrypted) {
                val key = wrappedKeyRepository.get(CryptoKeys.CONTENT)
                    ?: throw KeyUnavailableException(CryptoKeys.CONTENT)
                source.inputStream().buffered().use { input ->
                    streamCrypto.decryptStream(key, input, buffered)
                }
            } else {
                source.inputStream().buffered().use { input -> input.copyTo(buffered) }
            }
            buffered.flush()
        }
        if (part.plainHash != null && hasher?.result() != part.plainHash) {
            throw PartIntegrityException(part.partIndex)
        }
    }

    /**
     * Only verified whole parts count towards a resume: a half-written one
     * cannot be trusted and is fetched again, and neither can a whole one
     * whose bytes no longer hash to the recorded value.
     *
     * Gate G10 assumption audit — the hash-less row is the type specimen.
     * This check assumes each part row's `plainHash` describes the bytes
     * that were uploaded for that part. For rows written before schema
     * v18 the hash is missing, and the assumption cannot even be stated,
     * so a hash-less part NEVER counts as covered here: its bytes are
     * re-fetched and verified against the hash the upload/sync legs have
     * since recorded (PartUploader writes it at upload; sync heals it
     * from the part manifest in SyncRepositoryImpl.recordPart). The row
     * is healed permanently the first time either leg supplies the hash;
     * until then the safe answer is "not covered", not "trusted".
     */
    private fun resumePoint(target: PartialDownload, parts: List<FilePartEntity>): Pair<Int, Long> {
        val length = target.length()
        if (length == 0L) return 0 to 0L
        var covered = 0L
        var index = 0
        target.read().use { input ->
            for (part in parts) {
                if (part.partIndex != index || part.plainOffset != covered ||
                    part.plainHash == null || covered + part.plainSize > length
                ) break
                val hasher = HashAccumulator()
                val ranged = RangeInputStream(input, part.plainSize)
                val copied = hasher.wrap(ranged).copyTo(DiscardingOutputStream)
                if (copied != part.plainSize || hasher.result() != part.plainHash) break
                covered += copied
                index++
            }
        }
        if (covered != length) target.truncate(covered)
        return index to covered
    }

    private companion object {
        const val TAG = "PartDownloader"
    }
}

internal class PartIntegrityException(val partIndex: Int) : IllegalStateException("Part ${partIndex + 1} failed SHA-256 verification")
