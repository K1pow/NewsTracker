package com.group6.newstracker.digest

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.time.Duration
import java.time.LocalTime
import java.time.ZonedDateTime

interface DigestScheduler {
    fun schedule(time: LocalTime)
    fun cancel()

    /** Дайджест сразу, не дожидаясь утра. */
    fun sendNow()
}

class WorkManagerDigestScheduler(context: Context) : DigestScheduler {
    private val workManager = WorkManager.getInstance(context)

    // Условия «нужен интернет» нет намеренно: без сети дайджест соберётся из кэша.
    override fun schedule(time: LocalTime) {
        val request = PeriodicWorkRequestBuilder<DigestWorker>(Duration.ofDays(1))
            .setInitialDelay(delayUntil(time, ZonedDateTime.now()))
            .build()
        workManager.enqueueUniquePeriodicWork(
            DAILY_WORK,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            request,
        )
    }

    override fun cancel() {
        workManager.cancelUniqueWork(DAILY_WORK)
    }

    override fun sendNow() {
        val request = OneTimeWorkRequestBuilder<DigestWorker>()
            .setInputData(workDataOf(DigestWorker.KEY_MANUAL to true))
            .build()
        workManager.enqueueUniqueWork(MANUAL_WORK, ExistingWorkPolicy.KEEP, request)
    }

    companion object {
        const val DAILY_WORK = "daily_digest"
        const val MANUAL_WORK = "manual_digest"
    }
}
