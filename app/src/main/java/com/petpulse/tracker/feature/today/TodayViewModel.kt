package com.petpulse.tracker.feature.today

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.database.CareRepository
import com.petpulse.tracker.core.database.ClinicRepository
import com.petpulse.tracker.core.database.PetRepository
import com.petpulse.tracker.core.domain.care.CareTaskItem
import com.petpulse.tracker.core.domain.care.FoodFeedingLogic
import com.petpulse.tracker.core.domain.care.FoodStockEstimate
import com.petpulse.tracker.core.domain.care.FoodStockEstimator
import com.petpulse.tracker.core.domain.care.TodaySection
import com.petpulse.tracker.core.domain.care.TodayTaskFeed
import com.petpulse.tracker.core.domain.care.TodayTaskGenerator
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodTransition
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.SkipReason
import com.petpulse.tracker.core.model.TaskActionLog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

private const val ONE_HOUR_MILLIS = 60L * 60L * 1000L

@Immutable
data class TodayCareUiState(
    val fullFeed: TodayTaskFeed = TodayTaskFeed(
        sections = emptyMap(),
        totalCount = 0,
        completedCount = 0,
        skippedCount = 0,
        overdueCriticalCount = 0,
        allTasks = emptyList()
    ),
    val lowStockByPet: Map<String, List<Pair<String, FoodStockEstimate>>> = emptyMap(),
    val foodProfilesById: Map<String, FoodProfile> = emptyMap(),
    val preventativesById: Map<String, PreventativeRecord> = emptyMap()
) {
    fun feedForFilter(filterPetUuid: String?): TodayTaskFeed {
        if (filterPetUuid == null) return fullFeed
        val filtered = fullFeed.allTasks.filter { it.petUuid == filterPetUuid }
        val grouped = LinkedHashMap<TodaySection, List<CareTaskItem>>()
        TodaySection.entries.forEach { section ->
            val items = filtered.filter { it.section == section }
            if (items.isNotEmpty()) grouped[section] = items
        }
        return TodayTaskFeed(
            sections = grouped,
            totalCount = filtered.size,
            completedCount = filtered.count { it.isCompleted },
            skippedCount = filtered.count { it.isSkipped },
            overdueCriticalCount = filtered.count {
                it.isOverdue && it.priority == com.petpulse.tracker.core.model.ReminderPriority.CRITICAL
            },
            allTasks = filtered
        )
    }

    fun lowStockCountForFilter(filterPetUuid: String?): Int =
        if (filterPetUuid == null) {
            lowStockByPet.values.sumOf { it.size }
        } else {
            lowStockByPet[filterPetUuid]?.size ?: 0
        }
}

