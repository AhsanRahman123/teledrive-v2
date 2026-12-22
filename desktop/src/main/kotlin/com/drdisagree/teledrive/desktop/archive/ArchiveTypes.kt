package com.drdisagree.teledrive.desktop.archive

import java.io.File
import java.io.IOException
import java.io.OutputStream

/**
 * Phase 8 archive layer (spec Part 9). The engine routing is the one probe
 * P7 proved on Pranto's PC — see hidden_files/probes/P7-results-2026-12-09.md:
 *
 * - unencrypted formats: SevenZipJBinding 16.02-2.01
 * - encrypted 7z: Apache Commons Compress `SevenZFile` + password
 * - encrypted ZIP: zip4j
 * - split volumes: the binding fed by a hand-written multi-volume stream
 * - tar.gz / tar.xz (and .bz2/.zst): two-stage open via Commons Compress
 *
 * The layer is desktop-only: Android's archive behaviour is protected ground
 * and keeps its own ZIP listing path in the shared resolver.
 */

enum class ArchiveFormat(val label: String) {
    ZIP("ZIP"),
    SEVEN_ZIP("7z"),
    RAR("RAR"),
    TAR("TAR"),
    TAR_GZ("TAR.GZ"),
    TAR_XZ("TAR.XZ"),
    TAR_BZ2("TAR.BZ2"),
    TAR_ZST("TAR.ZST"),
    SPLIT("Split archive")
}

/**
 * One entry of an archive listing. [path] is normalised by
 * [normalizeArchiveEntryPath]: '/' separators, no leading '/' or
 * './', no trailing slash, no empty or '.' segments.
 * [compressedBytes] is -1 when the reader does not know a true
 * per-entry packed size (tar, Commons Compress 7z, solid blocks):
 * unknown is shown as unknown, never fabricated from the unpacked
 * size.
 */
data class ArchiveEntryInfo(
    val path: String,
    val sizeBytes: Long,
    val compressedBytes: Long,
    val isDirectory: Boolean,
    val modifiedAtMillis: Long?,
    val encrypted: Boolean
)

/**
 * Normalise a raw entry name from any engine to the one listing
 * shape every surface keys on. Backslashes become '/', leading
 * '/' and './' go, trailing slashes go, empty and '.' segments
 * collapse — so `.\a\b.txt`, `/a//b.txt` and `./a/b.txt` are the
 * same entry everywhere (rows, selection, cache, extract).
 * '..' segments are KEPT: a hostile path must stay recognisable
 * so the extract zip-slip guard can refuse it by name instead of
 * silently landing it somewhere the user did not choose.
 */
fun normalizeArchiveEntryPath(raw: String): String =
    raw.replace('\\', '/')
        .split('/')
        .filter { it.isNotEmpty() && it != "." }
        .joinToString("/")

/** True when a raw entry name denotes a folder by its trailing slash. */
fun archiveEntryNameIsDirectory(raw: String): Boolean =
    raw.endsWith("/") || raw.endsWith("\\")

/** The archive could not be read at all: corrupt, truncated, or not an archive. */
class CorruptArchiveException(message: String, cause: Throwable? = null) :
    IOException(message, cause)

/** The archive (or the requested entry) needs a password and none was given. */
class PasswordRequiredException(message: String = "This archive is password-protected") :
    IOException(message)

/** A password was given and the archive rejected it. Fails cleanly, never a hang. */
class WrongPasswordException(message: String = "Wrong password") :
    IOException(message)

/** The format/method is real but no engine here can read it. */
class UnsupportedArchiveException(message: String) : IOException(message)

/** The operation was cancelled or ran past its deadline; the job stops here. */
class ArchiveAbortedException(message: String = "Archive operation stopped") :
    IOException(message)

/**
 * Cooperative stop for long archive operations: a single overall deadline
 * (spec §9.1) plus a cancellation flag. Readers check it between entries;
 * extraction streams check it on every write, so a solid archive deep-read
 * also stops instead of running to the end of the block.
 */
