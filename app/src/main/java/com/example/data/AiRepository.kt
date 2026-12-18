package com.example.data

import android.util.Log
import com.example.core.CustomAiProviderConfig
import com.example.model.AiActionKind
import com.example.model.TaskBoardItem
import com.example.model.TaskColumn
import com.example.model.TaskPriority
import com.example.model.WorkspaceMemory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "NodexAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class AiRepository {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private fun systemPromptText(): String = """
        You are Nodex AI Studio, an expert senior software engineer and mobile IDE assistant inside Nodex (by Traxxion Tech).
        Be precise, concise, and production-ready.
        When generating or editing code, return clean fenced code blocks with the target filename in a comment or header when relevant.
    """.trimIndent()

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(systemPromptText()) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val taskPlanSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "tasks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "title" to Schema.string(description = "Short actionable task title"),
                            "notes" to Schema.string(description = "Implementation details"),
                            "column" to Schema.enumeration(
                                values = listOf("TODO", "IN_PROGRESS", "BUGS", "IDEAS", "MILESTONES"),
                                description = "Board column"
                            ),
                            "priority" to Schema.enumeration(
                                values = listOf("LOW", "MEDIUM", "HIGH", "CRITICAL"),
                                description = "Task priority"
                            )
                        )
                    ),
                    description = "List of planned project tasks"
                )
            )
        )
    }

    private fun taskPlanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = taskPlanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPlannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = taskPlanConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackPlannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = taskPlanConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamAssistantResponse(
        userPrompt: String,
        actionKind: AiActionKind,
        activeFileName: String?,
        activeFileContent: String?,
        memory: WorkspaceMemory?,
        customConfig: CustomAiProviderConfig
    ): Flow<String> = flow {
        val fullPrompt = buildString {
            appendLine("Action: ${actionKind.label}")
            if (memory != null) {
                appendLine("Workspace Memory (${memory.workspaceName}):")
                if (memory.projectGoals.isNotBlank()) appendLine("- Goals: ${memory.projectGoals}")
                if (memory.architectureNotes.isNotBlank()) appendLine("- Architecture: ${memory.architectureNotes}")
                if (memory.codingPreferences.isNotBlank()) appendLine("- Preferences: ${memory.codingPreferences}")
                if (memory.userInstructions.isNotBlank()) appendLine("- Instructions: ${memory.userInstructions}")
            }
            if (!activeFileName.isNullOrBlank() && !activeFileContent.isNullOrBlank()) {
                appendLine("Active Editor File ($activeFileName):")
                appendLine("```")
                appendLine(activeFileContent.take(6000))
                appendLine("```")
            }
            appendLine("User Request:")
            appendLine(userPrompt)
        }

        if (customConfig.useCustomProvider && customConfig.endpoint.isNotBlank()) {
            val responseText = callCustomProvider(fullPrompt, customConfig)
            emit(responseText)
        } else {
            if (runCatching { com.google.firebase.FirebaseApp.getInstance() }.isFailure) {
                throw IllegalStateException("Built-in Firebase AI is unavailable in this build. Enable Custom AI Provider in Settings.")
            }
            val result = runWithFallback { model ->
                val accumulated = StringBuilder()
                model.generateContentStream(fullPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
            if (result.isBlank()) {
                throw IllegalStateException("AI model returned an empty response.")
            }
        }
    }

    suspend fun generateProjectPlan(
        goalPrompt: String,
        workspaceId: String,
        customConfig: CustomAiProviderConfig
    ): List<TaskBoardItem> {
        if (customConfig.useCustomProvider && customConfig.endpoint.isNotBlank()) {
            val raw = callCustomProvider(
                prompt = "Return ONLY raw JSON object {\"tasks\":[{\"title\":\"...\",\"notes\":\"...\",\"column\":\"TODO|IN_PROGRESS|BUGS|IDEAS|MILESTONES\",\"priority\":\"LOW|MEDIUM|HIGH|CRITICAL\"}]} for this software project goal: $goalPrompt",
                config = customConfig
            )
            return parseTaskPlanJson(raw, workspaceId)
        }

        if (runCatching { com.google.firebase.FirebaseApp.getInstance() }.isFailure) {
            throw IllegalStateException("Built-in Firebase AI is unavailable in this build. Enable Custom AI Provider in Settings.")
        }
        val jsonString = runWithFallback(primaryPlannerModel, fallbackPlannerModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(
                "Create a structured 5-to-7 item software engineering task plan for: $goalPrompt"
            ).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) throw IllegalStateException("Planner returned an empty response.")
        return parseTaskPlanJson(jsonString, workspaceId)
    }

    private fun parseTaskPlanJson(rawJson: String, workspaceId: String): List<TaskBoardItem> {
        val cleaned = rawJson.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val root = JSONObject(cleaned)
        val arr = root.getJSONArray("tasks")
        return (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            val col = enumValues<TaskColumn>().firstOrNull { it.name == obj.optString("column") }
                ?: TaskColumn.TODO
            val prio = enumValues<TaskPriority>().firstOrNull { it.name == obj.optString("priority") }
                ?: TaskPriority.MEDIUM
            TaskBoardItem(
                workspaceId = workspaceId,
                title = obj.optString("title", "Planned Task").take(200),
                notes = obj.optString("notes", "").take(2000),
                column = col.name,
                priority = prio.name,
                progress = if (col == TaskColumn.COMPLETED) 100L else 0L,
                completed = col == TaskColumn.COMPLETED
            )
        }
    }

    suspend fun testCustomConnection(config: CustomAiProviderConfig): Result<String> = withContext(Dispatchers.IO) {
        try {
            val reply = callCustomProvider("Reply with OK and your model name.", config)
            Result.success("Connected (${config.providerName}): ${reply.take(120)}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun callCustomProvider(
        prompt: String,
        config: CustomAiProviderConfig
    ): String = withContext(Dispatchers.IO) {
        val bodyJson = JSONObject().apply {
            put("model", config.model.ifBlank { "gpt-4o-mini" })
            put("temperature", config.temperature.toDouble())
            put(
                "messages",
                JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", systemPromptText()))
                    put(JSONObject().put("role", "user").put("content", prompt))
                }
            )
        }

        val reqBuilder = Request.Builder()
            .url(config.endpoint.trim())
            .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Content-Type", "application/json")

        if (config.apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer ${config.apiKey.trim()}")
        }

        if (config.customHeadersJson.isNotBlank()) {
            runCatching {
                val headersObj = JSONObject(config.customHeadersJson)
                headersObj.keys().forEach { key ->
                    reqBuilder.header(key, headersObj.optString(key))
                }
            }
        }

        httpClient.newCall(reqBuilder.build()).execute().use { response ->
            val rawBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}: ${rawBody.take(300)}")
            }
            val parsed = JSONObject(rawBody)
            val choices = parsed.optJSONArray("choices")
            if (choices != null && choices.length() > 0) {
                choices.getJSONObject(0)
                    .optJSONObject("message")
                    ?.optString("content")
                    ?.takeIf { it.isNotBlank() }
                    ?: rawBody
            } else {
                parsed.optString("response").ifBlank { parsed.optString("text", rawBody) }
            }
        }
    }
}
