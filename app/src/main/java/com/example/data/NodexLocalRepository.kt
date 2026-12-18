package com.example.data

import android.content.Context
import com.example.model.NoteItem
import com.example.model.NoteType
import com.example.model.ProjectWorkspace
import com.example.model.TaskBoardItem
import com.example.model.TaskColumn
import com.example.model.TaskPriority
import com.example.model.WorkspaceMemory
import com.example.model.WorkspaceProjectType
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class NodexLocalRepository(private val db: NodexLocalDatabase) {
    constructor(context: Context) : this(NodexLocalDatabase.getInstance(context))

    private fun sanitizeId(rawId: String?, prefix: String): String {
        val cleaned = rawId.orEmpty().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return if (cleaned.isNotBlank() && cleaned.length <= 128) cleaned
        else "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    }

    fun observeNotes(): Flow<List<NoteItem>> = db.noteDao().observeAll()

    fun observeTasks(): Flow<List<TaskBoardItem>> = db.taskDao().observeAll()

    fun observeMemories(): Flow<List<WorkspaceMemory>> = db.memoryDao().observeAll()

    fun observeWorkspaces(): Flow<List<ProjectWorkspace>> = db.workspaceDao().observeAll()

    suspend fun saveNote(note: NoteItem): Result<String> = runCatching {
        val now = System.currentTimeMillis()
        val id = if (note.id.isBlank()) sanitizeId("note_$now", "note") else sanitizeId(note.id, "note")
        db.noteDao().upsert(
            note.copy(
                id = id,
                title = note.title.trim().ifBlank { "Untitled Note" }.take(200),
                content = note.content.take(50000),
                createdAt = note.createdAt ?: now,
                updatedAt = now
            )
        )
        id
    }

    suspend fun deleteNote(noteId: String): Result<Unit> = runCatching {
        db.noteDao().deleteById(sanitizeId(noteId, "note"))
    }

    suspend fun saveTask(task: TaskBoardItem): Result<String> = runCatching {
        val now = System.currentTimeMillis()
        val id = if (task.id.isBlank()) sanitizeId("task_$now", "task") else sanitizeId(task.id, "task")
        db.taskDao().upsert(
            task.copy(
                id = id,
                title = task.title.trim().ifBlank { "Untitled Task" }.take(200),
                notes = task.notes.take(2000),
                progress = task.progress.coerceIn(0L, 100L),
                createdAt = task.createdAt ?: now,
                updatedAt = now
            )
        )
        id
    }

    suspend fun deleteTask(taskId: String): Result<Unit> = runCatching {
        db.taskDao().deleteById(sanitizeId(taskId, "task"))
    }

    suspend fun saveMemory(memory: WorkspaceMemory): Result<String> = runCatching {
        val now = System.currentTimeMillis()
        val id = if (memory.id.isBlank()) sanitizeId("mem_${memory.workspaceName}", "mem") else sanitizeId(memory.id, "mem")
        db.memoryDao().upsert(
            memory.copy(
                id = id,
                createdAt = memory.createdAt ?: now,
                updatedAt = now
            )
        )
        id
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> = runCatching {
        db.memoryDao().deleteById(sanitizeId(memoryId, "mem"))
    }

    suspend fun saveWorkspace(workspace: ProjectWorkspace): Result<String> = runCatching {
        val now = System.currentTimeMillis()
        val id = if (workspace.id.isBlank()) sanitizeId("ws_${workspace.name}", "ws") else sanitizeId(workspace.id, "ws")
        db.workspaceDao().upsert(
            workspace.copy(
                id = id,
                createdAt = workspace.createdAt ?: now,
                updatedAt = now
            )
        )
        id
    }

    suspend fun ensureDefaultDataSeeded() {
        val now = System.currentTimeMillis()
        if (db.workspaceDao().count() == 0) {
            db.workspaceDao().upsert(
                ProjectWorkspace(
                    id = "ws_NodexKotlinApp",
                    name = "NodexKotlinApp",
                    projectType = WorkspaceProjectType.ANDROID.name,
                    gitBranch = "main",
                    description = "Starter Android Kotlin & Jetpack Compose workspace inside Nodex.",
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        if (db.noteDao().count() == 0) {
            db.noteDao().upsert(
                NoteItem(
                    id = "note_welcome",
                    title = "Welcome to Nodex Notes Studio",
                    content = "# Nodex Mobile IDE\n\nWrite • Build • Debug • Create\n\n- Switch between Rich Text, Markdown, Checklists, Voice Notes, and Drawings.\n- All code saves create `.ndx.bak` backups automatically.\n- Everything stays offline and auth-free on your device.",
                    noteType = NoteType.MARKDOWN.name,
                    pinned = true,
                    tags = listOf("guide", "nodex"),
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        if (db.taskDao().count() == 0) {
            db.taskDao().upsert(
                TaskBoardItem(
                    id = "task_starter_1",
                    workspaceId = "ws_NodexKotlinApp",
                    title = "Explore Multi-Split Editor & Live Previews",
                    notes = "Open 2, 3, or 4 split panes and preview HTML or Markdown live.",
                    column = TaskColumn.TODO.name,
                    priority = TaskPriority.HIGH.name,
                    progress = 20L,
                    completed = false,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        if (db.memoryDao().count() == 0) {
            db.memoryDao().upsert(
                WorkspaceMemory(
                    id = "mem_ws_NodexKotlinApp",
                    workspaceId = "ws_NodexKotlinApp",
                    workspaceName = "NodexKotlinApp",
                    projectGoals = "Build clean Android Kotlin + Jetpack Compose mobile features.",
                    completedTasks = "Initialized project scaffold and starter Gradle files.",
                    pendingTasks = "Add unit tests and package APK build.",
                    architectureNotes = "MVVM + Material 3 + Kotlin Coroutines",
                    userInstructions = "Prefer concise, idiomatic Kotlin code.",
                    codingPreferences = "4-space indent, explicit types for public APIs",
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }
}
