package com.drdisagree.teledrive.data.local.database

import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

// Integrity phase 1 (ported from the modified line, Phase 1 item 1):
// per-part plaintext SHA-256. Nullable — rows written before this
// migration have no hash; the verification paths treat a missing hash
// as "not yet verified", never as "trusted" (Gate G10, see
// PartDownloader.resumePoint).
val MIGRATION_17_18 = object : Migration(17, 18) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `file_parts` ADD COLUMN `plainHash` TEXT")
    }
}

// PC-37 remote-missing mark (Phase 1 item 2, ported from the modified
// line). Numbering note: in the modified line this ALTER was its
// MIGRATION_19_20, because thumbnails took 18->19 there. The v2 port
// list runs the schema train in the order integrity -> remoteMissing
// -> thumbnails, so here it is MIGRATION_18_19 and thumbnails become
// MIGRATION_19_20. Contents are the modified line's verbatim; only
// the number differs. Do not "correct" the number back.
val MIGRATION_18_19 = object : Migration(18, 19) {
    override fun migrate(connection: SQLiteConnection) {
        // PC-37: durable remote-missing mark for rows whose Telegram
        // copy is unrecoverable. Existing rows default to 0 (present),
        // so the upgrade preserves every row and binding as-is.
        connection.execSQL(
            "ALTER TABLE `files` ADD COLUMN `remoteMissing` INTEGER NOT NULL DEFAULT 0"
        )
    }
}

// Thumbnail policy/job substrate (Phase 1 item 3, ported from the
// modified line). Numbering note: in the modified line these CREATE
// TABLEs were its MIGRATION_18_19, because thumbnails ran before the
// remote-missing mark there. The v2 train runs integrity ->
// remoteMissing -> thumbnails, so here they are MIGRATION_19_20.
// Contents are the modified line's verbatim; only the number
// differs. Do not "correct" the number back.
val MIGRATION_19_20 = object : Migration(19, 20) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS thumbnail_policies (" +
                "targetType TEXT NOT NULL, " +
                "targetId TEXT NOT NULL, " +
                "policy TEXT NOT NULL, " +
                "changedAt INTEGER NOT NULL, " +
                "PRIMARY KEY(targetType, targetId))"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS index_thumbnail_policies_targetId " +
                "ON thumbnail_policies(targetId)"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS thumbnail_jobs (" +
                "fileId TEXT NOT NULL PRIMARY KEY, " +
                "queuedAt INTEGER NOT NULL, " +
                "attempts INTEGER NOT NULL, " +
                "force INTEGER NOT NULL)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS index_thumbnail_jobs_queuedAt " +
                "ON thumbnail_jobs(queuedAt)"
        )
    }
}

// Colour tags (Phase 3, spec §3.6 final form): one colour tag per item,
// held in TeleDrive's own catalogue. item_tags' composite primary key
// (kind, itemId) is the one-tag rule at the storage level; tag_colours
// holds only the colours the user has renamed. Purely additive — no
// existing table is touched.
val MIGRATION_20_21 = object : Migration(20, 21) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS item_tags (" +
                "kind TEXT NOT NULL, " +
                "itemId TEXT NOT NULL, " +
                "colourKey TEXT NOT NULL, " +
                "updatedAt INTEGER NOT NULL, " +
                "PRIMARY KEY(kind, itemId))"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS index_item_tags_colourKey " +
                "ON item_tags(colourKey)"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS tag_colours (" +
                "colourKey TEXT NOT NULL PRIMARY KEY, " +
                "name TEXT NOT NULL)"
        )
    }
}

// Search ranking + Shelf (Phase 3, spec §3.2/§3.4): files gain the two
// local-only open-history columns the frequent-first ranking reads
// (existing rows start at zero — no history is invented for them), and
// shelf_items holds the Shelf's file references. Purely additive.
val MIGRATION_21_22 = object : Migration(21, 22) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `files` ADD COLUMN `openCount` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE `files` ADD COLUMN `lastOpenedAt` INTEGER NOT NULL DEFAULT 0")
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS shelf_items (" +
                "fileId TEXT NOT NULL PRIMARY KEY, " +
                "addedAt INTEGER NOT NULL)"
        )
    }
}

