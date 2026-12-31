package com.wxn.bookparser.parser.html

import android.content.Context
import android.util.Log
import com.wxn.base.bean.BookChapter
import com.wxn.bookparser.TextParser
import com.wxn.bookparser.domain.file.CachedFile
import com.wxn.base.bean.ReaderText
import com.wxn.bookparser.parser.base.DocumentParser
import com.wxn.mobi.Fb2Parser
import com.wxn.mobi.HtmlParser
import kotlinx.coroutines.yield
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import javax.inject.Inject

private const val HTML_TAG = "HTML Parser"
private val MARKDOWN_HEADING_REGEX = Regex("""^\s{0,3}#{1,3}\s+(.+?)\s*#*$""")
private val MARKDOWN_FENCE_REGEX = Regex("""^\s{0,3}(`{3,}|~{3,})(.*)$""")
private val MARKDOWN_FORMATTING_CHARS_REGEX = Regex("""[*_`~]""")
private val MARKDOWN_FORMAT_CHARS = charArrayOf('*', '_', '`', '~')

private data class MarkdownSection(
    val title: String,
    val content: String,
    val nonWhitespaceCount: Int,
)

private data class MarkdownMemo(
    val bookId: Long,
    val fileSize: Long,
    val lastModified: Long,
    val sections: List<MarkdownSection>,
)

