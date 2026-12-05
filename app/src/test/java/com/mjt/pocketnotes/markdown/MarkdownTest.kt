package com.mjt.pocketnotes.markdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownTest {

    @Test
    fun headingsAndParagraphs() {
        val doc = Markdown.parse("# Title\n\nSome body text.")
        assertEquals(2, doc.blocks.size)
        assertEquals(MdBlock.Heading(1, "Title"), doc.blocks[0])
        assertEquals(MdBlock.Paragraph("Some body text."), doc.blocks[1])
    }

    @Test
    fun joinedPlainLinesBecomeOneParagraph() {
        val doc = Markdown.parse("line one\nline two")
        assertEquals(1, doc.blocks.size)
        assertEquals(MdBlock.Paragraph("line one line two"), doc.blocks[0])
    }

    @Test
    fun checklistParsingAndToggle() {
        val source = "- [ ] first\n- [x] second"
        val doc = Markdown.parse(source)
        assertEquals(2, doc.blocks.count { it is MdBlock.Checklist })
        assertEquals(1 to 2, Markdown.checkedCount(source))

        val toggled = Markdown.toggleChecklist(source, 0)
        assertEquals(2 to 2, Markdown.checkedCount(toggled))
        assertTrue(toggled.startsWith("- [x] first"))
        assertTrue(toggled.contains("- [x] second"))

        val untoggled = Markdown.toggleChecklist(source, 1)
        assertEquals(0 to 2, Markdown.checkedCount(untoggled))
        assertTrue(untoggled.contains("- [ ] second"))
    }

    @Test
    fun numberedAndBulletListsKeepMarkers() {
        val doc = Markdown.parse("1. one\n- two")
        assertEquals(MdBlock.Bullet("one", "1"), doc.blocks[0])
        assertEquals(MdBlock.Bullet("two", "\u2022"), doc.blocks[1])
    }

    @Test
    fun codeFenceIsVerbatim() {
        val doc = Markdown.parse("```kotlin\nval x = 1\n```")
        val code = doc.blocks.single() as MdBlock.Code
        assertEquals("kotlin", code.language)
        assertEquals("val x = 1", code.code)
    }

    @Test
    fun ruleAndQuote() {
        val doc = Markdown.parse("---\n> quoted")
        assertEquals(MdBlock.Rule, doc.blocks[0])
        assertEquals(MdBlock.Quote("quoted"), doc.blocks[1])
    }

    @Test
    fun inlineFormattingRuns() {
        val runs = Markdown.inline("a **bold** and *italic* and `code`")
        assertTrue(runs.any { it.text == "bold" && it.bold })
        assertTrue(runs.any { it.text == "italic" && it.italic })
        assertTrue(runs.any { it.text == "code" && it.code })
    }

    @Test
    fun unterminatedMarkersStayLiteral() {
        val runs = Markdown.inline("2 * 3 = 6 and **unclosed")
        val joined = runs.joinToString("") { it.text }
        assertTrue(joined.contains("2 * 3 = 6"))
        assertTrue(joined.contains("**unclosed"))
    }

    @Test
    fun italicsDoNotEatWordCharacters() {
        val runs = Markdown.inline("snake_case_name")
        assertEquals("snake_case_name", runs.joinToString("") { it.text })
    }

    @Test
    fun wrapAddsMarkersAroundSelection() {
        val (text, range) = Markdown.wrap("hello world", 6, 11, "**")
        assertEquals("hello **world**", text)
        assertEquals(13, range.first)
    }

    @Test
    fun prefixLinesIsIdempotent() {
        val (first, _) = Markdown.prefixLines("a\nb", 0, 3, "- ")
        assertEquals("- a\n- b", first)
        val (second, _) = Markdown.prefixLines(first, 0, first.length, "- ")
        assertEquals("- a\n- b", second)
    }

    @Test
    fun plainStripsMarkup() {
        val plain = Markdown.plain("# Title\n- [x] done\n**bold** text")
        assertTrue(plain.contains("Title"))
        assertTrue(plain.contains("\u2713 done"))
        assertTrue("Inline markers survived: $plain", !plain.contains("**"))
    }

    @Test
    fun readingTimeIsAtLeastOneMinute() {
        assertEquals(1, Markdown.readingMinutes(0))
        assertEquals(1, Markdown.readingMinutes(120))
        assertEquals(2, Markdown.readingMinutes(400))
    }
}
