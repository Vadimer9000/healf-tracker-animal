package com.petpulse.tracker.feature.medcard

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.database.CareRepository
import com.petpulse.tracker.core.database.ClinicRepository
import com.petpulse.tracker.core.database.CustomMetricRepository
import com.petpulse.tracker.core.database.PetRepository
import com.petpulse.tracker.core.database.VitalsRepository
import com.petpulse.tracker.core.domain.vitals.WeightAlertAnalyzer
import com.petpulse.tracker.core.domain.vitals.WeightAnalysisResult
import com.petpulse.tracker.core.model.BreathingRecord
import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.CustomMetricRecord
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetModule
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

enum class TimelineFilter(val labelRu: String) {
    ALL("Все"),
    WEIGHT("Вес"),
    TEMPERATURE("Температура"),
    BREATHING("ЧДД"),
    SYMPTOMS("Симптомы"),
    CUSTOM("Свои"),
    VISITS("Приёмы")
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
    val timelineFilter: TimelineFilter = TimelineFilter.ALL,
    val weights: List<WeightRecord> = emptyList(),
    val temperatures: List<TemperatureRecord> = emptyList(),
    val breathings: List<BreathingRecord> = emptyList(),
    val symptoms: List<SymptomLog> = emptyList(),
    val customMetrics: List<CustomMetricDefinition> = emptyList(),
    val customMetricRecords: List<CustomMetricRecord> = emptyList(),
    val treatmentEpisodes: List<TreatmentEpisode> = emptyList(),
    val visits: List<VetVisit> = emptyList(),
    val clinicsById: Map<String, VetClinic> = emptyMap(),
    val doctorsById: Map<String, VetDoctor> = emptyMap(),
    val weightAnalysis: WeightAnalysisResult? = null
) {
    private val modules: Set<PetModule>
        get() = activePet?.enabledModules ?: PetModule.entries.toSet()

    val enabledMetrics: List<VitalsMetric>
        get() = VitalsMetric.entries.filter { it.module in modules }

    val enabledModes: List<MedcardMode>
        get() = buildList {
            if (enabledMetrics.isNotEmpty() || customMetrics.isNotEmpty()) {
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
        get() = selectedCustomMetricUuid?.let { id -> customMetrics.firstOrNull { it.uuid == id } }

    val effectiveMetric: VitalsMetric?
        get() {
            if (selectedCustomMetric != null) return null
            return if (metric in enabledMetrics) metric else enabledMetrics.firstOrNull()
        }

    val enabledTimelineFilters: List<TimelineFilter>
        get() = buildList {
            add(TimelineFilter.ALL)
            if (PetModule.WEIGHT in modules) add(TimelineFilter.WEIGHT)
            if (PetModule.TEMPERATURE in modules) add(TimelineFilter.TEMPERATURE)
            if (PetModule.BREATHING_RR in modules) add(TimelineFilter.BREATHING)
            if (PetModule.SYMPTOMS in modules) add(TimelineFilter.SYMPTOMS)
            if (customMetrics.isNotEmpty()) add(TimelineFilter.CUSTOM)
            if (PetModule.VET_VISITS in modules) add(TimelineFilter.VISITS)
        }

    val effectiveTimelineFilter: TimelineFilter
        get() = if (timelineFilter in enabledTimelineFilters) timelineFilter else TimelineFilter.ALL

    fun filteredWeights(nowMillis: Long): List<WeightRecord> = filterByPeriod(weights, period, nowMillis) { it.recordedAt }
    fun filteredTemperatures(nowMillis: Long): List<TemperatureRecord> = filterByPeriod(temperatures, period, nowMillis) { it.recordedAt }
    fun filteredBreathings(nowMillis: Long): List<BreathingRecord> = filterByPeriod(breathings, period, nowMillis) { it.recordedAt }
    fun filteredCustomMetricRecords(metricUuid: String, nowMillis: Long): List<CustomMetricRecord> =
        filterByPeriod(customMetricRecords.filter { it.metricUuid == metricUuid }, period, nowMillis) { it.recordedAt }

    val timelineEntries: List<TimelineEntry>
        get() {
            val activeFilter = effectiveTimelineFilter
            val metricsById = customMetrics.associateBy { it.uuid }
            val all = buildList {
                if (PetModule.WEIGHT in modules && (activeFilter == TimelineFilter.ALL || activeFilter == TimelineFilter.WEIGHT)) {
                    weights.forEach { add(TimelineEntry.Weight(it)) }
                }
                if (PetModule.TEMPERATURE in modules && (activeFilter == TimelineFilter.ALL || activeFilter == TimelineFilter.TEMPERATURE)) {
                    temperatures.forEach { add(TimelineEntry.Temperature(it)) }
                }
                if (PetModule.BREATHING_RR in modules && (activeFilter == TimelineFilter.ALL || activeFilter == TimelineFilter.BREATHING)) {
                    breathings.forEach { add(TimelineEntry.Breathing(it)) }
                }
                if (PetModule.SYMPTOMS in modules && (activeFilter == TimelineFilter.ALL || activeFilter == TimelineFilter.SYMPTOMS)) {
                    symptoms.forEach { add(TimelineEntry.Symptom(it)) }
                }
                if (activeFilter == TimelineFilter.ALL || activeFilter == TimelineFilter.CUSTOM) {
                    customMetricRecords.forEach { rec ->
                        val def = metricsById[rec.metricUuid] ?: return@forEach
                        add(TimelineEntry.CustomMetric(rec, def))
                    }
                }
                if (PetModule.VET_VISITS in modules && (activeFilter == TimelineFilter.ALL || activeFilter == TimelineFilter.VISITS)) {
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
    private val timelineFilter = MutableStateFlow(TimelineFilter.ALL)

    private data class ControlState(
        val mode: MedcardMode,
        val metric: VitalsMetric,
        val customMetricUuid: String?,
        val period: ChartPeriod,
        val filter: TimelineFilter
    )

    private data class AllVitals(
        val weights: List<WeightRecord>,
        val temperatures: List<TemperatureRecord>,
        val breathings: List<BreathingRecord>,
        val symptoms: List<SymptomLog>
    )

    private data class AllClinicData(
        val episodes: List<TreatmentEpisode>,
        val visits: List<VetVisit>,
        val clinics: List<VetClinic>,
        val doctors: List<VetDoctor>
    )

    private data class AllCustomMetrics(
        val definitions: List<CustomMetricDefinition>,
        val records: List<CustomMetricRecord>
    )

    private val controlsFlow = combine(mode, metric, selectedCustomMetricUuid, period, timelineFilter) { m, met, customId, p, f ->
        ControlState(m, met, customId, p, f)
    }

    private val vitalsFlow = combine(
        vitalsRepository.observeAllWeights(),
        vitalsRepository.observeAllTemperatures(),
        vitalsRepository.observeAllBreathings(),
        vitalsRepository.observeAllSymptoms()
    ) { w, t, b, s ->
        AllVitals(w, t, b, s)
    }

    private val clinicDataFlow = combine(
        careRepository.observeAllEpisodes(),
        clinicRepository.observeAllVisits(),
        clinicRepository.observeClinics(),
        clinicRepository.observeDoctors()
    ) { episodes, visits, clinics, doctors ->
        AllClinicData(episodes, visits, clinics, doctors)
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
        clinicDataFlow,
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
        val petVisits = if (petUuid != null) clinicData.visits.filter { it.petUuid == petUuid } else emptyList()

        val analysis = activePet?.let { pet ->
            WeightAlertAnalyzer.analyze(
                records = petWeights,
                preset = SpeciesPresets.forSpecies(pet.species),
                customWeightDropPercent = pet.customWeightDropPercent
            )
        }

        MedcardUiState(
            pets = pets,
            activePet = activePet,
            mode = controls.mode,
            metric = controls.metric,
            selectedCustomMetricUuid = controls.customMetricUuid?.takeIf { id -> petCustomDefs.any { it.uuid == id } },
            period = controls.period,
            timelineFilter = controls.filter,
            weights = petWeights,
            temperatures = petTemps,
            breathings = petBreathings,
            symptoms = petSymptoms,
            customMetrics = petCustomDefs,
            customMetricRecords = petCustomRecs,
            treatmentEpisodes = petEpisodes,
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

    fun cyclePet(forward: Boolean) {
        val state = uiState.value
        val pets = state.pets
        if (pets.size < 2) return
        val currentIdx = pets.indexOfFirst { it.uuid == state.activePet?.uuid }.coerceAtLeast(0)
        val nextIdx = if (forward) {
            (currentIdx + 1) % pets.size
        } else {
            (currentIdx - 1 + pets.size) % pets.size
        }
        selectPet(pets[nextIdx].uuid)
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

    fun saveCustomMetric(metricDef: CustomMetricDefinition, onSaved: (CustomMetricDefinition) -> Unit = {}) {
        viewModelScope.launch {
            val saved = customMetricRepository.saveMetric(metricDef)
            selectedCustomMetricUuid.value = saved.uuid
            mode.value = MedcardMode.GRAPHS
            onSaved(saved)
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
            }
        }
    }
}
