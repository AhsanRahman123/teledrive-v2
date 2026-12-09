package com.drdisagree.teledrive.desktop.documents.books

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlTextParserTest {

    @Test
    fun headingsParagraphsAndLists() {
        val blocks = HtmlTextParser.parse(
            """
            <html><body>
            <h1>Title One</h1>
            <p>First paragraph.</p>
            <h3>Sub head</h3>
            <ul><li>Apple</li><li>Banana</li></ul>
            <div>Loose text</div>
            </body></html>
            """.trimIndent()
        )
        assertEquals(BookBlock.Heading(1, "Title One"), blocks[0])
        assertEquals(BookBlock.Paragraph("First paragraph."), blocks[1])
        assertEquals(BookBlock.Heading(3, "Sub head"), blocks[2])
        assertEquals(BookBlock.ListItem("Apple"), blocks[3])
        assertEquals(BookBlock.ListItem("Banana"), blocks[4])
        assertEquals(BookBlock.Paragraph("Loose text"), blocks[5])
    }

    @Test
    fun inlineTagsContributeTextOnlyAndBrIsASpace() {
        val blocks = HtmlTextParser.parse(
            "<p>Hello <b>bold</b> and <a href=\"https://x\">linked</a><br>next line</p>"
        )
        assertEquals(listOf(BookBlock.Paragraph("Hello bold and linked next line")), blocks)
    }

    @Test
    fun entitiesAreDecoded() {
        val blocks = HtmlTextParser.parse(
            "<p>Fish &amp; Chips &lt;tag&gt; &quot;q&quot; &#39;s&#39; &#65;&#x42; a&nbsp;b</p>"
        )
        assertEquals(listOf(BookBlock.Paragraph("Fish & Chips <tag> \"q\" 's' AB a b")), blocks)
    }

    @Test
    fun scriptStyleAndHeadAreDropped() {
        val blocks = HtmlTextParser.parse(
            """
            <html><head><title>Hidden</title><style>.a{color:red}</style></head>
            <body><script>var secret = 1;</script><p>Visible</p></body></html>
            """.trimIndent()
        )
        assertEquals(listOf(BookBlock.Paragraph("Visible")), blocks)
    }

    @Test
    fun emptyBlocksAreSkippedAndImagesBecomeRefs() {
        val blocks = HtmlTextParser.parse(
            "<p>   </p><p></p><img src=\"pic/one.png\"><p>Text</p>"
        )
        assertEquals(
            listOf(BookBlock.ImageRef("pic/one.png"), BookBlock.Paragraph("Text")),
            blocks
        )
        assertTrue(HtmlTextParser.parse("").isEmpty())
        assertTrue(HtmlTextParser.parse("<p> </p>").isEmpty())
    }

    @Test
    fun whitespaceCollapses() {
        val blocks = HtmlTextParser.parse("<p>  many\n\n   spaces\t here </p>")
        assertEquals(listOf(BookBlock.Paragraph("many spaces here")), blocks)
    }
}
