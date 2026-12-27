package com.group6.newstracker.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

private const val SELECT_ARTICLE = """
    SELECT a.*,
        EXISTS(SELECT 1 FROM bookmarks b WHERE b.articleId = a.id) AS isBookmarked,
        EXISTS(SELECT 1 FROM read_marks r WHERE r.articleId = a.id) AS isRead,
        (SELECT n.note FROM bookmarks n WHERE n.articleId = a.id) AS note
    FROM articles a
"""

@Dao
interface NewsDao {

    @Query(
        "$SELECT_ARTICLE JOIN feed_items f ON f.articleId = a.id " +
            "WHERE f.category = :category ORDER BY a.publishedAt DESC",
    )
    fun observeFeed(category: String): Flow<List<ArticleWithFlags>>

    @Query("$SELECT_ARTICLE JOIN bookmarks s ON s.articleId = a.id ORDER BY s.savedAt DESC")
    fun observeBookmarks(): Flow<List<ArticleWithFlags>>

    @Query("$SELECT_ARTICLE WHERE a.id = :id")
    fun observeArticle(id: String): Flow<ArticleWithFlags?>

    @Query(
        "$SELECT_ARTICLE WHERE a.id IN " +
            "(SELECT articleId FROM feed_items WHERE category IN (:categories)) " +
            "AND a.id NOT IN (SELECT articleId FROM read_marks) " +
            "ORDER BY a.publishedAt DESC LIMIT :limit",
    )
    suspend fun getUnread(categories: List<String>, limit: Int): List<ArticleWithFlags>

    @Query("SELECT * FROM feed_state WHERE category = :category")
    fun observeFeedState(category: String): Flow<FeedStateEntity?>

    @Query("SELECT * FROM feed_state WHERE category = :category")
    suspend fun getFeedState(category: String): FeedStateEntity?

    @Query("SELECT COUNT(*) FROM read_marks WHERE readAt >= :since")
    fun observeReadCount(since: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addBookmark(bookmark: BookmarkEntity)

    /** Статью тоже возвращаем: обновление ленты могло уже удалить её, а закладка ссылается на неё ключом. */
    @Transaction
    suspend fun restoreBookmark(article: ArticleEntity, bookmark: BookmarkEntity) {
        upsertArticles(listOf(article))
        addBookmark(bookmark)
    }

    @Query("DELETE FROM bookmarks WHERE articleId = :articleId")
    suspend fun removeBookmark(articleId: String)

    @Query("UPDATE bookmarks SET note = :note WHERE articleId = :articleId")
    suspend fun updateBookmarkNote(articleId: String, note: String)

    /** Отметки статей, которые ещё лежат в базе, остаются: иначе они снова станут непрочитанными. */
    @Query("DELETE FROM read_marks WHERE readAt < :threshold AND articleId NOT IN (SELECT id FROM articles)")
    suspend fun deleteReadMarksBefore(threshold: Long)

    /** Повторное открытие статьи не меняет время первого прочтения. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addReadMark(mark: ReadMarkEntity)

    @Upsert
    suspend fun upsertArticles(articles: List<ArticleEntity>)

    @Insert
    suspend fun insertFeedItems(items: List<FeedItemEntity>)

    @Upsert
    suspend fun upsertFeedState(state: FeedStateEntity)

    @Query("DELETE FROM feed_items WHERE category = :category")
    suspend fun clearFeed(category: String)

    @Query(
        "DELETE FROM articles WHERE id NOT IN (SELECT articleId FROM feed_items) " +
            "AND id NOT IN (SELECT articleId FROM bookmarks)",
    )
    suspend fun deleteUnusedArticles()

    /** Одна транзакция: экран не увидит пустую ленту между удалением и вставкой. */
    @Transaction
    suspend fun replaceFeed(articles: List<ArticleEntity>, state: FeedStateEntity) {
        upsertArticles(articles)
        clearFeed(state.category)
        insertFeedItems(articles.map { FeedItemEntity(state.category, it.id) })
        upsertFeedState(state)
        deleteUnusedArticles()
    }
}
