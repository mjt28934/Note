package com.mjt.pocketnotes.data

data class Note(
    val id: Long = 0,
    val title: String = "",
    val body: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val pinned: Boolean = false,
    val favorite: Boolean = false,
    val archived: Boolean = false,
    val trashedAt: Long? = null,
    val folderId: Long? = null,
    val tags: List<String> = emptyList(),
) {
    val isTrashed: Boolean get() = trashedAt != null
    val isEmpty: Boolean get() = title.isBlank() && body.isBlank()

    /**
     * Plain-text preview: Markdown syntax is stripped and checkboxes become
     * glyphs so list cards never show raw "- [x]".
     */
    val preview: String
        get() = body.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { line ->
                val item = ChecklistMarker.find(line)
                if (item == null) {
                    line
                } else {
                    val checked = item.groupValues[1].equals("x", true)
                    (if (checked) "\u2713 " else "\u2610 ") + item.groupValues[2]
                }
            }
            .map { line ->
                line.removePrefix("> ")
                    .replace(NumberedMarker, "")
                    .removePrefix("- ")
                    .removePrefix("* ")
                    .removePrefix("+ ")
                    .removePrefix("---")
                    .removePrefix("***")
            }
            .joinToString(" ")
            .replace(Regex("""[`*_~\[\]()#|]"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

    val wordCount: Int get() = countWords(title + "\n" + body)

    private companion object {
        val ChecklistMarker = Regex("""^\s*[-*+]\s+\[( |x|X)]\s+(.*)$""")
        val NumberedMarker = Regex("""^\d{1,3}[.)]\s+""")
    }
}

data class Folder(
    val id: Long = 0,
    val name: String,
    val parentId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun path(all: List<Folder>): String {
        val byId = all.associateBy { it.id }
        val parts = mutableListOf<String>()
        var current: Folder? = this
        var guard = 0
        while (current != null && guard++ < 16) {
            parts.add(0, current.name)
            current = current.parentId?.let { byId[it] }
        }
        return parts.joinToString(" / ")
    }
}

data class TagSummary(val name: String, val count: Int)

data class Reminder(
    val noteId: Long,
    val triggerAt: Long,
    val noteTitle: String,
)

enum class SortOrder(val label: String) {
    Edited("Recently edited"),
    Created("Recently created"),
    Title("Alphabetical"),
    Oldest("Oldest first"),
}

enum class NoteLayout(val label: String) {
    Grid("Grid"),
    List("List"),
    Compact("Compact"),
}

/** Section shown on the home screen when browsing. */
enum class HomeSection(val label: String) {
    All("All"),
    Pinned("Pinned"),
    Favorites("Favorites"),
    Folders("Folders"),
}

fun countWords(text: String): Int =
    text.split(Regex("""\s+""")).count { token -> token.any { it.isLetterOrDigit() } }
