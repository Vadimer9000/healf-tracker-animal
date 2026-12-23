package com.petpulse.tracker.core.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.petpulse.tracker.core.notifications.CareEntryPoint
import dagger.hilt.android.EntryPointAccessors
import java.util.concurrent.TimeUnit

class BackgroundSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            CareEntryPoint::class.java
        )
        val session = entryPoint.accountSessionStore().current()
        if (!session.canUseCloudFeatures) {
            return Result.success()
        }
        return when (val outcome = entryPoint.syncEngine().syncNow()) {
            is SyncOutcome.Success -> Result.success()
            is SyncOutcome.Skipped -> Result.success()
            is SyncOutcome.PremiumRequired -> {
                cancelPeriodicSync(applicationContext)
                Result.success()
            }
            is SyncOutcome.Error -> {
                if (outcome.isTokenRevoked) Result.success() else Result.retry()
            }
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "petpulse_cloud_delta_sync_periodic"
        private const val IMMEDIATE_WORK_NAME = "petpulse_cloud_delta_sync_now"

        private val networkConstraints: Constraints
            get() = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

        fun schedulePeriodicSync(context: Context) {
            val request = PeriodicWorkRequestBuilder<BackgroundSyncWorker>(30, TimeUnit.MINUTES)
                .setConstraints(networkConstraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun cancelPeriodicSync(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK_NAME)
        }

        fun triggerImmediateSync(context: Context) {
            val request = OneTimeWorkRequestBuilder<BackgroundSyncWorker>()
                .setConstraints(networkConstraints)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
