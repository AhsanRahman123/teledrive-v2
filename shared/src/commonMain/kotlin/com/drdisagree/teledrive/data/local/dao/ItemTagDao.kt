package com.drdisagree.teledrive.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.drdisagree.teledrive.data.local.entity.FileEntity
import com.drdisagree.teledrive.data.local.entity.FolderEntity
import com.drdisagree.teledrive.data.local.entity.ItemTagEntity
import com.drdisagree.teledrive.data.local.entity.TagColourEntity
import kotlinx.coroutines.flow.Flow

/** Per-colour tagged-item count, for the sidebar's colour list. */
data class TagColourCount(
    val colourKey: String,
    val count: Int
)

@Dao
interface ItemTagDao {

    @Query("SELECT * FROM item_tags")
    fun observeAllTags(): Flow<List<ItemTagEntity>>

    @Query("SELECT * FROM item_tags")
    suspend fun allTags(): List<ItemTagEntity>

    /** REPLACE on the (kind, itemId) key is what enforces one tag per item. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTag(tag: ItemTagEntity)

    @Query("DELETE FROM item_tags WHERE kind = :kind AND itemId = :itemId")
    suspend fun deleteTag(kind: String, itemId: String)

    @Query("SELECT * FROM tag_colours")
    fun observeColourNames(): Flow<List<TagColourEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertColourName(colour: TagColourEntity)

    @Query("SELECT colourKey, COUNT(*) AS count FROM item_tags GROUP BY colourKey")
    fun observeColourCounts(): Flow<List<TagColourCount>>

    /**
     * The sidebar gather (spec §3.6): every non-trashed file wearing
     * [colourKey], across all folders and channels.
     */
    @Query(
        "SELECT f.* FROM files f " +
            "INNER JOIN item_tags t ON t.itemId = f.id AND t.kind = 'FILE' " +
            "WHERE t.colourKey = :colourKey AND f.trashedAt IS NULL " +
            "ORDER BY f.name COLLATE NOCASE ASC"
    )
    fun observeFilesWithColour(colourKey: String): Flow<List<FileEntity>>

    @Query(
        "SELECT fo.* FROM folders fo " +
            "INNER JOIN item_tags t ON t.itemId = fo.id AND t.kind = 'FOLDER' " +
            "WHERE t.colourKey = :colourKey AND fo.trashedAt IS NULL " +
            "ORDER BY fo.name COLLATE NOCASE ASC"
    )
    fun observeFoldersWithColour(colourKey: String): Flow<List<FolderEntity>>
}
