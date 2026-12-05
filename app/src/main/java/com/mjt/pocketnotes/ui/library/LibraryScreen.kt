package com.mjt.pocketnotes.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjt.pocketnotes.data.Note
import com.mjt.pocketnotes.ui.app.AppState
import com.mjt.pocketnotes.ui.app.Screen
import com.mjt.pocketnotes.ui.components.*
import com.mjt.pocketnotes.ui.theme.LocalAppColors
import com.mjt.pocketnotes.ui.theme.Radii
import com.mjt.pocketnotes.util.Dates
import com.mjt.pocketnotes.util.noteCount

@Composable
fun LibraryScreen(state: AppState) {
    val colors = LocalAppColors.current
    var newFolder by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        ScreenHeader(
            "Library",
            onBack = { state.switchTab(Screen.Home); state.back() },
            actions = {
                IconButton(onClick = { newFolder = true }) {
                    Icon(Icons.Default.Add, "New folder", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                }
            },
        )
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
            item {
                SectionHeader("Smart")
                LibraryRow("Archive", "${state.counts["archived"] ?: 0}", Icons.Default.Archive) { state.navigate(Screen.Archive) }
                LibraryRow("Trash", "${state.counts["trash"] ?: 0}", Icons.Default.DeleteOutline) { state.navigate(Screen.Trash) }
                LibraryRow("Reminders", "Scheduled", Icons.Default.NotificationsActive) { state.navigate(Screen.Reminders) }
            }
            item { SectionHeader("Folders", count = state.folders.size) }
            if (state.folders.isEmpty()) {
                item {
                    EmptyState(
                        title = "No folders yet",
                        message = "Folders keep long lists manageable. You can nest them too.",
                        icon = { Icon(Icons.Default.Folder, null, tint = colors.accent, modifier = Modifier.size(22.dp)) },
                    )
                }
            } else {
                items(state.folders, key = { it.id }) { folder ->
                    LibraryRow(
                        folder.path(state.folders),
                        "${state.folderCounts[folder.id] ?: 0}",
                        Icons.Default.Folder,
                    ) { state.navigate(Screen.FolderDetail(folder.id)) }
                }
            }
            item { SectionHeader("Tags", count = state.tags.size) }
            if (state.tags.isEmpty()) {
                item {
                    Text(
                        "Tags you add in the editor appear here.",
                        color = colors.textTertiary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    )
                }
            } else {
                item {
                    FlowRowCompat {
                        state.tags.forEach { tag ->
                            Box(Modifier.padding(2.dp)) {
                                TagPill(tag.name, onClick = { state.navigate(Screen.TagDetail(tag.name)) })
                            }
                        }
                    }
                }
            }
        }
    }

    if (newFolder) {
        AlertDialog(
            onDismissRequest = { newFolder = false },
            containerColor = colors.surfaceRaised,
            shape = Radii.md,
            title = { Text("New folder") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    placeholder = { Text("Name", color = colors.textTertiary) },
                    singleLine = true,
                    shape = Radii.sm,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent.copy(alpha = 0.5f),
                        unfocusedBorderColor = colors.outline,
                        cursorColor = colors.accent,
                    ),
                    textStyle = androidx.compose.ui.text.TextStyle(color = colors.textPrimary),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { state.createFolder(folderName); folderName = ""; newFolder = false },
                    enabled = folderName.isNotBlank(),
                ) { Text("Create", color = if (folderName.isNotBlank()) colors.accent else colors.textTertiary) }
            },
            dismissButton = { TextButton(onClick = { newFolder = false }) { Text("Cancel", color = colors.textSecondary) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowCompat(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) { content() }
}

@Composable
private fun LibraryRow(label: String, trailing: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .clip(Radii.sm)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = colors.textTertiary, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(13.dp))
        Text(label, color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(trailing, color = colors.textTertiary, fontSize = 12.sp)
    }
}

// --------------------------------------------------------------------- detail

@Composable
fun FolderDetailScreen(state: AppState, folderId: Long) {
    val colors = LocalAppColors.current
    val folder = state.folders.firstOrNull { it.id == folderId }
    var notes by remember { mutableStateOf<List<Note>>(emptyList()) }
    var rename by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(folder?.name.orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(folderId, state.counts) {
        state.notesInFolder(folderId) { notes = it }
    }

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                ScreenHeader(
                    folder?.path(state.folders) ?: "Folder",
                    onBack = { state.back() },
                    subtitle = noteCount(notes.size),
                )
            }
            IconButton(onClick = { rename = true }) {
                Icon(Icons.Default.Edit, "Rename", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Default.DeleteOutline, "Delete", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            }
        }
        NoteListFor(state, notes, "This folder is empty", "Move notes here from the editor's menu.")
    }

    if (rename) {
        AlertDialog(
            onDismissRequest = { rename = false },
            containerColor = colors.surfaceRaised,
            shape = Radii.md,
            title = { Text("Rename folder") },
            text = {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, singleLine = true, shape = Radii.sm,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent.copy(alpha = 0.5f),
                        unfocusedBorderColor = colors.outline,
                        cursorColor = colors.accent,
                    ),
                    textStyle = androidx.compose.ui.text.TextStyle(color = colors.textPrimary),
                )
            },
            confirmButton = {
                TextButton(onClick = { state.renameFolder(folderId, name); rename = false }, enabled = name.isNotBlank()) {
                    Text("Save", color = colors.accent)
                }
            },
            dismissButton = { TextButton(onClick = { rename = false }) { Text("Cancel", color = colors.textSecondary) } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colors.surfaceRaised,
            shape = Radii.md,
            title = { Text("Delete folder?") },
            text = { Text("Notes inside stay safe and move to no folder.", color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; state.deleteFolder(folderId) }) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = colors.textSecondary) } },
        )
    }
}

