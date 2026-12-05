package com.mjt.pocketnotes.markdown

/**
 * A deliberately small, predictable Markdown subset for notes. Pure Kotlin so it
 * can be unit tested without Android. Supports headings, lists, checklists,
 * quotes, code fences, rules and inline bold/italic/strike/code/highlight/links.
 */
sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Bullet(val text: String, val marker: String = "\u2022") : MdBlock
    data class Checklist(val text: String, val checked: Boolean, val index: Int) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val language: String, val code: String) : MdBlock
    data object Rule : MdBlock
}

data class MdDocument(val blocks: List<MdBlock>) {
    val isEmpty: Boolean get() = blocks.isEmpty()
}

/** A styled run of text produced from inline markup. */
data class InlineRun(
    val text: String,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val strike: Boolean = false,
    val code: Boolean = false,
    val highlight: Boolean = false,
    val link: String? = null,
)

object Markdown {

    private val heading = Regex("""^(#{1,4})\s+(.*)$""")
    private val bullet = Regex("""^\s*[-*+]\s+(.*)$""")
    private val checklist = Regex("""^\s*[-*+]\s+\[( |x|X)\]\s+(.*)$""")
    private val numbered = Regex("""^\s*(\d{1,3})[.)]\s+(.*)$""")
    private val quote = Regex("""^\s*>\s?(.*)$""")
    private val rule = Regex("""^\s*([-*_])\s*(\1\s*){2,}$""")

