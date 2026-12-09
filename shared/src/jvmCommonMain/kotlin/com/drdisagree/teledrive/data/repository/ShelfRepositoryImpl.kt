package com.drdisagree.teledrive.data.repository

import com.drdisagree.teledrive.data.local.dao.FileDao
import com.drdisagree.teledrive.data.local.dao.ShelfDao
import com.drdisagree.teledrive.data.local.entity.ShelfItemEntity
import com.drdisagree.teledrive.data.mapper.toDomain
import com.drdisagree.teledrive.domain.model.DriveFile
import com.drdisagree.teledrive.domain.repository.ShelfRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ShelfRepositoryImpl(
    private val shelfDao: ShelfDao,
    private val fileDao: FileDao
) : ShelfRepository {

    override fun observeShelf(): Flow<List<DriveFile>> =
        shelfDao.observeAll().map { items ->
            val files = items.mapNotNull { item -> fileDao.byId(item.fileId)?.toDomain() }
            // A shelved file that has since been deleted (or permanently
            // trashed away) leaves a dangling reference; prune it lazily
            // so the shelf never shows ghosts.
            val liveIds = files.mapTo(HashSet()) { it.id }
            val stale = items.map { it.fileId }.filter { it !in liveIds }
            if (stale.isNotEmpty()) shelfDao.remove(stale)
            files
        }

    override suspend fun add(fileIds: List<String>) {
        if (fileIds.isEmpty()) return
        val now = System.currentTimeMillis()
        shelfDao.addAll(fileIds.map { ShelfItemEntity(fileId = it, addedAt = now) })
    }

    override suspend fun remove(fileIds: List<String>) {
        if (fileIds.isEmpty()) return
        shelfDao.remove(fileIds)
    }

    override suspend fun clear() = shelfDao.clear()

    override suspend fun fileIds(): List<String> = shelfDao.fileIds()
}
