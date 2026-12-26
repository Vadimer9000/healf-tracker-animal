package com.petpulse.tracker.feature.care

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.database.CareRepository
import com.petpulse.tracker.core.database.ClinicRepository
import com.petpulse.tracker.core.database.PetPhotoStorage
import com.petpulse.tracker.core.database.PetRepository
import com.petpulse.tracker.core.domain.care.FoodFeedingLogic
import com.petpulse.tracker.core.domain.care.FoodStockEstimate
import com.petpulse.tracker.core.domain.care.FoodStockEstimator
import com.petpulse.tracker.core.domain.care.FoodTransitionCalculator
import com.petpulse.tracker.core.domain.care.FoodTransitionDayPlan
import com.petpulse.tracker.core.domain.care.CareTaskItem
import com.petpulse.tracker.core.domain.care.TodayTaskGenerator
import com.petpulse.tracker.core.model.EpisodeStatus
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodTransition
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.TaskActionLog
import com.petpulse.tracker.core.model.TaskSourceType
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.preferences.UserPreferencesRepository
import com.petpulse.tracker.feature.care.sheets.PreventativeSaveRequest
import com.petpulse.tracker.feature.care.sheets.TreatmentSaveRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

enum class CareSegment(val labelRu: String) {
    TREATMENT("Лечение"),
    PREVENTATIVES("Уход"),
    FOOD("Корм")
}

enum class PreventativeFilter(val labelRu: String) {
    ALL("Все"),
    VACCINATION("Прививки"),
    DEWORMING("Глистогонка"),
    FLEA_TICK("Блохи и клещи"),
    OTHER("Другое");

    fun matches(type: PreventativeType): Boolean = when (this) {
        ALL -> true
        VACCINATION -> type == PreventativeType.VACCINATION
        DEWORMING -> type == PreventativeType.DEWORMING
        FLEA_TICK -> type == PreventativeType.FLEA_TICK
        OTHER -> type != PreventativeType.VACCINATION &&
            type != PreventativeType.DEWORMING &&
            type != PreventativeType.FLEA_TICK
    }
}

@Immutable
data class CareUiState(
    val pets: List<Pet> = emptyList(),
    val activePet: Pet? = null,
    val segment: CareSegment = CareSegment.TREATMENT,
    val activeEpisodes: List<TreatmentEpisode> = emptyList(),
    val archivedEpisodes: List<TreatmentEpisode> = emptyList(),
    val schedules: List<MedicationSchedule> = emptyList(),
    val preventatives: List<PreventativeRecord> = emptyList(),
    val visits: List<VetVisit> = emptyList(),
    val clinicsById: Map<String, VetClinic> = emptyMap(),
    val currentFood: FoodProfile? = null,
    val activeTemporaryFood: FoodProfile? = null,
    val pausedMainFood: FoodProfile? = null,
    val expiredTemporaryFood: FoodProfile? = null,
    val mainFoods: List<FoodProfile> = emptyList(),
    val foodStockEstimate: FoodStockEstimate? = null,
    val pausedMainStockEstimate: FoodStockEstimate? = null,
    val previousFoods: List<FoodProfile> = emptyList(),
    val foodLogs: List<TaskActionLog> = emptyList(),
    val todayMedicationTasks: List<CareTaskItem> = emptyList(),
    val activeTransition: FoodTransition? = null,
    val transitionDayPlan: FoodTransitionDayPlan? = null
) {
    val standaloneSchedules: List<MedicationSchedule>
        get() = schedules.filter { it.episodeUuid == null }

    fun schedulesForEpisode(episodeUuid: String): List<MedicationSchedule> =
        schedules.filter { it.episodeUuid == episodeUuid }

    fun episodeByUuid(episodeUuid: String?): TreatmentEpisode? {
        if (episodeUuid == null) return null
        return activeEpisodes.firstOrNull { it.uuid == episodeUuid }
            ?: archivedEpisodes.firstOrNull { it.uuid == episodeUuid }
    }

    fun todayTasksForSchedule(scheduleUuid: String): List<CareTaskItem> =
        todayMedicationTasks.filter { it.sourceUuid == scheduleUuid }

    fun linkedVisitForEpisode(episodeUuid: String): VetVisit? =
        visits.filter { it.episodeUuid == episodeUuid }.maxByOrNull { it.visitedAt }
}

