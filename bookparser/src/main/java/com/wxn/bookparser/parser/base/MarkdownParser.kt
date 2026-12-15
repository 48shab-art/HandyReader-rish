package com.wxn.bookparser.parser.base

import javax.inject.Inject
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import com.wxn.base.bean.ReaderText
import com.wxn.base.bean.TextTag
import com.wxn.bookparser.exts.clearAllMarkdown
import com.wxn.bookparser.exts.clearMarkdown

import org.commonmark.node.Emphasis
import org.commonmark.node.Heading
import org.commonmark.node.Link
import org.commonmark.node.Node
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text
import org.commonmark.parser.Parser

class MarkdownParser @Inject constructor(
    private val commonmarkParser: Parser
) {
    /**
     * Parses markdown text to [androidx.compose.ui.text.AnnotatedString].
     *
     * @return Parsed annotated string.
     */
    fun parse(markdown: String): AnnotatedString {
        return try {
            val annotatedString = buildAnnotatedString {
                parseNode(commonmarkParser.parse(markdown))
            }.ifBlank { buildAnnotatedString { append(markdown) } }
                .trim() as AnnotatedString

            annotatedString
        } catch (e: Exception) {
            e.printStackTrace()
            buildAnnotatedString { append(markdown) }
        }
    }

    /**
     * Parses [Node].
     * Appends text and applies styles to the target [AnnotatedString.Builder].
     */
    private fun AnnotatedString.Builder.parseNode(node: Node) {
        when (node) {
            is Heading, is StrongEmphasis -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium)) {
                    parseChildren(node)
                }
            }

            is Emphasis -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    parseChildren(node)
                }
            }

            is Link -> {
                withLink(
                    LinkAnnotation.Url(
                        node.destination,
                        styles = TextLinkStyles(style = SpanStyle(textDecoration = TextDecoration.Underline))
                    )
                ) {
                    parseChildren(node)
                    append(" (${node.destination})")
                }
            }

            is Text -> {
                append(node.literal.clearMarkdown())
                parseChildren(node)
            }

            else -> {
                parseChildren(node)
            }
        }
    }

    private fun AnnotatedString.Builder.parseChildren(node: Node) {
        var child = node.firstChild
        while (child != null) {
            parseNode(child)
            child = child.next
        }
    }

    /**
     * Parses a trimmed ATX markdown heading line (`# `, `## `, `### `) into `(level, cleanText)`.
     * Returns null when the line is not an h1-h3 heading.
     */
    fun parseAtxHeading(trimmedLine: String): Pair<Int, String>? {
        val match = ATX_HEADING_REGEX.matchEntire(trimmedLine) ?: return null
        val level = match.groupValues[1].length.coerceIn(1, 3)
        val rawTitle = match.groupValues[2].trim()
        if (rawTitle.isEmpty()) return null
        val cleanTitle = parse(rawTitle).toString().trim().ifBlank { rawTitle.clearAllMarkdown().trim() }
        if (cleanTitle.isEmpty()) return null
        return level to cleanTitle
    }

    fun isSeparatorLine(trimmedLine: String): Boolean {
        if (trimmedLine.length < 3) return false
        val first = trimmedLine[0]
        if (first !in setOf('*', '-', '\u2014', '=', '_')) return false
        return trimmedLine.all { it == first || it == ' ' }
    }

    /**
     * Parses full Markdown text into [ReaderText] paragraphs with `h1`-`h3` heading tags,
     * horizontal separators, and cleaned narrative paragraphs.
     */
    fun parseMarkdownContent(content: String): List<ReaderText> {
        val result = mutableListOf<ReaderText>()
        for (rawLine in content.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            when {
                isSeparatorLine(trimmed) -> result.add(ReaderText.Separator)
                else -> {
                    val heading = parseAtxHeading(trimmed)
                    if (heading != null) {
                        val (level, cleanTitle) = heading
                        result.add(
                            ReaderText.Text(
                                line = cleanTitle,
                                annotations = listOf(
                                    TextTag(
                                        uuid = "md_h${level}_${result.size}",
                                        name = "h$level",
                                        start = 0,
                                        end = cleanTitle.length
                                    )
                                )
                            )
                        )
                    } else {
                        val parsed = parse(rawLine).toString()
                        if (parsed.isNotBlank()) {
                            result.add(ReaderText.Text(line = parsed))
                        }
                    }
                }
            }
        }
        return result
    }

    companion object {
        private val ATX_HEADING_REGEX = Regex("""^(#{1,3})\s+(.+?)(?:\s+#+)?$""")
    }
}