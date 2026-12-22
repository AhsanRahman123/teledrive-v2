package com.drdisagree.teledrive.desktop.archive

import java.io.Closeable
import java.io.File

/**
 * One open archive. The listing is parsed **once** at open (spec §9.1: the
 * tap/open path never re-parses); [extract] then pulls single entries out of
 * the already-open archive. Implementations are not thread-safe — one reader
 * serves one operation at a time.
 */
interface ArchiveReader : Closeable {
    val format: ArchiveFormat
    val entries: List<ArchiveEntryInfo>

    /** True when any entry is encrypted (the browser asks for a password). */
    val hasEncryptedEntries: Boolean get() = entries.any { it.encrypted }

    /**
     * Extract the single entry [entryPath] to [dest] (created/truncated).
     * [onProgress] receives (bytesWritten, entrySizeBytes) as data lands —
     * for a solid archive this is also where the honest block-prefix cost
     * shows up: progress simply takes as long as the format takes.
     *
     * @throws PasswordRequiredException the entry is encrypted and no password was supplied
     * @throws WrongPasswordException the supplied password does not open the entry
     * @throws CorruptArchiveException the entry's data is damaged
     */
    fun extract(
        entryPath: String,
        dest: File,
        guard: ArchiveGuard = ArchiveGuard(),
        onProgress: (written: Long, total: Long) -> Unit = { _, _ -> }
    )

    override fun close()
}

/**
 * Extract-once cache for the rescan formats (2.1.12): tar.gz and
 * friends and password 7z re-read from the start for every entry,
 * so opening the same entry twice — or thumbnailing it, then
 * opening it — paid the whole scan/fetch twice. The first extract
 * lands in a bounded temp cache; later extracts of the same entry
 * copy from there. Capped per entry and in total (LRU eviction
 * deletes the file); a failed extract caches nothing. The cache
 * dies with its reader ([close] deletes the folder), so a parked
 * reader keeps it and a closed one leaves nothing behind.
 */
