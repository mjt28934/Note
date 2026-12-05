package com.mjt.pocketnotes.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjt.pocketnotes.data.HomeSection
import com.mjt.pocketnotes.data.Note
import com.mjt.pocketnotes.data.NoteLayout
import com.mjt.pocketnotes.data.SortOrder
import com.mjt.pocketnotes.ui.app.AppState
import com.mjt.pocketnotes.ui.app.Screen
import com.mjt.pocketnotes.ui.components.Chip
import com.mjt.pocketnotes.ui.components.EmptyState
import com.mjt.pocketnotes.ui.components.NoteCard
import com.mjt.pocketnotes.ui.components.Pressable
import com.mjt.pocketnotes.ui.components.SectionHeader
import com.mjt.pocketnotes.ui.components.StaggeredReveal
import com.mjt.pocketnotes.ui.theme.LocalAppColors
import com.mjt.pocketnotes.ui.theme.Radii
import com.mjt.pocketnotes.util.Dates

/**
 * One scroll container for the whole screen. Headers and strips span the full
 * width; notes flow into the grid, or span the row in list and compact modes.
 * This avoids nesting a grid inside a column, which breaks recycling.
 */
@Composable
fun HomeScreen(state: AppState) {
    val colors = LocalAppColors.current
    val section = state.section
    val layout = state.prefs.layout
    val notes = state.notes
    val gridState = rememberLazyGridState()

    fun open(note: Note) {
        if (state.selection.isNotEmpty()) state.toggleSelection(note.id)
        else state.navigate(Screen.Editor(note.id))
    }

    LazyVerticalGrid(
        state = gridState,
        columns = if (layout == NoteLayout.Grid) GridCells.Adaptive(minSize = 152.dp) else GridCells.Fixed(1),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 104.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "greeting", span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.padding(top = 4.dp, bottom = 2.dp)) {
                Text(
                    "${Dates.greeting()}${if (state.prefs.welcomeName.isNotBlank()) ", ${state.prefs.welcomeName}" else ""}",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(1.dp))
                Text("Notes", color = colors.textPrimary, style = MaterialTheme.typography.displaySmall)
            }
        }

        item(key = "search", span = { GridItemSpan(maxLineSpan) }) {
            SearchShortcut { state.navigate(Screen.Search) }
        }

        if (state.recent.isNotEmpty() && section == HomeSection.All && state.selection.isEmpty()) {
            item(key = "recent-header", span = { GridItemSpan(maxLineSpan) }) {
                SectionHeader("Recent", count = state.recent.size)
            }
            item(key = "recent-strip", span = { GridItemSpan(maxLineSpan) }) {
                RecentStrip(state, state.recent) { open(it) }
            }
        }

        item(key = "filters", span = { GridItemSpan(maxLineSpan) }) {
            FilterRow(section) { state.section = it; state.refresh() }
        }

        item(key = "controls", span = { GridItemSpan(maxLineSpan) }) {
            val visible = notes.size
            val noun = if (visible == 1) "note" else "notes"
            ControlRow(
                label = "$visible $noun \u00B7 " + state.prefs.sort.label,
                layout = layout,
                sort = state.prefs.sort,
                onLayout = { state.setLayout(it) },
                onSort = { state.setSort(it) },
            )
        }

        if (section == HomeSection.Folders && state.selection.isEmpty()) {
            item(key = "folders", span = { GridItemSpan(maxLineSpan) }) {
                FoldersList(state)
            }
        }

        when {
            state.loading -> Unit
            notes.isEmpty() -> item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(
                    title = emptyTitle(section),
                    message = emptyMessage(section),
                    icon = { Icon(Icons.Default.Edit, null, tint = colors.accent, modifier = Modifier.size(22.dp)) },
                )
            }
            else -> items(notes, key = { it.id }, span = { GridItemSpan(if (layout == NoteLayout.Grid) 1 else maxLineSpan) }) { note ->
                StaggeredReveal(index = notes.indexOf(note).coerceAtMost(10), reduce = state.prefs.reduceMotion) {
                    NoteCard(
                        note = note,
                        layout = layout,
                        section = section,
                        onOpen = { open(note) },
                        onLongPress = { state.toggleSelection(note.id) },
                        selectionMode = state.selection.isNotEmpty(),
                        selected = note.id in state.selection,
                    )
                }
            }
        }
    }
}

private fun emptyTitle(section: HomeSection) = when (section) {
    HomeSection.Pinned -> "Nothing pinned yet"
    HomeSection.Favorites -> "No favorites yet"
    HomeSection.Folders -> "No folders yet"
    HomeSection.All -> "Start with a thought"
}

