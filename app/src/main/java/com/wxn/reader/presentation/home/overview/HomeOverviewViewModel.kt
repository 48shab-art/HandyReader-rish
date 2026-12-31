package com.wxn.reader.presentation.home.overview

import android.app.Application
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wxn.base.bean.Book
import com.wxn.reader.BookApplication
import com.wxn.reader.BuildConfig
import com.wxn.reader.data.model.RecentToggle
import com.wxn.reader.data.source.local.AppPreferencesUtil
import com.wxn.reader.data.source.local.HomeSummaryCache
import com.wxn.reader.data.source.local.UiLabPreferences
import com.wxn.reader.domain.model.ReadingActive
import com.wxn.reader.domain.use_case.home.GetHeroBookUseCase
import com.wxn.reader.domain.use_case.home.GetHomeHeatmapUseCase
import com.wxn.reader.domain.use_case.home.GetRecentBooksUseCase
import com.wxn.reader.presentation.statistics.components.rollingHeatmapStart
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeOverviewViewModel @Inject constructor(
    private val application: Application,
    private val appPreferencesUtil: AppPreferencesUtil,
    private val getHeroBookUseCase: GetHeroBookUseCase,
    private val getRecentBooksUseCase: GetRecentBooksUseCase,
    private val getHomeHeatmapUseCase: GetHomeHeatmapUseCase,
    private val bookOpenPreWarmer: com.wxn.reader.presentation.bookReader.BookOpenPreWarmer,
) : ViewModel() {

    private val cachedSnapshot = HomeSummaryCache.read(application)
    private val initialHero = cachedSnapshot.hero?.toBook()
    private val initialRecent = cachedSnapshot.recent
        .filter { it.id != initialHero?.id }
        .map { it.toBook() }

    // 滚动 52 周窗口的起点(今天零点往前推 364 天)。热力图始终展示最近一年,
    // 跨年时上一年数据不会丢失。复用组件层的共享算法,保证 VM 与组件口径一致。
    private val heatmapStartMillis: Long = rollingHeatmapStart()

    /** 供热力图组件作为单一数据源锚点使用(与下方 SQL 查询同源)。 */
    val heatmapWindowStart: Long get() = heatmapStartMillis

    private val _isInitialLoading = MutableStateFlow(initialHero == null && initialRecent.isEmpty())
    val isInitialLoading: StateFlow<Boolean> = _isInitialLoading.asStateFlow()

    @Volatile
    private var heroLoaded = false

    @Volatile
    private var recentLoaded = false

    @Volatile
    private var lastPreWarmedHeroId: Long = -1L

    init {
        if (_isInitialLoading.value) {
            viewModelScope.launch {
                delay(2000L)
                _isInitialLoading.value = false
            }
        }
    }

    private fun markInitialSectionLoaded(isHero: Boolean) {
        if (isHero) heroLoaded = true else recentLoaded = true
        if (heroLoaded && recentLoaded) {
            if (_isInitialLoading.value) {
                _isInitialLoading.value = false
            }
            if (BookApplication.appStartElapsedMs > 0L) {
                val delta = SystemClock.elapsedRealtime() - BookApplication.appStartElapsedMs
                UiLabPreferences.recordColdStartMs(delta)
                if (BuildConfig.DEBUG) {
                    Log.d("StartupPerf", "HomeOverview first DB sections loaded @ +${delta}ms")
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val dbHeroBook: StateFlow<Book?> = appPreferencesUtil.appPrefsFlow
        .map { it.lastBookId }
        .distinctUntilChanged()
        .flatMapLatest { lastBookId -> getHeroBookUseCase(lastBookId) }
        .onEach { book ->
            markInitialSectionLoaded(isHero = true)
            if (book != null) {
                val liveHero = HomeSummaryCache.liveSnapshot.value?.hero
                if (liveHero == null || liveHero.id == book.id || (book.lastOpened ?: 0L) >= (liveHero.lastOpened ?: 0L)) {
                    HomeSummaryCache.write(application, book, dbRecentBooks.value)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialHero)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val dbRecentBooks: StateFlow<List<Book>> = appPreferencesUtil.appPrefsFlow
        .map { it.recentBooksToggle }
        .distinctUntilChanged()
        .flatMapLatest { toggle -> getRecentBooksUseCase(toggle, limit = 30) }
        .onEach { books ->
            markInitialSectionLoaded(isHero = false)
            if (books.isNotEmpty()) {
                val dbHero = dbHeroBook.value
                val liveHero = HomeSummaryCache.liveSnapshot.value?.hero
                val effectiveHero = when {
                    liveHero == null -> dbHero
                    dbHero == null -> liveHero.toBook()
                    liveHero.id == dbHero.id -> dbHero
                    (liveHero.lastOpened ?: 0L) > (dbHero.lastOpened ?: 0L) -> liveHero.toBook()
                    else -> dbHero
                }
                HomeSummaryCache.write(application, effectiveHero, books)
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialRecent)

    val heroBook: StateFlow<Book?> = combine(
        dbHeroBook,
        HomeSummaryCache.liveSnapshot,
    ) { dbHero, snapshot ->
        val liveHero = snapshot?.hero?.toBook()
        when {
            liveHero == null -> dbHero
            dbHero == null -> liveHero
            // Always prefer fresh Room DB book when IDs match so stale snapshot never resets progress/status
            liveHero.id == dbHero.id -> dbHero
            (liveHero.lastOpened ?: 0L) > (dbHero.lastOpened ?: 0L) -> liveHero
            else -> dbHero
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, initialHero)

    init {
        viewModelScope.launch {
            heroBook
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collect { hero ->
                    if (hero != null && hero.id > 0L && hero.id != lastPreWarmedHeroId) {
                        delay(700L)
                        if (heroBook.value?.id == hero.id && !com.wxn.reader.presentation.bookReader.BookOpenPreWarmer.isReaderActive) {
                            lastPreWarmedHeroId = hero.id
                            bookOpenPreWarmer.preWarm(hero, isHeroBackground = true)
                        }
                    }
                }
        }
    }

    val recentBooks: StateFlow<List<Book>> = combine(
        dbRecentBooks,
        heroBook,
        HomeSummaryCache.liveSnapshot,
    ) { dbRecent, activeHero, snapshot ->
        val heroId = activeHero?.id
        val base = if (dbRecent.isNotEmpty()) dbRecent else snapshot?.recent?.map { it.toBook() }.orEmpty()
        base.filter { it.id != heroId }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, initialRecent)

    @OptIn(ExperimentalCoroutinesApi::class)
    val recentToggle: StateFlow<RecentToggle> = appPreferencesUtil.appPrefsFlow
        .map { it.recentBooksToggle }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RecentToggle.READ)

    val heatmapData: StateFlow<List<ReadingActive>> = getHomeHeatmapUseCase(heatmapStartMillis)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun updateRecentToggle(toggle: RecentToggle) {
        viewModelScope.launch {
            appPreferencesUtil.updateRecentBooksToggle(toggle)
        }
    }
}
