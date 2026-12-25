package com.drdisagree.teledrive.presentation

import com.drdisagree.teledrive.domain.model.BackupState
import com.drdisagree.teledrive.domain.model.DriveChannel
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.model.FileCategory
import com.drdisagree.teledrive.domain.model.SelectionTotals
import com.drdisagree.teledrive.domain.model.selectionTotalsOf
import com.drdisagree.teledrive.presentation.components.selectionHeaderParts
import com.drdisagree.teledrive.presentation.navigation.Route
import com.drdisagree.teledrive.presentation.settings.localCopiesInScope
import com.drdisagree.teledrive.presentation.settings.localCopyDriveLabel
import com.drdisagree.teledrive.presentation.settings.localCopyRemovable
import com.drdisagree.teledrive.presentation.tabs.ShellDetailKind
import com.drdisagree.teledrive.presentation.tabs.shellDetailOf
import com.drdisagree.teledrive.presentation.tabs.shellTabDisplayLabel
import com.drdisagree.teledrive.presentation.transfers.TransferStripSummary
import com.drdisagree.teledrive.presentation.transfers.freeWidgetSettleOffset
import com.drdisagree.teledrive.presentation.transfers.dragOffsetFromLocal
import com.drdisagree.teledrive.presentation.transfers.widgetIdleCompact
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice 9 (bubble + shell honesty): 1:1 drag maths, snap target,
 * idle form, true selection totals, Local Copies all-drives scope,
 * true tab labels for detail routes.
 */
class BubbleShellSlice9Test {

    private fun summary(active: Int = 0, paused: Int = 0, failed: Int = 0) =
        TransferStripSummary(
            activeCount = active,
            pausedCount = paused,
            runningCount = active,
            uploadingCount = 0,
            downloadingCount = 0,
            transferredBytes = 0,
            totalBytes = 0,
            failedCount = failed
        )

    @Test
    fun `bubble drag tracks the pointer one to one, no half speed lag`() {
        // Simulate the real feedback loop: the surface is translated
        // by the offset, so the pointer position the handler sees is
        // local = screen - translation. The old maths fed that local
        // position straight back and the bubble moved at half speed.
        val start = 400f
        val grabLocal = 44f
        var offset = start
        var screen = start + grabLocal
        repeat(10) {
            screen += 20f
            val local = screen - offset
            offset = dragOffsetFromLocal(
                start = start,
                grabLocal = grabLocal,
                currentLocal = local,
                currentTranslation = offset,
                min = 12f,
                max = 900f
            )
            assertEquals(screen - grabLocal, offset, 0.001f)
        }
        assertEquals(start + 200f, offset, 0.001f)
    }

    @Test
    fun `drag offset clamps at both edges and strip drag is one to one`() {
        // Past the right edge: clamped, never clipped off-window.
        assertEquals(
            900f,
            dragOffsetFromLocal(400f, 44f, 2000f, 400f, 12f, 900f),
            0.001f
        )
        assertEquals(
            12f,
            dragOffsetFromLocal(400f, 44f, -2000f, 400f, 12f, 900f),
            0.001f
        )
        // Strip: start 0, same feedback loop on X only.
        var drag = 0f
        var screen = 150f
        val grabLocal = 150f
        repeat(5) {
            screen -= 30f
            drag = dragOffsetFromLocal(
                start = 0f,
                grabLocal = grabLocal,
                currentLocal = screen - drag,
                currentTranslation = drag,
                min = -10000f,
                max = 10000f
            )
            assertEquals(screen - grabLocal, drag, 0.001f)
        }
    }

    @Test
    fun `release rests where dropped, no snap to a side`() {
        // Mid-window and near-edge drops stay put (2.1.18).
        assertEquals(
            456f to 300f,
            freeWidgetSettleOffset(
                456f, 300f, 88f, 88f, 1000f, 700f,
                margin = 12f, topMargin = 68f
            )
        )
        assertEquals(
            30f to 300f,
            freeWidgetSettleOffset(
                30f, 300f, 88f, 88f, 1000f, 700f,
                margin = 12f, topMargin = 68f
            )
        )
        // Degenerate window: margin/top wins, never negative.
        assertEquals(
            12f to 68f,
            freeWidgetSettleOffset(
                100f, 100f, 88f, 88f, 90f, 120f,
                margin = 12f, topMargin = 68f
            )
        )
    }

    @Test
    fun `idle widget takes the compact form, work takes full`() {
        assertTrue(widgetIdleCompact(summary()))
        // Failed-only is still idle: compact, with the count shown.
        assertTrue(widgetIdleCompact(summary(failed = 2)))
        assertFalse(widgetIdleCompact(summary(active = 1)))
        assertFalse(widgetIdleCompact(summary(paused = 1)))
    }

    @Test
    fun `selection totals count each file once, folders included`() {
        val loose = file("a", size = 100)
        val inside = file("b", size = 200)
        val insideAgain = file("b", size = 200)
        val totals = selectionTotalsOf(listOf(loose, inside, insideAgain))
        assertEquals(SelectionTotals(fileCount = 2, totalBytes = 300), totals)
        assertEquals(
            SelectionTotals(0, 0),
            selectionTotalsOf(emptyList())
        )
    }