// Section-switch indexes (2026-12-24 section CPU report §4): composite
// indexes for the scan-and-sort section queries and the recursive
// folder-tree CTEs. Purely additive; no row is touched. Index names
// follow Room's generated naming so the migrated schema matches the
// entity declarations exactly.
val MIGRATION_22_23 = object : Migration(22, 23) {
    override fun migrate(connection: SQLiteConnection) {
        listOf(
            "CREATE INDEX IF NOT EXISTS `index_files_chatId_trashedAt_addedAt` ON `files` (`chatId`, `trashedAt`, `addedAt`)",
            "CREATE INDEX IF NOT EXISTS `index_files_chatId_trashedAt_modifiedAt` ON `files` (`chatId`, `trashedAt`, `modifiedAt`)",
            "CREATE INDEX IF NOT EXISTS `index_files_chatId_category_trashedAt_addedAt` ON `files` (`chatId`, `category`, `trashedAt`, `addedAt`)",
            "CREATE INDEX IF NOT EXISTS `index_files_chatId_isFavorite_trashedAt` ON `files` (`chatId`, `isFavorite`, `trashedAt`)",
            "CREATE INDEX IF NOT EXISTS `index_files_chatId_isAvailableOffline_trashedAt` ON `files` (`chatId`, `isAvailableOffline`, `trashedAt`)",
            "CREATE INDEX IF NOT EXISTS `index_files_chatId_isHidden_trashedAt` ON `files` (`chatId`, `isHidden`, `trashedAt`)",
            "CREATE INDEX IF NOT EXISTS `index_files_chatId_isArchived_trashedAt` ON `files` (`chatId`, `isArchived`, `trashedAt`)",
            "CREATE INDEX IF NOT EXISTS `index_files_folderId_trashedAt_name` ON `files` (`folderId`, `trashedAt`, `name`)",
            "CREATE INDEX IF NOT EXISTS `index_folders_chatId_parentId_trashedAt` ON `folders` (`chatId`, `parentId`, `trashedAt`)",
            "CREATE INDEX IF NOT EXISTS `index_folders_isHidden_parentId` ON `folders` (`isHidden`, `parentId`)",
            "CREATE INDEX IF NOT EXISTS `index_folders_isArchived_parentId` ON `folders` (`isArchived`, `parentId`)",
            "CREATE INDEX IF NOT EXISTS `index_folders_isFavorite_parentId` ON `folders` (`isFavorite`, `parentId`)",
            "CREATE INDEX IF NOT EXISTS `index_folders_isAvailableOffline_parentId` ON `folders` (`isAvailableOffline`, `parentId`)"
        ).forEach { connection.execSQL(it) }
    }
}

