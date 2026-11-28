package com.mjt.pocketnotes

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Note(
    val id: Long = 0,
    val title: String = "",
    val body: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    val pinned: Boolean = false,
)

class NoteStore(context: Context) : SQLiteOpenHelper(context, "pocket-notes.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE notes (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, body TEXT NOT NULL, updated_at INTEGER NOT NULL, pinned INTEGER NOT NULL DEFAULT 0)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun all(query: String = "", pinnedOnly: Boolean = false): List<Note> {
        val where = mutableListOf<String>()
        val args = mutableListOf<String>()
        if (pinnedOnly) where += "pinned = 1"
        if (query.isNotBlank()) {
            where += "(title LIKE ? OR body LIKE ?)"
            args += "%$query%"
            args += "%$query%"
        }
        val cursor = readableDatabase.query(
            "notes", arrayOf("id", "title", "body", "updated_at", "pinned"),
            where.takeIf { it.isNotEmpty() }?.joinToString(" AND "), args.takeIf { it.isNotEmpty() }?.toTypedArray(),
            null, null, "pinned DESC, updated_at DESC",
        )
        return cursor.use {
            buildList {
                while (it.moveToNext()) add(Note(it.getLong(0), it.getString(1), it.getString(2), it.getLong(3), it.getInt(4) != 0))
            }
        }
    }

    fun save(note: Note): Note {
        val now = System.currentTimeMillis()
        val values = ContentValues().apply {
            put("title", note.title.trim())
            put("body", note.body)
            put("updated_at", now)
            put("pinned", if (note.pinned) 1 else 0)
        }
        val id = if (note.id == 0L) writableDatabase.insert("notes", null, values) else {
            writableDatabase.update("notes", values, "id = ?", arrayOf(note.id.toString()))
            note.id
        }
        return note.copy(id = id, title = note.title.trim(), updatedAt = now)
    }

    fun delete(id: Long) { writableDatabase.delete("notes", "id = ?", arrayOf(id.toString())) }
}