@Composable
fun TagDetailScreen(state: AppState, tag: String) {
    val colors = LocalAppColors.current
    var notes by remember { mutableStateOf<List<Note>>(emptyList()) }
    LaunchedEffect(tag, state.counts) {
        state.notesWithTag(tag) { notes = it }
    }
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        ScreenHeader("#$tag", onBack = { state.back() }, subtitle = noteCount(notes.size))
        NoteListFor(state, notes, "No notes with this tag", "Add #$tag from the editor's menu.")
    }
}

@Composable
fun ArchiveScreen(state: AppState) {
    val colors = LocalAppColors.current
    var notes by remember { mutableStateOf<List<Note>>(emptyList()) }
    LaunchedEffect(state.counts) { state.loadIn(archived = true) { notes = it } }
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        ScreenHeader("Archive", onBack = { state.back() }, subtitle = noteCount(notes.size))
        NoteListFor(state, notes, "Archive is empty", "Archived notes stay out of the way but are never deleted.")
    }
}

@Composable
fun TrashScreen(state: AppState) {
    val colors = LocalAppColors.current
    var notes by remember { mutableStateOf<List<Note>>(emptyList()) }
    var confirmEmpty by remember { mutableStateOf(false) }
    LaunchedEffect(state.counts) { state.loadIn(trash = true) { notes = it } }

    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        ScreenHeader(
            "Trash", onBack = { state.back() }, subtitle = noteCount(notes.size),
            actions = {
                if (notes.isNotEmpty()) {
                    TextButton(onClick = { confirmEmpty = true }) { Text("Empty", color = colors.danger, fontSize = 12.5.sp) }
                }
            },
        )
        if (notes.isEmpty()) {
            EmptyState(
                title = "Trash is empty",
                message = "Deleted notes wait here before being removed for good.",
                icon = { Icon(Icons.Default.DeleteOutline, null, tint = colors.textTertiary, modifier = Modifier.size(22.dp)) },
            )
        } else {
            LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
                items(notes, key = { it.id }) { note ->
                    Row(
                        Modifier.fillMaxWidth().clip(Radii.sm).padding(vertical = 11.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                note.title.ifBlank { "Untitled" },
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "Deleted ${note.trashedAt?.let { Dates.relative(it) } ?: ""}",
                                color = colors.textTertiary,
                                fontSize = 11.5.sp,
                            )
                        }
                        IconButton(onClick = { state.restore(listOf(note.id)) }) {
                            Icon(Icons.Default.Restore, "Restore", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { state.deleteForever(listOf(note.id)) }) {
                            Icon(Icons.Default.DeleteForever, "Delete forever", tint = colors.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            containerColor = colors.surfaceRaised,
            shape = Radii.md,
            title = { Text("Empty trash?") },
            text = { Text("This permanently deletes ${noteCount(notes.size)} and cannot be undone.", color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = { confirmEmpty = false; state.emptyTrash() }) {
                    Text("Delete all", color = colors.danger)
                }
            },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("Cancel", color = colors.textSecondary) } },
        )
    }
}

@Composable
fun RemindersScreen(state: AppState) {
    val colors = LocalAppColors.current
    var notes by remember { mutableStateOf<List<Note>>(emptyList()) }
    LaunchedEffect(state.counts) {
        state.notesWithReminders { notes = it }
    }
    Column(Modifier.fillMaxSize().background(colors.background).statusBarsPadding()) {
        ScreenHeader("Reminders", onBack = { state.back() }, subtitle = if (notes.size == 1) "1 scheduled" else "${notes.size} scheduled")
        NoteListFor(state, notes, "No reminders", "Set one from a note's menu to come back later.")
    }
}

@Composable
private fun NoteListFor(state: AppState, notes: List<Note>, emptyTitle: String, emptyMessage: String) {
    val colors = LocalAppColors.current
    if (notes.isEmpty()) {
        EmptyState(
            title = emptyTitle,
            message = emptyMessage,
            icon = { Icon(Icons.AutoMirrored.Filled.Label, null, tint = colors.textTertiary, modifier = Modifier.size(22.dp)) },
        )
        return
    }
    LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
        items(notes, key = { it.id }) { note ->
            NoteCard(
                note = note,
                layout = com.mjt.pocketnotes.data.NoteLayout.List,
                section = com.mjt.pocketnotes.data.HomeSection.All,
                onOpen = { state.navigate(Screen.Editor(note.id)) },
                onLongPress = { state.toggleSelection(note.id) },
                selectionMode = false,
                selected = false,
                modifier = Modifier.padding(vertical = 3.dp),
            )
        }
    }
}
