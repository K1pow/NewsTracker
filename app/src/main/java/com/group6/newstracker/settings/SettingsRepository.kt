package com.group6.newstracker.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.group6.newstracker.domain.Category
import com.group6.newstracker.domain.NewsLanguage
import java.time.DayOfWeek
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class UserSettings(
    val digestEnabled: Boolean = false,
    val digestTime: LocalTime = LocalTime.of(8, 0),
    val digestCategories: Set<Category> = Category.entries.toSet(),
    val language: NewsLanguage = NewsLanguage.RUSSIAN,
    val digestDays: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
)

interface SettingsRepository {
    val settings: Flow<UserSettings>
    suspend fun setDigestEnabled(enabled: Boolean)
    suspend fun setDigestTime(time: LocalTime)
    suspend fun setDigestCategories(categories: Set<Category>)
    suspend fun setLanguage(language: NewsLanguage)
    suspend fun setDigestDays(days: Set<DayOfWeek>)
}

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class DataStoreSettingsRepository(context: Context) : SettingsRepository {
    private val store = context.applicationContext.settingsStore

    override val settings: Flow<UserSettings> = store.data.map { prefs ->
        val defaults = UserSettings()
        UserSettings(
            digestEnabled = prefs[DIGEST_ENABLED] ?: defaults.digestEnabled,
            digestTime = prefs[DIGEST_MINUTE_OF_DAY]
                ?.let { LocalTime.of(it / 60, it % 60) }
                ?: defaults.digestTime,
            digestCategories = prefs[DIGEST_CATEGORIES]
                ?.let { saved -> Category.entries.filter { it.name in saved }.toSet() }
                ?: defaults.digestCategories,
            language = NewsLanguage.entries.find { it.code == prefs[LANGUAGE] } ?: defaults.language,
            digestDays = prefs[DIGEST_DAYS]
                ?.let { saved -> DayOfWeek.entries.filter { it.name in saved }.toSet() }
                ?: defaults.digestDays,
        )
    }

    override suspend fun setDigestEnabled(enabled: Boolean) {
        store.edit { it[DIGEST_ENABLED] = enabled }
    }

    override suspend fun setDigestTime(time: LocalTime) {
        store.edit { it[DIGEST_MINUTE_OF_DAY] = time.hour * 60 + time.minute }
    }

    override suspend fun setDigestCategories(categories: Set<Category>) {
        store.edit { prefs -> prefs[DIGEST_CATEGORIES] = categories.map { it.name }.toSet() }
    }

    override suspend fun setLanguage(language: NewsLanguage) {
        store.edit { it[LANGUAGE] = language.code }
    }

    override suspend fun setDigestDays(days: Set<DayOfWeek>) {
        store.edit { prefs -> prefs[DIGEST_DAYS] = days.map { it.name }.toSet() }
    }

    private companion object {
        val DIGEST_DAYS = stringSetPreferencesKey("digest_days")
        val DIGEST_ENABLED = booleanPreferencesKey("digest_enabled")
        val DIGEST_MINUTE_OF_DAY = intPreferencesKey("digest_minute_of_day")
        val DIGEST_CATEGORIES = stringSetPreferencesKey("digest_categories")
        val LANGUAGE = stringPreferencesKey("language")
    }
}
