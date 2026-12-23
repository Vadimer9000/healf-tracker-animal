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

        val priority = ReminderPriority.entries.firstOrNull { it.name == priorityName }
            ?: ReminderPriority.REGULAR
        val channelId = when (priority) {
            ReminderPriority.CRITICAL -> NotificationChannels.CHANNEL_CRITICAL
            ReminderPriority.REGULAR -> NotificationChannels.CHANNEL_REGULAR
            ReminderPriority.ADVANCE -> NotificationChannels.CHANNEL_ADVANCE
        }
        val notifPriority = when (priority) {
            ReminderPriority.CRITICAL -> NotificationCompat.PRIORITY_HIGH
            ReminderPriority.REGULAR -> NotificationCompat.PRIORITY_DEFAULT
            ReminderPriority.ADVANCE -> NotificationCompat.PRIORITY_DEFAULT
        }
        val notificationId = occurrenceKey.hashCode()

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val completeIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderActionReceiver.ACTION_COMPLETE
            putExtra(ReminderScheduler.EXTRA_OCCURRENCE_KEY, occurrenceKey)
            putExtra(ReminderScheduler.EXTRA_PET_UUID, petUuid)
            putExtra(ReminderScheduler.EXTRA_SOURCE_TYPE, sourceType)
            putExtra(ReminderScheduler.EXTRA_SOURCE_UUID, sourceUuid)
            putExtra(ReminderScheduler.EXTRA_SCHEDULED_AT, scheduledAt)
            putExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val completePending = PendingIntent.getBroadcast(
            context,
            notificationId + 1,
            completeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderActionReceiver::class.java).apply {
            action = ReminderActionReceiver.ACTION_SNOOZE_1H
            putExtra(ReminderScheduler.EXTRA_OCCURRENCE_KEY, occurrenceKey)
            putExtra(ReminderScheduler.EXTRA_PET_UUID, petUuid)
            putExtra(ReminderScheduler.EXTRA_SOURCE_TYPE, sourceType)
            putExtra(ReminderScheduler.EXTRA_SOURCE_UUID, sourceUuid)
            putExtra(ReminderScheduler.EXTRA_SCHEDULED_AT, scheduledAt)
            putExtra(ReminderScheduler.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val snoozePending = PendingIntent.getBroadcast(
            context,
            notificationId + 2,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentTitle = if (petName.isNotBlank()) "$petName · $title" else title
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(contentTitle)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(notifPriority)
            .setAutoCancel(true)
            .setContentIntent(openAppPending)
            .addAction(0, "Выполнено", completePending)
            .addAction(0, "+1 час", snoozePending)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}
