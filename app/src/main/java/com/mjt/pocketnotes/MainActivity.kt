package com.mjt.pocketnotes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFFF1EFF8)
private val Muted = Color(0xFFAAA8B8)
private val Paper = Color(0xFF101116)
private val Panel = Color(0xFF1A1B23)
private val PanelRaised = Color(0xFF22232D)
private val Violet = Color(0xFFAD98FF)
private val CardColors = listOf(
    Color(0xFF242236), Color(0xFF2A241F), Color(0xFF1E2B29), Color(0xFF2B2228), Color(0xFF202934),
)

class MainActivity : ComponentActivity() {
    private lateinit var store: NoteStore
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = NoteStore(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Violet,
                    onPrimary = Color(0xFF211A3B),
                    secondary = Color(0xFF94D7C3),
                    background = Paper,
                    surface = Panel,
                    surfaceVariant = PanelRaised,
                    onSurface = Ink,
                    onBackground = Ink,
                    onSurfaceVariant = Muted,
                    outline = Color(0xFF393A46),
                    error = Color(0xFFFFB4AB),
                ),
            ) { PocketNotes(store) }
        }
    }
    override fun onDestroy() { store.close(); super.onDestroy() }
}

@Composable
private fun PocketNotes(store: NoteStore) {
    val scope = rememberCoroutineScope()
    var notes by remember { mutableStateOf(emptyList<Note>()) }
    var query by remember { mutableStateOf("") }
    var pinnedOnly by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Note?>(null) }
    var isCreating by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Note?>(null) }

    fun refresh() = scope.launch { notes = withContext(Dispatchers.IO) { store.all(query, pinnedOnly) } }
    LaunchedEffect(query, pinnedOnly) { refresh() }

    Surface(Modifier.fillMaxSize(), color = Paper) {
        if (isCreating || editing != null) {
            Editor(
                original = editing,
                onBack = { note -> scope.launch {
                    if (note.title.isNotBlank() || note.body.isNotBlank()) withContext(Dispatchers.IO) { store.save(note) }
                    isCreating = false; editing = null; refresh()
                } },
                onSave = { note -> withContext(Dispatchers.IO) { store.save(note) }.also { refresh() } },
                onDelete = { note -> deleteTarget = note },
            )
        } else {
            Box(Modifier.fillMaxSize()) {
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("YOUR SPACE", color = Violet, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text("Notes", color = Ink, fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp)
                            Text("A quieter place for your thoughts.", color = Muted, fontSize = 13.sp)
                        }
                        Surface(color = Panel, shape = CircleShape) {
                            Text(
                                "${notes.size} ${if (notes.size == 1) "note" else "notes"}",
                                Modifier.padding(horizontal = 13.dp, vertical = 8.dp), color = Muted, fontSize = 12.sp,
                            )
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 20.dp, bottom = 18.dp)
                            .clip(RoundedCornerShape(18.dp)).background(Panel).padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(11.dp))
                        BasicTextField(
                            query, { query = it }, Modifier.weight(1f), singleLine = true,
                            textStyle = TextStyle(color = Ink, fontSize = 15.sp),
                            decorationBox = { inner ->
                                if (query.isEmpty()) Text("Search your notes", color = Muted, fontSize = 15.sp)
                                inner()
                            },
                        )
                        AnimatedVisibility(query.isNotEmpty()) {
                            Icon(Icons.Default.Close, "Clear search", Modifier.size(20.dp).clickable { query = "" }, tint = Muted)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = !pinnedOnly, onClick = { pinnedOnly = false },
                            label = { Text("All notes") }, shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Panel, selectedContainerColor = Color(0xFF352E50),
                                labelColor = Muted, selectedLabelColor = Ink,
                            ),
                        )
                        FilterChip(
                            selected = pinnedOnly, onClick = { pinnedOnly = true },
                            label = { Text("Pinned") },
                            leadingIcon = { Icon(Icons.Default.PushPin, null, Modifier.size(15.dp)) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = Panel, selectedContainerColor = Color(0xFF352E50),
                                labelColor = Muted, selectedLabelColor = Ink,
                                selectedLeadingIconColor = Violet,
                            ),
                        )
                    }
                    if (notes.isEmpty()) {
                        Column(
                            Modifier.fillMaxSize().padding(bottom = 54.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                Modifier.size(82.dp).clip(RoundedCornerShape(28.dp)).background(Color(0xFF28233A)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.Edit, null, tint = Violet, modifier = Modifier.size(34.dp))
                            }
                            Spacer(Modifier.height(20.dp))
                            Text(if (query.isBlank() && !pinnedOnly) "A clear page" else "Nothing found", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(7.dp))
                            Text(
                                if (query.isBlank() && !pinnedOnly) "Capture a thought before it slips away." else "Try another search or filter.",
                                color = Muted, fontSize = 14.sp,
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 155.dp),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 112.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(notes, key = { it.id }) { note -> NoteCard(note, Modifier.animateItem().clickable { editing = note }) }
                        }
                    }
                }
                ExtendedFloatingActionButton(
                    onClick = { editing = null; isCreating = true },
                    modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(22.dp),
                    icon = { Icon(Icons.Default.Add, null) },
                    text = { Text("New note", fontWeight = FontWeight.SemiBold) },
                    containerColor = Violet, contentColor = Color(0xFF211A3B),
                    shape = RoundedCornerShape(18.dp),
                )
            }
        }
    }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete this note?") },
            text = { Text("This note will be removed from your device.") },
            confirmButton = { TextButton(onClick = { val target = deleteTarget!!; scope.launch { withContext(Dispatchers.IO) { store.delete(target.id) }; deleteTarget = null; isCreating = false; editing = null; refresh() } }) { Text("Delete", color = Color(0xFFB64242)) } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Keep note") } },
        )
    }
}

