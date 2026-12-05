package com.mjt.pocketnotes.ui.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mjt.pocketnotes.data.Folder
import com.mjt.pocketnotes.data.HomeSection
import com.mjt.pocketnotes.data.Note
import com.mjt.pocketnotes.data.NoteLayout
import com.mjt.pocketnotes.data.NotesDatabase
import com.mjt.pocketnotes.data.Preferences
import com.mjt.pocketnotes.data.SortOrder
import com.mjt.pocketnotes.data.TagSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Single owner of screen state and data refresh. All database calls run on IO,
 * and [revision] bumps trigger reloads across screens.
 */
class AppState(
    private val db: NotesDatabase,
    val prefs: Preferences,
    private val scope: CoroutineScope,
    startScreen: Screen = Screen.Home,
) {
    var screen by mutableStateOf(startScreen)
        private set
    val backStack = mutableStateListOf<Screen>()

    var notes by mutableStateOf<List<Note>>(emptyList())
        private set
    var recent by mutableStateOf<List<Note>>(emptyList())
    var folders by mutableStateOf<List<Folder>>(emptyList())
        private set
    var tags by mutableStateOf<List<TagSummary>>(emptyList())
        private set
    var counts by mutableStateOf<Map<String, Int>>(emptyMap())
        private set
    var folderCounts by mutableStateOf<Map<Long, Int>>(emptyMap())
        private set
    var loading by mutableStateOf(true)
        private set

    var section by mutableStateOf(HomeSection.All)
    var query by mutableStateOf("")
    var selection by mutableStateOf<Set<Long>>(emptySet())
        private set
    var searchHistory by mutableStateOf<List<String>>(emptyList())
    private var lastSavedAt by mutableStateOf<Long?>(null)

    var revision by mutableStateOf(0)

    fun navigate(target: Screen) {
        if (target == screen) return
        backStack.add(screen)
        screen = target
    }

    /** Replace the current screen without growing history (e.g. tab switches). */
    fun switchTab(target: Screen) {
        if (target == screen) return
        backStack.clear()
        screen = target
    }

    fun back(): Boolean {
        selection = emptySet()
        return if (backStack.isNotEmpty()) {
            screen = backStack.removeAt(backStack.lastIndex)
            true
        } else if (screen == Screen.Home) {
            false
        } else {
            screen = Screen.Home
            true
        }
    }

    fun refresh() {
        revision++
        reload()
    }

    fun reload() {
        val currentRevision = revision
        scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val list = db.notes(
                    query = query,
                    section = section,
                    sort = prefs.sort,
                    archived = false,
                )
                Loaded(
                    notes = list,
                    recent = db.notes(sort = SortOrder.Edited, limit = 6),
                    folders = db.folders(),
                    tags = db.tags(),
                    counts = db.counts(),
                    folderCounts = db.folderNoteCounts(),
                    history = db.recentSearches(),
                )
            }
            if (currentRevision != revision) return@launch
            notes = loaded.notes
            recent = loaded.recent
            folders = loaded.folders
            tags = loaded.tags
            counts = loaded.counts
            folderCounts = loaded.folderCounts
            searchHistory = loaded.history
            loading = false
        }
    }

    fun loadNotes(
        section: HomeSection,
        query: String = "",
        sort: SortOrder = prefs.sort,
        onResult: (List<Note>) -> Unit,
    ) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { db.notes(query = query, section = section, sort = sort) }
            onResult(result)
        }
    }

    fun loadIn(archived: Boolean = false, trash: Boolean = false, query: String = "", onResult: (List<Note>) -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { db.notes(query = query, trash = trash, archived = archived) }
            onResult(result)
        }
    }

    /** Notes in a single folder, resolved by the database rather than in memory. */
    fun notesInFolder(folderId: Long, onResult: (List<Note>) -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { db.notes(folderId = folderId) }
            onResult(result)
        }
    }

    /** Notes carrying a tag, resolved by the database rather than in memory. */
    fun notesWithTag(tag: String, onResult: (List<Note>) -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { db.notes(tag = tag) }
            onResult(result)
        }
    }

    /** Notes whose reminder is still scheduled. */
    fun notesWithReminders(onResult: (List<Note>) -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                db.notes().filter { db.reminderFor(it.id) != null }
            }
            onResult(result)
        }
    }

    fun note(id: Long, onResult: (Note?) -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) { db.note(id) }
            onResult(result)
        }
    }

    fun save(note: Note, onSaved: (Note) -> Unit = {}) {
        scope.launch {
            val saved = withContext(Dispatchers.IO) { db.save(note) }
            lastSavedAt = saved.updatedAt
            onSaved(saved)
            refresh()
        }
    }

    fun deleteForever(ids: List<Long>) {
        scope.launch {
            withContext(Dispatchers.IO) { db.deleteForever(ids) }
            selection = emptySet()
            refresh()
        }
    }

    fun trash(ids: List<Long>) {
        scope.launch {
            withContext(Dispatchers.IO) { db.trash(ids) }
            selection = emptySet()
            refresh()
        }
    }

    fun restore(ids: List<Long>) {
        scope.launch {
            withContext(Dispatchers.IO) { db.restore(ids) }
            selection = emptySet()
            refresh()
        }
    }

    fun setPinned(id: Long, pinned: Boolean) = toggleFlag(id, "pinned", pinned)
    fun setFavorite(id: Long, favorite: Boolean) = toggleFlag(id, "favorite", favorite)
    fun setArchived(id: Long, archived: Boolean) = toggleFlag(id, "archived", archived)

    /** Bulk pin used by selection mode; keeps one refresh for the whole batch. */
    fun pinAll(ids: List<Long>, pinned: Boolean) {
        scope.launch {
            withContext(Dispatchers.IO) { ids.forEach { db.setFlag(it, "pinned", pinned) } }
            selection = emptySet()
            refresh()
        }
    }

    /** Bulk archive used by selection mode. */
    fun archiveAll(ids: List<Long>, archived: Boolean) {
        scope.launch {
            withContext(Dispatchers.IO) { db.setArchived(ids, archived) }
            selection = emptySet()
            refresh()
        }
    }

    private fun toggleFlag(id: Long, column: String, value: Boolean) {
        scope.launch {
            withContext(Dispatchers.IO) { db.setFlag(id, column, value) }
            refresh()
        }
    }

    fun moveToFolder(ids: List<Long>, folderId: Long?) {
        scope.launch {
            withContext(Dispatchers.IO) { db.moveToFolder(ids, folderId) }
            selection = emptySet()
            refresh()
        }
    }

    fun createFolder(name: String, parentId: Long? = null, onDone: (Folder) -> Unit = {}) {
        scope.launch {
            val folder = withContext(Dispatchers.IO) { db.createFolder(name, parentId) }
            refresh()
            onDone(folder)
        }
    }

    fun deleteFolder(id: Long) {
        scope.launch {
            withContext(Dispatchers.IO) { db.deleteFolder(id) }
            refresh()
            if (screen == Screen.FolderDetail(id)) back()
        }
    }

    fun renameFolder(id: Long, name: String) {
        scope.launch { withContext(Dispatchers.IO) { db.renameFolder(id, name) }; refresh() }
    }

    fun renameTag(from: String, to: String) {
        scope.launch { withContext(Dispatchers.IO) { db.renameTag(from, to) }; refresh() }
    }

    fun deleteTag(tag: String) {
        scope.launch { withContext(Dispatchers.IO) { db.deleteTag(tag) }; refresh() }
    }

    fun recordSearch(text: String) {
        if (text.isBlank()) return
        scope.launch {
            withContext(Dispatchers.IO) { db.recordSearch(text) }
            searchHistory = withContext(Dispatchers.IO) { db.recentSearches() }
        }
    }

    fun clearSearchHistory() {
        scope.launch {
            withContext(Dispatchers.IO) { db.clearSearchHistory() }
            searchHistory = emptyList()
        }
    }

    fun emptyTrash() {
        scope.launch {
            withContext(Dispatchers.IO) { db.emptyTrash() }
            refresh()
        }
    }

    fun toggleSelection(id: Long) {
        selection = if (id in selection) selection - id else selection + id
    }

    fun clearSelection() { selection = emptySet() }

    fun setLayout(layout: NoteLayout) { prefs.updateLayout(layout); refresh() }
    fun setSort(sort: SortOrder) { prefs.updateSort(sort); refresh() }

    fun search(raw: String, scopeFilter: SearchScope, onResult: (List<Note>) -> Unit) {
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                when (scopeFilter) {
                    SearchScope.All -> db.notes(query = raw)
                    SearchScope.Archived -> db.notes(query = raw, archived = true)
                    SearchScope.Trash -> db.notes(query = raw, trash = true)
                }
            }
            onResult(result)
        }
    }

    fun exportText(): String = notes.joinToString("\n\n") { note ->
        buildString {
            append("# ").append(note.title.ifBlank { "Untitled" }).append('\n')
            append(note.body)
        }
    }

    private data class Loaded(
        val notes: List<Note>,
        val recent: List<Note>,
        val folders: List<Folder>,
        val tags: List<TagSummary>,
        val counts: Map<String, Int>,
        val folderCounts: Map<Long, Int>,
        val history: List<String>,
    )
}

enum class SearchScope(val label: String) {
    All("All notes"),
    Archived("Archived"),
    Trash("Trash"),
}
