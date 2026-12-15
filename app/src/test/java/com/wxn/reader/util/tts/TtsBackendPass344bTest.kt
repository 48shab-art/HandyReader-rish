package com.wxn.reader.util.tts

import com.wxn.base.bean.Locator
import com.wxn.base.bean.SpeakSentence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TtsBackendPass344bTest {

    @Test
    fun `chunker aligns sub-sentences of a paragraph to offset 0`() {
        val sentences = listOf(
            SpeakSentence(
                sentence = "First part.",
                locator = Locator(
                    id = "0-2-0-2-11",
                    chapterIndex = 0,
                    startParagraphIndex = 2,
                    startTextOffset = 0,
                    endParagraphIndex = 2,
                    endTextOffset = 11,
                    progression = 0.0,
                ),
            ),
            SpeakSentence(
                sentence = "Second part.",
                locator = Locator(
                    id = "0-2-12-2-24",
                    chapterIndex = 0,
                    startParagraphIndex = 2,
                    startTextOffset = 12,
                    endParagraphIndex = 2,
                    endTextOffset = 24,
                    progression = 0.0,
                ),
            ),
        )
        val chunks = TtsChunker.buildChunks(sentences)
        assertEquals(1, chunks.size)
        val segs = chunks.single().segments
        assertEquals(1, segs.size)
        assertEquals(0, segs.single().locator.startTextOffset)
        assertEquals(24, segs.single().locator.endTextOffset)
        assertEquals(2, segs.single().paragraphIndex)
    }

    @Test
    fun `hinglish router switches only on Devanagari or Hinglish dialogue`() {
        val mixed = "She smiled gently and asked, \"Arre bhaiya, kya haal hai?\" before sitting down."
        val spans = HinglishDialogueRouter.splitForDualVoice(mixed)
        assertEquals(3, spans.size)
        assertFalse(spans[0].isHindiDialogue)
        assertTrue(spans[1].isHindiDialogue)
        assertFalse(spans[2].isHindiDialogue)

        val englishDialogue = "She asked, \"Are you coming to the library this evening?\" softly."
        val englishSpans = HinglishDialogueRouter.splitForDualVoice(englishDialogue)
        assertTrue(englishSpans.none { it.isHindiDialogue })

        val devanagari = "He whispered, \"सब ठीक हो जाएगा\" and left."
        val devaSpans = HinglishDialogueRouter.splitForDualVoice(devanagari)
        assertEquals(3, devaSpans.size)
        assertFalse(devaSpans[0].isHindiDialogue)
        assertTrue(devaSpans[1].isHindiDialogue)
        assertFalse(devaSpans[2].isHindiDialogue)
    }

    @Test
    fun `hindi dialogue catalog exposes Swara and Madhur plus dynamic Indian Gemini voices`() {
        val dynamic = listOf(GeminiVoiceOption("en-IN-Kaveri", "Kaveri", "Warm", "en-IN"))
        val options = TtsVoiceCatalog.hindiDialogueVoices(dynamic)
        assertTrue(options.any { it.id == "hi-IN-SwaraNeural" && it.isEdgeVoice })
        assertTrue(options.any { it.id == "hi-IN-MadhurNeural" && it.isEdgeVoice })
        assertTrue(options.any { it.id == "en-IN-Kaveri" && !it.isEdgeVoice })
    }

    @Test
    fun `pcm concatenation merges compatible buffers seamlessly`() {
        val a = PcmAudio(ByteArray(400) { 1 }, 24000, 1)
        val b = PcmAudio(ByteArray(600) { 2 }, 24000, 1)
        val merged = HinglishDialogueRouter.concatenatePcm(listOf(a, b))
        assertEquals(1000, merged.pcmBytes.size)
        assertEquals(24000, merged.sampleRate)
        assertEquals(1, merged.channelCount)
    }
}
