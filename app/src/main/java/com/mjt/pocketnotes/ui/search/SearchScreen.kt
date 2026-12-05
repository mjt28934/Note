package com.mjt.pocketnotes.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjt.pocketnotes.data.Note
import com.mjt.pocketnotes.ui.app.AppState
import com.mjt.pocketnotes.ui.app.Screen
import com.mjt.pocketnotes.ui.app.SearchScope
import com.mjt.pocketnotes.ui.components.Chip
import com.mjt.pocketnotes.ui.components.EmptyState
import com.mjt.pocketnotes.ui.components.Highlighted
import com.mjt.pocketnotes.ui.components.ScreenHeader
import com.mjt.pocketnotes.ui.components.SearchField
import com.mjt.pocketnotes.ui.theme.LocalAppColors
import com.mjt.pocketnotes.ui.theme.Radii
import com.mjt.pocketnotes.util.Dates

@Composable
fun SearchScreen(state: AppState) {
    val colors = LocalAppColors.current
    var query by remember { mutableStateOf(state.query) }
    var scope by remember { mutableStateOf(SearchScope.All) }
    var results by remember { mutableStateOf<List<Note>>(emptyList()) }
    var searched by remember { mutableStateOf(false) }

    LaunchedEffect(query, scope) {
        if (query.isBlank()) {
            results = emptyList()
            searched = false
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(140)
        state.search(query, scope) { results = it; searched = true }
    }

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        ScreenHeader("Search", onBack = { state.back() })
        Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            SearchField(
                value = query,
                onValueChange = { query = it; state.query = it },
                placeholder = "Titles, text and tags",
            )
        }
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            SearchScope.entries.forEach { option ->
                Chip(option.label, selected = option == scope, onClick = { scope = option })
            }
        }

        when {
            query.isBlank() -> {
                if (state.searchHistory.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Recent searches", color = colors.textTertiary, fontSize = 11.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                        Text(
                            "Clear",
                            color = colors.textTertiary,
                            fontSize = 11.5.sp,
                            modifier = Modifier.clickable { state.clearSearchHistory() },
                        )
                    }
                    LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp)) {
                        items(state.searchHistory, key = { it }) { item ->
                            Row(
                                Modifier.fillMaxWidth().clip(Radii.sm).clickable { query = item }.padding(vertical = 12.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.History, null, tint = colors.textTertiary, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(11.dp))
                                Text(item, color = colors.textSecondary, fontSize = 14.sp)
                            }
                        }
                    }
                } else {
                    EmptyState(
                        title = "Search everything",
                        message = "Full-text search covers titles, note text and tags, including archived notes and trash.",
                        icon = { Icon(Icons.Default.Search, null, tint = colors.accent, modifier = Modifier.size(22.dp)) },
                    )
                }
            }
            searched && results.isEmpty() -> EmptyState(
                title = "Nothing found",
                message = "Try a shorter word, or switch the scope to archived or trash.",
                icon = { Icon(Icons.Default.Search, null, tint = colors.textTertiary, modifier = Modifier.size(22.dp)) },
            )
            else -> LazyColumn(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp)) {
                item {
                    Text(
                        "${results.size} result${if (results.size == 1) "" else "s"}",
                        color = colors.textTertiary,
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                items(results, key = { it.id }) { note ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(Radii.sm)
                            .clickable {
                                state.recordSearch(query)
                                state.navigate(Screen.Editor(note.id))
                            }
                            .padding(vertical = 11.dp, horizontal = 4.dp),
                    ) {
                        Text(
                            Highlighted(
                                note.title.ifBlank { "Untitled" },
                                query,
                                MaterialTheme.typography.titleMedium,
                            ),
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            Highlighted(snippet(note, query), query, MaterialTheme.typography.bodySmall),
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                        )
                        Spacer(Modifier.height(5.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(Dates.relative(note.updatedAt), color = colors.textTertiary, fontSize = 11.sp)
                            note.tags.take(3).forEach {
                                Text("#$it", color = colors.textTertiary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Shows the matching line so results are meaningful, not just titles. */
private fun snippet(note: Note, query: String): String {
    val line = note.body.lineSequence().firstOrNull { it.contains(query, ignoreCase = true) }
    val text = line?.let { com.mjt.pocketnotes.markdown.Markdown.plain(it).replace("\n", " ") } ?: note.preview
    return text.trim().ifBlank { "No additional text" }.take(160)
}
