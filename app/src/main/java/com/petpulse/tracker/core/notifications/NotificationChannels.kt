package com.petpulse.tracker.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object NotificationChannels {
    const val CHANNEL_CRITICAL = "petpulse_critical"
    const val CHANNEL_REGULAR = "petpulse_regular"
    const val CHANNEL_ADVANCE = "petpulse_advance"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val critical = NotificationChannel(
            CHANNEL_CRITICAL,
            "Критические лекарства",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Антибиотики, инсулин и препараты строгого графика"
            enableVibration(true)
            setShowBadge(true)
        }

        val regular = NotificationChannel(
            CHANNEL_REGULAR,
            "Уход и расписание",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Обычные лекарства, кормления и регулярные процедуры"
            enableVibration(false)
            setShowBadge(true)
        }

        val advance = NotificationChannel(
            CHANNEL_ADVANCE,
            "Заблаговременные напоминания",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Прививки, авто-глистогонка и заканчивающийся корм"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }

        manager.createNotificationChannels(listOf(critical, regular, advance))
    }
}
