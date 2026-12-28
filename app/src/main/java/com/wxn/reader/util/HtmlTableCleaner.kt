package com.wxn.reader.util

import org.jsoup.Jsoup
import org.jsoup.nodes.Attribute
import org.jsoup.nodes.Comment
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode
import org.jsoup.safety.Safelist
import java.util.Locale

/**
 * Jsoup-backed HTML sanitizer and table normalizer for the offline Studio Editor.
 *
 * Uses [org.jsoup.safety.Safelist] and real DOM traversal instead of fragile regexes
 * to strip scripts, event handlers, MS Office noise, and external media while keeping
 * rich B.Com accounting tables (spans, borders, alignment, Gujarati/English text) intact.
 */
object HtmlTableCleaner {

    private val ALLOWED_TAGS = arrayOf(
        "h1", "h2", "h3", "h4", "h5", "h6",
        "p", "br", "strong", "b", "em", "i", "u", "s",
        "blockquote", "ul", "ol", "li", "hr",
        "table", "thead", "tbody", "tfoot", "tr", "th", "td",
        "div", "span",
    )

    private val DANGEROUS_AND_EXTERNAL_TAGS = listOf(
        "script", "style", "iframe", "frame", "frameset",
        "object", "embed", "applet", "noscript",
        "meta", "link", "base",
        "form", "input", "button", "textarea", "select", "option",
        "img", "picture", "source", "track", "audio", "video", "svg", "math", "canvas",
    ).joinToString(",")

    private val ALLOWED_CSS_PROPERTIES = setOf(
        "text-align",
        "vertical-align",
        "font-weight",
        "font-style",
        "text-decoration",
        "background-color",
        "color",
        "border",
        "border-top",
        "border-right",
        "border-bottom",
        "border-left",
        "border-collapse",
        "border-style",
        "border-width",
        "border-color",
        "padding",
        "padding-top",
        "padding-right",
        "padding-bottom",
        "padding-left",
        "white-space",
    )

    private val DANGEROUS_CSS_TOKENS = listOf(
        "url(",
        "expression(",
        "javascript:",
        "vbscript:",
        "@import",
        "behavior:",
        "-moz-binding",
        "data:",
    )

    private val DANGEROUS_ATTR_VALUE_TOKENS = listOf(
        "javascript:",
        "vbscript:",
        "data:",
        "expression(",
    )

    private val DATA_ATTR_NAME_PATTERN = Regex("^data-[a-z0-9][a-z0-9_-]*$")
    private val OFFICE_CLASS_PATTERN = Regex("^(mso.*|xl\\d+|apple-.*|google-.*|wordsection\\d*)$", RegexOption.IGNORE_CASE)
    private val SAFE_CLASS_TOKEN_PATTERN = Regex("^[a-zA-Z0-9_-]+$")
    private val SPAN_INT_PATTERN = Regex("^\\d{1,3}$")
    private val SAFE_ALIGN_VALUES = setOf("left", "right", "center", "justify", "start", "end")
    private val SAFE_VALIGN_VALUES = setOf("top", "middle", "bottom", "baseline")
    private val SAFE_SCOPE_VALUES = setOf("row", "col", "rowgroup", "colgroup")

    private val OUTPUT_SETTINGS: Document.OutputSettings = Document.OutputSettings()
        .prettyPrint(false)
        .escapeMode(org.jsoup.nodes.Entities.EscapeMode.base)
        .charset(Charsets.UTF_8)

