@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.mjt.pocketnotes.ui.editor

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.FormatStrikethrough
import androidx.compose.material.icons.filled.FormatUnderlined
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mjt.pocketnotes.PocketNotesApp
import com.mjt.pocketnotes.data.Folder
import com.mjt.pocketnotes.data.Note
import com.mjt.pocketnotes.data.countWords
import com.mjt.pocketnotes.markdown.Markdown
import com.mjt.pocketnotes.markdown.MarkdownView
import com.mjt.pocketnotes.ui.app.AppState
import com.mjt.pocketnotes.ui.components.Pressable
import com.mjt.pocketnotes.ui.components.TagPill
import com.mjt.pocketnotes.ui.reminders.ReminderScheduler
import com.mjt.pocketnotes.ui.reminders.ReminderSheet
import com.mjt.pocketnotes.ui.theme.LocalAppColors
import com.mjt.pocketnotes.ui.theme.Radii
import com.mjt.pocketnotes.util.Dates
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(state: AppState, noteId: Long, isNew: Boolean) {
    val colors = LocalAppColors.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current

    var loaded by remember(noteId) { mutableStateOf(isNew) }
    var note by remember(noteId) { mutableStateOf(Note()) }
    var title by remember(noteId) { mutableStateOf(TextFieldValue("")) }
    var body by remember(noteId) { mutableStateOf(TextFieldValue("")) }
    val undoStack = remember(noteId) { mutableStateListOf<Pair<TextFieldValue, TextFieldValue>>() }
    val redoStack = remember(noteId) { mutableStateListOf<Pair<TextFieldValue, TextFieldValue>>() }
    var saved by remember(noteId) { mutableStateOf(true) }
    var preview by remember { mutableStateOf(false) }
    var showTags by remember { mutableStateOf(false) }
    var showFolders by remember { mutableStateOf(false) }
    var showReminder by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var reminderAt by remember(noteId) { mutableStateOf<Long?>(null) }
    var tagInput by remember { mutableStateOf("") }

    val context = androidx.compose.ui.platform.LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Reminder stays queued either way; it fires on the next launch once allowed. */ }

    LaunchedEffect(noteId) {
        if (!isNew) {
            state.note(noteId) { existing ->
                if (existing != null) {
                    note = existing
                    title = TextFieldValue(existing.title)
                    body = TextFieldValue(existing.body)
                }
                loaded = true
            }
            scope.launch {
                reminderAt = withContextIo { com.mjt.pocketnotes.PocketNotesApp.database.reminderFor(noteId) }
            }
        }
    }

    val noteText = buildString {
        if (title.text.isNotBlank()) append("# ").append(title.text).append("\n\n")
        append(body.text)
    }
    val words = remember(noteText) { countWords(Markdown.plain(body.text)) + countWords(title.text) }
    val chars = remember(body.text, title.text) { body.text.length + title.text.length }
    val checklist = remember(body.text) { Markdown.checkedCount(body.text) }

    // Autosave: debounce typing, then persist and refresh the rest of the app.
    // The pending draft is also kept outside the effect so leaving the editor
    // (which cancels the delay) still writes the latest version.
    val draftRef = remember(noteId) { DraftRef() }
    LaunchedEffect(title.text, body.text, note.tags, note.folderId, note.pinned, note.favorite) {
        if (!loaded) return@LaunchedEffect
        if (note.id == 0L && title.text.isBlank() && body.text.isBlank()) return@LaunchedEffect
        saved = false
        val draft = note.copy(title = title.text, body = body.text)
        draftRef.value = draft
        delay(600)
        state.save(draft) { persisted ->
            note = persisted
            saved = true
        }
        draftRef.value = null
    }

    // Flush anything still unsaved when the editor closes, so a tag, folder or
    // the last few typed words are not lost by backing out quickly.
    DisposableEffect(noteId) {
        onDispose {
            val pending = draftRef.value
            if (pending != null) {
                draftRef.value = null
                state.save(pending)
            }
        }
    }

    // Flags are small and intentional, so persist them without debounce.
    LaunchedEffect(note.pinned) {
        if (!loaded || note.id == 0L) return@LaunchedEffect
        state.setPinned(note.id, note.pinned)
    }
    LaunchedEffect(note.favorite) {
        if (!loaded || note.id == 0L) return@LaunchedEffect
        state.setFavorite(note.id, note.favorite)
    }

    fun pushHistory() {
        undoStack.add(0, title to body)
        if (undoStack.size > 60) undoStack.removeAt(undoStack.lastIndex)
        redoStack.clear()
    }

    fun applyBody(newBody: TextFieldValue) {
        pushHistory()
        body = newBody
    }

    fun applyFormatting(transform: (String, Int, Int) -> Pair<String, IntRange>) {
        val sel = body.selection
        val (newText, cursor) = transform(body.text, sel.min, sel.max)
        applyBody(body.copy(text = newText, selection = TextRange(cursor.first)))
    }

    val scroll = rememberScrollState()

    Box(Modifier.fillMaxSize().background(colors.background)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).imePadding()) {

            // ---------------------------------------------------------- toolbar
            Row(
                Modifier.fillMaxWidth().padding(start = 6.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { focus.clearFocus(); state.back() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                }
                SaveStatus(saved, Modifier.weight(1f))
                IconButton(onClick = { note = note.copy(pinned = !note.pinned) }) {
                    Icon(Icons.Default.PushPin, "Pin", tint = if (note.pinned) colors.accent else colors.textTertiary, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = { note = note.copy(favorite = !note.favorite) }) {
                    Icon(Icons.Default.Star, "Favorite", tint = if (note.favorite) colors.accent else colors.textTertiary, modifier = Modifier.size(19.dp))
                }
                IconButton(onClick = { preview = !preview }) {
                    Icon(Icons.Default.Visibility, "Preview", tint = if (preview) colors.accent else colors.textTertiary, modifier = Modifier.size(19.dp))
                }
                Box {
                    IconButton(onClick = { showMore = true }) {
                        Icon(Icons.Default.MoreHoriz, "More", tint = colors.textTertiary, modifier = Modifier.size(20.dp))
                    }
                    DropdownMenu(
                        expanded = showMore,
                        onDismissRequest = { showMore = false },
                        containerColor = colors.surfaceRaised,
                        shape = Radii.sm,
                    ) {
                        MenuItem("Tags", Icons.AutoMirrored.Filled.Label, colors) { showMore = false; showTags = true }
                        MenuItem("Move to folder", Icons.Default.Folder, colors) { showMore = false; showFolders = true }
                        MenuItem("Reminder", Icons.Default.NotificationsActive, colors) { showMore = false; showReminder = true }
                        MenuItem("Archive", Icons.Default.Archive, colors) {
                            showMore = false
                            state.setArchived(note.id, true)
                            focus.clearFocus()
                            state.save(note)
                            state.back()
                        }
                        MenuItem("Delete", Icons.Default.DeleteOutline, colors, danger = true) { showMore = false; showDelete = true }
                    }
                }
            }
            HorizontalDivider(color = colors.outline)

            if (!loaded) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                }
                return@Column
            }

            if (preview) {
                Column(
                    Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 22.dp, vertical = 20.dp),
                ) {
                    Text(
                        title.text.ifBlank { "Untitled" },
                        color = colors.textPrimary,
                        style = TextStyle(fontSize = 28.sp, lineHeight = 35.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.6).sp),
                    )
                    Spacer(Modifier.height(14.dp))
                    MarkdownView(
                        source = body.text,
                        colors = colors,
                        textScale = state.prefs.textScale,
                        onToggleChecklist = { index ->
                            pushHistory()
                            body = body.copy(text = Markdown.toggleChecklist(body.text, index), selection = body.selection)
                        },
                    )
                    Spacer(Modifier.height(60.dp))
                }
            } else {
                Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 22.dp)) {
                    Spacer(Modifier.height(14.dp))
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle = TextStyle(
                            color = colors.textPrimary,
                            fontSize = 26.sp,
                            lineHeight = 33.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.5).sp,
                        ),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(onNext = { focus.moveFocus(FocusDirection.Down) }),
                        decorationBox = { inner ->
                            Box {
                                if (title.text.isEmpty()) {
                                    Text(
                                        "Title",
                                        color = colors.textTertiary,
                                        style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                    BasicTextField(
                        value = body,
                        onValueChange = { newValue ->
                            if (newValue.text != body.text) {
                                undoStack.add(0, title to body)
                                if (undoStack.size > 60) undoStack.removeAt(undoStack.lastIndex)
                                redoStack.clear()
                            }
                            body = newValue
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp),
                        textStyle = TextStyle(
                            color = colors.textPrimary,
                            fontSize = 16.sp * state.prefs.textScale,
                            lineHeight = 26.sp * state.prefs.textScale,
                        ),
                        cursorBrush = SolidColor(colors.accent),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Default,
                        ),
                        decorationBox = { inner ->
                            Box {
                                if (body.text.isEmpty()) {
                                    Text(
                                        "Start writing. Use # for a heading, - for a list, - [ ] for a task.",
                                        color = colors.textTertiary,
                                        fontSize = 16.sp * state.prefs.textScale,
                                        lineHeight = 24.sp * state.prefs.textScale,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    Spacer(Modifier.height(140.dp))
                }
            }

            // Compact stats row above the formatting bar.
            EditorStats(
                words = words,
                chars = chars,
                checked = checklist.first,
                total = checklist.second,
                updatedAt = note.updatedAt,
                reminderAt = reminderAt,
            )

            FormattingBar(
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                onUndo = {
                    if (undoStack.isNotEmpty()) {
                        redoStack.add(0, title to body)
                        val previous = undoStack.removeAt(0)
                        title = previous.first
                        body = previous.second
                    }
                },
                onRedo = {
                    if (redoStack.isNotEmpty()) {
                        undoStack.add(0, title to body)
                        val next = redoStack.removeAt(0)
                        title = next.first
                        body = next.second
                    }
                },
                disabled = preview,
                onAction = { action ->
                    when (action) {
                        FormatAction.Bold -> applyFormatting { t, s, e -> Markdown.wrap(t, s, e, "**") }
                        FormatAction.Italic -> applyFormatting { t, s, e -> Markdown.wrap(t, s, e, "*") }
                        FormatAction.Underline -> applyFormatting { t, s, e -> Markdown.wrap(t, s, e, "__") }
                        FormatAction.Strike -> applyFormatting { t, s, e -> Markdown.wrap(t, s, e, "~~") }
                        FormatAction.Highlight -> applyFormatting { t, s, e -> Markdown.wrap(t, s, e, "==") }
                        FormatAction.Code -> applyFormatting { t, s, e -> Markdown.wrap(t, s, e, "`") }
                        FormatAction.H1, FormatAction.H2, FormatAction.H3 -> applyFormatting { t, s, e ->
                            val marker = when (action) {
                                FormatAction.H1 -> "# "
                                FormatAction.H2 -> "## "
                                else -> "### "
                            }
                            val (text, cursor) = Markdown.prefixLines(t, s, e, marker)
                            text to (cursor..cursor)
                        }
                        FormatAction.Bullet -> applyFormatting { t, s, e -> cursorRange(Markdown.prefixLines(t, s, e, "- ")) }
                        FormatAction.Numbered -> applyFormatting { t, s, e -> cursorRange(Markdown.prefixLines(t, s, e, "1. ")) }
                        FormatAction.Checklist -> applyFormatting { t, s, e -> cursorRange(Markdown.prefixLines(t, s, e, "- [ ] ")) }
                        FormatAction.Quote -> applyFormatting { t, s, e -> cursorRange(Markdown.prefixLines(t, s, e, "> ")) }
                        FormatAction.Rule -> applyFormatting { t, s, e -> Markdown.wrap(t, s, e, "\n---\n", "") }
                    }
                },
            )
        }
    }

    // ---------------------------------------------------------------- sheets
    if (showTags) {
        TagsSheet(
            tags = note.tags,
            onAdd = { tag ->
                val clean = tag.trim().lowercase()
                if (clean.isNotEmpty() && clean !in note.tags) note = note.copy(tags = note.tags + clean)
            },
            onRemove = { tag -> note = note.copy(tags = note.tags - tag) },
            onDismiss = { showTags = false },
            suggestions = state.tags.map { it.name },
        )
    }

    if (showFolders) {
        FolderPickerSheet(
            folders = state.folders,
            current = note.folderId,
            onPick = { id -> note = note.copy(folderId = id); showFolders = false },
            onDismiss = { showFolders = false },
        )
    }

    if (showReminder) {
        ReminderSheet(
            existing = reminderAt,
            onPick = { trigger ->
                reminderAt = trigger
                val noteIdForReminder = note.id
                val sessionTitle = title.text.ifBlank { "Note reminder" }
                scope.launch {
                    withContextIo {
                        if (trigger == null) {
                            PocketNotesApp.database.clearReminder(noteIdForReminder)
                            ReminderScheduler.cancel(PocketNotesApp.context, noteIdForReminder)
                        } else {
                            PocketNotesApp.database.setReminder(noteIdForReminder, trigger)
                            ReminderScheduler.schedule(PocketNotesApp.context, noteIdForReminder, trigger, sessionTitle)
                        }
                    }
                }
                if (trigger != null && ReminderScheduler.needsNotificationPermission(context)) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                showReminder = false
            },
            onDismiss = { showReminder = false },
        )
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor = colors.surfaceRaised,
            shape = Radii.md,
            title = { Text("Move to trash?") },
            text = { Text("The note can be restored from Trash for 30 days.", color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    state.trash(listOf(note.id))
                    focus.clearFocus()
                    state.back()
                }) { Text("Move to trash", color = colors.danger) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel", color = colors.textSecondary) } },
        )
    }
}

@Composable
private fun SaveStatus(saved: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    val alpha by animateFloatAsState(if (saved) 0.55f else 1f, tween(300), label = "save alpha")
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background((if (saved) colors.success else colors.accent).copy(alpha = alpha)),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            if (saved) "Saved" else "Saving",
            color = colors.textTertiary,
            fontSize = 11.5.sp,
        )
    }
}

@Composable
private fun EditorStats(words: Int, chars: Int, checked: Int, total: Int, updatedAt: Long, reminderAt: Long?) {
    val colors = LocalAppColors.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$words words", color = colors.textTertiary, fontSize = 10.5.sp)
        Text("$chars chars", color = colors.textTertiary, fontSize = 10.5.sp)
        Text("${Markdown.readingMinutes(words)} min read", color = colors.textTertiary, fontSize = 10.5.sp)
        if (total > 0) {
            Text("$checked/$total done", color = if (checked == total) colors.success else colors.textTertiary, fontSize = 10.5.sp)
        }
        Spacer(Modifier.weight(1f))
        if (reminderAt != null) {
            Text(Dates.day(reminderAt), color = colors.accent, fontSize = 10.5.sp, maxLines = 1)
        }
    }
}

