package com.drdisagree.teledrive.data.local

import com.drdisagree.teledrive.domain.model.FileQuerySpec
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gallery "No thumbnail" / "With thumbnail" filters (#28). */
class FileQueryBuilderThumbnailTest {

    @Test
    fun `no thumbnail filter excludes files with a thumbnail row`() {
        val sql = FileQueryBuilder.build(
            FileQuerySpec(missingThumbnailOnly = true)
        ).sql
        assertTrue(sql, sql.contains("id NOT IN (SELECT fileId FROM thumbnails)"))
    }

    @Test
    fun `with thumbnail filter keeps only files with a thumbnail row`() {
        val sql = FileQueryBuilder.build(
            FileQuerySpec(withThumbnailOnly = true)
        ).sql
        assertTrue(sql, sql.contains("id IN (SELECT fileId FROM thumbnails)"))
        assertFalse(sql, sql.contains("NOT IN (SELECT fileId FROM thumbnails)"))
    }

    @Test
    fun `no thumbnail clause when neither filter is on`() {
        val sql = FileQueryBuilder.build(FileQuerySpec()).sql
        assertFalse(sql, sql.contains("FROM thumbnails"))
    }
}
