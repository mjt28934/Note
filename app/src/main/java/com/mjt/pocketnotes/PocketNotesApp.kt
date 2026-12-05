package com.mjt.pocketnotes

import android.app.Application
import com.mjt.pocketnotes.data.NotesDatabase
import com.mjt.pocketnotes.data.Preferences

/**
 * Process-wide singletons. Kept deliberately small: the database handle and
 * preferences are the only shared objects, everything else is passed by state.
 */
class PocketNotesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
        database = NotesDatabase(this)
        preferences = Preferences(getSharedPreferences("pocket_notes_prefs", MODE_PRIVATE))
        context = this
    }

    companion object {
        lateinit var instance: PocketNotesApp
            private set
        lateinit var database: NotesDatabase
            private set
        lateinit var preferences: Preferences
            private set
        lateinit var context: android.content.Context
            private set
    }
}
