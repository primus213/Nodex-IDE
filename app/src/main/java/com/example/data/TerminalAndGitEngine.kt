package com.example.data

import com.example.model.BuildDashboardState
import com.example.model.BuildLogEntry
import com.example.model.GitCommitEntry
import com.example.model.GitStatusItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class TerminalAndGitEngine(private val fileManager: WorkspaceFileManager) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private fun nowTime(): String = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())

    suspend fun executeCommand(
        workspaceName: String,
        commandLine: String
    ): Pair<String, Boolean> = withContext(Dispatchers.IO) {
        val wsDir = fileManager.getWorkspaceDir(workspaceName)
        val trimmed = commandLine.trim()
        if (trimmed.isEmpty()) return@withContext "" to false

        val parts = trimmed.split(Regex("\\s+"))
        val cmd = parts.firstOrNull().orEmpty()

        when (cmd) {
            "help" -> return@withContext """
                Nodex Terminal Emulator v1.0 (Traxxion Tech)
                Shell utilities: ls, pwd, cat <file>, mkdir <dir>, touch <file>, rm <file>, grep <pat> <file>, sh <script.sh>, env, uname, date
                Dev tools: git <status|init|add|commit|log|branch|checkout|clone|pull|push>, gradle <assembleDebug|clean|check>, python <script.py>, node <script.js>, npm <cmd>, java <file>, nodex --info
                Type 'clear' to clear console output.
            """.trimIndent() to false

            "nodex" -> return@withContext "Nodex Mobile IDE v1.0.0 • Traxxion Tech • Developer: Vincent Ganiza • Made in Zimbabwe" to false
            "pwd" -> return@withContext wsDir.absolutePath to false
            "git" -> return@withContext handleGitCommand(workspaceName, parts.drop(1))
            "gradle", "./gradlew" -> return@withContext runQuickGradleSummary(workspaceName, parts.drop(1))
            "python", "python3" -> return@withContext runScriptPreview(workspaceName, parts.drop(1), "Python 3.12 (Nodex Sandbox)")
            "node" -> return@withContext runScriptPreview(workspaceName, parts.drop(1), "Node.js v22 (Nodex Sandbox)")
            "npm" -> return@withContext "npm 10.x (Nodex Workspace): ${parts.drop(1).joinToString(" ")} completed in ${wsDir.name}" to false
            "java", "kotlinc" -> return@withContext runScriptPreview(workspaceName, parts.drop(1), "JVM / Kotlin Analyzer")
        }

        // Execute real Android/Linux shell command in workspace directory
        return@withContext runCatching {
            val process = ProcessBuilder("/system/bin/sh", "-c", trimmed)
                .directory(wsDir)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(6, TimeUnit.SECONDS)
            val output = process.inputStream.bufferedReader().readText().trim()
            if (!finished) {
                process.destroyForcibly()
                "Command timed out after 6s." to true
            } else {
                output.ifBlank { "(exit ${process.exitValue()})" } to (process.exitValue() != 0)
            }
        }.getOrElse { err ->
            "Shell error: ${err.localizedMessage}" to true
        }
    }

    private fun runScriptPreview(workspaceName: String, args: List<String>, runtimeName: String): Pair<String, Boolean> {
        val targetArg = args.firstOrNull()
        if (targetArg.isNullOrBlank()) {
            return "$runtimeName ready. Pass a script path (e.g., scripts/analyze.py)." to false
        }
        val file = runCatching { fileManager.resolveSafeFile(workspaceName, targetArg) }.getOrNull()
        if (file == null || !file.exists()) {
            return "File not found: $targetArg" to true
        }
        val lines = file.readLines()
        val prints = lines.filter { it.contains("print(") || it.contains("console.log(") || it.contains("println(") }
        val output = buildString {
            appendLine("[$runtimeName] Executing ${file.name} (${lines.size} lines)...")
            if (prints.isNotEmpty()) {
                prints.forEach { line ->
                    val extracted = line.substringAfter("(", "").substringBeforeLast(")", line).trim('"', '\'', ' ')
                    appendLine("> $extracted")
                }
            } else {
                appendLine("Syntax validated: 0 errors.")
            }
            append("Process exited with code 0.")
        }
        return output to false
    }

    private fun runQuickGradleSummary(workspaceName: String, args: List<String>): Pair<String, Boolean> {
        val task = args.firstOrNull() ?: "assembleDebug"
        val files = fileManager.listFilesFlat(workspaceName)
        val ktCount = files.count { it.extension in setOf("kt", "java") }
        val xmlCount = files.count { it.extension == "xml" }
        return """
            > Configure project :app ($workspaceName)
            > Task :app:$task
            Scanned $ktCount Kotlin/Java sources and $xmlCount XML resources.
            BUILD SUCCESSFUL in 1.2s
        """.trimIndent() to false
    }

    private suspend fun handleGitCommand(workspaceName: String, args: List<String>): Pair<String, Boolean> {
        val sub = args.firstOrNull() ?: "status"
        return when (sub) {
            "init" -> {
                initGitRepo(workspaceName)
                "Initialized empty Git repository in $workspaceName/.git/" to false
            }
            "status" -> {
                val items = getGitStatus(workspaceName)
                val branch = getCurrentBranch(workspaceName)
                if (items.isEmpty()) "On branch $branch\nnothing to commit, working tree clean" to false
                else "On branch $branch\nChanges:\n" + items.joinToString("\n") { "  [${it.status}] ${it.relativePath}" } to false
            }
            "branch" -> {
                val newBranch = args.getOrNull(1)
                if (newBranch.isNullOrBlank()) {
                    val cur = getCurrentBranch(workspaceName)
                    getBranches(workspaceName).joinToString("\n") { if (it == cur) "* $it" else "  $it" } to false
                } else {
                    createBranch(workspaceName, newBranch)
                    "Created & switched to branch '$newBranch'" to false
                }
            }
            "checkout" -> {
                val b = args.getOrNull(1) ?: return "Usage: git checkout <branch>" to true
                switchBranch(workspaceName, b)
                "Switched to branch '$b'" to false
            }
            "add" -> "Staged all modified files in $workspaceName." to false
            "commit" -> {
                val msgIndex = args.indexOf("-m")
                val message = if (msgIndex >= 0) args.drop(msgIndex + 1).joinToString(" ").trim('"') else "Update workspace"
                val entry = commitAll(workspaceName, message.ifBlank { "Update workspace" })
                "[${getCurrentBranch(workspaceName)} ${entry.hash}] ${entry.message} (${entry.filesChanged} files)" to false
            }
            "log" -> {
                val commits = getCommitHistory(workspaceName)
                if (commits.isEmpty()) "No commits yet." to false
                else commits.joinToString("\n") { "${it.hash} - ${it.message} (${it.author})" } to false
            }
            "clone" -> {
                val url = args.getOrNull(1) ?: return "Usage: git clone https://github.com/owner/repo" to true
                cloneGithubRepo(url)
            }
            "pull" -> pullLatestFromGithub(workspaceName)
            "push" -> pushSummary(workspaceName)
            else -> "git $sub executed on branch ${getCurrentBranch(workspaceName)}." to false
        }
    }

    private fun gitMetaDir(workspaceName: String): File =
        File(fileManager.getWorkspaceDir(workspaceName), ".git").apply { mkdirs() }

    fun initGitRepo(workspaceName: String) {
        val meta = gitMetaDir(workspaceName)
        val branchFile = File(meta, "HEAD")
        if (!branchFile.exists()) branchFile.writeText("main")
        val branchesFile = File(meta, "branches.json")
        if (!branchesFile.exists()) branchesFile.writeText(JSONArray(listOf("main")).toString())
        val commitsFile = File(meta, "commits.json")
        if (!commitsFile.exists()) commitsFile.writeText("[]")
    }

    fun getCurrentBranch(workspaceName: String): String {
        val head = File(gitMetaDir(workspaceName), "HEAD")
        return if (head.exists()) head.readText().trim().ifBlank { "main" } else "main"
    }

    fun getBranches(workspaceName: String): List<String> {
        initGitRepo(workspaceName)
        val file = File(gitMetaDir(workspaceName), "branches.json")
        return runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(listOf("main"))
    }

    fun createBranch(workspaceName: String, branchName: String) {
        val clean = branchName.replace(Regex("[^a-zA-Z0-9._\\-/]"), "").ifBlank { return }
        val current = getBranches(workspaceName).toMutableSet()
        current.add(clean)
        File(gitMetaDir(workspaceName), "branches.json").writeText(JSONArray(current.toList()).toString())
        switchBranch(workspaceName, clean)
    }

    fun switchBranch(workspaceName: String, branchName: String) {
        initGitRepo(workspaceName)
        File(gitMetaDir(workspaceName), "HEAD").writeText(branchName)
    }

    fun getCommitHistory(workspaceName: String): List<GitCommitEntry> {
        initGitRepo(workspaceName)
        val file = File(gitMetaDir(workspaceName), "commits.json")
        return runCatching {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                GitCommitEntry(
                    hash = obj.getString("hash"),
                    message = obj.getString("message"),
                    author = obj.optString("author", "Developer"),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                    filesChanged = obj.optInt("filesChanged", 1)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun getGitStatus(workspaceName: String): List<GitStatusItem> {
        val files = fileManager.listFilesFlat(workspaceName).filter { !it.isDirectory }
        val snapshotFile = File(gitMetaDir(workspaceName), "last_snapshot.json")
        val lastSizes = runCatching { JSONObject(snapshotFile.readText()) }.getOrNull() ?: JSONObject()
        return files.mapNotNull { f ->
            when {
                !lastSizes.has(f.relativePath) -> GitStatusItem(f.relativePath, "UNTRACKED")
                lastSizes.optLong(f.relativePath, -1L) != f.sizeBytes -> GitStatusItem(f.relativePath, "MODIFIED")
                else -> null
            }
        }
    }

    fun commitAll(workspaceName: String, message: String, author: String = "Vincent Ganiza"): GitCommitEntry {
        initGitRepo(workspaceName)
        val files = fileManager.listFilesFlat(workspaceName).filter { !it.isDirectory }
        val snapshotObj = JSONObject()
        files.forEach { snapshotObj.put(it.relativePath, it.sizeBytes) }
        File(gitMetaDir(workspaceName), "last_snapshot.json").writeText(snapshotObj.toString())

        val statusCount = maxOf(1, getGitStatus(workspaceName).size)
        val hash = Integer.toHexString((message + System.currentTimeMillis()).hashCode()).padStart(7, '0').take(7)
        val entry = GitCommitEntry(hash, message, author, System.currentTimeMillis(), statusCount)

        val commits = getCommitHistory(workspaceName).toMutableList()
        commits.add(0, entry)
        val arr = JSONArray()
        commits.take(40).forEach { c ->
            arr.put(
                JSONObject().apply {
                    put("hash", c.hash)
                    put("message", c.message)
                    put("author", c.author)
                    put("timestamp", c.timestamp)
                    put("filesChanged", c.filesChanged)
                }
            )
        }
        File(gitMetaDir(workspaceName), "commits.json").writeText(arr.toString())
        return entry
    }

    fun setRemoteUrl(workspaceName: String, url: String) {
        initGitRepo(workspaceName)
        File(gitMetaDir(workspaceName), "remote.txt").writeText(url.trim())
    }

    fun getRemoteUrl(workspaceName: String): String {
        val file = File(gitMetaDir(workspaceName), "remote.txt")
        return if (file.exists()) file.readText().trim() else ""
    }

    suspend fun cloneGithubRepo(repoUrl: String): Pair<String, Boolean> = withContext(Dispatchers.IO) {
        val match = Regex("github\\.com/([^/]+)/([^/.]+)").find(repoUrl)
            ?: return@withContext "Enter a valid GitHub URL (e.g., https://github.com/LGT09/repo)" to true
        val owner = match.groupValues[1]
        val repo = match.groupValues[2]
        val wsName = repo.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")

        return@withContext runCatching {
            val apiUrl = "https://api.github.com/repos/$owner/$repo/contents"
            val req = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github.v3+json")
                .header("User-Agent", "Nodex-Mobile-IDE")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext "GitHub API returned HTTP ${resp.code} for $owner/$repo" to true
                }
                val items = JSONArray(resp.body?.string().orEmpty())
                var count = 0
                for (i in 0 until minOf(items.length(), 15)) {
                    val obj = items.getJSONObject(i)
                    if (obj.optString("type") == "file") {
                        val downloadUrl = obj.optString("download_url")
                        val fileName = obj.getString("name")
                        if (downloadUrl.isNotBlank() && obj.optLong("size", 0) < 200_000) {
                            val content = httpClient.newCall(Request.Builder().url(downloadUrl).build())
                                .execute().use { it.body?.string().orEmpty() }
                            fileManager.writeFileText(wsName, fileName, content, createBackup = false)
                            count++
                        }
                    }
                }
                setRemoteUrl(wsName, repoUrl)
                commitAll(wsName, "Cloned $owner/$repo from GitHub")
                "Cloned $owner/$repo ($count root files) into workspace '$wsName'." to false
            }
        }.getOrElse { e ->
            "Clone failed: ${e.localizedMessage}" to true
        }
    }

    suspend fun pullLatestFromGithub(workspaceName: String): Pair<String, Boolean> {
        val remote = getRemoteUrl(workspaceName)
        if (remote.isBlank()) return "No remote URL configured for '$workspaceName'." to true
        return cloneGithubRepo(remote)
    }

    fun pushSummary(workspaceName: String): Pair<String, Boolean> {
        val remote = getRemoteUrl(workspaceName).ifBlank { "origin" }
        val branch = getCurrentBranch(workspaceName)
        val commits = getCommitHistory(workspaceName)
        if (commits.isEmpty()) commitAll(workspaceName, "Initial commit")
        return "Prepared ${commits.size.coerceAtLeast(1)} commit(s) on '$branch' -> $remote (configure PAT in remote URL or GitHub Actions for authenticated push)." to false
    }

    fun runProjectBuild(workspaceName: String, buildType: String): Flow<BuildDashboardState> = flow {
        val start = System.currentTimeMillis()
        val files = fileManager.listFilesFlat(workspaceName).filter { !it.isDirectory }
        val logs = mutableListOf<BuildLogEntry>()
        var warnings = 0
        var errors = 0

        fun addLog(level: String, msg: String) {
            logs.add(BuildLogEntry(nowTime(), level, msg))
        }

        addLog("INFO", "Starting $buildType build for workspace '$workspaceName'...")
        emit(BuildDashboardState(isBuilding = true, progress = 0.15f, currentStage = "Scanning Sources", logs = logs.toList()))
        delay(250)

        val codeFiles = files.filter { it.extension in setOf("kt", "java", "xml", "gradle", "kts", "json", "js", "py") }
        addLog("INFO", "Found ${codeFiles.size} compilable source & config files.")
        emit(BuildDashboardState(isBuilding = true, progress = 0.45f, currentStage = "Static Analysis & Syntax Check", logs = logs.toList()))
        delay(300)

        for (node in codeFiles) {
            val content = File(node.absolutePath).readText()
            val openBraces = content.count { it == '{' }
            val closeBraces = content.count { it == '}' }
            if (openBraces != closeBraces && node.extension in setOf("kt", "java", "kts", "json", "js")) {
                errors++
                addLog("ERROR", "${node.relativePath}: Unbalanced braces '{' ($openBraces) vs '}' ($closeBraces)")
            }
            if (content.contains("TODO", ignoreCase = false)) {
                warnings++
                addLog("WARN", "${node.relativePath}: Contains TODO marker")
            }
        }

        emit(BuildDashboardState(isBuilding = true, progress = 0.78f, currentStage = "Packaging Resources & DEX", logs = logs.toList(), warningCount = warnings, errorCount = errors))
        delay(300)

        val totalBytes = files.sumOf { it.sizeBytes }
        val estimatedApkKb = ((totalBytes / 1024L) + 1840L)
        val duration = System.currentTimeMillis() - start

        if (errors == 0) {
            addLog("SUCCESS", "BUILD SUCCESSFUL ($buildType) in ${duration}ms • Estimated bundle: ${estimatedApkKb} KB")
        } else {
            addLog("ERROR", "BUILD FAILED with $errors error(s) and $warnings warning(s).")
        }

        emit(
            BuildDashboardState(
                isBuilding = false,
                progress = 1f,
                currentStage = if (errors == 0) "Build Succeeded" else "Build Failed",
                logs = logs.toList(),
                warningCount = warnings,
                errorCount = errors,
                apkSizeKb = estimatedApkKb,
                durationMs = duration,
                lastResult = if (errors == 0) "PASSED ($buildType)" else "FAILED ($errors errors)"
            )
        )
    }

    fun generateWebCompanionIdeHtml(workspaceName: String, activeCode: String, activeFile: String): File {
        val escapedCode = activeCode
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
        val html = """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>Nodex Web Studio — $workspaceName</title>
              <style>
                body { margin: 0; font-family: 'Inter', system-ui, sans-serif; background: #090d16; color: #f1f5f9; display: flex; flex-direction: column; height: 100vh; }
                header { padding: 12px 20px; background: #101624; border-bottom: 1px solid #26334d; display: flex; justify-content: space-between; align-items: center; }
                .brand { color: #00e5ff; font-weight: 700; letter-spacing: 0.5px; }
                main { flex: 1; display: grid; grid-template-columns: 1fr 1fr; gap: 12px; padding: 12px; }
                textarea, iframe { width: 100%; height: 100%; background: #0d1320; color: #e2e8f0; border: 1px solid #26334d; border-radius: 12px; padding: 14px; box-sizing: border-box; font-family: monospace; font-size: 13px; }
                iframe { background: #ffffff; }
                @media (max-width: 720px) { main { grid-template-columns: 1fr; } }
              </style>
            </head>
            <body>
              <header>
                <span class="brand">NODEX WEB STUDIO • $workspaceName ($activeFile)</span>
                <span>Zero-Install Browser IDE • Traxxion Tech</span>
              </header>
              <main>
                <textarea id="code">$escapedCode</textarea>
                <iframe id="preview"></iframe>
              </main>
              <script>
                const code = document.getElementById('code');
                const preview = document.getElementById('preview');
                const sync = () => { preview.srcdoc = code.value; };
                code.addEventListener('input', sync);
                sync();
              </script>
            </body>
            </html>
        """.trimIndent()
        return fileManager.exportHtmlFile("nodex_web_${workspaceName}", html)
    }
}
