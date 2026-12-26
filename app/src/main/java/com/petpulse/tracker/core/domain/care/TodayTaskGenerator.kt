package com.petpulse.tracker.core.domain.care

import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodTransition
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.model.SchedulePattern
import com.petpulse.tracker.core.model.SkipReason
import com.petpulse.tracker.core.model.TaskActionLog
import com.petpulse.tracker.core.model.TaskActionStatus
import com.petpulse.tracker.core.model.TaskSourceType
import com.petpulse.tracker.core.model.VetVisit
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.Instant
import java.util.Locale

enum class TodaySection(val titleRu: String) {
    OVERDUE("Просрочено"),
    MORNING("Утро"),
    AFTERNOON("День"),
    EVENING("Вечер"),
    COMPLETED_OR_SKIPPED("Выполнено / Пропущено")
}

data class CareTaskItem(
    val occurrenceKey: String,
    val sourceType: TaskSourceType,
    val sourceUuid: String,
    val petUuid: String,
    val petName: String,
    val petAccentColorIndex: Int,
    val title: String,
    val subtitle: String,
    val scheduledAtMillis: Long,
    val effectiveAtMillis: Long,
    val priority: ReminderPriority,
    val courseDay: Int? = null,
    val courseTotalDays: Int? = null,
    val actionStatus: TaskActionStatus? = null,
    val skipReason: SkipReason? = null,
    val section: TodaySection,
    val isOverdue: Boolean,
    val isSnoozed: Boolean,
    val timeBadge: String,
    val dosageOrDetail: String? = null,
    val portionFraction: Float? = null,
    val actualAmountGrams: Float? = null,
    val isAutoLogged: Boolean = false
) {
    val isCompleted: Boolean get() = actionStatus == TaskActionStatus.COMPLETED
    val isSkipped: Boolean get() = actionStatus == TaskActionStatus.SKIPPED
    val courseBadgeText: String?
        get() = if (courseDay != null && courseTotalDays != null) {
            "День $courseDay из $courseTotalDays"
        } else {
            null
        }
}

data class TodayTaskFeed(
    val sections: Map<TodaySection, List<CareTaskItem>>,
    val totalCount: Int,
    val completedCount: Int,
    val skippedCount: Int,
    val overdueCriticalCount: Int,
    val allTasks: List<CareTaskItem>
)

object TodayTaskGenerator {
    const val OVERDUE_GRACE_MILLIS = 15L * 60_000L
    private const val DEFAULT_MORNING_MINUTE = 9 * 60
    private const val DEFAULT_TRANSITION_MINUTE = 8 * 60 + 30

