package com.petpulse.tracker.core.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.hilt.android.EntryPointAccessors

class RescheduleRemindersWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val entryPoint = EntryPointAccessors.fromApplication(applicationContext, CareEntryPoint::class.java)
            val scheduler = entryPoint.reminderScheduler()
            scheduler.rescheduleAllSuspend()
            scheduler.checkAndPostAdvanceNotifications()
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}
