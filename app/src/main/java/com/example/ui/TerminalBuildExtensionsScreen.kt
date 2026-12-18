package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.NodexSettings
import com.example.model.BuildDashboardState
import com.example.model.TerminalLine
import com.example.ui.theme.CustomThemeConfig
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NodexAmber
import com.example.ui.theme.NodexCyan
import com.example.ui.theme.NodexEmerald
import com.example.ui.theme.NodexIndigo
import com.example.ui.theme.NodexRose
import com.example.ui.theme.NodexThemeMode
import com.example.ui.theme.NodexViolet
import com.example.viewmodel.NodexViewModel

@Composable
fun TerminalBuildExtensionsScreen(
    viewModel: NodexViewModel,
    activeWorkspace: String,
    terminalLines: List<TerminalLine>,
    buildState: BuildDashboardState,
    settings: NodexSettings
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 = Terminal, 1 = Build Dashboard, 2 = Extensions & Themes

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("Terminal", "Build", "Plugins & Themes").forEachIndexed { idx, label ->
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
            0 -> TerminalPanel(viewModel, terminalLines)
            1 -> BuildDashboardPanel(viewModel, activeWorkspace, buildState)
            2 -> ExtensionsAndThemePanel(viewModel, settings)
        }
    }
}

@Composable
private fun TerminalPanel(
    viewModel: NodexViewModel,
    lines: List<TerminalLine>
) {
    var cmdInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("help", "ls -la", "pwd", "git status", "python scripts/analyze.py", "sh scripts/build_check.sh", "gradle assembleDebug", "clear").forEach { quick ->
                AssistChip(
                    onClick = { viewModel.runTerminalCommand(quick) },
                    label = { Text(quick, fontFamily = JetBrainsMonoFontFamily) }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Surface(
            color = Color(0xFF030406),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(lines, key = { it.id }) { line ->
                    val color = when {
                        line.isError -> NodexRose
                        line.isCommand -> NodexCyan
                        line.isSystem -> NodexEmerald
                        else -> Color(0xFF6B727D)
                    }
                    Text(
                        text = line.text,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = color
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = cmdInput,
                onValueChange = { cmdInput = it },
                placeholder = { Text("Run shell, git, gradle, python, node...") },
                leadingIcon = { Icon(Icons.Rounded.Terminal, null) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("terminal_input")
            )
            Button(
                onClick = {
                    viewModel.runTerminalCommand(cmdInput)
                    cmdInput = ""
                },
                modifier = Modifier.height(52.dp).testTag("terminal_run_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Execute Command")
            }
        }
    }
}

@Composable
private fun BuildDashboardPanel(
    viewModel: NodexViewModel,
    activeWorkspace: String,
    state: BuildDashboardState
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Android & Gradle Build — $activeWorkspace", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Button(onClick = { viewModel.runBuild("Debug APK") }, enabled = !state.isBuilding) {
                        Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Build Debug")
                    }
                    OutlinedButton(onClick = { viewModel.runBuild("Release Package") }, enabled = !state.isBuilding) {
                        Icon(Icons.Rounded.Build, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Package")
                    }
                    OutlinedButton(onClick = { viewModel.runBuild("Clean") }, enabled = !state.isBuilding) {
                        Icon(Icons.Rounded.CleaningServices, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clean")
                    }
                }
                LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                Text("${state.currentStage} • ${state.lastResult}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricTile("Errors", "${state.errorCount}", if (state.errorCount == 0) NodexEmerald else NodexRose, Modifier.weight(1f))
            MetricTile("Warnings", "${state.warningCount}", NodexAmber, Modifier.weight(1f))
            MetricTile("APK Size", "${state.apkSizeKb} KB", NodexCyan, Modifier.weight(1f))
            MetricTile("Duration", "${state.durationMs} ms", NodexIndigo, Modifier.weight(1f))
        }

        Surface(
            color = Color(0xFF030406),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (state.logs.isEmpty()) {
                    item {
                        Text("Tap 'Build Debug' to inspect syntax, resources, and compiler output.", color = Color(0xFF4B525C), fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.bodySmall)
                    }
                }
                items(state.logs) { log ->
                    val col = when (log.level) {
                        "ERROR" -> NodexRose
                        "WARN" -> NodexAmber
                        "SUCCESS" -> NodexEmerald
                        else -> Color(0xFF6B727D)
                    }
                    Text(
                        "[${log.timestamp}] [${log.level}] ${log.message}",
                        color = col,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ExtensionsAndThemePanel(
    viewModel: NodexViewModel,
    settings: NodexSettings
) {
    var selectedPrimary by remember(settings.customTheme) { mutableStateOf(settings.customTheme.primaryHex) }
    var selectedBg by remember(settings.customTheme) { mutableStateOf(settings.customTheme.backgroundHex) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Web Companion Browser IDE Card
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Zero-Install Browser IDE Companion", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    "Export a self-contained HTML/JS Nodex Web Studio file for any desktop or mobile browser.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = {
                    val htmlFile = viewModel.generateAndPreviewWebIde()
                    viewModel.fileManager.shareFile(htmlFile, "text/html")
                }) {
                    Text("Export & Share Browser IDE")
                }
            }
        }

        // Theme Mode & Custom Theme Editor
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Theme Engine & Custom Editor", style = MaterialTheme.typography.titleMedium)
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NodexThemeMode.entries.forEach { mode ->
                        androidx.compose.material3.FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.name) }
                        )
                    }
                }
                Text("Custom Dim Surface Tone", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(0xFF363D47L, 0xFF2D333CL, 0xFF33473EL, 0xFF4B4334L, 0xFF4F3439L, 0xFF433F4EL).forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .clickable {
                                    selectedPrimary = hex
                                    viewModel.saveCustomTheme(
                                        CustomThemeConfig(
                                            primaryHex = hex,
                                            secondaryHex = NodexViolet.value.toLong(),
                                            backgroundHex = selectedBg,
                                            surfaceHex = 0xFF06080BL,
                                            isDark = true
                                        )
                                    )
                                }
                        )
                    }
                }
            }
        }

        // Extension Marketplace
        Text("Extensions & Plugins Marketplace", style = MaterialTheme.typography.titleMedium)
        viewModel.marketplaceExtensions.forEach { ext ->
            val installed = ext.id in settings.installedExtensions
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${ext.name} v${ext.version}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("${ext.author} • ${ext.category} • ${ext.downloads}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(ext.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = installed, onCheckedChange = { viewModel.toggleExtension(ext.id) })
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}