// Folder-open covering index (PC 2.1.15, 2026-12-24): recursive
// folder totals + direct child counts read (chatId, folderId,
// trashedAt, sizeBytes) index-only. Purely additive; no row touched.
// MERGE NOTE: Android vc262 tree already carries DB v25 (its own
// 23->24/24->25); when this lands there, renumber this migration to
// the next free version — the index statement itself is unchanged
// and IF NOT EXISTS makes a double-apply harmless.
val MIGRATION_23_24 = object : Migration(23, 24) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_chatId_folderId_trashedAt_sizeBytes` " +
                "ON `files` (`chatId`, `folderId`, `trashedAt`, `sizeBytes`)"
        )
    }
}

// Folder-open sort indexes (Q2, 2026-12-24): indexes match the
// children/page queries + offered sorts, so EXPLAIN is SEARCH USING
// INDEX with no temp b-tree. Name indexes carry COLLATE NOCASE (Room
// @Index cannot declare it; fresh installs get the BINARY twin).
// Purely additive. MERGE NOTE: Android vc262 already has a DB v25 —
// renumber on merge; IF NOT EXISTS makes a double-apply harmless.
val MIGRATION_24_25 = object : Migration(24, 25) {
    override fun migrate(connection: SQLiteConnection) {
        listOf(
            "CREATE INDEX IF NOT EXISTS `index_folders_chatId_parentId_trashedAt_isHidden_isArchived_name_id` " +
                "ON `folders` (`chatId`, `parentId`, `trashedAt`, `isHidden`, `isArchived`, `name` COLLATE NOCASE, `id`)",
            "CREATE INDEX IF NOT EXISTS `index_files_chatId_folderId_trashedAt_isHidden_isArchived_name_id` " +
                "ON `files` (`chatId`, `folderId`, `trashedAt`, `isHidden`, `isArchived`, `name` COLLATE NOCASE, `id`)",
            "CREATE INDEX IF NOT EXISTS `index_files_chatId_folderId_trashedAt_isHidden_isArchived_modifiedAt_id` " +
                "ON `files` (`chatId`, `folderId`, `trashedAt`, `isHidden`, `isArchived`, `modifiedAt`, `id`)",
            "CREATE INDEX IF NOT EXISTS `index_files_chatId_folderId_trashedAt_isHidden_isArchived_addedAt_id` " +
                "ON `files` (`chatId`, `folderId`, `trashedAt`, `isHidden`, `isArchived`, `addedAt`, `id`)",
            "CREATE INDEX IF NOT EXISTS `index_files_chatId_folderId_trashedAt_isHidden_isArchived_sizeBytes_id` " +
                "ON `files` (`chatId`, `folderId`, `trashedAt`, `isHidden`, `isArchived`, `sizeBytes`, `id`)"
        ).forEach { connection.execSQL(it) }
    }
}

val MIGRATION_16_17 = object : Migration(16, 17) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `files` ADD COLUMN `remoteBase` TEXT")
    }
}

val MIGRATION_15_16 = object : Migration(15, 16) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `files` ADD COLUMN `manifestExtra` TEXT")
        connection.execSQL("ALTER TABLE `folders` ADD COLUMN `extra` TEXT")
    }
}

val MIGRATION_14_15 = object : Migration(14, 15) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE `backup_records` ADD COLUMN `chatId` INTEGER")
        connection.execSQL(
            "UPDATE `backup_records` SET `chatId` = " +
                    "(SELECT `chatId` FROM `files` WHERE `files`.`id` = `backup_records`.`fileId`)"
        )
        connection.execSQL("DROP INDEX IF EXISTS `index_backup_records_sourcePath`")
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_backup_records_sourcePath_chatId` " +
                    "ON `backup_records` (`sourcePath`, `chatId`)"
        )
    }
}

/**
 * Rebuilds the tables since SQLite has RENAME COLUMN only from 3.25 (API 30). Room turns
 * foreign keys on after migrating, so dropping the old tables cascades nothing.
 */
