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

    val uiState: StateFlow<DetailsUiState> = news.observeArticle(articleId)
        .map { article -> article?.let(DetailsUiState::Content) ?: DetailsUiState.Missing }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailsUiState.Loading)

    init {
        viewModelScope.launch { news.markRead(articleId) }
    }

    fun toggleBookmark(article: Article) {
        viewModelScope.launch { news.setBookmarked(article.id, !article.isBookmarked) }
    }

    fun saveNote(article: Article, note: String) {
        viewModelScope.launch { news.setNote(article.id, note) }
    }
}
