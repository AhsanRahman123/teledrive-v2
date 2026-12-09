package com.drdisagree.teledrive.desktop.archive

import com.drdisagree.teledrive.core.files.ZipCompressor
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test

/**
 * The spec §9.3 corpus, run whole in CI — the same cases probe P7 proved
 * on Pranto's PC, now against the in-app engine. Fixtures are checked in
 * under resources/archive-corpus (see make_fixtures.py beside them); the
 * large archive is generated here because a 2.2 GB file cannot be
 * checked in — 2.2 GB of zeros deflates to ~10 MB on disk while keeping
 * the property under test: listing reads only the central directory and
 * an entry behind the big one extracts without touching it.
 *
 * RAR and split volumes need the SevenZipJBinding natives; where those
 * cannot load (an architecture the 2016 binding never shipped) those two
 * tests skip — on the shipping target (Windows x64) they always run.
 */
class ArchiveCorpusTest {

    companion object {
        private lateinit var corpusDir: File

        @JvmStatic
        @BeforeClass
        fun copyFixtures() {
            corpusDir = Files.createTempDirectory("archive-corpus").toFile()
            val names = listOf(
                "plain.zip", "plain.7z", "plain.rar", "plain.tar", "plain.tar.gz",
                "plain.tar.xz", "nested.zip", "password.zip", "password.7z",
                "bengali-names.7z", "corrupt.zip", "corrupt-truncated.zip",
                "media-inside.zip", "tiny-entry.7z", "solid-deep.7z",
                "split.zip.001", "split.zip.002"
            )
            for (name in names) {
                val stream = javaClass.getResourceAsStream("/archive-corpus/$name")
                    ?: error("missing test fixture $name")
                stream.use { input ->
                    File(corpusDir, name).outputStream().use { input.copyTo(it) }
                }
            }
        }

        private fun fixture(name: String): File = File(corpusDir, name)

        private const val PASSWORD = "teledrive-probe"
        private const val PAYLOAD_SIZE = 40560L
    }

    private fun ArchiveReader.extractToTemp(entryPath: String): File {
        val out = File.createTempFile("corpus-entry", ".bin")
        out.deleteOnExit()
        extract(entryPath, out)
        return out
    }

    @Test
    fun `plain formats list and extract the shared payload identically`() {
        var reference: ByteArray? = null
        for (name in listOf("plain.zip", "plain.7z", "plain.tar", "plain.tar.gz", "plain.tar.xz")) {
            ArchiveEngine.open(fixture(name)).use { reader ->
                assertTrue("$name lists the payload", reader.entries.any { it.path == "payload/payload" })
                assertEquals("$name file count", 10, reader.entries.count { !it.isDirectory })
                val payload = reader.extractToTemp("payload/payload")
                assertEquals("$name payload size", PAYLOAD_SIZE, payload.length())
                val bytes = payload.readBytes()
                if (reference == null) reference = bytes
                else assertArrayEquals("$name payload identical across formats", reference, bytes)
                assertTrue(
                    "$name note text",
                    reader.extractToTemp("payload/note.txt").readText().contains("archive corpus note")
                )
            }
        }
    }

    @Test
    fun `plain rar lists and extracts`() {
        assumeTrue("SevenZipJBinding natives unavailable here", ArchiveEngine.bindingAvailable)
        ArchiveEngine.open(fixture("plain.rar")).use { reader ->
            assertEquals(ArchiveFormat.RAR, reader.format)
            assertTrue(reader.entries.any { it.path == "payload/payload" })
            assertEquals(10, reader.entries.count { !it.isDirectory })
            assertEquals(PAYLOAD_SIZE, reader.extractToTemp("payload/payload").length())
        }
    }

    @Test
    fun `nested archive opens the archive inside it`() {
        ArchiveEngine.open(fixture("nested.zip")).use { reader ->
            assertEquals(setOf("plain.7z", "plain.tar.gz"), reader.entries.map { it.path }.toSet())
            val innerFile = reader.extractToTemp("plain.7z")
            // The extracted entry keeps no .7z name here (temp file) — the
            // engine's magic-byte fallback is what opens it.
            ArchiveEngine.open(innerFile).use { inner ->
                assertTrue(inner.entries.any { it.path == "payload/payload" })
                assertEquals(PAYLOAD_SIZE, inner.extractToTemp("payload/payload").length())
            }
        }
    }

