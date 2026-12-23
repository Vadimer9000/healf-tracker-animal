package com.petpulse.tracker.feature.medcard

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.database.CareRepository
import com.petpulse.tracker.core.database.ClinicRepository
import com.petpulse.tracker.core.database.PetRepository
import com.petpulse.tracker.core.database.VitalsRepository
import com.petpulse.tracker.core.domain.vitals.WeightAlertAnalyzer
import com.petpulse.tracker.core.domain.vitals.WeightAnalysisResult
import com.petpulse.tracker.core.model.BreathingRecord
import com.petpulse.tracker.core.model.Pet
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

enum class VitalsMetric(val labelRu: String) {
    WEIGHT("Вес"),
    TEMPERATURE("Температура"),
    BREATHING("ЧДД")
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
    val period: ChartPeriod = ChartPeriod.MONTH_30,
    val timelineFilter: TimelineFilter = TimelineFilter.ALL,
    val weights: List<WeightRecord> = emptyList(),
    val temperatures: List<TemperatureRecord> = emptyList(),
    val breathings: List<BreathingRecord> = emptyList(),
    val symptoms: List<SymptomLog> = emptyList(),
    val treatmentEpisodes: List<TreatmentEpisode> = emptyList(),
    val visits: List<VetVisit> = emptyList(),
    val clinicsById: Map<String, VetClinic> = emptyMap(),
    val doctorsById: Map<String, VetDoctor> = emptyMap(),
    val weightAnalysis: WeightAnalysisResult? = null
) {
    fun filteredWeights(nowMillis: Long): List<WeightRecord> = filterByPeriod(weights, period, nowMillis) { it.recordedAt }
    fun filteredTemperatures(nowMillis: Long): List<TemperatureRecord> = filterByPeriod(temperatures, period, nowMillis) { it.recordedAt }
    fun filteredBreathings(nowMillis: Long): List<BreathingRecord> = filterByPeriod(breathings, period, nowMillis) { it.recordedAt }

    val timelineEntries: List<TimelineEntry>
        get() {
            val all = buildList {
                if (timelineFilter == TimelineFilter.ALL || timelineFilter == TimelineFilter.WEIGHT) {
                    weights.forEach { add(TimelineEntry.Weight(it)) }
                }
                if (timelineFilter == TimelineFilter.ALL || timelineFilter == TimelineFilter.TEMPERATURE) {
                    temperatures.forEach { add(TimelineEntry.Temperature(it)) }
                }
                if (timelineFilter == TimelineFilter.ALL || timelineFilter == TimelineFilter.BREATHING) {
                    breathings.forEach { add(TimelineEntry.Breathing(it)) }
                }
                if (timelineFilter == TimelineFilter.ALL || timelineFilter == TimelineFilter.SYMPTOMS) {
                    symptoms.forEach { add(TimelineEntry.Symptom(it)) }
                }
                if (timelineFilter == TimelineFilter.ALL || timelineFilter == TimelineFilter.VISITS) {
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
    private val clinicRepository: ClinicRepository
) : ViewModel() {

    private val mode = MutableStateFlow(MedcardMode.GRAPHS)
    private val metric = MutableStateFlow(VitalsMetric.WEIGHT)
    private val period = MutableStateFlow(ChartPeriod.MONTH_30)
    private val timelineFilter = MutableStateFlow(TimelineFilter.ALL)

    private data class ControlState(
        val mode: MedcardMode,
        val metric: VitalsMetric,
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

    private val controlsFlow = combine(mode, metric, period, timelineFilter) { m, met, p, f ->
        ControlState(m, met, p, f)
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

    val uiState: StateFlow<MedcardUiState> = combine(
        petRepository.observeActivePets(),
        preferencesRepository.preferences,
        controlsFlow,
        vitalsFlow,
        clinicDataFlow
    ) { pets, prefs, controls, vitals, clinicData ->
        val activePet = prefs.lastSelectedPetUuid
            ?.let { id -> pets.firstOrNull { it.uuid == id } }
            ?: pets.firstOrNull()

        val petUuid = activePet?.uuid
        val petWeights = if (petUuid != null) vitals.weights.filter { it.petUuid == petUuid } else emptyList()
        val petTemps = if (petUuid != null) vitals.temperatures.filter { it.petUuid == petUuid } else emptyList()
        val petBreathings = if (petUuid != null) vitals.breathings.filter { it.petUuid == petUuid } else emptyList()
        val petSymptoms = if (petUuid != null) vitals.symptoms.filter { it.petUuid == petUuid } else emptyList()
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
            period = controls.period,
            timelineFilter = controls.filter,
            weights = petWeights,
            temperatures = petTemps,
            breathings = petBreathings,
            symptoms = petSymptoms,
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
        metric.value = newMetric
    }

    fun setPeriod(newPeriod: ChartPeriod) {
        period.value = newPeriod
    }

    fun setTimelineFilter(newFilter: TimelineFilter) {
        timelineFilter.value = newFilter
    }

    fun softDeleteEntry(entry: TimelineEntry, onDeleted: () -> Unit) {
        viewModelScope.launch {
            when (entry) {
                is TimelineEntry.Weight -> vitalsRepository.softDeleteWeight(entry.uuid)
                is TimelineEntry.Temperature -> vitalsRepository.softDeleteTemperature(entry.uuid)
                is TimelineEntry.Breathing -> vitalsRepository.softDeleteBreathing(entry.uuid)
                is TimelineEntry.Symptom -> vitalsRepository.softDeleteSymptom(entry.uuid)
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
                is TimelineEntry.Visit -> clinicRepository.restoreVisit(entry.uuid)
            }
        }
    }
}
