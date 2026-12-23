package com.wxn.reader.data.source.local

import android.content.Context
import com.wxn.base.bean.Book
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
) {
    fun toBook(): Book = Book(
        id = id,
        title = title,
        author = author,
        description = null,
        filePath = filePath,
        fileType = fileType,
        coverImage = coverImage,
        progress = progress,
        scrollIndex = 0,
        scrollOffset = 0,
        lastOpened = lastOpened,
        category = null,
    )

    companion object {
        fun fromBook(book: Book): CachedBookMeta = CachedBookMeta(
            id = book.id,
            title = book.title,
            author = book.author,
            filePath = book.filePath,
            fileType = book.fileType,
            coverImage = book.coverImage,
            progress = book.progress,
            lastOpened = book.lastOpened,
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

    fun read(context: Context): HomeSummarySnapshot {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY_SNAPSHOT, null) ?: return HomeSummarySnapshot()
        return runCatching {
            json.decodeFromString<HomeSummarySnapshot>(raw)
        }.getOrDefault(HomeSummarySnapshot())
    }

    fun write(context: Context, hero: Book?, recent: List<Book>) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val snapshot = HomeSummarySnapshot(
            hero = hero?.let { CachedBookMeta.fromBook(it) },
            recent = recent.take(4).map { CachedBookMeta.fromBook(it) },
        )
        runCatching {
            sp.edit().putString(KEY_SNAPSHOT, json.encodeToString(snapshot)).apply()
        }
    }

    fun recordBookOpenedImmediate(context: Context, openedBook: Book) {
        val now = System.currentTimeMillis()
        val updated = openedBook.copy(lastOpened = now)
        val current = read(context)
        val updatedRecent = buildList {
            add(CachedBookMeta.fromBook(updated))
            current.recent.filter { it.id != updated.id }.take(3).forEach { add(it) }
        }
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val snapshot = HomeSummarySnapshot(
            hero = CachedBookMeta.fromBook(updated),
            recent = updatedRecent,
        )
        runCatching {
            sp.edit().putString(KEY_SNAPSHOT, json.encodeToString(snapshot)).apply()
        }
    }
}
