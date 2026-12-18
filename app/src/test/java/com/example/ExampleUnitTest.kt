package com.example

import com.example.core.SecurityUtils
import com.example.ui.SyntaxHighlighter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun syntaxHighlighter_detectsSupportedLanguages() {
        assertEquals("Kotlin", SyntaxHighlighter.detectLanguage("MainActivity.kt"))
        assertEquals("Markdown", SyntaxHighlighter.detectLanguage("notes.md"))
        assertEquals("HTML", SyntaxHighlighter.detectLanguage("index.html"))
        assertEquals("Python", SyntaxHighlighter.detectLanguage("script.py"))
        assertEquals("Plain Text", SyntaxHighlighter.detectLanguage("README"))
    }

    @Test
    fun syntaxHighlighter_autoFormatsBlocks() {
        val raw = "fun main() {\nprintln(\"hi\")\n}"
        val formatted = SyntaxHighlighter.autoFormatCode(raw, "Kotlin", tabSize = 4)
        assertTrue(formatted.contains("    println(\"hi\")"))
    }

    @Test
    fun securityUtils_sha256IsDeterministic() {
        val h1 = SecurityUtils.sha256("1234")
        val h2 = SecurityUtils.sha256("1234")
        val h3 = SecurityUtils.sha256("5678")
        assertEquals(64, h1.length)
        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
    }
}
