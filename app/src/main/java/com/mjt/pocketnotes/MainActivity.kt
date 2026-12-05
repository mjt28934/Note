package com.mjt.pocketnotes

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.mjt.pocketnotes.data.Note
import com.mjt.pocketnotes.data.ThemeMode
import com.mjt.pocketnotes.ui.app.AppRoot
import com.mjt.pocketnotes.ui.app.AppState
import com.mjt.pocketnotes.ui.app.Screen
import com.mjt.pocketnotes.ui.reminders.ReminderBootstrap
import com.mjt.pocketnotes.ui.reminders.ReminderScheduler
import com.mjt.pocketnotes.ui.theme.PocketNotesTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var appState: AppState? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        ReminderBootstrap.restore(this)

        val draft = handleShareIntent(intent)
        val startNewNote = intent?.getBooleanExtra("new_note", false) == true
        val openSearch = intent?.getBooleanExtra("open_search", false) == true

        setContent {
            val prefs = PocketNotesApp.preferences
            val dark = when (prefs.themeMode) {
                ThemeMode.Dark -> true
                ThemeMode.Light -> false
                ThemeMode.System -> isSystemInDarkTheme()
            }
            PocketNotesTheme(dark = dark, accent = prefs.accent) {
                val state = remember {
                    AppState(
                        db = PocketNotesApp.database,
                        prefs = prefs,
                        scope = scope,
                        startScreen = when {
                            openSearch -> Screen.Search
                            else -> Screen.Home
                        },
                    ).also { appState = it }
                }
                LaunchedEffect(draft) {
                    state.reload()
                    when {
                        draft != null -> {
                            val saved = withContextIo { PocketNotesApp.database.save(draft) }
                            state.refresh()
                            state.navigate(Screen.Editor(saved.id))
                        }
                        startNewNote -> state.navigate(Screen.Editor(0L, newNote = true))
                    }
                }
                ApplySystemBars(dark)
                AppRoot(state)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val noteId = intent.getLongExtra(EXTRA_NOTE_ID, 0L)
        val shareText = intent.sharedText()
        if (noteId != 0L) {
            appState?.navigate(Screen.Editor(noteId))
        } else if (shareText != null) {
            val state = appState ?: return
            scope.launch {
                val saved = withContextIo {
                    PocketNotesApp.database.save(Note(title = "", body = shareText))
                }
                state.refresh()
                state.navigate(Screen.Editor(saved.id))
            }
        }
    }

    /** Turns ACTION_SEND text into a new draft note. */
    private fun handleShareIntent(intent: Intent?): Note? {
        val text = intent?.sharedText() ?: return null
        return Note(title = "", body = text)
    }

    private fun Intent.sharedText(): String? {
        if (action != Intent.ACTION_SEND) return null
        if (type?.startsWith("text/") != true) return null
        return getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }
    }

    override fun onResume() {
        super.onResume()
        appState?.reload()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_NOTE_ID = "note_id"
    }
}

private suspend fun <T> withContextIo(block: () -> T): T =
    kotlinx.coroutines.withContext(Dispatchers.IO) { block() }

@androidx.compose.runtime.Composable
private fun ApplySystemBars(dark: Boolean) {
    val view = LocalView.current
    DisposableEffect(dark) {
        val window = (view.context as? android.app.Activity)?.window
        if (window != null) {
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
        onDispose { }
    }
}
