package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.NodexSettings
import com.example.core.PreferencesStore
import com.example.core.configureAppCheck
import com.example.data.AiRepository
import com.example.data.NodexLocalRepository
import com.example.data.TerminalAndGitEngine
import com.example.data.WorkspaceFileManager
import com.example.ui.AiStudioScreen
import com.example.ui.CommandPaletteDialog
import com.example.ui.EditorScreen
import com.example.ui.FilesAndGitScreen
import com.example.ui.NotesScreen
import com.example.ui.SettingsDialog
import com.example.ui.SplashLogoScreen
import com.example.ui.SplashWhatsAppScreen
import com.example.ui.TerminalBuildExtensionsScreen
import com.example.ui.TutorialCardsOverlay
import com.example.ui.theme.NodexTheme
import com.example.viewmodel.NodexViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val preferencesStore = PreferencesStore(applicationContext)

        setContent {
            val settings by preferencesStore.settingsFlow.collectAsStateWithLifecycle(initialValue = NodexSettings())

            NodexTheme(
                themeMode = settings.themeMode,
                customConfig = settings.customTheme
            ) {
                NodexRootFlow(
                    preferencesStore = preferencesStore,
                    settings = settings
                )
            }
        }
    }
}

private enum class SplashStep {
    LOGO,
    WHATSAPP,
    READY
}

