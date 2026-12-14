package com.drdisagree.teledrive.domain.model

import com.drdisagree.teledrive.core.files.FileKind
import com.drdisagree.teledrive.core.files.fileKindCounts
import com.drdisagree.teledrive.data.local.preferences.SettingsBackup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2.1.6 slice 4: pure parity logic (items 4/5/6/8/12/13/15/17/20/21/22/23). */
class Slice4ParityCoreTest {

    private fun file(
        id: String, name: String, category: FileCategory, mime: String = "",
        addedAt: Long = 0, lastOpenedAt: Long = 0, trashedAt: Long? = null
    ) = DriveFile(
        id = id, folderId = null, name = name, sizeBytes = 10, mimeType = mime,
        category = category, localPath = null, contentHash = null, chatId = 1,
        messageId = 1, remoteFileId = null, remoteUniqueId = null,
        backupState = BackupState.BACKED_UP, isHidden = false, isArchived = false,
        isFavorite = false, isEncrypted = false, width = null, height = null,
        durationMs = null, trashedAt = trashedAt, createdAt = 0, modifiedAt = 0,
        addedAt = addedAt, lastOpenedAt = lastOpenedAt
    )

    @Test fun kindVocabularySplitsPdfApkProgram() {
        assertEquals(FileKind.PDF, FileKind.of("a.pdf", "", FileCategory.DOCUMENT))
        assertEquals(FileKind.DOCUMENT, FileKind.of("a.docx", "", FileCategory.DOCUMENT))
        assertEquals(FileKind.APK, FileKind.of("a.apk", "", FileCategory.OTHER))
        assertEquals(FileKind.XAPK, FileKind.of("a.xapk", "", FileCategory.OTHER))
        assertEquals(FileKind.PROGRAM, FileKind.of("a.exe", "", FileCategory.OTHER))
        assertEquals(FileKind.OTHER, FileKind.of("a.xyz", "", FileCategory.OTHER))
        assertEquals("XYZ file", FileKind.placeholderTitle("a.xyz", "", FileCategory.OTHER))
        assertEquals("Unknown file", FileKind.placeholderTitle("noext", "", FileCategory.OTHER))
        assertEquals("ZIP archive", FileKind.placeholderTitle("a.zip", "", FileCategory.ARCHIVE))
        val counts = fileKindCounts(
            listOf(
                file("1", "a.mp4", FileCategory.VIDEO), file("2", "b.mp4", FileCategory.VIDEO),
                file("3", "c.pdf", FileCategory.DOCUMENT)
            )
        )
        assertEquals(listOf(FileKind.VIDEO to 2, FileKind.PDF to 1), counts)
    }

    @Test fun contrastGuardNeverBlackOnBlack() {
        assertTrue(argbContrastRatio(ARGB_BLACK, ARGB_WHITE) > 20.0)
        assertEquals(ARGB_WHITE, ensureReadableArgb(ARGB_BLACK, ARGB_BLACK))
        assertEquals(ARGB_BLACK, ensureReadableArgb(ARGB_WHITE, ARGB_WHITE))
        // Frosted pill surface (white 72%) over both scenes: dark text reads.
        val pill = 0xB8FFFFFFL
        assertTrue(glyphReadsOnAnyScene(0xFF1A1A1AL, pill))
        // Strong backing keeps white glyphs readable on a white scene.
        assertTrue(glyphReadsOnAnyScene(ARGB_WHITE, 0xE6000000L))
    }

    @Test fun playerCodecsRoundTripAndToggle() {
        val colors = PlayerCustomColorsCodec.withValue("", "button.SPEED", 0xFF112233L)
        assertEquals(0xFF112233L, PlayerCustomColorsCodec.parse(colors)["button.SPEED"])
        assertEquals("", PlayerCustomColorsCodec.withValue(colors, "button.SPEED", null))
        val row = PlayerTopRowCodec.toggle(PlayerTopRowCodec.DEFAULT, PlayerTopRowButton.SPEED)
        assertFalse(PlayerTopRowButton.SPEED in row)
        assertTrue(PlayerTopRowButton.SPEED in PlayerTopRowCodec.toggle(row, PlayerTopRowButton.SPEED))
    }

    @Test fun iconColorsCodecTwoWay() {
        var stored = FileIconColorsCodec.withValue("", FileIconKind.VIDEO, 0xFF00FF00L)
        stored = FileIconColorsCodec.withValue(stored, FileIconKind.FOLDER, 0xFFFF0000L)
        assertEquals(0xFF00FF00L, FileIconColorsCodec.parse(stored)[FileIconKind.VIDEO])
        stored = FileIconColorsCodec.withValue(stored, FileIconKind.VIDEO, null)
        assertFalse(FileIconKind.VIDEO in FileIconColorsCodec.parse(stored))
        assertEquals(FileIconKind.APK, FileIconKind.of(file("1", "a.xapk", FileCategory.OTHER)))
    }

    @Test fun queueScopeAlbumAndKind() {
        val files = listOf(
            file("1", "a.mp4", FileCategory.VIDEO), file("2", "b.pdf", FileCategory.DOCUMENT),
            file("3", "c.jpg", FileCategory.IMAGE), file("4", "d.zip", FileCategory.ARCHIVE)
        )
        assertEquals(listOf("1", "3"), QueueScope.ALBUM.filter(files).map { it.id })
        assertEquals(listOf("1"), QueueScope.ofKind(FileKind.VIDEO).filter(files).map { it.id })
        assertEquals(4, QueueScope().filter(files).size)
    }

