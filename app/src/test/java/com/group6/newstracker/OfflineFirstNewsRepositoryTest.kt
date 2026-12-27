package com.group6.newstracker

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.group6.newstracker.data.local.NewsDatabase
import com.group6.newstracker.data.remote.RemoteNewsSource
import com.group6.newstracker.data.repository.OfflineFirstNewsRepository
import com.group6.newstracker.domain.Article
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsError
import com.group6.newstracker.domain.NewsException
import com.group6.newstracker.domain.NewsLanguage
import com.group6.newstracker.domain.RefreshResult
import java.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Проверяет репозиторий вместе с настоящей базой Room в памяти. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class OfflineFirstNewsRepositoryTest {

    private class FakeRemote : RemoteNewsSource {
        var articles = emptyList<Article>()
        var error: NewsError? = null
        var calls = 0

        override suspend fun topHeadlines(category: Category, language: NewsLanguage): List<Article> {
            calls++
            error?.let { throw NewsException(it) }
            return articles
        }
    }

    private val remote = FakeRemote()
    private val clock = MutableClock()
    private var language = NewsLanguage.RUSSIAN
    private lateinit var database: NewsDatabase
    private lateinit var repository: OfflineFirstNewsRepository

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            NewsDatabase::class.java,
        ).build()
        repository = OfflineFirstNewsRepository(remote, database.newsDao(), { language }, clock)
    }

    @After
    fun tearDown() = database.close()

    private suspend fun refresh(vararg articles: Article, category: Category = Category.SCIENCE): RefreshResult {
        remote.articles = articles.toList()
        return repository.refresh(category, force = true)
    }

    private suspend fun feed(category: Category = Category.SCIENCE) = repository.observeFeed(category).first()

    @Test
    fun `refresh saves articles, newest first`() = runBlocking {
        assertEquals(RefreshResult.Updated, refresh(article("old", 5), article("new", 1)))
        assertEquals(listOf(article("new", 1), article("old", 5)), feed())
    }

    @Test
    fun `cache survives network error and empty response`() = runBlocking {
        refresh(article("a"))
        remote.error = NewsError.TIMEOUT
        assertEquals(RefreshResult.Failed(NewsError.TIMEOUT), refresh())
        remote.error = null
        assertEquals(RefreshResult.Empty, refresh())
        assertEquals(listOf(article("a")), feed())
    }

    @Test
    fun `fresh cache is reused until it expires or language changes`() = runBlocking {
        refresh(article("a"))
        assertEquals(RefreshResult.NotNeeded, repository.refresh(Category.SCIENCE, force = false))
        assertEquals(1, remote.calls)

        language = NewsLanguage.ENGLISH
        assertEquals(RefreshResult.Updated, repository.refresh(Category.SCIENCE, force = false))

        clock.now += Duration.ofMinutes(31)
        assertEquals(RefreshResult.Updated, repository.refresh(Category.SCIENCE, force = false))
        assertEquals(3, remote.calls)
    }

    @Test
    fun `bookmark survives refresh, unused article is deleted`() = runBlocking {
        refresh(article("saved"), article("unused"))
        repository.setBookmarked(article("saved").id, true)
        refresh(article("next"))

        assertEquals(listOf(article("next")), feed())
        assertEquals(listOf(article("saved").id), repository.observeBookmarks().first().map { it.id })
        assertNull(repository.observeArticle(article("unused").id).first())
    }

    @Test
    fun `one article can belong to two categories`() = runBlocking {
        refresh(article("both"), category = Category.SCIENCE)
        refresh(article("both"), category = Category.TECHNOLOGY)
        refresh(article("other"), category = Category.SCIENCE)
        assertEquals(listOf(article("both")), feed(Category.TECHNOLOGY))
    }

    @Test
    fun `note is saved with bookmark`() = runBlocking {
        refresh(article("a"))
        repository.setBookmarked(article("a").id, true)
        repository.setNote(article("a").id, "  прочитать позже  ")
        assertEquals("прочитать позже", repository.observeBookmarks().first().single().note)
    }

    @Test
    fun `read marks older than 30 days are deleted`() = runBlocking {
        repository.markRead(article("old").id)
        clock.now += Duration.ofDays(2)
        repository.markRead(article("recent").id)
        clock.now += Duration.ofDays(29)
        refresh()
        assertEquals(1, repository.observeReadCount(NOW).first())
    }

    @Test
    fun `old read mark stays while article is in database`() = runBlocking {
        refresh(article("a"))
        repository.markRead(article("a").id)
        clock.now += Duration.ofDays(31)
        refresh(article("a"))
        assertTrue(feed().single().isRead)
    }

    @Test
    fun `read articles are counted and excluded from digest`() = runBlocking {
        refresh(article("a", 1), article("b", 2))
        repository.markRead(article("a").id)
        repository.markRead(article("a").id)

        assertEquals(1, repository.observeReadCount(NOW).first())
        assertTrue(feed().first().isRead)
        assertEquals(listOf(article("b", 2)), repository.getUnread(setOf(Category.SCIENCE), 5))
        assertTrue(repository.getUnread(setOf(Category.SPORTS), 5).isEmpty())
    }
}
