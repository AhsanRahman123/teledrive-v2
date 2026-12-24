package com.drdisagree.teledrive.data.local

import androidx.room.RoomRawQuery
import com.drdisagree.teledrive.data.local.FileQueryBuilder.build
import com.drdisagree.teledrive.domain.model.FileQuerySpec
import com.drdisagree.teledrive.domain.model.FileSortField
import com.drdisagree.teledrive.domain.model.SortDirection

/** Raw queries, because Room's compile-time queries cannot express every sort option. */
object FileQueryBuilder {

    private fun coveringColumn(spec: FileQuerySpec): String? = when {
        spec.favoritesOnly -> "isFavorite"
        spec.availableOfflineOnly -> "isAvailableOffline"
        spec.archivedOnly -> "isArchived"
        spec.hiddenOnly -> "isHidden"
        else -> null
    }

    private fun folderTree(name: String, column: String): String =
        "$name(id) AS (" +
                "SELECT id FROM folders WHERE $column = 1 " +
                "UNION " +
                "SELECT folders.id FROM folders " +
                "JOIN $name ON folders.parentId = $name.id)"

    private fun notUnder(name: String): String =
        " AND (folderId IS NULL OR folderId NOT IN (SELECT id FROM $name))"

    /**
     * vc253 list projection: every list/paging row loads capped columns,
     * never the unbounded text columns (manifestExtra, remoteBase) that
     * made fat rows at Drive-2 scale. Those two stay null in list rows;
     * anything needing them reads the full row by id.
     */
    const val LIST_PROJECTION =
        "id, folderId, name, sizeBytes, mimeType, category, localPath, " +
            "contentHash, chatId, messageId, remoteFileId, remoteUniqueId, " +
            "backupState, isHidden, isArchived, isFavorite, " +
            "isAvailableOffline, isEncrypted, width, height, durationMs, " +
            "trashedAt, preTrashFolderId, pendingPublish, remoteMissing, " +
            "partCount, iconFileId, createdAt, modifiedAt, addedAt, " +
            "openCount, lastOpenedAt"

    fun build(spec: FileQuerySpec): RoomRawQuery = query(LIST_PROJECTION, spec)

    fun buildIds(spec: FileQuerySpec): RoomRawQuery = query("id", spec)

    /**
     * True total for the same scope [build] pages. Screens must show
     * this, never the paging loaded count: Home said 483 videos while
     * All videos' footer said 180 because 180 was only the pages
     * loaded so far (2.1.7 counts defect).
     */
    fun buildCount(spec: FileQuerySpec): RoomRawQuery =
        query("COUNT(*)", spec, ordered = false)

    /**
     * Kind-chip counts as one GROUP BY aggregate (2026-12-24 section
     * CPU report §2). The old path loaded every file row in scope,
     * mapped it to a domain object and counted in memory on the UI
     * thread, gating the Files screen on the whole drive. Only the
     * extensions FileKind classification actually branches on are
     * extracted; everything else groups by (category, mimeType) and
     * classifies identically in Kotlin. The length guard keeps a
     * file literally named ".pdf" extensionless, matching
     * FileKind.extensionOf.
     */
    fun buildKindCounts(spec: FileQuerySpec): RoomRawQuery {
        val extCase = "CASE " + KIND_EXTENSIONS.joinToString(" ") { ext ->
            "WHEN length(trim(name)) > ${ext.length + 1} " +
                "AND lower(trim(name)) LIKE '%.${ext}' THEN '${ext}'"
        } + " ELSE NULL END"
        return query(
            "category, mimeType, $extCase AS ext, COUNT(*) AS tally",
            spec,
            ordered = false,
            suffix = " GROUP BY category, mimeType, ext"
        )
    }

    private val KIND_EXTENSIONS = listOf(
        "xapk", "apk", "pdf", "exe", "msi", "bat", "cmd", "com", "scr"
    )