    private val STUDIO_SAFELIST: Safelist = object : Safelist() {
        override fun isSafeAttribute(tagName: String, el: Element, attr: Attribute): Boolean {
            val key = attr.key.lowercase(Locale.ROOT)
            val rawValue = attr.value

            if (key.startsWith("on")) return false
            if (key == "style") {
                val sanitizedStyle = sanitizeInlineStyle(rawValue)
                if (sanitizedStyle.isEmpty()) return false
                attr.setValue(sanitizedStyle)
                return true
            }
            if (key.startsWith("data-")) {
                return DATA_ATTR_NAME_PATTERN.matches(key) && isSafeDataValue(rawValue)
            }
            if (key == "class") {
                val cleaned = sanitizeClasses(rawValue, stripOfficeClasses = false)
                if (cleaned.isEmpty()) return false
                attr.setValue(cleaned)
                return true
            }
            if (key == "colspan" || key == "rowspan") {
                return SPAN_INT_PATTERN.matches(rawValue.trim())
            }
            if (key == "align") {
                return rawValue.trim().lowercase(Locale.ROOT) in SAFE_ALIGN_VALUES
            }
            if (key == "valign") {
                return rawValue.trim().lowercase(Locale.ROOT) in SAFE_VALIGN_VALUES
            }
            if (key == "scope") {
                return rawValue.trim().lowercase(Locale.ROOT) in SAFE_SCOPE_VALUES
            }
            return super.isSafeAttribute(tagName, el, attr)
        }
    }.apply {
        addTags(*ALLOWED_TAGS)
        addAttributes(":all", "class", "style")
        addAttributes("th", "colspan", "rowspan", "align", "valign", "scope")
        addAttributes("td", "colspan", "rowspan", "align", "valign")
        addAttributes("tr", "align", "valign")
        addAttributes("table", "align")
    }

    /**
     * Sanitizes HTML for safe offline rendering inside the Studio Editor WebView.
     *
     * Preserves headings (`h1..h6`), paragraphs, formatting tags, lists, blockquotes,
     * horizontal rules, full table structure (`colspan`/`rowspan`/`scope`), safe `class`,
     * safe `data-*`, and safe CSS `style` properties (`text-align`, `border*`, `font-weight`,
     * `background-color`, etc.). Strips `<script>`, `<iframe>`, `on*` handlers, and all
     * external resources/media.
     */
    fun sanitizeStudioHtml(rawHtml: String): String {
        if (rawHtml.isBlank()) return ""
        val preCleaned = stripExternalMediaAndScripts(rawHtml)
        val cleaned = Jsoup.clean(preCleaned, "", STUDIO_SAFELIST, OUTPUT_SETTINGS)
        val doc = Jsoup.parseBodyFragment(cleaned)
        doc.outputSettings(OUTPUT_SETTINGS)
        removeComments(doc.body())
        return doc.body().html().trim()
    }