    fun generateForToday(
        todayEpochDay: Long,
        nowMillis: Long,
        zoneId: ZoneId,
        pets: List<Pet>,
        medicationSchedules: List<MedicationSchedule>,
        preventatives: List<PreventativeRecord>,
        foodProfiles: List<FoodProfile>,
        foodTransitions: List<FoodTransition>,
        actionLogs: List<TaskActionLog>,
        vetVisits: List<VetVisit> = emptyList(),
        includeOverdueCarryOver: Boolean = true
    ): TodayTaskFeed {
        val activePetsById = pets
            .filter { !it.isDeleted && !it.isArchived }
            .associateBy { it.uuid }

        if (activePetsById.isEmpty()) {
            return TodayTaskFeed(
                sections = emptyMap(),
                totalCount = 0,
                completedCount = 0,
                skippedCount = 0,
                overdueCriticalCount = 0,
                allTasks = emptyList()
            )
        }

        val latestLogByKey = actionLogs
            .filter { !it.isDeleted }
            .groupBy { it.occurrenceKey }
            .mapValues { (_, list) ->
                list.maxWith(compareBy<TaskActionLog> { it.actedAt }.thenBy { it.updatedAt })
            }

        val rawTasks = ArrayList<RawTask>()

        // 1. Medications (plus yesterday's unfinished CRITICAL carry-over when requested)
        val realTodayEpochDay = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate().toEpochDay()
        medicationSchedules
            .filter { !it.isDeleted && it.isActive && it.petUuid in activePetsById }
            .forEach { schedule ->
                val pet = activePetsById.getValue(schedule.petUuid)
                rawTasks.addAll(
                    expandMedicationForDay(
                        schedule = schedule,
                        pet = pet,
                        epochDay = todayEpochDay,
                        zoneId = zoneId
                    )
                )
                if (includeOverdueCarryOver && todayEpochDay == realTodayEpochDay && schedule.priority == ReminderPriority.CRITICAL) {
                    val yesterday = todayEpochDay - 1L
                    expandMedicationForDay(schedule, pet, yesterday, zoneId).forEach { yTask ->
                        val log = latestLogByKey[yTask.occurrenceKey]
                        val done = log?.status == TaskActionStatus.COMPLETED || log?.status == TaskActionStatus.SKIPPED
                        if (!done) {
                            rawTasks.add(yTask.copy(subtitle = "Вчера · ${yTask.subtitle}"))
                        }
                    }
                }
            }

        // 2. Preventatives, vaccinations, auto-deworming, clinic booking
        preventatives
            .filter { !it.isDeleted && it.petUuid in activePetsById }
            .forEach { record ->
                val pet = activePetsById.getValue(record.petUuid)
                rawTasks.addAll(
                    expandPreventativeForDay(
                        record = record,
                        pet = pet,
                        todayEpochDay = todayEpochDay,
                        zoneId = zoneId
                    )
                )
            }

        // 3. Food feedings (temporary food overrides main food cleanly — never duplicate tasks)
        foodProfiles
            .filter { !it.isDeleted && it.petUuid in activePetsById }
            .groupBy { it.petUuid }
            .forEach { (petUuid, petFoods) ->
                val resolution = FoodFeedingLogic.resolveActiveFoodState(petFoods, todayEpochDay)
                val profile = resolution.effectiveFood ?: return@forEach
                val pet = activePetsById.getValue(petUuid)
                val count = profile.feedingTimesMinutes.distinct().size.takeIf { it > 0 }
                    ?: profile.feedingsPerDay.coerceAtLeast(1)
                val nominalPerFeeding = if (profile.amountUnit == com.petpulse.tracker.core.model.FoodAmountUnit.GRAMS) {
                    FoodFeedingLogic.roundGrams(profile.dailyAmount / count.toFloat())
                } else {
                    profile.dailyAmount / count.toFloat()
                }
                profile.feedingTimesMinutes.distinct().sorted().forEach { minuteOfDay ->
                    val scheduledAt = toEpochMillis(todayEpochDay, minuteOfDay, zoneId)
                    val occKey = FoodFeedingLogic.feedingOccurrenceKey(profile.uuid, todayEpochDay, minuteOfDay)
                    val log = latestLogByKey[occKey]
                    val dayLog = latestLogByKey[FoodFeedingLogic.dayOccurrenceKey(profile.uuid, todayEpochDay)]
                    val portionText = if (log != null && (log.actualAmountGrams != null || log.portionFraction != null)) {
                        FoodFeedingLogic.formatPortionBadge(
                            fraction = log.portionFraction,
                            actualGrams = log.actualAmountGrams,
                            unitSymbol = profile.amountUnit.symbolRu,
                            isAutoLogged = log.isAutoLogged
                        )
                    } else if (dayLog != null && dayLog.isAutoLogged) {
                        "Авто · ${formatCompactFloat(nominalPerFeeding)} ${profile.amountUnit.symbolRu}"
                    } else {
                        "~${formatCompactFloat(nominalPerFeeding)} ${profile.amountUnit.symbolRu}"
                    }
                    rawTasks.add(
                        RawTask(
                            occurrenceKey = occKey,
                            sourceType = TaskSourceType.FOOD_FEEDING,
                            sourceUuid = profile.uuid,
                            petUuid = pet.uuid,
                            petName = pet.name,
                            petAccentColorIndex = pet.accentColorIndex,
                            title = if (profile.isTemporary) "Лечебный корм: ${profile.brandName}" else "Кормление: ${profile.brandName}",
                            subtitle = buildString {
                                append(pet.name)
                                append(" · ")
                                append(portionText)
                                if (!profile.flavorOrType.isNullOrBlank()) {
                                    append(" · ")
                                    append(profile.flavorOrType)
                                }
                            },
                            scheduledAtMillis = scheduledAt,
                            priority = ReminderPriority.REGULAR,
                            dosageOrDetail = portionText,
                            portionFraction = log?.portionFraction,
                            actualAmountGrams = log?.actualAmountGrams ?: nominalPerFeeding,
                            isAutoLogged = log?.isAutoLogged == true || dayLog?.isAutoLogged == true
                        )
                    )
                }
            }

        // 4. Active food transitions
        foodTransitions
            .filter { !it.isDeleted && it.isActive && it.petUuid in activePetsById }
            .forEach { transition ->
                val plan = FoodTransitionCalculator.planForDate(transition, todayEpochDay)
                if (plan != null && !plan.isFinished) {
                    val pet = activePetsById.getValue(transition.petUuid)
                    val scheduledAt = toEpochMillis(todayEpochDay, DEFAULT_TRANSITION_MINUTE, zoneId)
                    val splitText = if (plan.oldGrams != null && plan.newGrams != null) {
                        "${plan.oldPercent}% (${formatCompactFloat(plan.oldGrams)} г) / " +
                            "${plan.newPercent}% (${formatCompactFloat(plan.newGrams)} г)"
                    } else {
                        "${plan.oldPercent}% старый / ${plan.newPercent}% новый"
                    }
                    rawTasks.add(
                        RawTask(
                            occurrenceKey = "food_tr:${transition.uuid}:$todayEpochDay",
                            sourceType = TaskSourceType.FOOD_TRANSITION,
                            sourceUuid = transition.uuid,
                            petUuid = pet.uuid,
                            petName = pet.name,
                            petAccentColorIndex = pet.accentColorIndex,
                            title = "Смена корма: ${transition.toFoodName}",
                            subtitle = "${pet.name} · $splitText",
                            scheduledAtMillis = scheduledAt,
                            priority = ReminderPriority.REGULAR,
                            courseDay = plan.dayNumber,
                            courseTotalDays = plan.totalDays,
                            dosageOrDetail = splitText
                        )
                    )
                }
            }

        // 4.5. Scheduled vet visits on this day
        vetVisits
            .filter { !it.isDeleted && it.petUuid in activePetsById }
            .forEach { visit ->
                val visitDate = Instant.ofEpochMilli(visit.visitedAt).atZone(zoneId).toLocalDate()
                if (visitDate.toEpochDay() == todayEpochDay) {
                    val pet = activePetsById.getValue(visit.petUuid)
                    val place = visit.clinicName?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
                    rawTasks.add(
                        RawTask(
                            occurrenceKey = "visit:${visit.uuid}:$todayEpochDay",
                            sourceType = TaskSourceType.VET_VISIT,
                            sourceUuid = visit.uuid,
                            petUuid = pet.uuid,
                            petName = pet.name,
                            petAccentColorIndex = pet.accentColorIndex,
                            title = "Визит: ${visit.reason}",
                            subtitle = "${pet.name}$place",
                            scheduledAtMillis = visit.visitedAt,
                            priority = ReminderPriority.REGULAR,
                            dosageOrDetail = visit.clinicName ?: visit.doctorName ?: visit.reason
                        )
                    )
                }
            }

        val resolved = rawTasks.map { raw ->
            var log = latestLogByKey[raw.occurrenceKey]
            // If an entire day was auto-logged / logged via food_day:, reflect completion on individual food tasks
            if (log == null && raw.sourceType == TaskSourceType.FOOD_FEEDING) {
                val dayLog = latestLogByKey[FoodFeedingLogic.dayOccurrenceKey(raw.sourceUuid, todayEpochDay)]
                if (dayLog != null && (dayLog.status == TaskActionStatus.COMPLETED || dayLog.status == TaskActionStatus.SKIPPED)) {
                    log = dayLog
                }
            }
            val isCompleted = log?.status == TaskActionStatus.COMPLETED
            val isSkipped = log?.status == TaskActionStatus.SKIPPED
            val isSnoozed = log?.status == TaskActionStatus.SNOOZED && log.snoozedUntil != null
            val effectiveAt = if (isSnoozed) log!!.snoozedUntil!! else raw.scheduledAtMillis
            val isOverdue = !isCompleted && !isSkipped && effectiveAt < (nowMillis - OVERDUE_GRACE_MILLIS)

            val section = when {
                isCompleted || isSkipped -> TodaySection.COMPLETED_OR_SKIPPED
                isOverdue -> TodaySection.OVERDUE
                else -> sectionForTimestamp(effectiveAt, zoneId)
            }

            val timeBadge = if (isSnoozed) {
                "↪ ${formatMinuteBadge(effectiveAt, zoneId)}"
            } else {
                formatMinuteBadge(effectiveAt, zoneId)
            }

            val isAuto = log?.isAutoLogged == true || raw.isAutoLogged
            val resolvedActualGrams = when {
                raw.sourceType == TaskSourceType.FOOD_FEEDING && log?.occurrenceKey?.startsWith("food_day:") == true -> {
                    raw.actualAmountGrams
                }
                else -> log?.actualAmountGrams ?: raw.actualAmountGrams
            }
            CareTaskItem(
                occurrenceKey = raw.occurrenceKey,
                sourceType = raw.sourceType,
                sourceUuid = raw.sourceUuid,
                petUuid = raw.petUuid,
                petName = raw.petName,
                petAccentColorIndex = raw.petAccentColorIndex,
                title = raw.title,
                subtitle = raw.subtitle,
                scheduledAtMillis = raw.scheduledAtMillis,
                effectiveAtMillis = effectiveAt,
                priority = raw.priority,
                courseDay = raw.courseDay,
                courseTotalDays = raw.courseTotalDays,
                actionStatus = log?.status,
                skipReason = log?.skipReason,
                section = section,
                isOverdue = isOverdue,
                isSnoozed = isSnoozed,
                timeBadge = timeBadge,
                dosageOrDetail = raw.dosageOrDetail,
                portionFraction = log?.portionFraction ?: raw.portionFraction,
                actualAmountGrams = resolvedActualGrams,
                isAutoLogged = isAuto
            )
        }.sortedWith(
            compareBy<CareTaskItem> { it.effectiveAtMillis }
                .thenBy { priorityRank(it.priority) }
                .thenBy { it.petName }
        )

        val grouped = LinkedHashMap<TodaySection, List<CareTaskItem>>()
        TodaySection.entries.forEach { section ->
            val items = resolved.filter { it.section == section }
            if (items.isNotEmpty()) {
                grouped[section] = items
            }
        }

        val completedCount = resolved.count { it.isCompleted }
        val skippedCount = resolved.count { it.isSkipped }
        val overdueCriticalCount = resolved.count {
            it.isOverdue && it.priority == ReminderPriority.CRITICAL
        }

        return TodayTaskFeed(
            sections = grouped,
            totalCount = resolved.size,
            completedCount = completedCount,
            skippedCount = skippedCount,
            overdueCriticalCount = overdueCriticalCount,
            allTasks = resolved
        )
    }

