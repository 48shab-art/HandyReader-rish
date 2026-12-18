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

class HtmlTextParser @Inject constructor(
    private val context : Context,
    private val documentParser: DocumentParser
) : TextParser {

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


    /***
     * 解析得到章节列表
     */
    override suspend fun parseChapterInfo(bookId: Long, cachedFile: CachedFile): List<BookChapter> {
        if (isMarkdownFile(cachedFile)) {
            val content = readMarkdownText(cachedFile).orEmpty()
            val sections = splitMarkdownChapters(content, markdownFallbackTitle(cachedFile))
            return sections.mapIndexed { index, section ->
                val charCount = section.content.count { !it.isWhitespace() }.toLong()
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

    private data class MarkdownSection(
        val title: String,
        val content: String
    )

    private fun isMarkdownFile(cachedFile: CachedFile): Boolean =
        cachedFile.extension.equals("md", ignoreCase = true) ||
            cachedFile.extension.equals("markdown", ignoreCase = true)

    private fun markdownFallbackTitle(cachedFile: CachedFile): String =
        cachedFile.name.substringBeforeLast('.').ifBlank { cachedFile.name }

    private fun splitMarkdownChapters(content: String, fallbackTitle: String): List<MarkdownSection> {
        val sections = mutableListOf<MarkdownSection>()
        val currentLines = mutableListOf<String>()
        var currentTitle: String? = null
        var fenceChar: Char? = null
        var fenceLength = 0

        for (line in content.lines()) {
            val fenceMatch = MARKDOWN_FENCE_REGEX.matchEntire(line)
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
                currentLines.add(line)
                continue
            }

            val headingMatch = MARKDOWN_HEADING_REGEX.matchEntire(line)
            if (headingMatch != null) {
                if (currentTitle != null || currentLines.any { it.isNotBlank() }) {
                    sections.add(
                        MarkdownSection(
                            title = currentTitle ?: fallbackTitle,
                            content = currentLines.joinToString("\n")
                        )
                    )
                }
                currentLines.clear()
                val rawTitle = headingMatch.groupValues[1]
                currentTitle = rawTitle.replace(MARKDOWN_FORMATTING_CHARS_REGEX, "").trim()
                    .ifBlank { rawTitle.trim() }
            }
            currentLines.add(line)
        }

        if (currentTitle != null || currentLines.any { it.isNotBlank() } || sections.isEmpty()) {
            sections.add(
                MarkdownSection(
                    title = currentTitle ?: fallbackTitle,
                    content = currentLines.joinToString("\n")
                )
            )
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
            val content = readMarkdownText(cachedFile) ?: return emptyList()
            val sections = splitMarkdownChapters(content, markdownFallbackTitle(cachedFile))
            val section = sections.getOrNull(chapter.chapterIndex) ?: return emptyList()
            return documentParser.parseMarkdownDocument(section.content)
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
            val content = readMarkdownText(cachedFile).orEmpty()
            val sections = splitMarkdownChapters(content, markdownFallbackTitle(cachedFile))
            return sections.mapIndexed { index, section ->
                val charCount = section.content.count { !it.isWhitespace() }
                Triple(index + 1, charCount, 0)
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
        if (isMarkdownFile(cachedFile)) return
        val path = cachedFile.rawFile?.absolutePath
        if (path.isNullOrEmpty()) {
            Log.e(HTML_TAG, "close failed, path is empty")
            return
        }
        HtmlParser.closeBook(bookId, path)
    }
}