package com.petpulse.tracker.core.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.android.EntryPointAccessors
import java.util.concurrent.TimeUnit

/**
 * Periodically checks for expired temporary foods and runs safe, idempotent
 * auto-deduction for active foods with autoDeductEnabled = true.
 */
class FoodAutoDeductWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return runCatching {
            val entryPoint = EntryPointAccessors.fromApplication(
                applicationContext,
                CareEntryPoint::class.java
            )
            entryPoint.careRepository().runFoodAutoMaintenance()
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "petpulse_food_auto_deduct_periodic"

        fun schedulePeriodicWork(context: Context) {
            runCatching {
                val request = PeriodicWorkRequestBuilder<FoodAutoDeductWorker>(
                    3,
                    TimeUnit.HOURS
                ).build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    PERIODIC_WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request
                )
            }
        }
    }
}