private fun emptyMessage(section: HomeSection) = when (section) {
    HomeSection.Pinned -> "Long-press a note to pin it to the top."
    HomeSection.Favorites -> "Star the notes you return to most."
    HomeSection.Folders -> "Create folders in Library to group related notes."
    HomeSection.All -> "Capture something small. You can shape it later."
}

@Composable
private fun SearchShortcut(onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp)
            .clip(Radii.md)
            .background(colors.surface)
            .border(1.dp, colors.outline, Radii.md)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(9.dp))
        Text("Search titles, text, tags", color = colors.textTertiary, fontSize = 14.5.sp)
    }
}

@Composable
private fun RecentStrip(state: AppState, recent: List<Note>, onOpen: (Note) -> Unit) {
    val colors = LocalAppColors.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(recent, key = { it.id }) { note ->
            Column(
                Modifier
                    .width(158.dp)
                    .clip(Radii.sm)
                    .background(colors.surface)
                    .border(1.dp, colors.outline, Radii.sm)
                    .clickable { onOpen(note) }
                    .padding(12.dp),
            ) {
                Text(Dates.relative(note.updatedAt), color = colors.textTertiary, fontSize = 10.5.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    note.title.ifBlank { note.preview.take(30).ifBlank { "Untitled" } },
                    color = colors.textPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    note.preview.ifBlank { "No additional text" },
                    color = colors.textSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FilterRow(section: HomeSection, onSection: (HomeSection) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        HomeSection.entries.forEach { item ->
            Chip(item.label, selected = section == item, onClick = { onSection(item) })
        }
    }
}

@Composable
private fun ControlRow(
    label: String,
    layout: NoteLayout,
    sort: SortOrder,
    onLayout: (NoteLayout) -> Unit,
    onSort: (SortOrder) -> Unit,
) {
    val colors = LocalAppColors.current
    Row(Modifier.fillMaxWidth().padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            color = colors.textTertiary,
            fontSize = 11.5.sp,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            Modifier.clip(Radii.pill).background(colors.surface).border(1.dp, colors.outline, Radii.pill),
        ) {
            NoteLayout.entries.forEach { option ->
                val selected = option == layout
                val icon = when (option) {
                    NoteLayout.Grid -> Icons.Outlined.GridView
                    NoteLayout.List -> Icons.Outlined.ViewAgenda
                    NoteLayout.Compact -> Icons.AutoMirrored.Outlined.ViewList
                }
                Box(
                    Modifier
                        .clip(Radii.pill)
                        .background(if (selected) colors.accentSoft else Color.Transparent)
                        .clickable { onLayout(option) }
                        .padding(horizontal = 9.dp, vertical = 7.dp),
                ) {
                    Icon(
                        icon, "${option.label} view",
                        tint = if (selected) colors.accent else colors.textTertiary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        SortControl(sort, onSort)
    }
}

@Composable
private fun SortControl(sort: SortOrder, onSort: (SortOrder) -> Unit) {
    val colors = LocalAppColors.current
    var expanded by remember { mutableStateOf(false) }
    Box {
        Pressable(onClick = { expanded = true }) {
            Box(
                Modifier
                    .clip(Radii.pill)
                    .background(colors.surface)
                    .border(1.dp, colors.outline, Radii.pill)
                    .padding(horizontal = 9.dp, vertical = 7.dp),
            ) {
                Icon(Icons.AutoMirrored.Outlined.Sort, "Sort", tint = colors.textTertiary, modifier = Modifier.size(15.dp))
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.surfaceRaised,
            shape = Radii.sm,
        ) {
            SortOrder.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            option.label,
                            color = if (option == sort) colors.accent else colors.textPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    onClick = { expanded = false; onSort(option) },
                )
            }
        }
    }
}

@Composable
private fun FoldersList(state: AppState) {
    val colors = LocalAppColors.current
    Column {
        if (state.folders.isEmpty()) {
            EmptyState(
                title = "No folders yet",
                message = "Create folders in Library. Nested folders are supported.",
                icon = { Icon(Icons.Default.Folder, null, tint = colors.accent, modifier = Modifier.size(22.dp)) },
            )
        }
        state.folders.forEach { folder ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(Radii.sm)
                    .clickable { state.navigate(Screen.FolderDetail(folder.id)) }
                    .padding(vertical = 11.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Folder, null, tint = colors.textTertiary, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(11.dp))
                Text(
                    folder.path(state.folders),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("${state.folderCounts[folder.id] ?: 0}", color = colors.textTertiary, fontSize = 12.sp)
            }
        }
    }
}
