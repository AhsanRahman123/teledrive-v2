package com.drdisagree.teledrive.domain.repository

import com.drdisagree.teledrive.core.telegram.TelegramCredentials
import com.drdisagree.teledrive.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {

    val preferences: Flow<UserPreferences>

    suspend fun update(transform: (UserPreferences) -> UserPreferences)

    /** Stored encrypted; returns null until onboarding configures them. */
    suspend fun getTelegramCredentials(): TelegramCredentials?

    suspend fun setTelegramCredentials(credentials: TelegramCredentials)

    /** True when credentials are stored, regardless of whether they can be decrypted. */
    suspend fun hasStoredTelegramCredentials(): Boolean

    /**
     * The one-file settings backup (spec §3.7): every stored preference
     * as JSON, with credential keys always excluded — a backup never
     * carries credentials out, and [importSettingsBackup] refuses them
     * on the way back in too.
     */
    suspend fun exportSettingsBackup(): String

    /** Restores a backup made by [exportSettingsBackup]; false when the text is not one. */
    suspend fun importSettingsBackup(json: String): Boolean

    suspend fun clearTelegramCredentials()

    /**
     * Item 21: counts a backup file would restore/remove, for the
     * confirm dialog, without applying anything. Null = not a backup
     * (or a newer format this build cannot read).
     */
    suspend fun previewSettingsBackup(json: String): SettingsBackupPreview? = null
}

/** What an import would do, counted before it happens. */
data class SettingsBackupPreview(
    val restoreCount: Int,
    val skippedCount: Int,
    val removeCount: Int,
    val appVersion: String,
    val exportedAtEpochMs: Long
)
