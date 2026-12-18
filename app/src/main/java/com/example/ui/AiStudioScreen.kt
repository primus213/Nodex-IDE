package com.example.ui

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CustomAiProviderConfig
import com.example.model.AiActionKind
import com.example.model.AiChatMessage
import com.example.model.TaskBoardItem
import com.example.model.TaskColumn
import com.example.model.TaskPriority
import com.example.model.UiState
import com.example.model.WorkspaceMemory
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NodexAmber
import com.example.ui.theme.NodexEmerald
import com.example.ui.theme.NodexRose
import com.example.viewmodel.NodexViewModel
import org.json.JSONObject

@Composable
fun AiStudioScreen(
    viewModel: NodexViewModel,
    activeWorkspace: String,
    messages: List<AiChatMessage>,
    isStreaming: Boolean,
    aiError: String?,
    tasksState: UiState<List<TaskBoardItem>>,
    memoriesState: UiState<List<WorkspaceMemory>>,
    aiConfig: CustomAiProviderConfig
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = AI Chat, 1 = Task Board, 2 = AI Memory

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("AI Assistant", "Task Board", "AI Memory").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(idx, 3)
                ) {
                    Text(label, maxLines = 1)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when (subTab) {
            0 -> AiChatPanel(
                viewModel = viewModel,
                messages = messages,
                isStreaming = isStreaming,
                aiError = aiError,
                aiConfig = aiConfig
            )
            1 -> AiTaskBoardPanel(
                viewModel = viewModel,
                activeWorkspace = activeWorkspace,
                tasksState = tasksState,
                isStreaming = isStreaming
            )
            2 -> AiMemoryPanel(
                viewModel = viewModel,
                activeWorkspace = activeWorkspace,
                memoriesState = memoriesState
            )
        }
    }
}

