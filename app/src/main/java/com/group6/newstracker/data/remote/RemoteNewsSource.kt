package com.group6.newstracker.data.remote

import com.group6.newstracker.domain.Article
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsError
import com.group6.newstracker.domain.NewsException
import com.group6.newstracker.domain.NewsLanguage
import java.io.IOException
import java.io.InterruptedIOException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException

interface RemoteNewsSource {
    /** @throws NewsException при любой ошибке сети или сервера. */
    suspend fun topHeadlines(category: Category, language: NewsLanguage): List<Article>
}

class GNewsRemoteSource(
    private val api: GNewsApi,
    private val hasApiKey: Boolean,
) : RemoteNewsSource {

    override suspend fun topHeadlines(category: Category, language: NewsLanguage): List<Article> {
        if (!hasApiKey) throw NewsException(NewsError.API_KEY)
        return try {
            api.topHeadlines(category.apiName, language.code, MAX_ARTICLES)
                .articles.orEmpty()
                .mapNotNull { it.toDomainOrNull() }
                .distinctBy { it.id }
        } catch (e: HttpException) {
            throw NewsException(e.code().toNewsError(), e)
        } catch (e: InterruptedIOException) {
            // Сюда попадает и SocketTimeoutException: это его подкласс.
            throw NewsException(NewsError.TIMEOUT, e)
        } catch (e: IOException) {
            throw NewsException(NewsError.NO_INTERNET, e)
        } catch (e: SerializationException) {
            throw NewsException(NewsError.BAD_RESPONSE, e)
        }
    }

    private fun Int.toNewsError() = when (this) {
        401 -> NewsError.API_KEY
        403, 429 -> NewsError.LIMIT_REACHED
        in 500..599 -> NewsError.SERVER
        else -> NewsError.BAD_RESPONSE
    }

    private companion object {
        /** Больше 10 статей за запрос бесплатный тариф не отдаёт. */
        const val MAX_ARTICLES = 10
    }
}