    fun parse(source: String): MdDocument {
        val blocks = mutableListOf<MdBlock>()
        val lines = source.split("\n")
        var i = 0
        var checklistIndex = 0
        while (i < lines.size) {
            val line = lines[i]
            when {
                line.trimStart().startsWith("```") -> {
                    val language = line.trim().removePrefix("```").trim()
                    val code = StringBuilder()
                    i++
                    while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                        code.append(lines[i]).append('\n')
                        i++
                    }
                    blocks += MdBlock.Code(language, code.toString().trimEnd())
                }
                line.isBlank() -> Unit
                rule.matches(line) -> blocks += MdBlock.Rule
                heading.matches(line) -> {
                    val m = heading.find(line)!!
                    blocks += MdBlock.Heading(m.groupValues[1].length, m.groupValues[2].trim())
                }
                checklist.matches(line) -> {
                    val m = checklist.find(line)!!
                    blocks += MdBlock.Checklist(m.groupValues[2].trim(), m.groupValues[1].equals("x", true), checklistIndex++)
                }
                bullet.matches(line) -> blocks += MdBlock.Bullet(bullet.find(line)!!.groupValues[1].trim())
                numbered.matches(line) -> blocks += MdBlock.Bullet(numbered.find(line)!!.groupValues[2].trim(), numbered.find(line)!!.groupValues[1])
                quote.matches(line) -> blocks += MdBlock.Quote(quote.find(line)!!.groupValues[1].trim())
                else -> {
                    // Merge consecutive plain lines into one paragraph.
                    val text = StringBuilder(line.trim())
                    while (i + 1 < lines.size &&
                        lines[i + 1].isNotBlank() &&
                        !isBlockStart(lines[i + 1])
                    ) {
                        i++
                        text.append(' ').append(lines[i].trim())
                    }
                    blocks += MdBlock.Paragraph(text.toString())
                }
            }
            i++
        }
        return MdDocument(blocks)
    }

    fun isBlockStart(line: String): Boolean =
        heading.matches(line) || bullet.matches(line) || numbered.matches(line) ||
            quote.matches(line) || rule.matches(line) || line.trimStart().startsWith("```")

    /** Toggles a checklist item at [index] (0-based, among checklist items). */
    fun toggleChecklist(source: String, index: Int): String {
        var seen = -1
        val lines = source.split("\n").toMutableList()
        for ((lineIndex, line) in lines.withIndex()) {
            if (checklist.matches(line)) {
                seen++
                if (seen == index) {
                    val m = checklist.find(line)!!
                    val checked = m.groupValues[1].equals("x", true)
                    val indent = line.takeWhile { it == ' ' }
                    lines[lineIndex] = "$indent- [${if (checked) " " else "x"}] ${m.groupValues[2]}"
                    return lines.joinToString("\n")
                }
            }
        }
        return source
    }

    fun checkedCount(source: String): Pair<Int, Int> {
        var total = 0
        var done = 0
        source.lineSequence().forEach { line ->
            if (checklist.matches(line)) {
                total++
                if (checklist.find(line)!!.groupValues[1].equals("x", true)) done++
            }
        }
        return done to total
    }

    /**
     * Parses inline markup into styled runs. Unterminated markers are left as
     * literal text so half-typed notes never lose characters.
     */
    fun inline(text: String): List<InlineRun> {
        val runs = mutableListOf<InlineRun>()
        val buffer = StringBuilder()
        fun flush() {
            if (buffer.isNotEmpty()) {
                runs += InlineRun(buffer.toString())
                buffer.clear()
            }
        }
        var i = 0
        while (i < text.length) {
            when {
                text.startsWith("**", i) -> {
                    val end = text.indexOf("**", i + 2)
                    if (end > i + 2 && !text[i + 2].isWhitespace() && !text[end - 1].isWhitespace()) {
                        flush()
                        runs += InlineRun(text.substring(i + 2, end), bold = true)
                        i = end + 2
                    } else { buffer.append("**"); i += 2 }
                }
                text.startsWith("~~", i) -> {
                    val end = text.indexOf("~~", i + 2)
                    if (end > i + 2 && !text[i + 2].isWhitespace() && !text[end - 1].isWhitespace()) {
                        flush()
                        runs += InlineRun(text.substring(i + 2, end), strike = true)
                        i = end + 2
                    } else { buffer.append("~~"); i += 2 }
                }
                text.startsWith("==", i) -> {
                    val end = text.indexOf("==", i + 2)
                    if (end > i + 2 && !text[i + 2].isWhitespace() && !text[end - 1].isWhitespace()) {
                        flush()
                        runs += InlineRun(text.substring(i + 2, end), highlight = true)
                        i = end + 2
                    } else { buffer.append("=="); i += 2 }
                }
                text.startsWith("`", i) -> {
                    val end = text.indexOf('`', i + 1)
                    if (end > i + 1) {
                        flush()
                        runs += InlineRun(text.substring(i + 1, end), code = true)
                        i = end + 1
                    } else { buffer.append('`'); i++ }
                }
                text.startsWith("[", i) -> {
                    val close = text.indexOf("](", i)
                    val end = if (close > 0) text.indexOf(')', close) else -1
                    if (close > i + 1 && end > close + 1) {
                        flush()
                        val label = text.substring(i + 1, close)
                        val url = text.substring(close + 2, end)
                        runs += InlineRun(label, link = url)
                        i = end + 1
                    } else { buffer.append('['); i++ }
                }
                text.startsWith("*", i) || text.startsWith("_", i) -> {
                    val marker = text[i]
                    // Emphasis markers must hug their text, close, and for `_`
                    // must not sit inside a word (snake_case stays literal).
                    val insideWord = marker == '_' && i > 0 && text[i - 1].isLetterOrDigit()
                    val openerOk = !insideWord && i + 1 < text.length && !text[i + 1].isWhitespace()
                    val end = if (openerOk) text.indexOf(marker, i + 1) else -1
                    val closerInsideWord = marker == '_' && end > 0 && end + 1 < text.length && text[end + 1].isLetterOrDigit()
                    val closerOk = end > i + 1 && !text[end - 1].isWhitespace() && !closerInsideWord
                    if (openerOk && closerOk) {
                        flush()
                        runs += InlineRun(text.substring(i + 1, end), italic = true)
                        i = end + 1
                    } else { buffer.append(marker); i++ }
                }
                else -> { buffer.append(text[i]); i++ }
            }
        }
        flush()
        return runs
    }

    /** Plain text with all markup removed, for previews and sharing. */
    fun plain(source: String): String =
        parse(source).blocks.joinToString("\n") { block ->
            when (block) {
                is MdBlock.Heading -> inline(block.text).joinToString("") { it.text }
                is MdBlock.Paragraph -> inline(block.text).joinToString("") { it.text }
                is MdBlock.Bullet -> inline(block.text).joinToString("") { it.text }
                is MdBlock.Checklist ->
                    (if (block.checked) "\u2713 " else "\u2610 ") + inline(block.text).joinToString("") { it.text }
                is MdBlock.Quote -> inline(block.text).joinToString("") { it.text }
                is MdBlock.Code -> block.code
                MdBlock.Rule -> ""
            }
        }

    /** Wraps the given selection (or inserts markers) for toolbar actions. */
    fun wrap(text: String, start: Int, end: Int, prefix: String, suffix: String = prefix): Pair<String, IntRange> {
        val safeStart = start.coerceIn(0, text.length)
        val safeEnd = end.coerceIn(safeStart, text.length)
        val selected = text.substring(safeStart, safeEnd)
        val replaced = text.replaceRange(safeStart, safeEnd, prefix + selected + suffix)
        val cursor = safeStart + prefix.length + selected.length
        return replaced to (if (selected.isEmpty()) safeStart + prefix.length else cursor)..cursor
    }

    /** Prefixes each selected line, e.g. for headings, quotes and lists. */
    fun prefixLines(text: String, start: Int, end: Int, marker: String): Pair<String, Int> {
        val lineStart = text.lastIndexOf('\n', (start - 1).coerceAtLeast(0)).let { if (it == -1) 0 else it + 1 }
        val slice = text.substring(lineStart, end.coerceAtLeast(lineStart))
        val updated = slice.split("\n").joinToString("\n") { line ->
            if (line.startsWith(marker)) line else marker + line
        }
        return text.replaceRange(lineStart, end.coerceAtLeast(lineStart), updated) to (lineStart + updated.length)
    }

    fun readingMinutes(words: Int): Int = maxOf(1, (words / 200f).let { if (it < 1f) 1 else Math.round(it) })
}
