package com.group6.newstracker.ui.feed

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.group6.newstracker.R
import com.group6.newstracker.domain.Article
import com.group6.newstracker.domain.Category
import com.group6.newstracker.ui.common.ArticleGrid
import com.group6.newstracker.ui.common.LoadingSkeleton
import com.group6.newstracker.ui.common.MessageView
import com.group6.newstracker.ui.common.appViewModelFactory
import com.group6.newstracker.ui.common.label
import com.group6.newstracker.ui.common.message
import com.group6.newstracker.ui.common.toDisplayDateTime

@Composable
fun FeedRoute(
    onArticleClick: (String) -> Unit,
    viewModel: FeedViewModel = viewModel(factory = appViewModelFactory { FeedViewModel(it.news) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshIfStale()
        onPauseOrDispose { }
    }
    FeedScreen(
        state = state,
        onCategoryClick = viewModel::selectCategory,
        onRefresh = viewModel::refresh,
        onArticleClick = onArticleClick,
        onBookmarkClick = viewModel::toggleBookmark,
        onUnreadOnlyChange = viewModel::setUnreadOnly,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    state: FeedUiState,
    onCategoryClick: (Category) -> Unit,
    onRefresh: () -> Unit,
    onArticleClick: (String) -> Unit,
    onBookmarkClick: (Article) -> Unit,
    onUnreadOnlyChange: (Boolean) -> Unit = {},
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onRefresh, enabled = !state.isRefreshing) {
                        Icon(painterResource(R.drawable.ic_refresh), stringResource(R.string.refresh))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            PrimaryTabRow(selectedTabIndex = state.category.ordinal) {
                Category.entries.forEach { category ->
                    Tab(
                        selected = category == state.category,
                        onClick = { onCategoryClick(category) },
                        text = { Text(stringResource(category.label), maxLines = 1) },
                    )
                }
            }
            FilterChip(
                selected = state.showUnreadOnly,
                onClick = { onUnreadOnlyChange(!state.showUnreadOnly) },
                label = { Text(stringResource(R.string.filter_unread)) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            FeedContent(state, onRefresh, onArticleClick, onBookmarkClick)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedContent(
    state: FeedUiState,
    onRefresh: () -> Unit,
    onArticleClick: (String) -> Unit,
    onBookmarkClick: (Article) -> Unit,
) {
    when {
        state.articles.isNotEmpty() -> PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            ArticleGrid(
                articles = state.articles,
                onArticleClick = onArticleClick,
                onBookmarkClick = onBookmarkClick,
                header = { FeedHeader(state) },
            )
        }

        // Шапка остаётся: в ней видны ошибка обновления и счётчик прочитанного.
        state.allRead -> PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            Column {
                Column(Modifier.padding(16.dp)) { FeedHeader(state) }
                MessageView(stringResource(R.string.unread_empty))
            }
        }

        state.isRefreshing -> LoadingSkeleton()
        state.error != null -> MessageView(stringResource(state.error.message), onRetry = onRefresh)
        else -> MessageView(stringResource(R.string.feed_empty), onRetry = onRefresh)
    }
}

@Composable
private fun FeedHeader(state: FeedUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val warning = when {
            state.error != null -> stringResource(R.string.showing_saved, stringResource(state.error.message))
            state.serverSentNothing ->
                stringResource(R.string.showing_saved, stringResource(R.string.feed_empty_response))
            else -> null
        }
        if (warning != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(warning, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text(
            text = stringResource(R.string.read_today, state.readToday),
            style = MaterialTheme.typography.titleSmall,
        )
        if (state.lastRefresh != null) {
            Text(
                text = stringResource(R.string.updated_at, state.lastRefresh.toDisplayDateTime()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
