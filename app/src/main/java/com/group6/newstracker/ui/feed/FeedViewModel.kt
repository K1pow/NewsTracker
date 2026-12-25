package com.group6.newstracker.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.group6.newstracker.domain.Article
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsError
import com.group6.newstracker.domain.NewsRepository
import com.group6.newstracker.domain.RefreshResult
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FeedUiState(
    val category: Category = Category.TECHNOLOGY,
    val articles: List<Article> = emptyList(),
    val lastRefresh: Instant? = null,
    val readToday: Int = 0,
    val isRefreshing: Boolean = true,
    /** null, если последняя попытка обновления прошла успешно. */
    val error: NewsError? = null,
    val serverSentNothing: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModel(
    private val news: NewsRepository,
    clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {

    private data class RefreshState(val isRefreshing: Boolean, val result: RefreshResult? = null)

    private val category = MutableStateFlow(Category.TECHNOLOGY)
    private val refreshState = MutableStateFlow(RefreshState(isRefreshing = true))
    private var refreshJob: Job? = null

    private val startOfToday = LocalDate.now(clock).atStartOfDay(clock.zone).toInstant()

    val uiState: StateFlow<FeedUiState> = category
        .flatMapLatest { selected ->
            combine(
                news.observeFeed(selected),
                news.observeLastRefresh(selected),
                news.observeReadCount(startOfToday),
                refreshState,
            ) { articles, lastRefresh, readToday, refresh ->
                FeedUiState(
                    category = selected,
                    articles = articles,
                    lastRefresh = lastRefresh,
                    readToday = readToday,
                    isRefreshing = refresh.isRefreshing,
                    error = (refresh.result as? RefreshResult.Failed)?.error,
                    serverSentNothing = refresh.result == RefreshResult.Empty,
                )
            }
        }
        // 5 секунд переживают поворот экрана, но не держат запросы к базе в фоне.
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FeedUiState())

    fun selectCategory(selected: Category) {
        if (selected == category.value) return
        category.value = selected
        load(force = false)
    }

    /** Вызывается при каждом появлении экрана. Свежий кэш повторно не загружается. */
    fun refreshIfStale() = load(force = false)

    fun refresh() = load(force = true)

    private fun load(force: Boolean) {
        // Ответ по прошлой теме уже не нужен.
        refreshJob?.cancel()
        refreshState.value = RefreshState(isRefreshing = true)
        refreshJob = viewModelScope.launch {
            val result = news.refresh(category.value, force)
            refreshState.value = RefreshState(isRefreshing = false, result = result)
        }
    }

    fun toggleBookmark(article: Article) {
        viewModelScope.launch { news.setBookmarked(article.id, !article.isBookmarked) }
    }
}