    private fun query(
        projection: String,
        spec: FileQuerySpec,
        ordered: Boolean = true,
        suffix: String = ""
    ): RoomRawQuery {
        val where = StringBuilder("trashedAt IS NULL")
        val args = mutableListOf<Any>()
        // Arguments bound by the WITH prefix come first in the SQL, so
        // they are collected separately and prepended at the end.
        val prefixArgs = mutableListOf<Any>()
        val trees = mutableListOf<String>()

        val chatId = spec.chatId
        if (chatId != null) {
            where.append(" AND chatId = ?")
            args.add(chatId)
        }

        val folderId = spec.folderId
        if (spec.filterByFolder) {
            if (folderId == null && spec.includeSubfolders) {
                // Root subtree = the whole drive: no folder restriction.
            } else if (folderId == null) {
                where.append(" AND folderId IS NULL")
            } else if (spec.includeSubfolders) {
                trees += "scope_folders(id) AS (" +
                        "SELECT id FROM folders WHERE id = ? " +
                        "UNION " +
                        "SELECT folders.id FROM folders " +
                        "JOIN scope_folders ON folders.parentId = scope_folders.id)"
                prefixArgs.add(folderId)
                where.append(" AND folderId IN (SELECT id FROM scope_folders)")
            } else {
                where.append(" AND folderId = ?")
                args.add(folderId)
            }
        }
        if (spec.categories.isNotEmpty()) {
            where.append(" AND category IN (${spec.categories.joinToString(",") { "?" }})")
            args.addAll(spec.categories.map { it.name })
        }
        spec.nameQuery?.takeIf { it.isNotBlank() }?.let {
            where.append(" AND name LIKE ? ESCAPE '\\'")
            args.add("%${escapeLike(it)}%")
        }
        spec.extension?.takeIf { it.isNotBlank() }?.let {
            where.append(" AND name LIKE ? ESCAPE '\\'")
            args.add("%.${escapeLike(it)}")
        }
        val extensions = spec.extensions.filter { it.isNotBlank() }
        if (extensions.isNotEmpty()) {
            where.append(
                " AND (" + extensions.joinToString(" OR ") { "name LIKE ? ESCAPE '\\'" } + ")"
            )
            extensions.forEach { args.add("%.${escapeLike(it)}") }
        }
        val excludeExtensions = spec.excludeExtensions.filter { it.isNotBlank() }
        if (excludeExtensions.isNotEmpty()) {
            where.append(
                " AND NOT (" + excludeExtensions.joinToString(" OR ") {
                    "name LIKE ? ESCAPE '\\'"
                } + ")"
            )
            excludeExtensions.forEach { args.add("%.${escapeLike(it)}") }
        }
        spec.minSizeBytes?.let {
            where.append(" AND sizeBytes >= ?")
            args.add(it)
        }
        spec.maxSizeBytes?.let {
            where.append(" AND sizeBytes <= ?")
            args.add(it)
        }
        spec.modifiedAfter?.let {
            where.append(" AND modifiedAt >= ?")
            args.add(it)
        }
        spec.modifiedBefore?.let {
            where.append(" AND modifiedAt <= ?")
            args.add(it)
        }
        if (spec.backedUpOnly) where.append(" AND backupState = 'BACKED_UP'")
        if (spec.notBackedUpOnly) where.append(" AND backupState != 'BACKED_UP'")
        if (spec.missingThumbnailOnly) {
            // "No thumbnail": a file counts as having a thumbnail only when a
            // generated/cached row exists in the thumbnails table.
            where.append(" AND id NOT IN (SELECT fileId FROM thumbnails)")
        }
        if (spec.withThumbnailOnly) {
            where.append(" AND id IN (SELECT fileId FROM thumbnails)")
        }
        if (spec.favoritesOnly) where.append(" AND isFavorite = 1")
        if (spec.availableOfflineOnly) where.append(" AND isAvailableOffline = 1")
        if (spec.hiddenOnly) where.append(" AND isHidden = 1")
        if (spec.archivedOnly) where.append(" AND isArchived = 1")
        coveringColumn(spec)?.let { column ->
            trees += folderTree("covering_folders", column)
            where.append(notUnder("covering_folders"))
        }
        if (!spec.showHidden) {
            where.append(" AND isHidden = 0")
            trees += folderTree("hidden_folders", "isHidden")
            where.append(notUnder("hidden_folders"))
        }
        if (!spec.showArchived) {
            where.append(" AND isArchived = 0")
            trees += folderTree("archived_folders", "isArchived")
            where.append(notUnder("archived_folders"))
        }

        val orderColumn = when (spec.sortField) {
            FileSortField.NAME -> "name COLLATE NOCASE"
            FileSortField.SIZE -> "sizeBytes"
            FileSortField.DATE_MODIFIED -> "modifiedAt"
            FileSortField.DATE_ADDED -> "addedAt"
            FileSortField.TYPE -> "mimeType"
            FileSortField.BACKUP_STATUS -> "backupState"
        }
        val direction = when (spec.sortDirection) {
            SortDirection.ASCENDING -> "ASC"
            SortDirection.DESCENDING -> "DESC"
        }

        val prefix = if (trees.isEmpty()) "" else "WITH RECURSIVE ${trees.joinToString(", ")} "
        // COUNT/GROUP BY carry no ORDER BY: sorting the whole match set
        // just to count it was pure waste on every section entry.
        val order = if (ordered) " ORDER BY $orderColumn $direction, id ASC" else ""
        val sql = prefix + "SELECT $projection FROM files WHERE $where" + suffix + order
        return RoomRawQuery(sql) { statement ->
            (prefixArgs + args).forEachIndexed { index, value ->
                when (value) {
                    is String -> statement.bindText(index + 1, value)
                    is Long -> statement.bindLong(index + 1, value)
                    is Int -> statement.bindLong(index + 1, value.toLong())
                    else -> error("Unsupported query argument: $value")
                }
            }
        }
    }

    private fun escapeLike(value: String): String =
        value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}
