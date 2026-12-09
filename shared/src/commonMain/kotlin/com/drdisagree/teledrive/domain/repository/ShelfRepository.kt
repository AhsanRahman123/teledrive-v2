package com.drdisagree.teledrive.domain.repository

import com.drdisagree.teledrive.domain.model.DriveFile
import kotlinx.coroutines.flow.Flow

/**
 * The Shelf (spec §3.4): files collected from different folders, then
 * moved or copied together. The shelf holds references only — the
 * move/copy itself runs through the ordinary FileRepository paths, so
 * a shelf operation gets exactly the queue's named-failure behaviour.
 */
interface ShelfRepository {

    /** The shelved files, in the order they were added; vanished files are pruned. */
    fun observeShelf(): Flow<List<DriveFile>>

    suspend fun add(fileIds: List<String>)

    suspend fun remove(fileIds: List<String>)

    suspend fun clear()

    suspend fun fileIds(): List<String>
}