@Composable
private fun AiChatPanel(
    viewModel: NodexViewModel,
    messages: List<AiChatMessage>,
    isStreaming: Boolean,
    aiError: String?,
    aiConfig: CustomAiProviderConfig
) {
    var promptText by remember { mutableStateOf("") }
    var selectedAction by remember { mutableStateOf(AiActionKind.GENERATE_CODE) }
    var applyFileDialogCode by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Provider indicator banner
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_ai_emblem_1797597090733),
                    contentDescription = null,
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (aiConfig.useCustomProvider) "${aiConfig.providerName} (${aiConfig.model})" else "Nodex Gemini AI Studio (Built-in)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Context-aware: reads active editor file & workspace AI Memory",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Action Chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AiActionKind.entries.forEach { action ->
                FilterChip(
                    selected = selectedAction == action,
                    onClick = { selectedAction = action },
                    label = { Text(action.label) }
                )
            }
        }

        if (!aiError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(aiError, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.clearAiError() }) { Text("Dismiss") }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                val isUser = msg.role == "user"
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.surfaceContainer
                    ),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                        Text(
                            text = if (isUser) "You • ${msg.actionKind.label}" else "Nodex AI",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (msg.text.isBlank() && isStreaming) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Thinking...", style = MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (!isUser && !msg.suggestedCode.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = { applyFileDialogCode = msg.suggestedCode }) {
                                Icon(Icons.Rounded.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create / Save Code to File")
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                placeholder = { Text("Ask AI (${selectedAction.label})...") },
                maxLines = 3,
                modifier = Modifier.weight(1f).testTag("ai_prompt_input")
            )
            Button(
                onClick = {
                    viewModel.sendAiPrompt(promptText, selectedAction)
                    promptText = ""
                },
                enabled = !isStreaming,
                modifier = Modifier.height(52.dp).testTag("ai_send_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send AI Prompt")
            }
        }
    }

    if (applyFileDialogCode != null) {
        var targetPath by remember { mutableStateOf("GeneratedCode.kt") }
        AlertDialog(
            onDismissRequest = { applyFileDialogCode = null },
            title = { Text("Save AI Code to Workspace") },
            text = {
                OutlinedTextField(
                    value = targetPath,
                    onValueChange = { targetPath = it },
                    label = { Text("Relative File Path") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (targetPath.isNotBlank()) {
                        viewModel.createNewFile(targetPath.trim(), applyFileDialogCode!!)
                        applyFileDialogCode = null
                    }
                }) { Text("Save & Open") }
            },
            dismissButton = { TextButton(onClick = { applyFileDialogCode = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AiTaskBoardPanel(
    viewModel: NodexViewModel,
    activeWorkspace: String,
    tasksState: UiState<List<TaskBoardItem>>,
    isStreaming: Boolean
) {
    var selectedColumn by remember { mutableStateOf(TaskColumn.TODO) }
    var aiGoalInput by remember { mutableStateOf("") }
    var showNewTaskDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // AI Auto-Planner Bar
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = aiGoalInput,
                    onValueChange = { aiGoalInput = it },
                    placeholder = { Text("Auto-plan tasks with AI (e.g. REST API + Auth)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        viewModel.autoPlanTasksWithAi(aiGoalInput)
                        aiGoalInput = ""
                    },
                    enabled = !isStreaming && aiGoalInput.isNotBlank()
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = "AI Plan", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Plan")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TaskColumn.entries.forEach { col ->
                FilterChip(
                    selected = selectedColumn == col,
                    onClick = { selectedColumn = col },
                    label = { Text(col.label) }
                )
            }
            OutlinedButton(onClick = { showNewTaskDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Text("Task")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (tasksState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> Text(tasksState.message, color = MaterialTheme.colorScheme.error)
            is UiState.Success -> {
                val filtered = tasksState.data.filter { it.resolvedColumn() == selectedColumn }
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No tasks in ${selectedColumn.label}. Use AI Plan or + Task above.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filtered, key = { it.id }) { task ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = task.completed,
                                            onCheckedChange = { viewModel.toggleTaskCompletion(task) }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(task.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                            if (task.notes.isNotBlank()) {
                                                Text(task.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        val prioColor = when (task.resolvedPriority()) {
                                            TaskPriority.CRITICAL -> NodexRose
                                            TaskPriority.HIGH -> NodexAmber
                                            TaskPriority.MEDIUM -> MaterialTheme.colorScheme.primary
                                            TaskPriority.LOW -> NodexEmerald
                                        }
                                        Surface(color = prioColor.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                task.resolvedPriority().label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = prioColor,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deleteTask(task.id) }) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Delete Task", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    LinearProgressIndicator(
                                        progress = { (task.progress / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewTaskDialog) {
        var title by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
        var progress by remember { mutableFloatStateOf(0f) }

        AlertDialog(
            onDismissRequest = { showNewTaskDialog = false },
            title = { Text("Add Task to ${selectedColumn.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, minLines = 2)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        TaskPriority.entries.forEach { p ->
                            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                        }
                    }
                    Text("Progress: ${progress.toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(value = progress, onValueChange = { progress = it }, valueRange = 0f..100f)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        viewModel.saveTask(
                            TaskBoardItem(
                                workspaceId = "ws_$activeWorkspace",
                                title = title.trim(),
                                notes = notes.trim(),
                                column = selectedColumn.name,
                                priority = priority.name,
                                progress = progress.toLong(),
                                completed = selectedColumn == TaskColumn.COMPLETED
                            )
                        )
                        showNewTaskDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNewTaskDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AiMemoryPanel(
    viewModel: NodexViewModel,
    activeWorkspace: String,
    memoriesState: UiState<List<WorkspaceMemory>>
) {
    val existing = (memoriesState as? UiState.Success)?.data
        ?.firstOrNull { it.workspaceName == activeWorkspace }
        ?: WorkspaceMemory(id = "mem_ws_$activeWorkspace", workspaceId = "ws_$activeWorkspace", workspaceName = activeWorkspace)

    var goals by remember(existing) { mutableStateOf(existing.projectGoals) }
    var completed by remember(existing) { mutableStateOf(existing.completedTasks) }
    var pending by remember(existing) { mutableStateOf(existing.pendingTasks) }
    var architecture by remember(existing) { mutableStateOf(existing.architectureNotes) }
    var instructions by remember(existing) { mutableStateOf(existing.userInstructions) }
    var preferences by remember(existing) { mutableStateOf(existing.codingPreferences) }
    var showImportDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    viewModel.saveMemory(
                        existing.copy(
                            projectGoals = goals,
                            completedTasks = completed,
                            pendingTasks = pending,
                            architectureNotes = architecture,
                            userInstructions = instructions,
                            codingPreferences = preferences
                        )
                    )
                },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Save, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save Memory")
            }
            OutlinedButton(onClick = { showImportDialog = true }) {
                Icon(Icons.Rounded.Upload, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Import")
            }
            OutlinedButton(onClick = {
                val json = JSONObject().apply {
                    put("workspaceName", activeWorkspace)
                    put("projectGoals", goals)
                    put("completedTasks", completed)
                    put("pendingTasks", pending)
                    put("architectureNotes", architecture)
                    put("userInstructions", instructions)
                    put("codingPreferences", preferences)
                }.toString(2)
                viewModel.fileManager.sharePlainText("Nodex Memory - $activeWorkspace", json)
            }) {
                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Export")
            }
        }

        OutlinedTextField(value = goals, onValueChange = { goals = it }, label = { Text("Project Goals") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = completed, onValueChange = { completed = it }, label = { Text("Completed Tasks") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = pending, onValueChange = { pending = it }, label = { Text("Pending Tasks") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = architecture, onValueChange = { architecture = it }, label = { Text("Architecture Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("User Instructions") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = preferences, onValueChange = { preferences = it }, label = { Text("Coding Preferences") }, minLines = 2, modifier = Modifier.fillMaxWidth())

        if (existing.createdAt != null) {
            TextButton(
                onClick = {
                    viewModel.deleteMemory(existing.id)
                    goals = ""; completed = ""; pending = ""; architecture = ""; instructions = ""; preferences = ""
                }
            ) {
                Icon(Icons.Rounded.Delete, null, tint = NodexRose)
                Spacer(Modifier.width(4.dp))
                Text("Delete Workspace Memory", color = NodexRose)
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }

    if (showImportDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Memory JSON") },
            text = {
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    label = { Text("Paste exported JSON") },
                    minLines = 5,
                    textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily)
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.importMemoryJson(jsonInput)
                    showImportDialog = false
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancel") } }
        )
    }
}
