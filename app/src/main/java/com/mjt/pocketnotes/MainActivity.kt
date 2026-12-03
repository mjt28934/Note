package com.mjt.pocketnotes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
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

private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val Expressive = CubicBezierEasing(0.34f, 1.4f, 0.64f, 1f)
private val SaveGreen = Color(0xFF81D7B2)

private fun Long.cardColor(): Color = CardColors[(toInt().coerceAtLeast(1) - 1) % CardColors.size]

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
    val editingNote = isCreating || editing != null
    val transitionSpec = tween<Float>(durationMillis = 380, easing = Emphasized)
    val slideSpec = tween<IntOffset>(durationMillis = 380, easing = Emphasized)

    fun refresh() = scope.launch { notes = withContext(Dispatchers.IO) { store.all(query, pinnedOnly) } }
    LaunchedEffect(query, pinnedOnly) { refresh() }

    Surface(Modifier.fillMaxSize(), color = Paper) {
        AnimatedContent(
            targetState = editingNote,
            transitionSpec = {
                if (targetState) {
                    (slideInHorizontally(slideSpec) { it / 6 } + fadeIn(transitionSpec)) togetherWith
                        (slideOutHorizontally(slideSpec) { -it / 12 } + fadeOut(transitionSpec) + scaleOut(transitionSpec, 0.97f))
                } else {
                    (slideInHorizontally(slideSpec) { -it / 12 } + fadeIn(transitionSpec) + scaleIn(transitionSpec, 0.97f)) togetherWith
                        (slideOutHorizontally(slideSpec) { it / 6 } + fadeOut(transitionSpec))
                }
            },
            label = "editor screen transition",
        ) { showEditor ->
            if (showEditor) {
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
                    Home(notes, query, pinnedOnly, onQuery = { query = it }, onFilter = { pinnedOnly = it }, onOpen = { editing = it })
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
    }

    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = PanelRaised,
            title = { Text("Delete this note?") },
            text = { Text("This note will be removed from your device.", color = Muted) },
            confirmButton = { TextButton(onClick = { val target = deleteTarget!!; scope.launch { withContext(Dispatchers.IO) { store.delete(target.id) }; deleteTarget = null; isCreating = false; editing = null; refresh() } }) { Text("Delete", color = Color(0xFFFF8A80)) } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Keep note", color = Muted) } },
        )
    }
}