    /**
     * Generates pending tasks for the next scheduling window (e.g., 24h) across midnight.
     */
    fun generateUpcomingTasks(
        fromMillis: Long,
        horizonMillis: Long,
        zoneId: ZoneId,
        pets: List<Pet>,
        medicationSchedules: List<MedicationSchedule>,
        preventatives: List<PreventativeRecord>,
        foodProfiles: List<FoodProfile>,
        foodTransitions: List<FoodTransition>,
        actionLogs: List<TaskActionLog>,
        vetVisits: List<VetVisit> = emptyList()
    ): List<CareTaskItem> {
        val startDate = Instant.ofEpochMilli(fromMillis).atZone(zoneId).toLocalDate()
        val endDate = Instant.ofEpochMilli(horizonMillis).atZone(zoneId).toLocalDate()
        val result = ArrayList<CareTaskItem>()
        val seenKeys = HashSet<String>()

        var date = startDate
        while (!date.isAfter(endDate)) {
            val feed = generateForToday(
                todayEpochDay = date.toEpochDay(),
                nowMillis = fromMillis,
                zoneId = zoneId,
                pets = pets,
                medicationSchedules = medicationSchedules,
                preventatives = preventatives,
                foodProfiles = foodProfiles,
                foodTransitions = foodTransitions,
                actionLogs = actionLogs,
                vetVisits = vetVisits,
                includeOverdueCarryOver = false
            )
            feed.allTasks.forEach { task ->
                if (!task.isCompleted &&
                    !task.isSkipped &&
                    task.effectiveAtMillis in (fromMillis + 1L)..horizonMillis &&
                    seenKeys.add(task.occurrenceKey)
                ) {
                    result.add(task)
                }
            }
            date = date.plusDays(1)
        }
        return result.sortedBy { it.effectiveAtMillis }
    }

