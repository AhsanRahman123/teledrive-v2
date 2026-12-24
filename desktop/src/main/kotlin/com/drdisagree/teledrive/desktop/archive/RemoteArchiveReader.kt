package com.drdisagree.teledrive.desktop.archive

import com.drdisagree.teledrive.core.media.MediaByteSource
import java.io.File
import kotlinx.coroutines.runBlocking

/**
 * Browses any archive that still lives on Telegram without downloading
 * it whole — the phone's behaviour, for every format:
 *
 * - ZIP (and CBZ/APK-shaped zips): central directory at the tail, one
 *   ranged read for the listing, entry bytes on open
 *   ([RemoteZipReader]).
 * - 7z / RAR / plain TAR: the SevenZipJBinding engine over a ranged
 *   seekable stream — it reads the header/index ranges to list, and
 *   an entry's own ranges (plus its solid-block prefix, the format's
 *   honest cost) to open it. Encrypted 7z, which the 2016 binding
 *   cannot read, goes to Commons Compress over a ranged seekable
 *   channel instead, with the password.
 * - tar.gz/.xz/.bz2/.zst: a stream format — listing decompresses
 *   from the start over ranged reads (no temp copy, nothing saved),
 *   with the true fetched count shown while it scans. Opening an
 *   entry re-scans the same way.
 * - Split volumes (.001…): the other volumes are separate files this
 *   one cannot see, so it says so plainly instead of downloading
 *   part one and failing.
 *
 * [onBytesFetched] reports true bytes pulled so far, for the honest
 * progress words. Blocking: call from an IO thread.
 */
