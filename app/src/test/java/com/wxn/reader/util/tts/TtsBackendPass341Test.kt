package com.wxn.reader.util.tts

import com.wxn.base.bean.Locator
import com.wxn.base.bean.SpeakSentence
import com.wxn.base.bean.TtsFallbackPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsBackendPass341Test {

    @Test
    fun `catalog exposes all 30 official Gemini 3_8 voices`() {
        val expected = listOf(
            "Zephyr", "Puck", "Charon", "Kore", "Fenrir", "Leda", "Orus", "Aoede",
            "Callirrhoe", "Autonoe", "Enceladus", "Iapetus", "Umbriel", "Algieba",
            "Despina", "Erinome", "Algenib", "Rasalgethi", "Laomedeia", "Achernar",
            "Alnilam", "Schedar", "Gacrux", "Pulcherrima", "Achird", "Zubenelgenubi",
            "Vindemiatrix", "Sadachbia", "Sadaltager", "Sulafat",
        )
        assertEquals(30, TtsVoiceCatalog.geminiVoices.size)
        assertEquals(expected, TtsVoiceCatalog.geminiVoices.map { it.id })
        assertTrue(TtsVoiceCatalog.geminiVoices.all { it.styleHint.isNotBlank() })
    }

    @Test
    fun `edge voices remain grouped by language region`() {
        val grouped = TtsVoiceCatalog.edgeVoicesByLanguage()
        assertTrue(grouped.isNotEmpty())
        assertTrue(grouped.keys.any { it.startsWith("English") })
        assertTrue(grouped.keys.any { it.contains("Hindi") })
    }

    @Test
    fun `sec ms gec generates 64-char uppercase hex token`() {
        val token = DRM.genSecMsGec()
        assertEquals(64, token.length)
        assertTrue(token.all { it in '0'..'9' || it in 'A'..'F' })
    }

    @Test
    fun `chunker batches paragraphs into 1200 to 1800 char chunks`() {
        val sentences = (0 until 30).map { pIdx ->
            val body = "Paragraph $pIdx " + "word ".repeat(25) // ~137 chars each
            SpeakSentence(
                sentence = body.trim(),
                locator = Locator(
                    id = "0-$pIdx-0-$pIdx-${body.length}",
                    chapterIndex = 0,
                    startParagraphIndex = pIdx,
                    startTextOffset = 0,
                    endParagraphIndex = pIdx,
                    endTextOffset = body.length,
                    text = body.trim(),
                    progression = 0.0,
                ),
            )
        }

        val chunks = TtsChunker.buildChunks(sentences)
        assertTrue(chunks.size >= 2)
        for (i in 0 until chunks.lastIndex) {
            assertTrue(
                "Chunk $i length=${chunks[i].text.length} should be in 1200..1800",
                chunks[i].text.length in 1200..1800,
            )
        }
        assertTrue(chunks.last().text.length <= 1800)
        assertEquals(0, chunks.first().firstParagraphIndex)
        assertEquals(29, chunks.last().lastParagraphIndex)
    }

    @Test
    fun `proportional and boundary segment timings stay monotonic`() {
        val sentences = (0 until 4).map { idx ->
            val text = "Sentence number $idx with enough words."
            SpeakSentence(
                sentence = text,
                locator = Locator(
                    id = "0-$idx-0-$idx-${text.length}",
                    chapterIndex = 0,
                    startParagraphIndex = idx,
                    startTextOffset = 0,
                    endParagraphIndex = idx,
                    endTextOffset = text.length,
                    text = text,
                    progression = 0.0,
                ),
            )
        }
        val chunk = TtsChunker.buildChunks(sentences).single()
        val propTimings = TtsChunker.computeSegmentTimings(chunk, 10_000L)
        assertEquals(4, propTimings.size)
        assertEquals(0L, propTimings.first().startMs)
        assertEquals(10_000L, propTimings.last().endMs)
        for (i in 1 until propTimings.size) {
            assertTrue(propTimings[i].startMs >= propTimings[i - 1].startMs)
        }

        val boundaries = listOf(
            EdgeBoundary(0L, 2000L, sentences[0].sentence),
            EdgeBoundary(2200L, 2300L, sentences[1].sentence),
            EdgeBoundary(4600L, 2400L, sentences[2].sentence),
            EdgeBoundary(7100L, 2900L, sentences[3].sentence),
        )
        val edgeTimings = TtsChunker.computeSegmentTimings(chunk, 10_000L, boundaries)
        assertEquals(2200L, edgeTimings[1].startMs)
        assertEquals(4600L, edgeTimings[2].startMs)
        assertEquals(7100L, edgeTimings[3].startMs)
        assertEquals(10_000L, edgeTimings[3].endMs)
    }

    @Test
    fun `fallback policy parses persisted values safely`() {
        assertEquals(TtsFallbackPolicy.STRICT_LOCK, TtsFallbackPolicy.fromString("STRICT_LOCK"))
        assertEquals(TtsFallbackPolicy.AUTO_SWITCH_EDGE, TtsFallbackPolicy.fromString("AUTO_SWITCH_EDGE"))
        assertEquals(TtsFallbackPolicy.OFFLINE_SYSTEM_ONLY, TtsFallbackPolicy.fromString("OFFLINE_SYSTEM_ONLY"))
        assertEquals(TtsFallbackPolicy.AUTO_SWITCH_EDGE, TtsFallbackPolicy.fromString(null))
    }
}
