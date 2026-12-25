package com.group6.newstracker.ui.bookmarks

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.group6.newstracker.R
import com.group6.newstracker.domain.Article
import com.group6.newstracker.domain.NewsRepository
import com.group6.newstracker.ui.common.ArticleGrid
import com.group6.newstracker.ui.common.LoadingView
import com.group6.newstracker.ui.common.MessageView
import com.group6.newstracker.ui.common.appViewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BookmarksViewModel(private val news: NewsRepository) : ViewModel() {
    /** null означает, что база ещё не ответила. */
    val bookmarks: StateFlow<List<Article>?> = news.observeBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun remove(article: Article) {
        viewModelScope.launch { news.setBookmarked(article.id, false) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksRoute(
    onArticleClick: (String) -> Unit,
    viewModel: BookmarksViewModel = viewModel(
        factory = appViewModelFactory { BookmarksViewModel(it.news) },
    ),
) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_bookmarks)) }) },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        val articles = bookmarks
        when {
            articles == null -> LoadingView(modifier)
            articles.isEmpty() -> MessageView(stringResource(R.string.bookmarks_empty), modifier)
            else -> ArticleGrid(articles, onArticleClick, viewModel::remove, modifier)
        }
    }
}
