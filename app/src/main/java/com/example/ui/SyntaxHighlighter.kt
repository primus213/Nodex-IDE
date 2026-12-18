package com.example.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.SyntaxPalette

object SyntaxHighlighter {

    private val extensionLanguageMap = mapOf(
        "kt" to "Kotlin",
        "kts" to "Gradle KTS",
        "java" to "Java",
        "py" to "Python",
        "js" to "JavaScript",
        "jsx" to "JavaScript",
        "ts" to "TypeScript",
        "tsx" to "TypeScript",
        "html" to "HTML",
        "htm" to "HTML",
        "css" to "CSS",
        "php" to "PHP",
        "c" to "C",
        "h" to "C",
        "cpp" to "C++",
        "hpp" to "C++",
        "cs" to "C#",
        "dart" to "Dart",
        "go" to "Go",
        "rs" to "Rust",
        "swift" to "Swift",
        "sql" to "SQL",
        "json" to "JSON",
        "xml" to "XML",
        "yaml" to "YAML",
        "yml" to "YAML",
        "sh" to "Shell",
        "bash" to "Shell",
        "gradle" to "Gradle",
        "md" to "Markdown",
        "txt" to "Plain Text"
    )

    fun detectLanguage(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return extensionLanguageMap[ext] ?: "Plain Text"
    }

    private val commonKeywords = setOf(
        "package", "import", "class", "interface", "object", "enum", "struct", "trait", "impl",
        "fun", "fn", "def", "function", "val", "var", "let", "const", "final", "static", "public",
        "private", "protected", "internal", "override", "abstract", "sealed", "data", "suspend",
        "return", "if", "else", "when", "switch", "case", "default", "for", "while", "do",
        "try", "catch", "finally", "throw", "throws", "async", "await", "yield", "true", "false",
        "null", "None", "nil", "this", "super", "self", "new", "in", "is", "as", "from", "export",
        "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "DELETE", "CREATE", "TABLE"
    )

    fun highlight(
        code: String,
        language: String,
        palette: SyntaxPalette,
        searchQuery: String = "",
        highlightBg: Color = Color(0x33424952)
    ): AnnotatedString {
        return buildAnnotatedString {
            append(code)

            // Comments (//..., #..., <!--...-->, /*...*/)
            val commentRegex = if (language in setOf("Python", "Shell", "YAML")) {
                Regex("#[^\\n]*")
            } else if (language in setOf("HTML", "XML")) {
                Regex("<!--[\\s\\S]*?-->")
            } else {
                Regex("//[^\\n]*|/\\*[\\s\\S]*?\\*/")
            }

            // Strings
            val stringRegex = Regex("\"\"\"[\\s\\S]*?\"\"\"|\"(?:\\\\.|[^\"\\\\\\n])*\"|'(?:\\\\.|[^'\\\\\\n])*'")

            // Annotations / Tags
            val annotationRegex = if (language in setOf("HTML", "XML")) {
                Regex("</?[a-zA-Z0-9_:-]+|/?>")
            } else {
                Regex("@[a-zA-Z_][a-zA-Z0-9_]*")
            }

            // Numbers
            val numberRegex = Regex("\\b\\d+(?:\\.\\d+)?[fFlL]?\\b")

            // Identifiers / Keywords / Types
            val wordRegex = Regex("\\b[a-zA-Z_][a-zA-Z0-9_]*\\b")

            wordRegex.findAll(code).forEach { match ->
                val word = match.value
                when {
                    word in commonKeywords -> addStyle(
                        SpanStyle(color = palette.keyword, fontWeight = FontWeight.SemiBold),
                        match.range.first,
                        match.range.last + 1
                    )
                    word.first().isUpperCase() -> addStyle(
                        SpanStyle(color = palette.typeName),
                        match.range.first,
                        match.range.last + 1
                    )
                }
            }

            numberRegex.findAll(code).forEach { match ->
                addStyle(SpanStyle(color = palette.numberLiteral), match.range.first, match.range.last + 1)
            }

            annotationRegex.findAll(code).forEach { match ->
                addStyle(SpanStyle(color = palette.annotation), match.range.first, match.range.last + 1)
            }

            stringRegex.findAll(code).forEach { match ->
                addStyle(SpanStyle(color = palette.stringLiteral), match.range.first, match.range.last + 1)
            }

            commentRegex.findAll(code).forEach { match ->
                addStyle(SpanStyle(color = palette.comment), match.range.first, match.range.last + 1)
            }

            if (searchQuery.isNotEmpty()) {
                var idx = code.indexOf(searchQuery, ignoreCase = true)
                while (idx >= 0) {
                    addStyle(
                        SpanStyle(background = highlightBg, fontWeight = FontWeight.Bold),
                        idx,
                        idx + searchQuery.length
                    )
                    idx = code.indexOf(searchQuery, startIndex = idx + searchQuery.length, ignoreCase = true)
                }
            }
        }
    }

    fun autocompleteSuggestions(language: String): List<String> = when (language) {
        "Kotlin", "Gradle KTS" -> listOf("fun ", "val ", "data class ", "Composable", "remember {", "LaunchedEffect(Unit) {", "println(", "StateFlow")
        "Python" -> listOf("def ", "class ", "import ", "if __name__ == \"__main__\":", "print(", "return ", "async def ")
        "JavaScript", "TypeScript" -> listOf("const ", "function ", "async ", "export default ", "console.log(", "return ", "interface ")
        "HTML" -> listOf("<div></div>", "<section></section>", "<h1></h1>", "<button></button>", "<script></script>", "<style></style>")
        "XML" -> listOf("<LinearLayout", "<TextView", "android:layout_width=\"match_parent\"", "android:layout_height=\"wrap_content\"")
        "Markdown" -> listOf("# ", "## ", "- [ ] ", "```kotlin\n\n```", "**bold**", "> ")
        else -> listOf("if (", "for (", "return ", "// TODO: ")
    }

    fun checkBracketsBalanced(code: String): String? {
        val stack = ArrayDeque<Char>()
        for (ch in code) {
            when (ch) {
                '{', '(', '[' -> stack.addLast(ch)
                '}' -> if (stack.removeLastOrNull() != '{') return "Unmatched '}'"
                ')' -> if (stack.removeLastOrNull() != '(') return "Unmatched ')'"
                ']' -> if (stack.removeLastOrNull() != '[') return "Unmatched ']'"
            }
        }
        return if (stack.isNotEmpty()) "Unclosed '${stack.last()}'" else null
    }

    fun autoFormatCode(code: String, language: String, tabSize: Int): String {
        val indentUnit = " ".repeat(tabSize.coerceIn(2, 8))
        var level = 0
        val out = StringBuilder()
        for (rawLine in code.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.startsWith("}") || trimmed.startsWith("]") || trimmed.startsWith(")")) {
                level = maxOf(0, level - 1)
            }
            if (trimmed.isNotEmpty()) {
                out.append(indentUnit.repeat(level)).append(trimmed)
            }
            out.append("\n")
            if (trimmed.endsWith("{") || trimmed.endsWith("[") || (language == "Python" && trimmed.endsWith(":"))) {
                level++
            }
        }
        return out.toString().trimEnd('\n')
    }
}