class RemoteArchiveReader private constructor(
    private val ranged: RangedByteSource?,
    private val delegate: ArchiveReader?,
    private val zipReader: RemoteZipReader?,
    override val format: ArchiveFormat,
    override val entries: List<ArchiveEntryInfo>,
    private val cachedZipSource: CachedMediaByteSource? = null
) : ArchiveReader {

    override fun extract(
        entryPath: String,
        dest: File,
        guard: ArchiveGuard,
        onProgress: (written: Long, total: Long) -> Unit
    ) {
        // The ranged sources poll this guard while a chunk fetch
        // stalls, so a preempted thumbnail/prefetch holder frees
        // the reader within one poll (2.1.12). The gate serialises
        // holders, so one active guard is the whole truth.
        ranged?.activeGuard = guard
        cachedZipSource?.activeGuard = guard
        try {
            extractBound(entryPath, dest, guard, onProgress)
        } finally {
            if (ranged?.activeGuard === guard) ranged.activeGuard = null
            if (cachedZipSource?.activeGuard === guard) {
                cachedZipSource.activeGuard = null
            }
        }
    }

    private fun extractBound(
        entryPath: String,
        dest: File,
        guard: ArchiveGuard,
        onProgress: (written: Long, total: Long) -> Unit
    ) {
        val zip = zipReader
        if (zip != null) {
            val entry = entries.firstOrNull { it.path == entryPath }
                ?: throw CorruptArchiveException("Entry not in this archive: $entryPath")
            guard.check()
            dest.parentFile?.mkdirs()
            // Guard + true bytes through the ranged fetch (slice 8):
            // this path used to report progress only at the end and
            // could not be aborted mid-entry at all.
            runBlocking { zip.extract(entryPath, dest, guard, onProgress) }
            return
        }
        val reader = delegate
            ?: throw CorruptArchiveException("This archive is not open")
        reader.extract(entryPath, dest, guard, onProgress)
    }

    /** Extracts one entry's bytes in memory (manifest/icon-sized entries). */
    fun extractBytes(entryPath: String, maxBytes: Long = 64L * 1024 * 1024): ByteArray {
        val entry = entries.firstOrNull { it.path == entryPath }
            ?: throw CorruptArchiveException("Entry not in this archive: $entryPath")
        require(entry.sizeBytes in 0..maxBytes) {
            "Entry $entryPath is ${entry.sizeBytes} bytes, over the $maxBytes in-memory cap"
        }
        val temp = File.createTempFile("remote-entry", ".bin")
        try {
            extract(entryPath, temp)
            return temp.readBytes()
        } finally {
            temp.delete()
        }
    }

    override fun close() {
        runCatching { delegate?.close() }
        runCatching { zipReader?.close() }
        runCatching { ranged?.close() }
    }

    companion object {

        /**
         * Opens [format] over [source]. [password] is exercised where
         * the format needs it to list (encrypted 7z header, RAR);
         * encrypted ZIP entries list without one and fail at extract
         * with [PasswordRequiredException], as locally.
         */
        fun open(
            source: MediaByteSource,
            format: ArchiveFormat,
            password: String? = null,
            guard: ArchiveGuard = ArchiveGuard.withDefaultDeadline(),
            onBytesFetched: (Long) -> Unit = {}
        ): RemoteArchiveReader {
            return try {
                openOnce(source, format, password, guard, onBytesFetched)
            } catch (failure: Exception) {
                if (failure is PasswordRequiredException ||
                    failure is WrongPasswordException ||
                    format == ArchiveFormat.SPLIT
                ) {
                    runCatching { source.close() }
                    throw failure
                }
                // Mislabelled container (zip wearing .cbr, rar wearing
                // .cbz): sniff the head over the same ranged source
                // and retry once by content.
                val sniffed = runCatching {
                    val head = runBlocking { source.read(0, 512) }
                    ArchiveFormats.sniffBytes(head)
                }.getOrNull()
                if (sniffed == null || sniffed == format) {
                    runCatching { source.close() }
                    throw failure
                }
                try {
                    openOnce(source, sniffed, password, guard, onBytesFetched)
                } catch (retryFailure: Exception) {
                    runCatching { source.close() }
                    throw retryFailure
                }
            }
        }

        private fun openOnce(
            source: MediaByteSource,
            format: ArchiveFormat,
            password: String?,
            guard: ArchiveGuard,
            onBytesFetched: (Long) -> Unit
        ): RemoteArchiveReader {
            guard.check()
            if (format == ArchiveFormat.SPLIT) {
                throw UnsupportedArchiveException(
                    "This is one part of a split archive. The other parts " +
                        "(.002, .003, ...) are separate files, so it cannot be " +
                        "browsed online — download all parts into one folder " +
                        "and open the first part there."
                )
            }
            if (format == ArchiveFormat.ZIP) {
                // Chunk-cached source: index ping-pong and entry
                // switching re-read ranges already pulled, and the
                // fetched counter reports unique wire bytes, so it
                // can never run past the archive's own size.
                val cachedSource =
                    CachedMediaByteSource(source, onBytesFetched)
                cachedSource.activeGuard = guard
                val zip = RemoteZipReader(cachedSource)
                // On failure the source stays open: the caller may
                // sniff and retry with the real format.
                val entries = try {
                    runBlocking { zip.list() }
                } finally {
                    if (cachedSource.activeGuard === guard) {
                        cachedSource.activeGuard = null
                    }
                }
                return RemoteArchiveReader(
                    null, null, zip, format, entries, cachedSource
                )
            }
            val ranged = RangedByteSource(source, onBytesFetched)
            ranged.activeGuard = guard
            try {
                val reader = openRanged(ranged, format, password, guard)
                return RemoteArchiveReader(ranged, reader, null, format, reader.entries)
            } catch (failure: Exception) {
                runCatching { ranged.close(closeSource = false) }
                throw failure
            } finally {
                if (ranged.activeGuard === guard) {
                    ranged.activeGuard = null
                }
            }
        }

        private fun openRanged(
            ranged: RangedByteSource,
            format: ArchiveFormat,
            password: String?,
            guard: ArchiveGuard
        ): ArchiveReader = when (format) {
            ArchiveFormat.SEVEN_ZIP -> openSevenZipRanged(ranged, password, guard)
            ArchiveFormat.RAR -> {
                if (!ArchiveEngine.bindingAvailable) {
                    throw UnsupportedArchiveException(
                        "RAR archives need the archive engine natives, which " +
                            "are not available on this computer"
                    )
                }
                SevenZipBindingReader.open(
                    RangedMediaInStream(ranged), ArchiveFormat.RAR, password, guard,
                    ArchiveFormat.RAR
                )
            }
            ArchiveFormat.TAR -> {
                if (ArchiveEngine.bindingAvailable) {
                    SevenZipBindingReader.open(
                        RangedMediaInStream(ranged), ArchiveFormat.TAR, password, guard,
                        ArchiveFormat.TAR
                    )
                } else {
                    // No binding natives (macOS arm64): walk the
                    // fixed-size tar headers by offset. The
                    // Commons Compress stream reader skips entry
                    // data by reading it, which fetched the whole
                    // archive just to list it (CI 2026-12-24).
                    SeekableTarReader.open(ranged, guard)
                }
            }
            ArchiveFormat.TAR_GZ, ArchiveFormat.TAR_XZ,
            ArchiveFormat.TAR_BZ2, ArchiveFormat.TAR_ZST ->
                TarArchiveReader.openStream(
                    { RangedMediaInputStream(ranged) }, format, guard
                )
            else -> throw UnsupportedArchiveException(
                "This archive format cannot be browsed online"
            )
        }

        private fun openSevenZipRanged(
            ranged: RangedByteSource,
            password: String?,
            guard: ArchiveGuard
        ): ArchiveReader {
            if (password != null) {
                // The binding cannot read modern encrypted 7z at all;
                // Commons Compress over the ranged channel can.
                return SevenZCompressReader.openChannel(
                    { RangedMediaByteChannel(ranged) }, password, guard
                )
            }
            if (ArchiveEngine.bindingAvailable) {
                val reader = runCatching {
                    SevenZipBindingReader.open(
                        RangedMediaInStream(ranged), ArchiveFormat.SEVEN_ZIP, null,
                        guard, ArchiveFormat.SEVEN_ZIP
                    )
                }.getOrNull()
                if (reader != null && reader.entries.none { it.encrypted } &&
                    reader.entries.all { it.path.isNotBlank() }
                ) {
                    return reader
                }
                val encrypted = reader != null
                reader?.close()
                if (encrypted) throw PasswordRequiredException()
            }
            // No binding, or its open failed (header-encrypted 7z
            // surfaces here): the pure-Java reader over the channel.
            return runCatching {
                SevenZCompressReader.openChannel(
                    { RangedMediaByteChannel(ranged) }, null, guard
                )
            }.getOrElse { failure ->
                if (failure is PasswordRequiredException) throw failure
                throw CorruptArchiveException(
                    "This 7z archive could not be read online", failure
                )
            }
        }
    }
}

/** Plain-words stage shown while an online archive lists. */
internal fun remoteListingStage(format: ArchiveFormat): String = when (format) {
    ArchiveFormat.ZIP -> "Reading the archive index online"
    ArchiveFormat.SEVEN_ZIP, ArchiveFormat.RAR, ArchiveFormat.TAR ->
        "Reading the ${format.label} header online — only the listing is fetched"
    ArchiveFormat.TAR_GZ, ArchiveFormat.TAR_XZ,
    ArchiveFormat.TAR_BZ2, ArchiveFormat.TAR_ZST ->
        "Scanning this ${format.label} online to list it — a compressed " +
            "tar has no index, so this reads through it once; nothing is saved"
    ArchiveFormat.SPLIT -> "Checking this split archive"
}