val MIGRATION_13_14 = object : Migration(13, 14) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `folders_new` (`id` TEXT NOT NULL, `chatId` " +
                    "INTEGER, `parentId` TEXT, `name` TEXT NOT NULL, `isHidden` INTEGER NOT " +
                    "NULL, `isArchived` INTEGER NOT NULL, `isFavorite` INTEGER NOT NULL, " +
                    "`isAvailableOffline` INTEGER NOT NULL, `trashedAt` INTEGER, " +
                    "`preTrashParentId` TEXT, `pendingPublish` INTEGER NOT NULL, `createdAt` " +
                    "INTEGER NOT NULL, `modifiedAt` INTEGER NOT NULL, `changedAt` INTEGER NOT " +
                    "NULL, PRIMARY KEY(`id`), FOREIGN KEY(`parentId`) REFERENCES " +
                    "`folders`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
        )
        connection.execSQL(
            "INSERT INTO `folders_new` (`id`, `chatId`, `parentId`, `name`, " +
                    "`isHidden`, `isArchived`, `isFavorite`, `isAvailableOffline`, " +
                    "`trashedAt`, `preTrashParentId`, `pendingPublish`, `createdAt`, " +
                    "`modifiedAt`, `changedAt`) SELECT `id`, `chatId`, `parentId`, `name`, " +
                    "`isHidden`, `isArchived`, `isFavorite`, `isPinned`, `trashedAt`, " +
                    "`preTrashParentId`, `pendingPublish`, `createdAt`, `modifiedAt`, " +
                    "`changedAt` FROM `folders`"
        )
        connection.execSQL("DROP TABLE `folders`")
        connection.execSQL("ALTER TABLE `folders_new` RENAME TO `folders`")
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_folders_parentId` ON `folders` " +
                    "(`parentId`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_folders_name` ON `folders` (`name`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_folders_chatId` ON `folders` " +
                    "(`chatId`)"
        )
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `files_new` (`id` TEXT NOT NULL, `folderId` " +
                    "TEXT, `name` TEXT NOT NULL, `sizeBytes` INTEGER NOT NULL, `mimeType` " +
                    "TEXT NOT NULL, `category` TEXT NOT NULL, `localPath` TEXT, `contentHash` " +
                    "TEXT, `chatId` INTEGER, `messageId` INTEGER, `remoteFileId` TEXT, " +
                    "`remoteUniqueId` TEXT, `backupState` TEXT NOT NULL, `isHidden` INTEGER " +
                    "NOT NULL, `isArchived` INTEGER NOT NULL, `isFavorite` INTEGER NOT NULL, " +
                    "`isAvailableOffline` INTEGER NOT NULL, `isEncrypted` INTEGER NOT NULL, " +
                    "`width` INTEGER, `height` INTEGER, `durationMs` INTEGER, `trashedAt` " +
                    "INTEGER, `preTrashFolderId` TEXT, `pendingPublish` INTEGER NOT NULL, " +
                    "`partCount` INTEGER NOT NULL, `iconFileId` TEXT, `createdAt` INTEGER NOT " +
                    "NULL, `modifiedAt` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY " +
                    "KEY(`id`), FOREIGN KEY(`folderId`) REFERENCES `folders`(`id`) ON UPDATE " +
                    "NO ACTION ON DELETE SET NULL )"
        )
        connection.execSQL(
            "INSERT INTO `files_new` (`id`, `folderId`, `name`, `sizeBytes`, " +
                    "`mimeType`, `category`, `localPath`, `contentHash`, `chatId`, " +
                    "`messageId`, `remoteFileId`, `remoteUniqueId`, `backupState`, " +
                    "`isHidden`, `isArchived`, `isFavorite`, `isAvailableOffline`, " +
                    "`isEncrypted`, `width`, `height`, `durationMs`, `trashedAt`, " +
                    "`preTrashFolderId`, `pendingPublish`, `partCount`, `iconFileId`, " +
                    "`createdAt`, `modifiedAt`, `addedAt`) SELECT `id`, `folderId`, `name`, " +
                    "`sizeBytes`, `mimeType`, `category`, `localPath`, `contentHash`, " +
                    "`chatId`, `messageId`, `remoteFileId`, `remoteUniqueId`, `backupState`, " +
                    "`isHidden`, `isArchived`, `isFavorite`, `isPinned`, `isEncrypted`, " +
                    "`width`, `height`, `durationMs`, `trashedAt`, `preTrashFolderId`, " +
                    "`pendingPublish`, `partCount`, `iconFileId`, `createdAt`, `modifiedAt`, " +
                    "`addedAt` FROM `files`"
        )
        connection.execSQL("DROP TABLE `files`")
        connection.execSQL("ALTER TABLE `files_new` RENAME TO `files`")
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_folderId` ON `files` " +
                    "(`folderId`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_name` ON `files` (`name`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_category` ON `files` " +
                    "(`category`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_backupState` ON `files` " +
                    "(`backupState`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_trashedAt` ON `files` " +
                    "(`trashedAt`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_remoteUniqueId` ON `files` " +
                    "(`remoteUniqueId`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_localPath` ON `files` " +
                    "(`localPath`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_contentHash` ON `files` " +
                    "(`contentHash`)"
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_files_pendingPublish` ON `files` " +
                    "(`pendingPublish`)"
        )
    }
}

val MIGRATION_12_13 = object : Migration(12, 13) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `folder_tombstones` (`id` TEXT NOT NULL, " +
                    "`chatId` INTEGER, `deletedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}