    private fun expandMedicationForDay(
        schedule: MedicationSchedule,
        pet: Pet,
        epochDay: Long,
        zoneId: ZoneId
    ): List<RawTask> {
        if (epochDay < schedule.startDateEpochDay) return emptyList()
        val endDay = schedule.endDateEpochDay
        if (endDay != null && epochDay > endDay) return emptyList()

        val courseTotalDays = endDay
            ?.takeIf { it >= schedule.startDateEpochDay }
            ?.let { (it - schedule.startDateEpochDay + 1L).toInt() }
        val courseDay = courseTotalDays?.let {
            (epochDay - schedule.startDateEpochDay + 1L).toInt().coerceIn(1, it)
        }

        val minutesList = when (schedule.pattern) {
            SchedulePattern.DAILY_FIXED_TIMES -> {
                schedule.timesOfDayMinutes.ifEmpty { listOf(DEFAULT_MORNING_MINUTE) }.distinct().sorted()
            }
            SchedulePattern.EVERY_N_DAYS -> {
                val intervalDays = (schedule.intervalDays ?: 1).coerceAtLeast(1)
                val diff = epochDay - schedule.startDateEpochDay
                if (diff % intervalDays.toLong() != 0L) return emptyList()
                schedule.timesOfDayMinutes.ifEmpty { listOf(DEFAULT_MORNING_MINUTE) }.distinct().sorted()
            }
            SchedulePattern.INTERVAL_HOURS -> {
                intervalMinutesForDay(
                    startEpochDay = schedule.startDateEpochDay,
                    anchorMinute = schedule.timesOfDayMinutes.firstOrNull() ?: (8 * 60),
                    intervalHours = (schedule.intervalHours ?: 12).coerceAtLeast(1),
                    targetEpochDay = epochDay,
                    zoneId = zoneId
                )
            }
        }

        return minutesList.map { minuteOfDay ->
            val clampedMinute = minuteOfDay.coerceIn(0, 23 * 60 + 59)
            val scheduledAt = toEpochMillis(epochDay, clampedMinute, zoneId)
            val subtitle = buildString {
                append(pet.name)
                append(" · ")
                append(schedule.dosageDisplay)
                append(" · ")
                append(schedule.route.labelRu)
            }
            RawTask(
                occurrenceKey = "med:${schedule.uuid}:$epochDay:$clampedMinute",
                sourceType = TaskSourceType.MEDICATION,
                sourceUuid = schedule.uuid,
                petUuid = pet.uuid,
                petName = pet.name,
                petAccentColorIndex = pet.accentColorIndex,
                title = schedule.medicationName,
                subtitle = subtitle,
                scheduledAtMillis = scheduledAt,
                priority = schedule.priority,
                courseDay = courseDay,
                courseTotalDays = courseTotalDays,
                dosageOrDetail = "${schedule.dosageDisplay} · ${schedule.route.labelRu}"
            )
        }
    }

