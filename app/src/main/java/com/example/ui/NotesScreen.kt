package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.SecurityUtils
import com.example.model.NoteItem
import com.example.model.NoteType
import com.example.model.UiState
import com.example.ui.theme.NodexAmber
import com.example.ui.theme.NodexCyan
import com.example.ui.theme.NodexEmerald
import com.example.ui.theme.NodexRose
import com.example.viewmodel.NodexViewModel
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@Composable
fun NotesScreen(
    viewModel: NodexViewModel,
    notesState: UiState<List<NoteItem>>,
    autoSaveEnabled: Boolean
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf<NoteType?>(null) }
    var editingNote by remember { mutableStateOf<NoteItem?>(null) }
    var unlockTarget by remember { mutableStateOf<NoteItem?>(null) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    if (editingNote != null) {
        BackHandler { editingNote = null }
        NoteEditorDetail(
            initialNote = editingNote!!,
            viewModel = viewModel,
            autoSaveEnabled = autoSaveEnabled,
            onBack = { editingNote = null }
        )
        return
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editingNote = NoteItem(title = "New Note", noteType = NoteType.MARKDOWN.name) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_note_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "New Note")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search notes, tags, or checklists...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("notes_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTypeFilter == null,
                    onClick = { selectedTypeFilter = null },
                    label = { Text("All") }
                )
                NoteType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedTypeFilter == type,
                        onClick = { selectedTypeFilter = if (selectedTypeFilter == type) null else type },
                        label = { Text(type.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (notesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(notesState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    val filtered = notesState.data.filter { note ->
                        val matchesType = selectedTypeFilter == null || note.resolvedType() == selectedTypeFilter
                        val matchesQuery = searchQuery.isBlank() ||
                            note.title.contains(searchQuery, ignoreCase = true) ||
                            (!note.locked && note.content.contains(searchQuery, ignoreCase = true))
                        matchesType && matchesQuery
                    }

                    if (filtered.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Rounded.NoteAlt, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No notes yet. Tap + to create Rich Text, Markdown, Voice, Checklist, or Drawing notes.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 84.dp)
                        ) {
                            items(filtered, key = { it.id }) { note ->
                                Card(
                                    onClick = {
                                        if (note.locked) {
                                            pinInput = ""
                                            pinError = null
                                            unlockTarget = note
                                        } else {
                                            editingNote = note
                                        }
                                    },
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                if (note.locked) {
                                                    Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = NodexAmber, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                }
                                                if (note.pinned) {
                                                    Icon(Icons.Rounded.PushPin, contentDescription = "Pinned", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                }
                                                Text(
                                                    text = note.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = note.resolvedType().label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = if (note.locked) "Protected note • Tap to enter PIN" else note.content.ifBlank { "Tap to edit..." },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (unlockTarget != null) {
        AlertDialog(
            onDismissRequest = { unlockTarget = null },
            title = { Text("Unlock Protected Note") },
            text = {
                Column {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it; pinError = null },
                        label = { Text("Enter Note PIN / Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    if (pinError != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(pinError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val target = unlockTarget!!
                    if (SecurityUtils.sha256(pinInput) == target.pinHash || target.pinHash.isNullOrBlank()) {
                        editingNote = target
                        unlockTarget = null
                    } else {
                        pinError = "Incorrect PIN"
                    }
                }) { Text("Unlock") }
            },
            dismissButton = {
                TextButton(onClick = { unlockTarget = null }) { Text("Cancel") }
            }
        )
    }
}

private data class DrawStroke(val colorHex: Long, val width: Float, val points: List<Pair<Float, Float>>)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteEditorDetail(
    initialNote: NoteItem,
    viewModel: NodexViewModel,
    autoSaveEnabled: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var noteId by remember { mutableStateOf(initialNote.id) }
    var title by remember { mutableStateOf(initialNote.title) }
    var content by remember { mutableStateOf(initialNote.content) }
    var noteType by remember { mutableStateOf(initialNote.resolvedType()) }
    var locked by remember { mutableStateOf(initialNote.locked) }
    var pinHash by remember { mutableStateOf(initialNote.pinHash) }
    var pinned by remember { mutableStateOf(initialNote.pinned) }
    var audioPath by remember { mutableStateOf(initialNote.audioPath) }
    var showPreview by remember { mutableStateOf(false) }
    var showLockDialog by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }

    // Checklist state
    val checklist = remember { mutableStateListOf<String>().apply { addAll(initialNote.checklistItems) } }
    var newChecklistItem by remember { mutableStateOf("") }

    // Drawing state
    val strokes = remember {
        mutableStateListOf<DrawStroke>().apply {
            if (!initialNote.drawingData.isNullOrBlank()) {
                runCatching {
                    val arr = JSONArray(initialNote.drawingData)
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val ptsArr = obj.getJSONArray("pts")
                        val pts = (0 until ptsArr.length()).map { j ->
                            val p = ptsArr.getJSONArray(j)
                            p.getDouble(0).toFloat() to p.getDouble(1).toFloat()
                        }
                        add(DrawStroke(obj.getLong("c"), obj.getDouble("w").toFloat(), pts))
                    }
                }
            }
        }
    }
    var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var brushColor by remember { mutableStateOf(NodexCyan) }
    var brushSize by remember { mutableIntStateOf(6) }

    // Voice Recording & Playback
    var isRecording by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorder?.release() }
            runCatching { player?.release() }
        }
    }

    fun buildCurrentNote(): NoteItem {
        val drawingJson = if (strokes.isEmpty()) initialNote.drawingData else {
            val arr = JSONArray()
            strokes.forEach { st ->
                val pts = JSONArray()
                st.points.forEach { (x, y) -> pts.put(JSONArray().apply { put(x); put(y) }) }
                arr.put(JSONObject().apply {
                    put("c", st.colorHex)
                    put("w", st.width)
                    put("pts", pts)
                })
            }
            arr.toString()
        }
        return initialNote.copy(
            id = noteId,
            title = title.ifBlank { "Untitled Note" },
            content = content,
            noteType = noteType.name,
            locked = locked,
            pinHash = pinHash,
            pinned = pinned,
            checklistItems = checklist.toList(),
            audioPath = audioPath,
            drawingData = drawingJson
        )
    }

    LaunchedEffect(title, content, noteType, checklist.size, strokes.size, pinned, locked) {
        if (autoSaveEnabled && noteId.isNotBlank()) {
            delay(1500L)
            viewModel.saveNote(buildCurrentNote())
        }
    }

    fun startRecordingAudio() {
        val fileName = "voice_${System.currentTimeMillis()}.m4a"
        val outFile = File(viewModel.fileManager.voiceNotesRoot, fileName)
        runCatching {
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setOutputFile(outFile.absolutePath)
            rec.prepare()
            rec.start()
            recorder = rec
            audioPath = fileName
            isRecording = true
        }.onFailure {
            viewModel.showStatus("Microphone unavailable: ${it.localizedMessage}")
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startRecordingAudio()
        else viewModel.showStatus("Microphone permission is required for voice notes.")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Note Studio") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { pinned = !pinned }) {
                        Icon(Icons.Rounded.PushPin, contentDescription = "Pin Note", tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = {
                        if (locked) {
                            locked = false
                            pinHash = null
                        } else {
                            newPin = ""
                            showLockDialog = true
                        }
                    }) {
                        Icon(if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, contentDescription = "Lock Note")
                    }
                    IconButton(onClick = {
                        val pdf = viewModel.fileManager.exportTextAsPdf(title.ifBlank { "Note" }, content)
                        viewModel.fileManager.shareFile(pdf, "application/pdf")
                    }) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Export PDF")
                    }
                    IconButton(onClick = {
                        viewModel.fileManager.sharePlainText(title, content)
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share Note")
                    }
                    IconButton(onClick = {
                        viewModel.saveNote(buildCurrentNote())
                    }) {
                        Icon(Icons.Rounded.Save, contentDescription = "Save Note")
                    }
                    if (noteId.isNotBlank()) {
                        IconButton(onClick = {
                            viewModel.deleteNote(noteId)
                            onBack()
                        }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete Note", tint = NodexRose)
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Note Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NoteType.entries.forEach { t ->
                    FilterChip(
                        selected = noteType == t,
                        onClick = { noteType = t },
                        label = { Text(t.label) }
                    )
                }
            }

            // Formatting & Preview Toolbar for Rich Text / Markdown
            if (noteType == NoteType.RICH_TEXT || noteType == NoteType.MARKDOWN) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("H1" to "# ", "Bold" to "**text**", "Italic" to "*text*", "Code" to "`code`", "Quote" to "> ", "List" to "- ").forEach { (label, snippet) ->
                        OutlinedButton(onClick = { content = if (content.isBlank()) snippet else "$content\n$snippet" }) {
                            Text(label)
                        }
                    }
                    FilterChip(
                        selected = showPreview,
                        onClick = { showPreview = !showPreview },
                        label = { Text("Preview") }
                    )
                }
                if (showPreview) {
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        MarkdownPreviewPane(markdown = content, modifier = Modifier.fillMaxWidth().height(260.dp))
                    }
                } else {
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Write Markdown or Rich Text...") },
                        minLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Checklist / To-Do Mode
            if (noteType == NoteType.CHECKLIST) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newChecklistItem,
                        onValueChange = { newChecklistItem = it },
                        label = { Text("New checklist item") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        if (newChecklistItem.isNotBlank()) {
                            checklist.add("[ ] ${newChecklistItem.trim()}")
                            newChecklistItem = ""
                        }
                    }) { Text("Add") }
                }
                checklist.forEachIndexed { idx, entry ->
                    val checked = entry.startsWith("[x] ")
                    val textBody = entry.removePrefix("[x] ").removePrefix("[ ] ")
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                checklist[idx] = if (isChecked) "[x] $textBody" else "[ ] $textBody"
                            }
                        )
                        Text(textBody, modifier = Modifier.weight(1f))
                        IconButton(onClick = { checklist.removeAt(idx) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove Item", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Voice Note Mode
            if (noteType == NoteType.VOICE) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Voice Memo Studio", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = {
                                if (isRecording) {
                                    runCatching { recorder?.stop(); recorder?.release() }
                                    recorder = null
                                    isRecording = false
                                    viewModel.showStatus("Voice note saved")
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startRecordingAudio()
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }) {
                                Icon(if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isRecording) "Stop Recording" else "Record Voice")
                            }

                            if (!audioPath.isNullOrBlank()) {
                                OutlinedButton(onClick = {
                                    val file = File(viewModel.fileManager.voiceNotesRoot, audioPath!!)
                                    if (isPlaying) {
                                        runCatching { player?.stop(); player?.release() }
                                        player = null
                                        isPlaying = false
                                    } else if (file.exists()) {
                                        runCatching {
                                            player = MediaPlayer().apply {
                                                setDataSource(file.absolutePath)
                                                prepare()
                                                setOnCompletionListener { isPlaying = false }
                                                start()
                                            }
                                            isPlaying = true
                                        }
                                    }
                                }) {
                                    Icon(if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (isPlaying) "Stop" else "Play")
                                }
                            }
                        }
                        if (!audioPath.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Recorded file: $audioPath", style = MaterialTheme.typography.labelMedium, color = NodexEmerald)
                        }
                    }
                }
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Voice Transcript / Accompanying Notes") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Drawing Note Mode
            if (noteType == NoteType.DRAWING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(NodexCyan, Color(0xFF6B727D), NodexAmber, NodexRose, NodexEmerald).forEach { col ->
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .padding(8.dp)
                                    .clip(CircleShape)
                                    .background(col)
                                    .clickable { brushColor = col }
                            )
                        }
                    }
                    Row {
                        IconButton(onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) }) {
                            Icon(Icons.Rounded.Undo, contentDescription = "Undo Stroke")
                        }
                        IconButton(onClick = { strokes.clear() }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Clear Canvas")
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF040507))
                        .pointerInput(brushColor, brushSize) {
                            detectDragGestures(
                                onDragStart = { offset -> activePoints = listOf(offset.x to offset.y) },
                                onDrag = { change, _ ->
                                    change.consume()
                                    activePoints = activePoints + (change.position.x to change.position.y)
                                },
                                onDragEnd = {
                                    if (activePoints.size > 1) {
                                        strokes.add(DrawStroke(brushColor.value.toLong(), brushSize.toFloat(), activePoints))
                                    }
                                    activePoints = emptyList()
                                }
                            )
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        fun drawList(pts: List<Pair<Float, Float>>, color: Color, width: Float) {
                            if (pts.size < 2) return
                            val path = Path().apply {
                                moveTo(pts.first().first, pts.first().second)
                                pts.drop(1).forEach { (x, y) -> lineTo(x, y) }
                            }
                            drawPath(path, color = color, style = Stroke(width = width, cap = StrokeCap.Round))
                        }
                        strokes.forEach { st ->
                            drawList(st.points, Color(st.colorHex.toULong()), st.width)
                        }
                        if (activePoints.isNotEmpty()) {
                            drawList(activePoints, brushColor, brushSize.toFloat())
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showLockDialog) {
        AlertDialog(
            onDismissRequest = { showLockDialog = false },
            title = { Text("Protect Note with PIN") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { newPin = it },
                    label = { Text("Enter PIN / Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newPin.isNotBlank()) {
                        pinHash = SecurityUtils.sha256(newPin)
                        locked = true
                        showLockDialog = false
                    }
                }) { Text("Lock Note") }
            },
            dismissButton = {
                TextButton(onClick = { showLockDialog = false }) { Text("Cancel") }
            }
        )
    }
}