@Composable
private fun NoteCard(note: Note, modifier: Modifier = Modifier) {
    val cardColor by animateColorAsState(
        targetValue = CardColors[(note.id.toInt().coerceAtLeast(1) - 1) % CardColors.size],
        label = "note card color",
    )
    Column(
        modifier.fillMaxWidth().heightIn(min = 172.dp)
            .clip(RoundedCornerShape(21.dp))
            .background(cardColor)
            .border(1.dp, Color.White.copy(alpha = .045f), RoundedCornerShape(21.dp))
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(note.updatedAt.toDateLabel(), color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            if (note.pinned) Icon(Icons.Default.PushPin, "Pinned", tint = Violet, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.height(13.dp))
        Text(note.title.ifBlank { "Untitled" }, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(7.dp))
        Text(note.body.ifBlank { "No additional text" }, color = Ink.copy(alpha = .72f), fontSize = 13.sp, lineHeight = 19.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Editor(original: Note?, onBack: (Note) -> Unit, onSave: suspend (Note) -> Note, onDelete: (Note) -> Unit) {
    var title by remember(original?.id) { mutableStateOf(original?.title.orEmpty()) }
    var body by remember(original?.id) { mutableStateOf(original?.body.orEmpty()) }
    var pinned by remember(original?.id) { mutableStateOf(original?.pinned ?: false) }
    var noteId by remember(original?.id) { mutableLongStateOf(original?.id ?: 0L) }
    var saved by remember { mutableStateOf(true) }
    val note = Note(noteId, title, body, original?.updatedAt ?: System.currentTimeMillis(), pinned)

    LaunchedEffect(title, body, pinned) {
        if (title.isBlank() && body.isBlank()) return@LaunchedEffect
        saved = false
        delay(650)
        val persisted = onSave(note)
        noteId = persisted.id
        saved = true
    }
    BackHandler { onBack(Note(noteId, title, body, original?.updatedAt ?: System.currentTimeMillis(), pinned)) }
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onBack(Note(noteId, title, body, original?.updatedAt ?: System.currentTimeMillis(), pinned)) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Ink) }
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (saved) Color(0xFF81D7B2) else Violet))
                Spacer(Modifier.width(8.dp))
                Text(if (saved) "Saved on this device" else "Saving…", color = Muted, fontSize = 13.sp)
            }
            IconButton(onClick = { pinned = !pinned }) { Icon(Icons.Default.PushPin, "Toggle pin", tint = if (pinned) Violet else Muted) }
            if (original != null) IconButton(onClick = { onDelete(note) }) { Icon(Icons.Default.DeleteOutline, "Delete note", tint = Muted) }
            IconButton(onClick = { onBack(Note(noteId, title, body, original?.updatedAt ?: System.currentTimeMillis(), pinned)) }) { Icon(Icons.Default.Check, "Done", tint = Violet) }
        }
        HorizontalDivider(color = Color.White.copy(alpha = .08f))
        BasicTextField(
            value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 26.dp).padding(top = 30.dp),
            textStyle = TextStyle(color = Ink, fontSize = 29.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
            decorationBox = { inner -> Box { if (title.isEmpty()) Text("Title", color = Muted.copy(alpha = .65f), fontSize = 29.sp, fontWeight = FontWeight.Bold); inner() } },
        )
        Spacer(Modifier.height(18.dp))
        BasicTextField(
            value = body, onValueChange = { body = it }, modifier = Modifier.fillMaxSize().padding(horizontal = 26.dp),
            textStyle = TextStyle(color = Ink.copy(alpha = .92f), fontSize = 17.sp, lineHeight = 27.sp),
            decorationBox = { inner -> Box { if (body.isEmpty()) Text("Start writing…", color = Muted.copy(alpha = .7f), fontSize = 17.sp); inner() } },
        )
    }
}

private fun Long.toDateLabel(): String = SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()).format(Date(this))
