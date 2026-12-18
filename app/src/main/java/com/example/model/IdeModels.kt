package com.example.model

enum class SplitLayoutMode(val count: Int, val label: String) {
    SINGLE(1, "1 Editor"),
    TWO(2, "2 Split"),
    THREE(3, "3 Split"),
    FOUR(4, "4 Split")
}

enum class PreviewPaneMode {
    CODE,
    MARKDOWN_SPLIT,
    MARKDOWN_FULL,
    HTML_LIVE
}

data class EditorTab(
    val path: String,
    val name: String,
    val content: String,
    val savedContent: String,
    val language: String,
    val cursorLine: Int = 1,
    val cursorCol: Int = 1,
    val foldedLines: Set<Int> = emptySet()
) {
    val isDirty: Boolean get() = content != savedContent
}

data class EditorPaneState(
    val paneIndex: Int,
    val workspaceFolder: String = "",
    val tabs: List<EditorTab> = emptyList(),
    val activeTabPath: String? = null,
    val previewMode: PreviewPaneMode = PreviewPaneMode.CODE
) {
    val activeTab: EditorTab? get() = tabs.firstOrNull { it.path == activeTabPath } ?: tabs.firstOrNull()
}

data class WorkspaceFileNode(
    val name: String,
    val relativePath: String,
    val absolutePath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String,
    val depth: Int = 0
)

data class BackupEntry(
    val originalPath: String,
    val backupPath: String,
    val fileName: String,
    val timestamp: Long,
    val sizeBytes: Long
)

enum class DiffKind {
    UNCHANGED,
    ADDED,
    REMOVED
}

data class DiffLine(
    val lineNumber: Int,
    val kind: DiffKind,
    val text: String
)

data class TerminalLine(
    val id: Long,
    val text: String,
    val isError: Boolean = false,
    val isCommand: Boolean = false,
    val isSystem: Boolean = false
)

data class GitCommitEntry(
    val hash: String,
    val message: String,
    val author: String,
    val timestamp: Long,
    val filesChanged: Int
)

data class GitStatusItem(
    val relativePath: String,
    val status: String
)

data class BuildLogEntry(
    val timestamp: String,
    val level: String,
    val message: String
)

data class BuildDashboardState(
    val isBuilding: Boolean = false,
    val progress: Float = 0f,
    val currentStage: String = "Idle",
    val logs: List<BuildLogEntry> = emptyList(),
    val warningCount: Int = 0,
    val errorCount: Int = 0,
    val apkSizeKb: Long = 0L,
    val durationMs: Long = 0L,
    val lastResult: String = "Ready to build"
)

data class NodexExtension(
    val id: String,
    val name: String,
    val author: String,
    val version: String,
    val category: String,
    val description: String,
    val downloads: String
)

enum class AiActionKind(val label: String) {
    CHAT("Ask AI"),
    GENERATE_CODE("Generate Code"),
    EXPLAIN("Explain"),
    DEBUG("Debug"),
    CREATE_FILE("Create File"),
    EDIT_FILE("Edit File"),
    PLAN_PROJECT("Plan Project"),
    GENERATE_DOCS("Docs"),
    BUILD_UI("Compose UI"),
    GENERATE_XML_JSON("XML / JSON"),
    IMPROVE("Optimize")
}

data class AiChatMessage(
    val id: String,
    val role: String,
    val text: String,
    val actionKind: AiActionKind = AiActionKind.CHAT,
    val suggestedFileName: String? = null,
    val suggestedCode: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