internal class ArchiveExtractOnceCache(
    private val maxEntryBytes: Long = 128L * 1024 * 1024,
    private val maxTotalBytes: Long = 256L * 1024 * 1024
) : java.io.Closeable {

    private val lock = Any()
    private var dir: File? = null
    // Access-ordered: eldest is the eviction victim.
    private val cached = LinkedHashMap<String, File>(16, 0.75f, true)
    private var totalBytes: Long = 0L

    /**
     * Extract [entryPath] (listed size [expectedSizeBytes]) to
     * [dest] via [producer], which writes the entry to the file it
     * is handed. Returns false when the entry is too large to
     * cache and the caller should extract straight to [dest].
     */
    fun extract(
        entryPath: String,
        expectedSizeBytes: Long,
        dest: File,
        guard: ArchiveGuard,
        onProgress: (written: Long, total: Long) -> Unit,
        producer: (part: File) -> Unit
    ): Boolean {
        if (expectedSizeBytes < 0L || expectedSizeBytes > maxEntryBytes) {
            return false
        }
        val key = entryPath + "|" + expectedSizeBytes
        val hit = synchronized(lock) {
            cached[key]?.takeIf {
                it.isFile && it.length() == expectedSizeBytes
            }
        }
        if (hit != null) {
            copyToDestSafely(hit, dest, guard, onProgress)
            return true
        }
        val cacheFile = synchronized(lock) {
            val root = dir ?: java.nio.file.Files
                .createTempDirectory("archive-extract-once")
                .toFile().also { dir = it }
            File(root, cacheFileName(key))
        }
        // Produce into the cache through the .part discipline: a
        // partial/aborted scan never becomes a cache hit.
        extractToDestSafely(cacheFile, expectedSizeBytes, producer)
        synchronized(lock) {
            cached.remove(key)?.let { totalBytes -= it.length() }
            cached[key] = cacheFile
            totalBytes += cacheFile.length()
            while (totalBytes > maxTotalBytes && cached.size > 1) {
                val eldest = cached.entries.first()
                if (eldest.key == key) break
                cached.remove(eldest.key)
                totalBytes -= eldest.value.length()
                eldest.value.delete()
            }
        }
        // Producer progress already reported the true scan bytes;
        // the copy to dest must not report them again from zero.
        copyToDestSafely(cacheFile, dest, guard) { _, _ -> }
        onProgress(expectedSizeBytes, expectedSizeBytes)
        return true
    }

    private fun cacheFileName(key: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(key.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
            .take(32)
        val extension = key.substringBeforeLast('|')
            .substringAfterLast('/', "")
            .substringAfterLast('.', "")
            .lowercase()
            .filter { it.isLetterOrDigit() }
            .take(10)
        return if (extension.isEmpty()) {
            "entry-$digest"
        } else {
            "entry-$digest.$extension"
        }
    }

    override fun close() {
        synchronized(lock) {
            cached.clear()
            totalBytes = 0L
            dir?.deleteRecursively()
            dir = null
        }
    }
}

/**
 * Opens archives with the P7-proven routing (see [ArchiveTypes]). Every
 * failure is one of the typed exceptions in that file — a broken or hostile
 * archive fails this one operation with a named reason, never a hang, never
 * a crash (spec §9.2).
 */
object ArchiveEngine {

    /**
     * Whether the SevenZipJBinding natives loaded on this machine. Probed
     * once; where they cannot load (e.g. an architecture the 2016 binding
     * never shipped), ZIP/7z/TAR fall back to the pure-Java engines and only
     * RAR and split volumes report themselves unsupported.
     */
    val bindingAvailable: Boolean by lazy {
        runCatching {
            net.sf.sevenzipjbinding.SevenZip.initSevenZipFromPlatformJAR()
            true
        }.getOrDefault(false)
    }

    fun open(
        file: File,
        password: String? = null,
        guard: ArchiveGuard = ArchiveGuard.withDefaultDeadline()
    ): ArchiveReader {
        if (!file.isFile) throw CorruptArchiveException("The archive file is missing")
        val format = ArchiveFormats.detect(file) ?: ArchiveFormats.sniff(file)
        return try {
            openAs(format, file, password, guard)
        } catch (failure: CorruptArchiveException) {
            // Mislabelled container (a zip wearing .cbr, a rar wearing
            // .cbz — field-test B11's comic): retry once by content.
            // Password failures are not corruption and never retry.
            val sniffed = ArchiveFormats.sniff(file)
            if (sniffed == null || sniffed == format) throw failure
            openAs(sniffed, file, password, guard)
        } catch (failure: UnsupportedArchiveException) {
            val sniffed = ArchiveFormats.sniff(file)
            if (sniffed == null || sniffed == format) throw failure
            openAs(sniffed, file, password, guard)
        }
    }

    private fun openAs(
        format: ArchiveFormat?,
        file: File,
        password: String?,
        guard: ArchiveGuard
    ): ArchiveReader {
        return when (format) {
            null -> throw UnsupportedArchiveException("Not an archive this app can open")
            ArchiveFormat.ZIP -> openZip(file, password, guard)
            ArchiveFormat.SEVEN_ZIP -> openSevenZip(file, password, guard)
            ArchiveFormat.RAR, ArchiveFormat.TAR -> openViaBinding(format, file, password, guard)
            ArchiveFormat.TAR_GZ, ArchiveFormat.TAR_XZ,
            ArchiveFormat.TAR_BZ2, ArchiveFormat.TAR_ZST ->
                TarArchiveReader.openCompressed(file, format, guard)
            ArchiveFormat.SPLIT -> openSplit(file, password, guard)
        }
    }

    private fun openZip(file: File, password: String?, guard: ArchiveGuard): ArchiveReader {
        // zip4j reads the (unencrypted) central directory without a password;
        // encrypted entries are flagged in the listing and the password is
        // only exercised at extract time, where a wrong one fails cleanly.
        // Split ZIPs never reach here — detect() routes them to SPLIT.
        return Zip4jArchiveReader.open(file, password, guard)
    }

    private fun openSevenZip(file: File, password: String?, guard: ArchiveGuard): ArchiveReader {
        if (password != null) {
            // The binding cannot read modern encrypted 7z at all (P7:
            // UNSUPPORTEDMETHOD) — a supplied password goes straight to the
            // Commons Compress path the probe proved.
            return SevenZCompressReader.open(file, password, guard)
        }
        if (bindingAvailable) {
            val reader = runCatching {
                SevenZipBindingReader.open(file, ArchiveFormat.SEVEN_ZIP, null, guard)
            }.getOrNull()
            if (reader != null && reader.entries.none { it.encrypted } &&
                reader.entries.all { it.path.isNotBlank() }
            ) {
                return reader
            }
            // Encrypted entries (or a header the binding chokes on): the
            // listing may still be usable for names, but extraction belongs
            // to Commons Compress. If the header itself is encrypted the
            // binding open already failed above.
            reader?.close()
            if (reader != null) {
                throw PasswordRequiredException()
            }
        }
        // No binding, or its open failed: try the pure-Java reader. A
        // header-encrypted archive fails here without a password — that is
        // the password-required signal, not corruption.
        return runCatching { SevenZCompressReader.open(file, null, guard) }
            .getOrElse { failure ->
                if (failure is PasswordRequiredException) throw failure
                if (SevenZCompressReader.looksEncrypted(file)) throw PasswordRequiredException()
                throw CorruptArchiveException("This 7z archive could not be read", failure)
            }
    }

    private fun openViaBinding(
        format: ArchiveFormat,
        file: File,
        password: String?,
        guard: ArchiveGuard
    ): ArchiveReader {
        if (!bindingAvailable) {
            if (format == ArchiveFormat.TAR) return TarArchiveReader.openPlain(file, guard)
            throw UnsupportedArchiveException(
                "RAR archives need the archive engine natives, which are not available on this computer"
            )
        }
        return SevenZipBindingReader.open(file, format, password, guard)
    }

    private fun openSplit(file: File, password: String?, guard: ArchiveGuard): ArchiveReader {
        if (!bindingAvailable) {
            throw UnsupportedArchiveException(
                "Split archives need the archive engine natives, which are not available on this computer"
            )
        }
        val volumes = ArchiveFormats.splitVolumes(file)
        if (volumes.size < 2) {
            // A lone .001 with no siblings is just a renamed archive.
            val inner = ArchiveFormats.innerFormatOfSplit(file)
            return when (inner) {
                ArchiveFormat.ZIP -> Zip4jArchiveReader.open(file, password, guard)
                ArchiveFormat.SEVEN_ZIP -> openSevenZip(file, password, guard)
                else -> SevenZipBindingReader.open(
                    MultiVolumeStream(volumes), inner, password, guard, ArchiveFormat.SPLIT
                )
            }
        }
        return SevenZipBindingReader.open(
            MultiVolumeStream(volumes),
            ArchiveFormats.innerFormatOfSplit(file),
            password,
            guard,
            ArchiveFormat.SPLIT
        )
    }
}
