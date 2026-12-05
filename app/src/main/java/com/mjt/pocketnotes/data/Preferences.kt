package com.mjt.pocketnotes.data

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

enum class ThemeMode { System, Light, Dark }

val AccentChoices = listOf(
    "Violet" to Color(0xFF8B7BF7),
    "Ocean" to Color(0xFF4E9AD6),
    "Forest" to Color(0xFF4FA07B),
    "Clay" to Color(0xFFC9765A),
    "Amber" to Color(0xFFC99A45),
)

/** Persisted user preferences, exposed as Compose state. */
class Preferences(private val prefs: SharedPreferences) {
    var themeMode by mutableStateOf(runCatching { ThemeMode.valueOf(prefs.getString(K_THEME, "Dark")!!) }.getOrDefault(ThemeMode.Dark))
        private set
    var accentName by mutableStateOf(prefs.getString(K_ACCENT, "Violet") ?: "Violet")
        private set
    var layout by mutableStateOf(runCatching { NoteLayout.valueOf(prefs.getString(K_LAYOUT, "Grid")!!) }.getOrDefault(NoteLayout.Grid))
        private set
    var sort by mutableStateOf(runCatching { SortOrder.valueOf(prefs.getString(K_SORT, "Edited")!!) }.getOrDefault(SortOrder.Edited))
        private set
    var textScale by mutableStateOf(prefs.getFloat(K_TEXT_SCALE, 1f))
        private set
    var reduceMotion by mutableStateOf(prefs.getBoolean(K_REDUCE_MOTION, false))
        private set
    var welcomeName by mutableStateOf(prefs.getString(K_NAME, "") ?: "")
        private set

    val accent: Color
        get() = AccentChoices.firstOrNull { it.first == accentName }?.second ?: AccentChoices.first().second

    fun updateTheme(mode: ThemeMode) { themeMode = mode; prefs.edit().putString(K_THEME, mode.name).apply() }
    fun updateAccent(name: String) { if (AccentChoices.any { it.first == name }) { accentName = name; prefs.edit().putString(K_ACCENT, name).apply() } }
    fun updateLayout(value: NoteLayout) { layout = value; prefs.edit().putString(K_LAYOUT, value.name).apply() }
    fun updateSort(value: SortOrder) { sort = value; prefs.edit().putString(K_SORT, value.name).apply() }
    fun updateTextScale(scale: Float) { textScale = scale.coerceIn(0.85f, 1.3f); prefs.edit().putFloat(K_TEXT_SCALE, textScale).apply() }
    fun updateReduceMotion(value: Boolean) { reduceMotion = value; prefs.edit().putBoolean(K_REDUCE_MOTION, value).apply() }
    fun updateWelcomeName(value: String) { welcomeName = value.trim(); prefs.edit().putString(K_NAME, welcomeName).apply() }

    companion object {
        private const val K_THEME = "theme_mode"
        private const val K_ACCENT = "accent"
        private const val K_LAYOUT = "note_layout"
        private const val K_SORT = "note_sort"
        private const val K_TEXT_SCALE = "text_scale"
        private const val K_REDUCE_MOTION = "reduce_motion"
        private const val K_NAME = "welcome_name"
    }
}