enum class FormatAction {
    Bold, Italic, Underline, Strike, Highlight, Code, H1, H2, H3, Bullet, Numbered, Checklist, Quote, Rule
}

@Composable
private fun FormattingBar(
    canUndo: Boolean,
    canRedo: Boolean,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    disabled: Boolean,
    onAction: (FormatAction) -> Unit,
) {
    val colors = LocalAppColors.current
    Surface(color = colors.surface, tonalElevation = 0.dp) {
        Column {
            HorizontalDivider(color = colors.outline)
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FormatButton(Icons.AutoMirrored.Filled.Undo, "Undo", enabled = canUndo && !disabled) { onUndo() }
                FormatButton(Icons.AutoMirrored.Filled.Redo, "Redo", enabled = canRedo && !disabled) { onRedo() }
                BarDivider()
                FormatButton(Icons.Default.FormatBold, "Bold", enabled = !disabled) { onAction(FormatAction.Bold) }
                FormatButton(Icons.Default.FormatItalic, "Italic", enabled = !disabled) { onAction(FormatAction.Italic) }
                FormatButton(Icons.Default.FormatUnderlined, "Underline", enabled = !disabled) { onAction(FormatAction.Underline) }
                FormatButton(Icons.Default.FormatStrikethrough, "Strikethrough", enabled = !disabled) { onAction(FormatAction.Strike) }
                BarDivider()
                TextButton(onClick = { onAction(FormatAction.H1) }, enabled = !disabled, contentPadding = PaddingValues(horizontal = 7.dp)) {
                    Text("H1", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = { onAction(FormatAction.H2) }, enabled = !disabled, contentPadding = PaddingValues(horizontal = 7.dp)) {
                    Text("H2", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = { onAction(FormatAction.H3) }, enabled = !disabled, contentPadding = PaddingValues(horizontal = 7.dp)) {
                    Text("H3", color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                BarDivider()
                FormatButton(Icons.AutoMirrored.Filled.FormatListBulleted, "Bullet list", enabled = !disabled) { onAction(FormatAction.Bullet) }
                FormatButton(Icons.Default.FormatListNumbered, "Numbered list", enabled = !disabled) { onAction(FormatAction.Numbered) }
                FormatButton(Icons.Default.Check, "Checklist", enabled = !disabled) { onAction(FormatAction.Checklist) }
                FormatButton(Icons.Default.FormatQuote, "Quote", enabled = !disabled) { onAction(FormatAction.Quote) }
                BarDivider()
                FormatButton(Icons.Default.Code, "Code", enabled = !disabled) { onAction(FormatAction.Code) }
                TextButton(onClick = { onAction(FormatAction.Highlight) }, enabled = !disabled, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("==", color = colors.textSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
                TextButton(onClick = { onAction(FormatAction.Rule) }, enabled = !disabled, contentPadding = PaddingValues(horizontal = 8.dp)) {
                    Text("\u2014", color = colors.textSecondary, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun BarDivider() {
    val colors = LocalAppColors.current
    Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(18.dp).background(colors.outline))
}

@Composable
private fun FormatButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalAppColors.current
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(36.dp)) {
        Icon(
            icon, label,
            tint = if (enabled) colors.textSecondary else colors.textTertiary.copy(alpha = 0.4f),
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
private fun MenuItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    colors: com.mjt.pocketnotes.ui.theme.AppColors,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label, color = if (danger) colors.danger else colors.textPrimary, style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = {
            Icon(icon, null, tint = if (danger) colors.danger else colors.textTertiary, modifier = Modifier.size(17.dp))
        },
        onClick = onClick,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TagsSheet(
    tags: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit,
    suggestions: List<String>,
) {
    val colors = LocalAppColors.current
    var input by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surfaceRaised, dragHandle = { SheetHandle() }) {
        Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 32.dp)) {
            Text("Tags", color = colors.textPrimary, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text("Tags work across folders and make search precise.", color = colors.textTertiary, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Add a tag", color = colors.textTertiary) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = Radii.sm,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent.copy(alpha = 0.5f),
                    unfocusedBorderColor = colors.outline,
                    cursorColor = colors.accent,
                ),
                trailingIcon = {
                    TextButton(onClick = { onAdd(input); input = "" }, enabled = input.isNotBlank()) {
                        Text("Add", color = if (input.isNotBlank()) colors.accent else colors.textTertiary)
                    }
                },
                textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
            )
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    tags.forEach { tag ->
                        TagPill(tag, onRemove = { onRemove(tag) }, removable = true)
                    }
                }
            }
            val unused = suggestions.filter { it !in tags }.take(8)
            if (unused.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text("Used before", color = colors.textTertiary, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    unused.forEach { tag -> TagPill(tag, onClick = { onAdd(tag) }) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolderPickerSheet(
    folders: List<Folder>,
    current: Long?,
    onPick: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalAppColors.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surfaceRaised, dragHandle = { SheetHandle() }) {
        Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
            Text("Move to folder", color = colors.textPrimary, style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().clip(Radii.sm).clickable { onPick(null) }.padding(vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Folder, null, tint = colors.textTertiary, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(11.dp))
                Text("No folder", color = colors.textPrimary, style = MaterialTheme.typography.bodyLarge)
                if (current == null) Spacer(Modifier.weight(1f)).also { Icon(Icons.Default.Check, null, tint = colors.accent, modifier = Modifier.size(17.dp)) }
            }
            folders.forEach { folder ->
                Row(
                    Modifier.fillMaxWidth().clip(Radii.sm).clickable { onPick(folder.id) }.padding(vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Folder, null, tint = colors.textTertiary, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(11.dp))
                    Text(
                        folder.path(folders),
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    if (current == folder.id) Icon(Icons.Default.Check, null, tint = colors.accent, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
private fun SheetHandle() {
    val colors = LocalAppColors.current
    Box(
        Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.width(34.dp).height(4.dp).clip(CircleShape).background(colors.outlineStrong)) }
}

internal suspend fun <T> withContextIo(block: () -> T): T =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { block() }

private fun cursorRange(pair: Pair<String, Int>): Pair<String, IntRange> = pair.first to (pair.second..pair.second)

/** Holds the pending autosave so it survives leaving the editor. */
private class DraftRef {
    var value: Note? = null
}
