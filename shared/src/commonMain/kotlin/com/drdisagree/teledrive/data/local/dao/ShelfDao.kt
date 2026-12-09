package com.drdisagree.teledrive.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.drdisagree.teledrive.data.local.entity.ShelfItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShelfDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(item: ShelfItemEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addAll(items: List<ShelfItemEntity>)

    @Query("SELECT * FROM shelf_items ORDER BY addedAt ASC")
    fun observeAll(): Flow<List<ShelfItemEntity>>

    @Query("SELECT fileId FROM shelf_items ORDER BY addedAt ASC")
    suspend fun fileIds(): List<String>

    @Query("DELETE FROM shelf_items WHERE fileId IN (:fileIds)")
    suspend fun remove(fileIds: List<String>)

    @Query("DELETE FROM shelf_items")
    suspend fun clear()
}
