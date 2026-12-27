package com.group6.newstracker.digest

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.group6.newstracker.NewsApp
import java.time.LocalDate
import kotlinx.coroutines.flow.first

class DigestWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as NewsApp).container
        val settings = container.settings.settings.first()
        val isManual = inputData.getBoolean(KEY_MANUAL, false)

        // Выключенный день пропускаем до обращения к сети. Кнопка «Прислать сейчас» работает всегда.
        if (!isManual && LocalDate.now().dayOfWeek !in settings.digestDays) return Result.success()
        val categories = settings.digestCategories

        // Ошибка обновления не мешает дайджесту: возьмём то, что уже есть в базе.
        categories.forEach { container.news.refresh(it, force = false) }

        val articles = container.news.getUnread(categories, MAX_HEADLINES)
        if (articles.isNotEmpty() || isManual) {
            DigestNotifier(applicationContext).show(articles)
        }
        return Result.success()
    }

    companion object {
        const val KEY_MANUAL = "manual"
        const val MAX_HEADLINES = 5
    }
}
