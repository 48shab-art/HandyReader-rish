package com.wxn.reader.presentation.settings.viewmodels

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wxn.base.bean.Book
import com.wxn.base.bean.MiniBarThumbnailShape
import com.wxn.base.bean.NowPlayingSheetDefaultMode
import com.wxn.base.bean.PlayerButtonStyle
import com.wxn.base.bean.TTSEngineType
import com.wxn.base.bean.TtsFallbackPolicy
import com.wxn.base.bean.TtsHighlightStyle
import com.wxn.bookread.data.model.preference.TtsPreferences
import com.wxn.bookread.data.source.local.TtsPreferencesUtil
import com.wxn.reader.domain.model.TTSModelData
import com.wxn.reader.domain.repository.BooksRepository
import com.wxn.reader.domain.repository.TTSModelsRepository
import com.wxn.reader.util.tts.EdgeVoiceOption
import com.wxn.reader.util.tts.GeminiKeyHealth
import com.wxn.reader.util.tts.GeminiModelCapacity
import com.wxn.reader.util.tts.GeminiTtsCredentialStore
import com.wxn.reader.util.tts.GeminiVoiceOption
import com.wxn.reader.util.tts.PronunciationRule
import com.wxn.reader.util.tts.TtsChunkCache
import com.wxn.reader.util.tts.TtsTextPreprocessor
import com.wxn.reader.util.tts.TtsVoiceCatalog
import com.wxn.reader.util.tts.TtsVoicePreviewPlayer
import com.wxn.reader.R
import com.wxn.reader.util.tts.offline.AudiobookExporter
import com.wxn.reader.util.tts.offline.OfflineDownloadedBookSummary
import com.wxn.reader.util.tts.offline.OfflineTtsDownloadManager
import com.wxn.reader.util.tts.offline.OfflineTtsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class DownloadedAudioBookItem(
    val bookId: Long,
    val book: Book?,
    val summary: OfflineDownloadedBookSummary,
)