@Composable
private fun Home(
    notes: List<Note>,
    query: String,
    pinnedOnly: Boolean,
    onQuery: (String) -> Unit,
    onFilter: (Boolean) -> Unit,
    onOpen: (Note) -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        val seen = remember { mutableSetOf<Long>() }
        Row(
            Modifier.fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 2.dp)
                .animateContentSize(tween(320, easing = Emphasized)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("YOUR SPACE", color = Violet, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Notes", color = Ink, fontSize = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.2).sp)
                Text("A quieter place for your thoughts.", color = Muted, fontSize = 13.sp)
            }
            Surface(color = Panel, shape = CircleShape) {
                AnimatedContent(
                    targetState = notes.size,
                    transitionSpec = {
                        (slideInVertically(tween(260, easing = Emphasized)) { it / 2 } + fadeIn(tween(260))) togetherWith
                            (slideOutVertically(tween(200)) { -it / 2 } + fadeOut(tween(200)))
                    },
                    label = "note count",
                ) { count ->
                    Text(
                        "$count ${if (count == 1) "note" else "notes"}",
                        Modifier.padding(horizontal = 13.dp, vertical = 8.dp), color = Muted, fontSize = 12.sp,
                    )
                }
            }
        }
        SearchField(query, onQuery)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = !pinnedOnly, onClick = { onFilter(false) },
                label = { Text("All notes") }, shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Panel, selectedContainerColor = Color(0xFF352E50),
                    labelColor = Muted, selectedLabelColor = Ink,
                ),
            )
            FilterChip(
                selected = pinnedOnly, onClick = { onFilter(true) },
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
        AnimatedContent(
            targetState = notes.isEmpty(),
            transitionSpec = { fadeIn(tween(320, easing = Emphasized)) togetherWith fadeOut(tween(180)) },
            modifier = Modifier.fillMaxSize(),
            label = "empty state",
        ) { empty ->
            if (empty) {
                EmptyState(query, pinnedOnly)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 155.dp),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 112.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(notes, key = { _, note -> note.id }) { index, note ->
                        StaggeredIn(index = index, seen = seen, id = note.id) {
                            NoteCard(note, onClick = { onOpen(note) }, modifier = Modifier.animateItem())
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val border by animateColorAsState(if (focused) Violet.copy(alpha = .55f) else Color.Transparent, tween(240), label = "search focus")
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(top = 20.dp, bottom = 18.dp)
            .clip(RoundedCornerShape(18.dp)).background(Panel)
            .border(1.dp, border, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(11.dp))
        BasicTextField(
            query, onQuery, Modifier.weight(1f).onFocusChanged { focused = it.isFocused }, singleLine = true,
            textStyle = TextStyle(color = Ink, fontSize = 15.sp),
            decorationBox = { inner ->
                if (query.isEmpty()) Text("Search your notes", color = Muted, fontSize = 15.sp)
                inner()
            },
        )
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = scaleIn(tween(220, easing = Expressive)) + fadeIn(tween(160)),
            exit = scaleOut(tween(140)) + fadeOut(tween(140)),
        ) {
            Icon(Icons.Default.Close, "Clear search", Modifier.size(20.dp).clickable { onQuery("") }, tint = Muted)
        }
    }
}

@Composable
private fun EmptyState(query: String, pinnedOnly: Boolean) {
    val empty = query.isBlank() && !pinnedOnly
    val float = rememberInfiniteTransition(label = "empty state float")
    val lift by float.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "empty state lift",
    )
    Column(
        Modifier.fillMaxSize().padding(bottom = 54.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(82.dp).graphicsLayer { translationY = lift * -7f }
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF2E2745), Color(0xFF232840)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (empty) Icons.Default.Edit else Icons.Default.Search, null, tint = Violet, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(if (empty) "A clear page" else "Nothing found", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(7.dp))
        Text(
            if (empty) "Capture a thought before it slips away." else "Try another search or filter.",
            color = Muted, fontSize = 14.sp, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun StaggeredIn(index: Int, seen: MutableSet<Long>, id: Long, content: @Composable () -> Unit) {
    val animate = remember { seen.add(id) }
    val progress = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (!animate) return@LaunchedEffect
        delay((index.coerceAtMost(8) * 45).toLong())
        progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
    }
    Box(
        Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 26f
            scaleX = 0.96f + progress.value * 0.04f
            scaleY = 0.96f + progress.value * 0.04f
        },
    ) { content() }
}

@Composable
private fun NoteCard(note: Note, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth by animateFloatAsState(if (pressed) 0.965f else 1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessHigh), label = "card press")
    val cardColor by animateColorAsState(
        targetValue = note.id.cardColor(),
        label = "note card color",
    )
    val edge by animateColorAsState(if (pressed) Violet.copy(alpha = .28f) else Color.White.copy(alpha = .045f), tween(220), label = "card edge")
    Column(
        modifier.fillMaxWidth().heightIn(min = 172.dp)
            .graphicsLayer { scaleX = depth; scaleY = depth }
            .clip(RoundedCornerShape(21.dp))
            .background(cardColor)
            .border(1.dp, edge, RoundedCornerShape(21.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(note.updatedAt.toDateLabel(), color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            AnimatedVisibility(note.pinned, enter = scaleIn(tween(260, easing = Expressive)) + fadeIn(tween(180)), exit = scaleOut(tween(150)) + fadeOut(tween(150))) {
                Icon(Icons.Default.PushPin, "Pinned", tint = Violet, modifier = Modifier.size(15.dp))
            }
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
                val dotColor by animateColorAsState(if (saved) SaveGreen else Violet, tween(280, easing = Emphasized), label = "save dot")
                val pulse = rememberInfiniteTransition(label = "save pulse")
                val dotScale by pulse.animateFloat(
                    1f, if (saved) 1f else 1.7f,
                    infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "save dot scale",
                )
                Box(Modifier.size(9.dp), contentAlignment = Alignment.Center) {
                    if (!saved) Box(Modifier.size(7.dp).graphicsLayer { scaleX = dotScale; scaleY = dotScale; alpha = 2f - dotScale }.clip(CircleShape).background(Violet))
                    Box(Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                }
                Spacer(Modifier.width(8.dp))
                AnimatedContent(
                    targetState = saved,
                    transitionSpec = {
                        (slideInVertically(tween(240, easing = Emphasized)) { it } + fadeIn(tween(180))) togetherWith
                            (slideOutVertically(tween(180)) { -it } + fadeOut(tween(160)))
                    },
                    label = "save label",
                ) { isSaved ->
                    Text(if (isSaved) "Saved on this device" else "Saving…", color = Muted, fontSize = 13.sp)
                }
            }
            val pinScale by animateFloatAsState(
                targetValue = if (pinned) 1f else 0.88f,
                animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium),
                label = "pin scale",
            )
            IconButton(onClick = { pinned = !pinned }) {
                Icon(
                    Icons.Default.PushPin, "Toggle pin",
                    tint = if (pinned) Violet else Muted,
                    modifier = Modifier.graphicsLayer { scaleX = pinScale; scaleY = pinScale },
                )
            }
            if (original != null) IconButton(onClick = { onDelete(note) }) { Icon(Icons.Default.DeleteOutline, "Delete note", tint = Muted) }
            IconButton(
                onClick = { onBack(Note(noteId, title, body, original?.updatedAt ?: System.currentTimeMillis(), pinned)) },
                colors = IconButtonDefaults.iconButtonColors(containerColor = Color(0xFF2B2545)),
                modifier = Modifier.size(38.dp),
            ) { Icon(Icons.Default.Check, "Done", tint = Violet, modifier = Modifier.size(19.dp)) }
        }
        HorizontalDivider(color = Color.White.copy(alpha = .08f))
        BasicTextField(
            value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 26.dp).padding(top = 30.dp),
            textStyle = TextStyle(color = Ink, fontSize = 29.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold),
            decorationBox = { inner ->
                Box {
                    if (title.isEmpty()) {
                        val pulse = rememberInfiniteTransition(label = "title placeholder")
                        val placeholderAlpha by pulse.animateFloat(0.38f, 0.7f, infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "title placeholder alpha")
                        Text("Title", color = Muted.copy(alpha = placeholderAlpha), fontSize = 29.sp, fontWeight = FontWeight.Bold)
                    }
                    inner()
                }
            },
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
