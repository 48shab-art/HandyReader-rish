package com.wxn.base.util

import com.wxn.base.bean.Locator
import com.wxn.base.bean.Locator.Companion.getUtteranceId
import com.wxn.base.bean.SpeakSentence
import java.util.Locale

object BreakParagraphUtil {

    /***
     * 将一个自然段落分割成 多个语句并返回
     */
    fun breakParagraph(paragraph: String,
                       language: Locale,
                       chapterIndex: Int,
                       paragraphIndex: Int): List<SpeakSentence> {
        val sentences = arrayListOf<SpeakSentence>()
        BreakSentenceUtil.breakSentence(paragraph, language).forEach { triple ->
            sentences.add(
                SpeakSentence(
                    triple.first,
                    Locator(
                        id = getUtteranceId(chapterIndex, paragraphIndex, triple.second, paragraphIndex, triple.third),
                        chapterIndex = chapterIndex,
                        startParagraphIndex = paragraphIndex,
                        endParagraphIndex = paragraphIndex,
                        startTextOffset = triple.second,
                        endTextOffset = triple.third,
                        progression = 0.0)
                )
            )
        }
        return sentences
    }

    /**
     * Produces paragraph-boundary-aligned SpeakSentence items so TTS chunks and highlights
     * always begin at offset 0 of the active paragraph instead of mid-paragraph sub-sentences.
     * Oversized paragraphs (> 1800 chars) are only split cleanly across sentence boundaries.
     */
    fun buildParagraphSentences(
        paragraph: String,
        language: Locale,
        chapterIndex: Int,
        paragraphIndex: Int,
        maxChunkChars: Int = 1800,
    ): List<SpeakSentence> {
        val trimmed = paragraph.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.length <= maxChunkChars) {
            return listOf(
                SpeakSentence(
                    sentence = trimmed,
                    locator = Locator(
                        id = getUtteranceId(chapterIndex, paragraphIndex, 0, paragraphIndex, paragraph.length),
                        chapterIndex = chapterIndex,
                        startParagraphIndex = paragraphIndex,
                        endParagraphIndex = paragraphIndex,
                        startTextOffset = 0,
                        endTextOffset = paragraph.length,
                        progression = 0.0,
                    ),
                )
            )
        }

        // Oversized single paragraph: merge broken sentences into <= maxChunkChars slices
        val broken = BreakSentenceUtil.breakSentence(paragraph, language)
        if (broken.isEmpty()) {
            return listOf(
                SpeakSentence(
                    sentence = trimmed,
                    locator = Locator(
                        id = getUtteranceId(chapterIndex, paragraphIndex, 0, paragraphIndex, paragraph.length),
                        chapterIndex = chapterIndex,
                        startParagraphIndex = paragraphIndex,
                        endParagraphIndex = paragraphIndex,
                        startTextOffset = 0,
                        endTextOffset = paragraph.length,
                        progression = 0.0,
                    ),
                )
            )
        }

        val result = ArrayList<SpeakSentence>()
        var batchStart = 0
        var batchEnd = 0
        val sb = StringBuilder()

        fun flushBatch() {
            val text = sb.toString().trim()
            if (text.isNotEmpty()) {
                val safeStart = if (result.isEmpty()) 0 else batchStart
                result.add(
                    SpeakSentence(
                        sentence = text,
                        locator = Locator(
                            id = getUtteranceId(chapterIndex, paragraphIndex, safeStart, paragraphIndex, batchEnd),
                            chapterIndex = chapterIndex,
                            startParagraphIndex = paragraphIndex,
                            endParagraphIndex = paragraphIndex,
                            startTextOffset = safeStart,
                            endTextOffset = batchEnd,
                            progression = 0.0,
                        ),
                    )
                )
            }
            sb.clear()
        }

        for ((text, sOffset, eOffset) in broken) {
            val clean = text.trim()
            if (clean.isEmpty()) continue
            if (sb.isNotEmpty() && sb.length + 1 + clean.length > maxChunkChars) {
                flushBatch()
                batchStart = sOffset
            } else if (sb.isEmpty()) {
                batchStart = if (result.isEmpty()) 0 else sOffset
            }
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(clean)
            batchEnd = maxOf(batchEnd, eOffset)
        }
        flushBatch()
        return result
    }

    /**
     * 为 TTS 引擎预处理文本：
     * 1. 去除首尾标点（stripPunctuation）
     * 2. 删除句中的引号、书名号（朗读无声，避免 TTS 噪音）
     * 3. 将句中的括号替换为空格（插入语需微停顿）
     * 4. 将中文双破折号替换为冒号（TTS 停顿）
     * 5. 折叠连续空格
     */
    fun normalizeForTts(text: String): String {
        val stripped = BreakSentenceUtil.stripPunctuation(text)
        return buildString(stripped.length) {
            var lastWasSpace = false
            var i = 0
            while (i < stripped.length) {
                val c = stripped[i]
                when {
                    c == '\u2014' && i + 1 < stripped.length && stripped[i + 1] == '\u2014' -> {
                        append(':')
                        lastWasSpace = false
                        i += 2
                    }
                    c == '\u201C' || c == '\u201D' || c == '\u300A' || c == '\u300B' -> {
                        i++
                    }
                    c == '(' || c == ')' || c == '\uFF08' || c == '\uFF09' ||
                    c == '\uFF3B' || c == '\uFF3D' || c == '\u3010' || c == '\u3011' -> {
                        if (!lastWasSpace) {
                            append(' ')
                            lastWasSpace = true
                        }
                        i++
                    }
                    c == ' ' -> {
                        if (!lastWasSpace) {
                            append(' ')
                            lastWasSpace = true
                        }
                        i++
                    }
                    else -> {
                        append(c)
                        lastWasSpace = false
                        i++
                    }
                }
            }
        }.trim()
    }

    private val apostropheChars = setOf(
        '\u0027',
        '\u2018',
        '\u2019',
    )

    fun isAbbreviationApostrophe(chars: List<String>, index: Int): Boolean {
        val c = chars.getOrNull(index)?.firstOrNull() ?: return false
        if (c !in apostropheChars) return false
        val prevChar = chars.getOrNull(index - 1)?.firstOrNull()
        val nextChar = chars.getOrNull(index + 1)?.firstOrNull()
        return prevChar?.isLetter() == true && nextChar?.isLetter() == true
    }
}