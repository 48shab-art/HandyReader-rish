package com.wxn.reader.util

import org.commonmark.Extension
import org.commonmark.ext.gfm.tables.TablesExtension
import org.commonmark.node.AbstractVisitor
import org.commonmark.node.Code
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.Node
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.Text
import org.commonmark.parser.IncludeSourceSpans
import org.commonmark.parser.Parser
import org.commonmark.renderer.html.HtmlRenderer
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node as JsoupNode
import org.jsoup.nodes.TextNode

/**
 * Bidirectional Markdown <-> Studio HTML converter backed by CommonMark (with GFM tables)
 * and Jsoup.
 *
 * Table serialization policy:
 * - Standard tables (uniform columns, no spans, no accounting classes or double borders)
 *   convert to clean GitHub Flavored Markdown (GFM) pipe tables.
 * - Complex accounting tables (`colspan`/`rowspan` > 1, `.total-row`, `.center-divider`,
 *   `.double-underline`, `.subheading-row`, `.narration-row`, multi-row headers, or inline
 *   `double` border styles) are preserved as compact, single-line-per-row sanitized inline
 *   HTML blocks (no internal blank lines) so CommonMark round-trips them losslessly.
 */
object MarkdownStudioConverter {

    data class MarkdownHeading(
        val level: Int,
        val title: String,
        val lineIndex: Int,
        val charOffset: Int,
    )

    private val extensions: List<Extension> = listOf(TablesExtension.create())

    private val parser: Parser = Parser.builder()
        .extensions(extensions)
        .includeSourceSpans(IncludeSourceSpans.BLOCKS)
        .build()

    private val htmlRenderer: HtmlRenderer = HtmlRenderer.builder()
        .extensions(extensions)
        .build()

    private val RICH_TABLE_CLASSES = setOf(
        "total-row",
        "center-divider",
        "double-underline",
        "subheading-row",
        "narration-row",
        "balance-sheet",
        "journal-table",
        "ledger-table",
        "trading-pl-table",
    )

    private val TABLE_BLOCK_REGEX = Regex(
        pattern = "<table\\b[\\s\\S]*?</table>",
        options = setOf(RegexOption.IGNORE_CASE),
    )

    private val BLANK_LINE_REGEX = Regex("\\r?\\n\\s*\\r?\\n+")
    private val HTML_HEADING_REGEX = Regex(
        pattern = "<h([1-6])\\b[^>]*>([\\s\\S]*?)</h\\1>",
        options = setOf(RegexOption.IGNORE_CASE),
    )
    private val MD_BLOCK_MARKER_REGEX = Regex(
        pattern = "^\\s*(#{1,6}\\s|\\|.+\\|\\s*\\n\\s*\\|[\\s:|-]+\\||[-*+]\\s|\\d+\\.\\s|>\\s|---+$)",
        options = setOf(RegexOption.MULTILINE),
    )

    /**
     * Converts Markdown (or mixed Markdown + inline HTML accounting tables) into safe
     * Studio HTML suitable for `window.StudioEditor.loadHtml(...)`.
     */
    fun markdownToHtml(markdown: String): String {
        if (markdown.isBlank()) return ""
        val normalized = markdown.replace("\r\n", "\n").replace("\r", "\n")

        if (isStandaloneHtmlFragment(normalized)) {
            return HtmlTableCleaner.sanitizeStudioHtml(normalized)
        }

        // Collapse blank lines inside <table>...</table> so CommonMark HTML block type 6
        // keeps each accounting table intact as a single raw HTML block.
        val prepared = TABLE_BLOCK_REGEX.replace(normalized) { match ->
            collapseTableBlankLines(match.value)
        }
        val document = parser.parse(prepared)
        val rendered = htmlRenderer.render(document)
        return HtmlTableCleaner.sanitizeStudioHtml(rendered)
    }

