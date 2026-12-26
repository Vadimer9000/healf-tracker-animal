package com.petpulse.tracker.feature.medcard

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.database.CareRepository
import com.petpulse.tracker.core.database.ClinicRepository
import com.petpulse.tracker.core.database.CustomMetricRepository
import com.petpulse.tracker.core.database.PetRepository
import com.petpulse.tracker.core.database.VitalsRepository
import com.petpulse.tracker.core.domain.clinics.DoctorSuggestionHelper
import com.petpulse.tracker.core.domain.vitals.WeightAlertAnalyzer
import com.petpulse.tracker.core.domain.vitals.WeightAnalysisResult
import com.petpulse.tracker.core.model.BreathingRecord
import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.CustomMetricRecord
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.SymptomLog
import com.petpulse.tracker.core.model.TemperatureRecord
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.model.WeightRecord
import com.petpulse.tracker.core.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

private const val MILLIS_PER_DAY = 86_400_000L

enum class MedcardMode(val labelRu: String) {
    GRAPHS("Графики"),
    TIMELINE("Таймлайн"),
    VISITS("Приёмы")
}

enum class VitalsMetric(val labelRu: String, val module: PetModule) {
    WEIGHT("Вес", PetModule.WEIGHT),
    TEMPERATURE("Температура", PetModule.TEMPERATURE),
    BREATHING("ЧДД", PetModule.BREATHING_RR)
}

enum class ChartPeriod(val labelRu: String, val days: Int?) {
    WEEK_7("7 дн", 7),
    MONTH_30("30 дн", 30),
    MONTH_90("90 дн", 90),
    ALL("Всё", null)
}

@Immutable
sealed interface TimelineFilter {
    val key: String
    val labelRu: String

    data object All : TimelineFilter {
        override val key: String = "all"
        override val labelRu: String = "Все"
    }

    data class Module(val module: PetModule, override val labelRu: String) : TimelineFilter {
        override val key: String = "module_${module.name}"
    }

    data class CustomMetric(val metricUuid: String, override val labelRu: String) : TimelineFilter {
        override val key: String = "custom_$metricUuid"
    }
}

fun PreventativeType.toPetModule(): PetModule = when (this) {
    PreventativeType.VACCINATION -> PetModule.VACCINATIONS
    PreventativeType.DEWORMING, PreventativeType.FLEA_TICK -> PetModule.ANTIPARASITIC
    PreventativeType.CLAWS_BEAK_TEETH, PreventativeType.GROOMING_BATH,
    PreventativeType.EAR_CLEANING, PreventativeType.TEETH_CLEANING,
    PreventativeType.ANAL_GLANDS -> PetModule.TEETH_CLAWS_BEAK
    PreventativeType.CAGE_CLEANING -> PetModule.CAGE_CLEANING
    PreventativeType.VITAMIN_C -> PetModule.VITAMIN_C
    PreventativeType.CHECKUP, PreventativeType.OTHER -> PetModule.SYMPTOMS
}

@Immutable
sealed interface TimelineEntry {
    val uuid: String
    val recordedAt: Long

    data class Weight(val record: WeightRecord) : TimelineEntry {
        override val uuid: String = record.uuid
        override val recordedAt: Long = record.recordedAt
    }

    data class Temperature(val record: TemperatureRecord) : TimelineEntry {
        override val uuid: String = record.uuid
        override val recordedAt: Long = record.recordedAt
    }

    data class Breathing(val record: BreathingRecord) : TimelineEntry {
        override val uuid: String = record.uuid
        override val recordedAt: Long = record.recordedAt
    }

    data class Symptom(val log: SymptomLog) : TimelineEntry {
        override val uuid: String = log.uuid
        override val recordedAt: Long = log.recordedAt
    }

    data class CustomMetric(
        val record: CustomMetricRecord,
        val metric: CustomMetricDefinition
    ) : TimelineEntry {
        override val uuid: String = record.uuid
        override val recordedAt: Long = record.recordedAt
    }

    data class Episode(val episode: TreatmentEpisode) : TimelineEntry {
        override val uuid: String = episode.uuid
        override val recordedAt: Long = episode.startedAt
    }

    data class Preventative(val record: PreventativeRecord) : TimelineEntry {
        override val uuid: String = record.uuid
        override val recordedAt: Long = record.administeredAt
    }

    data class Food(val profile: FoodProfile) : TimelineEntry {
        override val uuid: String = profile.uuid
        override val recordedAt: Long = profile.createdAt
    }

