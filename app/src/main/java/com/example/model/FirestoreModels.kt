package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class NoteType(val label: String) {
    RICH_TEXT("Rich Text"),
    MARKDOWN("Markdown"),
    CHECKLIST("Checklist"),
    VOICE("Voice Note"),
    DRAWING("Drawing")
}

@Entity(tableName = "notes")
data class NoteItem(
    @PrimaryKey val id: String = "",
    val title: String = "",
    val content: String = "",
    val noteType: String = NoteType.MARKDOWN.name,
    val locked: Boolean = false,
    val pinHash: String? = null,
    val checklistItems: List<String> = emptyList(),
    val audioPath: String? = null,
    val drawingData: String? = null,
    val tags: List<String> = emptyList(),
    val pinned: Boolean = false,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
) {
    fun resolvedType(): NoteType =
        enumValues<NoteType>().firstOrNull { it.name == noteType } ?: NoteType.MARKDOWN
}

enum class TaskColumn(val label: String) {
    TODO("To Do"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    BUGS("Bugs"),
    IDEAS("Ideas"),
    MILESTONES("Milestones")
}

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    CRITICAL("Critical")
}

@Entity(tableName = "tasks")
data class TaskBoardItem(
    @PrimaryKey val id: String = "",
    val workspaceId: String = "ws_default",
    val title: String = "",
    val notes: String = "",
    val column: String = TaskColumn.TODO.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val progress: Long = 0L,
    val completed: Boolean = false,
    val createdAt: Long? = null,
    val updatedAt: Long? = null
) {
    fun resolvedColumn(): TaskColumn =
        enumValues<TaskColumn>().firstOrNull { it.name == column } ?: TaskColumn.TODO

    fun resolvedPriority(): TaskPriority =
        enumValues<TaskPriority>().firstOrNull { it.name == priority } ?: TaskPriority.MEDIUM
}

@Entity(tableName = "memories")
data class WorkspaceMemory(
    @PrimaryKey val id: String = "",
    val workspaceId: String = "ws_default",
    val workspaceName: String = "NodexStudio",
    val projectGoals: String = "",
    val completedTasks: String = "",
    val pendingTasks: String = "",
    val architectureNotes: String = "",
    val userInstructions: String = "",
    val codingPreferences: String = "",
    val createdAt: Long? = null,
    val updatedAt: Long? = null
)

enum class WorkspaceProjectType(val label: String) {
    ANDROID("Android Studio"),
    GRADLE("Gradle"),
    KOTLIN("Kotlin"),
    JAVA("Java"),
    WEB("Web / HTML"),
    PYTHON("Python"),
    GENERAL("General")
}

@Entity(tableName = "workspaces")
data class ProjectWorkspace(
    @PrimaryKey val id: String = "",
    val name: String = "NodexKotlinApp",
    val projectType: String = WorkspaceProjectType.ANDROID.name,
    val gitRemoteUrl: String? = null,
    val gitBranch: String = "main",
    val description: String = "",
    val createdAt: Long? = null,
    val updatedAt: Long? = null
) {
    fun resolvedType(): WorkspaceProjectType =
        enumValues<WorkspaceProjectType>().firstOrNull { it.name == projectType }
            ?: WorkspaceProjectType.ANDROID
}
