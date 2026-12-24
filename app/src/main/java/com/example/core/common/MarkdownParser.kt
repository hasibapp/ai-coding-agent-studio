package com.example.core.common

sealed interface MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String) : MarkdownBlock
    data class BulletItem(val text: String) : MarkdownBlock
    data class NumberedItem(val number: String, val text: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
    data object Divider : MarkdownBlock
}

object MarkdownParser {
    private val headingRegex = Regex("^(#{1,4})\\s+(.+)$")
    private val bulletRegex = Regex("^\\s*[-*•]\\s+(.+)$")
    private val numberedRegex = Regex("^\\s*(\\d+\\.)\\s+(.+)$")
    private val fenceStartRegex = Regex("^```([a-zA-Z0-9_+#.-]*)\\s*$")

    fun parse(markdown: String): List<MarkdownBlock> {
        val lines = markdown.replace("\r\n", "\n").split("\n")
        val blocks = mutableListOf<MarkdownBlock>()
        val paragraphBuffer = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphBuffer.isNotEmpty()) {
                val joined = paragraphBuffer.joinToString("\n").trim()
                if (joined.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Paragraph(joined))
                }
                paragraphBuffer.clear()
            }
        }

        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val fenceMatch = fenceStartRegex.matchEntire(line.trim())
            if (fenceMatch != null) {
                flushParagraph()
                val lang = fenceMatch.groupValues[1].ifBlank { "text" }
                val codeLines = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    codeLines.add(lines[i])
                    i++
                }
                blocks.add(MarkdownBlock.CodeBlock(lang, codeLines.joinToString("\n")))
                i++
                continue
            }

            val trimmed = line.trim()
            if (trimmed.isEmpty()) {
                flushParagraph()
                i++
                continue
            }
            if (trimmed == "---" || trimmed == "***") {
                flushParagraph()
                blocks.add(MarkdownBlock.Divider)
                i++
                continue
            }
            val headingMatch = headingRegex.matchEntire(trimmed)
            if (headingMatch != null) {
                flushParagraph()
                blocks.add(MarkdownBlock.Heading(headingMatch.groupValues[1].length, headingMatch.groupValues[2]))
                i++
                continue
            }
            if (trimmed.startsWith("> ")) {
                flushParagraph()
                blocks.add(MarkdownBlock.Quote(trimmed.removePrefix("> ").trim()))
                i++
                continue
            }
            val bulletMatch = bulletRegex.matchEntire(line)
            if (bulletMatch != null) {
                flushParagraph()
                blocks.add(MarkdownBlock.BulletItem(bulletMatch.groupValues[1]))
                i++
                continue
            }
            val numberedMatch = numberedRegex.matchEntire(line)
            if (numberedMatch != null) {
                flushParagraph()
                blocks.add(MarkdownBlock.NumberedItem(numberedMatch.groupValues[1], numberedMatch.groupValues[2]))
                i++
                continue
            }
            paragraphBuffer.add(line)
            i++
        }
        flushParagraph()
        return blocks
    }
}
