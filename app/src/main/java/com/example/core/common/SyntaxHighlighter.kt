package com.example.core.common

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.SyntaxColors

object SyntaxHighlighter {
    private val commonKeywords = setOf(
        "fun", "val", "var", "class", "interface", "object", "data", "sealed", "enum", "override",
        "private", "public", "protected", "internal", "suspend", "inline", "return", "if", "else",
        "when", "for", "while", "do", "try", "catch", "finally", "throw", "import", "package",
        "null", "true", "false", "this", "super", "is", "in", "as", "by", "companion", "abstract",
        "open", "init", "constructor", "typealias", "lateinit", "const", "out", "reified", "where",
        // Java / JS / TS / Python / Gradle
        "def", "function", "let", "async", "await", "export", "from", "new", "static", "final",
        "void", "extends", "implements", "switch", "case", "break", "continue", "default", "elif",
        "except", "pass", "lambda", "with", "yield", "and", "or", "not", "None", "True", "False",
        "plugins", "dependencies", "android", "implementation", "testImplementation",
    )

    private val tokenRegex = Regex(
        """(//[^\n]*|/\*[\s\S]*?\*/|#[^\n]*|<!--[\s\S]*?-->)|(""" +
            """"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|`(?:\\.|[^`\\])*`)|""" +
            """(@[A-Za-z_][A-Za-z0-9_]*)|""" +
            """(\b\d+(?:\.\d+)?[fFLl]?\b)|""" +
            """(\b[A-Z][A-Za-z0-9_]*\b)|""" +
            """(\b[a-z_][A-Za-z0-9_]*\b(?=\s*\())|""" +
            """(\b[a-z_][A-Za-z0-9_]*\b)"""
    )

    private val jsonRegex = Regex(
        """("(?:\\.|[^"\\])*")(?=\s*:)|("(?:\\.|[^"\\])*")|(\b-?\d+(?:\.\d+)?\b)|(\btrue\b|\bfalse\b|\bnull\b)"""
    )

    fun highlight(code: String, language: String, colors: SyntaxColors): AnnotatedString {
        val builder = AnnotatedString.Builder(code)
        val lang = language.lowercase()

        if (lang == "json") {
            jsonRegex.findAll(code).forEach { match ->
                val range = match.range
                val style = when {
                    match.groups[1] != null -> SpanStyle(color = colors.type, fontWeight = FontWeight.Medium)
                    match.groups[2] != null -> SpanStyle(color = colors.string)
                    match.groups[3] != null -> SpanStyle(color = colors.number)
                    match.groups[4] != null -> SpanStyle(color = colors.keyword, fontWeight = FontWeight.SemiBold)
                    else -> null
                }
                if (style != null) {
                    builder.addStyle(style, range.first, range.last + 1)
                }
            }
            return builder.toAnnotatedString()
        }

        val isHashCommentLang = lang in setOf("py", "python", "sh", "bash", "yaml", "yml", "toml", "properties")
        tokenRegex.findAll(code).forEach { match ->
            val start = match.range.first
            val end = match.range.last + 1
            val text = match.value
            val style = when {
                match.groups[1] != null -> {
                    if (text.startsWith("#") && !isHashCommentLang && lang in setOf("kt", "kotlin", "java", "js", "ts", "css", "html", "xml", "c", "cpp")) {
                        null
                    } else {
                        SpanStyle(color = colors.comment, fontStyle = FontStyle.Italic)
                    }
                }
                match.groups[2] != null -> SpanStyle(color = colors.string)
                match.groups[3] != null -> SpanStyle(color = colors.annotation)
                match.groups[4] != null -> SpanStyle(color = colors.number)
                match.groups[5] != null -> SpanStyle(color = colors.type)
                match.groups[6] != null -> {
                    if (text in commonKeywords) SpanStyle(color = colors.keyword, fontWeight = FontWeight.SemiBold)
                    else SpanStyle(color = colors.function)
                }
                match.groups[7] != null -> {
                    if (text in commonKeywords) SpanStyle(color = colors.keyword, fontWeight = FontWeight.SemiBold)
                    else null
                }
                else -> null
            }
            if (style != null) {
                builder.addStyle(style, start, end)
            }
        }
        return builder.toAnnotatedString()
    }

    fun formatCode(code: String, language: String): String {
        val lang = language.lowercase()
        if (lang == "json") {
            return try {
                val trimmed = code.trim()
                if (trimmed.startsWith("{")) {
                    org.json.JSONObject(trimmed).toString(2)
                } else if (trimmed.startsWith("[")) {
                    org.json.JSONArray(trimmed).toString(2)
                } else {
                    code
                }
            } catch (_: Exception) {
                code
            }
        }
        val lines = code.replace("\r\n", "\n").split("\n")
        val formatted = StringBuilder()
        var indent = 0
        val indentUnit = "    "
        lines.forEachIndexed { idx, raw ->
            val trimmed = raw.trim()
            if (trimmed.startsWith("}") || trimmed.startsWith("]") || trimmed.startsWith(")")) {
                indent = (indent - 1).coerceAtLeast(0)
            }
            if (trimmed.isNotEmpty()) {
                formatted.append(indentUnit.repeat(indent)).append(trimmed)
            }
            if (idx < lines.lastIndex) formatted.append('\n')
            val openCount = trimmed.count { it == '{' }
            val closeCount = trimmed.count { it == '}' }
            val delta = openCount - closeCount
            if (trimmed.startsWith("}")) {
                indent = (indent + delta + 1).coerceAtLeast(0)
            } else {
                indent = (indent + delta).coerceAtLeast(0)
            }
        }
        return formatted.toString()
    }

    fun detectLanguage(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
        "kt", "kts" -> "kotlin"
        "java" -> "java"
        "xml", "html", "htm", "svg" -> "xml"
        "js", "mjs", "jsx" -> "javascript"
        "ts", "tsx" -> "typescript"
        "json" -> "json"
        "py" -> "python"
        "md" -> "markdown"
        "css", "scss" -> "css"
        "yaml", "yml" -> "yaml"
        "sh", "bash" -> "bash"
        "gradle" -> "groovy"
        else -> "text"
    }
}
