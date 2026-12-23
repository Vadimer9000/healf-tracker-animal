package com.petpulse.tracker.core.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.petpulse.tracker.MainActivity
import com.petpulse.tracker.R
import com.petpulse.tracker.core.database.CareDao
import com.petpulse.tracker.core.database.PetDao
import com.petpulse.tracker.core.database.ReminderRescheduler
import com.petpulse.tracker.core.database.toDomain
import com.petpulse.tracker.core.domain.care.FoodFeedingLogic
import com.petpulse.tracker.core.domain.care.FoodStockEstimator
import com.petpulse.tracker.core.domain.care.TodayTaskGenerator
import com.petpulse.tracker.core.domain.care.VaccinationReminderPlanner
import com.petpulse.tracker.core.model.ReminderPriority
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val petDao: PetDao,
    private val careDao: CareDao
) : ReminderRescheduler {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun rescheduleAll() {
        scope.launch {
            runCatching { rescheduleAllSuspend() }
        }
    }

    suspend fun rescheduleAllSuspend() {
        NotificationChannels.ensureCreated(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        // Cancel previously scheduled alarms cleanly
        val previousCodes = prefs.getStringSet(KEY_SCHEDULED_CODES, emptySet()).orEmpty()
        previousCodes.forEach { raw ->
            raw.toIntOrNull()?.let { code ->
                val cancelIntent = Intent(context, ReminderAlarmReceiver::class.java)
                val pi = PendingIntent.getBroadcast(
                    context,
                    code,
                    cancelIntent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (pi != null) {
                    alarmManager.cancel(pi)
                    pi.cancel()
                }
            }
        }

        val nowMillis = System.currentTimeMillis()
        val horizonMillis = nowMillis + HORIZON_MILLIS
        val zoneId = ZoneId.systemDefault()

        val pets = petDao.observeActivePets().first().map { it.toDomain() }
        if (pets.isEmpty()) {
            prefs.edit().putStringSet(KEY_SCHEDULED_CODES, emptySet()).apply()
            return
        }

        val schedules = careDao.getActiveMedicationSchedules().map { it.toDomain() }
        val preventatives = careDao.getAllPreventatives().map { it.toDomain() }
        val foodProfiles = careDao.getCurrentFoodProfiles().map { it.toDomain() }
        val foodTransitions = careDao.getActiveFoodTransitions().map { it.toDomain() }
        val logs = careDao.getTaskActionLogsSince(nowMillis - 3L * DAY_MILLIS).map { it.toDomain() }

        val upcoming = TodayTaskGenerator.generateUpcomingTasks(
            fromMillis = nowMillis,
            horizonMillis = horizonMillis,
            zoneId = zoneId,
            pets = pets,
            medicationSchedules = schedules,
            preventatives = preventatives,
            foodProfiles = foodProfiles,
            foodTransitions = foodTransitions,
            actionLogs = logs
        )

        val scheduledCodes = HashSet<String>()
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }

        upcoming.forEach { task ->
            val requestCode = task.occurrenceKey.hashCode()
            val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
                putExtra(EXTRA_OCCURRENCE_KEY, task.occurrenceKey)
                putExtra(EXTRA_PET_UUID, task.petUuid)
                putExtra(EXTRA_PET_NAME, task.petName)
                putExtra(EXTRA_SOURCE_TYPE, task.sourceType.name)
                putExtra(EXTRA_SOURCE_UUID, task.sourceUuid)
                putExtra(EXTRA_SCHEDULED_AT, task.scheduledAtMillis)
                putExtra(EXTRA_TITLE, task.title)
                putExtra(EXTRA_DETAIL, task.dosageOrDetail ?: task.subtitle)
                putExtra(EXTRA_PRIORITY, task.priority.name)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val triggerAt = task.effectiveAtMillis
            val useExact = task.priority == ReminderPriority.CRITICAL && canExact
            runCatching {
                if (useExact) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                }
            }.onFailure {
                // Safe fallback if exact alarm permission was revoked mid-flight
                runCatching {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pendingIntent
                    )
                }
            }
            scheduledCodes.add(requestCode.toString())
        }

        prefs.edit().putStringSet(KEY_SCHEDULED_CODES, scheduledCodes).apply()
    }

    suspend fun checkAndPostAdvanceNotifications() {
        if (!canPostNotifications(context)) return
        NotificationChannels.ensureCreated(context)

        val todayEpochDay = LocalDate.now().toEpochDay()
        val pets = petDao.observeActivePets().first().map { it.toDomain() }
        val petsById = pets.associateBy { it.uuid }
        if (petsById.isEmpty()) return

        val manager = NotificationManagerCompat.from(context)

        // 1. Low food stock (only effective active food per pet — paused main food is ignored)
        val foodProfiles = careDao.getCurrentFoodProfiles().map { it.toDomain() }
        foodProfiles.groupBy { it.petUuid }.forEach { (petUuid, petFoods) ->
            val pet = petsById[petUuid] ?: return@forEach
            val profile = FoodFeedingLogic.resolveActiveFoodState(petFoods, todayEpochDay).effectiveFood
                ?: return@forEach
            val estimate = FoodStockEstimator.estimate(profile) ?: return@forEach
            if (estimate.daysLeft <= 5 && estimate.isLowStock) {
                val dedupKey = "adv_food_${profile.uuid}_$todayEpochDay"
                if (prefs.getBoolean(dedupKey, false)) return@forEach
                val notifText = "${pet.name}: корма «${profile.brandName}» осталось примерно на ${estimate.daysLeft} дн."
                postSimpleAdvanceNotification(
                    manager = manager,
                    notificationId = dedupKey.hashCode(),
                    title = "Заканчивается корм",
                    body = notifText
                )
                prefs.edit().putBoolean(dedupKey, true).apply()
            }
        }

        // 2. Auto-deworming & clinic booking dates for vaccinations
        val preventatives = careDao.getAllPreventatives().map { it.toDomain() }
        preventatives.forEach { record ->
            val pet = petsById[record.petUuid] ?: return@forEach
            val plan = VaccinationReminderPlanner.plan(record) ?: return@forEach

            if (plan.dewormingEpochDay == todayEpochDay) {
                val dedupKey = "adv_dew_${record.uuid}_$todayEpochDay"
                if (!prefs.getBoolean(dedupKey, false)) {
                    postSimpleAdvanceNotification(
                        manager = manager,
                        notificationId = dedupKey.hashCode(),
                        title = "Пора дать глистогонное",
                        body = "${pet.name}: подготовка к прививке «${record.title}»"
                    )
                    prefs.edit().putBoolean(dedupKey, true).apply()
                }
            }

            if (plan.clinicBookingEpochDay == todayEpochDay) {
                val dedupKey = "adv_clinic_${record.uuid}_$todayEpochDay"
                if (!prefs.getBoolean(dedupKey, false)) {
                    postSimpleAdvanceNotification(
                        manager = manager,
                        notificationId = dedupKey.hashCode(),
                        title = "Запишитесь в клинику",
                        body = "${pet.name}: прививка «${record.title}» через 7 дней"
                    )
                    prefs.edit().putBoolean(dedupKey, true).apply()
                }
            }
        }
    }

    private fun postSimpleAdvanceNotification(
        manager: NotificationManagerCompat,
        notificationId: Int,
        title: String,
        body: String
    ) {
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val tapPending = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_ADVANCE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(tapPending)
            .build()

        runCatching { manager.notify(notificationId, notification) }
    }

    companion object {
        private const val PREFS_NAME = "petpulse_alarm_prefs"
        private const val KEY_SCHEDULED_CODES = "scheduled_codes"
        private const val HORIZON_MILLIS = 24L * 60L * 60L * 1000L
        private const val DAY_MILLIS = 24L * 60L * 60L * 1000L
        private const val PERIODIC_WORK_NAME = "petpulse_reschedule_reminders"

        const val EXTRA_OCCURRENCE_KEY = "extra_occurrence_key"
        const val EXTRA_PET_UUID = "extra_pet_uuid"
        const val EXTRA_PET_NAME = "extra_pet_name"
        const val EXTRA_SOURCE_TYPE = "extra_source_type"
        const val EXTRA_SOURCE_UUID = "extra_source_uuid"
        const val EXTRA_SCHEDULED_AT = "extra_scheduled_at"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_DETAIL = "extra_detail"
        const val EXTRA_PRIORITY = "extra_priority"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"

        fun canPostNotifications(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }

        fun schedulePeriodicWork(context: Context) {
            runCatching {
                val request = PeriodicWorkRequestBuilder<RescheduleRemindersWorker>(
                    12,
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
