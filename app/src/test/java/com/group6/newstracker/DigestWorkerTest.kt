package com.group6.newstracker

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.group6.newstracker.data.remote.RemoteNewsSource
import com.group6.newstracker.di.AppContainer
import com.group6.newstracker.digest.DigestWorker
import com.group6.newstracker.domain.Article
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsError
import com.group6.newstracker.domain.NewsException
import com.group6.newstracker.domain.NewsLanguage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Приложение с поддельным сервером: тест не зависит от интернета и ключа API. */
class TestNewsApp : NewsApp() {
    /** null означает «нет интернета». */
    var serverArticles: List<Article>? = null

    override fun createContainer() = AppContainer(
        context = this,
        remote = object : RemoteNewsSource {
            override suspend fun topHeadlines(category: Category, language: NewsLanguage) =
                serverArticles ?: throw NewsException(NewsError.NO_INTERNET)
        },
    )
}

@RunWith(RobolectricTestRunner::class)
@Config(application = TestNewsApp::class)
class DigestWorkerTest {
    private val app = ApplicationProvider.getApplicationContext<TestNewsApp>()
    private val notifications = app.getSystemService(NotificationManager::class.java)

    private fun runWorker(manual: Boolean = false) = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val result = TestListenableWorkerBuilder<DigestWorker>(app)
            .setInputData(workDataOf(DigestWorker.KEY_MANUAL to manual))
            .build()
            .doWork()
        assertEquals(ListenableWorker.Result.success(), result)
    }

    private fun shownText() = notifications.activeNotifications.single().notification.extras
        .getCharSequence(Notification.EXTRA_TEXT).toString()

    @Test
    fun `shows newest unread headline`() {
        app.serverArticles = listOf(article("old", 5), article("new", 1))
        runWorker()
        assertEquals("Статья new", shownText())
    }

    @Test
    fun `daily digest is silent without news`() {
        runWorker()
        assertEquals(0, notifications.activeNotifications.size)
    }

    @Test
    fun `manual digest says there is no news`() {
        runWorker(manual = true)
        assertEquals(app.getString(R.string.digest_empty), shownText())
    }
}
