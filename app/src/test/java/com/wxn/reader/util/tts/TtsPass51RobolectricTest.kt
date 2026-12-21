package com.wxn.reader.util.tts

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.wxn.base.bean.TTSEngineType
import com.wxn.reader.util.tts.offline.TtsDownloadPriorityCoordinator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TtsPass51RobolectricTest {

    private fun context(): Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `per book voice store isolates last used engine model and voice per book`() {
        val store = PerBookVoiceStore(context())
        store.save(
            BookVoiceMemory(
                bookId = 101L,
                engineType = TTSEngineType.GEMINI,
                geminiModel = GeminiTtsClient.MODEL_FLASH_LITE,
                geminiVoice = "Sulafat",
                edgeVoice = "en-US-AvaMultilingualNeural",
            )
        )
        store.save(
            BookVoiceMemory(
                bookId = 202L,
                engineType = TTSEngineType.EDGE_TTS,
                geminiModel = GeminiTtsClient.MODEL_FLASH,
                geminiVoice = "Kore",
                edgeVoice = "en-IN-NeerjaNeural",
            )
        )

        val m1 = store.get(101L)
        val m2 = store.get(202L)
        assertNotNull(m1)
        assertNotNull(m2)
        assertEquals(TTSEngineType.GEMINI, m1!!.engineType)
        assertEquals("Sulafat", m1.geminiVoice)
        assertEquals(TTSEngineType.EDGE_TTS, m2!!.engineType)
        assertEquals("en-IN-NeerjaNeural", m2.edgeVoice)
    }

    @Test
    fun `chunk cache uses strict engine_model_voice folder isolation and protects voice_previews`() {
        val ctx = context()
        val cache = TtsChunkCache(ctx)
        val geminiPool = cache.poolDirFor(
            bookId = 7L,
            chapterIndex = 3,
            engine = TTSEngineType.GEMINI.name,
            model = GeminiTtsClient.MODEL_FLASH_LITE,
            voice = "Sulafat",
        )
        val edgePool = cache.poolDirFor(
            bookId = 7L,
            chapterIndex = 3,
            engine = TTSEngineType.EDGE_TTS.name,
            model = "default",
            voice = "en-US-AvaMultilingualNeural",
        )
        assertFalse(geminiPool.absolutePath == edgePool.absolutePath)
        assertTrue(geminiPool.name.contains("GEMINI_gemini-3.8-flash-lite-tts_Sulafat"))
        assertTrue(edgePool.name.contains("EDGE_TTS_default_en-US-AvaMultilingualNeural"))

        val protectedPreview = File(ctx.filesDir, "${TtsVoicePreviewPlayer.VOICE_PREVIEWS_DIR}/GEMINI_Sulafat.wav").apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(128) { 1 })
        }
        cache.clearUnpinnedAll()
        assertTrue("voice_previews must stay untouched by Clear Auto-Cache", protectedPreview.exists())
    }

    @Test
    fun `credential store tracks 2-bucket single-key and 6-bucket 3-key health cleanly`() {
        val store = GeminiTtsCredentialStore(context())
        store.saveApiKey("AIzaTestSingleKey")
        store.refreshKeyHealth()
        val capLite = store.modelCapacityFlow.value[GeminiTtsClient.MODEL_FLASH_LITE]
        val capFlash = store.modelCapacityFlow.value[GeminiTtsClient.MODEL_FLASH]
        assertNotNull(capLite)
        assertNotNull(capFlash)
        assertEquals(1, capLite!!.totalKeyCount)
        assertEquals(1, capFlash!!.totalKeyCount)

        store.recordBucketRateLimit(
            apiKey = "AIzaTestSingleKey",
            model = GeminiTtsClient.MODEL_FLASH_LITE,
            cooldownUntilMs = Long.MAX_VALUE,
            isDailyCap = true,
        )
        val afterCapLite = store.modelCapacityFlow.value[GeminiTtsClient.MODEL_FLASH_LITE]!!
        val afterCapFlash = store.modelCapacityFlow.value[GeminiTtsClient.MODEL_FLASH]!!
        assertTrue(afterCapLite.isCapHit)
        assertFalse("2nd bucket (Flash) should stay ready when Flash-Lite hits cap", afterCapFlash.isCapHit)

        assertTrue(store.addApiKey("AIzaTestKeyTwo"))
        assertTrue(store.addApiKey("AIzaTestKeyThree"))
        assertEquals(6, store.bucketHealthFlow.value.size)
    }

    @Test
    fun `priority 0 live playback preempts background downloads`() {
        val coordinator = TtsDownloadPriorityCoordinator(context())
        assertFalse(coordinator.isLivePriorityActive.value)
        coordinator.beginLivePlayback()
        assertTrue(coordinator.isLivePriorityActive.value)
        coordinator.endLivePlayback()
        assertFalse(coordinator.isLivePriorityActive.value)
    }
}
