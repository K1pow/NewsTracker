package com.group6.newstracker

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.group6.newstracker.data.local.NewsDatabase
import com.group6.newstracker.data.remote.RemoteNewsSource
import com.group6.newstracker.data.repository.OfflineFirstNewsRepository
import com.group6.newstracker.domain.Article
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsLanguage
import com.group6.newstracker.ui.bookmarks.BookmarksViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Отмена удаления закладки вместе с настоящей базой Room в памяти. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class BookmarksViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private var serverArticles = listOf(article("a"), article("b"))
    private val remote = object : RemoteNewsSource {
        override suspend fun topHeadlines(category: Category, language: NewsLanguage) = serverArticles
    }
    private lateinit var database: NewsDatabase
    private lateinit var repository: OfflineFirstNewsRepository
    private lateinit var viewModel: BookmarksViewModel

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            NewsDatabase::class.java,
        ).build()
        repository = OfflineFirstNewsRepository(remote, database.newsDao(), { NewsLanguage.RUSSIAN }, MutableClock())
        viewModel = BookmarksViewModel(repository)
        repository.refresh(Category.SCIENCE, force = true)
        listOf("a", "b").forEach {
            repository.setBookmarked(article(it).id, true)
            repository.setNote(article(it).id, "заметка $it")
        }
    }

    @After
    fun tearDown() = database.close()

    /** Ждёт, пока в закладках не останутся ровно эти статьи. */
    private suspend fun awaitBookmarks(vararg ids: String): Map<String, Article> = withTimeout(5_000) {
        repository.observeBookmarks()
            .first { list -> list.map { it.id }.toSet() == ids.map { article(it).id }.toSet() }
            .associateBy { it.id }
    }

    @Test
    fun `undo returns bookmark with its note`() = runBlocking {
        viewModel.remove(awaitBookmarks("a", "b").getValue(article("a").id))
        awaitBookmarks("b")

        viewModel.undoRemove()
        assertEquals("заметка a", awaitBookmarks("a", "b").getValue(article("a").id).note)
        assertNull(viewModel.pendingUndo.value)
    }

    @Test
    fun `undo works after refresh deleted the article`() = runBlocking {
        viewModel.remove(awaitBookmarks("a", "b").getValue(article("a").id))
        awaitBookmarks("b")
        serverArticles = listOf(article("next"))
        repository.refresh(Category.SCIENCE, force = true)
        assertNull(repository.observeArticle(article("a").id).first())

        viewModel.undoRemove()
        assertEquals("заметка a", awaitBookmarks("a", "b").getValue(article("a").id).note)
    }

    @Test
    fun `after two removals undo returns only the last one`() = runBlocking {
        val saved = awaitBookmarks("a", "b")
        viewModel.remove(saved.getValue(article("a").id))
        viewModel.remove(saved.getValue(article("b").id))
        awaitBookmarks()

        viewModel.undoRemove()
        awaitBookmarks("b")
        viewModel.undoRemove()
        awaitBookmarks("b")
        Unit
    }
}