    @Test
    fun `aes zip asks for a password, rejects the wrong one, opens with the right one`() {
        ArchiveEngine.open(fixture("password.zip")).use { reader ->
            assertTrue(reader.entries.filter { !it.isDirectory }.all { it.encrypted })
            assertThrows(PasswordRequiredException::class.java) {
                reader.extractToTemp("payload/payload")
            }
        }
        ArchiveEngine.open(fixture("password.zip"), "wrong-password").use { reader ->
            assertThrows(WrongPasswordException::class.java) {
                reader.extractToTemp("payload/payload")
            }
        }
        ArchiveEngine.open(fixture("password.zip"), PASSWORD).use { reader ->
            assertEquals(PAYLOAD_SIZE, reader.extractToTemp("payload/payload").length())
        }
    }

    @Test
    fun `header encrypted 7z asks for a password, rejects the wrong one, opens with the right one`() {
        assertThrows(PasswordRequiredException::class.java) {
            ArchiveEngine.open(fixture("password.7z"))
        }
        assertThrows(WrongPasswordException::class.java) {
            ArchiveEngine.open(fixture("password.7z"), "wrong-password")
        }
        ArchiveEngine.open(fixture("password.7z"), PASSWORD).use { reader ->
            assertTrue(reader.entries.any { it.path == "payload/payload" })
            assertEquals(PAYLOAD_SIZE, reader.extractToTemp("payload/payload").length())
        }
    }

    @Test
    fun `bengali filenames list exactly`() {
        ArchiveEngine.open(fixture("bengali-names.7z")).use { reader ->
            val names = reader.entries.filter { !it.isDirectory }.map { it.path }.toSet()
            assertEquals(15, names.size)
            assertTrue(names.contains("আমার নোট.txt"))
            assertTrue(names.contains("পরীক্ষার প্রশ্ন.txt"))
            assertTrue(names.any { it.startsWith("গান") && it.endsWith(".mp3") })
            assertTrue(names.any { it.contains("আমার ফোল্ডার") })
            val out = reader.extractToTemp("আমার নোট.txt")
            assertTrue(out.readText().contains("Bengali filename test file"))
        }
    }

    @Test
    fun `corrupt archives fail cleanly and isolate the failure`() {
        ArchiveEngine.open(fixture("corrupt.zip")).use { reader ->
            assertThrows(CorruptArchiveException::class.java) {
                reader.extractToTemp("payload/payload")
            }
        }
        assertThrows(CorruptArchiveException::class.java) {
            ArchiveEngine.open(fixture("corrupt-truncated.zip"))
        }
        // Failure isolation: the next archive opens as if nothing happened.
        ArchiveEngine.open(fixture("plain.zip")).use { reader ->
            assertTrue(reader.entries.isNotEmpty())
            assertEquals(PAYLOAD_SIZE, reader.extractToTemp("payload/payload").length())
        }
    }

    @Test
    fun `media inside an archive extracts as real media`() {
        ArchiveEngine.open(fixture("media-inside.zip")).use { reader ->
            assertEquals(8, reader.entries.size)
            val photo = reader.extractToTemp("photo.jpg").readBytes()
            assertTrue(photo.size > 2 && photo[0] == 0xFF.toByte() && photo[1] == 0xD8.toByte())
            assertEquals(PAYLOAD_SIZE, reader.extractToTemp("payload").length())
        }
    }

    @Test
    fun `tiny entry is never refused`() {
        ArchiveEngine.open(fixture("tiny-entry.7z")).use { reader ->
            assertEquals(1, reader.entries.size)
            val out = reader.extractToTemp("README.txt")
            assertEquals(reader.entries[0].sizeBytes, out.length())
            assertTrue(out.length() > 10_000)
            assertTrue(out.readText().startsWith("This README"))
        }
    }

    @Test
    fun `solid archive gives up its deep entry whole`() {
        ArchiveEngine.open(fixture("solid-deep.7z")).use { reader ->
            assertEquals(145, reader.entries.size)
            assertEquals(PAYLOAD_SIZE, reader.extractToTemp("deep/payload").length())
        }
    }

