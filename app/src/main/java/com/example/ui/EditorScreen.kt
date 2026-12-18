package com.example.ui

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.NodexSettings
import com.example.model.EditorPaneState
import com.example.model.EditorTab
import com.example.model.PreviewPaneMode
import com.example.model.SplitLayoutMode
import com.example.model.WorkspaceFileNode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalSyntaxPalette
import com.example.ui.theme.NodexEmerald
import com.example.ui.theme.NodexRose
import com.example.viewmodel.NodexViewModel

@Composable
fun EditorScreen(
    viewModel: NodexViewModel,
    splitMode: SplitLayoutMode,
    activePaneIndex: Int,
    panes: List<EditorPaneState>,
    allFiles: List<WorkspaceFileNode>,
    settings: NodexSettings
) {
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var currentMatchIdx by remember { mutableIntStateOf(0) }
    var showSplitMenu by remember { mutableStateOf(false) }

    val activePane = panes.getOrNull(activePaneIndex) ?: panes.first()
    val activeTab = activePane.activeTab

    Column(modifier = Modifier.fillMaxSize()) {
        // Editor Action Bar: Split Switcher, Search & Replace, Preview Modes, Save & Format
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box {
                    AssistChip(
                        onClick = { showSplitMenu = true },
                        label = { Text(splitMode.label) },
                        leadingIcon = { Icon(Icons.Rounded.VerticalSplit, contentDescription = "Split Layout", modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("split_mode_chip")
                    )
                    DropdownMenu(expanded = showSplitMenu, onDismissRequest = { showSplitMenu = false }) {
                        SplitLayoutMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(mode.label) },
                                onClick = {
                                    viewModel.setSplitMode(mode)
                                    showSplitMenu = false
                                }
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { showSearchBar = !showSearchBar },
                    modifier = Modifier.testTag("editor_search_button")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search and Replace")
                }

                IconButton(
                    onClick = { viewModel.formatActiveTab(activePaneIndex) },
                    modifier = Modifier.testTag("editor_format_button")
                ) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = "Auto Format Code")
                }

                IconButton(
                    onClick = { activeTab?.let { viewModel.saveTab(activePaneIndex, it.path) } },
                    modifier = Modifier.testTag("editor_save_button")
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = "Save File")
                }

                if (activeTab?.language == "Markdown") {
                    FilterChip(
                        selected = activePane.previewMode == PreviewPaneMode.MARKDOWN_SPLIT,
                        onClick = {
                            val next = if (activePane.previewMode == PreviewPaneMode.MARKDOWN_SPLIT) PreviewPaneMode.CODE
                            else PreviewPaneMode.MARKDOWN_SPLIT
                            viewModel.setPanePreviewMode(activePaneIndex, next)
                        },
                        label = { Text("MD Split") },
                        leadingIcon = { Icon(Icons.Rounded.Preview, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    IconButton(onClick = {
                        val html = markdownToHtml(activeTab.titleOrName(), activeTab.content)
                        val file = viewModel.fileManager.exportHtmlFile(activeTab.name, html)
                        viewModel.fileManager.shareFile(file, "text/html")
                    }) {
                        Icon(Icons.Rounded.Download, contentDescription = "Export Markdown as HTML")
                    }
                    IconButton(onClick = {
                        val pdf = viewModel.fileManager.exportTextAsPdf(activeTab.name, activeTab.content)
                        viewModel.fileManager.shareFile(pdf, "application/pdf")
                    }) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Export Markdown as PDF")
                    }
                } else if (activeTab?.language == "HTML") {
                    FilterChip(
                        selected = activePane.previewMode == PreviewPaneMode.HTML_LIVE,
                        onClick = {
                            val next = if (activePane.previewMode == PreviewPaneMode.HTML_LIVE) PreviewPaneMode.CODE
                            else PreviewPaneMode.HTML_LIVE
                            viewModel.setPanePreviewMode(activePaneIndex, next)
                        },
                        label = { Text("HTML Live") },
                        leadingIcon = { Icon(Icons.Rounded.Preview, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }
        }

        // Character & Text Search & Replace Bar
        if (showSearchBar) {
            val matches = remember(activeTab?.content, searchQuery) {
                if (searchQuery.isEmpty() || activeTab == null) emptyList()
                else {
                    val found = mutableListOf<Int>()
                    var i = activeTab.content.indexOf(searchQuery, ignoreCase = true)
                    while (i >= 0) {
                        found.add(i)
                        i = activeTab.content.indexOf(searchQuery, i + searchQuery.length, ignoreCase = true)
                    }
                    found
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = {
                                searchQuery = it
                                currentMatchIdx = 0
                            },
                            label = { Text("Find characters / text") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("editor_find_input")
                        )
                        Text(
                            text = if (matches.isEmpty()) "0/0" else "${(currentMatchIdx % matches.size) + 1}/${matches.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(onClick = {
                            if (matches.isNotEmpty()) currentMatchIdx = (currentMatchIdx - 1 + matches.size) % matches.size
                        }) {
                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous Match")
                        }
                        IconButton(onClick = {
                            if (matches.isNotEmpty()) currentMatchIdx = (currentMatchIdx + 1) % matches.size
                        }) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next Match")
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = replaceQuery,
                            onValueChange = { replaceQuery = it },
                            label = { Text("Replace with") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                if (activeTab != null && searchQuery.isNotEmpty()) {
                                    val updated = activeTab.content.replace(searchQuery, replaceQuery, ignoreCase = true)
                                    viewModel.updateTabContent(activePaneIndex, activeTab.path, updated)
                                }
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.FindReplace, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Replace All")
                        }
                    }
                }
            }
        }

        // Split Editor Panes Grid (1, 2, 3, or 4 Editors)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (splitMode) {
                SplitLayoutMode.SINGLE -> {
                    EditorPaneView(
                        pane = panes[0],
                        isFocused = activePaneIndex == 0,
                        allFiles = allFiles,
                        settings = settings,
                        searchQuery = if (activePaneIndex == 0) searchQuery else "",
                        onFocus = { viewModel.setActivePane(0) },
                        onOpenFile = { viewModel.openFileInPane(it, 0) },
                        onSelectTab = { viewModel.selectTabInPane(0, it) },
                        onCloseTab = { viewModel.closeTabInPane(0, it) },
                        onContentChange = { path, txt -> viewModel.updateTabContent(0, path, txt) },
                        onToggleFold = { path, line -> viewModel.toggleFoldLine(0, path, line) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                SplitLayoutMode.TWO -> {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (idx in 0..1) {
                            EditorPaneView(
                                pane = panes[idx],
                                isFocused = activePaneIndex == idx,
                                allFiles = allFiles,
                                settings = settings,
                                searchQuery = if (activePaneIndex == idx) searchQuery else "",
                                onFocus = { viewModel.setActivePane(idx) },
                                onOpenFile = { viewModel.openFileInPane(it, idx) },
                                onSelectTab = { viewModel.selectTabInPane(idx, it) },
                                onCloseTab = { viewModel.closeTabInPane(idx, it) },
                                onContentChange = { path, txt -> viewModel.updateTabContent(idx, path, txt) },
                                onToggleFold = { path, line -> viewModel.toggleFoldLine(idx, path, line) },
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                        }
                    }
                }
                SplitLayoutMode.THREE -> {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        EditorPaneView(
                            pane = panes[0],
                            isFocused = activePaneIndex == 0,
                            allFiles = allFiles,
                            settings = settings,
                            searchQuery = if (activePaneIndex == 0) searchQuery else "",
                            onFocus = { viewModel.setActivePane(0) },
                            onOpenFile = { viewModel.openFileInPane(it, 0) },
                            onSelectTab = { viewModel.selectTabInPane(0, it) },
                            onCloseTab = { viewModel.closeTabInPane(0, it) },
                            onContentChange = { path, txt -> viewModel.updateTabContent(0, path, txt) },
                            onToggleFold = { path, line -> viewModel.toggleFoldLine(0, path, line) },
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        )
                        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (idx in 1..2) {
                                EditorPaneView(
                                    pane = panes[idx],
                                    isFocused = activePaneIndex == idx,
                                    allFiles = allFiles,
                                    settings = settings,
                                    searchQuery = if (activePaneIndex == idx) searchQuery else "",
                                    onFocus = { viewModel.setActivePane(idx) },
                                    onOpenFile = { viewModel.openFileInPane(it, idx) },
                                    onSelectTab = { viewModel.selectTabInPane(idx, it) },
                                    onCloseTab = { viewModel.closeTabInPane(idx, it) },
                                    onContentChange = { path, txt -> viewModel.updateTabContent(idx, path, txt) },
                                    onToggleFold = { path, line -> viewModel.toggleFoldLine(idx, path, line) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }
                    }
                }
                SplitLayoutMode.FOUR -> {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (idx in 0..1) {
                                EditorPaneView(
                                    pane = panes[idx],
                                    isFocused = activePaneIndex == idx,
                                    allFiles = allFiles,
                                    settings = settings,
                                    searchQuery = if (activePaneIndex == idx) searchQuery else "",
                                    onFocus = { viewModel.setActivePane(idx) },
                                    onOpenFile = { viewModel.openFileInPane(it, idx) },
                                    onSelectTab = { viewModel.selectTabInPane(idx, it) },
                                    onCloseTab = { viewModel.closeTabInPane(idx, it) },
                                    onContentChange = { path, txt -> viewModel.updateTabContent(idx, path, txt) },
                                    onToggleFold = { path, line -> viewModel.toggleFoldLine(idx, path, line) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }
                        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (idx in 2..3) {
                                EditorPaneView(
                                    pane = panes[idx],
                                    isFocused = activePaneIndex == idx,
                                    allFiles = allFiles,
                                    settings = settings,
                                    searchQuery = if (activePaneIndex == idx) searchQuery else "",
                                    onFocus = { viewModel.setActivePane(idx) },
                                    onOpenFile = { viewModel.openFileInPane(it, idx) },
                                    onSelectTab = { viewModel.selectTabInPane(idx, it) },
                                    onCloseTab = { viewModel.closeTabInPane(idx, it) },
                                    onContentChange = { path, txt -> viewModel.updateTabContent(idx, path, txt) },
                                    onToggleFold = { path, line -> viewModel.toggleFoldLine(idx, path, line) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }
                    }
                }
            }
        }

        // Autocomplete & Symbol Accessory Bar for Active Tab
        if (activeTab != null && activePane.previewMode == PreviewPaneMode.CODE) {
            val suggestions = remember(activeTab.language) {
                SyntaxHighlighter.autocompleteSuggestions(activeTab.language)
            }
            val bracketError = remember(activeTab.content) {
                SyntaxHighlighter.checkBracketsBalanced(activeTab.content)
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 2.dp
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (bracketError == null) "✓ ${activeTab.language}" else "⚠ $bracketError",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (bracketError == null) NodexEmerald else NodexRose
                        )
                        listOf("{ }", "( )", ";", "->", "TAB", "//").forEach { sym ->
                            Surface(
                                onClick = {
                                    val insert = if (sym == "TAB") " ".repeat(settings.tabSize) else sym
                                    viewModel.updateTabContent(activePaneIndex, activeTab.path, activeTab.content + insert)
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = sym,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                        suggestions.forEach { snippet ->
                            Surface(
                                onClick = {
                                    viewModel.updateTabContent(activePaneIndex, activeTab.path, activeTab.content + "\n$snippet")
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    text = snippet.trim(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EditorPaneView(
    pane: EditorPaneState,
    isFocused: Boolean,
    allFiles: List<WorkspaceFileNode>,
    settings: NodexSettings,
    searchQuery: String,
    onFocus: () -> Unit,
    onOpenFile: (String) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onContentChange: (String, String) -> Unit,
    onToggleFold: (String, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showFilePickerMenu by remember { mutableStateOf(false) }
    val activeTab = pane.activeTab
    val borderColor = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .border(if (isFocused) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .clickable { onFocus() }
    ) {
        // Tab Strip + File Picker
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                IconButton(onClick = {
                    onFocus()
                    showFilePickerMenu = true
                }) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = "Open File in Split ${pane.paneIndex + 1}", modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = showFilePickerMenu, onDismissRequest = { showFilePickerMenu = false }) {
                    allFiles.filter { !it.isDirectory }.take(25).forEach { file ->
                        DropdownMenuItem(
                            text = { Text(file.relativePath, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            onClick = {
                                onOpenFile(file.relativePath)
                                showFilePickerMenu = false
                            }
                        )
                    }
                }
            }

            if (pane.tabs.isEmpty()) {
                Text(
                    text = "Split ${pane.paneIndex + 1} • Tap folder to open",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            } else {
                pane.tabs.forEach { tab ->
                    val isSelected = tab.path == activeTab?.path
                    Surface(
                        onClick = {
                            onFocus()
                            onSelectTab(tab.path)
                        },
                        color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp)
                        ) {
                            Text(
                                text = (if (tab.isDirty) "● " else "") + tab.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            IconButton(onClick = { onCloseTab(tab.path) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close ${tab.name}", modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (activeTab == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("No file open in Split ${pane.paneIndex + 1}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            when (pane.previewMode) {
                PreviewPaneMode.HTML_LIVE -> {
                    var reloadNonce by remember { mutableIntStateOf(0) }
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 10.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("HTML Live Preview • ${activeTab.name}", style = MaterialTheme.typography.labelMedium)
                            IconButton(onClick = { reloadNonce++ }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reload HTML Preview", modifier = Modifier.size(18.dp))
                            }
                        }
                        AndroidView(
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    webViewClient = WebViewClient()
                                    this.settings.javaScriptEnabled = true
                                }
                            },
                            update = { webView ->
                                val _nonce = reloadNonce
                                webView.settings.javaScriptEnabled = true
                                webView.loadDataWithBaseURL(null, activeTab.content, "text/html", "UTF-8", null)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                PreviewPaneMode.MARKDOWN_SPLIT -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        CodeEditorArea(
                            tab = activeTab,
                            settings = settings,
                            searchQuery = searchQuery,
                            onFocus = onFocus,
                            onContentChange = { onContentChange(activeTab.path, it) },
                            onToggleFold = { onToggleFold(activeTab.path, it) },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        HorizontalDivider(modifier = Modifier.width(1.dp).fillMaxHeight())
                        MarkdownPreviewPane(
                            markdown = activeTab.content,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
                else -> {
                    CodeEditorArea(
                        tab = activeTab,
                        settings = settings,
                        searchQuery = searchQuery,
                        onFocus = onFocus,
                        onContentChange = { onContentChange(activeTab.path, it) },
                        onToggleFold = { onToggleFold(activeTab.path, it) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeEditorArea(
    tab: EditorTab,
    settings: NodexSettings,
    searchQuery: String,
    onFocus: () -> Unit,
    onContentChange: (String) -> Unit,
    onToggleFold: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val syntaxPalette = LocalSyntaxPalette.current
    val lines = remember(tab.content) { tab.content.lines() }
    val scrollState = rememberScrollState()
    val horizontalScrollState = rememberScrollState()

    val visualTransformation = remember(tab.language, syntaxPalette, searchQuery) {
        VisualTransformation { text ->
            TransformedText(
                SyntaxHighlighter.highlight(text.text, tab.language, syntaxPalette, searchQuery),
                OffsetMapping.Identity
            )
        }
    }

    Row(modifier = modifier) {
        // Line numbers & code folding gutter
        if (settings.showLineNumbers) {
            Column(
                modifier = Modifier
                    .width(48.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surface)
                    .verticalScroll(scrollState)
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.End
            ) {
                lines.forEachIndexed { idx, lineText ->
                    val canFold = lineText.trimEnd().endsWith("{")
                    val isFolded = idx in tab.foldedLines
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .height((settings.editorFontSizeSp * 1.45f).dp)
                            .clickable(enabled = canFold) { onToggleFold(idx) }
                            .padding(end = 6.dp)
                    ) {
                        if (canFold) {
                            Text(
                                text = if (isFolded) "▸" else "▾",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                        }
                        Text(
                            text = "${idx + 1}",
                            style = TextStyle(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = (settings.editorFontSizeSp - 2f).sp,
                                color = syntaxPalette.gutterText
                            )
                        )
                    }
                }
            }
        }

        // Code Editor Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(scrollState)
                .then(if (settings.wordWrap) Modifier else Modifier.horizontalScroll(horizontalScrollState))
                .padding(10.dp)
        ) {
            BasicTextField(
                value = tab.content,
                onValueChange = { updated ->
                    onFocus()
                    val finalText = if (settings.autoIndent && updated.length == tab.content.length + 1 && updated.endsWith("\n")) {
                        val prevLine = tab.content.lines().lastOrNull().orEmpty()
                        val indent = prevLine.takeWhile { it == ' ' || it == '\t' }
                        val extra = if (prevLine.trimEnd().endsWith("{")) " ".repeat(settings.tabSize) else ""
                        updated + indent + extra
                    } else updated
                    onContentChange(finalText)
                },
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = settings.editorFontSizeSp.sp,
                    lineHeight = (settings.editorFontSizeSp * 1.45f).sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                visualTransformation = visualTransformation,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("code_editor_input")
            )
        }

        // Mini-map Strip
        if (settings.showMiniMap) {
            LazyColumn(
                modifier = Modifier
                    .width(28.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(lines.take(120)) { _, line ->
                    val widthFraction = (line.trim().length / 60f).coerceIn(0.15f, 1f)
                    val color = when {
                        line.trim().startsWith("//") || line.trim().startsWith("#") -> syntaxPalette.comment
                        line.contains("fun ") || line.contains("class ") || line.contains("def ") -> syntaxPalette.keyword
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(widthFraction)
                            .height(2.dp)
                            .background(color)
                    )
                }
            }
        }
    }
}

@Composable
fun MarkdownPreviewPane(
    markdown: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        markdown.lines().forEach { line ->
            val trimmed = line.trim()
            when {
                trimmed.startsWith("# ") -> Text(
                    trimmed.removePrefix("# "),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                trimmed.startsWith("## ") -> Text(
                    trimmed.removePrefix("## "),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                trimmed.startsWith("### ") -> Text(
                    trimmed.removePrefix("### "),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                trimmed.startsWith("> ") -> Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        trimmed.removePrefix("> "),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                trimmed.startsWith("- [x] ") -> Text("☑ ${trimmed.removePrefix("- [x] ")}", style = MaterialTheme.typography.bodyMedium, color = NodexEmerald)
                trimmed.startsWith("- [ ] ") -> Text("☐ ${trimmed.removePrefix("- [ ] ")}", style = MaterialTheme.typography.bodyMedium)
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> Text("• ${trimmed.drop(2)}", style = MaterialTheme.typography.bodyMedium)
                trimmed.startsWith("```") -> Unit
                else -> Text(
                    line.replace("**", "").replace("*", ""),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

private fun EditorTab.titleOrName(): String = name.substringBeforeLast('.')

private fun markdownToHtml(title: String, md: String): String {
    val body = md.lines().joinToString("\n") { line ->
        val t = line.trim()
        when {
            t.startsWith("# ") -> "<h1>${t.removePrefix("# ")}</h1>"
            t.startsWith("## ") -> "<h2>${t.removePrefix("## ")}</h2>"
            t.startsWith("- ") -> "<li>${t.removePrefix("- ")}</li>"
            t.startsWith("> ") -> "<blockquote>${t.removePrefix("> ")}</blockquote>"
            else -> "<p>$line</p>"
        }
    }
    return "<!DOCTYPE html><html><head><meta charset='utf-8'><title>$title</title><style>body{font-family:system-ui;max-width:760px;margin:2rem auto;padding:0 1rem;line-height:1.6;}</style></head><body>$body</body></html>"
}
