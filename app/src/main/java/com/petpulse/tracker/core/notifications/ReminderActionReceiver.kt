package com.petpulse.tracker.core.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.petpulse.tracker.core.model.TaskSourceType
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != ACTION_COMPLETE && action != ACTION_SNOOZE_1H) return

        val occurrenceKey = intent.getStringExtra(ReminderScheduler.EXTRA_OCCURRENCE_KEY) ?: return
        val petUuid = intent.getStringExtra(ReminderScheduler.EXTRA_PET_UUID) ?: return
        val sourceTypeName = intent.getStringExtra(ReminderScheduler.EXTRA_SOURCE_TYPE).orEmpty()
        val sourceUuid = intent.getStringExtra(ReminderScheduler.EXTRA_SOURCE_UUID).orEmpty()
        val scheduledAt = intent.getLongExtra(ReminderScheduler.EXTRA_SCHEDULED_AT, System.currentTimeMillis())
        val notificationId = intent.getIntExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, occurrenceKey.hashCode())
        val sourceType = TaskSourceType.entries.firstOrNull { it.name == sourceTypeName }
            ?: TaskSourceType.MEDICATION

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val entryPoint = EntryPointAccessors.fromApplication(appContext, CareEntryPoint::class.java)
                val repo = entryPoint.careRepository()
                when (action) {
                    ACTION_COMPLETE -> repo.markTaskCompleted(
                        petUuid = petUuid,
                        occurrenceKey = occurrenceKey,
                        sourceType = sourceType,
                        sourceUuid = sourceUuid,
                        scheduledAt = scheduledAt
                    )
                    ACTION_SNOOZE_1H -> {
                        val snoozeMinutes = runCatching {
                            entryPoint.userPreferencesRepository().current().snoozeMinutes
                        }.getOrDefault(60)
                        val snoozeMillis = snoozeMinutes.coerceIn(5, 240) * 60L * 1000L
                        repo.markTaskSnoozed(
                            petUuid = petUuid,
                            occurrenceKey = occurrenceKey,
                            sourceType = sourceType,
                            sourceUuid = sourceUuid,
                            scheduledAt = scheduledAt,
                            snoozedUntil = System.currentTimeMillis() + snoozeMillis
                        )
                    }
                }
                NotificationManagerCompat.from(appContext).cancel(notificationId)
                entryPoint.reminderScheduler().rescheduleAllSuspend()
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_COMPLETE = "com.petpulse.tracker.action.COMPLETE_TASK"
        const val ACTION_SNOOZE_1H = "com.petpulse.tracker.action.SNOOZE_TASK_1H"
    }
}
