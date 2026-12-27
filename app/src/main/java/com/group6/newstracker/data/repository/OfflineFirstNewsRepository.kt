package com.group6.newstracker.data.repository

import com.group6.newstracker.data.local.BookmarkEntity
import com.group6.newstracker.data.local.FeedStateEntity
import com.group6.newstracker.data.local.NewsDao
import com.group6.newstracker.data.local.ReadMarkEntity
import com.group6.newstracker.data.local.toDomain
import com.group6.newstracker.data.local.toEntity
import com.group6.newstracker.data.remote.RemoteNewsSource
import com.group6.newstracker.domain.Article
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsException
import com.group6.newstracker.domain.NewsLanguage
import com.group6.newstracker.domain.NewsRepository
import com.group6.newstracker.domain.RefreshResult
import java.time.Clock
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Offline-first: экраны всегда читают Room, а сеть только пополняет базу.
 * Поэтому при ошибке сети сохранённые статьи остаются на экране.
 */
class OfflineFirstNewsRepository(
    private val remote: RemoteNewsSource,
    private val dao: NewsDao,
    private val currentLanguage: suspend () -> NewsLanguage,
    private val clock: Clock = Clock.systemUTC(),
) : NewsRepository {

    override fun observeFeed(category: Category): Flow<List<Article>> =
        dao.observeFeed(category.name).map { list -> list.map { it.toDomain() } }

    override fun observeLastRefresh(category: Category): Flow<Instant?> =
        dao.observeFeedState(category.name).map { state ->
            state?.let { Instant.ofEpochMilli(it.refreshedAt) }
        }

    override fun observeBookmarks(): Flow<List<Article>> =
        dao.observeBookmarks().map { list -> list.map { it.toDomain() } }

    override fun observeArticle(id: String): Flow<Article?> =
        dao.observeArticle(id).map { it?.toDomain() }

    override fun observeReadCount(since: Instant): Flow<Int> =
        dao.observeReadCount(since.toEpochMilli())

    override suspend fun refresh(category: Category, force: Boolean): RefreshResult {
        dao.deleteReadMarksBefore(clock.millis() - READ_MARK_LIFETIME.toMillis())
        val language = currentLanguage()
        if (!force && isFresh(category, language)) return RefreshResult.NotNeeded

        val articles = try {
            remote.topHeadlines(category, language)
        } catch (e: NewsException) {
            return RefreshResult.Failed(e.error)
        }
        if (articles.isEmpty()) return RefreshResult.Empty

        dao.replaceFeed(
            articles = articles.map { it.toEntity() },
            state = FeedStateEntity(category.name, clock.millis(), language.code),
        )
        return RefreshResult.Updated
    }

    override suspend fun setBookmarked(id: String, bookmarked: Boolean) {
        if (bookmarked) dao.addBookmark(BookmarkEntity(id, clock.millis())) else dao.removeBookmark(id)
    }

    override suspend fun restoreBookmark(article: Article) =
        dao.restoreBookmark(article.toEntity(), BookmarkEntity(article.id, clock.millis(), article.note))

    override suspend fun setNote(id: String, note: String) =
        dao.updateBookmarkNote(id, note.trim())

    override suspend fun markRead(id: String) = dao.addReadMark(ReadMarkEntity(id, clock.millis()))

    override suspend fun getUnread(categories: Set<Category>, limit: Int): List<Article> =
        dao.getUnread(categories.map { it.name }, limit).map { it.toDomain() }

    private suspend fun isFresh(category: Category, language: NewsLanguage): Boolean {
        val state = dao.getFeedState(category.name) ?: return false
        val age = clock.millis() - state.refreshedAt
        return state.language == language.code && age in 0 until CACHE_LIFETIME.toMillis()
    }

    companion object {
        /** Бережёт дневной лимит API: переключение тем не тратит лишние запросы. */
        val CACHE_LIFETIME: Duration = Duration.ofMinutes(30)
        val READ_MARK_LIFETIME: Duration = Duration.ofDays(30)
    }
}
