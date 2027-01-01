package com.wxn.reader.data.source.local

import android.content.Context
import com.wxn.base.bean.Book
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class CachedBookMeta(
    val id: Long,
    val title: String,
    val author: String,
    val filePath: String,
    val fileType: String,
    val coverImage: String?,
    val progress: Float,
    val lastOpened: Long?,
    val scrollIndex: Int = 0,
    val scrollOffset: Int = 0,
) {
    fun toBook(): Book = Book(
        id = id,
        title = title,
        author = author,
        description = null,
        filePath = filePath,
        fileType = fileType,
        coverImage = coverImage,
        progress = sanitizePercent(progress),
        scrollIndex = scrollIndex,
        scrollOffset = scrollOffset,
        lastOpened = lastOpened,
        category = null,
    )

    companion object {
        private fun sanitizePercent(raw: Float): Float =
            if (raw.isFinite()) raw.coerceIn(0f, 100f) else 0f

        fun fromBook(book: Book): CachedBookMeta = CachedBookMeta(
            id = book.id,
            title = book.title,
            author = book.author,
            filePath = book.filePath,
            fileType = book.fileType,
            coverImage = book.coverImage,
            progress = sanitizePercent(book.progress),
            lastOpened = book.lastOpened,
            scrollIndex = book.scrollIndex,
            scrollOffset = book.scrollOffset,
        )
    }
}

@Serializable
data class HomeSummarySnapshot(
    val hero: CachedBookMeta? = null,
    val recent: List<CachedBookMeta> = emptyList(),
)

/**
 * Lightweight SharedPreferences snapshot of the Hero book and top 4 recent books
 * so Home paints real tappable books on Frame 1 with zero 2-second blank wait.
 */
object HomeSummaryCache {
    private const val PREFS_NAME = "home_summary_cache"
    private const val KEY_SNAPSHOT = "snapshot_json"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _liveSnapshot = MutableStateFlow<HomeSummarySnapshot?>(null)
    val liveSnapshot: StateFlow<HomeSummarySnapshot?> = _liveSnapshot.asStateFlow()

    private fun sanitizePercent(raw: Float): Float =
        if (raw.isFinite()) raw.coerceIn(0f, 100f) else 0f

    fun read(context: Context): HomeSummarySnapshot {
        _liveSnapshot.value?.let { return it }
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY_SNAPSHOT, null) ?: return HomeSummarySnapshot()
        return runCatching {
            json.decodeFromString<HomeSummarySnapshot>(raw)
        }.getOrDefault(HomeSummarySnapshot())
    }

    fun write(context: Context, hero: Book?, recent: List<Book>) {
        val heroId = hero?.id
        val dedupedRecent = recent.filter { it.id != heroId }.take(4).map { CachedBookMeta.fromBook(it) }
        val snapshot = HomeSummarySnapshot(
            hero = hero?.let { CachedBookMeta.fromBook(it) },
            recent = dedupedRecent,
        )
        _liveSnapshot.value = snapshot
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        runCatching {
            sp.edit().putString(KEY_SNAPSHOT, json.encodeToString(snapshot)).apply()
        }
    }

    fun recordBookOpenedImmediate(
        context: Context,
        openedBook: Book,
        timestampMs: Long = System.currentTimeMillis(),
    ) {
        val now = timestampMs
        val current = read(context)
        val prevHero = current.hero
        val knownSameBook = when {
            prevHero?.id == openedBook.id -> prevHero
            else -> current.recent.firstOrNull { it.id == openedBook.id }
        }
        val incomingProgress = sanitizePercent(openedBook.progress)
        val knownProgress = knownSameBook?.let { sanitizePercent(it.progress) } ?: 0f
        val shouldFallbackToKnown = knownSameBook != null &&
            incomingProgress <= 0f &&
            knownProgress > 0f &&
            openedBook.scrollIndex <= 0 &&
            openedBook.scrollOffset <= 0
        val safeProgress = if (shouldFallbackToKnown) knownProgress else incomingProgress
        val safeScrollIndex = if (shouldFallbackToKnown) {
            maxOf(openedBook.scrollIndex, knownSameBook!!.scrollIndex)
        } else {
            openedBook.scrollIndex
        }
        val safeScrollOffset = if (shouldFallbackToKnown) {
            if (safeScrollIndex == knownSameBook!!.scrollIndex) knownSameBook.scrollOffset else openedBook.scrollOffset
        } else {
            openedBook.scrollOffset
        }
        val updated = openedBook.copy(
            lastOpened = now,
            progress = safeProgress,
            scrollIndex = safeScrollIndex,
            scrollOffset = safeScrollOffset,
        )
        val updatedRecent = buildList {
            if (prevHero != null && prevHero.id != updated.id) {
                add(prevHero)
            }
            current.recent.forEach { entry ->
                if (entry.id != updated.id && none { it.id == entry.id }) {
                    add(entry)
                }
            }
        }.take(4)
        val snapshot = HomeSummarySnapshot(
            hero = CachedBookMeta.fromBook(updated),
            recent = updatedRecent,
        )
        _liveSnapshot.value = snapshot
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        runCatching {
            sp.edit().putString(KEY_SNAPSHOT, json.encodeToString(snapshot)).apply()
        }
    }

    fun updateBookMetadata(context: Context, updatedBook: Book) {
        val current = read(context)
        val patch: (CachedBookMeta) -> CachedBookMeta = { entry ->
            if (entry.id == updatedBook.id) {
                entry.copy(
                    title = updatedBook.title,
                    author = updatedBook.author,
                    coverImage = updatedBook.coverImage,
                    fileType = updatedBook.fileType,
                    filePath = updatedBook.filePath,
                )
            } else {
                entry
            }
        }
        val newHero = current.hero?.let(patch)
        val newRecent = current.recent.map(patch)
        if (newHero == current.hero && newRecent == current.recent) return
        val snapshot = HomeSummarySnapshot(hero = newHero, recent = newRecent)
        _liveSnapshot.value = snapshot
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        runCatching {
            sp.edit().putString(KEY_SNAPSHOT, json.encodeToString(snapshot)).apply()
        }
    }
}