@Composable
private fun NodexRootFlow(
    preferencesStore: PreferencesStore,
    settings: NodexSettings
) {
    val scope = rememberCoroutineScope()
    var splashStep by remember { mutableStateOf(SplashStep.LOGO) }

    when (splashStep) {
        SplashStep.LOGO -> {
            SplashLogoScreen(
                onFinished = {
                    splashStep = if (settings.dontShowWhatsAppSplash) SplashStep.READY else SplashStep.WHATSAPP
                }
            )
        }
        SplashStep.WHATSAPP -> {
            SplashWhatsAppScreen(
                onContinue = { splashStep = SplashStep.READY },
                onDontShowAgain = {
                    scope.launch { preferencesStore.setDontShowWhatsAppSplash(true) }
                    splashStep = SplashStep.READY
                }
            )
        }
        SplashStep.READY -> {
            NodexStudioApp(
                preferencesStore = preferencesStore,
                settings = settings
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NodexStudioApp(
    preferencesStore: PreferencesStore,
    settings: NodexSettings
) {
    val scope = rememberCoroutineScope()

    val viewModel: NodexViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing" }
                val fileManager = WorkspaceFileManager(app)
                NodexViewModel(
                    localRepo = NodexLocalRepository(app),
                    fileManager = fileManager,
                    aiRepository = AiRepository(),
                    terminalGitEngine = TerminalAndGitEngine(fileManager),
                    preferencesStore = preferencesStore
                )
            }
        }
    )

    val activeWorkspace by viewModel.activeWorkspace.collectAsStateWithLifecycle()
    val localWorkspaces by viewModel.localWorkspaces.collectAsStateWithLifecycle()
    val currentFolder by viewModel.currentFolderPath.collectAsStateWithLifecycle()
    val workspaceFiles by viewModel.workspaceFiles.collectAsStateWithLifecycle()
    val allFilesFlat by viewModel.allFilesFlat.collectAsStateWithLifecycle()
    val backups by viewModel.backups.collectAsStateWithLifecycle()
    val splitMode by viewModel.splitMode.collectAsStateWithLifecycle()
    val activePaneIndex by viewModel.activePaneIndex.collectAsStateWithLifecycle()
    val editorPanes by viewModel.editorPanes.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val isAiStreaming by viewModel.isAiStreaming.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val customAiTestResult by viewModel.customAiTestResult.collectAsStateWithLifecycle()
    val terminalLines by viewModel.terminalLines.collectAsStateWithLifecycle()
    val gitBranch by viewModel.gitBranch.collectAsStateWithLifecycle()
    val gitBranches by viewModel.gitBranches.collectAsStateWithLifecycle()
    val gitStatus by viewModel.gitStatus.collectAsStateWithLifecycle()
    val gitCommits by viewModel.gitCommits.collectAsStateWithLifecycle()
    val gitRemoteUrl by viewModel.gitRemoteUrl.collectAsStateWithLifecycle()
    val buildState by viewModel.buildState.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCommandPalette by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showTutorial by remember(settings.hasSeenTutorial) { mutableStateOf(!settings.hasSeenTutorial) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        if (!statusBanner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusBanner!!)
            viewModel.clearStatus()
        }
    }

    if (selectedTab != 0) {
        BackHandler { selectedTab = 0 }
    }

    val navItems = listOf(
        Triple("Editor", Icons.Rounded.Code, "nav_editor"),
        Triple("Notes", Icons.Rounded.NoteAlt, "nav_notes"),
        Triple("Files", Icons.Rounded.Folder, "nav_files"),
        Triple("AI", Icons.Rounded.AutoAwesome, "nav_ai"),
        Triple("Term", Icons.Rounded.Terminal, "nav_terminal")
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    Text("Nodex Studio", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text("Write • Build • Debug • Create", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(10.dp))
                    Text("Workspaces", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    localWorkspaces.forEach { ws ->
                        NavigationDrawerItem(
                            label = { Text(ws) },
                            selected = ws == activeWorkspace,
                            onClick = {
                                viewModel.selectWorkspace(ws)
                                scope.launch { drawerState.close() }
                            },
                            icon = { Icon(Icons.Rounded.Folder, null) }
                        )
                    }

                    if (settings.bookmarkedPaths.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Bookmarks", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        settings.bookmarkedPaths.take(6).forEach { bm ->
                            val rel = bm.substringAfter('/')
                            NavigationDrawerItem(
                                label = { Text(bm, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = false,
                                onClick = {
                                    viewModel.openFileInPane(rel)
                                    selectedTab = 0
                                    scope.launch { drawerState.close() }
                                },
                                icon = { Icon(Icons.Rounded.Bookmark, null) }
                            )
                        }
                    }

                    if (settings.recentFiles.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Recent Files", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        settings.recentFiles.take(5).forEach { rec ->
                            val rel = rec.substringAfter('/')
                            NavigationDrawerItem(
                                label = { Text(rel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                selected = false,
                                onClick = {
                                    viewModel.openFileInPane(rel)
                                    selectedTab = 0
                                    scope.launch { drawerState.close() }
                                },
                                icon = { Icon(Icons.Rounded.History, null) }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(8.dp))
                    NavigationDrawerItem(
                        label = { Text("App Tutorial") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showTutorial = true
                        },
                        icon = { Icon(Icons.Rounded.HelpOutline, null) }
                    )
                    NavigationDrawerItem(
                        label = { Text("Settings & About") },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showSettingsDialog = true
                        },
                        icon = { Icon(Icons.Rounded.Settings, null) }
                    )
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.Rounded.Menu, contentDescription = "Open Workspace Drawer")
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = "Nodex • $activeWorkspace",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "git:$gitBranch • ${splitMode.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showCommandPalette = true },
                                modifier = Modifier.testTag("command_palette_button")
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = "Command Palette")
                            }
                            IconButton(
                                onClick = { showSettingsDialog = true },
                                modifier = Modifier.testTag("settings_button")
                            ) {
                                Icon(Icons.Rounded.Settings, contentDescription = "Settings")
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            navItems.forEachIndexed { idx, (label, icon, tag) ->
                                NavigationBarItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag(tag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(modifier = Modifier.fillMaxHeight()) {
                            Spacer(Modifier.height(8.dp))
                            navItems.forEachIndexed { idx, (label, icon, tag) ->
                                NavigationRailItem(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag(tag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (selectedTab) {
                            0 -> EditorScreen(
                                viewModel = viewModel,
                                splitMode = splitMode,
                                activePaneIndex = activePaneIndex,
                                panes = editorPanes,
                                allFiles = allFilesFlat,
                                settings = settings
                            )
                            1 -> NotesScreen(
                                viewModel = viewModel,
                                notesState = notesState,
                                autoSaveEnabled = settings.autoSave
                            )
                            2 -> FilesAndGitScreen(
                                viewModel = viewModel,
                                activeWorkspace = activeWorkspace,
                                workspaces = localWorkspaces,
                                currentFolder = currentFolder,
                                files = workspaceFiles,
                                backups = backups,
                                settings = settings,
                                gitBranch = gitBranch,
                                gitBranches = gitBranches,
                                gitStatus = gitStatus,
                                gitCommits = gitCommits,
                                gitRemoteUrl = gitRemoteUrl,
                                onOpenInEditor = { relPath ->
                                    viewModel.openFileInPane(relPath)
                                    selectedTab = 0
                                }
                            )
                            3 -> AiStudioScreen(
                                viewModel = viewModel,
                                activeWorkspace = activeWorkspace,
                                messages = aiMessages,
                                isStreaming = isAiStreaming,
                                aiError = aiError,
                                tasksState = tasksState,
                                memoriesState = memoriesState,
                                aiConfig = settings.aiConfig
                            )
                            4 -> TerminalBuildExtensionsScreen(
                                viewModel = viewModel,
                                activeWorkspace = activeWorkspace,
                                terminalLines = terminalLines,
                                buildState = buildState,
                                settings = settings
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCommandPalette) {
        CommandPaletteDialog(
            allFiles = allFilesFlat,
            onOpenFile = { viewModel.openFileInPane(it) },
            onSetSplit = { viewModel.setSplitMode(it) },
            onOpenSettings = { showSettingsDialog = true },
            onOpenTutorial = { showTutorial = true },
            onSwitchTab = { selectedTab = it },
            onDismiss = { showCommandPalette = false }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            viewModel = viewModel,
            settings = settings,
            aiTestResult = customAiTestResult,
            onOpenTutorial = {
                showSettingsDialog = false
                showTutorial = true
            },
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (showTutorial) {
        TutorialCardsOverlay(
            onFinish = {
                showTutorial = false
                scope.launch { preferencesStore.setTutorialSeen(true) }
            }
        )
    }
}
