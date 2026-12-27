package com.group6.newstracker.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.group6.newstracker.R
import com.group6.newstracker.ui.bookmarks.BookmarksRoute
import com.group6.newstracker.ui.details.DetailsRoute
import com.group6.newstracker.ui.feed.FeedRoute
import com.group6.newstracker.ui.settings.SettingsRoute
import kotlinx.serialization.Serializable

@Serializable
data object FeedDestination

@Serializable
data object BookmarksDestination

@Serializable
data object SettingsDestination

@Serializable
data class DetailsDestination(val articleId: String)

private enum class TopLevel(
    val route: Any,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
) {
    FEED(FeedDestination, R.string.tab_feed, R.drawable.ic_feed),
    BOOKMARKS(BookmarksDestination, R.string.tab_bookmarks, R.drawable.ic_bookmark),
    SETTINGS(SettingsDestination, R.string.tab_settings, R.drawable.ic_settings),
}

/** Узкий экран: панель снизу. Широкий (от 600dp): панель сбоку. */
@Composable
fun NewsNavigation(articleToOpen: String? = null, onArticleOpened: () -> Unit = {}) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val current = TopLevel.entries.find { item ->
        backStackEntry?.destination?.hasRoute(item.route::class) == true
    }

    Surface(Modifier.fillMaxSize()) {
        BoxWithConstraints {
            val isWide = maxWidth >= 600.dp
            // На экране статьи панель скрыта: current == null.
            Row(Modifier.fillMaxSize()) {
                if (isWide && current != null) {
                    NavigationRail {
                        TopLevel.entries.forEach { item ->
                            NavigationRailItem(
                                selected = item == current,
                                onClick = { navController.openTopLevel(item) },
                                icon = { Icon(painterResource(item.icon), contentDescription = null) },
                                label = { Text(stringResource(item.label)) },
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f)) {
                    val usedInsets = when {
                        current == null -> WindowInsets(0, 0, 0, 0)
                        isWide -> WindowInsets.safeDrawing.only(WindowInsetsSides.Start)
                        else -> WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
                    }
                    NewsNavHost(
                        navController,
                        articleToOpen,
                        onArticleOpened,
                        Modifier
                            .weight(1f)
                            .consumeWindowInsets(usedInsets),
                    )
                    if (!isWide && current != null) {
                        NavigationBar {
                            TopLevel.entries.forEach { item ->
                                NavigationBarItem(
                                    selected = item == current,
                                    onClick = { navController.openTopLevel(item) },
                                    icon = { Icon(painterResource(item.icon), contentDescription = null) },
                                    label = { Text(stringResource(item.label)) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsNavHost(
    navController: NavHostController,
    articleToOpen: String?,
    onArticleOpened: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val openArticle: (String) -> Unit = { id ->
        navController.navigate(DetailsDestination(id)) { launchSingleTop = true }
    }
    NavHost(navController, startDestination = FeedDestination, modifier = modifier) {
        composable<FeedDestination> { FeedRoute(onArticleClick = openArticle) }
        composable<BookmarksDestination> { BookmarksRoute(onArticleClick = openArticle) }
        composable<SettingsDestination> { SettingsRoute() }
        composable<DetailsDestination> { entry ->
            DetailsRoute(
                articleId = entry.toRoute<DetailsDestination>().articleId,
                onBack = { navController.popBackStack() },
            )
        }
    }

    // Эффект стоит после NavHost: к этому моменту граф навигации уже задан.
    LaunchedEffect(articleToOpen) {
        if (articleToOpen != null) {
            // Открытую статью убираем: с launchSingleTop осталась бы её старая ViewModel.
            navController.navigate(DetailsDestination(articleToOpen)) {
                popUpTo<DetailsDestination> { inclusive = true }
            }
            onArticleOpened()
        }
    }
}

/** Возврат на вкладку сохраняет её состояние, а история не разрастается. */
private fun NavHostController.openTopLevel(item: TopLevel) {
    navigate(item.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
