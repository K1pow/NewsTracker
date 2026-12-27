package com.group6.newstracker

import com.group6.newstracker.domain.Article
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsError
import com.group6.newstracker.domain.NewsRepository
import com.group6.newstracker.domain.RefreshResult
import com.group6.newstracker.ui.feed.FeedViewModel
import java.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private class FakeRepository : NewsRepository {
        val feeds = MutableStateFlow(mapOf<Category, List<Article>>())
        var answer: suspend (Category) -> RefreshResult = { RefreshResult.Updated }
        val bookmarked = mutableListOf<Pair<String, Boolean>>()

        override fun observeFeed(category: Category) = feeds.map { it[category].orEmpty() }
        override fun observeLastRefresh(category: Category): Flow<Instant?> = flowOf(null)
        override fun observeBookmarks(): Flow<List<Article>> = flowOf(emptyList())
        override fun observeArticle(id: String): Flow<Article?> = flowOf(null)
        override fun observeReadCount(since: Instant): Flow<Int> = flowOf(2)
        override suspend fun refresh(category: Category, force: Boolean) = answer(category)
        override suspend fun setBookmarked(id: String, bookmarked: Boolean) {
            bookmarked.let { this.bookmarked += id to it }
        }
        override suspend fun restoreBookmark(article: Article) = Unit
        override suspend fun setNote(id: String, note: String) = Unit
        override suspend fun markRead(id: String) = Unit
        override suspend fun getUnread(categories: Set<Category>, limit: Int) = emptyList<Article>()
    }

    private val repository = FakeRepository()
    private val viewModel by lazy { FeedViewModel(repository, MutableClock()) }
    private val state get() = viewModel.uiState.value

    private fun TestScope.collectState() {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
    }

    @Test
    fun `error keeps saved articles, retry clears error`() = runTest {
        repository.feeds.value = mapOf(Category.TECHNOLOGY to listOf(article("a")))
        repository.answer = { RefreshResult.Failed(NewsError.NO_INTERNET) }
        collectState()
        viewModel.refreshIfStale()
        assertEquals(NewsError.NO_INTERNET, state.error)
        assertEquals(1, state.articles.size)
        assertFalse(state.isRefreshing)

        repository.answer = { RefreshResult.Updated }
        viewModel.refresh()
        assertNull(state.error)
        assertEquals(2, state.readToday)
    }

    @Test
    fun `late answer for old category is ignored`() = runTest {
        val slow = CompletableDeferred<RefreshResult>()
        repository.feeds.value = mapOf(Category.SPORTS to listOf(article("sport")))
        repository.answer = { if (it == Category.TECHNOLOGY) slow.await() else RefreshResult.Updated }
        collectState()
        viewModel.refreshIfStale()
        assertTrue(state.isRefreshing)

        viewModel.selectCategory(Category.SPORTS)
        slow.complete(RefreshResult.Failed(NewsError.SERVER))

        assertEquals(Category.SPORTS, state.category)
        assertEquals(listOf(article("sport")), state.articles)
        assertNull(state.error)
        assertFalse(state.isRefreshing)
    }

    @Test
    fun `unread filter shows only unread articles`() = runTest {
        val readArticle = article("read").copy(isRead = true)
        val unreadArticle = article("unread").copy(isRead = false)
        repository.feeds.value = mapOf(Category.TECHNOLOGY to listOf(readArticle, unreadArticle))
        collectState()

        viewModel.setUnreadOnly(true)
        assertTrue(state.showUnreadOnly)
        assertEquals(listOf(unreadArticle), state.articles)
        assertFalse(state.allRead)

        viewModel.setUnreadOnly(false)
        assertEquals(2, state.articles.size)
    }

    @Test
    fun `all read is not the same as empty feed`() = runTest {
        repository.feeds.value = mapOf(Category.TECHNOLOGY to listOf(article("read").copy(isRead = true)))
        collectState()
        viewModel.setUnreadOnly(true)
        assertTrue(state.allRead)

        viewModel.selectCategory(Category.SPORTS)
        assertTrue(state.showUnreadOnly)
        assertFalse(state.allRead)
    }

    @Test
    fun `bookmark is toggled`() = runTest {
        viewModel.toggleBookmark(article("a"))
        viewModel.toggleBookmark(article("a").copy(isBookmarked = true))
        assertEquals(listOf(true, false), repository.bookmarked.map { it.second })
    }
}
