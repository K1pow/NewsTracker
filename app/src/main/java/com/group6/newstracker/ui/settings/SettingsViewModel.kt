package com.group6.newstracker.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.group6.newstracker.digest.DigestScheduler
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsLanguage
import com.group6.newstracker.settings.SettingsRepository
import com.group6.newstracker.settings.UserSettings
import java.time.DayOfWeek
import java.time.LocalTime
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val settings: SettingsRepository,
    private val scheduler: DigestScheduler,
) : ViewModel() {

    /** null, пока настройки читаются с диска. */
    val uiState: StateFlow<UserSettings?> = settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setDigestEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settings.setDigestEnabled(enabled)
            if (enabled) scheduler.schedule(settings.settings.first().digestTime) else scheduler.cancel()
        }
    }

    fun setDigestTime(time: LocalTime) {
        viewModelScope.launch {
            settings.setDigestTime(time)
            if (settings.settings.first().digestEnabled) scheduler.schedule(time)
        }
    }

    /** Последнюю выбранную тему снять нельзя: дайджест без тем всегда пустой. */
    fun toggleDigestCategory(category: Category) {
        viewModelScope.launch {
            val current = settings.settings.first().digestCategories
            val updated = if (category in current) current - category else current + category
            if (updated.isNotEmpty()) settings.setDigestCategories(updated)
        }
    }

    /** Последний день снять нельзя: для полного отключения есть переключатель. */
    fun toggleDigestDay(day: DayOfWeek) {
        viewModelScope.launch {
            val current = settings.settings.first().digestDays
            val updated = if (day in current) current - day else current + day
            if (updated.isNotEmpty()) settings.setDigestDays(updated)
        }
    }

    fun setLanguage(language: NewsLanguage) {
        viewModelScope.launch { settings.setLanguage(language) }
    }

    fun sendDigestNow() = scheduler.sendNow()
}
