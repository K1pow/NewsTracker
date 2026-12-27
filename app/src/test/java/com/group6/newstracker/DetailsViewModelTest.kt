package com.group6.newstracker

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.group6.newstracker.data.local.NewsDatabase
import com.group6.newstracker.data.remote.RemoteNewsSource
import com.group6.newstracker.data.repository.OfflineFirstNewsRepository
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsLanguage
import com.group6.newstracker.ui.details.DetailsUiState
import com.group6.newstracker.ui.details.DetailsViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Статья из уведомления: при запуске приложения лента обновляется и может удалить её из базы. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class DetailsViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private var serverArticles = listOf(article("morning"))
    private val remote = object : RemoteNewsSource {
        override suspend fun topHeadlines(category: Category, language: NewsLanguage) = serverArticles
    }
    private lateinit var database: NewsDatabase
    private lateinit var repository: OfflineFirstNewsRepository

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            NewsDatabase::class.java,
        ).build()
        repository = OfflineFirstNewsRepository(remote, database.newsDao(), { NewsLanguage.RUSSIAN }, MutableClock())
        repository.refresh(Category.SCIENCE, force = true)
        Unit
    }

    @After
    fun tearDown() = database.close()

    private suspend fun DetailsViewModel.awaitContent() = withTimeout(5_000) {
        uiState.first { it is DetailsUiState.Content } as DetailsUiState.Content
    }

    /** Лента заменила статьи, и открытой статьи в базе больше нет. */
    private suspend fun deleteOpenArticle() {
        serverArticles = listOf(article("next"))
        repository.refresh(Category.SCIENCE, force = true)
        assertNull(repository.observeArticle(article("morning").id).first())
    }

    @Test
    fun `open article stays on screen after refresh deleted it`() = runBlocking {
        val viewModel = DetailsViewModel(article("morning").id, repository)
        viewModel.awaitContent()
        val missing = async {
            withTimeoutOrNull(1_000) { viewModel.uiState.first { it is DetailsUiState.Missing } }
        }
        deleteOpenArticle()
        assertNull(missing.await())
    }

    @Test
    fun `deleted article can still be bookmarked`() = runBlocking {
        val viewModel = DetailsViewModel(article("morning").id, repository)
        val opened = viewModel.awaitContent().article
        deleteOpenArticle()

        viewModel.toggleBookmark(opened)
        val saved = withTimeout(5_000) { repository.observeBookmarks().first { it.isNotEmpty() } }
        assertEquals(article("morning").id, saved.single().id)
    }

    @Test
    fun `unknown article shows message`() = runBlocking {
        val viewModel = DetailsViewModel("https://example.com/unknown", repository)
        withTimeout(5_000) { viewModel.uiState.first { it is DetailsUiState.Missing } }
        Unit
    }
}
