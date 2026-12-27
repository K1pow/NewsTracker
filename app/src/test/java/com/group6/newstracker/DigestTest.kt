package com.group6.newstracker

import com.group6.newstracker.digest.DigestScheduler
import com.group6.newstracker.digest.delayUntil
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsLanguage
import com.group6.newstracker.settings.SettingsRepository
import com.group6.newstracker.settings.UserSettings
import com.group6.newstracker.ui.settings.SettingsViewModel
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DigestTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private class FakeSettings : SettingsRepository {
        override val settings = MutableStateFlow(UserSettings())
        override suspend fun setDigestEnabled(enabled: Boolean) =
            settings.update { it.copy(digestEnabled = enabled) }
        override suspend fun setDigestTime(time: LocalTime) = settings.update { it.copy(digestTime = time) }
        override suspend fun setDigestCategories(categories: Set<Category>) =
            settings.update { it.copy(digestCategories = categories) }
        override suspend fun setLanguage(language: NewsLanguage) = settings.update { it.copy(language = language) }
        override suspend fun setDigestDays(days: Set<DayOfWeek>) = settings.update { it.copy(digestDays = days) }
    }

    private class FakeScheduler : DigestScheduler {
        val log = mutableListOf<String>()
        override fun schedule(time: LocalTime) { log += "schedule $time" }
        override fun cancel() { log += "cancel" }
        override fun sendNow() { log += "now" }
    }

    private val settings = FakeSettings()
    private val scheduler = FakeScheduler()
    private val viewModel by lazy { SettingsViewModel(settings, scheduler) }

    private fun delayFrom(now: String) = delayUntil(LocalTime.of(8, 0), ZonedDateTime.parse(now))

    @Test
    fun `digest waits until today or tomorrow`() {
        assertEquals(Duration.ofMinutes(90), delayFrom("2026-01-15T06:30:00+05:00"))
        assertEquals(Duration.ofHours(23), delayFrom("2026-01-15T09:00:00+05:00"))
        assertEquals(Duration.ofDays(1), delayFrom("2026-01-15T08:00:00+05:00"))
    }

    @Test
    fun `delay respects clock change`() {
        assertEquals(Duration.ofHours(9), delayFrom("2026-03-28T22:00:00+01:00[Europe/Berlin]"))
    }

    @Test
    fun `time is rescheduled only when digest is enabled`() {
        viewModel.setDigestTime(LocalTime.of(7, 0))
        assertEquals(emptyList<String>(), scheduler.log)
        viewModel.setDigestEnabled(true)
        viewModel.setDigestTime(LocalTime.of(9, 30))
        viewModel.setDigestEnabled(false)
        assertEquals(listOf("schedule 07:00", "schedule 09:30", "cancel"), scheduler.log)
    }

    @Test
    fun `last digest day cannot be removed`() {
        DayOfWeek.entries.forEach(viewModel::toggleDigestDay)
        assertEquals(setOf(DayOfWeek.SUNDAY), settings.settings.value.digestDays)
    }

    @Test
    fun `last digest category cannot be removed`() {
        Category.entries.forEach(viewModel::toggleDigestCategory)
        assertEquals(setOf(Category.SPORTS), settings.settings.value.digestCategories)
    }
}
