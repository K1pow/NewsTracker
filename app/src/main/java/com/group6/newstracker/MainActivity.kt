package com.group6.newstracker

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.group6.newstracker.ui.navigation.NewsNavigation
import com.group6.newstracker.ui.theme.NewsTheme

class MainActivity : ComponentActivity() {
    /** Статья из уведомления, которую ещё не открыли. */
    private var articleToOpen by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Не открываем статью повторно после поворота экрана и запуска из списка недавних.
        val fromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !fromHistory) readArticle(intent)
        setContent {
            NewsTheme {
                NewsNavigation(
                    articleToOpen = articleToOpen,
                    onArticleOpened = { articleToOpen = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readArticle(intent)
    }

    private fun readArticle(intent: Intent) {
        intent.getStringExtra(EXTRA_ARTICLE_ID)?.let { articleToOpen = it }
    }

    companion object {
        const val EXTRA_ARTICLE_ID = "article_id"
    }
}