    /**
     * Normalizes messy pasted HTML tables from Excel, Google Sheets, MS Word, or EPUBs.
     *
     * Removes MS Office XML namespace tags (`o:p`, `w:*`, `v:*`), Office classes (`Mso*`, `xl*`),
     * `mso-*` CSS rules, empty formatting wrappers, and redundant `<colgroup>`/`<font>` noise,
     * while preserving cell spans, alignment, borders, double underlines, semantic accounting
     * classes, and Gujarati / English / numeric text.
     */
    fun cleanPastedTableHtml(rawHtml: String): String {
        if (rawHtml.isBlank()) return ""
        val doc = Jsoup.parseBodyFragment(stripExternalMediaAndScripts(rawHtml))
        doc.outputSettings(OUTPUT_SETTINGS)
        val body = doc.body()
        removeComments(body)

        // Remove Office XML/colgroup metadata that bloats pasted Word/Excel tables.
        body.select("colgroup, col, xml, title, head").remove()

        // Strip namespaced MS Office tags (<o:p>, <w:tbl>, <v:shape>, etc.) while keeping text.
        val allElements = body.allElements.toList().asReversed()
        for (el in allElements) {
            if (el === body) continue
            val tagLower = el.tagName().lowercase(Locale.ROOT)

            if (tagLower.contains(":")) {
                if (el.text().isBlank()) {
                    el.remove()
                } else {
                    el.unwrap()
                }
                continue
            }

            if (tagLower == "font") {
                el.unwrap()
                continue
            }

            // Strip xmlns, lang, dir, width, height, and noisy Office attributes.
            val attrKeys = el.attributes().map { it.key }
            for (key in attrKeys) {
                val lowerKey = key.lowercase(Locale.ROOT)
                when {
                    lowerKey.startsWith("xmlns") ||
                        lowerKey.startsWith("on") ||
                        lowerKey == "lang" ||
                        lowerKey == "dir" ||
                        lowerKey == "id" ||
                        lowerKey == "border" ||
                        lowerKey == "cellspacing" ||
                        lowerKey == "cellpadding" ||
                        lowerKey == "width" ||
                        lowerKey == "height" ||
                        lowerKey == "bgcolor" -> el.removeAttr(key)

                    lowerKey == "class" -> {
                        val cleanedClass = sanitizeClasses(el.attr(key), stripOfficeClasses = true)
                        if (cleanedClass.isEmpty()) el.removeAttr(key) else el.attr(key, cleanedClass)
                    }

                    lowerKey == "style" -> {
                        val cleanedStyle = sanitizeInlineStyle(el.attr(key))
                        if (cleanedStyle.isEmpty()) el.removeAttr(key) else el.attr(key, cleanedStyle)
                    }
                }
            }

            // Unwrap meaningless empty <span> or <div> wrappers inside table cells.
            if ((tagLower == "span" || tagLower == "div") &&
                el.parents().any { it.tagName().lowercase(Locale.ROOT) in setOf("td", "th") } &&
                el.attributes().isEmpty
            ) {
                if (el.text().isBlank() && el.selectFirst("br") == null) {
                    el.remove()
                } else {
                    el.unwrap()
                }
            }

            // Flatten single trivial <p> inside <td>/<th> so edited cells stay compact.
            if (tagLower == "p" &&
                el.parent()?.tagName()?.lowercase(Locale.ROOT) in setOf("td", "th") &&
                el.attributes().isEmpty
            ) {
                val parent = el.parent()
                if (parent != null && parent.children().size == 1 && parent.ownText().isBlank()) {
                    el.unwrap()
                }
            }

            // Collapse non-breaking spaces inside empty cells.
            if (tagLower == "td" || tagLower == "th") {
                if (el.children().isEmpty() && el.text().replace('\u00A0', ' ').isBlank()) {
                    el.empty()
                }
            }

            // Remove completely empty inline wrappers with no attributes.
            if (tagLower in setOf("span", "div", "b", "i", "u", "em", "strong") &&
                el.children().isEmpty() &&
                el.text().replace('\u00A0', ' ').isBlank() &&
                el.attributes().isEmpty
            ) {
                el.remove()
            }
        }

        // Drop empty spacer rows containing zero text and zero multi-row spans.
        body.select("tr").forEach { tr ->
            val cells = tr.select("> td, > th")
            val hasContent = cells.any { cell ->
                cell.text().replace('\u00A0', ' ').isNotBlank() ||
                    cell.selectFirst("br") != null
            }
            if (cells.isNotEmpty() && !hasContent) {
                tr.remove()
            }
        }

        return sanitizeStudioHtml(body.html())
    }

