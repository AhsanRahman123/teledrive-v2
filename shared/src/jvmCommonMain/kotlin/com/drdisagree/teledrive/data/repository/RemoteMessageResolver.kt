package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.core.common.SafeLog
import com.drdisagree.teledrive.core.telegram.RemoteDocument
import com.drdisagree.teledrive.core.telegram.RemoteDocumentPage
import com.drdisagree.teledrive.core.telegram.TelegramClient
import com.drdisagree.teledrive.core.telegram.TelegramException
import com.drdisagree.teledrive.data.remote.telegram.ManifestCodec
import com.drdisagree.teledrive.data.remote.telegram.RemoteFileManifest
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/**
 * The one place that answers "which channel message is this file's?"
 * (PC-37).
 *
 * The publish repair ladder needs that answer from the direction of a
 * row whose stored binding is dead — "which message carries THIS row's
 * uuid / unique id?" — so the decoding and scanning live here: the
 * ladder uses [scanChannel] plus the same manifest decoding
 * ([manifestOf]), and a scan miss is only ever read as conclusive when
 * [ChannelIndex.complete] says the pass covered the whole channel.
 */
class RemoteMessageResolver(
    private val telegramClient: TelegramClient,
    private val manifestCodec: ManifestCodec
) {

    /**
     * The decoded td1 manifest a document's caption carries, or null
     * for a caption-less document, a locked (encrypted-key) caption,
     * or a caption that is not a file manifest at all.
     */
    fun manifestOf(document: RemoteDocument): RemoteFileManifest? =
        if (manifestCodec.isLocked(document.caption)) {
            null
        } else {
            manifestCodec.decode(document.caption)
        }

    /**
     * One full pass over a channel's documents, indexed for repair
     * lookups. [ChannelIndex.complete] is false when the pass was cut
     * short (stopped, a fetch failed, or the page cap was reached):
     * positive hits from a partial pass are still trustworthy, but a
     * MISS is not — the caller must not conclude a file's message is
     * gone from an incomplete index.
     */
    suspend fun scanChannel(
        chatId: Long,
        isStopped: () -> Boolean = { false }
    ): ChannelIndex {
        val byUuid = mutableMapOf<String, RemoteDocument>()
        val byUniqueId = mutableMapOf<String, RemoteDocument>()
        var fromMessageId = 0L
        var pages = 0
        var complete = false
        while (pages++ < MAX_PAGES) {
            if (isStopped()) break
            val page = try {
                fetchPage(chatId, fromMessageId)
            } catch (e: TelegramException) {
                SafeLog.w(
                    TAG,
                    "Channel scan for repair stopped early in chat $chatId: ${e.message}"
                )
                break
            }
            if (page.documents.isEmpty() && page.nextFromMessageId == 0L) {
                complete = true
                break
            }
            for (document in page.documents) {
                manifestOf(document)?.let { manifest ->
                    // Split files: every part message carries the
                    // parent uuid, but only part 0's message is the
                    // row's binding. Pages arrive newest-first, so a
                    // later part can precede part 0 — prefer the
                    // adoptable (non-later-part) document for a uuid.
                    val existing = byUuid[manifest.fileId]
                    val existingIsLaterPart = existing?.let { manifestOf(it) }
                        ?.let { it.isPart && it.partIndex != 0 } == true
                    val thisIsLaterPart = manifest.isPart && manifest.partIndex != 0
                    if (existing == null || (existingIsLaterPart && !thisIsLaterPart)) {
                        byUuid[manifest.fileId] = document
                    }
                }
                byUniqueId.putIfAbsent(document.uniqueFileId, document)
            }
            if (page.nextFromMessageId == 0L) {
                complete = true
                break
            }
            fromMessageId = page.nextFromMessageId
        }
        SafeLog.d(
            TAG,
            "Channel scan for repair in chat $chatId: ${byUuid.size} manifests, " +
                "${byUniqueId.size} documents, complete=$complete"
        )
        return ChannelIndex(byUuid, byUniqueId, complete)
    }

    private suspend fun fetchPage(chatId: Long, fromMessageId: Long): RemoteDocumentPage {
        var retries = 0
        while (true) {
            try {
                return telegramClient.fetchDocuments(chatId, fromMessageId, PAGE_SIZE)
            } catch (e: TelegramException) {
                if (e.isRateLimit && retries++ < MAX_RATE_LIMIT_RETRIES) {
                    delay((((e.retryAfterSeconds ?: 5) + 1) * 1000L).milliseconds)
                } else {
                    throw e
                }
            }
        }
    }

    data class ChannelIndex(
        val byUuid: Map<String, RemoteDocument>,
        val byUniqueId: Map<String, RemoteDocument>,
        val complete: Boolean
    )

    companion object {
        private const val TAG = "RemoteMessageResolver"
        private const val PAGE_SIZE = 100
        private const val MAX_PAGES = 2000
        private const val MAX_RATE_LIMIT_RETRIES = 5
    }
}
