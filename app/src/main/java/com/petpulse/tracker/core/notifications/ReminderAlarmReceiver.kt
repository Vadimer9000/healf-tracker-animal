package com.petpulse.tracker.core.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.petpulse.tracker.MainActivity
import com.petpulse.tracker.R
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.preferences.PremiumPolicy
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalTime

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (!ReminderScheduler.canPostNotifications(context)) return
        NotificationChannels.ensureCreated(context)

        val occurrenceKey = intent.getStringExtra(ReminderScheduler.EXTRA_OCCURRENCE_KEY) ?: return
        val petUuid = intent.getStringExtra(ReminderScheduler.EXTRA_PET_UUID) ?: return
        val petName = intent.getStringExtra(ReminderScheduler.EXTRA_PET_NAME).orEmpty()
        val sourceType = intent.getStringExtra(ReminderScheduler.EXTRA_SOURCE_TYPE).orEmpty()
        val sourceUuid = intent.getStringExtra(ReminderScheduler.EXTRA_SOURCE_UUID).orEmpty()
        val scheduledAt = intent.getLongExtra(ReminderScheduler.EXTRA_SCHEDULED_AT, System.currentTimeMillis())
        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE).orEmpty()
        val detail = intent.getStringExtra(ReminderScheduler.EXTRA_DETAIL).orEmpty()
        val priorityName = intent.getStringExtra(ReminderScheduler.EXTRA_PRIORITY).orEmpty()

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val entryPoint = runCatching {
                    EntryPointAccessors.fromApplication(
                        appContext,
                        CareEntryPoint::class.java
                    )
                }.getOrNull()
                val isPremium = runCatching {
                    entryPoint?.accountSessionStore()?.current()?.isPremium ?: false
                }.getOrDefault(false)
                val prefs = runCatching {
                    entryPoint?.userPreferencesRepository()?.current()
                }.getOrNull()

                val snoozeMinutes = if (isPremium) {
                    prefs?.snoozeMinutes ?: PremiumPolicy.FREE_SNOOZE_MINUTES
                } else {
                    PremiumPolicy.FREE_SNOOZE_MINUTES
                }
                val snoozeLabel = when {
                    snoozeMinutes % 60 == 0 -> "+${snoozeMinutes / 60} ч"
                    else -> "+$snoozeMinutes мин"
                }

                val inQuietHours = if (isPremium) {
                    prefs?.let {
                        it.quietHoursEnabled && isMinuteInQuietWindow(
                            nowMinutes = LocalTime.now().let { t -> t.hour * 60 + t.minute },
                            startMinutes = it.quietHoursStartMinutes,
                            endMinutes = it.quietHoursEndMinutes
                        )
                    } ?: false
                } else {
                    false
                }

                val priority = ReminderPriority.entries.firstOrNull { it.name == priorityName }
                    ?: ReminderPriority.REGULAR
                val channelId = when (priority) {
                    ReminderPriority.CRITICAL -> NotificationChannels.CHANNEL_CRITICAL
                    ReminderPriority.REGULAR -> NotificationChannels.CHANNEL_REGULAR
                    ReminderPriority.ADVANCE -> NotificationChannels.CHANNEL_ADVANCE
                }
                val notifPriority = when {
                    priority == ReminderPriority.CRITICAL -> NotificationCompat.PRIORITY_HIGH
                    inQuietHours -> NotificationCompat.PRIORITY_LOW
                    else -> NotificationCompat.PRIORITY_DEFAULT
                }
                val notificationId = occurrenceKey.hashCode()

                val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(NotificationDeepLink.EXTRA_OPEN_ROUTE, NotificationDeepLink.ROUTE_TODAY)
                    putExtra(NotificationDeepLink.EXTRA_PET_UUID, petUuid)
                }
                val openAppPending = PendingIntent.getActivity(
                    appContext,
                    notificationId,
                    openAppIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val completeIntent = Intent(appContext, ReminderActionReceiver::class.java).apply {
                    action = ReminderActionReceiver.ACTION_COMPLETE
                    putExtra(ReminderScheduler.EXTRA_OCCURRENCE_KEY, occurrenceKey)
                    putExtra(ReminderScheduler.EXTRA_PET_UUID, petUuid)
                    putExtra(ReminderScheduler.EXTRA_SOURCE_TYPE, sourceType)
                    putExtra(ReminderScheduler.EXTRA_SOURCE_UUID, sourceUuid)
                    putExtra(ReminderScheduler.EXTRA_SCHEDULED_AT, scheduledAt)
                    putExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, notificationId)
                }
                val completePending = PendingIntent.getBroadcast(
                    appContext,
                    notificationId xor 0x1001,
                    completeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val snoozeIntent = Intent(appContext, ReminderActionReceiver::class.java).apply {
                    action = ReminderActionReceiver.ACTION_SNOOZE_1H
                    putExtra(ReminderScheduler.EXTRA_OCCURRENCE_KEY, occurrenceKey)
                    putExtra(ReminderScheduler.EXTRA_PET_UUID, petUuid)
                    putExtra(ReminderScheduler.EXTRA_SOURCE_TYPE, sourceType)
                    putExtra(ReminderScheduler.EXTRA_SOURCE_UUID, sourceUuid)
                    putExtra(ReminderScheduler.EXTRA_SCHEDULED_AT, scheduledAt)
                    putExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, notificationId)
                }
                val snoozePending = PendingIntent.getBroadcast(
                    appContext,
                    notificationId xor 0x2002,
                    snoozeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val contentTitle = if (petName.isNotBlank()) "$petName · $title" else title
                val builder = NotificationCompat.Builder(appContext, channelId)
                    .setSmallIcon(R.drawable.ic_stat_petpulse)
                    .setContentTitle(contentTitle)
                    .setContentText(detail)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
                    .setPriority(notifPriority)
                    .setAutoCancel(true)
                    .setContentIntent(openAppPending)
                    .addAction(0, "Выполнено", completePending)
                    .addAction(0, snoozeLabel, snoozePending)

                if (inQuietHours && priority != ReminderPriority.CRITICAL) {
                    builder.setSilent(true)
                }

                runCatching {
                    NotificationManagerCompat.from(appContext).notify(notificationId, builder.build())
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun isMinuteInQuietWindow(nowMinutes: Int, startMinutes: Int, endMinutes: Int): Boolean {
            if (startMinutes == endMinutes) return false
            return if (startMinutes < endMinutes) {
                nowMinutes in startMinutes until endMinutes
            } else {
                nowMinutes >= startMinutes || nowMinutes < endMinutes
            }
        }
    }
}
