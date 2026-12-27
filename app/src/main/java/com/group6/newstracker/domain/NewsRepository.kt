package com.group6.newstracker.domain

import java.time.Instant
import kotlinx.coroutines.flow.Flow

/**
 * Договор между слоями: экраны и дайджест знают только этот интерфейс,
 * а не Room и Retrofit.
 */
interface NewsRepository {
    fun observeFeed(category: Category): Flow<List<Article>>
    fun observeLastRefresh(category: Category): Flow<Instant?>
    fun observeBookmarks(): Flow<List<Article>>
    fun observeArticle(id: String): Flow<Article?>
    fun observeReadCount(since: Instant): Flow<Int>

    /** При [force] = false запрос уходит, только если кэш устарел. */
    suspend fun refresh(category: Category, force: Boolean): RefreshResult
    suspend fun setBookmarked(id: String, bookmarked: Boolean)

    /** Отмена удаления: возвращает закладку вместе с заметкой. */
    suspend fun restoreBookmark(article: Article)
    suspend fun setNote(id: String, note: String)
    suspend fun markRead(id: String)
    suspend fun getUnread(categories: Set<Category>, limit: Int): List<Article>
}
