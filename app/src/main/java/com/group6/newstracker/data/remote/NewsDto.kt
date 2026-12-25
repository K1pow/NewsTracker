package com.group6.newstracker.data.remote

import com.group6.newstracker.domain.Article
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import kotlinx.serialization.Serializable

/** Поля необязательные: сервер может прислать null или пропустить поле. */
@Serializable
data class NewsResponseDto(
    val articles: List<ArticleDto>? = null,
)

@Serializable
data class ArticleDto(
    val title: String? = null,
    val description: String? = null,
    val content: String? = null,
    val url: String? = null,
    val image: String? = null,
    val publishedAt: String? = null,
    val source: SourceDto? = null,
)

@Serializable
data class SourceDto(val name: String? = null)

/** Возвращает null, если у статьи нет заголовка, веб-ссылки или даты: показать её нельзя. */
fun ArticleDto.toDomainOrNull(): Article? {
    val link = url?.trim()?.takeIf { it.isWebLink() } ?: return null
    val headline = title?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val date = publishedAt?.toInstantOrNull() ?: return null
    return Article(
        id = link,
        title = headline,
        description = description.orEmpty().trim(),
        content = content.orEmpty().trim(),
        imageUrl = image?.trim()?.takeIf { it.isWebLink() },
        sourceName = source?.name.orEmpty().trim(),
        publishedAt = date,
    )
}

private fun String.isWebLink() =
    startsWith("https://", ignoreCase = true) || startsWith("http://", ignoreCase = true)

private fun String.toInstantOrNull(): Instant? = try {
    OffsetDateTime.parse(this).toInstant()
} catch (_: DateTimeParseException) {
    null
}
