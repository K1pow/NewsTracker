package com.group6.newstracker

import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.group6.newstracker.digest.WorkManagerDigestScheduler
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Настоящий планировщик с тестовым WorkManager. */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestNewsApp::class)
class DigestSchedulerTest {
    private val app = ApplicationProvider.getApplicationContext<TestNewsApp>()

    @Before
    fun setUp() = WorkManagerTestInitHelper.initializeTestWorkManager(
        app,
        Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
    )

    private fun hoursLeft(work: WorkInfo) =
        Duration.ofMillis(work.nextScheduleTimeMillis - System.currentTimeMillis()).toMinutes() / 60.0

    @Test
    fun `skipped day does not stop daily digest`() = runBlocking {
        app.container.settings.setDigestDays(DayOfWeek.entries.toSet() - LocalDate.now().dayOfWeek)
        app.serverArticles = listOf(article("new"))
        val works = WorkManager.getInstance(app)
            .getWorkInfosForUniqueWorkFlow(WorkManagerDigestScheduler.DAILY_WORK)

        WorkManagerDigestScheduler(app).schedule(LocalTime.now().plusHours(12))
        val planned = works.first { it.isNotEmpty() }.single()
        assertEquals(12.0, hoursLeft(planned), 1.1)

        WorkManagerTestInitHelper.getTestDriver(app)!!.setInitialDelayMet(planned.id)
        val next = withTimeout(10_000) {
            works.first { it.single().state == WorkInfo.State.ENQUEUED && hoursLeft(it.single()) > 20 }.single()
        }
        assertEquals(planned.id, next.id)
        assertTrue(hoursLeft(next) <= 24.0)
        assertEquals(0, app.getSystemService(NotificationManager::class.java).activeNotifications.size)
    }
}
