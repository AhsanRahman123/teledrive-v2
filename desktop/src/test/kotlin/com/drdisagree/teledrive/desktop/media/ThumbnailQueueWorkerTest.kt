package com.drdisagree.teledrive.desktop.media

import com.drdisagree.teledrive.core.media.MediaPart
import com.drdisagree.teledrive.core.media.ThumbnailStore
import com.drdisagree.teledrive.data.local.dao.ThumbnailJobDao
import com.drdisagree.teledrive.data.local.dao.ThumbnailPolicyDao
import com.drdisagree.teledrive.data.local.entity.ThumbnailJobEntity
import java.io.File
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbnailQueueWorkerTest {

    private class FakeQueue {
        val jobs = mutableListOf<ThumbnailJobEntity>()
        var globallyPaused = false
        val itemPaused = mutableSetOf<String>()
        val attempts = mutableListOf<Pair<String, Long>>()

        val jobDao: ThumbnailJobDao = proxy { name, args ->
            when (name) {
                "nextReady" -> {
                    val limit = args[0] as Int
                    val now = args[1] as Long
                    val maxAttempts = args[2] as Int
                    jobs.filter {
                        it.queuedAt <= now && it.attempts < maxAttempts &&
                            it.fileId !in itemPaused
                    }.sortedWith(
                        compareByDescending<ThumbnailJobEntity> { it.force }
                            .thenBy { it.queuedAt }
                    ).take(limit)
                }

                "delete" -> {
                    jobs.removeAll { it.fileId == args[0] }
                    Unit
                }

                "recordAttempt" -> {
                    val fileId = args[0] as String
                    val retryAt = args[1] as Long
                    attempts += fileId to retryAt
                    val index = jobs.indexOfFirst { it.fileId == fileId }
                    if (index >= 0) {
                        jobs[index] = jobs[index].copy(
                            attempts = jobs[index].attempts + 1,
                            queuedAt = retryAt
                        )
                    }
                    Unit
                }

                else -> error("unexpected job dao call $name")
            }
        }

        val policyDao: ThumbnailPolicyDao = proxy { name, _ ->
            when (name) {
                "isQueuePaused" -> globallyPaused
                else -> error("unexpected policy dao call $name")
            }
        }
    }

    private fun store(result: (String) -> ByteArray?): ThumbnailStore =
        object : ThumbnailStore {
            override suspend fun thumbnailBytes(fileId: String): ByteArray? = result(fileId)
            override suspend fun uploadThumbnailFile(fileId: String): File? = null
            override suspend fun storeFromDecrypted(fileId: String, plain: File) = Unit
            override suspend fun storeFromStream(
                fileId: String,
                parts: List<MediaPart>,
                encrypted: Boolean
            ) = Unit
        }

    @Test
    fun `ready jobs generate and leave the queue`() = runBlocking {
        val queue = FakeQueue()
        queue.jobs += ThumbnailJobEntity("a", queuedAt = 0, force = true)
        queue.jobs += ThumbnailJobEntity("b", queuedAt = 0)
        val generated = mutableListOf<String>()
        val worker = ThumbnailQueueWorker(queue.jobDao, queue.policyDao, store {
            generated += it
            byteArrayOf(1)
        })

        assertEquals(2, worker.drainOnce(now = 1_000))
        assertEquals(listOf("a", "b"), generated)
        assertTrue(queue.jobs.isEmpty())
    }

    @Test
    fun `global pause and per item pause are honoured`() = runBlocking {
        val queue = FakeQueue()
        queue.jobs += ThumbnailJobEntity("a", queuedAt = 0)
        queue.jobs += ThumbnailJobEntity("b", queuedAt = 0)
        queue.itemPaused += "b"
        val generated = mutableListOf<String>()
        val worker = ThumbnailQueueWorker(queue.jobDao, queue.policyDao, store {
            generated += it
            byteArrayOf(1)
        })

        queue.globallyPaused = true
        assertEquals(0, worker.drainOnce(now = 1_000))
        assertTrue(generated.isEmpty())
        assertEquals(2, queue.jobs.size)

        queue.globallyPaused = false
        assertEquals(1, worker.drainOnce(now = 1_000))
        assertEquals(listOf("a"), generated)
        assertEquals(listOf("b"), queue.jobs.map { it.fileId })
    }

    @Test
    fun `a job that produces nothing retries later with backoff`() = runBlocking {
        val queue = FakeQueue()
        queue.jobs += ThumbnailJobEntity("a", queuedAt = 0, attempts = 1)
        val worker = ThumbnailQueueWorker(queue.jobDao, queue.policyDao, store { null })

        assertEquals(1, worker.drainOnce(now = 10_000))
        assertEquals(1, queue.jobs.size)
        assertEquals(2, queue.jobs.single().attempts)
        // Second attempt waits 2 minutes, not another immediate spin.
        assertEquals(listOf("a" to 130_000L), queue.attempts)
        assertEquals(0, worker.drainOnce(now = 10_000))
    }

    private companion object {
        inline fun <reified T> proxy(
            crossinline handler: (String, Array<out Any?>) -> Any?
        ): T = Proxy.newProxyInstance(
            T::class.java.classLoader,
            arrayOf(T::class.java)
        ) { _, method, args -> handler(method.name, args.orEmpty()) } as T
    }
}