/** modifiedAt only moves on a rename or a move, so it cannot order flag and trash changes. */
val MIGRATION_11_12 = object : Migration(11, 12) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE folders ADD COLUMN changedAt INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("UPDATE folders SET changedAt = modifiedAt")
    }
}

val MIGRATION_10_11 = object : Migration(10, 11) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE files ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE folders ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE files ADD COLUMN iconFileId TEXT")
    }
}

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS proxies (" +
                    "id TEXT NOT NULL PRIMARY KEY, " +
                    "label TEXT NOT NULL, " +
                    "type TEXT NOT NULL, " +
                    "host TEXT NOT NULL, " +
                    "port INTEGER NOT NULL, " +
                    "username TEXT, " +
                    "password TEXT, " +
                    "secret TEXT, " +
                    "addedAt INTEGER NOT NULL)"
        )
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE transfers ADD COLUMN stage TEXT")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS file_parts (" +
                    "fileId TEXT NOT NULL, " +
                    "partIndex INTEGER NOT NULL, " +
                    "chatId INTEGER, " +
                    "messageId INTEGER, " +
                    "remoteFileId TEXT, " +
                    "remoteUniqueId TEXT, " +
                    "plainOffset INTEGER NOT NULL, " +
                    "plainSize INTEGER NOT NULL, " +
                    "storedSize INTEGER NOT NULL, " +
                    "uploadedAt INTEGER NOT NULL, " +
                    "PRIMARY KEY(fileId, partIndex))"
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS index_file_parts_fileId ON file_parts(fileId)")
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS index_file_parts_remoteUniqueId " +
                    "ON file_parts(remoteUniqueId)"
        )
        connection.execSQL("ALTER TABLE files ADD COLUMN partCount INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS pending_deletes (" +
                    "chatId INTEGER NOT NULL, " +
                    "messageId INTEGER NOT NULL, " +
                    "fileId TEXT NOT NULL, " +
                    "PRIMARY KEY(chatId, messageId))"
        )
    }
}

/** Rows start clean: the captions and folder document already describe what is in Telegram. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE files ADD COLUMN pendingPublish INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE folders ADD COLUMN pendingPublish INTEGER NOT NULL DEFAULT 0")
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS index_files_pendingPublish " +
                    "ON files(pendingPublish)"
        )
    }
}

/**
 * Existing rows get no owner and are adopted by the first channel that opens, keeping a wiped index
 * in step.
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE storage_channels " +
                    "ADD COLUMN defaultsSeeded INTEGER NOT NULL DEFAULT 0"
        )
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE storage_channels " +
                    "ADD COLUMN remoteFileCount INTEGER NOT NULL DEFAULT 0"
        )
    }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE folders ADD COLUMN chatId INTEGER")
        connection.execSQL("CREATE INDEX IF NOT EXISTS index_folders_chatId ON folders(chatId)")

        connection.execSQL("ALTER TABLE exclusions ADD COLUMN chatId INTEGER")
        connection.execSQL("DROP INDEX IF EXISTS index_exclusions_type_value")
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS index_exclusions_chatId_type_value " +
                    "ON exclusions(chatId, type, value)"
        )

        connection.execSQL(
            """CREATE TABLE IF NOT EXISTS storage_channels (
                   chatId INTEGER NOT NULL PRIMARY KEY,
                   title TEXT NOT NULL,
                   backupFolders TEXT NOT NULL DEFAULT '',
                   photoPath TEXT,
                   defaultsSeeded INTEGER NOT NULL DEFAULT 0,
                   remoteFileCount INTEGER NOT NULL DEFAULT 0,
                   addedAt INTEGER NOT NULL,
                   lastOpenedAt INTEGER NOT NULL
               )"""
        )
    }
}
