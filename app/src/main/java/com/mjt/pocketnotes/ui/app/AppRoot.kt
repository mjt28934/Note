package com.mjt.pocketnotes.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.StickyNote2
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.DisposableEffect
import com.mjt.pocketnotes.ui.editor.EditorScreen
import com.mjt.pocketnotes.ui.home.HomeScreen
import com.mjt.pocketnotes.ui.library.ArchiveScreen
import com.mjt.pocketnotes.ui.library.FolderDetailScreen
import com.mjt.pocketnotes.ui.library.LibraryScreen
import com.mjt.pocketnotes.ui.library.RemindersScreen
import com.mjt.pocketnotes.ui.library.TagDetailScreen
import com.mjt.pocketnotes.ui.library.TrashScreen
import com.mjt.pocketnotes.ui.search.SearchScreen
import com.mjt.pocketnotes.ui.settings.SettingsScreen
import com.mjt.pocketnotes.ui.theme.LocalAppColors
import com.mjt.pocketnotes.ui.theme.Radii

@Composable
fun AppRoot(state: AppState) {
    val colors = LocalAppColors.current
    val screen = state.screen

    // Predictive back is handled explicitly so every screen pops correctly.
    BackHandler(enabled = !screen.isRoot || state.selection.isNotEmpty()) {
        if (state.selection.isNotEmpty()) state.clearSelection() else state.back()
    }

    Box(Modifier.fillMaxSize().background(colors.background)) {
        val showBottomBar = screen is Screen.Home || screen is Screen.Library || screen is Screen.Settings
        val bottomPadding = if (showBottomBar) 76.dp else 0.dp

        ScreenSwitcher(screen = screen, reduceMotion = state.prefs.reduceMotion) { target ->
            when (target) {
                Screen.Home -> Box(Modifier.fillMaxSize().statusBarsPadding()) {
                    HomeScreen(state)
                }
                Screen.Library -> LibraryScreen(state)
                Screen.Settings -> SettingsScreen(state)
                Screen.Search -> SearchScreen(state)
                Screen.Archive -> ArchiveScreen(state)
                Screen.Trash -> TrashScreen(state)
                Screen.Reminders -> RemindersScreen(state)
                is Screen.FolderDetail -> FolderDetailScreen(state, target.folderId)
                is Screen.TagDetail -> TagDetailScreen(state, target.tag)
                is Screen.Editor -> Box(Modifier.fillMaxSize()) {
                    key(target) {
                        EditorScreen(state, target.noteId, target.newNote)
                    }
                }
            }
        }

        // ------------------------------------------------------- compose action
        AnimatedVisibility(
            visible = showBottomBar && state.selection.isEmpty(),
            enter = slideInVertically(tween(220)) { it / 2 } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(160)) { it / 2 } + fadeOut(tween(120)),
            modifier = Modifier.align(Alignment.BottomEnd),
        ) {
            CreateButton { state.navigate(Screen.Editor(0L, newNote = true)) }
        }
        // ------------------------------------------------------- selection mode
        // The bottom bar hides while selecting, so the action bar can sit on the
        // bottom edge where it is reachable by thumb.
        AnimatedVisibility(
            visible = state.selection.isNotEmpty(),
            enter = slideInVertically(tween(220)) { it } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            SelectionBar(state)
        }

        AnimatedVisibility(
            visible = showBottomBar && state.selection.isEmpty(),
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(120)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            BottomBar(
                current = screen,
                onSelect = { state.switchTab(it) },
            )
        }
    }
}