@HiltViewModel
class TodayViewModel @Inject constructor(
    petRepository: PetRepository,
    private val careRepository: CareRepository,
    clinicRepository: ClinicRepository
) : ViewModel() {

    private val nowMillisFlow = MutableStateFlow(System.currentTimeMillis())

    private data class CareDataSnapshot(
        val schedules: List<MedicationSchedule>,
        val preventatives: List<PreventativeRecord>,
        val foodProfiles: List<FoodProfile>,
        val foodTransitions: List<FoodTransition>,
        val actionLogs: List<TaskActionLog>
    )

    private val careDataFlow = combine(
        careRepository.observeAllMedicationSchedules(),
        careRepository.observeAllPreventatives(),
        careRepository.observeAllFoodProfiles(),
        careRepository.observeAllFoodTransitions(),
        careRepository.observeAllTaskActionLogs()
    ) { schedules, preventatives, foods, transitions, logs ->
        CareDataSnapshot(
            schedules = schedules,
            preventatives = preventatives,
            foodProfiles = foods,
            foodTransitions = transitions,
            actionLogs = logs
        )
    }

    val uiState: StateFlow<TodayCareUiState> = combine(
        petRepository.observeActivePets(),
        careDataFlow,
        clinicRepository.observeAllVisits(),
        nowMillisFlow
    ) { pets: List<Pet>, care: CareDataSnapshot, visits, nowMillis: Long ->
        val zoneId = ZoneId.systemDefault()
        val todayEpochDay = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate().toEpochDay()
        val feed = TodayTaskGenerator.generateForToday(
            todayEpochDay = todayEpochDay,
            nowMillis = nowMillis,
            zoneId = zoneId,
            pets = pets,
            medicationSchedules = care.schedules,
            preventatives = care.preventatives,
            foodProfiles = care.foodProfiles,
            foodTransitions = care.foodTransitions,
            actionLogs = care.actionLogs,
            vetVisits = visits
        )

        val lowStockMap = care.foodProfiles
            .filter { !it.isDeleted }
            .groupBy { it.petUuid }
            .mapNotNull { (petUuid, petFoods) ->
                val active = FoodFeedingLogic.resolveActiveFoodState(petFoods, todayEpochDay).effectiveFood
                    ?: return@mapNotNull null
                val estimate = FoodStockEstimator.estimate(active)
                if (estimate != null && estimate.isLowStock) {
                    petUuid to listOf(active.brandName to estimate)
                } else {
                    null
                }
            }
            .toMap()

        TodayCareUiState(
            fullFeed = feed,
            lowStockByPet = lowStockMap,
            foodProfilesById = care.foodProfiles.associateBy { it.uuid },
            preventativesById = care.preventatives.associateBy { it.uuid }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayCareUiState()
    )

    fun refreshClock() {
        nowMillisFlow.value = System.currentTimeMillis()
    }

    fun completeTask(task: CareTaskItem, onDone: () -> Unit) {
        viewModelScope.launch {
            if (task.isCompleted) {
                careRepository.undoTaskAction(task.occurrenceKey)
            } else {
                careRepository.markTaskCompleted(
                    petUuid = task.petUuid,
                    occurrenceKey = task.occurrenceKey,
                    sourceType = task.sourceType,
                    sourceUuid = task.sourceUuid,
                    scheduledAt = task.scheduledAtMillis
                )
                onDone()
            }
        }
    }

    fun snoozeOneHour(task: CareTaskItem, snoozeMinutes: Int = 60, onDone: () -> Unit) {
        viewModelScope.launch {
            val base = maxOf(System.currentTimeMillis(), task.effectiveAtMillis)
            val delayMs = snoozeMinutes.coerceIn(5, 24 * 60).toLong() * 60_000L
            careRepository.markTaskSnoozed(
                petUuid = task.petUuid,
                occurrenceKey = task.occurrenceKey,
                sourceType = task.sourceType,
                sourceUuid = task.sourceUuid,
                scheduledAt = task.scheduledAtMillis,
                snoozedUntil = base + delayMs
            )
            onDone()
        }
    }

    fun skipTask(task: CareTaskItem, reason: SkipReason, note: String?, onDone: () -> Unit) {
        viewModelScope.launch {
            careRepository.markTaskSkipped(
                petUuid = task.petUuid,
                occurrenceKey = task.occurrenceKey,
                sourceType = task.sourceType,
                sourceUuid = task.sourceUuid,
                scheduledAt = task.scheduledAtMillis,
                skipReason = reason,
                note = note
            )
            onDone()
        }
    }

    fun undoTaskAction(occurrenceKey: String) {
        viewModelScope.launch {
            careRepository.undoTaskAction(occurrenceKey)
        }
    }

    fun completePreventativeCycle(
        record: PreventativeRecord,
        brandOrVaccine: String?,
        batchNumber: String?,
        nextDueDateEpochDay: Long?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            careRepository.savePreventative(record.copy(nextDueDateEpochDay = null, updatedAt = now))
            careRepository.savePreventative(
                PreventativeRecord(
                    uuid = java.util.UUID.randomUUID().toString(),
                    petUuid = record.petUuid,
                    type = record.type,
                    title = record.title,
                    brandOrVaccine = brandOrVaccine ?: record.brandOrVaccine,
                    batchNumber = batchNumber,
                    isRabies = record.isRabies,
                    administeredAt = now,
                    nextDueDateEpochDay = nextDueDateEpochDay,
                    autoDewormingDaysBefore = record.autoDewormingDaysBefore,
                    reminderLeadDaysCsv = record.reminderLeadDaysCsv,
                    reminderTimeMinutes = record.reminderTimeMinutes,
                    clinicBookingEnabled = record.clinicBookingEnabled,
                    note = record.note,
                    createdAt = now,
                    updatedAt = now
                )
            )
            onDone()
        }
    }

    fun recordFoodTaskPortion(
        task: CareTaskItem,
        actualGrams: Float,
        portionFraction: Float?,
        onDone: () -> Unit
    ) {
        val profile = uiState.value.foodProfilesById[task.sourceUuid] ?: return
        viewModelScope.launch {
            careRepository.recordFoodPortion(
                profile = profile,
                occurrenceKey = task.occurrenceKey,
                scheduledAt = task.scheduledAtMillis,
                actualGrams = actualGrams,
                portionFraction = portionFraction,
                isAutoLogged = false
            )
            onDone()
        }
    }
}
