package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Xml
import androidx.core.content.FileProvider
import com.example.model.BackupEntry
import com.example.model.DiffKind
import com.example.model.DiffLine
import com.example.model.WorkspaceFileNode
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

class WorkspaceFileManager(private val context: Context) {

    val workspacesRoot: File
        get() = File(context.filesDir, "workspaces").apply { mkdirs() }

    val exportsRoot: File
        get() = File(context.filesDir, "exports").apply { mkdirs() }

    val voiceNotesRoot: File
        get() = File(context.filesDir, "voice_notes").apply { mkdirs() }

    fun getWorkspaceDir(workspaceName: String): File {
        val safeName = workspaceName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").ifBlank { "NodexKotlinApp" }
        return File(workspacesRoot, safeName).apply { mkdirs() }
    }

    fun listWorkspaces(): List<String> {
        seedDefaultWorkspaceIfNeeded()
        return workspacesRoot.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.map { it.name }
            ?.sorted()
            ?: listOf("NodexKotlinApp")
    }

    fun seedDefaultWorkspaceIfNeeded() {
        val defaultDir = File(workspacesRoot, "NodexKotlinApp")
        if (defaultDir.exists() && (defaultDir.listFiles()?.isNotEmpty() == true)) return
        defaultDir.mkdirs()

        val files = mapOf(
            "app/src/main/java/com/traxxiontech/sample/MainActivity.kt" to """
                package com.traxxiontech.sample

                import android.os.Bundle
                import androidx.activity.ComponentActivity
                import androidx.activity.compose.setContent
                import androidx.compose.material3.MaterialTheme
                import androidx.compose.material3.Text

                class MainActivity : ComponentActivity() {
                    override fun onCreate(savedInstanceState: Bundle?) {
                        super.onCreate(savedInstanceState)
                        setContent {
                            MaterialTheme {
                                Text("Hello from Nodex Mobile IDE!")
                            }
                        }
                    }
                }
            """.trimIndent(),
            "app/build.gradle.kts" to """
                plugins {
                    id("com.android.application")
                    id("org.jetbrains.kotlin.android")
                }

                android {
                    namespace = "com.traxxiontech.sample"
                    compileSdk = 35
                    defaultConfig {
                        applicationId = "com.traxxiontech.sample"
                        minSdk = 26
                        targetSdk = 35
                        versionCode = 1
                        versionName = "1.0.0"
                    }
                }
            """.trimIndent(),
            "web/index.html" to """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>Nodex Live Preview</title>
                  <style>
                    body { font-family: system-ui, sans-serif; background: #090d16; color: #f1f5f9; padding: 24px; }
                    .card { background: #172033; border: 1px solid #26334d; border-radius: 16px; padding: 20px; }
                    h1 { color: #00e5ff; margin-top: 0; }
                    .pill { display: inline-block; padding: 4px 12px; border-radius: 999px; background: #003b46; color: #b4f8ff; font-size: 12px; }
                  </style>
                </head>
                <body>
                  <div class="card">
                    <span class="pill">Nodex Live HTML Engine</span>
                    <h1>Write • Build • Debug • Create</h1>
                    <p>Edit this HTML file in Nodex and see live updates instantly.</p>
                  </div>
                </body>
                </html>
            """.trimIndent(),
            "scripts/analyze.py" to """
                # Nodex Python Diagnostic Script
                def summarize_project(name: str, files: int) -> str:
                    return f"Workspace '{name}' contains {files} source files."

                if __name__ == "__main__":
                    print(summarize_project("NodexKotlinApp", 6))
            """.trimIndent(),
            "scripts/build_check.sh" to """
                #!/bin/sh
                echo "Running Nodex workspace preflight check..."
                ls -la
                echo "Preflight check complete."
            """.trimIndent(),
            "README.md" to """
                # NodexKotlinApp

                Starter multi-language workspace created by **Nodex** (*Traxxion Tech*).

                ## Features Demonstrated
                - Kotlin & Gradle Android project files
                - Live HTML preview in `web/index.html`
                - Python & Shell scripts in `scripts/`
                - Automatic `.ndx.bak` backup snapshots on save

                > Made in Zimbabwe
            """.trimIndent(),
            "config.json" to """
                {
                  "appName": "NodexKotlinApp",
                  "version": "1.0.0",
                  "author": "Vincent Ganiza",
                  "company": "Traxxion Tech",
                  "features": ["syntax-highlighting", "multi-split", "ai-studio"]
                }
            """.trimIndent()
        )

        files.forEach { (relPath, content) ->
            val target = File(defaultDir, relPath)
            target.parentFile?.mkdirs()
            target.writeText(content)
        }
    }

