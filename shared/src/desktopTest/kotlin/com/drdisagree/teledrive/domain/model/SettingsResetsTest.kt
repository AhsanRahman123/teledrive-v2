package com.drdisagree.teledrive.domain.model

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

/** Spec Part 11.1: per-page / full reset, changed-page marking, preserved state. */
class SettingsResetsTest {

    @Test
    fun defaultsHaveNoChangedPages() {
        val prefs = UserPreferences()
        assertTrue(SettingsResets.changedPages(prefs).isEmpty())
        assertFalse(SettingsResets.anyChanged(prefs))
    }

    @Test
    fun pageResetRestoresOnlyThatPage() {
        val prefs = UserPreferences(
            theme = AppTheme.DARK_GRAY,
            accentColorArgb = 0xFF112233.toInt(),
            streamBeforeDownload = false,
            maxCacheSizeMb = 4096
        )
        assertEquals(
            setOf(
                ResettableSettingsPage.APPEARANCE,
                ResettableSettingsPage.PLAYBACK,
                ResettableSettingsPage.STORAGE
            ),
            SettingsResets.changedPages(prefs)
        )
        val reset = SettingsResets.resetPage(prefs, ResettableSettingsPage.APPEARANCE)
        assertEquals(AppTheme.SYSTEM, reset.theme)
        assertEquals(0, reset.accentColorArgb)
        // Other pages are untouched by the appearance reset.
        assertFalse(reset.streamBeforeDownload)
        assertEquals(4096, reset.maxCacheSizeMb)
    }

    @Test
    fun appearanceResetBringsTransferWidgetBackVisibly() {
        // Field test B9: after reset the widget was nowhere. Reset
        // restores on/off, style, colour and parked position. The
        // widget look lives in Appearance since 2.1.3, so the
        // Appearance reset owns it.
        val prefs = UserPreferences(
            showTransferWidget = false,
            transferWidgetStyle = TransferWidgetStyle.BUBBLE,
            transferWidgetColor = -1,
            transferWidgetCustomColorArgb = 0xFF123456.toInt(),
            transferWidgetPosition = "0.0,1.0"
        )
        val reset = SettingsResets.resetPage(prefs, ResettableSettingsPage.APPEARANCE)
        assertFalse(reset.showTransferWidget)
        assertEquals(TransferWidgetStyle.STRIP, reset.transferWidgetStyle)
        assertEquals(0, reset.transferWidgetColor)
        assertEquals(0, reset.transferWidgetCustomColorArgb)
        assertEquals("", reset.transferWidgetPosition)
    }

    @Test
    fun fullResetPreservesIdentitySecurityAndBackupState() {
        val prefs = UserPreferences(
            theme = AppTheme.DARK,
            onboardingComplete = true,
            storageChatId = 4242L,
            appLockEnabled = true,
            encryptFiles = true,
            keyBackupCreated = true,
            folderOwnershipRepaired = true,
            autoBackupEnabled = true,
            backupFolders = setOf("/photos"),
            proxyEnabled = true,
            activeProxyId = "p1",
            favoritePresentation = "o:abc",
            folderViewMemory = "files:root=GRID",
            sortField = FileSortField.SIZE
        )
        val reset = SettingsResets.resetAll(prefs)
        assertEquals(AppTheme.SYSTEM, reset.theme)
        assertEquals(FileSortField.NAME, reset.sortField)
        assertTrue(reset.onboardingComplete)
        assertEquals(4242L, reset.storageChatId)
        assertTrue(reset.appLockEnabled)
        assertTrue(reset.encryptFiles)
        assertTrue(reset.keyBackupCreated)
        assertTrue(reset.folderOwnershipRepaired)
        assertTrue(reset.autoBackupEnabled)
        assertEquals(setOf("/photos"), reset.backupFolders)
        assertTrue(reset.proxyEnabled)
        assertEquals("p1", reset.activeProxyId)
        assertEquals("o:abc", reset.favoritePresentation)
        assertEquals("files:root=GRID", reset.folderViewMemory)
        assertFalse(SettingsResets.anyChanged(reset))
    }
}