    private fun intervalMinutesForDay(
        startEpochDay: Long,
        anchorMinute: Int,
        intervalHours: Int,
        targetEpochDay: Long,
        zoneId: ZoneId
    ): List<Int> {
        val safeAnchor = anchorMinute.coerceIn(0, 23 * 60 + 59)
        val startDateTime = LocalDate.ofEpochDay(startEpochDay)
            .atTime(LocalTime.of(safeAnchor / 60, safeAnchor % 60))
            .atZone(zoneId)
        val dayStart = LocalDate.ofEpochDay(targetEpochDay).atStartOfDay(zoneId)
        val dayEnd = dayStart.plusDays(1)

        val minutes = ArrayList<Int>()
        val hoursBetweenStart = ((dayStart.toEpochSecond() - startDateTime.toEpochSecond()) / 3600L)
            .coerceAtLeast(0L)
        val firstStep = (hoursBetweenStart / intervalHours.toLong()).coerceAtLeast(0L)
        var cursor = startDateTime.plusHours(firstStep * intervalHours.toLong())

        var safety = 0
        while (cursor.isBefore(dayEnd) && safety < 48) {
            if (!cursor.isBefore(dayStart)) {
                minutes.add(cursor.hour * 60 + cursor.minute)
            }
            cursor = cursor.plusHours(intervalHours.toLong())
            safety++
        }
        return minutes.sorted()
    }

