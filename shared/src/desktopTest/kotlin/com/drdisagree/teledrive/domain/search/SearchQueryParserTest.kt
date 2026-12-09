package com.drdisagree.teledrive.domain.search

import com.drdisagree.teledrive.domain.model.FileCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryParserTest {

    @Test
    fun `plain words stay free text`() {
        val parsed = SearchQueryParser.parse("birthday video 2024")
        assertEquals("birthday video 2024", parsed.text)
        assertTrue(parsed.tokens.isEmpty())
    }

    @Test
    fun `type and ext tokens leave the text`() {
        val parsed = SearchQueryParser.parse("type:video ext:mkv holiday")
        assertEquals(FileCategory.VIDEO, parsed.category)
        assertEquals("mkv", parsed.extension)
        assertEquals("holiday", parsed.text)
        assertEquals(2, parsed.tokens.size)
    }

    @Test
    fun `size tokens parse units and comparators`() {
        assertEquals(10L * 1024 * 1024, SearchQueryParser.parse("size:>10MB").minSizeBytes)
        assertEquals(2L * 1024 * 1024 * 1024, SearchQueryParser.parse("size:<2GB").maxSizeBytes)
        assertEquals(500L * 1024, SearchQueryParser.parse("size:500KB").minSizeBytes)
        // A bare number means megabytes.
        assertEquals(25L * 1024 * 1024, SearchQueryParser.parse("size:25").minSizeBytes)
    }

    @Test
    fun `dm tokens bound the period`() {
        val year = SearchQueryParser.parse("dm:2026")
        // 2026-01-01 .. 2027-01-01 in epoch millis (UTC days from civil).
        assertEquals(1767225600000L, year.modifiedAfter)
        assertEquals(1798761600000L, year.modifiedBefore)

        val after = SearchQueryParser.parse("dm:>2026-03")
        assertEquals(1775001600000L, after.modifiedAfter) // 2026-04-01
        assertNull(after.modifiedBefore)

        val day = SearchQueryParser.parse("dm:2026-03-14")
        assertEquals(1773446400000L, day.modifiedAfter)
        assertEquals(1773532800000L, day.modifiedBefore)
    }

    @Test
    fun `file folder and content tokens are kept apart`() {
        val parsed = SearchQueryParser.parse(
            "folder:Trips file:\"packing list\" content:passport content:visa"
        )
        assertEquals("Trips", parsed.folderName)
        assertEquals("packing list", parsed.fileName)
        assertEquals(listOf("passport", "visa"), parsed.contentTerms)
        assertEquals("", parsed.text)
    }

    @Test
    fun `an unrecognised token is not swallowed`() {
        val parsed = SearchQueryParser.parse("type:banana hello")
        assertNull(parsed.category)
        assertEquals("type:banana hello", parsed.text)
    }

    @Test
    fun `quoted phrases survive as one text piece`() {
        val parsed = SearchQueryParser.parse("\"exact phrase\" type:audio")
        assertEquals("exact phrase", parsed.text)
        assertEquals(FileCategory.AUDIO, parsed.category)
    }
}

class FuzzyMatcherTest {

    @Test
    fun `contains beats subsequence and misses score zero`() {
        assertTrue(FuzzyMatcher.score("report", "annual report 2026.pdf") > 0)
        assertTrue(
            FuzzyMatcher.score("report", "annual report.pdf") >
                    FuzzyMatcher.score("report", "r-e-p-o-r-t.txt")
        )
        assertEquals(0, FuzzyMatcher.score("report", "invoice.pdf"))
        assertEquals(0, FuzzyMatcher.score("", "anything"))
    }

    @Test
    fun `subsequence matches initials`() {
        assertTrue(FuzzyMatcher.matches("fb", "FooBar.txt"))
        assertTrue(FuzzyMatcher.matches("IMG2026", "IMG_2026_01.jpg"))
    }
}