    data class Visit(val visit: VetVisit) : TimelineEntry {
        override val uuid: String = visit.uuid
        override val recordedAt: Long = visit.visitedAt
    }
}

@Immutable
data class MedcardUiState(
    val pets: List<Pet> = emptyList(),
    val activePet: Pet? = null,
    val mode: MedcardMode = MedcardMode.GRAPHS,
    val metric: VitalsMetric = VitalsMetric.WEIGHT,
    val selectedCustomMetricUuid: String? = null,
    val period: ChartPeriod = ChartPeriod.MONTH_30,
    val timelineFilter: TimelineFilter = TimelineFilter.All,
    val visitSearchQuery: String = "",
    val weights: List<WeightRecord> = emptyList(),
    val temperatures: List<TemperatureRecord> = emptyList(),
    val breathings: List<BreathingRecord> = emptyList(),
    val symptoms: List<SymptomLog> = emptyList(),
    val customMetrics: List<CustomMetricDefinition> = emptyList(),
    val customMetricRecords: List<CustomMetricRecord> = emptyList(),
    val treatmentEpisodes: List<TreatmentEpisode> = emptyList(),
    val medicationSchedules: List<MedicationSchedule> = emptyList(),
    val preventatives: List<PreventativeRecord> = emptyList(),
    val foodProfiles: List<FoodProfile> = emptyList(),
    val visits: List<VetVisit> = emptyList(),
    val clinicsById: Map<String, VetClinic> = emptyMap(),
    val doctorsById: Map<String, VetDoctor> = emptyMap(),
    val weightAnalysis: WeightAnalysisResult? = null
) {
    val episodesById: Map<String, TreatmentEpisode>
        get() = treatmentEpisodes.associateBy { it.uuid }

    fun schedulesForEpisode(episodeUuid: String): List<MedicationSchedule> =
        medicationSchedules.filter { it.episodeUuid == episodeUuid }
    private val modules: Set<PetModule>
        get() = activePet?.enabledModules ?: PetModule.entries.toSet()

    private val species: PetSpecies
        get() = activePet?.species ?: PetSpecies.CUSTOM

    val enabledMetrics: List<VitalsMetric>
        get() = VitalsMetric.entries.filter { it.module in modules }

    val enabledCustomMetrics: List<CustomMetricDefinition>
        get() = customMetrics.filter { it.isEnabled }

    val enabledModes: List<MedcardMode>
        get() = buildList {
            if (enabledMetrics.isNotEmpty() || enabledCustomMetrics.isNotEmpty()) {
                add(MedcardMode.GRAPHS)
            }
            add(MedcardMode.TIMELINE)
            if (PetModule.VET_VISITS in modules) {
                add(MedcardMode.VISITS)
            }
        }

    val effectiveMode: MedcardMode
        get() = if (mode in enabledModes) mode else enabledModes.firstOrNull() ?: MedcardMode.TIMELINE

    val selectedCustomMetric: CustomMetricDefinition?
        get() = selectedCustomMetricUuid?.let { id -> enabledCustomMetrics.firstOrNull { it.uuid == id } }

    val effectiveMetric: VitalsMetric?
        get() {
            if (selectedCustomMetric != null) return null
            return if (metric in enabledMetrics) metric else enabledMetrics.firstOrNull()
        }

    private fun countForModule(module: PetModule): Int = when (module) {
        PetModule.WEIGHT -> weights.size
        PetModule.TEMPERATURE -> temperatures.size
        PetModule.BREATHING_RR -> breathings.size
        PetModule.SYMPTOMS -> symptoms.size
        PetModule.MEDICATIONS -> treatmentEpisodes.size
        PetModule.VET_VISITS -> visits.size
        PetModule.FOOD -> foodProfiles.count { it.createdAt > 0L }
        PetModule.VACCINATIONS -> preventatives.count { it.type == PreventativeType.VACCINATION }
        PetModule.ANTIPARASITIC -> preventatives.count {
            it.type == PreventativeType.DEWORMING || it.type == PreventativeType.FLEA_TICK
        }
        PetModule.VITAMIN_C -> preventatives.count { it.type == PreventativeType.VITAMIN_C }
        PetModule.CAGE_CLEANING -> preventatives.count { it.type == PreventativeType.CAGE_CLEANING }
        PetModule.TEETH_CLAWS_BEAK -> preventatives.count { it.type == PreventativeType.CLAWS_BEAK_TEETH }
        PetModule.MOLTING_DROPPINGS -> 0
    }

    /**
     * Timeline filter chips derived strictly from active pet modules & enabled custom metrics.
     * Categories without records are hidden to keep the filter strip clean.
     */
    val enabledTimelineFilters: List<TimelineFilter>
        get() {
            val result = mutableListOf<TimelineFilter>(TimelineFilter.All)
            val orderedModules = listOf(
                PetModule.WEIGHT,
                PetModule.TEMPERATURE,
                PetModule.BREATHING_RR,
                PetModule.SYMPTOMS,
                PetModule.VET_VISITS,
                PetModule.MEDICATIONS,
                PetModule.VACCINATIONS,
                PetModule.ANTIPARASITIC,
                PetModule.FOOD,
                PetModule.VITAMIN_C,
                PetModule.CAGE_CLEANING,
                PetModule.TEETH_CLAWS_BEAK,
                PetModule.MOLTING_DROPPINGS
            )
            orderedModules.forEach { mod ->
                if (mod in modules && countForModule(mod) > 0) {
                    result.add(TimelineFilter.Module(mod, mod.shortLabelForSpecies(species)))
                }
            }
            enabledCustomMetrics.forEach { def ->
                val hasRecords = customMetricRecords.any { it.metricUuid == def.uuid }
                if (hasRecords) {
                    result.add(TimelineFilter.CustomMetric(def.uuid, def.name))
                }
            }
            return result
        }

    val effectiveTimelineFilter: TimelineFilter
        get() = if (enabledTimelineFilters.any { it.key == timelineFilter.key }) {
            timelineFilter
        } else {
            TimelineFilter.All
        }

    fun filteredWeights(nowMillis: Long): List<WeightRecord> = filterByPeriod(weights, period, nowMillis) { it.recordedAt }
    fun filteredTemperatures(nowMillis: Long): List<TemperatureRecord> = filterByPeriod(temperatures, period, nowMillis) { it.recordedAt }
    fun filteredBreathings(nowMillis: Long): List<BreathingRecord> = filterByPeriod(breathings, period, nowMillis) { it.recordedAt }
    fun filteredCustomMetricRecords(metricUuid: String, nowMillis: Long): List<CustomMetricRecord> =
        filterByPeriod(customMetricRecords.filter { it.metricUuid == metricUuid }, period, nowMillis) { it.recordedAt }

    val filteredVisits: List<VetVisit>
        get() {
            val q = visitSearchQuery.trim().lowercase()
            if (q.isEmpty()) return visits
            return visits.filter { visit ->
                val clinic = DoctorSuggestionHelper.resolveVisitClinicName(visit, clinicsById).orEmpty()
                val doctor = DoctorSuggestionHelper.resolveVisitDoctor(visit, doctorsById).fullName.orEmpty()
                visit.reason.lowercase().contains(q) ||
                    visit.diagnosis.orEmpty().lowercase().contains(q) ||
                    visit.prescriptionSummary.orEmpty().lowercase().contains(q) ||
                    visit.note.orEmpty().lowercase().contains(q) ||
                    clinic.lowercase().contains(q) ||
                    doctor.lowercase().contains(q)
            }
        }

    val timelineEntries: List<TimelineEntry>
        get() {
            val activeFilter = effectiveTimelineFilter
            val enabledCustomById = enabledCustomMetrics.associateBy { it.uuid }

            fun matchesModule(mod: PetModule): Boolean =
                mod in modules && (activeFilter is TimelineFilter.All || (activeFilter is TimelineFilter.Module && activeFilter.module == mod))

            val all = buildList {
                if (matchesModule(PetModule.WEIGHT)) {
                    weights.forEach { add(TimelineEntry.Weight(it)) }
                }
                if (matchesModule(PetModule.TEMPERATURE)) {
                    temperatures.forEach { add(TimelineEntry.Temperature(it)) }
                }
                if (matchesModule(PetModule.BREATHING_RR)) {
                    breathings.forEach { add(TimelineEntry.Breathing(it)) }
                }
                if (matchesModule(PetModule.SYMPTOMS)) {
                    symptoms.forEach { add(TimelineEntry.Symptom(it)) }
                }
                if (activeFilter is TimelineFilter.All || activeFilter is TimelineFilter.CustomMetric) {
                    customMetricRecords.forEach { rec ->
                        val def = enabledCustomById[rec.metricUuid] ?: return@forEach
                        if (activeFilter is TimelineFilter.CustomMetric && activeFilter.metricUuid != def.uuid) {
                            return@forEach
                        }
                        add(TimelineEntry.CustomMetric(rec, def))
                    }
                }
                if (matchesModule(PetModule.MEDICATIONS)) {
                    treatmentEpisodes.forEach { add(TimelineEntry.Episode(it)) }
                }
                if (matchesModule(PetModule.FOOD)) {
                    foodProfiles.filter { it.createdAt > 0L }.forEach { add(TimelineEntry.Food(it)) }
                }
                preventatives.forEach { rec ->
                    val mod = rec.type.toPetModule()
                    if (matchesModule(mod)) {
                        add(TimelineEntry.Preventative(rec))
                    }
                }
                if (matchesModule(PetModule.VET_VISITS)) {
                    visits.forEach { add(TimelineEntry.Visit(it)) }
                }
            }
            return all.sortedByDescending { it.recordedAt }
        }
}

