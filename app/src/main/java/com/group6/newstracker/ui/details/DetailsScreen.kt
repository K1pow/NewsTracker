package com.group6.newstracker.ui.details

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.group6.newstracker.R
import com.group6.newstracker.domain.Article
import com.group6.newstracker.ui.common.ArticleMeta
import com.group6.newstracker.ui.common.BookmarkButton
import com.group6.newstracker.ui.common.LoadingView
import com.group6.newstracker.ui.common.MessageView
import com.group6.newstracker.ui.common.appViewModelFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsRoute(
    articleId: String,
    onBack: () -> Unit,
    viewModel: DetailsViewModel = viewModel(
        factory = appViewModelFactory { DetailsViewModel(articleId, it.news) },
    ),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val article = (state as? DetailsUiState.Content)?.article
    val context = LocalContext.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    if (article != null) {
                        IconButton(onClick = { context.shareArticle(article) }) {
                            Icon(painterResource(R.drawable.ic_share), stringResource(R.string.share))
                        }
                        BookmarkButton(article.isBookmarked) { viewModel.toggleBookmark(article) }
                    }
                },
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (val current = state) {
            DetailsUiState.Loading -> LoadingView(modifier)
            DetailsUiState.Missing -> MessageView(stringResource(R.string.article_missing), modifier)
            is DetailsUiState.Content -> ArticleBody(
                article = current.article,
                onOpenSource = { context.openInBrowser(current.article.id) },
                onSaveNote = { viewModel.saveNote(current.article, it) },
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun ArticleBody(
    article: Article,
    onOpenSource: () -> Unit,
    onSaveNote: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Ограничение ширины: на планшете длинные строки трудно читать.
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(article.title, style = MaterialTheme.typography.headlineSmall)
            ArticleMeta(article)
            if (article.imageUrl != null) {
                AsyncImage(
                    model = article.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(MaterialTheme.shapes.medium),
                )
            }
            if (article.description.isNotEmpty()) {
                Text(article.description, style = MaterialTheme.typography.titleMedium)
            }
            if (article.content.isNotEmpty() && article.content != article.description) {
                Text(article.content, style = MaterialTheme.typography.bodyLarge)
            }
            Button(onClick = onOpenSource) { Text(stringResource(R.string.open_source)) }
            if (article.isBookmarked) {
                NoteEditor(article, onSaveNote)
            }
        }
    }
}

@Composable
private fun NoteEditor(article: Article, onSave: (String) -> Unit) {
    var draft by rememberSaveable(article.id, article.note) { mutableStateOf(article.note) }

    OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        label = { Text(stringResource(R.string.note_label)) },
        minLines = 3,
        modifier = Modifier.fillMaxWidth(),
    )
    Button(onClick = { onSave(draft) }, enabled = draft.trim() != article.note) {
        Text(stringResource(R.string.note_save))
    }
}

private fun Context.openInBrowser(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show()
    }
}

private fun Context.shareArticle(article: Article) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, "${article.title}\n${article.id}")
    startActivity(Intent.createChooser(send, null))
}