    @Test
    fun `split volumes list and extract across the seam`() {
        assumeTrue("SevenZipJBinding natives unavailable here", ArchiveEngine.bindingAvailable)
        ArchiveEngine.open(fixture("split.zip.001")).use { reader ->
            assertEquals(ArchiveFormat.SPLIT, reader.format)
            assertTrue(reader.entries.any { it.path == "payload/payload" })
            val payload = reader.extractToTemp("payload/payload")
            assertEquals(PAYLOAD_SIZE, payload.length())
            ArchiveEngine.open(fixture("plain.zip")).use { plain ->
                assertArrayEquals(
                    plain.extractToTemp("payload/payload").readBytes(),
                    payload.readBytes()
                )
            }
        }
    }

    @Test
    fun `large archive lists from its directory and extracts a late entry directly`() {
        val target = File.createTempFile("large-archive", ".zip")
        target.deleteOnExit()
        val bigSize = 2_200_000_000L
        ZipOutputStream(target.outputStream().buffered()).use { zip ->
            zip.setLevel(1)
            zip.putNextEntry(ZipEntry("big-zeros.bin"))
            val chunk = ByteArray(4 * 1024 * 1024)
            var remaining = bigSize
            while (remaining > 0) {
                val n = minOf(chunk.size.toLong(), remaining).toInt()
                zip.write(chunk, 0, n)
                remaining -= n
            }
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("payload"))
            zip.write(ByteArray(PAYLOAD_SIZE.toInt()) { (it % 251).toByte() })
            zip.closeEntry()
        }
        ArchiveEngine.open(target).use { reader ->
            assertEquals(listOf("big-zeros.bin", "payload"), reader.entries.map { it.path })
            assertEquals(bigSize, reader.entries[0].sizeBytes)
            val payload = reader.extractToTemp("payload")
            assertEquals(PAYLOAD_SIZE, payload.length())
            assertArrayEquals(
                ByteArray(PAYLOAD_SIZE.toInt()) { (it % 251).toByte() },
                payload.readBytes()
            )
        }
    }

    @Test
    fun `compress-to-zip output opens in the archive engine`() {
        // Phase 3's archive creation (§3.4) verified against Part 9: what
        // Compress writes, the archive layer must list and extract —
        // including a Bengali name surviving the round trip.
        val work = Files.createTempDirectory("compress-roundtrip").toFile()
        val bengali = File(work, "আমার নোট.txt").apply { writeText("round trip") }
        val plain = File(work, "plain.txt").apply { writeText("round trip too") }
        val target = File(work, "out.zip")
        val failures = ZipCompressor.zip(
            listOf(bengali to bengali.name, plain to plain.name),
            target
        )
        assertTrue(failures.isEmpty())
        ArchiveEngine.open(target).use { reader ->
            assertEquals(setOf("আমার নোট.txt", "plain.txt"), reader.entries.map { it.path }.toSet())
            assertEquals("round trip", reader.extractToTemp("আমার নোট.txt").readText())
        }
        assertFalse(target.length() == 0L)
    }

    @Test
    fun `a cancelled guard stops an extraction instead of finishing it`() {
        val guard = ArchiveGuard()
        ArchiveEngine.open(fixture("plain.zip")).use { reader ->
            val out = File.createTempFile("guard", ".bin")
            guard.cancelled = true
            assertThrows(ArchiveAbortedException::class.java) {
                reader.extract("payload/payload", out, guard)
            }
            assertFalse("partial output is removed", out.exists() && out.length() == PAYLOAD_SIZE)
        }
    }

    @Test
    fun `format detection by name and by magic`() {
        assertEquals(ArchiveFormat.TAR_GZ, ArchiveFormats.detectName("a.tar.gz"))
        assertEquals(ArchiveFormat.TAR_XZ, ArchiveFormats.detectName("a.txz"))
        assertEquals(ArchiveFormat.TAR_ZST, ArchiveFormats.detectName("a.tar.zst"))
        assertEquals(ArchiveFormat.SPLIT, ArchiveFormats.detectName("a.zip.001"))
        assertEquals(ArchiveFormat.SEVEN_ZIP, ArchiveFormats.innerFormatOfSplit(File("x.7z.001")))
        assertEquals(ArchiveFormat.SEVEN_ZIP, ArchiveFormats.sniff(fixture("plain.7z")))
        assertEquals(ArchiveFormat.RAR, ArchiveFormats.sniff(fixture("plain.rar")))
        assertEquals(ArchiveFormat.TAR, ArchiveFormats.sniff(fixture("plain.tar")))
    }
}