    /**
     * Extracts readable plain text from HTML while preserving line breaks for paragraphs,
     * headings, list items, and tabs between table cells.
     */
    fun extractPlainText(html: String): String {
        if (html.isBlank()) return ""
        val doc = Jsoup.parseBodyFragment(stripExternalMediaAndScripts(html))
        val out = StringBuilder()
        appendPlainText(doc.body(), out)
        return out.toString()
            .replace(Regex("[ \\t]+\n"), "\n")
            .replace(Regex("\n[ \\t]+"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    /**
     * Removes scripts, iframes, embedded/external media elements, inline event handlers
     * (`on*`), and dangerous URI schemes (`javascript:`, `vbscript:`, `data:`).
     */
    fun stripExternalMediaAndScripts(html: String): String {
        if (html.isBlank()) return ""
        val doc = Jsoup.parseBodyFragment(html)
        doc.outputSettings(OUTPUT_SETTINGS)
        val body = doc.body()
        removeComments(body)
        body.select(DANGEROUS_AND_EXTERNAL_TAGS).remove()

        for (el in body.allElements) {
            if (el === body) continue
            val keys = el.attributes().map { it.key }
            for (key in keys) {
                val lowerKey = key.lowercase(Locale.ROOT)
                val valueLower = el.attr(key).trim().lowercase(Locale.ROOT)
                if (lowerKey.startsWith("on")) {
                    el.removeAttr(key)
                    continue
                }
                if (lowerKey in setOf("href", "src", "action", "formaction", "xlink:href", "background")) {
                    el.removeAttr(key)
                    continue
                }
                if (DANGEROUS_ATTR_VALUE_TOKENS.any { valueLower.contains(it) }) {
                    el.removeAttr(key)
                }
            }
        }
        return body.html()
    }

    private fun sanitizeInlineStyle(rawStyle: String): String {
        if (rawStyle.isBlank()) return ""
        val kept = mutableListOf<String>()
        for (decl in rawStyle.split(';')) {
            val colonIdx = decl.indexOf(':')
            if (colonIdx <= 0) continue
            val prop = decl.substring(0, colonIdx).trim().lowercase(Locale.ROOT)
            val value = decl.substring(colonIdx + 1).trim()
            if (prop.isEmpty() || value.isEmpty()) continue
            if (prop.startsWith("mso-") || prop.startsWith("-mso-")) continue
            if (prop !in ALLOWED_CSS_PROPERTIES) continue
            val valueLower = value.lowercase(Locale.ROOT)
            if (DANGEROUS_CSS_TOKENS.any { valueLower.contains(it) }) continue
            if (valueLower.contains("<") || valueLower.contains(">")) continue
            kept.add("$prop: $value")
        }
        return kept.joinToString("; ")
    }

    private fun sanitizeClasses(rawClass: String, stripOfficeClasses: Boolean): String {
        if (rawClass.isBlank()) return ""
        return rawClass.trim()
            .split(Regex("\\s+"))
            .filter { token ->
                token.isNotEmpty() &&
                    SAFE_CLASS_TOKEN_PATTERN.matches(token) &&
                    (!stripOfficeClasses || !OFFICE_CLASS_PATTERN.matches(token))
            }
            .distinct()
            .joinToString(" ")
    }

    private fun isSafeDataValue(value: String): Boolean {
        val lower = value.lowercase(Locale.ROOT)
        return DANGEROUS_ATTR_VALUE_TOKENS.none { lower.contains(it) }
    }

    private fun removeComments(node: Node) {
        val children = node.childNodes().toList()
        for (child in children) {
            if (child is Comment) {
                child.remove()
            } else {
                removeComments(child)
            }
        }
    }

    private fun appendPlainText(node: Node, out: StringBuilder) {
        when (node) {
            is TextNode -> {
                val text = node.text().replace('\u00A0', ' ')
                if (text.isNotEmpty()) out.append(text)
            }
            is Element -> {
                val tag = node.tagName().lowercase(Locale.ROOT)
                when (tag) {
                    "br" -> out.append('\n')
                    "hr" -> {
                        ensureNewline(out)
                        out.append("---\n")
                    }
                    "td", "th" -> {
                        val children = node.childNodes()
                        for (child in children) appendPlainText(child, out)
                        out.append('\t')
                    }
                    "tr" -> {
                        val children = node.childNodes()
                        for (child in children) appendPlainText(child, out)
                        if (out.isNotEmpty() && out.last() == '\t') {
                            out.setLength(out.length - 1)
                        }
                        ensureNewline(out)
                    }
                    "li" -> {
                        ensureNewline(out)
                        out.append("• ")
                        for (child in node.childNodes()) appendPlainText(child, out)
                        ensureNewline(out)
                    }
                    "p", "div", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote", "table" -> {
                        if (out.isNotEmpty() && out.last() != '\n') out.append('\n')
                        for (child in node.childNodes()) appendPlainText(child, out)
                        ensureNewline(out)
                    }
                    else -> {
                        for (child in node.childNodes()) appendPlainText(child, out)
                    }
                }
            }
        }
    }

    private fun ensureNewline(out: StringBuilder) {
        if (out.isNotEmpty() && out.last() != '\n') {
            out.append('\n')
        }
    }
}