    private fun expandPreventativeForDay(
        record: PreventativeRecord,
        pet: Pet,
        todayEpochDay: Long,
        zoneId: ZoneId
    ): List<RawTask> {
        val out = ArrayList<RawTask>()
        if (record.type == PreventativeType.VACCINATION) {
            val plan = VaccinationReminderPlanner.plan(record) ?: return emptyList()
            val dewDay = plan.dewormingEpochDay
            if (dewDay != null && dewDay <= todayEpochDay && plan.vaccinationDueEpochDay >= todayEpochDay) {
                out.add(
                    RawTask(
                        occurrenceKey = "dew_auto:${record.uuid}:$dewDay",
                        sourceType = TaskSourceType.DEWORMING_AUTO,
                        sourceUuid = record.uuid,
                        petUuid = pet.uuid,
                        petName = pet.name,
                        petAccentColorIndex = pet.accentColorIndex,
                        title = "Глистогонка перед прививкой",
                        subtitle = "${pet.name} · к вакцинации «${record.title}»",
                        scheduledAtMillis = toEpochMillis(dewDay, DEFAULT_MORNING_MINUTE, zoneId),
                        priority = ReminderPriority.ADVANCE,
                        dosageOrDetail = "Перед «${record.title}»"
                    )
                )
            }
            val bookDay = plan.clinicBookingEpochDay
            if (bookDay != null && bookDay <= todayEpochDay && plan.vaccinationDueEpochDay >= todayEpochDay) {
                val daysLeft = (plan.vaccinationDueEpochDay - todayEpochDay).coerceAtLeast(0L)
                val whenText = if (daysLeft == 0L) "сегодня" else "через $daysLeft дн."
                out.add(
                    RawTask(
                        occurrenceKey = "clinic_auto:${record.uuid}:$bookDay",
                        sourceType = TaskSourceType.CLINIC_BOOKING_AUTO,
                        sourceUuid = record.uuid,
                        petUuid = pet.uuid,
                        petName = pet.name,
                        petAccentColorIndex = pet.accentColorIndex,
                        title = "Запись в клинику на прививку",
                        subtitle = "${pet.name} · «${record.title}» $whenText",
                        scheduledAtMillis = toEpochMillis(bookDay, DEFAULT_MORNING_MINUTE + 60, zoneId),
                        priority = ReminderPriority.ADVANCE,
                        dosageOrDetail = "Запись на «${record.title}» ($whenText)"
                    )
                )
            }
            if (plan.vaccinationDueEpochDay <= todayEpochDay) {
                out.add(
                    RawTask(
                        occurrenceKey = "vac:${record.uuid}:${plan.vaccinationDueEpochDay}",
                        sourceType = TaskSourceType.VACCINATION,
                        sourceUuid = record.uuid,
                        petUuid = pet.uuid,
                        petName = pet.name,
                        petAccentColorIndex = pet.accentColorIndex,
                        title = "Прививка: ${record.title}",
                        subtitle = buildString {
                            append(pet.name)
                            if (!record.brandOrVaccine.isNullOrBlank()) {
                                append(" · ")
                                append(record.brandOrVaccine)
                            }
                            if (record.isRabies) append(" · Бешенство")
                        },
                        scheduledAtMillis = toEpochMillis(plan.vaccinationDueEpochDay, DEFAULT_MORNING_MINUTE, zoneId),
                        priority = ReminderPriority.REGULAR,
                        dosageOrDetail = record.brandOrVaccine ?: record.type.labelRu
                    )
                )
            }
        } else {
            val dueDay = record.nextDueDateEpochDay ?: return emptyList()
            if (dueDay <= todayEpochDay) {
                out.add(
                    RawTask(
                        occurrenceKey = "prev:${record.uuid}:$dueDay",
                        sourceType = TaskSourceType.PREVENTATIVE,
                        sourceUuid = record.uuid,
                        petUuid = pet.uuid,
                        petName = pet.name,
                        petAccentColorIndex = pet.accentColorIndex,
                        title = record.title.ifBlank { record.type.labelRu },
                        subtitle = "${pet.name} · ${record.type.labelRu}",
                        scheduledAtMillis = toEpochMillis(dueDay, DEFAULT_MORNING_MINUTE, zoneId),
                        priority = ReminderPriority.REGULAR,
                        dosageOrDetail = record.brandOrVaccine ?: record.type.labelRu
                    )
                )
            }
        }
        return out
    }

