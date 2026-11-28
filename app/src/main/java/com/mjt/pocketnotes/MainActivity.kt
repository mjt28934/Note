package com.mjt.pocketnotes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF21232B)
private val Muted = Color(0xFF85858B)
private val Paper = Color(0xFFF7F5F0)
private val Violet = Color(0xFF6659D9)
private val CardColors = listOf(Color(0xFFE9E4FA), Color(0xFFF5E7D7), Color(0xFFE0EEE7), Color(0xFFF4E2E4), Color(0xFFE2EBF2))

class MainActivity : ComponentActivity() {
    private lateinit var store: NoteStore
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = NoteStore(this)
        setContent { MaterialTheme { PocketNotes(store) } }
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
                Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("YOUR SPACE", color = Violet, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                        Text("Notes", color = Ink, fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
                    }
                    Text("${notes.size} ${if (notes.size == 1) "note" else "notes"}", color = Muted, fontSize = 13.sp)
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp).clip(RoundedCornerShape(18.dp)).background(Color.White).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(query, { query = it }, Modifier.weight(1f), singleLine = true, textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 15.sp), decorationBox = { inner ->
                        if (query.isEmpty()) Text("Search your notes", color = Muted, fontSize = 15.sp)
                        inner()
                    })
                    AnimatedVisibility(query.isNotEmpty()) {
                        Icon(Icons.Default.Close, "Clear search", Modifier.size(20.dp).clickable { query = "" }, tint = Muted)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${if (pinnedOnly) "Pinned" else "All notes"}", color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    FilterChip(selected = pinnedOnly, onClick = { pinnedOnly = !pinnedOnly }, label = { Text(if (pinnedOnly) "Pinned" else "All") }, leadingIcon = { Icon(if (pinnedOnly) Icons.Default.PushPin else Icons.AutoMirrored.Filled.Sort, null, Modifier.size(16.dp)) }, shape = CircleShape)
                }
                if (notes.isEmpty()) {
                    Column(Modifier.fillMaxSize().padding(bottom = 60.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Box(Modifier.size(76.dp).clip(CircleShape).background(Color(0xFFECE8FA)), contentAlignment = Alignment.Center) {
                            Text(if (query.isBlank() && !pinnedOnly) "✎" else "⌕", color = Violet, fontSize = 36.sp)
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(if (query.isBlank() && !pinnedOnly) "A clear page" else "Nothing found", color = Ink, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text(if (query.isBlank() && !pinnedOnly) "Capture a thought before it slips away." else "Try another search or filter.", color = Muted, fontSize = 14.sp)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 155.dp),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 110.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(notes, key = { it.id }) { note -> NoteCard(note, Modifier.animateItem().clickable { editing = note }) }
                    }
                }
            }
            FloatingActionButton(onClick = { editing = null; isCreating = true }, modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(24.dp), containerColor = Violet, contentColor = Color.White, shape = CircleShape) {
                Icon(Icons.Default.Add, "Create note", Modifier.size(26.dp))
            }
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
    Column(modifier.fillMaxWidth().heightIn(min = 168.dp).clip(RoundedCornerShape(22.dp)).background(CardColors[(note.id.toInt().coerceAtLeast(1) - 1) % CardColors.size]).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(note.updatedAt.toDateLabel(), color = Ink.copy(alpha = .56f), fontSize = 11.sp, modifier = Modifier.weight(1f))
            if (note.pinned) Icon(Icons.Default.PushPin, "Pinned", tint = Violet, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.height(13.dp))
        Text(note.title.ifBlank { "Untitled" }, color = Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(7.dp))
        Text(note.body.ifBlank { "No additional text" }, color = Ink.copy(alpha = .68f), fontSize = 13.sp, lineHeight = 19.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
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
            Text(if (saved) "Saved on this device" else "Saving…", Modifier.weight(1f), color = Muted, fontSize = 13.sp)
            IconButton(onClick = { pinned = !pinned }) { Icon(Icons.Default.PushPin, "Toggle pin", tint = if (pinned) Violet else Muted) }
            if (original != null) IconButton(onClick = { onDelete(note) }) { Icon(Icons.Default.DeleteOutline, "Delete note", tint = Muted) }
            IconButton(onClick = { onBack(Note(noteId, title, body, original?.updatedAt ?: System.currentTimeMillis(), pinned)) }) { Icon(Icons.Default.Check, "Done", tint = Violet) }
        }
        HorizontalDivider(color = Ink.copy(alpha = .08f))
        BasicTextField(
            value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 26.dp).padding(top = 30.dp),
            textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 29.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
            decorationBox = { inner -> Box { if (title.isEmpty()) Text("Title", color = Muted.copy(alpha = .65f), fontSize = 29.sp, fontWeight = FontWeight.Bold); inner() } },
        )
        Spacer(Modifier.height(18.dp))
        BasicTextField(
            value = body, onValueChange = { body = it }, modifier = Modifier.fillMaxSize().padding(horizontal = 26.dp),
            textStyle = androidx.compose.ui.text.TextStyle(color = Ink.copy(alpha = .88f), fontSize = 17.sp, lineHeight = 27.sp),
            decorationBox = { inner -> Box { if (body.isEmpty()) Text("Start writing…", color = Muted.copy(alpha = .7f), fontSize = 17.sp); inner() } },
        )
    }
}

private fun Long.toDateLabel(): String = SimpleDateFormat("MMM d · h:mm a", Locale.getDefault()).format(Date(this))