    fun listFilesFlat(workspaceName: String, subPath: String = ""): List<WorkspaceFileNode> {
        val wsRoot = getWorkspaceDir(workspaceName)
        val baseDir = if (subPath.isBlank()) wsRoot else File(wsRoot, subPath)
        if (!baseDir.exists() || !baseDir.isDirectory) return emptyList()

        val result = mutableListOf<WorkspaceFileNode>()
        fun walk(dir: File, depth: Int) {
            val children = dir.listFiles()
                ?.filter { !it.name.endsWith(".ndx.bak") && it.name != ".git" }
                ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
                ?: return
            for (child in children) {
                val rel = child.relativeTo(wsRoot).path.replace(File.separatorChar, '/')
                result.add(
                    WorkspaceFileNode(
                        name = child.name,
                        relativePath = rel,
                        absolutePath = child.absolutePath,
                        isDirectory = child.isDirectory,
                        sizeBytes = if (child.isDirectory) 0L else child.length(),
                        lastModified = child.lastModified(),
                        extension = child.extension.lowercase(),
                        depth = depth
                    )
                )
                if (child.isDirectory) {
                    walk(child, depth + 1)
                }
            }
        }
        walk(baseDir, 0)
        return result
    }

    fun listDirectoryChildren(workspaceName: String, subPath: String): List<WorkspaceFileNode> {
        val wsRoot = getWorkspaceDir(workspaceName)
        val targetDir = if (subPath.isBlank()) wsRoot else File(wsRoot, subPath)
        if (!targetDir.exists() || !targetDir.isDirectory) return emptyList()
        return targetDir.listFiles()
            ?.filter { !it.name.endsWith(".ndx.bak") }
            ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
            ?.map { child ->
                val rel = child.relativeTo(wsRoot).path.replace(File.separatorChar, '/')
                WorkspaceFileNode(
                    name = child.name,
                    relativePath = rel,
                    absolutePath = child.absolutePath,
                    isDirectory = child.isDirectory,
                    sizeBytes = if (child.isDirectory) 0L else child.length(),
                    lastModified = child.lastModified(),
                    extension = child.extension.lowercase(),
                    depth = 0
                )
            } ?: emptyList()
    }

    fun readFileText(workspaceName: String, relativePath: String): String {
        val file = resolveSafeFile(workspaceName, relativePath)
        return if (file.exists() && file.isFile) {
            if (file.extension.equals("docx", ignoreCase = true)) {
                extractDocxText(file)
            } else {
                file.readText()
            }
        } else ""
    }

    fun writeFileText(
        workspaceName: String,
        relativePath: String,
        content: String,
        createBackup: Boolean = true
    ): File {
        val file = resolveSafeFile(workspaceName, relativePath)
        file.parentFile?.mkdirs()
        if (createBackup && file.exists() && file.isFile) {
            val backupFile = File(file.parentFile, "${file.name}.ndx.bak")
            backupFile.writeText(file.readText())
        }
        file.writeText(content)
        return file
    }

    fun createFile(workspaceName: String, relativePath: String, initialContent: String = ""): Boolean {
        val file = resolveSafeFile(workspaceName, relativePath)
        if (file.exists()) return false
        file.parentFile?.mkdirs()
        file.writeText(initialContent)
        return true
    }

    fun createFolder(workspaceName: String, relativePath: String): Boolean {
        val folder = resolveSafeFile(workspaceName, relativePath)
        return folder.mkdirs()
    }

    fun renameNode(workspaceName: String, relativePath: String, newName: String): Boolean {
        val cleanName = newName.replace("/", "_").trim()
        if (cleanName.isBlank()) return false
        val src = resolveSafeFile(workspaceName, relativePath)
        val dst = File(src.parentFile, cleanName)
        if (!src.exists() || dst.exists()) return false
        return src.renameTo(dst)
    }

