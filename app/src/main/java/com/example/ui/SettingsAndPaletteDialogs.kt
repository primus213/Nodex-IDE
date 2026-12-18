package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CustomAiProviderConfig
import com.example.core.NodexSettings
import com.example.core.SecurityUtils
import com.example.model.SplitLayoutMode
import com.example.model.WorkspaceFileNode
import com.example.ui.theme.NodexThemeMode
import com.example.viewmodel.NodexViewModel

@Composable
fun CommandPaletteDialog(
    allFiles: List<WorkspaceFileNode>,
    onOpenFile: (String) -> Unit,
    onSetSplit: (SplitLayoutMode) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTutorial: () -> Unit,
    onSwitchTab: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val commands = listOf(
        "View: Single Editor" to { onSetSplit(SplitLayoutMode.SINGLE); onSwitchTab(0) },
        "View: 2 Split Editors" to { onSetSplit(SplitLayoutMode.TWO); onSwitchTab(0) },
        "View: 3 Split Editors" to { onSetSplit(SplitLayoutMode.THREE); onSwitchTab(0) },
        "View: 4 Split Editors" to { onSetSplit(SplitLayoutMode.FOUR); onSwitchTab(0) },
        "Navigate: Notes Studio" to { onSwitchTab(1) },
        "Navigate: Files & Git" to { onSwitchTab(2) },
        "Navigate: AI Studio & Task Board" to { onSetSplit(SplitLayoutMode.SINGLE); onSwitchTab(3) },
        "Navigate: Terminal, Build & Extensions" to { onSwitchTab(4) },
        "Help: Open App Card Tutorial" to { onOpenTutorial() },
        "Preferences: Open Nodex Settings" to { onOpenSettings() }
    )

    val filteredCommands = commands.filter { query.isBlank() || it.first.contains(query, ignoreCase = true) }
    val filteredFiles = allFiles.filter { !it.isDirectory && (query.isBlank() || it.relativePath.contains(query, ignoreCase = true)) }.take(15)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Command Palette") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Type a command or filename...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("command_palette_input")
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(filteredCommands) { (label, action) ->
                        Card(
                            onClick = { action(); onDismiss() },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(10.dp))
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    items(filteredFiles) { file ->
                        Card(
                            onClick = { onOpenFile(file.relativePath); onSwitchTab(0); onDismiss() },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Code, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(10.dp))
                                Text(file.relativePath, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun SettingsDialog(
    viewModel: NodexViewModel,
    settings: NodexSettings,
    aiTestResult: String?,
    onOpenTutorial: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var useCustomAi by remember(settings.aiConfig) { mutableStateOf(settings.aiConfig.useCustomProvider) }
    var providerName by remember(settings.aiConfig) { mutableStateOf(settings.aiConfig.providerName) }
    var endpoint by remember(settings.aiConfig) { mutableStateOf(settings.aiConfig.endpoint) }
    var apiKey by remember(settings.aiConfig) { mutableStateOf(settings.aiConfig.apiKey) }
    var model by remember(settings.aiConfig) { mutableStateOf(settings.aiConfig.model) }
    var temp by remember(settings.aiConfig) { mutableFloatStateOf(settings.aiConfig.temperature) }
    var headersJson by remember(settings.aiConfig) { mutableStateOf(settings.aiConfig.customHeadersJson) }
    var vaultPin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nodex Settings & About") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Appearance", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    NodexThemeMode.entries.forEach { mode ->
                        androidx.compose.material3.FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.name) }
                        )
                    }
                }

                HorizontalDivider()
                Text("Code Editor", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text("Font Size: ${settings.editorFontSizeSp.toInt()} sp", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = settings.editorFontSizeSp,
                    onValueChange = { viewModel.updateEditorSettings(fontSizeSp = it) },
                    valueRange = 10f..22f
                )
                SettingToggle("Line Numbers", settings.showLineNumbers) { viewModel.updateEditorSettings(showLineNumbers = it) }
                SettingToggle("Mini-map", settings.showMiniMap) { viewModel.updateEditorSettings(showMiniMap = it) }
                SettingToggle("Auto-Indent", settings.autoIndent) { viewModel.updateEditorSettings(autoIndent = it) }
                SettingToggle("Auto-Save", settings.autoSave) { viewModel.updateEditorSettings(autoSave = it) }
                SettingToggle("Auto-Backup (.ndx.bak)", settings.autoBackup) { viewModel.updateEditorSettings(autoBackup = it) }
                SettingToggle("Word Wrap", settings.wordWrap) { viewModel.updateEditorSettings(wordWrap = it) }
                SettingToggle("Build Notifications", settings.buildNotifications) { viewModel.updateEditorSettings(buildNotifications = it) }

                HorizontalDivider()
                Text("AI Provider Configuration", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    "Local-only configuration. Any optional API key stays strictly on this device and is never synced or backed up.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SettingToggle("Use Custom AI Provider", useCustomAi) { useCustomAi = it }
                if (useCustomAi) {
                    OutlinedTextField(value = providerName, onValueChange = { providerName = it }, label = { Text("Provider Name") }, singleLine = true)
                    OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("API Endpoint") }, singleLine = true)
                    OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("API Key (local only, optional)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                    OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model") }, singleLine = true)
                    Text("Temperature: ${"%.1f".format(temp)}", style = MaterialTheme.typography.bodySmall)
                    Slider(value = temp, onValueChange = { temp = it }, valueRange = 0f..1.5f)
                    OutlinedTextField(value = headersJson, onValueChange = { headersJson = it }, label = { Text("Custom Headers JSON") }, minLines = 2)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        viewModel.saveAiProviderConfig(
                            CustomAiProviderConfig(useCustomAi, providerName, endpoint, apiKey, model, temp, headersJson)
                        )
                    }) { Text("Save AI") }
                    if (useCustomAi) {
                        OutlinedButton(onClick = {
                            viewModel.testCustomAiConnection(
                                CustomAiProviderConfig(true, providerName, endpoint, apiKey, model, temp, headersJson)
                            )
                        }) { Text("Test Connection") }
                    }
                }
                if (!aiTestResult.isNullOrBlank()) {
                    Text(aiTestResult, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }

                HorizontalDivider()
                Text("Security (Local Vault)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = vaultPin,
                        onValueChange = { vaultPin = it },
                        label = { Text("Master Vault PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        if (vaultPin.isNotBlank()) {
                            viewModel.saveVaultPinHash(SecurityUtils.sha256(vaultPin))
                            vaultPin = ""
                            viewModel.showStatus("Master Vault PIN updated")
                        }
                    }) { Text("Set") }
                }

                HorizontalDivider()
                Text("About Nodex", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                OutlinedButton(onClick = onOpenTutorial) {
                    Text("Open App Card Tutorial")
                }
                Text("Nodex • Write • Build • Debug • Create", fontWeight = FontWeight.Bold)
                Text("Developer: ${stringResource(R.string.developer_name)}", style = MaterialTheme.typography.bodySmall)
                Text("Company: ${stringResource(R.string.company_name)}", style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.copyright_notice), style = MaterialTheme.typography.bodySmall)
                Text(stringResource(R.string.made_in_zimbabwe), style = MaterialTheme.typography.bodySmall)

                val website = stringResource(R.string.website_url)
                val support = stringResource(R.string.support_url)
                val github = stringResource(R.string.github_url)
                val whatsapp = stringResource(R.string.whatsapp_channel_url)
                val email = stringResource(R.string.support_email)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(website))) } }) { Text("Website") }
                    TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(github))) } }) { Text("GitHub") }
                    TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(support))) } }) { Text("Support") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(whatsapp))) } }) { Text("WhatsApp Channel") }
                    TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email"))) } }) { Text("Email") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
