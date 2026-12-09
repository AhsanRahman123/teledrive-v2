package com.drdisagree.teledrive.data.local

import com.drdisagree.teledrive.data.local.entity.ItemTagEntity
import com.drdisagree.teledrive.data.local.entity.TagColourEntity
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** Migration 20 -> 21 (colour tags, spec §3.6): the two tag tables arrive empty and usable. */
class ColourTagMigrationTest {

    @Test
    fun `version 20 database upgrades with the tag tables in place`() = runBlocking {
        val file = File.createTempFile("teledrive-v20", ".db")
        file.delete()
        createLegacyDatabase(file, version = 20)

        val database = openMigrated(file)
        try {
            val dao = database.itemTagDao()
            dao.upsertTag(ItemTagEntity("FILE", "f1", "red", 1L))
            dao.upsertColourName(TagColourEntity("red", "Urgent"))
            assertEquals(listOf("f1"), dao.allTags().map { it.itemId })
        } finally {
            database.close()
            file.delete()
        }
    }
}
