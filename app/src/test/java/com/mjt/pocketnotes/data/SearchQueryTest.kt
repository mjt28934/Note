package com.mjt.pocketnotes.data

import com.mjt.pocketnotes.data.NotesDatabase.Companion.buildMatchQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryTest {

    @Test
    fun singleWordBecomesPrefixQuery() {
        assertEquals("notes*", buildMatchQuery("notes"))
    }

    @Test
    fun multipleWordsAreAllRequired() {
        assertEquals("meeting* agenda*", buildMatchQuery("meeting agenda"))
    }

    @Test
    fun stripsFtsOperatorsThatWouldThrow() {
        val query = buildMatchQuery("abc:def")
        // Column names and other FTS syntax must not survive verbatim.
        assertTrue(!query.contains("abc:def"))
        assertTrue(query.endsWith("*"))
    }

    @Test
    fun punctuationOnlyInputDoesNotProduceAPrefix() {
        assertEquals("\"\"", buildMatchQuery("\"*:^(){}"))
    }

    @Test
    fun blankInputIsSafe() {
        assertEquals("\"\"", buildMatchQuery("   "))
    }
}

class ModelsTest {

    @Test
    fun previewSkipsHeadingsAndMarkup() {
        val note = Note(title = "T", body = "# Heading\n\n**Real** content here.")
        assertEquals("Real content here.", note.preview)
    }

    @Test
    fun previewRendersCheckboxesAsGlyphs() {
        val note = Note(body = "Pack light.\n- [ ] Bus at 9am\n- [x] Hotel booked")
        val preview = note.preview
        assertTrue(preview, preview.contains("\u2610 Bus at 9am"))
        assertTrue(preview, preview.contains("\u2713 Hotel booked"))
        assertTrue("Raw marker leaked: $preview", !preview.contains("["))
    }

    @Test
    fun previewStripsBulletsAndQuotes() {
        val note = Note(body = "> Remember this\n- milk\n1. eggs")
        assertEquals("Remember this milk eggs", note.preview)
    }

    @Test
    fun wordCountIgnoresPurePunctuation() {
        assertEquals(2, countWords("hello \u2014 world"))
        assertEquals(0, countWords("\u2014 \u00B7 \u00A7"))
    }

    @Test
    fun folderPathWalksParents() {
        val root = Folder(1, "Work")
        val child = Folder(2, "Client A", parentId = 1)
        val all = listOf(root, child)
        assertEquals("Work / Client A", child.path(all))
    }

    @Test
    fun emptyNoteDetection() {
        assertTrue(Note().isEmpty)
        assertTrue(!Note(title = "x").isEmpty)
    }
}
