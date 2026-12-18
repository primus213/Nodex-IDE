package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.CustomAiProviderConfig
import com.example.core.NodexSettings
import com.example.core.PreferencesStore
import com.example.data.AiRepository
import com.example.data.NodexLocalRepository
import com.example.data.TerminalAndGitEngine
import com.example.data.WorkspaceFileManager
import com.example.model.AiActionKind
import com.example.model.AiChatMessage
import com.example.model.BackupEntry
import com.example.model.BuildDashboardState
import com.example.model.DiffLine
import com.example.model.EditorPaneState
import com.example.model.EditorTab
import com.example.model.GitCommitEntry
import com.example.model.GitStatusItem
import com.example.model.NodexExtension
import com.example.model.NoteItem
import com.example.model.PreviewPaneMode
import com.example.model.ProjectWorkspace
import com.example.model.SplitLayoutMode
import com.example.model.TaskBoardItem
import com.example.model.TaskColumn
import com.example.model.TerminalLine
import com.example.model.UiState
import com.example.model.WorkspaceFileNode
import com.example.model.WorkspaceMemory
import com.example.ui.SyntaxHighlighter
import com.example.ui.theme.CustomThemeConfig
import com.example.ui.theme.NodexThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.UUID

class NodexViewModel(
    private val localRepo: NodexLocalRepository,
    val fileManager: WorkspaceFileManager,
    private val aiRepository: AiRepository,
    private val terminalGitEngine: TerminalAndGitEngine,
    private val preferencesStore: PreferencesStore
) : ViewModel() {

    val settings: StateFlow<NodexSettings> = preferencesStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NodexSettings())

    val notesState: StateFlow<UiState<List<NoteItem>>> = localRepo.observeNotes()
        .map<List<NoteItem>, UiState<List<NoteItem>>> { list ->
            UiState.Success(list.sortedWith(compareByDescending<NoteItem> { it.pinned }.thenByDescending { it.updatedAt ?: 0L }))
        }
        .catch { error -> emit(unwrapLocalError(error, "notes")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val tasksState: StateFlow<UiState<List<TaskBoardItem>>> = localRepo.observeTasks()
        .map<List<TaskBoardItem>, UiState<List<TaskBoardItem>>> { list ->
            UiState.Success(list.sortedByDescending { it.updatedAt ?: 0L })
        }
        .catch { error -> emit(unwrapLocalError(error, "tasks")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val memoriesState: StateFlow<UiState<List<WorkspaceMemory>>> = localRepo.observeMemories()
        .map<List<WorkspaceMemory>, UiState<List<WorkspaceMemory>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapLocalError(error, "memories")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val workspacesState: StateFlow<UiState<List<ProjectWorkspace>>> = localRepo.observeWorkspaces()
        .map<List<ProjectWorkspace>, UiState<List<ProjectWorkspace>>> { UiState.Success(it) }
        .catch { error -> emit(unwrapLocalError(error, "workspaces")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private fun <T> unwrapLocalError(error: Throwable, label: String): UiState<T> {
        if (error is CancellationException) throw error
        Log.w(TAG, "Error observing $label", error)
        return UiState.Error(error.localizedMessage ?: "Failed to load $label")
    }

    // Active Workspace & File System
    private val _activeWorkspace = MutableStateFlow("NodexKotlinApp")
    val activeWorkspace: StateFlow<String> = _activeWorkspace.asStateFlow()

    private val _localWorkspaces = MutableStateFlow<List<String>>(emptyList())
    val localWorkspaces: StateFlow<List<String>> = _localWorkspaces.asStateFlow()

    private val _currentFolderPath = MutableStateFlow("")
    val currentFolderPath: StateFlow<String> = _currentFolderPath.asStateFlow()

    private val _workspaceFiles = MutableStateFlow<List<WorkspaceFileNode>>(emptyList())
    val workspaceFiles: StateFlow<List<WorkspaceFileNode>> = _workspaceFiles.asStateFlow()

    private val _allFilesFlat = MutableStateFlow<List<WorkspaceFileNode>>(emptyList())
    val allFilesFlat: StateFlow<List<WorkspaceFileNode>> = _allFilesFlat.asStateFlow()

    private val _backups = MutableStateFlow<List<BackupEntry>>(emptyList())
    val backups: StateFlow<List<BackupEntry>> = _backups.asStateFlow()

    // Multi-Split Code Editor (1..4 splits)
    private val _splitMode = MutableStateFlow(SplitLayoutMode.SINGLE)
    val splitMode: StateFlow<SplitLayoutMode> = _splitMode.asStateFlow()

    private val _activePaneIndex = MutableStateFlow(0)
    val activePaneIndex: StateFlow<Int> = _activePaneIndex.asStateFlow()

    private val _editorPanes = MutableStateFlow(
        listOf(
            EditorPaneState(0),
            EditorPaneState(1),
            EditorPaneState(2),
            EditorPaneState(3)
        )
    )
    val editorPanes: StateFlow<List<EditorPaneState>> = _editorPanes.asStateFlow()

    private var autoSaveJob: Job? = null

    // Terminal State
    private val _terminalLines = MutableStateFlow(
        listOf(
            TerminalLine(1L, "Nodex Linux-Style Terminal v1.0 • Traxxion Tech (Made in Zimbabwe)", isSystem = true),
            TerminalLine(2L, "Type 'help' for shell utilities, git, gradle, python, node, or script execution.", isSystem = true)
        )
    )
    val terminalLines: StateFlow<List<TerminalLine>> = _terminalLines.asStateFlow()
    private val _terminalHistory = MutableStateFlow<List<String>>(emptyList())
    val terminalHistory: StateFlow<List<String>> = _terminalHistory.asStateFlow()

    // Git State
    private val _gitBranch = MutableStateFlow("main")
    val gitBranch: StateFlow<String> = _gitBranch.asStateFlow()

    private val _gitBranches = MutableStateFlow(listOf("main"))
    val gitBranches: StateFlow<List<String>> = _gitBranches.asStateFlow()

    private val _gitStatus = MutableStateFlow<List<GitStatusItem>>(emptyList())
    val gitStatus: StateFlow<List<GitStatusItem>> = _gitStatus.asStateFlow()

    private val _gitCommits = MutableStateFlow<List<GitCommitEntry>>(emptyList())
    val gitCommits: StateFlow<List<GitCommitEntry>> = _gitCommits.asStateFlow()

    private val _gitRemoteUrl = MutableStateFlow("")
    val gitRemoteUrl: StateFlow<String> = _gitRemoteUrl.asStateFlow()

    // Build Dashboard
    private val _buildState = MutableStateFlow(BuildDashboardState())
    val buildState: StateFlow<BuildDashboardState> = _buildState.asStateFlow()

    // AI Studio State
    private val _aiMessages = MutableStateFlow(
        listOf(
            AiChatMessage(
                id = "welcome",
                role = "model",
                text = "Welcome to Nodex AI Studio. I can generate, explain, debug, refactor, and document code across your active workspace, or auto-plan tasks directly onto your AI Task Board."
            )
        )
    )
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _isAiStreaming = MutableStateFlow(false)
    val isAiStreaming: StateFlow<Boolean> = _isAiStreaming.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _customAiTestResult = MutableStateFlow<String?>(null)
    val customAiTestResult: StateFlow<String?> = _customAiTestResult.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    // Extension Catalog
    val marketplaceExtensions: List<NodexExtension> = listOf(
        NodexExtension("ext_kotlin_lang", "Kotlin & Compose Pro", "Traxxion Tech", "2.4.0", "Language", "Enhanced Kotlin syntax highlighting, Jetpack Compose snippets & diagnostics.", "142K"),
        NodexExtension("ext_markdown_gfm", "GitHub Markdown Studio", "Nodex Core", "1.8.2", "Preview", "GFM tables, task lists, live side-by-side preview, and PDF/HTML export.", "98K"),
        NodexExtension("ext_git_lens", "GitLens Mobile", "Traxxion Tech", "3.1.0", "SCM", "Commit graph, inline branch management, and GitHub HTTPS sync.", "115K"),
        NodexExtension("ext_prettier", "Prettier Code Formatter", "Community", "4.0.1", "Formatter", "Opinionated formatting for JS, TS, HTML, CSS, JSON, YAML, and Markdown.", "210K"),
        NodexExtension("ext_python_env", "Python IntelliSense", "Nodex Core", "1.5.0", "Language", "Python 3.12 snippets, syntax validation, and terminal script runner.", "89K"),
        NodexExtension("ext_rest_client", "REST & GraphQL Tester", "Traxxion Tech", "1.2.4", "Tools", "Test HTTP endpoints and custom AI provider APIs directly from Nodex.", "54K"),
        NodexExtension("ext_catppuccin", "Obsidian Neon Pack", "Traxxion Themes", "2.0.0", "Theme", "High-contrast cyberpunk cyan & indigo syntax token pack.", "76K")
    )

    init {
        viewModelScope.launch {
            localRepo.ensureDefaultDataSeeded()
        }
        refreshWorkspacesAndFiles()
        // Open starter file in Pane 0 and Pane 1 for immediate utility
        openFileInPane("app/src/main/java/com/traxxiontech/sample/MainActivity.kt", paneIndex = 0)
        openFileInPane("web/index.html", paneIndex = 1)
    }

    fun showStatus(msg: String) {
        _statusBanner.value = msg
    }

    fun clearStatus() {
        _statusBanner.value = null
    }

    fun clearAiError() {
        _aiError.value = null
    }

    fun refreshWorkspacesAndFiles() {
        val workspaces = fileManager.listWorkspaces()
        _localWorkspaces.value = workspaces
        if (_activeWorkspace.value !in workspaces && workspaces.isNotEmpty()) {
            _activeWorkspace.value = workspaces.first()
        }
        refreshCurrentWorkspaceFiles()
    }

    fun selectWorkspace(name: String) {
        _activeWorkspace.value = name
        _currentFolderPath.value = ""
        refreshCurrentWorkspaceFiles()
    }

    fun navigateFolder(subPath: String) {
        _currentFolderPath.value = subPath
        _workspaceFiles.value = fileManager.listDirectoryChildren(_activeWorkspace.value, subPath)
    }

    fun refreshCurrentWorkspaceFiles() {
        val ws = _activeWorkspace.value
        _workspaceFiles.value = fileManager.listDirectoryChildren(ws, _currentFolderPath.value)
        _allFilesFlat.value = fileManager.listFilesFlat(ws)
        _backups.value = fileManager.listBackups(ws)
        refreshGitState()
    }

    fun refreshGitState() {
        val ws = _activeWorkspace.value
        _gitBranch.value = terminalGitEngine.getCurrentBranch(ws)
        _gitBranches.value = terminalGitEngine.getBranches(ws)
        _gitStatus.value = terminalGitEngine.getGitStatus(ws)
        _gitCommits.value = terminalGitEngine.getCommitHistory(ws)
        _gitRemoteUrl.value = terminalGitEngine.getRemoteUrl(ws)
    }

    // --- Split Editor & File Tabs ---
    fun setSplitMode(mode: SplitLayoutMode) {
        _splitMode.value = mode
        if (_activePaneIndex.value >= mode.count) {
            _activePaneIndex.value = 0
        }
    }

    fun setActivePane(index: Int) {
        _activePaneIndex.value = index.coerceIn(0, _splitMode.value.count - 1)
    }

    fun openFileInPane(relativePath: String, paneIndex: Int = _activePaneIndex.value) {
        val ws = _activeWorkspace.value
        val content = fileManager.readFileText(ws, relativePath)
        val name = relativePath.substringAfterLast('/')
        val lang = SyntaxHighlighter.detectLanguage(name)
        _editorPanes.update { panes ->
            panes.map { pane ->
                if (pane.paneIndex != paneIndex) pane
                else {
                    val existing = pane.tabs.firstOrNull { it.path == relativePath }
                    val newTabs = if (existing != null) pane.tabs else pane.tabs + EditorTab(
                        path = relativePath,
                        name = name,
                        content = content,
                        savedContent = content,
                        language = lang
                    )
                    pane.copy(
                        workspaceFolder = ws,
                        tabs = newTabs,
                        activeTabPath = relativePath,
                        previewMode = when (lang) {
                            "Markdown" -> pane.previewMode
                            "HTML" -> pane.previewMode
                            else -> PreviewPaneMode.CODE
                        }
                    )
                }
            }
        }
        viewModelScope.launch { preferencesStore.recordRecentFile("$ws/$relativePath") }
    }

    fun selectTabInPane(paneIndex: Int, path: String) {
        _editorPanes.update { panes ->
            panes.map { if (it.paneIndex == paneIndex) it.copy(activeTabPath = path) else it }
        }
    }

    fun closeTabInPane(paneIndex: Int, path: String) {
        _editorPanes.update { panes ->
            panes.map { pane ->
                if (pane.paneIndex != paneIndex) pane
                else {
                    val remaining = pane.tabs.filterNot { it.path == path }
                    val nextActive = if (pane.activeTabPath == path) remaining.lastOrNull()?.path else pane.activeTabPath
                    pane.copy(tabs = remaining, activeTabPath = nextActive)
                }
            }
        }
    }

    fun updateTabContent(paneIndex: Int, path: String, newText: String) {
        _editorPanes.update { panes ->
            panes.map { pane ->
                if (pane.paneIndex != paneIndex) pane
                else pane.copy(
                    tabs = pane.tabs.map { tab ->
                        if (tab.path == path) tab.copy(content = newText) else tab
                    }
                )
            }
        }
        if (settings.value.autoSave) {
            autoSaveJob?.cancel()
            autoSaveJob = viewModelScope.launch {
                delay(1100L)
                saveTab(paneIndex, path, silent = true)
            }
        }
    }

    fun setPanePreviewMode(paneIndex: Int, mode: PreviewPaneMode) {
        _editorPanes.update { panes ->
            panes.map { if (it.paneIndex == paneIndex) it.copy(previewMode = mode) else it }
        }
    }

    fun toggleFoldLine(paneIndex: Int, path: String, lineIndex: Int) {
        _editorPanes.update { panes ->
            panes.map { pane ->
                if (pane.paneIndex != paneIndex) pane
                else pane.copy(
                    tabs = pane.tabs.map { tab ->
                        if (tab.path != path) tab
                        else {
                            val updated = if (lineIndex in tab.foldedLines) tab.foldedLines - lineIndex else tab.foldedLines + lineIndex
                            tab.copy(foldedLines = updated)
                        }
                    }
                )
            }
        }
    }

    fun saveTab(paneIndex: Int, path: String, silent: Boolean = false) {
        val pane = _editorPanes.value.getOrNull(paneIndex) ?: return
        val tab = pane.tabs.firstOrNull { it.path == path } ?: return
        val ws = pane.workspaceFolder.ifBlank { _activeWorkspace.value }
        fileManager.writeFileText(ws, tab.path, tab.content, createBackup = settings.value.autoBackup)
        _editorPanes.update { panes ->
            panes.map { p ->
                if (p.paneIndex != paneIndex) p
                else p.copy(
                    tabs = p.tabs.map { if (it.path == path) it.copy(savedContent = it.content) else it }
                )
            }
        }
        refreshCurrentWorkspaceFiles()
        if (!silent) {
            val bakNote = if (settings.value.autoBackup) " (+ .ndx.bak backup)" else ""
            showStatus("Saved ${tab.name}$bakNote")
        }
    }

    fun formatActiveTab(paneIndex: Int) {
        val pane = _editorPanes.value.getOrNull(paneIndex) ?: return
        val tab = pane.activeTab ?: return
        val formatted = SyntaxHighlighter.autoFormatCode(tab.content, tab.language, settings.value.tabSize)
        updateTabContent(paneIndex, tab.path, formatted)
        showStatus("Formatted ${tab.name}")
    }

    // --- File Manager Actions ---
    fun createNewFile(relativePath: String, content: String = "") {
        val ws = _activeWorkspace.value
        val fullRel = if (_currentFolderPath.value.isBlank() || relativePath.contains("/")) relativePath
        else "${_currentFolderPath.value}/$relativePath"
        if (fileManager.createFile(ws, fullRel, content)) {
            refreshCurrentWorkspaceFiles()
            openFileInPane(fullRel, _activePaneIndex.value)
            showStatus("Created $fullRel")
        } else {
            showStatus("File already exists or invalid path")
        }
    }

    fun createNewFolder(folderName: String) {
        val ws = _activeWorkspace.value
        val fullRel = if (_currentFolderPath.value.isBlank()) folderName else "${_currentFolderPath.value}/$folderName"
        if (fileManager.createFolder(ws, fullRel)) {
            refreshCurrentWorkspaceFiles()
            showStatus("Created folder $fullRel")
        }
    }

    fun renameFileNode(relativePath: String, newName: String) {
        if (fileManager.renameNode(_activeWorkspace.value, relativePath, newName)) {
            refreshCurrentWorkspaceFiles()
            showStatus("Renamed to $newName")
        }
    }

    fun deleteFileNode(relativePath: String) {
        if (fileManager.deleteNode(_activeWorkspace.value, relativePath)) {
            refreshCurrentWorkspaceFiles()
            showStatus("Deleted $relativePath")
        }
    }

    fun duplicateFileNode(relativePath: String) {
        if (fileManager.duplicateNode(_activeWorkspace.value, relativePath)) {
            refreshCurrentWorkspaceFiles()
            showStatus("Duplicated $relativePath")
        }
    }

    fun copyOrMoveFileNode(sourceRel: String, destFolder: String, move: Boolean) {
        if (fileManager.copyOrMoveNode(_activeWorkspace.value, sourceRel, destFolder, move)) {
            refreshCurrentWorkspaceFiles()
            showStatus(if (move) "Moved $sourceRel" else "Copied $sourceRel")
        }
    }

    fun importUriToWorkspace(uri: Uri, displayName: String) {
        viewModelScope.launch {
            val imported = fileManager.importExternalFile(_activeWorkspace.value, uri, displayName)
            refreshCurrentWorkspaceFiles()
            if (imported != null) {
                showStatus("Imported $imported")
            } else {
                showStatus("Failed to import $displayName")
            }
        }
    }

    fun restoreBackup(backup: BackupEntry) {
        val ws = _activeWorkspace.value
        if (fileManager.restoreBackup(ws, backup)) {
            refreshCurrentWorkspaceFiles()
            openFileInPane(backup.originalPath, _activePaneIndex.value)
            showStatus("Restored ${backup.fileName} from .ndx.bak")
        }
    }

    fun compareBackupDiff(backup: BackupEntry): List<DiffLine> {
        val ws = _activeWorkspace.value
        val bakText = fileManager.readFileText(ws, backup.backupPath)
        val curText = fileManager.readFileText(ws, backup.originalPath)
        return fileManager.computeDiff(bakText, curText)
    }

    fun toggleBookmark(relativePath: String) {
        val full = "${_activeWorkspace.value}/$relativePath"
        viewModelScope.launch { preferencesStore.toggleBookmark(full) }
    }

    // --- Notes ---
    fun saveNote(note: NoteItem) {
        viewModelScope.launch {
            val res = localRepo.saveNote(note)
            if (res.isFailure) {
                showStatus(res.exceptionOrNull()?.localizedMessage ?: "Failed to save note")
            } else {
                showStatus("Note saved locally")
            }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            val res = localRepo.deleteNote(noteId)
            if (res.isFailure) showStatus("Failed to delete note")
        }
    }

    // --- AI Studio, Memory & Task Board ---
    fun sendAiPrompt(prompt: String, actionKind: AiActionKind) {
        if (prompt.isBlank() && actionKind == AiActionKind.CHAT) return
        val activeTab = _editorPanes.value.getOrNull(_activePaneIndex.value)?.activeTab
        val memoryList = (memoriesState.value as? UiState.Success)?.data.orEmpty()
        val activeMemory = memoryList.firstOrNull { it.workspaceName == _activeWorkspace.value } ?: memoryList.firstOrNull()

        val userMsgId = UUID.randomUUID().toString()
        val modelMsgId = UUID.randomUUID().toString()
        val displayPrompt = prompt.ifBlank { "${actionKind.label} for ${activeTab?.name ?: _activeWorkspace.value}" }

        _aiError.value = null
        _aiMessages.update {
            it + AiChatMessage(userMsgId, "user", displayPrompt, actionKind) +
                AiChatMessage(modelMsgId, "model", "", actionKind)
        }
        _isAiStreaming.value = true

        viewModelScope.launch {
            try {
                aiRepository.streamAssistantResponse(
                    userPrompt = displayPrompt,
                    actionKind = actionKind,
                    activeFileName = activeTab?.name,
                    activeFileContent = activeTab?.content,
                    memory = activeMemory,
                    customConfig = settings.value.aiConfig
                ).collect { accumulated ->
                    val extractedCode = extractFirstCodeBlock(accumulated)
                    _aiMessages.update { msgs ->
                        msgs.map { m ->
                            if (m.id == modelMsgId) m.copy(text = accumulated, suggestedCode = extractedCode) else m
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                val msg = e.localizedMessage ?: "AI request failed."
                _aiError.value = msg
                _aiMessages.update { msgs ->
                    msgs.filterNot { it.id == modelMsgId && it.text.isBlank() }
                }
            } finally {
                _isAiStreaming.value = false
            }
        }
    }

    private fun extractFirstCodeBlock(markdown: String): String? {
        val regex = Regex("```[a-zA-Z0-9_]*\\n([\\s\\S]*?)```")
        return regex.find(markdown)?.groupValues?.getOrNull(1)?.trim()
    }

    fun autoPlanTasksWithAi(goal: String) {
        if (goal.isBlank()) return
        _isAiStreaming.value = true
        _aiError.value = null
        viewModelScope.launch {
            try {
                val planned = aiRepository.generateProjectPlan(
                    goalPrompt = goal,
                    workspaceId = "ws_${_activeWorkspace.value}",
                    customConfig = settings.value.aiConfig
                )
                planned.forEach { task -> localRepo.saveTask(task) }
                showStatus("AI planned ${planned.size} tasks onto the Board")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI task planning failed", e)
                _aiError.value = e.localizedMessage ?: "Failed to generate project plan."
            } finally {
                _isAiStreaming.value = false
            }
        }
    }

    fun saveTask(task: TaskBoardItem) {
        viewModelScope.launch {
            val res = localRepo.saveTask(task)
            if (res.isFailure) showStatus("Failed to save task")
        }
    }

    fun toggleTaskCompletion(task: TaskBoardItem) {
        val nextDone = !task.completed
        saveTask(
            task.copy(
                completed = nextDone,
                column = if (nextDone) TaskColumn.COMPLETED.name else TaskColumn.TODO.name,
                progress = if (nextDone) 100L else task.progress
            )
        )
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch { localRepo.deleteTask(taskId) }
    }

    fun saveMemory(memory: WorkspaceMemory) {
        viewModelScope.launch {
            val res = localRepo.saveMemory(memory)
            if (res.isSuccess) showStatus("Workspace AI memory updated")
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch { localRepo.deleteMemory(memoryId) }
    }

    fun importMemoryJson(jsonString: String) {
        runCatching {
            val obj = JSONObject(jsonString)
            val ws = _activeWorkspace.value
            saveMemory(
                WorkspaceMemory(
                    id = "mem_ws_$ws",
                    workspaceId = "ws_$ws",
                    workspaceName = obj.optString("workspaceName", ws),
                    projectGoals = obj.optString("projectGoals"),
                    completedTasks = obj.optString("completedTasks"),
                    pendingTasks = obj.optString("pendingTasks"),
                    architectureNotes = obj.optString("architectureNotes"),
                    userInstructions = obj.optString("userInstructions"),
                    codingPreferences = obj.optString("codingPreferences")
                )
            )
        }.onFailure {
            showStatus("Invalid memory JSON format")
        }
    }

    fun testCustomAiConnection(config: CustomAiProviderConfig) {
        viewModelScope.launch {
            _customAiTestResult.value = "Testing connection..."
            val res = aiRepository.testCustomConnection(config)
            _customAiTestResult.value = res.fold(
                onSuccess = { it },
                onFailure = { "Connection failed: ${it.localizedMessage}" }
            )
        }
    }

    // --- Terminal, Git & Build ---
    fun runTerminalCommand(rawCmd: String) {
        val trimmed = rawCmd.trim()
        if (trimmed.isBlank()) return
        if (trimmed == "clear") {
            _terminalLines.value = emptyList()
            return
        }
        _terminalHistory.update { (listOf(trimmed) + it).take(30) }
        val nextId = (_terminalLines.value.lastOrNull()?.id ?: 0L) + 1L
        _terminalLines.update { it + TerminalLine(nextId, "$ ${_activeWorkspace.value} > $trimmed", isCommand = true) }

        viewModelScope.launch {
            val (output, isErr) = terminalGitEngine.executeCommand(_activeWorkspace.value, trimmed)
            val outId = (_terminalLines.value.lastOrNull()?.id ?: 0L) + 1L
            if (output.isNotBlank()) {
                _terminalLines.update { it + TerminalLine(outId, output, isError = isErr) }
            }
            refreshCurrentWorkspaceFiles()
        }
    }

    fun gitCommit(message: String) {
        val entry = terminalGitEngine.commitAll(_activeWorkspace.value, message)
        refreshGitState()
        showStatus("Committed [${entry.hash}] ${entry.message}")
    }

    fun gitCreateBranch(branch: String) {
        terminalGitEngine.createBranch(_activeWorkspace.value, branch)
        refreshGitState()
        showStatus("Switched to new branch $branch")
    }

    fun gitSwitchBranch(branch: String) {
        terminalGitEngine.switchBranch(_activeWorkspace.value, branch)
        refreshGitState()
    }

    fun gitClone(url: String) {
        viewModelScope.launch {
            showStatus("Cloning repository...")
            val (msg, isErr) = terminalGitEngine.cloneGithubRepo(url)
            refreshWorkspacesAndFiles()
            if (!isErr) {
                val repoName = url.substringAfterLast('/').removeSuffix(".git").replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
                if (repoName in _localWorkspaces.value) {
                    selectWorkspace(repoName)
                    localRepo.saveWorkspace(
                        ProjectWorkspace(
                            id = "ws_$repoName",
                            name = repoName,
                            gitRemoteUrl = url,
                            gitBranch = "main",
                            description = "Cloned from $url"
                        )
                    )
                }
            }
            showStatus(msg)
        }
    }

    fun gitPull() {
        viewModelScope.launch {
            val (msg, _) = terminalGitEngine.pullLatestFromGithub(_activeWorkspace.value)
            refreshCurrentWorkspaceFiles()
            showStatus(msg)
        }
    }

    fun gitPush(remoteUrl: String) {
        if (remoteUrl.isNotBlank()) {
            terminalGitEngine.setRemoteUrl(_activeWorkspace.value, remoteUrl)
        }
        val (msg, _) = terminalGitEngine.pushSummary(_activeWorkspace.value)
        refreshGitState()
        showStatus(msg)
    }

    fun runBuild(buildType: String) {
        viewModelScope.launch {
            terminalGitEngine.runProjectBuild(_activeWorkspace.value, buildType).collect { state ->
                _buildState.value = state
            }
        }
    }

    fun generateAndPreviewWebIde(): File {
        val tab = _editorPanes.value.getOrNull(_activePaneIndex.value)?.activeTab
        return terminalGitEngine.generateWebCompanionIdeHtml(
            workspaceName = _activeWorkspace.value,
            activeCode = tab?.content ?: "<h1>Nodex Web IDE</h1><p>Zero-installation browser studio.</p>",
            activeFile = tab?.name ?: "index.html"
        )
    }

    // --- Settings & Preferences ---
    fun setThemeMode(mode: NodexThemeMode) {
        viewModelScope.launch { preferencesStore.setThemeMode(mode) }
    }

    fun saveCustomTheme(config: CustomThemeConfig) {
        viewModelScope.launch { preferencesStore.saveCustomTheme(config) }
    }

    fun updateEditorSettings(
        fontSizeSp: Float? = null,
        tabSize: Int? = null,
        showLineNumbers: Boolean? = null,
        showMiniMap: Boolean? = null,
        autoIndent: Boolean? = null,
        autoSave: Boolean? = null,
        autoBackup: Boolean? = null,
        wordWrap: Boolean? = null,
        buildNotifications: Boolean? = null
    ) {
        viewModelScope.launch {
            preferencesStore.updateEditorSettings(
                fontSizeSp, tabSize, showLineNumbers, showMiniMap,
                autoIndent, autoSave, autoBackup, wordWrap, buildNotifications
            )
        }
    }

    fun saveVaultPinHash(hash: String) {
        viewModelScope.launch { preferencesStore.saveVaultPinHash(hash) }
    }

    fun saveAiProviderConfig(config: CustomAiProviderConfig) {
        viewModelScope.launch {
            preferencesStore.saveAiProviderConfig(config)
            showStatus("AI Provider configuration saved")
        }
    }

    fun toggleExtension(extensionId: String) {
        viewModelScope.launch { preferencesStore.toggleExtension(extensionId) }
    }

    private companion object {
        const val TAG = "NodexVM"
    }
}