class HtmlTextParser @Inject constructor(
    private val context : Context,
    private val documentParser: DocumentParser
) : TextParser {

    @Volatile
    private var lastMarkdownMemo: MarkdownMemo? = null

    suspend fun parse(bookId: Long, cachedFile: CachedFile): List<ReaderText> {
        Log.i(HTML_TAG, "Started HTML parsing: ${cachedFile.name}.") //TODO
        val path = cachedFile.rawFile?.absolutePath
        if (path.isNullOrEmpty()) {
            Log.e("Fb2TextParser", "parsedChapterData failed, path is empty")
            return emptyList()
        }
        val result : Array<ReaderText>? = HtmlParser.getHtmlChapterData(context, path, BookChapter(bookId = bookId, chapterIndex = 0, chapterName = ""))
        if (result == null) {
            return emptyList()
        }
        return result.toList()
    }

    private suspend fun getMarkdownSectionsCached(bookId: Long, cachedFile: CachedFile): List<MarkdownSection> {
        val memo = lastMarkdownMemo
        if (memo != null &&
            memo.bookId == bookId &&
            memo.fileSize == cachedFile.size &&
            memo.lastModified == cachedFile.lastModified
        ) {
            return memo.sections
        }
        val content = readMarkdownText(cachedFile).orEmpty()
        val sections = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            splitMarkdownChapters(content, markdownFallbackTitle(cachedFile))
        }
        lastMarkdownMemo = MarkdownMemo(
            bookId = bookId,
            fileSize = cachedFile.size,
            lastModified = cachedFile.lastModified,
            sections = sections,
        )
        return sections
    }

    /***
     * 解析得到章节列表
     */
    override suspend fun parseChapterInfo(bookId: Long, cachedFile: CachedFile): List<BookChapter> {
        if (isMarkdownFile(cachedFile)) {
            val sections = getMarkdownSectionsCached(bookId, cachedFile)
            return sections.mapIndexed { index, section ->
                val charCount = section.nonWhitespaceCount.toLong()
                BookChapter(
                    id = 0,
                    chapterId = "md_$index",
                    bookId = bookId,
                    chapterIndex = index,
                    chapterName = section.title,
                    chaptersSize = sections.size,
                    wordCount = charCount,
                    count = charCount
                )
            }
        }
        return listOf(
            BookChapter(0,  bookId = bookId, chapterIndex = 0, chapterName = "")
        )
    }

    private fun isMarkdownFile(cachedFile: CachedFile): Boolean =
        cachedFile.extension.equals("md", ignoreCase = true) ||
            cachedFile.extension.equals("markdown", ignoreCase = true)

    private fun markdownFallbackTitle(cachedFile: CachedFile): String =
        cachedFile.name.substringBeforeLast('.').ifBlank { cachedFile.name }

    private fun hasLeadingMarker(line: String, markerA: Char, markerB: Char = markerA): Boolean {
        var i = 0
        val limit = minOf(line.length, 4)
        while (i < limit && (line[i] == ' ' || line[i] == '\t')) i++
        if (i >= line.length) return false
        val c = line[i]
        return c == markerA || c == markerB
    }

    private suspend fun splitMarkdownChapters(content: String, fallbackTitle: String): List<MarkdownSection> {
        val sections = mutableListOf<MarkdownSection>()
        val sectionBuilder = StringBuilder(minOf(content.length, 4096))
        var nonWsCount = 0
        var hasContent = false
        var currentTitle: String? = null
        var fenceChar: Char? = null
        var fenceLength = 0
        var lineStart = 0
        val totalLen = content.length
        var lineCounter = 0

        fun flushSection() {
            sections.add(
                MarkdownSection(
                    title = currentTitle ?: fallbackTitle,
                    content = sectionBuilder.toString(),
                    nonWhitespaceCount = nonWsCount,
                )
            )
            sectionBuilder.setLength(0)
            nonWsCount = 0
            hasContent = false
        }

        fun appendLine(line: String) {
            if (sectionBuilder.isNotEmpty()) sectionBuilder.append('\n')
            sectionBuilder.append(line)
            var lineNonWs = 0
            for (i in 0 until line.length) {
                if (!line[i].isWhitespace()) lineNonWs++
            }
            if (lineNonWs > 0) {
                hasContent = true
                nonWsCount += lineNonWs
            }
        }

        while (lineStart <= totalLen) {
            if (++lineCounter and 0x3FF == 0) yield()
            val nl = content.indexOf('\n', lineStart)
            val lineEnd = if (nl >= 0) nl else totalLen
            val rawEnd = if (lineEnd > lineStart && content[lineEnd - 1] == '\r') lineEnd - 1 else lineEnd
            val line = content.substring(lineStart, rawEnd)
            lineStart = if (nl >= 0) nl + 1 else totalLen + 1

            val fenceMatch = if (hasLeadingMarker(line, '`', '~')) {
                MARKDOWN_FENCE_REGEX.matchEntire(line)
            } else {
                null
            }
            if (fenceChar == null) {
                if (fenceMatch != null) {
                    val marker = fenceMatch.groupValues[1]
                    val info = fenceMatch.groupValues[2]
                    if (marker[0] != '`' || !info.contains('`')) {
                        fenceChar = marker[0]
                        fenceLength = marker.length
                    }
                }
            } else {
                if (fenceMatch != null) {
                    val marker = fenceMatch.groupValues[1]
                    val trailing = fenceMatch.groupValues[2]
                    if (marker[0] == fenceChar && marker.length >= fenceLength && trailing.isBlank()) {
                        fenceChar = null
                        fenceLength = 0
                    }
                }
                appendLine(line)
                continue
            }

            val headingMatch = if (hasLeadingMarker(line, '#')) {
                MARKDOWN_HEADING_REGEX.matchEntire(line)
            } else {
                null
            }
            if (headingMatch != null) {
                if (currentTitle != null || hasContent) {
                    flushSection()
                }
                val rawTitle = headingMatch.groupValues[1]
                currentTitle = if (rawTitle.indexOfAny(MARKDOWN_FORMAT_CHARS) >= 0) {
                    rawTitle.replace(MARKDOWN_FORMATTING_CHARS_REGEX, "").trim()
                        .ifBlank { rawTitle.trim() }
                } else {
                    rawTitle.trim()
                }
            }
            appendLine(line)
        }

        if (currentTitle != null || hasContent || sections.isEmpty()) {
            flushSection()
        }

        return sections
    }

    private fun readMarkdownText(cachedFile: CachedFile): String? {
        return try {
            cachedFile.openInputStream()?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: cachedFile.rawFile?.takeIf { it.exists() }?.readText(Charsets.UTF_8)
        } catch (e: Exception) {
            Log.e(HTML_TAG, "readMarkdownText failed: ${e.message}", e)
            null
        }
    }

    /***
     * 解析得到给定章节数据
     */
    override suspend fun parsedChapterData(bookId: Long, cachedFile: CachedFile, chapter: BookChapter) : List<ReaderText> {
        if (isMarkdownFile(cachedFile)) {
            val sections = getMarkdownSectionsCached(bookId, cachedFile)
            val section = sections.getOrNull(chapter.chapterIndex) ?: return emptyList()
            return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                documentParser.parseMarkdownDocument(section.content)
            }
        }

        val path = cachedFile.rawFile?.absolutePath
        if (path.isNullOrEmpty()) {
            Log.e("Fb2TextParser", "parsedChapterData failed, path is empty")
            return emptyList()
        }
        val result : Array<ReaderText>? = HtmlParser.getHtmlChapterData(context, path, chapter)
        if (result == null) {
            return emptyList()
        }
        return result.toList()
    }

    override suspend fun getWordCount(bookId: Long, cachedFile: CachedFile): List<Triple<Int, Int, Int>> {
        if (isMarkdownFile(cachedFile)) {
            val sections = getMarkdownSectionsCached(bookId, cachedFile)
            return sections.mapIndexed { index, section ->
                Triple(index + 1, section.nonWhitespaceCount, 0)
            }
        }
        val path = cachedFile.rawFile?.absolutePath
        if (path.isNullOrEmpty()) {
            Log.e(HTML_TAG, "getWordCount failed, path is empty")
            return emptyList()
        }
        return HtmlParser.getHtmlWordCount(bookId, path)
    }

    override suspend fun close(bookId: Long, cachedFile: CachedFile) {
        if (isMarkdownFile(cachedFile)) {
            if (lastMarkdownMemo?.bookId == bookId) {
                lastMarkdownMemo = null
            }
            return
        }
        val path = cachedFile.rawFile?.absolutePath
        if (path.isNullOrEmpty()) {
            Log.e(HTML_TAG, "close failed, path is empty")
            return
        }
        HtmlParser.closeBook(bookId, path)
    }
}