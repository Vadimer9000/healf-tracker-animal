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
import com.petpulse.tracker.core.database.ClinicDao
import com.petpulse.tracker.core.database.PetDao
import com.petpulse.tracker.core.database.ReminderRescheduler
import com.petpulse.tracker.core.database.toDomain
import com.petpulse.tracker.core.domain.care.FoodFeedingLogic
import com.petpulse.tracker.core.domain.care.FoodStockEstimator
import com.petpulse.tracker.core.domain.care.TodayTaskGenerator
import com.petpulse.tracker.core.domain.care.VaccinationReminderPlanner
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.model.TaskSourceType
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.preferences.PremiumPolicy
import com.petpulse.tracker.core.preferences.ReminderLeadDaysCodec
import com.petpulse.tracker.core.preferences.UserPreferences
import com.petpulse.tracker.core.preferences.UserPreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val petDao: PetDao,
    private val careDao: CareDao,
    private val clinicDao: ClinicDao,
    private val preferencesRepository: UserPreferencesRepository,
    private val sessionStore: AccountSessionStore
) : ReminderRescheduler {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val rescheduleMutex = Mutex()
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun rescheduleAll() {
        scope.launch {
            runCatching { rescheduleAllSuspend() }
        }
    }

    suspend fun rescheduleAllSuspend() = rescheduleMutex.withLock {
        NotificationChannels.ensureCreated(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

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

        val userPrefs = runCatching { preferencesRepository.current() }.getOrDefault(UserPreferences())
        val isPremium = runCatching { sessionStore.current().isPremium }.getOrDefault(false)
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
        val visits = clinicDao.getAllVisitsIncludingDeleted().map { it.toDomain() }.filter { !it.isDeleted }

        val upcoming = TodayTaskGenerator.generateUpcomingTasks(
            fromMillis = nowMillis,
            horizonMillis = horizonMillis,
            zoneId = zoneId,
            pets = pets,
            medicationSchedules = schedules,
            preventatives = preventatives,
            foodProfiles = foodProfiles,
            foodTransitions = foodTransitions,
            actionLogs = logs,
            vetVisits = visits
        ).filter { task ->
            when (task.sourceType) {
                TaskSourceType.MEDICATION -> userPrefs.notifyMedicationsEnabled
                TaskSourceType.VACCINATION -> userPrefs.notifyVaccinationsEnabled
                TaskSourceType.CLINIC_BOOKING_AUTO -> isPremium && userPrefs.notifyVaccinationsEnabled
                TaskSourceType.FOOD_FEEDING, TaskSourceType.FOOD_TRANSITION -> isPremium && userPrefs.notifyFeedingsEnabled
                TaskSourceType.DEWORMING_AUTO -> isPremium && userPrefs.notifyDewormingEnabled
                TaskSourceType.PREVENTATIVE -> isPremium && userPrefs.notifyCareEventsEnabled
                TaskSourceType.VET_VISIT -> isPremium && userPrefs.notifyVetVisitsEnabled
            }
        }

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
        pruneOldDedupKeys(Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate().toEpochDay())
    }

    private fun pruneOldDedupKeys(todayEpochDay: Long) {
        val cutoffDay = todayEpochDay - 30L
        val editor = prefs.edit()
        var changed = false
        val daySuffixRe = Regex("""_(\d{4,6})$""")
        prefs.all.keys.forEach { key ->
            if (!key.startsWith("adv_")) return@forEach
            val day = daySuffixRe.find(key)?.groupValues?.get(1)?.toLongOrNull() ?: return@forEach
            if (day < cutoffDay) {
                editor.remove(key)
                changed = true
            }
        }
        if (changed) editor.apply()
    }

    suspend fun checkAndPostAdvanceNotifications() {
        if (!canPostNotifications(context)) return
        NotificationChannels.ensureCreated(context)

        val userPrefs = runCatching { preferencesRepository.current() }.getOrDefault(UserPreferences())
        val isPremium = runCatching { sessionStore.current().isPremium }.getOrDefault(false)
        val nowMinutes = LocalTime.now().let { it.hour * 60 + it.minute }
        val effectiveAdvanceMinutes = if (isPremium) {
            userPrefs.advanceNotifyTimeMinutes
        } else {
            PremiumPolicy.FREE_ADVANCE_NOTIFY_MINUTES
        }
        // Wait until user's configured morning advance-notification time (never blast at 03:00!)
        if (nowMinutes < effectiveAdvanceMinutes) return
        if (isPremium && userPrefs.quietHoursEnabled && ReminderAlarmReceiver.isMinuteInQuietWindow(
                nowMinutes = nowMinutes,
                startMinutes = userPrefs.quietHoursStartMinutes,
                endMinutes = userPrefs.quietHoursEndMinutes
            )
        ) {
            return
        }

        val zoneId = ZoneId.systemDefault()
        val todayEpochDay = LocalDate.now(zoneId).toEpochDay()
        val pets = petDao.observeActivePets().first().map { it.toDomain() }
        val petsById = pets.associateBy { it.uuid }
        if (petsById.isEmpty()) return

        val manager = NotificationManagerCompat.from(context)

        // 1. Low food stock (Premium)
        if (isPremium && userPrefs.notifyLowFoodEnabled) {
            val threshold = userPrefs.lowFoodDaysThreshold.coerceIn(1, 30)
            val foodProfiles = careDao.getCurrentFoodProfiles().map { it.toDomain() }
            foodProfiles.groupBy { it.petUuid }.forEach { (petUuid, petFoods) ->
                val pet = petsById[petUuid] ?: return@forEach
                val profile = FoodFeedingLogic.resolveActiveFoodState(petFoods, todayEpochDay).effectiveFood
                    ?: return@forEach
                val estimate = FoodStockEstimator.estimate(profile) ?: return@forEach
                if (estimate.daysLeft <= threshold) {
                    val dedupKey = "adv_food_${profile.uuid}_$todayEpochDay"
                    if (!prefs.getBoolean(dedupKey, false)) {
                        postAdvanceNotification(
                            manager = manager,
                            notificationId = dedupKey.hashCode(),
                            title = "Заканчивается корм",
                            body = "${pet.name}: «${profile.brandName}» хватит примерно на ${estimate.daysLeft} дн.",
                            route = NotificationDeepLink.ROUTE_CARE,
                            petUuid = pet.uuid
                        )
                        prefs.edit().putBoolean(dedupKey, true).apply()
                    }
                }
            }
        }

        // 2. Preventatives: vaccinations, auto-deworming, clinic booking, deworming, flea/tick, grooming/care
        val preventatives = careDao.getAllPreventatives().map { it.toDomain() }.filter { !it.isDeleted }
        preventatives.forEach { record ->
            val pet = petsById[record.petUuid] ?: return@forEach
            val dueDay = record.nextDueDateEpochDay ?: return@forEach
            if (dueDay < todayEpochDay) return@forEach
            val daysUntil = (dueDay - todayEpochDay).toInt()

            if (record.type == PreventativeType.VACCINATION) {
                if (isPremium) {
                    val plan = VaccinationReminderPlanner.plan(
                        record = record,
                        globalClinicBookingEnabled = userPrefs.vaccinationClinicBookingEnabled,
                        globalClinicBookingDaysBefore = userPrefs.vaccinationClinicBookingDays
                    )
                    val dewDay = plan?.dewormingEpochDay
                    if (userPrefs.notifyDewormingEnabled && dewDay != null && todayEpochDay >= dewDay && daysUntil >= 1) {
                        val dedupKey = "adv_dew_${record.uuid}_${dueDay}"
                        if (!prefs.getBoolean(dedupKey, false)) {
                            postAdvanceNotification(
                                manager = manager,
                                notificationId = dedupKey.hashCode(),
                                title = "Пора дать глистогонное",
                                body = "${pet.name}: подготовка к прививке «${record.title}» (прививка через $daysUntil дн.)",
                                route = NotificationDeepLink.ROUTE_CALENDAR,
                                petUuid = pet.uuid
                            )
                            prefs.edit().putBoolean(dedupKey, true).apply()
                        }
                    }
                    val bookDay = plan?.clinicBookingEpochDay
                    if (userPrefs.notifyVaccinationsEnabled && bookDay != null && todayEpochDay >= bookDay && daysUntil >= 1) {
                        val dedupKey = "adv_clinic_${record.uuid}_${dueDay}"
                        if (!prefs.getBoolean(dedupKey, false)) {
                            postAdvanceNotification(
                                manager = manager,
                                notificationId = dedupKey.hashCode(),
                                title = "Запишитесь в клинику",
                                body = "${pet.name}: прививка «${record.title}» через $daysUntil дн.",
                                route = NotificationDeepLink.ROUTE_CALENDAR,
                                petUuid = pet.uuid
                            )
                            prefs.edit().putBoolean(dedupKey, true).apply()
                        }
                    }
                }
            }

            if (!isPremium && record.type != PreventativeType.VACCINATION) {
                return@forEach
            }
            val (globalEnabled, globalCsv) = leadPolicyForPreventative(record, userPrefs)
            val isExplicitlyDisabled = record.reminderLeadDaysCsv?.equals(ReminderLeadDaysCodec.DISABLED_TOKEN, ignoreCase = true) == true
            if (!isExplicitlyDisabled && (record.reminderLeadDaysCsv != null || globalEnabled)) {
                val effectiveCsv = if (isPremium) {
                    record.reminderLeadDaysCsv ?: globalCsv
                } else {
                    PremiumPolicy.FREE_VACCINATION_LEAD_DAYS_CSV
                }
                val leads = ReminderLeadDaysCodec.parse(effectiveCsv)
                // Fire the tightest matching lead window once (catch-up safe across missed worker runs)
                val matchingLead = leads.filter { daysUntil <= it }.minOrNull()
                if (matchingLead != null) {
                    val dedupKey = "adv_prev_${record.uuid}_${dueDay}_lead_$matchingLead"
                    if (!prefs.getBoolean(dedupKey, false)) {
                        val whenText = if (daysUntil == 0) "сегодня" else "через $daysUntil дн."
                        postAdvanceNotification(
                            manager = manager,
                            notificationId = dedupKey.hashCode(),
                            title = "${record.type.labelRu}: $whenText",
                            body = "${pet.name}: ${record.title.ifBlank { record.type.labelRu }}",
                            route = NotificationDeepLink.ROUTE_CALENDAR,
                            petUuid = pet.uuid
                        )
                        prefs.edit().putBoolean(dedupKey, true).apply()
                    }
                }
            }
        }

        // 3. Scheduled future vet visits (Premium)
        if (!isPremium) return
        val visits = clinicDao.getAllVisitsIncludingDeleted().map { it.toDomain() }.filter { !it.isDeleted }
        visits.forEach { visit ->
            val pet = petsById[visit.petUuid] ?: return@forEach
            val visitDate = Instant.ofEpochMilli(visit.visitedAt).atZone(zoneId).toLocalDate()
            val visitEpochDay = visitDate.toEpochDay()
            if (visitEpochDay < todayEpochDay) return@forEach
            val daysUntil = (visitEpochDay - todayEpochDay).toInt()
            val isExplicitlyDisabled = visit.reminderLeadDaysCsv?.equals(ReminderLeadDaysCodec.DISABLED_TOKEN, ignoreCase = true) == true
            if (!isExplicitlyDisabled && (visit.reminderLeadDaysCsv != null || userPrefs.notifyVetVisitsEnabled)) {
                val leads = ReminderLeadDaysCodec.parse(visit.reminderLeadDaysCsv ?: userPrefs.vetVisitLeadDaysCsv)
                val matchingLead = leads.filter { daysUntil <= it }.minOrNull()
                if (matchingLead != null) {
                    val dedupKey = "adv_visit_${visit.uuid}_${visitEpochDay}_lead_$matchingLead"
                    if (!prefs.getBoolean(dedupKey, false)) {
                        val whenText = if (daysUntil == 0) "сегодня" else "через $daysUntil дн."
                        val place = visit.clinicName?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                        postAdvanceNotification(
                            manager = manager,
                            notificationId = dedupKey.hashCode(),
                            title = "Визит в клинику: $whenText",
                            body = "${pet.name}: ${visit.reason}$place",
                            route = NotificationDeepLink.ROUTE_CALENDAR,
                            petUuid = pet.uuid
                        )
                        prefs.edit().putBoolean(dedupKey, true).apply()
                    }
                }
            }
        }
    }

    private fun leadPolicyForPreventative(
        record: PreventativeRecord,
        prefs: UserPreferences
    ): Pair<Boolean, String> = when (record.type) {
        PreventativeType.VACCINATION -> prefs.notifyVaccinationsEnabled to prefs.vaccinationLeadDaysCsv
        PreventativeType.DEWORMING -> prefs.notifyDewormingEnabled to prefs.dewormingLeadDaysCsv
        PreventativeType.FLEA_TICK -> prefs.notifyFleaTickEnabled to prefs.fleaTickLeadDaysCsv
        PreventativeType.GROOMING_BATH,
        PreventativeType.EAR_CLEANING,
        PreventativeType.TEETH_CLEANING,
        PreventativeType.ANAL_GLANDS,
        PreventativeType.CHECKUP,
        PreventativeType.CLAWS_BEAK_TEETH,
        PreventativeType.CAGE_CLEANING,
        PreventativeType.VITAMIN_C,
        PreventativeType.OTHER -> prefs.notifyCareEventsEnabled to prefs.careEventsLeadDaysCsv
    }

    private fun postAdvanceNotification(
        manager: NotificationManagerCompat,
        notificationId: Int,
        title: String,
        body: String,
        route: String,
        petUuid: String?
    ) {
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(NotificationDeepLink.EXTRA_OPEN_ROUTE, route)
            if (!petUuid.isNullOrBlank()) {
                putExtra(NotificationDeepLink.EXTRA_PET_UUID, petUuid)
            }
        }
        val tapPending = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, NotificationChannels.CHANNEL_ADVANCE)
            .setSmallIcon(R.drawable.ic_stat_petpulse)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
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
                    6,
                    TimeUnit.HOURS
                ).build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    PERIODIC_WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
                )
            }
        }
    }
}