private fun <T> filterByPeriod(
    items: List<T>,
    period: ChartPeriod,
    nowMillis: Long,
    timestamp: (T) -> Long
): List<T> {
    val days = period.days ?: return items.sortedBy(timestamp)
    val cutoff = nowMillis - days * MILLIS_PER_DAY
    return items.filter { timestamp(it) >= cutoff }.sortedBy(timestamp)
}

@HiltViewModel
class MedcardViewModel @Inject constructor(
    petRepository: PetRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val vitalsRepository: VitalsRepository,
    private val careRepository: CareRepository,
    private val clinicRepository: ClinicRepository,
    private val customMetricRepository: CustomMetricRepository
) : ViewModel() {

    private val mode = MutableStateFlow(MedcardMode.GRAPHS)
    private val metric = MutableStateFlow(VitalsMetric.WEIGHT)
    private val selectedCustomMetricUuid = MutableStateFlow<String?>(null)
    private val period = MutableStateFlow(ChartPeriod.MONTH_30)
    private val timelineFilter = MutableStateFlow<TimelineFilter>(TimelineFilter.All)
    private val visitSearchQuery = MutableStateFlow("")

    private data class ControlState(
        val mode: MedcardMode,
        val metric: VitalsMetric,
        val customMetricUuid: String?,
        val period: ChartPeriod,
        val filter: TimelineFilter,
        val visitQuery: String
    )

    private data class AllVitals(
        val weights: List<WeightRecord>,
        val temperatures: List<TemperatureRecord>,
        val breathings: List<BreathingRecord>,
        val symptoms: List<SymptomLog>
    )

    private data class AllClinicAndCareData(
        val episodes: List<TreatmentEpisode>,
        val schedules: List<MedicationSchedule>,
        val preventatives: List<PreventativeRecord>,
        val foodProfiles: List<FoodProfile>,
        val visits: List<VetVisit>,
        val clinics: List<VetClinic>,
        val doctors: List<VetDoctor>
    )

    private data class AllCustomMetrics(
        val definitions: List<CustomMetricDefinition>,
        val records: List<CustomMetricRecord>
    )

    private val controlsFlow = combine(
        combine(mode, metric, selectedCustomMetricUuid) { m, met, customId -> Triple(m, met, customId) },
        combine(period, timelineFilter, visitSearchQuery) { p, f, q -> Triple(p, f, q) }
    ) { (m, met, customId), (p, f, q) ->
        ControlState(m, met, customId, p, f, q)
    }

    private val vitalsFlow = combine(
        vitalsRepository.observeAllWeights(),
        vitalsRepository.observeAllTemperatures(),
        vitalsRepository.observeAllBreathings(),
        vitalsRepository.observeAllSymptoms()
    ) { w, t, b, s ->
        AllVitals(w, t, b, s)
    }

    private val carePartFlow = combine(
        careRepository.observeAllEpisodes(),
        careRepository.observeAllMedicationSchedules(),
        careRepository.observeAllPreventatives(),
        careRepository.observeAllFoodProfiles()
    ) { e, s, p, f -> listOf(e, s, p, f) }

    private val clinicAndCareFlow = combine(
        carePartFlow,
        combine(
            clinicRepository.observeAllVisits(),
            clinicRepository.observeClinics(),
            clinicRepository.observeDoctors()
        ) { v, c, d -> Triple(v, c, d) }
    ) { careList, (visits, clinics, doctors) ->
        @Suppress("UNCHECKED_CAST")
        val episodes = careList[0] as List<TreatmentEpisode>
        @Suppress("UNCHECKED_CAST")
        val schedules = careList[1] as List<MedicationSchedule>
        @Suppress("UNCHECKED_CAST")
        val preventatives = careList[2] as List<PreventativeRecord>
        @Suppress("UNCHECKED_CAST")
        val foods = careList[3] as List<FoodProfile>
        AllClinicAndCareData(episodes, schedules, preventatives, foods, visits, clinics, doctors)
    }

    private val customMetricsFlow = combine(
        customMetricRepository.observeAllMetrics(),
        customMetricRepository.observeAllRecords()
    ) { defs, recs ->
        AllCustomMetrics(defs, recs)
    }

    val uiState: StateFlow<MedcardUiState> = combine(
        combine(petRepository.observeActivePets(), preferencesRepository.preferences) { pets, prefs -> pets to prefs },
        controlsFlow,
        vitalsFlow,
        clinicAndCareFlow,
        customMetricsFlow
    ) { (pets, prefs), controls, vitals, clinicData, customData ->
        val activePet = prefs.lastSelectedPetUuid
            ?.let { id -> pets.firstOrNull { it.uuid == id } }
            ?: pets.firstOrNull()

        val petUuid = activePet?.uuid
        val petWeights = if (petUuid != null) vitals.weights.filter { it.petUuid == petUuid } else emptyList()
        val petTemps = if (petUuid != null) vitals.temperatures.filter { it.petUuid == petUuid } else emptyList()
        val petBreathings = if (petUuid != null) vitals.breathings.filter { it.petUuid == petUuid } else emptyList()
        val petSymptoms = if (petUuid != null) vitals.symptoms.filter { it.petUuid == petUuid } else emptyList()
        val petCustomDefs = if (petUuid != null) customData.definitions.filter { it.petUuid == petUuid } else emptyList()
        val petCustomRecs = if (petUuid != null) customData.records.filter { it.petUuid == petUuid } else emptyList()
        val petEpisodes = if (petUuid != null) clinicData.episodes.filter { it.petUuid == petUuid } else emptyList()
        val petSchedules = if (petUuid != null) clinicData.schedules.filter { it.petUuid == petUuid } else emptyList()
        val petPreventatives = if (petUuid != null) clinicData.preventatives.filter { it.petUuid == petUuid } else emptyList()
        val petFoods = if (petUuid != null) clinicData.foodProfiles.filter { it.petUuid == petUuid } else emptyList()
        val petVisits = if (petUuid != null) clinicData.visits.filter { it.petUuid == petUuid } else emptyList()

        val analysis = activePet?.let { pet ->
            WeightAlertAnalyzer.analyze(
                records = petWeights,
                preset = SpeciesPresets.forSpecies(pet.species),
                customWeightDropPercent = pet.customWeightDropPercent,
                targetMinGrams = pet.targetWeightMinGrams,
                targetMaxGrams = pet.targetWeightMaxGrams
            )
        }

        MedcardUiState(
            pets = pets,
            activePet = activePet,
            mode = controls.mode,
            metric = controls.metric,
            selectedCustomMetricUuid = controls.customMetricUuid?.takeIf { id ->
                petCustomDefs.any { it.uuid == id && it.isEnabled }
            },
            period = controls.period,
            timelineFilter = controls.filter,
            visitSearchQuery = controls.visitQuery,
            weights = petWeights,
            temperatures = petTemps,
            breathings = petBreathings,
            symptoms = petSymptoms,
            customMetrics = petCustomDefs,
            customMetricRecords = petCustomRecs,
            treatmentEpisodes = petEpisodes,
            medicationSchedules = petSchedules,
            preventatives = petPreventatives,
            foodProfiles = petFoods,
            visits = petVisits,
            clinicsById = clinicData.clinics.associateBy { it.uuid },
            doctorsById = clinicData.doctors.associateBy { it.uuid },
            weightAnalysis = analysis
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MedcardUiState()
    )

    fun selectPet(uuid: String) {
        viewModelScope.launch {
            preferencesRepository.setLastSelectedPetUuid(uuid)
        }
    }

    fun setMode(newMode: MedcardMode) {
        mode.value = newMode
    }

    fun setMetric(newMetric: VitalsMetric) {
        selectedCustomMetricUuid.value = null
        metric.value = newMetric
    }

    fun selectCustomMetric(metricUuid: String) {
        selectedCustomMetricUuid.value = metricUuid
    }

    fun setPeriod(newPeriod: ChartPeriod) {
        period.value = newPeriod
    }

    fun setTimelineFilter(newFilter: TimelineFilter) {
        timelineFilter.value = newFilter
    }

    fun setVisitSearchQuery(query: String) {
        visitSearchQuery.value = query
    }

    fun saveCustomMetric(metricDef: CustomMetricDefinition, onSaved: (CustomMetricDefinition) -> Unit = {}) {
        viewModelScope.launch {
            val saved = customMetricRepository.saveMetric(metricDef)
            if (saved.isEnabled && saved.petUuid == uiState.value.activePet?.uuid) {
                selectedCustomMetricUuid.value = saved.uuid
                mode.value = MedcardMode.GRAPHS
            } else if (!saved.isEnabled && selectedCustomMetricUuid.value == saved.uuid) {
                selectedCustomMetricUuid.value = null
            }
            onSaved(saved)
        }
    }

    fun saveCustomMetricForPets(
        template: CustomMetricDefinition,
        targetPetUuids: List<String>,
        onSaved: (Int) -> Unit = {}
    ) {
        viewModelScope.launch {
            val activeId = uiState.value.activePet?.uuid
            var selectedForActive: String? = null
            targetPetUuids.distinct().forEach { pUuid ->
                val saved = customMetricRepository.saveMetric(
                    template.copy(
                        uuid = UUID.randomUUID().toString(),
                        petUuid = pUuid,
                        isEnabled = true
                    )
                )
                if (pUuid == activeId) {
                    selectedForActive = saved.uuid
                }
            }
            if (selectedForActive != null) {
                selectedCustomMetricUuid.value = selectedForActive
                mode.value = MedcardMode.GRAPHS
            }
            onSaved(targetPetUuids.distinct().size)
        }
    }

    fun setCustomMetricEnabled(metricUuid: String, isEnabled: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            customMetricRepository.setMetricEnabled(metricUuid, isEnabled)
            if (!isEnabled && selectedCustomMetricUuid.value == metricUuid) {
                selectedCustomMetricUuid.value = null
            }
            onDone()
        }
    }

    fun deleteCustomMetric(metricUuid: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            customMetricRepository.softDeleteMetric(metricUuid)
            if (selectedCustomMetricUuid.value == metricUuid) {
                selectedCustomMetricUuid.value = null
            }
            onDone()
        }
    }

    fun saveCustomMetricRecord(record: CustomMetricRecord, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            customMetricRepository.saveRecord(record)
            onSaved()
        }
    }

    fun softDeleteEntry(entry: TimelineEntry, onDeleted: () -> Unit) {
        viewModelScope.launch {
            when (entry) {
                is TimelineEntry.Weight -> vitalsRepository.softDeleteWeight(entry.uuid)
                is TimelineEntry.Temperature -> vitalsRepository.softDeleteTemperature(entry.uuid)
                is TimelineEntry.Breathing -> vitalsRepository.softDeleteBreathing(entry.uuid)
                is TimelineEntry.Symptom -> vitalsRepository.softDeleteSymptom(entry.uuid)
                is TimelineEntry.CustomMetric -> customMetricRepository.softDeleteRecord(entry.uuid)
                is TimelineEntry.Episode -> careRepository.softDeleteEpisode(entry.uuid)
                is TimelineEntry.Preventative -> careRepository.softDeletePreventative(entry.uuid)
                is TimelineEntry.Food -> careRepository.softDeleteFoodProfile(entry.uuid)
                is TimelineEntry.Visit -> clinicRepository.softDeleteVisit(entry.uuid)
            }
            onDeleted()
        }
    }

    fun restoreEntry(entry: TimelineEntry) {
        viewModelScope.launch {
            when (entry) {
                is TimelineEntry.Weight -> vitalsRepository.restoreWeight(entry.uuid)
                is TimelineEntry.Temperature -> vitalsRepository.restoreTemperature(entry.uuid)
                is TimelineEntry.Breathing -> vitalsRepository.restoreBreathing(entry.uuid)
                is TimelineEntry.Symptom -> vitalsRepository.restoreSymptom(entry.uuid)
                is TimelineEntry.CustomMetric -> customMetricRepository.restoreRecord(entry.uuid)
                is TimelineEntry.Visit -> clinicRepository.restoreVisit(entry.uuid)
                is TimelineEntry.Episode,
                is TimelineEntry.Preventative,
                is TimelineEntry.Food -> Unit
            }
        }
    }
}
