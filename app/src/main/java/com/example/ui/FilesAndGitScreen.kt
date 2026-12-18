package com.example.ui

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.core.NodexSettings
import com.example.model.BackupEntry
import com.example.model.DiffKind
import com.example.model.DiffLine
import com.example.model.GitCommitEntry
import com.example.model.GitStatusItem
import com.example.model.WorkspaceFileNode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NodexAmber
import com.example.ui.theme.NodexEmerald
import com.example.ui.theme.NodexRose
import com.example.viewmodel.NodexViewModel
import java.io.File

@Composable
fun FilesAndGitScreen(
    viewModel: NodexViewModel,
    activeWorkspace: String,
    workspaces: List<String>,
    currentFolder: String,
    files: List<WorkspaceFileNode>,
    backups: List<BackupEntry>,
    settings: NodexSettings,
    gitBranch: String,
    gitBranches: List<String>,
    gitStatus: List<GitStatusItem>,
    gitCommits: List<GitCommitEntry>,
    gitRemoteUrl: String,
    onOpenInEditor: (String) -> Unit
) {
    val context = LocalContext.current
    var subTab by remember { mutableIntStateOf(0) } // 0 = Files, 1 = Backups, 2 = Git
    var searchQuery by remember { mutableStateOf("") }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<WorkspaceFileNode?>(null) }
    var mediaViewerFile by remember { mutableStateOf<File?>(null) }
    var diffLinesDialog by remember { mutableStateOf<Pair<String, List<DiffLine>>?>(null) }

    val openDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "imported_file_${System.currentTimeMillis()}"
            viewModel.importUriToWorkspace(uri, name)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = queryDisplayName(context, uri) ?: "media_${System.currentTimeMillis()}.jpg"
            viewModel.importUriToWorkspace(uri, name)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("Files", "Backups (${backups.size})", "Git").forEachIndexed { idx, label ->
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
            0 -> {
                // Workspace Chips
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    workspaces.forEach { ws ->
                        FilterChip(
                            selected = ws == activeWorkspace,
                            onClick = { viewModel.selectWorkspace(ws) },
                            label = { Text(ws) }
                        )
                    }
                }

                // Action Row
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentFolder.isNotBlank()) {
                        IconButton(onClick = {
                            val parent = currentFolder.substringBeforeLast('/', "")
                            viewModel.navigateFolder(parent)
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Up Folder")
                        }
                    }
                    OutlinedButton(onClick = { showCreateFileDialog = true }, modifier = Modifier.testTag("new_file_btn")) {
                        Icon(Icons.Rounded.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("File")
                    }
                    OutlinedButton(onClick = { showCreateFolderDialog = true }) {
                        Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Folder")
                    }
                    OutlinedButton(onClick = { openDocLauncher.launch(arrayOf("*/*")) }) {
                        Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Import / ZIP")
                    }
                    OutlinedButton(onClick = {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    }) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Media")
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search files or code in $activeWorkspace...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                )

                val searchResults = remember(searchQuery, activeWorkspace) {
                    if (searchQuery.isBlank()) emptyList()
                    else viewModel.fileManager.searchInWorkspace(activeWorkspace, searchQuery)
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    if (searchQuery.isNotBlank()) {
                        items(searchResults) { (relPath, snippet) ->
                            Card(
                                onClick = { onOpenInEditor(relPath) },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(relPath, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                    Text(snippet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    } else {
                        items(files, key = { it.relativePath }) { node ->
                            var menuOpen by remember { mutableStateOf(false) }
                            val isBookmarked = "$activeWorkspace/${node.relativePath}" in settings.bookmarkedPaths
                            Card(
                                onClick = {
                                    if (node.isDirectory) {
                                        viewModel.navigateFolder(node.relativePath)
                                    } else {
                                        val ext = node.extension
                                        if (ext in setOf("png", "jpg", "jpeg", "webp", "gif", "mp3", "wav", "m4a", "mp4", "pdf", "zip", "apk")) {
                                            mediaViewerFile = File(node.absolutePath)
                                        } else {
                                            onOpenInEditor(node.relativePath)
                                        }
                                    }
                                },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = when {
                                            node.isDirectory -> Icons.Rounded.Folder
                                            node.extension in setOf("png", "jpg", "jpeg", "webp") -> Icons.Rounded.Image
                                            node.extension in setOf("mp3", "wav", "m4a") -> Icons.Rounded.MusicNote
                                            node.extension in setOf("zip", "apk") -> Icons.Rounded.Archive
                                            else -> Icons.Rounded.Description
                                        },
                                        contentDescription = null,
                                        tint = if (node.isDirectory) NodexAmber else MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(node.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = if (node.isDirectory) "Folder" else "${node.sizeBytes} B • ${node.extension.uppercase()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { viewModel.toggleBookmark(node.relativePath) }) {
                                        Icon(
                                            if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                            contentDescription = "Bookmark",
                                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Box {
                                        IconButton(onClick = { menuOpen = true }) {
                                            Icon(Icons.Rounded.MoreVert, contentDescription = "File Actions")
                                        }
                                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                            if (!node.isDirectory) {
                                                DropdownMenuItem(
                                                    text = { Text("Open in Code Editor") },
                                                    onClick = { menuOpen = false; onOpenInEditor(node.relativePath) }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Open in Media / Doc Viewer") },
                                                    onClick = { menuOpen = false; mediaViewerFile = File(node.absolutePath) }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text("Rename") },
                                                leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, null) },
                                                onClick = { menuOpen = false; renameTarget = node }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Duplicate") },
                                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                                onClick = { menuOpen = false; viewModel.duplicateFileNode(node.relativePath) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Move to Root") },
                                                onClick = { menuOpen = false; viewModel.copyOrMoveFileNode(node.relativePath, "", move = true) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Delete", color = NodexRose) },
                                                leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = NodexRose) },
                                                onClick = { menuOpen = false; viewModel.deleteFileNode(node.relativePath) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // Backup Manager (.ndx.bak)
                if (backups.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(44.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("No .ndx.bak backups yet. Saving any file creates an automatic backup snapshot.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(backups, key = { it.backupPath }) { bak ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${bak.fileName}.ndx.bak", style = MaterialTheme.typography.titleSmall)
                                        Text("${bak.originalPath} • ${bak.sizeBytes} B", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = {
                                        val diff = viewModel.compareBackupDiff(bak)
                                        diffLinesDialog = bak.fileName to diff
                                    }) {
                                        Icon(Icons.Rounded.Compare, contentDescription = "Compare Diff")
                                    }
                                    IconButton(onClick = { viewModel.restoreBackup(bak) }) {
                                        Icon(Icons.Rounded.Restore, contentDescription = "Restore Backup", tint = NodexEmerald)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                // Git Source Control
                GitPanel(
                    viewModel = viewModel,
                    gitBranch = gitBranch,
                    gitBranches = gitBranches,
                    gitStatus = gitStatus,
                    gitCommits = gitCommits,
                    gitRemoteUrl = gitRemoteUrl
                )
            }
        }
    }

    if (showCreateFileDialog) {
        var fileName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFileDialog = false },
            title = { Text("Create New File") },
            text = {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("Filename (e.g., Main.kt, app.py, index.html)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (fileName.isNotBlank()) {
                        viewModel.createNewFile(fileName.trim())
                        showCreateFileDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateFileDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCreateFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text("Create Folder") },
            text = {
                OutlinedTextField(value = folderName, onValueChange = { folderName = it }, label = { Text("Folder name") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    if (folderName.isNotBlank()) {
                        viewModel.createNewFolder(folderName.trim())
                        showCreateFolderDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") } }
        )
    }

    if (renameTarget != null) {
        var newName by remember(renameTarget) { mutableStateOf(renameTarget!!.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename ${renameTarget!!.name}") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameFileNode(renameTarget!!.relativePath, newName)
                    renameTarget = null
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    if (diffLinesDialog != null) {
        val (fileName, diff) = diffLinesDialog!!
        AlertDialog(
            onDismissRequest = { diffLinesDialog = null },
            title = { Text("Compare Backup: $fileName") },
            text = {
                LazyColumn(modifier = Modifier.height(340.dp)) {
                    items(diff) { line ->
                        val bg = when (line.kind) {
                            DiffKind.ADDED -> NodexEmerald.copy(alpha = 0.2f)
                            DiffKind.REMOVED -> NodexRose.copy(alpha = 0.2f)
                            DiffKind.UNCHANGED -> Color.Transparent
                        }
                        val prefix = when (line.kind) {
                            DiffKind.ADDED -> "+ "
                            DiffKind.REMOVED -> "- "
                            DiffKind.UNCHANGED -> "  "
                        }
                        Text(
                            text = "${line.lineNumber}: $prefix${line.text}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().background(bg).padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { diffLinesDialog = null }) { Text("Close") } }
        )
    }

    if (mediaViewerFile != null) {
        MediaAndDocViewerDialog(
            file = mediaViewerFile!!,
            viewModel = viewModel,
            onDismiss = { mediaViewerFile = null }
        )
    }
}

@Composable
private fun GitPanel(
    viewModel: NodexViewModel,
    gitBranch: String,
    gitBranches: List<String>,
    gitStatus: List<GitStatusItem>,
    gitCommits: List<GitCommitEntry>,
    gitRemoteUrl: String
) {
    var commitMessage by remember { mutableStateOf("") }
    var cloneUrl by remember { mutableStateOf(gitRemoteUrl.ifBlank { "https://github.com/LGT09/" }) }
    var newBranchName by remember { mutableStateOf("") }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Branches (Active: $gitBranch)", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        gitBranches.forEach { b ->
                            FilterChip(selected = b == gitBranch, onClick = { viewModel.gitSwitchBranch(b) }, label = { Text(b) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newBranchName,
                            onValueChange = { newBranchName = it },
                            label = { Text("New branch") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            if (newBranchName.isNotBlank()) {
                                viewModel.gitCreateBranch(newBranchName.trim())
                                newBranchName = ""
                            }
                        }) { Text("Branch") }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Commit & Sync (${gitStatus.size} changed files)", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = commitMessage,
                        onValueChange = { commitMessage = it },
                        label = { Text("Commit message") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            viewModel.gitCommit(commitMessage.ifBlank { "Update workspace" })
                            commitMessage = ""
                        }, modifier = Modifier.weight(1f)) {
                            Text("Commit")
                        }
                        OutlinedButton(onClick = { viewModel.gitPull() }) {
                            Icon(Icons.Rounded.CloudDownload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pull")
                        }
                        OutlinedButton(onClick = { viewModel.gitPush(cloneUrl) }) {
                            Icon(Icons.Rounded.CloudUpload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Push")
                        }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Clone GitHub Repository", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = cloneUrl,
                        onValueChange = { cloneUrl = it },
                        label = { Text("GitHub Repository URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = { viewModel.gitClone(cloneUrl) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Clone into New Workspace")
                    }
                }
            }
        }

        if (gitCommits.isNotEmpty()) {
            item { Text("Commit History", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
            items(gitCommits) { commit ->
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(commit.message, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("${commit.author} • ${commit.filesChanged} file(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(commit.hash, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaAndDocViewerDialog(
    file: File,
    viewModel: NodexViewModel,
    onDismiss: () -> Unit
) {
    val ext = file.extension.lowercase()
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }

    DisposableEffect(file) {
        onDispose { runCatching { mediaPlayer?.release() } }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Box(modifier = Modifier.fillMaxWidth().height(340.dp), contentAlignment = Alignment.Center) {
                when (ext) {
                    in setOf("png", "jpg", "jpeg", "webp", "gif") -> {
                        AsyncImage(
                            model = file,
                            contentDescription = file.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    in setOf("mp3", "wav", "m4a", "ogg") -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = {
                                if (isPlaying) {
                                    runCatching { mediaPlayer?.stop(); mediaPlayer?.release() }
                                    mediaPlayer = null
                                    isPlaying = false
                                } else {
                                    runCatching {
                                        mediaPlayer = MediaPlayer().apply {
                                            setDataSource(file.absolutePath)
                                            prepare()
                                            setOnCompletionListener { isPlaying = false }
                                            start()
                                        }
                                        isPlaying = true
                                    }
                                }
                            }) {
                                Icon(if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isPlaying) "Stop Audio" else "Play Audio")
                            }
                        }
                    }
                    in setOf("mp4", "mkv", "webm") -> {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoPath(file.absolutePath)
                                    start()
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    "pdf" -> {
                        val pageBitmap = remember(file) {
                            runCatching {
                                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                                val renderer = PdfRenderer(pfd)
                                val page = renderer.openPage(0)
                                val bmp = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                page.close()
                                renderer.close()
                                pfd.close()
                                bmp
                            }.getOrNull()
                        }
                        if (pageBitmap != null) {
                            Image(bitmap = pageBitmap.asImageBitmap(), contentDescription = "PDF Page 1", modifier = Modifier.fillMaxSize())
                        } else {
                            Text("Unable to render PDF preview.")
                        }
                    }
                    in setOf("zip", "apk") -> {
                        val entries = remember(file) { viewModel.fileManager.inspectArchiveEntries(file) }
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(entries) { entry ->
                                Text(entry, style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMonoFontFamily, modifier = Modifier.padding(vertical = 3.dp))
                            }
                        }
                    }
                    else -> {
                        val text = remember(file) { runCatching { file.readText().take(4000) }.getOrDefault("Binary file (${file.length()} bytes)") }
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            item { Text(text, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
        }
    }.getOrNull()
}