    fun deleteNode(workspaceName: String, relativePath: String): Boolean {
        val target = resolveSafeFile(workspaceName, relativePath)
        if (!target.exists()) return false
        return target.deleteRecursively()
    }

    fun duplicateNode(workspaceName: String, relativePath: String): Boolean {
        val src = resolveSafeFile(workspaceName, relativePath)
        if (!src.exists()) return false
        val base = src.nameWithoutExtension
        val ext = if (src.extension.isNotEmpty()) ".${src.extension}" else ""
        var copyTarget = File(src.parentFile, "${base}_copy$ext")
        var idx = 2
        while (copyTarget.exists()) {
            copyTarget = File(src.parentFile, "${base}_copy$idx$ext")
            idx++
        }
        return if (src.isDirectory) src.copyRecursively(copyTarget, overwrite = false)
        else {
            src.copyTo(copyTarget, overwrite = false)
            true
        }
    }

    fun copyOrMoveNode(workspaceName: String, sourceRelPath: String, destFolderRelPath: String, move: Boolean): Boolean {
        val src = resolveSafeFile(workspaceName, sourceRelPath)
        val dstDir = if (destFolderRelPath.isBlank()) getWorkspaceDir(workspaceName)
        else resolveSafeFile(workspaceName, destFolderRelPath)
        if (!src.exists() || !dstDir.isDirectory) return false
        val dst = File(dstDir, src.name)
        if (src.absolutePath == dst.absolutePath) return false
        val copied = src.copyRecursively(dst, overwrite = true)
        if (copied && move) {
            src.deleteRecursively()
        }
        return copied
    }

    fun listBackups(workspaceName: String): List<BackupEntry> {
        val wsRoot = getWorkspaceDir(workspaceName)
        return wsRoot.walkTopDown()
            .filter { it.isFile && it.name.endsWith(".ndx.bak") }
            .map { bak ->
                val relBak = bak.relativeTo(wsRoot).path.replace(File.separatorChar, '/')
                val origRel = relBak.removeSuffix(".ndx.bak")
                BackupEntry(
                    originalPath = origRel,
                    backupPath = relBak,
                    fileName = bak.name.removeSuffix(".ndx.bak"),
                    timestamp = bak.lastModified(),
                    sizeBytes = bak.length()
                )
            }
            .sortedByDescending { it.timestamp }
            .toList()
    }

    fun restoreBackup(workspaceName: String, backup: BackupEntry): Boolean {
        val bakFile = resolveSafeFile(workspaceName, backup.backupPath)
        val origFile = resolveSafeFile(workspaceName, backup.originalPath)
        if (!bakFile.exists()) return false
        origFile.parentFile?.mkdirs()
        origFile.writeText(bakFile.readText())
        return true
    }

    fun computeDiff(backupText: String, currentText: String): List<DiffLine> {
        val oldLines = backupText.lines()
        val newLines = currentText.lines()
        val diff = mutableListOf<DiffLine>()
        val maxLen = maxOf(oldLines.size, newLines.size)
        for (i in 0 until maxLen) {
            val oldLine = oldLines.getOrNull(i)
            val newLine = newLines.getOrNull(i)
            when {
                oldLine == newLine && oldLine != null -> {
                    diff.add(DiffLine(i + 1, DiffKind.UNCHANGED, oldLine))
                }
                else -> {
                    if (oldLine != null) diff.add(DiffLine(i + 1, DiffKind.REMOVED, oldLine))
                    if (newLine != null) diff.add(DiffLine(i + 1, DiffKind.ADDED, newLine))
                }
            }
        }
        return diff
    }

    fun searchInWorkspace(workspaceName: String, query: String): List<Pair<String, String>> {
        if (query.isBlank()) return emptyList()
        val wsRoot = getWorkspaceDir(workspaceName)
        val matches = mutableListOf<Pair<String, String>>()
        wsRoot.walkTopDown()
            .filter { it.isFile && !it.name.endsWith(".ndx.bak") && it.length() < 512_000 }
            .forEach { file ->
                val rel = file.relativeTo(wsRoot).path.replace(File.separatorChar, '/')
                if (file.name.contains(query, ignoreCase = true)) {
                    matches.add(rel to "Filename match")
                }
                runCatching {
                    file.useLines { lines ->
                        lines.forEachIndexed { idx, line ->
                            if (line.contains(query, ignoreCase = true) && matches.size < 80) {
                                matches.add(rel to "Line ${idx + 1}: ${line.trim().take(90)}")
                            }
                        }
                    }
                }
            }
        return matches
    }

