package com.wxn.bookparser.parser.pdf

import org.junit.Assert.assertEquals
import org.junit.Test

class PdfTextCleanerTest {

    @Test
    fun `rejoins mid-word line-wrap and inline splits`() {
        val raw = """
            In the Eigh
            teenth century, the Ser
            pent was seen Vom
            iting smoke.
        """.trimIndent()

        val cleaned = PdfTextCleaner.cleanToText(raw)
        assertEquals(
            "In the Eighteenth century, the Serpent was seen Vomiting smoke.",
            cleaned,
        )
    }

    @Test
    fun `rejoins inline glyph-gap split words`() {
        val raw = "The Eigh teenth Ser pent was Vom iting in transla tion."
        val cleaned = PdfTextCleaner.cleanToText(raw)
        assertEquals(
            "The Eighteenth Serpent was Vomiting in translation.",
            cleaned,
        )
    }

    @Test
    fun `does not merge normal English words or section labels`() {
        val raw = "In the dark, her pen fell on Part b and Figure c while PDF viewer stayed open."
        val cleaned = PdfTextCleaner.cleanToText(raw)
        assertEquals(
            "In the dark, her pen fell on Part b and Figure c while PDF viewer stayed open.",
            cleaned,
        )
    }
}