    private fun sectionForTimestamp(epochMillis: Long, zoneId: ZoneId): TodaySection {
        val hour = Instant.ofEpochMilli(epochMillis).atZone(zoneId).hour
        return when (hour) {
            in 5..11 -> TodaySection.MORNING
            in 12..17 -> TodaySection.AFTERNOON
            else -> TodaySection.EVENING
        }
    }

    private fun formatMinuteBadge(epochMillis: Long, zoneId: ZoneId): String {
        val time = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalTime()
        return String.format(Locale.US, "%02d:%02d", time.hour, time.minute)
    }

    private fun toEpochMillis(epochDay: Long, minuteOfDay: Int, zoneId: ZoneId): Long {
        val safeMinute = minuteOfDay.coerceIn(0, 23 * 60 + 59)
        return LocalDate.ofEpochDay(epochDay)
            .atTime(safeMinute / 60, safeMinute % 60)
            .atZone(zoneId)
            .toInstant()
            .toEpochMilli()
    }

    private fun priorityRank(priority: ReminderPriority): Int = when (priority) {
        ReminderPriority.CRITICAL -> 0
        ReminderPriority.REGULAR -> 1
        ReminderPriority.ADVANCE -> 2
    }

    private fun formatCompactFloat(value: Float): String {
        val intVal = value.toInt()
        return if (value == intVal.toFloat()) intVal.toString()
        else String.format(Locale.US, "%.1f", value)
    }

    private data class RawTask(
        val occurrenceKey: String,
        val sourceType: TaskSourceType,
        val sourceUuid: String,
        val petUuid: String,
        val petName: String,
        val petAccentColorIndex: Int,
        val title: String,
        val subtitle: String,
        val scheduledAtMillis: Long,
        val priority: ReminderPriority,
        val courseDay: Int? = null,
        val courseTotalDays: Int? = null,
        val dosageOrDetail: String? = null,
        val portionFraction: Float? = null,
        val actualAmountGrams: Float? = null,
        val isAutoLogged: Boolean = false
    )
}
