package com.group6.newstracker.domain

import java.time.Instant

/** Темы ленты. [apiName] — значение параметра category в GNews. */
enum class Category(val apiName: String) {
    TECHNOLOGY("technology"),
    SCIENCE("science"),
    SPORTS("sports"),
}

enum class NewsLanguage(val code: String) {
    RUSSIAN("ru"),
    ENGLISH("en"),
}

data class Article(
    /** Ссылка на статью: она уникальна и поэтому служит идентификатором. */
    val id: String,
    val title: String,
    val description: String,
    val content: String,
    val imageUrl: String?,
    val sourceName: String,
    val publishedAt: Instant,
    val isBookmarked: Boolean = false,
    val isRead: Boolean = false,
    val note: String = "",
)

enum class NewsError {
    NO_INTERNET,
    TIMEOUT,
    API_KEY,
    LIMIT_REACHED,
    SERVER,
    BAD_RESPONSE,
    BAD_REQUEST,
}

class NewsException(val error: NewsError, cause: Throwable? = null) : Exception(error.name, cause)

/** Чем закончилась попытка обновить ленту. */
sealed interface RefreshResult {
    data object Updated : RefreshResult

    /** Кэш ещё свежий, запрос не отправлялся. */
    data object NotNeeded : RefreshResult

    /** Сервер ответил успешно, но статей не прислал. Старый кэш сохранён. */
    data object Empty : RefreshResult

    data class Failed(val error: NewsError) : RefreshResult
}
