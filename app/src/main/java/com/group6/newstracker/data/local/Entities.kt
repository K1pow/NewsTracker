package com.group6.newstracker.data.local

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.group6.newstracker.domain.Article
import java.time.Instant

@Entity(tableName = "articles")
data class ArticleEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val content: String,
    val imageUrl: String?,
    val sourceName: String,
    val publishedAt: Long,
)

/** Связь «тема — статья»: одна статья может попасть сразу в несколько тем. */
@Entity(
    tableName = "feed_items",
    primaryKeys = ["category", "articleId"],
    foreignKeys = [
        ForeignKey(
            entity = ArticleEntity::class,
            parentColumns = ["id"],
            childColumns = ["articleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("articleId")],
)
data class FeedItemEntity(
    val category: String,
    val articleId: String,
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = ArticleEntity::class,
            parentColumns = ["id"],
            childColumns = ["articleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class BookmarkEntity(
    @PrimaryKey val articleId: String,
    val savedAt: Long,
    @ColumnInfo(defaultValue = "''") val note: String = "",
)

/** Без внешнего ключа: счётчик прочитанного не должен уменьшаться при очистке кэша. */
@Entity(tableName = "read_marks")
data class ReadMarkEntity(
    @PrimaryKey val articleId: String,
    val readAt: Long,
)

/** Когда и на каком языке тема обновлялась в последний раз. */
@Entity(tableName = "feed_state")
data class FeedStateEntity(
    @PrimaryKey val category: String,
    val refreshedAt: Long,
    val language: String,
)

data class ArticleWithFlags(
    @Embedded val article: ArticleEntity,
    val isBookmarked: Boolean,
    val isRead: Boolean,
    val note: String?,
)

fun ArticleWithFlags.toDomain() = Article(
    id = article.id,
    title = article.title,
    description = article.description,
    content = article.content,
    imageUrl = article.imageUrl,
    sourceName = article.sourceName,
    publishedAt = Instant.ofEpochMilli(article.publishedAt),
    isBookmarked = isBookmarked,
    isRead = isRead,
    note = note.orEmpty(),
)

fun Article.toEntity() = ArticleEntity(
    id = id,
    title = title,
    description = description,
    content = content,
    imageUrl = imageUrl,
    sourceName = sourceName,
    publishedAt = publishedAt.toEpochMilli(),
)
