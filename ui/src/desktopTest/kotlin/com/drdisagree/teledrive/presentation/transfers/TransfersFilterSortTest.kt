package com.drdisagree.teledrive.presentation.transfers

import com.drdisagree.teledrive.domain.model.TransferState
import com.drdisagree.teledrive.domain.model.TransferTask
import com.drdisagree.teledrive.domain.model.TransferType
import org.junit.Assert.assertEquals
import org.junit.Test

class TransfersFilterSortTest {

    private fun task(
        id: String,
        name: String = id,
        type: TransferType = TransferType.DOWNLOAD,
        state: TransferState = TransferState.QUEUED,
        size: Long = 100,
        priority: Int = 0,
        createdAt: Long = 0
    ) = TransferTask(
        id = id,
        type = type,
        fileId = id,
        displayName = name,
        sizeBytes = size,
        transferredBytes = 0,
        state = state,
        priority = priority,
        errorMessage = null,
        speedBytesPerSecond = 0,
        createdAt = createdAt,
        updatedAt = createdAt,
        completedAt = null
    )

    private val tasks = listOf(
        task("a", name = "Alpha.mkv", size = 300, priority = 1, createdAt = 30),
        task("b", name = "beta.zip", type = TransferType.UPLOAD, size = 100, priority = 5, createdAt = 10),
        task("c", name = "Gamma.mp4", state = TransferState.FAILED, size = 200, createdAt = 20),
        task("d", name = "delta.pdf", type = TransferType.BACKUP, state = TransferState.COMPLETED, size = 50, createdAt = 40)
    )

    private fun ids(filter: TransferFilter, query: String = "", sort: String = "STATUS") =
        filterAndSortTransfers(tasks, filter, query, sort).map { it.id }

    @Test
    fun `filter chips split by direction and state`() {
        assertEquals(listOf("a", "c"), ids(TransferFilter.DOWNLOADS, sort = "NAME"))
        assertEquals(listOf("b", "d"), ids(TransferFilter.UPLOADS, sort = "NAME"))
        assertEquals(listOf("c"), ids(TransferFilter.FAILED))
        assertEquals(listOf("d"), ids(TransferFilter.COMPLETED))
        assertEquals(4, ids(TransferFilter.ALL).size)
    }

    @Test
    fun `search matches name case-insensitively`() {
        assertEquals(listOf("a"), ids(TransferFilter.ALL, query = "ALPHA"))
        assertEquals(emptyList<String>(), ids(TransferFilter.ALL, query = "nope"))
    }

    @Test
    fun `sort orders`() {
        assertEquals(listOf("b", "a", "c", "d"), ids(TransferFilter.ALL, sort = "PRIORITY"))
        assertEquals(listOf("a", "c", "b", "d"), ids(TransferFilter.ALL, sort = "LARGEST"))
        assertEquals(listOf("d", "b", "c", "a"), ids(TransferFilter.ALL, sort = "SMALLEST"))
        assertEquals(listOf("d", "a", "c", "b"), ids(TransferFilter.ALL, sort = "NEWEST"))
        assertEquals(listOf("b", "c", "a", "d"), ids(TransferFilter.ALL, sort = "OLDEST"))
        assertEquals(listOf("a", "b", "d", "c"), ids(TransferFilter.ALL, sort = "NAME"))
    }
}
