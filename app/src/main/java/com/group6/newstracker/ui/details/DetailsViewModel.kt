package com.group6.newstracker.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.group6.newstracker.domain.Article
import com.group6.newstracker.domain.NewsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DetailsUiState {
    data object Loading : DetailsUiState
    data object Missing : DetailsUiState
    data class Content(val article: Article) : DetailsUiState
}

class DetailsViewModel(
    articleId: String,
    private val news: NewsRepository,
) : ViewModel() {

    /** Обновление ленты может удалить открытую статью из базы. Читателю она остаётся видна. */
    private var lastShown: Article? = null

    val uiState: StateFlow<DetailsUiState> = news.observeArticle(articleId)
        .map { article ->
            lastShown = article ?: lastShown
            lastShown?.let(DetailsUiState::Content) ?: DetailsUiState.Missing
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailsUiState.Loading)

    init {
        viewModelScope.launch { news.markRead(articleId) }
    }

    fun toggleBookmark(article: Article) {
        viewModelScope.launch {
            // Вместе с закладкой возвращаем статью: в базе её уже может не быть.
            if (article.isBookmarked) news.setBookmarked(article.id, false) else news.restoreBookmark(article)
        }
    }

    fun saveNote(article: Article, note: String) {
        viewModelScope.launch { news.setNote(article.id, note) }
    }
}