class ArchiveGuard(
    private val deadlineMillis: Long = Long.MAX_VALUE,
    @Volatile var cancelled: Boolean = false
) {
    @Volatile
    private var startedAt = System.currentTimeMillis()

    /**
     * Restart the deadline clock. The reader gate calls this when
     * work is granted the reader, so the deadline bounds the work
     * itself, not the time it spent queued behind other entries.
     */
    fun restart() {
        startedAt = System.currentTimeMillis()
    }

    fun check() {
        if (cancelled) throw ArchiveAbortedException("Archive operation cancelled")
        if (System.currentTimeMillis() - startedAt > deadlineMillis) {
            throw ArchiveAbortedException("Archive operation took too long and was stopped")
        }
    }

    /** An output stream that refuses to write once the guard trips. */
    fun wrap(output: OutputStream): OutputStream = object : OutputStream() {
        override fun write(b: Int) {
            check()
            output.write(b)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            check()
            output.write(b, off, len)
        }

        override fun flush() = output.flush()
        override fun close() = output.close()
    }

    companion object {
        /** The one deadline governing an open/list/extract chain (spec §9.1). */
        const val DEFAULT_DEADLINE_MS: Long = 120_000

        fun withDefaultDeadline(): ArchiveGuard = ArchiveGuard(DEFAULT_DEADLINE_MS)
    }
}

object ArchiveFormats {

    private val volumeSuffix = Regex("""\.\d{3}$""")

    /**
     * Detect the format of [file] from its name. A `.001` first volume is
     * [ArchiveFormat.SPLIT]; its inner format comes from the base name
     * (`name.zip.001` -> ZIP, bare `name.001` -> ZIP by the split convention
     * the P7 corpus used).
     */
    fun detect(file: File): ArchiveFormat? = detectName(file.name)

    fun detectName(name: String): ArchiveFormat? {
        val lower = name.lowercase()
        if (volumeSuffix.containsMatchIn(lower)) {
            return ArchiveFormat.SPLIT
        }
        return when {
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> ArchiveFormat.TAR_GZ
            lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> ArchiveFormat.TAR_XZ
            lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") ||
                lower.endsWith(".tbz") -> ArchiveFormat.TAR_BZ2
            lower.endsWith(".tar.zst") -> ArchiveFormat.TAR_ZST
            lower.endsWith(".zip") || lower.endsWith(".cbz") -> ArchiveFormat.ZIP
            lower.endsWith(".7z") || lower.endsWith(".cb7") -> ArchiveFormat.SEVEN_ZIP
            lower.endsWith(".rar") || lower.endsWith(".cbr") -> ArchiveFormat.RAR
            lower.endsWith(".tar") || lower.endsWith(".cbt") -> ArchiveFormat.TAR
            else -> null
        }
    }

    /** The format inside a split set: `name.zip.001` -> ZIP, `name.7z.001` -> SEVEN_ZIP. */
    fun innerFormatOfSplit(file: File): ArchiveFormat {
        val base = file.name.replace(volumeSuffix, "")
        return detectName(base) ?: ArchiveFormat.ZIP
    }

    /** True when [firstVolume]'s sibling volumes (.002, .003, ...) should be gathered. */
    fun splitVolumes(firstVolume: File): List<File> {
        val name = firstVolume.name
        val stem = name.dropLast(3)
        val parent = firstVolume.parentFile ?: return listOf(firstVolume)
        val volumes = mutableListOf<File>()
        var index = 1
        while (true) {
            val candidate = File(parent, stem + "%03d".format(index))
            if (!candidate.isFile) break
            volumes += candidate
            index++
        }
        return volumes.ifEmpty { listOf(firstVolume) }
    }

    /** File extensions (no dot, lowercase) that open the archive browser. */
    val EXTENSIONS: Set<String> = setOf(
        "zip", "7z", "rar", "tar", "tgz", "txz", "tbz", "tbz2",
        "cbz", "cbr", "cb7", "cbt"
    )

    /**
     * Magic-byte fallback for files whose name carries no archive
     * extension (Telegram files arrive mislabelled often enough). Returns
     * null when the head matches nothing known.
     */
    fun sniff(file: File): ArchiveFormat? = runCatching {
        val head = ByteArray(512)
        val read = file.inputStream().use { it.read(head) }
        if (read < 6) null else sniffBytes(head.copyOf(read))
    }.getOrNull()

    /** [sniff] over an already-read head (remote ranged reads). */
    fun sniffBytes(head: ByteArray): ArchiveFormat? {
        if (head.size < 6) return null
        fun at(offset: Int, vararg bytes: Int): Boolean =
            head.size >= offset + bytes.size &&
                bytes.indices.all { head[offset + it] == bytes[it].toByte() }
        return when {
            at(0, 0x50, 0x4B, 0x03, 0x04) || at(0, 0x50, 0x4B, 0x05, 0x06) ||
                at(0, 0x50, 0x4B, 0x07, 0x08) -> ArchiveFormat.ZIP
            at(0, 0x37, 0x7A, 0xBC, 0xAF, 0x27, 0x1C) -> ArchiveFormat.SEVEN_ZIP
            at(0, 0x52, 0x61, 0x72, 0x21, 0x1A, 0x07) -> ArchiveFormat.RAR
            at(0, 0x1F, 0x8B) -> ArchiveFormat.TAR_GZ
            at(0, 0xFD, 0x37, 0x7A, 0x58, 0x5A, 0x00) -> ArchiveFormat.TAR_XZ
            at(0, 0x42, 0x5A, 0x68) -> ArchiveFormat.TAR_BZ2
            at(0, 0x28, 0xB5, 0x2F, 0xFD) -> ArchiveFormat.TAR_ZST
            head.size >= 262 &&
                String(head, 257, 5, Charsets.US_ASCII) == "ustar" -> ArchiveFormat.TAR
            else -> null
        }
    }
}

