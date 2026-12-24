package com.drdisagree.teledrive.data.local

import com.drdisagree.teledrive.domain.model.FileQuerySpec
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Slice A 2026-12-24: Files kind counts are one SQL aggregate, and
 * count queries never carry the page ORDER BY (section CPU report).
 */
class KindCountsQueryTest {

    @Test
    fun `kind counts aggregate in SQL grouped by kind inputs`() {
        val sql = FileQueryBuilder.buildKindCounts(FileQuerySpec()).sql
        assertTrue(sql, sql.contains("GROUP BY"))
        assertTrue(sql, sql.contains("COUNT(*)"))
        assertFalse(sql, sql.contains("ORDER BY"))
    }

    @Test
    fun `count query has no order by`() {
        val sql = FileQueryBuilder.buildCount(FileQuerySpec()).sql
        assertTrue(sql, sql.contains("COUNT(*)"))
        assertFalse(sql, sql.contains("ORDER BY"))
    }
}
