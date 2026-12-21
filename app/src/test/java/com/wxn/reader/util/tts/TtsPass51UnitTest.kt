package com.wxn.reader.util.tts

import com.wxn.base.bean.Locator
import com.wxn.base.bean.SpeakSentence
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class TtsPass51UnitTest {

    @Test
    fun `defaults use Edge for 0-key users and flash-lite with Devanagari prepass ON`() {
        val cfg = TtsConfig()
        assertEquals(GeminiTtsClient.MODEL_FLASH_LITE, cfg.geminiModel)
        assertEquals("en-US-AvaMultilingualNeural", cfg.edgeVoice)
        assertTrue(cfg.devanagariHinglishAudio)
        assertEquals(TtsConfig.DEFAULT_GEMINI_STYLE_PROMPT, cfg.geminiStylePrompt)
        assertTrue(TTSEngineType.selectableEngines.contains(TTSEngineType.OFFLINE_NEURAL_AI))
        assertEquals(TTSEngineType.EDGE_TTS, TTSEngineType.fromString(null))
        assertEquals(TTSEngineType.EDGE_TTS, TTSEngineType.fromString(""))
    }

    @Test
    fun `gemini bucket ordering gives 2 buckets per key and explicit short model labels`() {
        val oneKey = GeminiTtsClient.buildOrderedBuckets(listOf("key-1"), GeminiTtsClient.MODEL_FLASH_LITE)
        assertEquals(2, oneKey.size)
        assertEquals("key-1" to GeminiTtsClient.MODEL_FLASH_LITE, oneKey[0])
        assertEquals("key-1" to GeminiTtsClient.MODEL_FLASH, oneKey[1])

        val threeKeys = GeminiTtsClient.buildOrderedBuckets(
            listOf("key-1", "key-2", "key-3"),
            GeminiTtsClient.MODEL_FLASH_LITE,
        )
        assertEquals(6, threeKeys.size)
        assertEquals(3, threeKeys.count { it.second == GeminiTtsClient.MODEL_FLASH_LITE })
        assertEquals(3, threeKeys.count { it.second == GeminiTtsClient.MODEL_FLASH })

        assertEquals("Gemini Flash-Lite", GeminiTtsClient.shortModelLabel(GeminiTtsClient.MODEL_FLASH_LITE))
        assertEquals("Gemini Flash", GeminiTtsClient.shortModelLabel(GeminiTtsClient.MODEL_FLASH))
        assertFalse(GeminiTtsClient.shortModelLabel(GeminiTtsClient.MODEL_FLASH_LITE) == "Gemini 3.8")
    }

    @Test
    fun `wav parser ignores trailing C2PA JUMBF chunks and decodes valid PCM`() {
        val sampleCount = 2400
        val dataBytes = ByteArray(sampleCount * 2)
        val pcmBuf = ByteBuffer.wrap(dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until sampleCount) {
            pcmBuf.putShort(i * 2, (sin(2.0 * PI * 440.0 * i / 24000.0) * 10000.0).toInt().toShort())
        }
        val c2paPayload = "c2pa_metadata_signature_that_must_never_be_played_as_audio".toByteArray()

        val out = ByteArrayOutputStream()
        fun writeLe32(v: Int) {
            val b = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()
            out.write(b)
        }
        fun writeLe16(v: Int) {
            val b = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(v.toShort()).array()
            out.write(b)
        }

        val riffSize = 4 + (8 + 16) + (8 + dataBytes.size) + (8 + c2paPayload.size + (c2paPayload.size and 1))
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        writeLe32(riffSize)
        out.write("WAVE".toByteArray(Charsets.US_ASCII))
        out.write("fmt ".toByteArray(Charsets.US_ASCII))
        writeLe32(16)
        writeLe16(1) // PCM
        writeLe16(1) // mono
        writeLe32(24000)
        writeLe32(24000 * 2)
        writeLe16(2)
        writeLe16(16)
        out.write("data".toByteArray(Charsets.US_ASCII))
        writeLe32(dataBytes.size)
        out.write(dataBytes)
        out.write("jumb".toByteArray(Charsets.US_ASCII))
        writeLe32(c2paPayload.size)
        out.write(c2paPayload)
        if ((c2paPayload.size and 1) == 1) out.write(0)

        val decoded = PcmAudioDecoder.decodeWavOrPcm(out.toByteArray(), "audio/wav")
        assertEquals(24000, decoded.sampleRate)
        assertEquals(1, decoded.channelCount)
        assertEquals(dataBytes.size, decoded.pcmBytes.size)
    }

    @Test
    fun `pcm polish trims dead silence and applies 15ms cosine edge fades without clipping`() {
        val sampleRate = 24000
        val leadSilence = ShortArray(sampleRate / 2) { 0 } // 500ms dead air
        val tone = ShortArray(sampleRate / 2) { idx ->
            (sin(2.0 * PI * 300.0 * idx / sampleRate) * 4000.0).toInt().toShort()
        }
        val trailSilence = ShortArray(sampleRate / 2) { 0 } // 500ms dead air
        val totalSamples = leadSilence.size + tone.size + trailSilence.size
        val rawBytes = ByteArray(totalSamples * 2)
        val buf = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN)
        var pos = 0
        for (s in leadSilence) buf.putShort(pos++ * 2, s)
        for (s in tone) buf.putShort(pos++ * 2, s)
        for (s in trailSilence) buf.putShort(pos++ * 2, s)

        val polished = GeminiPcmPolish.polish(PcmAudio(rawBytes, sampleRate, 1))
        assertTrue("Expected silence trimming to shrink audio", polished.pcmBytes.size < rawBytes.size)
        val outBuf = ByteBuffer.wrap(polished.pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        val outCount = polished.pcmBytes.size / 2
        assertTrue("First sample should be faded near zero", abs(outBuf.getShort(0).toInt()) < 100)
        assertTrue("Last sample should be faded near zero", abs(outBuf.getShort((outCount - 1) * 2).toInt()) < 100)
    }

    @Test
    fun `gemini adaptive chunker produces gear 1 probe then gear 2 immersion paragraph chunks`() {
        val sentences = (0 until 40).map { pIdx ->
            val words = (1..45).joinToString(" ") { w -> "word${pIdx}_$w" }
            SpeakSentence(
                sentence = words,
                locator = Locator(
                    id = "0-$pIdx-0-$pIdx-${words.length}",
                    chapterIndex = 0,
                    startParagraphIndex = pIdx,
                    startTextOffset = 0,
                    endParagraphIndex = pIdx,
                    endTextOffset = words.length,
                    text = words,
                    progression = 0.0,
                ),
            )
        }

        val (chunks, startChunkIdx) = TtsChunker.buildGeminiAdaptiveChunks(
            sentences = sentences,
            startSentenceIndex = 0,
            probeAlreadyCached = false,
        )
        assertEquals(0, startChunkIdx)
        assertTrue(chunks.size >= 3)
        val probe = chunks.first()
        assertTrue(probe.isProbeChunk)
        val probeWordCount = probe.text.trim().split(Regex("\\s+")).size
        assertTrue("Probe word count $probeWordCount should be compact", probeWordCount in 75..150)

        val second = chunks[1]
        assertFalse(second.isProbeChunk)
        assertTrue(
            "Gear 2 immersion chunk length ${second.text.length} should exceed 2500 chars",
            second.text.length >= 2500,
        )
        assertNotEquals(probe.contentHash, second.contentHash)
    }

    @Test
    fun `preview clip key sanitizes engine and voice uniformly`() {
        val key = TtsVoicePreviewPlayer.clipKey(TTSEngineType.EDGE_TTS, "en-US-AvaMultilingualNeural")
        assertEquals("EDGE_TTS_en-US-AvaMultilingualNeural", key)
    }
}