@HiltViewModel
class CareViewModel @Inject constructor(
    petRepository: PetRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val careRepository: CareRepository,
    private val clinicRepository: ClinicRepository,
    private val photoStorage: PetPhotoStorage
) : ViewModel() {

    private val segmentFlow = MutableStateFlow(CareSegment.TREATMENT)

    private data class AllCareData(
        val episodes: List<TreatmentEpisode>,
        val schedules: List<MedicationSchedule>,
        val preventatives: List<PreventativeRecord>,
        val foods: List<FoodProfile>,
        val transitions: List<FoodTransition>,
        val logs: List<TaskActionLog>
    )

    private val allCareFlow = combine(
        combine(
            careRepository.observeAllEpisodes(),
            careRepository.observeAllMedicationSchedules(),
            careRepository.observeAllPreventatives()
        ) { episodes, schedules, preventatives -> Triple(episodes, schedules, preventatives) },
        combine(
            careRepository.observeAllFoodProfiles(),
            careRepository.observeAllFoodTransitions(),
            careRepository.observeAllTaskActionLogs()
        ) { foods, transitions, logs -> Triple(foods, transitions, logs) }
    ) { first, second ->
        AllCareData(first.first, first.second, first.third, second.first, second.second, second.third)
    }

    private val clinicsAndVisitsFlow = combine(
        clinicRepository.observeAllVisits(),
        clinicRepository.observeClinics()
    ) { visits, clinics -> visits to clinics }

    val uiState: StateFlow<CareUiState> = combine(
        petRepository.observeActivePets(),
        preferencesRepository.preferences,
        segmentFlow,
        allCareFlow,
        clinicsAndVisitsFlow
    ) { pets, prefs, segment, care, (allVisits, allClinics) ->
        val activePet = prefs.lastSelectedPetUuid
            ?.let { id -> pets.firstOrNull { it.uuid == id } }
            ?: pets.firstOrNull()
        val petUuid = activePet?.uuid
        val todayEpochDay = LocalDate.now().toEpochDay()

        val petEpisodes = if (petUuid != null) care.episodes.filter { it.petUuid == petUuid } else emptyList()
        val petSchedules = if (petUuid != null) care.schedules.filter { it.petUuid == petUuid } else emptyList()
        val petPreventatives = if (petUuid != null) care.preventatives.filter { it.petUuid == petUuid } else emptyList()
        val petVisits = if (petUuid != null) allVisits.filter { it.petUuid == petUuid } else emptyList()
        val petFoods = if (petUuid != null) care.foods.filter { it.petUuid == petUuid } else emptyList()
        val foodResolution = FoodFeedingLogic.resolveActiveFoodState(petFoods, todayEpochDay)
        val effectiveFood = foodResolution.effectiveFood
        val pausedMain = foodResolution.pausedMainFood
        val mainFoods = petFoods.filter { !it.isTemporary && !it.isDeleted }
        val activeTransition = if (petUuid != null) {
            care.transitions.firstOrNull { it.petUuid == petUuid && it.isActive }
        } else {
            null
        }
        val activeIds = listOfNotNull(effectiveFood?.uuid, pausedMain?.uuid).toSet()
        val petFoodLogs = if (petUuid != null) {
            care.logs.filter { !it.isDeleted && it.petUuid == petUuid && it.sourceType == TaskSourceType.FOOD_FEEDING }
        } else {
            emptyList()
        }
        val todayMedTasks = if (activePet != null) {
            TodayTaskGenerator.generateForToday(
                todayEpochDay = todayEpochDay,
                nowMillis = System.currentTimeMillis(),
                zoneId = ZoneId.systemDefault(),
                pets = listOf(activePet),
                medicationSchedules = petSchedules,
                preventatives = emptyList(),
                foodProfiles = emptyList(),
                foodTransitions = emptyList(),
                actionLogs = care.logs.filter { it.petUuid == activePet.uuid }
            ).allTasks.filter { it.sourceType == TaskSourceType.MEDICATION }
        } else {
            emptyList()
        }

        CareUiState(
            pets = pets,
            activePet = activePet,
            segment = segment,
            activeEpisodes = petEpisodes.filter { it.status == EpisodeStatus.ACTIVE },
            archivedEpisodes = petEpisodes.filter { it.status != EpisodeStatus.ACTIVE },
            schedules = petSchedules,
            preventatives = petPreventatives,
            visits = petVisits,
            clinicsById = allClinics.associateBy { it.uuid },
            currentFood = effectiveFood,
            activeTemporaryFood = foodResolution.activeTemporaryFood,
            pausedMainFood = pausedMain,
            expiredTemporaryFood = foodResolution.expiredTemporaryFood,
            mainFoods = mainFoods,
            foodStockEstimate = effectiveFood?.let { FoodStockEstimator.estimate(it) },
            pausedMainStockEstimate = pausedMain?.let { FoodStockEstimator.estimate(it) },
            previousFoods = petFoods.filter { it.uuid !in activeIds },
            foodLogs = petFoodLogs,
            todayMedicationTasks = todayMedTasks,
            activeTransition = activeTransition,
            transitionDayPlan = activeTransition?.let { FoodTransitionCalculator.planForDate(it, todayEpochDay) }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CareUiState()
    )

    fun selectPet(uuid: String) {
        viewModelScope.launch {
            preferencesRepository.setLastSelectedPetUuid(uuid)
        }
    }

    fun selectSegment(segment: CareSegment) {
        segmentFlow.value = segment
    }

    fun saveTreatment(petUuid: String, request: TreatmentSaveRequest, onSaved: () -> Unit) {
        viewModelScope.launch {
            val editingUuid = request.editingScheduleUuid
            if (editingUuid != null) {
                val existing = uiState.value.schedules.firstOrNull { it.uuid == editingUuid }
                val base = existing?.copy(
                    episodeUuid = request.existingEpisodeUuid,
                    medicationName = request.medicationName,
                    dosageDisplay = request.dosageDisplay,
                    dosageValue = request.dosageValue,
                    dosageUnitName = request.dosageUnitName,
                    route = request.route,
                    pattern = request.pattern,
                    timesOfDayMinutes = request.timesOfDayMinutes,
                    intervalHours = request.intervalHours,
                    intervalDays = request.intervalDays,
                    startDateEpochDay = request.startDateEpochDay,
                    endDateEpochDay = request.endDateEpochDay,
                    priority = request.priority,
                    instructions = request.instructions
                ) ?: MedicationSchedule(
                    uuid = editingUuid,
                    petUuid = petUuid,
                    episodeUuid = request.existingEpisodeUuid,
                    medicationName = request.medicationName,
                    dosageDisplay = request.dosageDisplay,
                    dosageValue = request.dosageValue,
                    dosageUnitName = request.dosageUnitName,
                    route = request.route,
                    pattern = request.pattern,
                    timesOfDayMinutes = request.timesOfDayMinutes,
                    intervalHours = request.intervalHours,
                    intervalDays = request.intervalDays,
                    startDateEpochDay = request.startDateEpochDay,
                    endDateEpochDay = request.endDateEpochDay,
                    priority = request.priority,
                    instructions = request.instructions,
                    isActive = true
                )
                careRepository.saveMedicationSchedule(base)
                onSaved()
                return@launch
            }

            var episodeUuid = request.existingEpisodeUuid
            if (episodeUuid == null && !request.newEpisodeTitle.isNullOrBlank()) {
                val created = careRepository.saveEpisode(
                    TreatmentEpisode(
                        uuid = UUID.randomUUID().toString(),
                        petUuid = petUuid,
                        title = request.newEpisodeTitle,
                        diagnosisNote = request.newEpisodeDiagnosis,
                        status = EpisodeStatus.ACTIVE,
                        startedAt = System.currentTimeMillis()
                    )
                )
                episodeUuid = created.uuid
            }

            careRepository.saveMedicationSchedule(
                MedicationSchedule(
                    uuid = UUID.randomUUID().toString(),
                    petUuid = petUuid,
                    episodeUuid = episodeUuid,
                    medicationName = request.medicationName,
                    dosageDisplay = request.dosageDisplay,
                    dosageValue = request.dosageValue,
                    dosageUnitName = request.dosageUnitName,
                    route = request.route,
                    pattern = request.pattern,
                    timesOfDayMinutes = request.timesOfDayMinutes,
                    intervalHours = request.intervalHours,
                    intervalDays = request.intervalDays,
                    startDateEpochDay = request.startDateEpochDay,
                    endDateEpochDay = request.endDateEpochDay,
                    priority = request.priority,
                    instructions = request.instructions,
                    isActive = true
                )
            )
            onSaved()
        }
    }

    fun completeMedicationSchedule(schedule: MedicationSchedule, onDone: () -> Unit) {
        viewModelScope.launch {
            val today = LocalDate.now().toEpochDay()
            val clampedEnd = when {
                today < schedule.startDateEpochDay -> schedule.startDateEpochDay
                schedule.endDateEpochDay != null && schedule.endDateEpochDay < today -> schedule.endDateEpochDay
                else -> today
            }
            careRepository.saveMedicationSchedule(
                schedule.copy(
                    isActive = false,
                    endDateEpochDay = clampedEnd
                )
            )
            onDone()
        }
    }

    fun splitMedicationSchedule(
        schedule: MedicationSchedule,
        parts: List<String>,
        onDone: (Int) -> Unit
    ) {
        if (parts.size < 2) return
        viewModelScope.launch {
            // Keep first schedule UUID so existing logs stay attached, create new entries for the rest.
            careRepository.saveMedicationSchedule(
                schedule.copy(medicationName = parts.first())
            )
            parts.drop(1).forEach { name ->
                careRepository.saveMedicationSchedule(
                    schedule.copy(
                        uuid = UUID.randomUUID().toString(),
                        medicationName = name,
                        createdAt = 0L,
                        updatedAt = 0L
                    )
                )
            }
            onDone(parts.size)
        }
    }

    fun markMedicationTaskCompleted(task: CareTaskItem, onDone: () -> Unit = {}) {
        viewModelScope.launch {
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

    fun undoMedicationTaskAction(occurrenceKey: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            careRepository.undoTaskAction(occurrenceKey)
            onDone()
        }
    }

    fun completeEpisode(episodeUuid: String, onDone: () -> Unit) {
        viewModelScope.launch {
            careRepository.completeEpisode(episodeUuid, EpisodeStatus.COMPLETED)
            onDone()
        }
    }

    fun updateEpisode(episode: TreatmentEpisode, onDone: () -> Unit) {
        viewModelScope.launch {
            careRepository.saveEpisode(episode)
            onDone()
        }
    }

    fun deleteEpisode(episodeUuid: String, onDone: () -> Unit) {
        viewModelScope.launch {
            careRepository.softDeleteEpisode(episodeUuid)
            onDone()
        }
    }

    fun setVisitEpisodeLink(visit: VetVisit, episodeUuid: String?, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            clinicRepository.saveVisit(visit.copy(episodeUuid = episodeUuid))
            onDone()
        }
    }

    fun toggleScheduleActive(schedule: MedicationSchedule) {
        viewModelScope.launch {
            careRepository.setMedicationScheduleActive(schedule.uuid, !schedule.isActive)
        }
    }

    fun deleteSchedule(scheduleUuid: String, onDone: () -> Unit) {
        viewModelScope.launch {
            careRepository.softDeleteMedicationSchedule(scheduleUuid)
            onDone()
        }
    }

    fun savePreventative(petUuid: String, request: PreventativeSaveRequest, onSaved: () -> Unit) {
        viewModelScope.launch {
            val editingUuid = request.editingUuid
            val existing = editingUuid?.let { id ->
                uiState.value.preventatives.firstOrNull { it.uuid == id }
            }
            val uuid = editingUuid ?: UUID.randomUUID().toString()
            val photoPath = when {
                request.stickerPhotoUri != null -> photoStorage.saveVaccineStickerPhoto(request.stickerPhotoUri, uuid)
                request.removeExistingStickerPhoto -> null
                else -> existing?.stickerPhotoPath
            }
            careRepository.savePreventative(
                PreventativeRecord(
                    uuid = uuid,
                    petUuid = existing?.petUuid ?: petUuid,
                    type = request.type,
                    title = request.title,
                    brandOrVaccine = request.brandOrVaccine,
                    batchNumber = request.batchNumber,
                    isRabies = request.isRabies,
                    administeredAt = request.administeredAtMillis,
                    nextDueDateEpochDay = request.nextDueDateEpochDay,
                    autoDewormingDaysBefore = request.autoDewormingDaysBefore,
                    reminderLeadDaysCsv = request.reminderLeadDaysCsv,
                    clinicBookingEnabled = request.clinicBookingEnabled,
                    stickerPhotoPath = photoPath,
                    note = request.note,
                    createdAt = existing?.createdAt ?: request.administeredAtMillis
                )
            )
            onSaved()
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
                    uuid = UUID.randomUUID().toString(),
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

    fun logQuickCareDone(petUuid: String, type: PreventativeType, repeatInDays: Long, onDone: () -> Unit) {
        viewModelScope.launch {
            val today = LocalDate.now()
            val millis = today.atTime(LocalTime.NOON).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            careRepository.savePreventative(
                PreventativeRecord(
                    uuid = UUID.randomUUID().toString(),
                    petUuid = petUuid,
                    type = type,
                    title = type.labelRu,
                    administeredAt = millis,
                    nextDueDateEpochDay = today.plusDays(repeatInDays).toEpochDay()
                )
            )
            onDone()
        }
    }

    fun deletePreventative(record: PreventativeRecord, onDone: () -> Unit) {
        viewModelScope.launch {
            careRepository.softDeletePreventative(record.uuid)
            onDone()
        }
    }

    fun saveFoodProfile(profile: FoodProfile, onSaved: () -> Unit) {
        viewModelScope.launch {
            careRepository.saveFoodProfile(profile)
            onSaved()
        }
    }

    fun deductOneDayFood(profile: FoodProfile, onDone: () -> Unit) {
        viewModelScope.launch {
            val today = LocalDate.now()
            val occKey = FoodFeedingLogic.dayOccurrenceKey(profile.uuid, today.toEpochDay())
            val scheduledAt = today.atTime(LocalTime.of(20, 0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            careRepository.recordFoodPortion(
                profile = profile,
                occurrenceKey = occKey,
                scheduledAt = scheduledAt,
                actualGrams = FoodFeedingLogic.roundGrams(profile.dailyAmount),
                portionFraction = 1f,
                isAutoLogged = false
            )
            onDone()
        }
    }

    fun recordFoodPortionForDay(
        profile: FoodProfile,
        epochDay: Long,
        actualGrams: Float,
        portionFraction: Float?,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            val occKey = FoodFeedingLogic.dayOccurrenceKey(profile.uuid, epochDay)
            val scheduledAt = LocalDate.ofEpochDay(epochDay)
                .atTime(LocalTime.of(20, 0))
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
            careRepository.recordFoodPortion(
                profile = profile,
                occurrenceKey = occKey,
                scheduledAt = scheduledAt,
                actualGrams = actualGrams,
                portionFraction = portionFraction,
                isAutoLogged = false
            )
            onDone()
        }
    }

    fun finishTemporaryFood(tempFoodUuid: String, onDone: () -> Unit) {
        viewModelScope.launch {
            careRepository.finishTemporaryFood(tempFoodUuid)
            onDone()
        }
    }

    fun runFoodAutoMaintenance() {
        viewModelScope.launch {
            runCatching { careRepository.runFoodAutoMaintenance() }
        }
    }

    fun deleteFoodProfile(uuid: String, onDone: () -> Unit) {
        viewModelScope.launch {
            careRepository.softDeleteFoodProfile(uuid)
            onDone()
        }
    }

    fun startFoodTransition(transition: FoodTransition, onSaved: () -> Unit) {
        viewModelScope.launch {
            careRepository.saveFoodTransition(transition)
            onSaved()
        }
    }

    fun finishFoodTransition(uuid: String, onDone: () -> Unit) {
        viewModelScope.launch {
            careRepository.finishFoodTransition(uuid)
            onDone()
        }
    }
}