/**
 * Extract safety (2.1.12): [write] fills a `.part` sibling of
 * [dest]; only a complete, size-verified part replaces [dest].
 * Any failure — abort, corruption, wrong size — deletes the part
 * and leaves a pre-existing [dest] exactly as it was. Readers
 * used to truncate/delete the destination itself, so a failed
 * re-extract destroyed the copy the user already had.
 *
 * [expectedSizeBytes] < 0 means the listing does not know the
 * size; then completeness is the writer's own word plus a
 * non-missing part.
 */
internal fun extractToDestSafely(
    dest: File,
    expectedSizeBytes: Long,
    write: (part: File) -> Unit
): File {
    val parent = dest.parentFile
    parent?.mkdirs()
    val part = File(parent, dest.name + ".part")
    part.delete()
    try {
        write(part)
        // Some engines never open the output stream for a
        // zero-byte entry; that is a complete empty file, not a
        // failure.
        if (!part.isFile && expectedSizeBytes == 0L) {
            part.parentFile?.mkdirs()
            part.createNewFile()
        }
        check(part.isFile) { "Entry did not unpack (no data written)" }
        check(expectedSizeBytes < 0L || part.length() == expectedSizeBytes) {
            "Entry did not unpack completely " +
                "(${part.length()} of $expectedSizeBytes bytes)"
        }
        moveReplacing(part, dest)
    } catch (failure: Exception) {
        part.delete()
        throw failure
    }
    return dest
}

/** Replace [dest] with [part], atomically where the FS allows. */
internal fun moveReplacing(part: File, dest: File) {
    try {
        java.nio.file.Files.move(
            part.toPath(), dest.toPath(),
            java.nio.file.StandardCopyOption.ATOMIC_MOVE,
            java.nio.file.StandardCopyOption.REPLACE_EXISTING
        )
    } catch (notAtomic: java.nio.file.AtomicMoveNotSupportedException) {
        java.nio.file.Files.move(
            part.toPath(), dest.toPath(),
            java.nio.file.StandardCopyOption.REPLACE_EXISTING
        )
    }
}

/**
 * Copy [source] to [dest] through the same .part discipline,
 * checking [guard] per chunk and reporting true bytes. Used by
 * the extract-once cache and entry-file sharing, where the bytes
 * already landed once and must not be re-fetched.
 */
internal fun copyToDestSafely(
    source: File,
    dest: File,
    guard: ArchiveGuard = ArchiveGuard(),
    onProgress: (written: Long, total: Long) -> Unit = { _, _ -> }
): File = extractToDestSafely(dest, source.length()) { part ->
    val total = source.length()
    source.inputStream().buffered().use { input ->
        part.outputStream().buffered().use { raw ->
            val output = guard.wrap(raw)
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var written = 0L
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                output.write(buffer, 0, count)
                written += count
                onProgress(written, total)
            }
        }
    }
    onProgress(total, total)
}

/**
 * Progress throttle: chunk callbacks from readers arrive per
 * 8-256 KiB; publishing every one churns the job StateFlow /
 * Compose progress line. Report at most every [minIntervalMs]
 * or [minBytes] of movement, always report the final count.
 * Pure decision, clock injected for tests.
 */
internal class ArchiveProgressThrottle(
    private val minIntervalMs: Long = 100L,
    private val minBytes: Long = 64L * 1024L
) {
    private var lastAtMs: Long = Long.MIN_VALUE / 2
    private var lastBytes: Long = Long.MIN_VALUE / 2

    fun shouldReport(written: Long, total: Long, nowMs: Long): Boolean {
        if (total >= 0L && written >= total) {
            lastAtMs = nowMs
            lastBytes = written
            return true
        }
        if (nowMs - lastAtMs < minIntervalMs &&
            written - lastBytes < minBytes
        ) {
            return false
        }
        lastAtMs = nowMs
        lastBytes = written
        return true
    }
}