    @Test
    fun `selection header parts say files folders and true bytes`() {
        // The recorded lie: 62 loose files + 3 folders read
        // "65 selected · 1.9 GB" while the folders held 113.7 GB.
        val parts = selectionHeaderParts(
            folderCount = 3,
            totals = SelectionTotals(fileCount = 12462, totalBytes = 115_600_000_000)
        )
        assertEquals(12462, parts.fileCount)
        assertEquals(3, parts.folderCount)
        assertEquals(115_600_000_000L, parts.totalBytes)
        assertTrue(parts.showBytes)
        // Empty folders: no invented size.
        val empty = selectionHeaderParts(2, SelectionTotals(0, 0))
        assertFalse(empty.showBytes)
        // Files only keeps the plain form.
        val filesOnly = selectionHeaderParts(0, SelectionTotals(5, 50))
        assertEquals(0, filesOnly.folderCount)
        assertTrue(filesOnly.showBytes)
    }

    private fun file(
        id: String,
        size: Long = 10,
        chatId: Long? = -1001,
        localPath: String? = "C:/copies/$id",
        messageId: Long? = 7,
        backupState: BackupState = BackupState.BACKED_UP,
        trashedAt: Long? = null,
        isAvailableOffline: Boolean = false
    ) = DriveFile(
        id = id,
        folderId = null,
        name = id,
        sizeBytes = size,
        mimeType = "video/mp4",
        category = FileCategory.VIDEO,
        localPath = localPath,
        contentHash = null,
        chatId = chatId,
        messageId = messageId,
        remoteFileId = null,
        remoteUniqueId = null,
        backupState = backupState,
        isHidden = false,
        isArchived = false,
        isFavorite = false,
        isAvailableOffline = isAvailableOffline,
        isEncrypted = false,
        width = null,
        height = null,
        durationMs = null,
        trashedAt = trashedAt,
        createdAt = 0,
        modifiedAt = 0,
        addedAt = 0
    )

    private fun channel(chatId: Long, title: String, active: Boolean = false) =
        DriveChannel(
            chatId = chatId,
            title = title,
            fileCount = 0,
            remoteFileCount = 0,
            storedBytes = 0,
            backupFolders = emptySet(),
            photoPath = null,
            isActive = active,
            isIndexed = true,
            lastOpenedAt = 0
        )

    @Test
    fun `local copies scope is every drive, labelled by drive`() {
        val driveA = file("a", chatId = -1001)
        val driveB = file("b", chatId = -1002)
        val localOnly = file("c", chatId = null, messageId = null)
        val trashed = file("d", trashedAt = 5)
        val noCopy = file("e", localPath = null)
        val scoped = localCopiesInScope(
            listOf(driveA, driveB, localOnly, trashed, noCopy)
        )
        assertEquals(listOf("a", "b"), scoped.map { it.id })

        val channels = listOf(
            channel(-1001, "TeleDrive Main", active = true),
            channel(-1002, "TeleDrive Backup")
        )
        assertEquals("Main", localCopyDriveLabel(driveA, channels))
        assertEquals("Backup", localCopyDriveLabel(driveB, channels))
        // A drive no longer in the list still gets an honest label.
        assertEquals(
            "Another drive",
            localCopyDriveLabel(file("x", chatId = -9999), channels)
        )
    }

    @Test
    fun `only confirmed backed up copies are removable here`() {
        assertTrue(localCopyRemovable(file("a")))
        assertFalse(
            localCopyRemovable(file("b", backupState = BackupState.UPLOADING))
        )
        assertFalse(
            localCopyRemovable(file("c", backupState = BackupState.FAILED))
        )
        assertFalse(localCopyRemovable(file("d", isAvailableOffline = true)))
        assertFalse(localCopyRemovable(file("e", messageId = null)))
    }

    @Test
    fun `detail routes name themselves on the origin tab`() {
        // The recorded lie: Appearance opened from Transfers kept a
        // pill reading only "Transfers".
        val appearance = shellDetailOf(Route.SettingsSection("APPEARANCE"))
        assertEquals(ShellDetailKind.SETTINGS_SECTION, appearance?.kind)
        assertEquals("APPEARANCE", appearance?.title)
        assertEquals(
            "Transfers › Appearance",
            shellTabDisplayLabel("Transfers", "Appearance")
        )
        assertEquals("Transfers", shellTabDisplayLabel("Transfers", null))
        assertEquals(
            ShellDetailKind.ALBUM,
            shellDetailOf(Route.GalleryAlbum("f1", "Holidays"))?.kind
        )
        assertEquals(
            "Holidays",
            shellDetailOf(Route.GalleryAlbum("f1", "Holidays"))?.title
        )
        assertEquals(
            ShellDetailKind.PREVIEW,
            shellDetailOf(Route.Preview("file1"))?.kind
        )
        assertEquals(
            ShellDetailKind.DUPLICATES,
            shellDetailOf(Route.DuplicateManager())?.kind
        )
        assertEquals(
            ShellDetailKind.EMPTY_ITEMS,
            shellDetailOf(Route.EmptyItems())?.kind
        )
        assertEquals(
            ShellDetailKind.EXCLUSIONS,
            shellDetailOf(Route.Exclusions)?.kind
        )
        assertEquals(ShellDetailKind.PROXY, shellDetailOf(Route.Proxy)?.kind)
        assertEquals(
            ShellDetailKind.NOTE,
            shellDetailOf(Route.NoteEditor(title = "Ideas"))?.kind
        )
        // Top-level places are tabs themselves, never details.
        assertNull(shellDetailOf(Route.Home))
        assertNull(shellDetailOf(Route.Files()))
        assertNull(shellDetailOf(Route.Transfers))
        assertNull(shellDetailOf(Route.Settings))
        assertNull(shellDetailOf(Route.Collection("FAVORITES")))
        assertNull(shellDetailOf(Route.Search()))
        assertNull(shellDetailOf(null))
    }
}
