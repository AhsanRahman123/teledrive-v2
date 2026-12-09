package com.drdisagree.teledrive.desktop.documents.books

/** One chapter of a parsed book: a title plus its reflowable blocks. */
data class BookChapter(
    val title: String,
    val blocks: List<BookBlock>
)

/** A whole parsed book (EPUB / FB2), ready for the reading surface. */
data class ParsedBook(
    val title: String?,
    val author: String?,
    val chapters: List<BookChapter>
)
