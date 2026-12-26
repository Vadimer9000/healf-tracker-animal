package com.petpulse.tracker.core.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.petpulse.tracker.MainActivity
import com.petpulse.tracker.R
import com.petpulse.tracker.core.domain.vitals.WeightAlertAnalyzer
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.WeightRecord

object WeightAlertNotifier {

    fun checkAndNotify(
        context: Context,
        pet: Pet,
        allPetWeights: List<WeightRecord>,
        editedRecordedAtMillis: Long? = null
    ): String? {
        if (editedRecordedAtMillis != null) {
            val latestRecordedAt = allPetWeights.maxOfOrNull { it.recordedAt }
            // Do not fire alarm when editing or backdating an older archived measurement
            if (latestRecordedAt != null && editedRecordedAtMillis < latestRecordedAt) {
                return null
            }
        }
        val analysis = WeightAlertAnalyzer.analyze(
            records = allPetWeights,
            preset = SpeciesPresets.forSpecies(pet.species),
            customWeightDropPercent = pet.customWeightDropPercent,
            targetMinGrams = pet.targetWeightMinGrams,
            targetMaxGrams = pet.targetWeightMaxGrams
        )
        val alertMessage = WeightAlertAnalyzer.buildAlertMessage(pet, analysis) ?: return null
        postNotification(context, pet, alertMessage)
        return alertMessage
    }

    private fun postNotification(context: Context, pet: Pet, message: String) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        NotificationChannels.ensureCreated(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(NotificationDeepLink.EXTRA_OPEN_ROUTE, NotificationDeepLink.ROUTE_TODAY)
            putExtra(NotificationDeepLink.EXTRA_PET_UUID, pet.uuid)
        }
        val requestCode = pet.uuid.hashCode() xor 0x57414C54
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_CRITICAL)
            .setSmallIcon(R.drawable.ic_stat_petpulse)
            .setContentTitle("Тревожный вес: ${pet.name}")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
        }
    }
}
