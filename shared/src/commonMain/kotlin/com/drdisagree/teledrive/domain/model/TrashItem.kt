package com.drdisagree.teledrive.domain.model

sealed interface TrashItem {
    val id: String
    val name: String
    val trashedAt: Long

    /**
     * Name of the folder this item was deleted from (spec Part 10.1: the
     * trash listing shows original locations). Null when the item was
     * deleted from the drive root, or when the folder is gone for good.
     * Resolved by the repository; only meaningful on top-level rows.
     */
    val originalFolderName: String?

    data class File(
        val file: DriveFile,
        override val originalFolderName: String? = null
    ) : TrashItem {
        override val id: String get() = file.id
        override val name: String get() = file.name
        override val trashedAt: Long get() = file.trashedAt ?: 0L
    }

    data class Folder(
        val folder: DriveFolder,
        override val originalFolderName: String? = null
    ) : TrashItem {
        override val id: String get() = folder.id
        override val name: String get() = folder.name
        override val trashedAt: Long get() = folder.trashedAt ?: 0L
    }
}