    fun importExternalFile(workspaceName: String, uri: Uri, displayName: String): String? {
        return runCatching {
            val wsRoot = getWorkspaceDir(workspaceName)
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_").ifBlank { "imported_${System.currentTimeMillis()}.txt" }
            if (safeName.endsWith(".zip", ignoreCase = true)) {
                val extractFolder = File(wsRoot, safeName.removeSuffix(".zip")).apply { mkdirs() }
                context.contentResolver.openInputStream(uri)?.use { input ->
                    ZipInputStream(input).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            val outFile = File(extractFolder, entry.name)
                            if (outFile.canonicalPath.startsWith(extractFolder.canonicalPath)) {
                                if (entry.isDirectory) {
                                    outFile.mkdirs()
                                } else {
                                    outFile.parentFile?.mkdirs()
                                    FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }
                extractFolder.name
            } else {
                val target = File(wsRoot, safeName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(target).use { output -> input.copyTo(output) }
                }
                safeName
            }
        }.getOrNull()
    }

    fun inspectArchiveEntries(file: File): List<String> {
        val entries = mutableListOf<String>()
        runCatching {
            file.inputStream().use { fis ->
                ZipInputStream(fis).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null && entries.size < 150) {
                        val sizeLabel = if (entry.isDirectory) "DIR" else "${entry.size.coerceAtLeast(0)} B"
                        entries.add("${entry.name} ($sizeLabel)")
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
        }
        return entries
    }

    private fun extractDocxText(file: File): String {
        val sb = StringBuilder()
        runCatching {
            file.inputStream().use { fis ->
                ZipInputStream(fis).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (entry.name == "word/document.xml") {
                            val parser = Xml.newPullParser()
                            parser.setInput(zis, "UTF-8")
                            var eventType = parser.eventType
                            while (eventType != XmlPullParser.END_DOCUMENT) {
                                if (eventType == XmlPullParser.TEXT) {
                                    sb.append(parser.text)
                                } else if (eventType == XmlPullParser.END_TAG && parser.name == "p") {
                                    sb.append("\n")
                                }
                                eventType = parser.next()
                            }
                            break
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
        }
        return sb.toString().ifBlank { "Unable to extract text from DOCX archive." }
    }

    fun exportTextAsPdf(title: String, body: String): File {
        val outFile = File(exportsRoot, "${title.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")}.pdf")
        val pdfDocument = PdfDocument()
        val paint = Paint().apply { textSize = 11f }
        val titlePaint = Paint().apply { textSize = 16f; isFakeBoldText = true }
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        var pageNum = 1
        var page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var y = margin + 20f
        page.canvas.drawText(title.take(60), margin, y, titlePaint)
        y += 28f

        body.lines().forEach { line ->
            val wrapped = line.chunked(82).ifEmpty { listOf("") }
            for (chunk in wrapped) {
                if (y > pageHeight - margin) {
                    pdfDocument.finishPage(page)
                    pageNum++
                    page = pdfDocument.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    y = margin + 12f
                }
                page.canvas.drawText(chunk, margin, y, paint)
                y += 16f
            }
        }
        pdfDocument.finishPage(page)
        FileOutputStream(outFile).use { pdfDocument.writeTo(it) }
        pdfDocument.close()
        return outFile
    }

    fun exportHtmlFile(title: String, htmlContent: String): File {
        val outFile = File(exportsRoot, "${title.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")}.html")
        outFile.writeText(htmlContent)
        return outFile
    }

    fun shareFile(file: File, mimeType: String = "*/*") {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun sharePlainText(title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Share $title").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun resolveSafeFile(workspaceName: String, relativePath: String): File {
        val root = getWorkspaceDir(workspaceName)
        val clean = relativePath.trimStart('/')
        val target = File(root, clean)
        require(target.canonicalPath.startsWith(root.canonicalPath)) {
            "Invalid relative path outside workspace."
        }
        return target
    }
}
