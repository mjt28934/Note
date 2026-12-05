package com.mjt.pocketnotes.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Local-first SQLite storage. Version 2 adds folders, tags, favorites, archive,
 * trash and a full-text search index. The migration keeps existing notes.
 */
class NotesDatabase(context: Context) :
    SQLiteOpenHelper(context, "pocket-notes.db", null, VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE notes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                body TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                pinned INTEGER NOT NULL DEFAULT 0,
                favorite INTEGER NOT NULL DEFAULT 0,
                archived INTEGER NOT NULL DEFAULT 0,
                trashed_at INTEGER,
                folder_id INTEGER
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE folders (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                parent_id INTEGER,
                created_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE TABLE note_tags (note_id INTEGER NOT NULL, tag TEXT NOT NULL, PRIMARY KEY (note_id, tag))")
        db.execSQL("CREATE INDEX idx_note_tags_tag ON note_tags(tag)")
        db.execSQL(
            """
            CREATE VIRTUAL TABLE notes_fts USING fts4(
                title, body, tokenize=unicode61
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE reminders (
                note_id INTEGER PRIMARY KEY,
                trigger_at INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE TABLE search_history (query TEXT PRIMARY KEY, used_at INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v1 -> v2: preserve the original table, then rebuild it with the richer schema.
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE notes RENAME TO notes_v1")
            db.execSQL(
                """
                CREATE TABLE notes (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    title TEXT NOT NULL,
                    body TEXT NOT NULL,
                    created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL,
                    pinned INTEGER NOT NULL DEFAULT 0,
                    favorite INTEGER NOT NULL DEFAULT 0,
                    archived INTEGER NOT NULL DEFAULT 0,
                    trashed_at INTEGER,
                    folder_id INTEGER
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO notes (id, title, body, created_at, updated_at, pinned)
                SELECT id, title, body, updated_at, updated_at, pinned FROM notes_v1
                """.trimIndent(),
            )
            db.execSQL("DROP TABLE notes_v1")
            db.execSQL(
                """
                CREATE TABLE folders (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    parent_id INTEGER,
                    created_at INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE TABLE note_tags (note_id INTEGER NOT NULL, tag TEXT NOT NULL, PRIMARY KEY (note_id, tag))")
            db.execSQL("CREATE INDEX idx_note_tags_tag ON note_tags(tag)")
            db.execSQL(
                """
                CREATE VIRTUAL TABLE notes_fts USING fts4(
                    title, body, tokenize=unicode61
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE reminders (
                    note_id INTEGER PRIMARY KEY,
                    trigger_at INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL("CREATE TABLE search_history (query TEXT PRIMARY KEY, used_at INTEGER NOT NULL)")
            db.execSQL("INSERT INTO notes_fts(notes_fts) VALUES('rebuild')")
        }
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        backfillSearchIndex(db)
    }

    /**
     * Notes imported or created before full-text existed have no search rows.
     * Docid is the note id, so a single set-based insert fills every gap.
     */
    private fun backfillSearchIndex(db: SQLiteDatabase) {
        db.execSQL(
            """
            INSERT INTO notes_fts(docid, title, body)
            SELECT id, title, body FROM notes WHERE id NOT IN (SELECT docid FROM notes_fts)
            """.trimIndent(),
        )
    }

    // ---------------------------------------------------------------- queries

    private val noteColumns =
        "n.id, n.title, n.body, n.created_at, n.updated_at, n.pinned, n.favorite, n.archived, n.trashed_at, n.folder_id"

    fun notes(
        query: String = "",
        section: HomeSection? = null,
        sort: SortOrder = SortOrder.Edited,
        folderId: Long? = null,
        tag: String? = null,
        trash: Boolean = false,
        archived: Boolean = false,
        limit: Int? = null,
    ): List<Note> {
        val where = mutableListOf<String>()
        val args = mutableListOf<String>()

        if (trash) {
            where += "n.trashed_at IS NOT NULL"
        } else {
            where += "n.trashed_at IS NULL"
            where += "n.archived = ${if (archived) 1 else 0}"
        }
        when (section) {
            HomeSection.Pinned -> where += "n.pinned = 1"
            HomeSection.Favorites -> where += "n.favorite = 1"
            else -> Unit
        }
        folderId?.let { where += "n.folder_id = ?"; args += it.toString() }
        tag?.let {
            where += "n.id IN (SELECT note_id FROM note_tags WHERE tag = ?)"
            args += it
        }

        val cleaned = query.trim()
        val from: String
        if (cleaned.isNotEmpty()) {
            from = "notes n JOIN notes_fts f ON f.docid = n.id"
            // FTS4 requires the virtual table name here; an alias is rejected.
            where += "notes_fts MATCH ?"
            args += buildMatchQuery(cleaned)
        } else {
            from = "notes n"
        }

        val order = when (sort) {
            SortOrder.Edited -> "n.pinned DESC, n.updated_at DESC"
            SortOrder.Created -> "n.pinned DESC, n.created_at DESC"
            SortOrder.Title -> "n.pinned DESC, n.title COLLATE NOCASE ASC"
            SortOrder.Oldest -> "n.pinned DESC, n.created_at ASC"
        }
        val sql = buildString {
            append("SELECT $noteColumns FROM $from")
            if (where.isNotEmpty()) append(" WHERE ").append(where.joinToString(" AND "))
            append(" ORDER BY ").append(order)
            limit?.let { append(" LIMIT ").append(it) }
        }
        return readableDatabase.rawQuery(sql, args.toTypedArray()).use { readNotes(it) }
    }

    fun note(id: Long): Note? =
        readableDatabase.rawQuery("SELECT $noteColumns FROM notes n WHERE n.id = ?", arrayOf(id.toString()))
            .use { if (it.moveToFirst()) readNotes(it).firstOrNull() else null }

    fun save(note: Note): Note {
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("title", note.title.trim())
            put("body", note.body)
            put("updated_at", now)
            put("pinned", if (note.pinned) 1 else 0)
            put("favorite", if (note.favorite) 1 else 0)
            put("archived", if (note.archived) 1 else 0)
            if (note.trashedAt == null) putNull("trashed_at") else put("trashed_at", note.trashedAt)
            if (note.folderId == null) putNull("folder_id") else put("folder_id", note.folderId)
        }
        val id: Long
        if (note.id == 0L) {
            values.put("created_at", now)
            id = writableDatabase.insert("notes", null, values)
        } else {
            id = note.id
            writableDatabase.update("notes", values, "id = ?", arrayOf(id.toString()))
        }
        replaceTags(id, note.tags)
        syncFts(id, note.title.trim(), note.body)
        return note.copy(id = id, title = note.title.trim(), updatedAt = now)
    }

    private fun replaceTags(noteId: Long, tags: List<String>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("note_tags", "note_id = ?", arrayOf(noteId.toString()))
            tags.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().forEach { tag ->
                db.insertWithOnConflict(
                    "note_tags", null,
                    ContentValues().apply { put("note_id", noteId); put("tag", tag) },
                    SQLiteDatabase.CONFLICT_IGNORE,
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun syncFts(noteId: Long, title: String, body: String) {
        // FTS4 has no upsert, so replace the row to avoid duplicate hits.
        writableDatabase.execSQL("DELETE FROM notes_fts WHERE docid = ?", arrayOf<Any>(noteId))
        writableDatabase.execSQL("INSERT INTO notes_fts(docid, title, body) VALUES(?, ?, ?)", arrayOf<Any>(noteId, title, body))
    }

    fun setFlag(id: Long, column: String, value: Boolean) {
        writableDatabase.execSQL("UPDATE notes SET $column = ? WHERE id = ?", arrayOf(if (value) 1 else 0, id))
    }

    fun trash(ids: List<Long>) {
        val now = System.currentTimeMillis()
        writableDatabase.beginTransaction()
        try {
            ids.forEach { writableDatabase.execSQL("UPDATE notes SET trashed_at = ? WHERE id = ?", arrayOf(now, it)) }
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun restore(ids: List<Long>) {
        ids.forEach { writableDatabase.execSQL("UPDATE notes SET trashed_at = NULL WHERE id = ?", arrayOf(it)) }
    }

    fun deleteForever(ids: List<Long>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            ids.forEach { id ->
                db.delete("notes_fts", "docid = ?", arrayOf(id.toString()))
                db.delete("note_tags", "note_id = ?", arrayOf(id.toString()))
                db.delete("reminders", "note_id = ?", arrayOf(id.toString()))
                db.delete("notes", "id = ?", arrayOf(id.toString()))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun emptyTrash() {
        val ids = readableDatabase.rawQuery("SELECT id FROM notes WHERE trashed_at IS NOT NULL", null).use { c ->
            buildList { while (c.moveToNext()) add(c.getLong(0)) }
        }
        deleteForever(ids)
    }

    fun moveToFolder(ids: List<Long>, folderId: Long?) {
        ids.forEach {
            writableDatabase.execSQL(
                "UPDATE notes SET folder_id = ? WHERE id = ?",
                arrayOf<Any?>(folderId, it),
            )
        }
    }

    fun setArchived(ids: List<Long>, archived: Boolean) {
        ids.forEach { setFlag(it, "archived", archived) }
    }

    fun counts(): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        fun one(key: String, sql: String) {
            readableDatabase.rawQuery(sql, null).use { if (it.moveToFirst()) result[key] = it.getInt(0) }
        }
        one("all", "SELECT COUNT(*) FROM notes WHERE trashed_at IS NULL AND archived = 0")
        one("pinned", "SELECT COUNT(*) FROM notes WHERE trashed_at IS NULL AND archived = 0 AND pinned = 1")
        one("favorites", "SELECT COUNT(*) FROM notes WHERE trashed_at IS NULL AND archived = 0 AND favorite = 1")
        one("archived", "SELECT COUNT(*) FROM notes WHERE trashed_at IS NULL AND archived = 1")
        one("trash", "SELECT COUNT(*) FROM notes WHERE trashed_at IS NOT NULL")
        one("words", "SELECT COALESCE(SUM(LENGTH(TRIM(body)) - LENGTH(REPLACE(TRIM(body), ' ', '')) + 1), 0) FROM notes WHERE trashed_at IS NULL AND LENGTH(TRIM(body)) > 0")
        return result
    }

    // --------------------------------------------------------------- folders

    fun folders(): List<Folder> =
        readableDatabase.rawQuery("SELECT id, name, parent_id, created_at FROM folders ORDER BY name COLLATE NOCASE", null)
            .use { c ->
                buildList {
                    while (c.moveToNext()) {
                        add(Folder(c.getLong(0), c.getString(1), if (c.isNull(2)) null else c.getLong(2), c.getLong(3)))
                    }
                }
            }

    fun createFolder(name: String, parentId: Long?): Folder {
        val values = ContentValues().apply {
            put("name", name.trim())
            if (parentId == null) putNull("parent_id") else put("parent_id", parentId)
            put("created_at", System.currentTimeMillis())
        }
        val id = writableDatabase.insert("folders", null, values)
        return Folder(id, name.trim(), parentId)
    }

    fun renameFolder(id: Long, name: String) {
        writableDatabase.execSQL("UPDATE folders SET name = ? WHERE id = ?", arrayOf<Any>(name.trim(), id))
    }

    fun deleteFolder(id: Long) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.execSQL("UPDATE notes SET folder_id = NULL WHERE folder_id = ?", arrayOf(id))
            writableDatabase.execSQL("UPDATE folders SET parent_id = NULL WHERE parent_id = ?", arrayOf(id))
            writableDatabase.delete("folders", "id = ?", arrayOf(id.toString()))
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun folderNoteCounts(): Map<Long, Int> {
        val map = mutableMapOf<Long, Int>()
        readableDatabase
            .rawQuery("SELECT folder_id, COUNT(*) FROM notes WHERE folder_id IS NOT NULL AND trashed_at IS NULL AND archived = 0 GROUP BY folder_id", null)
            .use { c -> while (c.moveToNext()) map[c.getLong(0)] = c.getInt(1) }
        return map
    }

    // ------------------------------------------------------------------ tags

    fun tags(): List<TagSummary> =
        readableDatabase.rawQuery(
            """
            SELECT t.tag, COUNT(*) FROM note_tags t
            JOIN notes n ON n.id = t.note_id
            WHERE n.trashed_at IS NULL AND n.archived = 0
            GROUP BY t.tag ORDER BY COUNT(*) DESC, t.tag ASC
            """.trimIndent(),
            null,
        ).use { c -> buildList { while (c.moveToNext()) add(TagSummary(c.getString(0), c.getInt(1))) } }

    fun renameTag(from: String, to: String) {
        val clean = to.trim().lowercase()
        if (clean.isEmpty() || clean == from) return
        writableDatabase.execSQL(
            "UPDATE OR IGNORE note_tags SET tag = ? WHERE tag = ?",
            arrayOf(clean, from),
        )
        writableDatabase.execSQL("DELETE FROM note_tags WHERE tag = ?", arrayOf(from))
    }

    fun deleteTag(tag: String) {
        writableDatabase.delete("note_tags", "tag = ?", arrayOf(tag))
    }

    // ------------------------------------------------------------- reminders

    fun setReminder(noteId: Long, triggerAt: Long) {
        writableDatabase.execSQL(
            "INSERT OR REPLACE INTO reminders(note_id, trigger_at) VALUES(?, ?)",
            arrayOf(noteId, triggerAt),
        )
    }

    fun clearReminder(noteId: Long) {
        writableDatabase.delete("reminders", "note_id = ?", arrayOf(noteId.toString()))
    }

    fun reminderFor(noteId: Long): Long? =
        readableDatabase.rawQuery("SELECT trigger_at FROM reminders WHERE note_id = ?", arrayOf(noteId.toString()))
            .use { if (it.moveToFirst()) it.getLong(0) else null }

    fun pendingReminders(now: Long = System.currentTimeMillis()): List<Reminder> =
        readableDatabase.rawQuery(
            """
            SELECT r.note_id, r.trigger_at, n.title FROM reminders r
            JOIN notes n ON n.id = r.note_id
            WHERE r.trigger_at <= ? ORDER BY r.trigger_at ASC LIMIT 25
            """.trimIndent(),
            arrayOf(now.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(Reminder(c.getLong(0), c.getLong(1), c.getString(2)))
                }
            }
        }

    // --------------------------------------------------------- search history

    fun recordSearch(query: String) {
        if (query.isBlank()) return
        writableDatabase.execSQL(
            "INSERT OR REPLACE INTO search_history(query, used_at) VALUES(?, ?)",
            arrayOf<Any>(query.trim(), System.currentTimeMillis()),
        )
        writableDatabase.execSQL(
            "DELETE FROM search_history WHERE query NOT IN (SELECT query FROM search_history ORDER BY used_at DESC LIMIT 12)",
        )
    }

    fun recentSearches(limit: Int = 8): List<String> =
        readableDatabase.rawQuery("SELECT query FROM search_history ORDER BY used_at DESC LIMIT ?", arrayOf(limit.toString()))
            .use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

    fun clearSearchHistory() = writableDatabase.delete("search_history", null, null)

    fun allNotesForExport(): List<Note> = notes(sort = SortOrder.Edited)

    // --------------------------------------------------------------- helpers

    private fun readNotes(cursor: Cursor): List<Note> {
        val out = mutableListOf<Note>()
        val db = readableDatabase
        while (cursor.moveToNext()) {
            val id = cursor.getLong(0)
            val tags = db.rawQuery("SELECT tag FROM note_tags WHERE note_id = ? ORDER BY tag", arrayOf(id.toString()))
                .use { t -> buildList { while (t.moveToNext()) add(t.getString(0)) } }
            out += Note(
                id = id,
                title = cursor.getString(1),
                body = cursor.getString(2),
                createdAt = cursor.getLong(3),
                updatedAt = cursor.getLong(4),
                pinned = cursor.getInt(5) != 0,
                favorite = cursor.getInt(6) != 0,
                archived = cursor.getInt(7) != 0,
                trashedAt = if (cursor.isNull(8)) null else cursor.getLong(8),
                folderId = if (cursor.isNull(9)) null else cursor.getLong(9),
                tags = tags,
            )
        }
        return out
    }

    companion object {
        const val VERSION = 2

        /** Turns user input into a safe FTS4 prefix query. */
        fun buildMatchQuery(raw: String): String =
            raw.trim()
                .split(Regex("""\s+"""))
                .map { it.replace(Regex("""["'*:^(){}]"""), "") }
                .filter { it.isNotEmpty() }
                .joinToString(" ") { "$it*" }
                .ifBlank { "\"\"" }
    }
}
