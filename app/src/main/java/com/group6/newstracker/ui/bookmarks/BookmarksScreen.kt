package com.group6.newstracker.ui.bookmarks

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BookmarksViewModel(private val news: NewsRepository) : ViewModel() {
    /** null означает, что база ещё не ответила. */
    val bookmarks: StateFlow<List<Article>?> = news.observeBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _pendingUndo = MutableStateFlow<Article?>(null)

    /** Последняя удалённая закладка. Хранится здесь, чтобы пережить поворот экрана. */
    val pendingUndo: StateFlow<Article?> = _pendingUndo.asStateFlow()

    fun remove(article: Article) {
        _pendingUndo.value = article
        viewModelScope.launch { news.setBookmarked(article.id, false) }
    }

    fun undoRemove() {
        val article = _pendingUndo.value ?: return
        _pendingUndo.value = null
        viewModelScope.launch { news.restoreBookmark(article) }
    }

    fun clearUndo() {
        _pendingUndo.value = null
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
    val pendingUndo by viewModel.pendingUndo.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val undoLabel = stringResource(R.string.undo)

    // Новое удаление меняет ключ: прошлая подсказка закрывается и показывается следующая.
    LaunchedEffect(pendingUndo?.id) {
        val removed = pendingUndo ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = removed.title,
            actionLabel = undoLabel,
            withDismissAction = true,
            // Без этого подсказка с кнопкой висит, пока её не закроют.
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoRemove() else viewModel.clearUndo()
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_bookmarks)) }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