@HiltViewModel
class AudioPlayerSettingsViewModel @Inject constructor(
    private val ttsPreferencesUtil: TtsPreferencesUtil,
    private val geminiCredentialStore: GeminiTtsCredentialStore,
    private val offlineDownloadManager: OfflineTtsDownloadManager,
    private val offlineTtsRepository: OfflineTtsRepository,
    private val chunkCache: TtsChunkCache,
    private val booksRepository: BooksRepository,
    private val ttsModelsRepository: TTSModelsRepository,
    private val voicePreviewPlayer: TtsVoicePreviewPlayer,
    application: Application,
) : AndroidViewModel(application) {

    val ttsPreferences: StateFlow<TtsPreferences?> = ttsPreferencesUtil.ttsPreferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val geminiApiKey: StateFlow<String> = geminiCredentialStore.apiKeyFlow
    val geminiApiKeys: StateFlow<List<String>> = geminiCredentialStore.apiKeysFlow
    val geminiKeyHealth: StateFlow<Map<String, GeminiKeyHealth>> =
        geminiCredentialStore.keyHealthFlow
    val geminiBucketHealth: StateFlow<Map<Pair<String, String>, GeminiKeyHealth>> =
        geminiCredentialStore.bucketHealthFlow
    val geminiModelCapacity: StateFlow<Map<String, GeminiModelCapacity>> =
        geminiCredentialStore.modelCapacityFlow
    val activeLiveGeminiModel: StateFlow<String> = geminiCredentialStore.activeLiveModelFlow

    fun refreshGeminiKeyHealth() {
        geminiCredentialStore.refreshKeyHealth()
    }

    val regionalGeminiVoices: StateFlow<List<GeminiVoiceOption>> = TtsVoiceCatalog.regionalGeminiVoicesFlow
    val playingPreviewVoiceId: StateFlow<String?> = voicePreviewPlayer.playingVoiceId
    val loadingPreviewVoiceId: StateFlow<String?> = voicePreviewPlayer.loadingVoiceId
    val previewError: StateFlow<String?> = voicePreviewPlayer.previewError
    val availablePreviewKeys: StateFlow<Set<String>> = voicePreviewPlayer.availablePreviewKeys
    val downloadedVoiceTags: StateFlow<Set<String>> = offlineTtsRepository.observeDownloadedVoiceTags(-1L)
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())
    val downloadedOfflineModels: StateFlow<List<TTSModelData>> = ttsModelsRepository.getDownloadedModels()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unpinnedCacheSizeBytes: StateFlow<Long> = offlineTtsRepository.observeUnpinnedCacheSizeBytes()
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    private val _rebuildingChapters = kotlinx.coroutines.flow.MutableStateFlow<Map<Pair<Long, Int>, Float?>>(emptyMap())
    val rebuildingChapters: StateFlow<Map<Pair<Long, Int>, Float?>> = _rebuildingChapters

    val downloadedAudioBooks: StateFlow<List<DownloadedAudioBookItem>> = combine(
        offlineDownloadManager.observeAllDownloadedBooks(),
        booksRepository.getAllBooks(),
    ) { summaries, allBooks ->
        val bookMap = allBooks.associateBy { it.id }
        summaries.map { summary ->
            DownloadedAudioBookItem(
                bookId = summary.bookId,
                book = bookMap[summary.bookId],
                summary = summary,
            )
        }
    }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun updatePrefs(transform: (TtsPreferences) -> TtsPreferences) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = ttsPreferences.value
                ?: ttsPreferencesUtil.ttsPreferencesFlow.firstOrNull()
                ?: TtsPreferencesUtil.defaultPreferences
            ttsPreferencesUtil.updatePreferences(transform(current))
        }
    }

    fun updateEngineType(engineType: TTSEngineType) {
        updatePrefs { it.copy(ttsEngineType = engineType) }
    }

    fun saveGeminiApiKey(key: String) {
        geminiCredentialStore.saveApiKey(key)
        refreshGeminiVoices(force = true)
    }

    fun addGeminiApiKey(key: String): Boolean {
        val added = geminiCredentialStore.addApiKey(key)
        if (added) {
            refreshGeminiVoices(force = true)
        }
        return added
    }

    fun removeGeminiApiKey(key: String) {
        geminiCredentialStore.removeApiKey(key)
    }

    fun refreshGeminiVoices(force: Boolean = false) {
        val key = geminiCredentialStore.getApiKey()
        viewModelScope.launch(Dispatchers.IO) {
            TtsVoiceCatalog.refreshAvailableGeminiVoices(key, force = force)
        }
    }

    fun toggleGeminiVoicePreview(voice: GeminiVoiceOption, model: String, stylePrompt: String) {
        voicePreviewPlayer.toggleGeminiPreview(voice, model, stylePrompt)
    }

    fun toggleEdgeVoicePreview(voice: EdgeVoiceOption) {
        voicePreviewPlayer.toggleEdgePreview(voice)
    }

    fun toggleOfflineNeuralPreview(modelName: String, speakerId: Int) {
        voicePreviewPlayer.toggleOfflineNeuralPreview(modelName, speakerId)
    }

    fun selectOfflineNeuralModel(modelName: String) {
        updatePrefs { it.copy(selectedTTSModel = modelName, selectedSpeaker = 0) }
    }

    fun selectOfflineNeuralSpeaker(speakerId: Int) {
        updatePrefs { it.copy(selectedSpeaker = speakerId) }
    }

    fun clearPreviewError() {
        voicePreviewPlayer.clearError()
    }

    fun updateGeminiModel(model: String) {
        updatePrefs { it.copy(geminiModel = model) }
    }

    fun updateGeminiVoice(voice: String) {
        updatePrefs { it.copy(geminiVoice = voice) }
    }

    fun updateGeminiStylePrompt(prompt: String) {
        updatePrefs { it.copy(geminiStylePrompt = prompt) }
    }

    fun updateEdgeVoice(shortName: String) {
        updatePrefs { it.copy(edgeVoice = shortName) }
    }

    fun updateFallbackPolicy(policy: TtsFallbackPolicy) {
        updatePrefs { it.copy(fallbackPolicy = policy) }
    }

    fun updateDualVoiceHindiDialogue(enabled: Boolean) {
        updatePrefs { it.copy(dualVoiceHindiDialogue = enabled) }
    }

    fun updateHindiDialogueVoice(voiceId: String) {
        updatePrefs { it.copy(hindiDialogueVoice = voiceId) }
    }

    fun updatePlayerButtonStyle(style: PlayerButtonStyle) {
        updatePrefs { it.copy(playerButtonStyle = style) }
    }

    fun updateHighlightStyle(style: TtsHighlightStyle) {
        updatePrefs { it.copy(highlightStyle = style) }
    }

    fun updateLiveWordHighlightEnabled(enabled: Boolean) {
        updatePrefs { it.copy(liveWordHighlightEnabled = enabled) }
    }

    fun updateMiniBarThumbnailShape(shape: MiniBarThumbnailShape) {
        updatePrefs { it.copy(miniBarThumbnailShape = shape) }
    }

    fun updateMiniBarSpinEnabled(enabled: Boolean) {
        updatePrefs { it.copy(miniBarSpinEnabled = enabled) }
    }

    fun updateMiniBarControlStyle(style: String) {
        updatePrefs { it.copy(miniBarControlStyle = style) }
    }

    fun updateNowPlayingSheetDefaultMode(mode: NowPlayingSheetDefaultMode) {
        updatePrefs { it.copy(nowPlayingSheetDefaultMode = mode) }
    }

    fun updateAutoGenerateEditorialCovers(enabled: Boolean) {
        updatePrefs { it.copy(autoGenerateEditorialCovers = enabled) }
    }

    fun updateAudioPoolMaxMb(maxMb: Int) {
        val safeMb = maxMb.coerceAtLeast(0)
        updatePrefs { it.copy(audioPoolMaxMb = safeMb) }
        if (safeMb > 0) {
            viewModelScope.launch(Dispatchers.IO) {
                chunkCache.trimUnpinnedToMaxSize(safeMb.toLong() * 1024L * 1024L)
            }
        }
    }

    fun updateDevanagariHinglishAudio(enabled: Boolean) {
        updatePrefs { it.copy(devanagariHinglishAudio = enabled) }
    }

    fun updateStudioVoicePolish(enabled: Boolean) {
        updatePrefs { it.copy(studioVoicePolish = enabled) }
    }

    fun updateAutoScrollWithNarration(enabled: Boolean) {
        updatePrefs { it.copy(autoScrollWithNarration = enabled) }
    }

    fun updateHighlightSyncOffsetSec(offsetSec: Float) {
        val clamped = (kotlin.math.round(offsetSec * 10f) / 10f).coerceIn(-2.0f, 2.0f)
        updatePrefs { it.copy(highlightSyncOffsetSec = clamped) }
    }

    fun addPronunciationRule(bookSpelling: String, spokenSpelling: String) {
        val book = bookSpelling.trim()
        val spoken = spokenSpelling.trim()
        if (book.isEmpty() || spoken.isEmpty()) return
        updatePrefs { prefs ->
            val current = TtsTextPreprocessor.parsePronunciations(prefs.customPronunciationsJson)
                .filterNot { it.bookSpelling.equals(book, ignoreCase = true) }
            val updated = current + PronunciationRule(book, spoken)
            prefs.copy(customPronunciationsJson = TtsTextPreprocessor.serializePronunciations(updated))
        }
    }

    fun removePronunciationRule(rule: PronunciationRule) {
        updatePrefs { prefs ->
            val updated = TtsTextPreprocessor.parsePronunciations(prefs.customPronunciationsJson)
                .filterNot { it.bookSpelling == rule.bookSpelling && it.spokenSpelling == rule.spokenSpelling }
            prefs.copy(customPronunciationsJson = TtsTextPreprocessor.serializePronunciations(updated))
        }
    }

    fun deleteOfflineChapter(
        bookId: Long,
        chapterIndex: Int,
        engine: String? = null,
        voice: String? = null,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            offlineDownloadManager.deleteChapter(bookId, chapterIndex, engine, voice)
        }
    }

    fun rebuildOfflineChapter(
        bookId: Long,
        chapterIndex: Int,
        engine: String? = null,
        voice: String? = null,
    ) {
        val key = bookId to chapterIndex
        if (_rebuildingChapters.value.containsKey(key)) return
        _rebuildingChapters.value = _rebuildingChapters.value + (key to null)
        viewModelScope.launch(Dispatchers.IO) {
            val engineType = engine?.let { raw ->
                TTSEngineType.entries.firstOrNull { it.name == raw }
            } ?: ttsPreferencesUtil.ttsPreferencesFlow.firstOrNull()?.ttsEngineType
                ?: TTSEngineType.EDGE_TTS
            offlineDownloadManager.rebuildChapter(bookId, chapterIndex, engineType, voice)
            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(
                    getApplication(),
                    getApplication<Application>().getString(R.string.tts_rebuild_chapter_started),
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            }
            var sawActive = false
            offlineDownloadManager.observeBookStatus(bookId).collect { statusMap ->
                val state = statusMap[chapterIndex]
                when (state) {
                    is com.wxn.reader.util.tts.offline.OfflineChapterDownloadState.Queued -> {
                        sawActive = true
                        _rebuildingChapters.value = _rebuildingChapters.value + (key to null)
                    }
                    is com.wxn.reader.util.tts.offline.OfflineChapterDownloadState.Downloading -> {
                        sawActive = true
                        _rebuildingChapters.value = _rebuildingChapters.value + (key to state.progress)
                    }
                    is com.wxn.reader.util.tts.offline.OfflineChapterDownloadState.Downloaded -> {
                        if (sawActive) {
                            _rebuildingChapters.value = _rebuildingChapters.value - key
                            withContext(Dispatchers.Main) {
                                android.widget.Toast.makeText(
                                    getApplication(),
                                    getApplication<Application>().getString(R.string.tts_rebuild_chapter_done),
                                    android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            }
                            throw kotlinx.coroutines.CancellationException("Rebuild completed")
                        }
                    }
                    is com.wxn.reader.util.tts.offline.OfflineChapterDownloadState.Failed -> {
                        _rebuildingChapters.value = _rebuildingChapters.value - key
                        withContext(Dispatchers.Main) {
                            android.widget.Toast.makeText(
                                getApplication(),
                                getApplication<Application>().getString(
                                    R.string.tts_rebuild_chapter_failed,
                                    state.errorMessage,
                                ),
                                android.widget.Toast.LENGTH_LONG,
                            ).show()
                        }
                        throw kotlinx.coroutines.CancellationException("Rebuild failed")
                    }
                    else -> Unit
                }
            }
        }
    }

    fun exportOfflineChapterAudiobook(
        bookId: Long,
        chapterIndex: Int,
        bookTitle: String,
        bookAuthor: String,
        chapterTitle: String,
        engine: String? = null,
        voice: String? = null,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            withContext(Dispatchers.Main) {
                android.widget.Toast.makeText(
                    getApplication(),
                    getApplication<Application>().getString(R.string.tts_exporting_audiobook),
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
            }
            val result = AudiobookExporter.exportChapter(
                context = getApplication(),
                offlineRepo = offlineTtsRepository,
                bookId = bookId,
                chapterIndex = chapterIndex,
                bookTitle = bookTitle,
                bookAuthor = bookAuthor,
                chapterTitle = chapterTitle,
                engine = engine,
                voice = voice,
            )
            withContext(Dispatchers.Main) {
                val app = getApplication<Application>()
                val msg = result.fold(
                    onSuccess = { exported ->
                        app.getString(R.string.tts_export_audiobook_success, exported.audioFileName)
                    },
                    onFailure = { err ->
                        app.getString(R.string.tts_export_audiobook_failed, err.message ?: "Unknown error")
                    },
                )
                android.widget.Toast.makeText(app, msg, android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    fun clearUnpinnedAutoCache() {
        viewModelScope.launch(Dispatchers.IO) {
            offlineTtsRepository.clearUnpinnedCache()
        }
    }

    fun deleteOfflineBook(bookId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            offlineDownloadManager.deleteBook(bookId)
        }
    }

    fun clearAllOfflineAudio() {
        viewModelScope.launch(Dispatchers.IO) {
            offlineDownloadManager.deleteAll()
        }
    }

    override fun onCleared() {
        super.onCleared()
        voicePreviewPlayer.stop()
    }
}
