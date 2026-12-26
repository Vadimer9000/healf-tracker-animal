package com.petpulse.tracker.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

object NotificationChannels {
    const val CHANNEL_CRITICAL = "petpulse_critical"
    const val CHANNEL_REGULAR = "petpulse_regular"
    const val CHANNEL_ADVANCE = "petpulse_advance"
    const val CHANNEL_AI_REPLIES = "petpulse_ai_replies"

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
            description = "Прививки, глистогонка, обработки, визиты в клинику и заканчивающийся корм"
            enableVibration(false)
            setShowBadge(true)
        }

        val aiReplies = NotificationChannel(
            CHANNEL_AI_REPLIES,
            "Ответы ИИ в чате",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Уведомления о готовности ответа ИИ-ассистента"
            enableVibration(true)
            setShowBadge(true)
        }

        manager.createNotificationChannels(listOf(critical, regular, advance, aiReplies))
    }
}