    /**
     * Walks the Studio HTML DOM via Jsoup and converts it into clean Markdown.
     * Standard tables become GFM pipe tables; complex accounting tables stay as
     * compact sanitized inline HTML blocks so styling and spans are never lost.
     */
    fun htmlToMarkdown(html: String): String {
        if (html.isBlank()) return ""
        val doc = Jsoup.parseBodyFragment(html)
        val body = doc.body()
        // Strip transient editor UI classes if present.
        body.select(".studio-active-cell").forEach { it.removeClass("studio-active-cell") }
        body.select(".studio-active-table").forEach { it.removeClass("studio-active-table") }

        val blocks = mutableListOf<String>()
        collectBlocks(body.childNodes(), blocks)
        return blocks
            .map { it.trimEnd() }
            .filter { it.isNotBlank() }
            .joinToString("\n\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    /**
     * Extracts headings (`#..######` via CommonMark AST, plus fallback scan for HTML
     * `<h1>..<h6>` tags) with 0-based `lineIndex` and `charOffset`.
     */
    fun extractHeadings(content: String): List<MarkdownHeading> {
        if (content.isBlank()) return emptyList()
        val normalized = content.replace("\r\n", "\n").replace("\r", "\n")
        val results = mutableListOf<MarkdownHeading>()
        val seenKeys = mutableSetOf<String>()

        val document = parser.parse(normalized)
        document.accept(object : AbstractVisitor() {
            override fun visit(heading: Heading) {
                val title = extractNodePlainText(heading).trim()
                if (title.isNotEmpty()) {
                    val span = heading.sourceSpans.firstOrNull()
                    val lineIdx = span?.lineIndex ?: 0
                    val offset = span?.inputIndex ?: 0
                    val key = "${heading.level}:$offset:$title"
                    if (seenKeys.add(key)) {
                        results.add(
                            MarkdownHeading(
                                level = heading.level,
                                title = title,
                                lineIndex = lineIdx,
                                charOffset = offset,
                            ),
                        )
                    }
                }
            }
        })

        // Fallback scan for HTML <h1>..<h6> tags (e.g., fragments or embedded HTML blocks).
        if (normalized.contains("<h", ignoreCase = true)) {
            HTML_HEADING_REGEX.findAll(normalized).forEach { match ->
                val level = match.groupValues[1].toIntOrNull() ?: return@forEach
                val rawInner = match.groupValues[2]
                val title = Jsoup.parseBodyFragment(rawInner).text().trim()
                if (title.isEmpty()) return@forEach
                val offset = match.range.first
                val lineIdx = normalized.substring(0, offset).count { it == '\n' }
                val duplicate = results.any {
                    it.level == level && it.title == title && kotlin.math.abs(it.charOffset - offset) <= 2
                }
                if (!duplicate) {
                    results.add(
                        MarkdownHeading(
                            level = level,
                            title = title,
                            lineIndex = lineIdx,
                            charOffset = offset,
                        ),
                    )
                }
            }
        }

        return results.sortedBy { it.charOffset }
    }

    /**
     * Returns true when `html` contains a table whose layout/styling would be lost if
     * downgraded to GFM pipe syntax (e.g. `colspan`/`rowspan` > 1, accounting classes,
     * double underline/divider styles, or multi-row headers/footers).
     */
    fun isRichHtmlTable(html: String): Boolean {
        if (html.isBlank() || !html.contains("<table", ignoreCase = true)) return false
        val doc = Jsoup.parseBodyFragment(html)
        val tables = doc.select("table")
        if (tables.isEmpty()) return false
        return tables.any { isRichTableElement(it) }
    }

    /**
     * Appends `newChapter` cleanly to `existing` Markdown, inserting a `---` scene/chapter
     * break when needed so an appended `# Chapter` remains a top-level heading.
     */
    fun appendChapterMarkdown(existing: String, newChapter: String): String {
        val left = existing.replace("\r\n", "\n").replace("\r", "\n").trimEnd()
        val right = newChapter.replace("\r\n", "\n").replace("\r", "\n").trimStart()
        if (left.isBlank()) return right
        if (right.isBlank()) return left

        val leftEndsWithHr = left.lines().lastOrNull { it.isNotBlank() }?.trim() == "---"
        val rightStartsWithHr = right.lines().firstOrNull { it.isNotBlank() }?.trim() == "---"
        return if (leftEndsWithHr || rightStartsWithHr) {
            "$left\n\n$right"
        } else {
            "$left\n\n---\n\n$right"
        }
    }

    private fun isStandaloneHtmlFragment(text: String): Boolean {
        val trimmed = text.trimStart()
        if (!trimmed.startsWith("<")) return false
        val hasHtmlBlocks = Regex(
            "^<(table|div|h[1-6]|p|blockquote|ul|ol|section|article)\\b",
            RegexOption.IGNORE_CASE,
        ).containsMatchIn(trimmed)
        if (!hasHtmlBlocks) return false
        return !MD_BLOCK_MARKER_REGEX.containsMatchIn(trimmed)
    }

    private fun collapseTableBlankLines(tableHtml: String): String {
        return tableHtml
            .replace(BLANK_LINE_REGEX, "\n")
            .lines()
            .joinToString("") { it.trim() }
    }

    private fun extractNodePlainText(root: Node): String {
        val sb = StringBuilder()
        root.accept(object : AbstractVisitor() {
            override fun visit(text: Text) {
                sb.append(text.literal)
            }

            override fun visit(code: Code) {
                sb.append(code.literal)
            }

            override fun visit(softLineBreak: SoftLineBreak) {
                sb.append(' ')
            }

            override fun visit(hardLineBreak: HardLineBreak) {
                sb.append(' ')
            }
        })
        return sb.toString()
    }

    private fun isRichTableElement(table: Element): Boolean {
        if (table.classNames().any { it in RICH_TABLE_CLASSES }) return true

        val theadRows = table.select("thead > tr")
        if (theadRows.size > 1) return true
        val tfootRows = table.select("tfoot > tr")
        if (tfootRows.isNotEmpty()) return true

        val styledElements = table.select("tr, th, td")
        for (el in styledElements) {
            if (el.classNames().any { it in RICH_TABLE_CLASSES }) return true
            val colspan = el.attr("colspan").toIntOrNull() ?: 1
            val rowspan = el.attr("rowspan").toIntOrNull() ?: 1
            if (colspan > 1 || rowspan > 1) return true
            val style = el.attr("style").lowercase()
            if (style.contains("double") || style.contains("background-color")) return true
        }
        return false
    }

    private fun collectBlocks(nodes: List<JsoupNode>, out: MutableList<String>) {
        val inlineBuf = StringBuilder()

        fun flushInline() {
            val text = normalizeInlineParagraph(inlineBuf.toString())
            inlineBuf.clear()
            if (text.isNotEmpty()) {
                out.add(text)
            }
        }

        for (node in nodes) {
            when (node) {
                is TextNode -> {
                    val t = node.text()
                    if (t.isNotBlank() || inlineBuf.isNotEmpty()) {
                        inlineBuf.append(t)
                    }
                }
                is Element -> {
                    val tag = node.tagName().lowercase()
                    when (tag) {
                        "h1", "h2", "h3", "h4", "h5", "h6" -> {
                            flushInline()
                            val level = tag[1].digitToInt()
                            val text = renderInlineChildren(node).trim()
                            if (text.isNotEmpty()) {
                                out.add("${"#".repeat(level)} $text")
                            }
                        }
                        "p" -> {
                            flushInline()
                            val text = renderInlineChildren(node)
                                .replace(Regex("[ \\t]+\\n"), "\n")
                                .replace(Regex("\\n[ \\t]+"), "\n")
                                .trim()
                            if (text.isNotEmpty()) {
                                out.add(text)
                            }
                        }
                        "hr" -> {
                            flushInline()
                            out.add("---")
                        }
                        "blockquote" -> {
                            flushInline()
                            val innerBlocks = mutableListOf<String>()
                            collectBlocks(node.childNodes(), innerBlocks)
                            val raw = if (innerBlocks.isNotEmpty()) {
                                innerBlocks.joinToString("\n\n")
                            } else {
                                renderInlineChildren(node).trim()
                            }
                            if (raw.isNotBlank()) {
                                val quoted = raw.lines().joinToString("\n") { line ->
                                    if (line.isBlank()) ">" else "> $line"
                                }
                                out.add(quoted)
                            }
                        }
                        "ul" -> {
                            flushInline()
                            val listMd = renderList(node, ordered = false, depth = 0)
                            if (listMd.isNotBlank()) out.add(listMd)
                        }
                        "ol" -> {
                            flushInline()
                            val listMd = renderList(node, ordered = true, depth = 0)
                            if (listMd.isNotBlank()) out.add(listMd)
                        }
                        "pre" -> {
                            flushInline()
                            val code = node.text().trimEnd('\n')
                            out.add("```\n$code\n```")
                        }
                        "table" -> {
                            flushInline()
                            out.add(renderTable(node))
                        }
                        "div", "section", "article", "main" -> {
                            flushInline()
                            collectBlocks(node.childNodes(), out)
                        }
                        "br" -> {
                            inlineBuf.append('\n')
                        }
                        else -> {
                            inlineBuf.append(renderInlineElement(node))
                        }
                    }
                }
            }
        }
        flushInline()
    }

    private fun renderList(listEl: Element, ordered: Boolean, depth: Int): String {
        val indent = "  ".repeat(depth)
        val lines = mutableListOf<String>()
        var index = 1
        for (child in listEl.children()) {
            if (child.tagName().lowercase() != "li") continue
            val marker = if (ordered) "${index++}. " else "- "
            val inlineParts = StringBuilder()
            val nestedLists = mutableListOf<String>()

            for (itemChild in child.childNodes()) {
                when {
                    itemChild is Element && itemChild.tagName().lowercase() == "ul" -> {
                        nestedLists.add(renderList(itemChild, ordered = false, depth = depth + 1))
                    }
                    itemChild is Element && itemChild.tagName().lowercase() == "ol" -> {
                        nestedLists.add(renderList(itemChild, ordered = true, depth = depth + 1))
                    }
                    itemChild is Element && itemChild.tagName().lowercase() == "p" -> {
                        if (inlineParts.isNotEmpty()) inlineParts.append(' ')
                        inlineParts.append(renderInlineChildren(itemChild).trim())
                    }
                    else -> {
                        inlineParts.append(renderInlineNode(itemChild))
                    }
                }
            }

            val text = inlineParts.toString().replace(Regex("\\s+"), " ").trim()
            lines.add("$indent$marker$text")
            nestedLists.filter { it.isNotBlank() }.forEach { lines.add(it) }
        }
        return lines.joinToString("\n")
    }

    private fun renderTable(table: Element): String {
        if (isRichTableElement(table)) {
            val clean = HtmlTableCleaner.sanitizeStudioHtml(table.outerHtml())
            return collapseTableBlankLines(clean)
        }

        val rows = table.select("tr")
        if (rows.isEmpty()) return ""

        val headerRow = table.select("thead > tr").firstOrNull() ?: rows.firstOrNull() ?: return ""
        val bodyRows = if (headerRow.parent()?.tagName()?.lowercase() == "thead") {
            table.select("tbody > tr").ifEmpty { rows.drop(1) }
        } else {
            rows.drop(1)
        }

        val headerCells = headerRow.children().filter {
            val t = it.tagName().lowercase()
            t == "th" || t == "td"
        }
        if (headerCells.isEmpty()) return ""

        val colCount = maxOf(
            headerCells.size,
            bodyRows.maxOfOrNull { r ->
                r.children().count {
                    val t = it.tagName().lowercase()
                    t == "th" || t == "td"
                }
            } ?: 0,
        )

        val headers = (0 until colCount).map { idx ->
            headerCells.getOrNull(idx)?.let { formatGfmCell(it) } ?: ""
        }
        val separators = (0 until colCount).map { idx ->
            val cell = headerCells.getOrNull(idx)
            val align = cell?.let { detectCellAlignment(it) } ?: ""
            when (align) {
                "center" -> ":---:"
                "right" -> "---:"
                else -> "---"
            }
        }

        val mdRows = mutableListOf<String>()
        mdRows.add("| ${headers.joinToString(" | ")} |")
        mdRows.add("| ${separators.joinToString(" | ")} |")

        for (row in bodyRows) {
            val cells = row.children().filter {
                val t = it.tagName().lowercase()
                t == "th" || t == "td"
            }
            val values = (0 until colCount).map { idx ->
                cells.getOrNull(idx)?.let { formatGfmCell(it) } ?: ""
            }
            mdRows.add("| ${values.joinToString(" | ")} |")
        }

        return mdRows.joinToString("\n")
    }

    private fun detectCellAlignment(cell: Element): String {
        val style = cell.attr("style").lowercase()
        val align = cell.attr("align").lowercase()
        return when {
            style.contains("text-align: center") || style.contains("text-align:center") || align == "center" -> "center"
            style.contains("text-align: right") || style.contains("text-align:right") || align == "right" || cell.hasClass("num") -> "right"
            else -> ""
        }
    }

    private fun formatGfmCell(cell: Element): String {
        return renderInlineChildren(cell)
            .replace("\n", " ")
            .replace(Regex("\\s+"), " ")
            .replace("|", "\\|")
            .trim()
    }

    private fun renderInlineChildren(parent: Element): String {
        val sb = StringBuilder()
        for (child in parent.childNodes()) {
            sb.append(renderInlineNode(child))
        }
        return sb.toString()
    }

    private fun renderInlineNode(node: JsoupNode): String = when (node) {
        is TextNode -> node.text()
        is Element -> renderInlineElement(node)
        else -> ""
    }

    private fun renderInlineElement(el: Element): String {
        val tag = el.tagName().lowercase()
        return when (tag) {
            "strong", "b" -> wrapEmphasis(renderInlineChildren(el), "**")
            "em", "i" -> wrapEmphasis(renderInlineChildren(el), "*")
            "s", "del" -> wrapEmphasis(renderInlineChildren(el), "~~")
            "u" -> {
                val inner = renderInlineChildren(el)
                if (inner.isBlank()) "" else "<u>$inner</u>"
            }
            "code" -> {
                val text = el.text()
                if (text.isEmpty()) "" else "`$text`"
            }
            "br" -> "\n"
            "a" -> {
                val label = renderInlineChildren(el).ifBlank { el.text() }
                val href = el.attr("href").trim()
                if (href.startsWith("#")) "[$label]($href)" else label
            }
            else -> renderInlineChildren(el)
        }
    }

    private fun wrapEmphasis(content: String, marker: String): String {
        if (content.isBlank()) return content
        val leading = content.takeWhile { it.isWhitespace() }
        val trailing = content.takeLastWhile { it.isWhitespace() }
        val core = content.trim()
        return "$leading$marker$core$marker$trailing"
    }

    private fun normalizeInlineParagraph(raw: String): String {
        return raw
            .replace(Regex("[ \\t]+\\n"), "\n")
            .replace(Regex("\\n[ \\t]+"), "\n")
            .trim()
    }
}