    @Test fun recentMergesOpenedAndAdded() {
        val files = listOf(
            file("old-added", "a", FileCategory.OTHER, addedAt = 100),
            file("opened", "b", FileCategory.OTHER, addedAt = 10, lastOpenedAt = 500),
            file("new-added", "c", FileCategory.OTHER, addedAt = 300),
            file("trashed", "d", FileCategory.OTHER, addedAt = 999, trashedAt = 1)
        )
        assertEquals(
            listOf("opened", "new-added", "old-added"),
            mergeRecent(files, emptySet(), 10).map { it.id }
        )
        assertEquals(
            listOf("new-added", "old-added"),
            mergeRecent(files, setOf("opened"), 10).map { it.id }
        )
    }

    @Test fun speedVerifyAndMoreOrder() {
        assertTrue(SpeedVerify.tookEffect(1.5f, 1.5f))
        assertFalse(SpeedVerify.tookEffect(1.5f, 1.0f))
        assertFalse(SpeedVerify.tookEffect(1.5f, null))
        assertEquals(MoreControl.SPEED, MORE_CONTROL_ORDER.first())
        assertEquals(MoreControl.REPEAT_ONE, MORE_CONTROL_ORDER.last())
    }

    @Test fun searchMemoryAndDeletedPlace() {
        val memory = SearchMemory("dexter s01", 42)
        assertEquals(memory, SearchMemory.decode(memory.encode()))
        val parents = mapOf("gone" to "parent", "parent" to null)
        val (landed, fellBack) = deletedPlaceFallback("gone", { parents[it] }, { it == "parent" })
        assertEquals("parent", landed); assertTrue(fellBack)
        val (same, noFallback) = deletedPlaceFallback("parent", { parents[it] }, { true })
        assertEquals("parent", same); assertFalse(noFallback)
    }

    @Test fun folderMemoryKindFilterBackwardCompatible() {
        val legacy = "root\tGRID\t3\tNAME\tASCENDING\t0\t0"
        val decoded = FolderViewMemory.decode(legacy)["root"]!!
        assertEquals("", decoded.kindFilter); assertTrue(decoded.kindIncludeSubfolders)
        val updated = decoded.copy(kindFilter = "VIDEO", kindIncludeSubfolders = false)
        val roundTrip = FolderViewMemory.decode(
            FolderViewMemory.encode(mapOf("root" to updated))
        )["root"]!!
        assertEquals(updated, roundTrip)
    }

    @Test fun settingsBackupExcludesSecretsAndRoundTrips() {
        val json = SettingsBackup.encode(
            preferences = mapOf(
                "theme" to SettingsBackup.Value.StringValue("DARK"),
                "api_id_enc" to SettingsBackup.Value.StringValue("secret"),
                "app_lock_pin_hash" to SettingsBackup.Value.StringValue("hash"),
                "grid_size" to SettingsBackup.Value.IntValue(4)
            ),
            extraStores = emptyMap(), exportedAtEpochMs = 7, appVersion = "test"
        )
        assertFalse(json.contains("secret")); assertFalse(json.contains("hash"))
        val ok = SettingsBackup.decode(json) as SettingsBackup.DecodeResult.Ok
        assertEquals(2, ok.contents.preferences.size)
        assertEquals(SettingsBackup.Value.IntValue(4), ok.contents.preferences["grid_size"])
        assertTrue(SettingsBackup.decode("{}") is SettingsBackup.DecodeResult.Failed)
        val newer = json.replace("\"formatVersion\": 1", "\"formatVersion\": 99")
        val failed = SettingsBackup.decode(newer) as SettingsBackup.DecodeResult.Failed
        assertTrue(failed.error is SettingsBackup.DecodeError.UnsupportedVersion)
    }

    @Test fun storageByKindAggregatesTrashSplit() {
        val channel = DriveChannel(
            chatId = 5, title = "Drive", fileCount = 0, remoteFileCount = 0,
            storedBytes = 0, backupFolders = emptySet(), photoPath = null,
            isActive = true, isIndexed = true, lastOpenedAt = 0
        )
        val usage = aggregateStorageByKind(
            listOf(
                ChannelKindUsage(5, FileCategory.VIDEO, 2, 100, 1, 50),
                ChannelKindUsage(null, FileCategory.IMAGE, 1, 10, 0, 0)
            ),
            listOf(channel)
        )
        assertEquals(5L, usage.first().chatId)
        assertEquals(100L, usage.first().totalBytes)
        assertEquals(50L, usage.first().trashedBytes)
        assertTrue(usage.last().isLocalOnly)
        assertEquals(FileCategory.entries.size, usage.first().kinds.size)
    }

    @Test fun albumSortOrders() {
        val albums = listOf(
            MediaAlbum("1", "Beta", 5, null, latestAt = 10),
            MediaAlbum("2", "alpha", 2, null, latestAt = 30)
        )
        assertEquals(
            listOf("alpha", "Beta"),
            sortAlbums(albums, AlbumSortField.NAME, SortDirection.ASCENDING).map { it.name }
        )
        assertEquals(
            listOf("Beta", "alpha"),
            sortAlbums(albums, AlbumSortField.ITEM_COUNT, SortDirection.DESCENDING).map { it.name }
        )
    }
}

class PlayerChromeTintTest {
    @Test
    fun whiteIconsReadOnStrongBlackBacking() {
        assertEquals(
            0xFFFFFFFFL,
            playerChromeTintArgb(0xFFFFFFFFL, 0xFF000000L, 0.8f)
        )
    }

    @Test
    fun blackIconsOnTransparentBackingFlipToReadable() {
        val tint = playerChromeTintArgb(0xFF000000L, 0xFF000000L, 0f)
        // Black on a black scene cannot read; guard must change it.
        assertTrue(tint != 0xFF000000L)
    }
}