@Composable
private fun CreateButton(onClick: () -> Unit) {
    val colors = LocalAppColors.current
    Box(
        Modifier
            .padding(end = 20.dp, bottom = 102.dp)
            .navigationBarsPadding()
            .size(54.dp)
            .clip(Radii.md)
            .background(colors.accent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Default.Add, "New note", tint = colors.onAccent, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SelectionBar(state: AppState) {
    val colors = LocalAppColors.current
    var folderMenu by remember { mutableStateOf(false) }
    val ids = state.selection.toList()
    Surface(
        color = colors.surfaceRaised,
        modifier = Modifier.fillMaxWidth(),
        border = androidx.compose.foundation.BorderStroke(0.dp, colors.outline),
    ) {
        Row(
            Modifier
                .navigationBarsPadding()
                .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${ids.size} selected",
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                )
                Text(
                    "Clear",
                    color = colors.accent,
                    fontSize = 11.5.sp,
                    modifier = Modifier.clip(Radii.xs).clickable { state.clearSelection() }.padding(vertical = 2.dp),
                )
            }
            IconButton(onClick = { state.pinAll(ids, true) }) {
                Icon(Icons.Default.PushPin, "Pin", tint = colors.textSecondary, modifier = Modifier.size(19.dp))
            }
            Box {
                IconButton(onClick = { folderMenu = true }) {
                    Icon(Icons.Outlined.Folder, "Move", tint = colors.textSecondary, modifier = Modifier.size(19.dp))
                }
                DropdownMenu(
                    expanded = folderMenu,
                    onDismissRequest = { folderMenu = false },
                    containerColor = colors.surfaceRaised,
                    shape = Radii.sm,
                ) {
                    DropdownMenuItem(
                        text = { Text("No folder", color = colors.textPrimary, fontSize = 13.sp) },
                        onClick = { folderMenu = false; state.moveToFolder(ids, null) },
                    )
                    state.folders.forEach { folder ->
                        DropdownMenuItem(
                            text = { Text(folder.path(state.folders), color = colors.textPrimary, fontSize = 13.sp) },
                            onClick = { folderMenu = false; state.moveToFolder(ids, folder.id) },
                        )
                    }
                }
            }
            IconButton(onClick = { state.archiveAll(ids, true) }) {
                Icon(Icons.Default.Archive, "Archive", tint = colors.textSecondary, modifier = Modifier.size(19.dp))
            }
            IconButton(onClick = { state.trash(ids) }) {
                Icon(Icons.Default.DeleteOutline, "Trash", tint = colors.danger, modifier = Modifier.size(19.dp))
            }
        }
    }
}

private data class Tab(val screen: Screen, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

@Composable
private fun BottomBar(current: Screen, modifier: Modifier = Modifier, onSelect: (Screen) -> Unit) {
    val colors = LocalAppColors.current
    val tabs = listOf(
        Tab(Screen.Home, "Notes", Icons.AutoMirrored.Outlined.StickyNote2, Icons.AutoMirrored.Filled.StickyNote2),
        Tab(Screen.Library, "Library", Icons.Outlined.Folder, Icons.Filled.Folder),
        Tab(Screen.Settings, "Settings", Icons.Outlined.Settings, Icons.Filled.Settings),
    )
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.outline))
        Row(
            Modifier
                .fillMaxWidth()
                .background(colors.background)
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            tabs.forEach { tab ->
                val selected = current::class == tab.screen::class
                Column(
                    Modifier
                        .weight(1f)
                        .clip(Radii.sm)
                        .clickable { onSelect(tab.screen) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        if (selected) tab.selectedIcon else tab.icon,
                        tab.label,
                        tint = if (selected) colors.accent else colors.textTertiary,
                        modifier = Modifier.size(21.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        tab.label,
                        color = if (selected) colors.textPrimary else colors.textTertiary,
                        fontSize = 10.5.sp,
                        fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Medium else null,
                    )
                }
            }
        }
    }
}

/** Small dialog used for confirmations where a full sheet would be too heavy. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalAppColors.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = true)) {
        Column(
            Modifier
                .clip(Radii.md)
                .background(colors.surfaceRaised)
                .border(1.dp, colors.outline, Radii.md)
                .padding(20.dp),
        ) {
            Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(message, color = colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
                TextButton(onClick = onConfirm) { Text(confirmLabel, color = colors.accent) }
            }
        }
    }
}

private typealias Dp = androidx.compose.ui.unit.Dp
