package com.group6.newstracker.di

import android.content.Context
import com.group6.newstracker.BuildConfig
import com.group6.newstracker.data.local.NewsDatabase
import com.group6.newstracker.data.remote.GNewsRemoteSource
import com.group6.newstracker.data.remote.NetworkFactory
import com.group6.newstracker.data.remote.RemoteNewsSource
import com.group6.newstracker.data.repository.OfflineFirstNewsRepository
import com.group6.newstracker.digest.DigestScheduler
import com.group6.newstracker.digest.WorkManagerDigestScheduler
import com.group6.newstracker.domain.NewsRepository
import com.group6.newstracker.settings.DataStoreSettingsRepository
import com.group6.newstracker.settings.SettingsRepository
import kotlinx.coroutines.flow.first

/** Здесь собираются все части приложения. Один экземпляр живёт столько же, сколько процесс. */
class AppContainer(
    private val context: Context,
    private val remote: RemoteNewsSource = defaultRemoteSource(),
) {

    val settings: SettingsRepository by lazy { DataStoreSettingsRepository(context) }

    val digestScheduler: DigestScheduler by lazy { WorkManagerDigestScheduler(context) }

    val news: NewsRepository by lazy {
        OfflineFirstNewsRepository(
            remote = remote,
            dao = NewsDatabase.create(context).newsDao(),
            currentLanguage = { settings.settings.first().language },
        )
    }
}

private fun defaultRemoteSource() = GNewsRemoteSource(
    api = NetworkFactory.createApi(BuildConfig.GNEWS_BASE_URL, BuildConfig.GNEWS_API_KEY),
    hasApiKey = BuildConfig.GNEWS_API_KEY.isNotBlank(),
)
