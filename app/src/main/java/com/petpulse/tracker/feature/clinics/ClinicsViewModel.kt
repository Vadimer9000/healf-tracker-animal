package com.petpulse.tracker.feature.clinics

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.database.CareRepository
import com.petpulse.tracker.core.database.ClinicRepository
import com.petpulse.tracker.core.database.CustomMetricRepository
import com.petpulse.tracker.core.database.PetPhotoStorage
import com.petpulse.tracker.core.database.PetRepository
import com.petpulse.tracker.core.database.ReminderRescheduler
import com.petpulse.tracker.core.database.VitalsRepository
import com.petpulse.tracker.core.export.pdf.PdfReportPeriod
import com.petpulse.tracker.core.export.pdf.VetReportInput
import com.petpulse.tracker.core.export.pdf.VetReportPdfGenerator
import com.petpulse.tracker.core.model.CachedCityClinic
import com.petpulse.tracker.core.model.EpisodeStatus
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.network.osm.OsmSearchResult
import com.petpulse.tracker.core.network.osm.OsmVetClinicService
import com.petpulse.tracker.core.notifications.WeightAlertNotifier
import com.petpulse.tracker.core.preferences.PremiumPolicy
import com.petpulse.tracker.core.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@Immutable
data class OsmDirectoryState(
    val isLoading: Boolean = false,
    val clinics: List<CachedCityClinic> = emptyList(),
    val fromCache: Boolean = false,
    val offlineFallback: Boolean = false,
    val fetchedAt: Long? = null,
    val errorMessage: String? = null,
    val loadedCity: String = ""
)

@Immutable
data class ClinicsUiState(
    val clinics: List<VetClinic> = emptyList(),
    val doctors: List<VetDoctor> = emptyList(),
    val visits: List<VetVisit> = emptyList(),
    val selectedCity: String = "",
    val osmState: OsmDirectoryState = OsmDirectoryState(),
    val isGeneratingPdf: Boolean = false
) {
    val clinicsById: Map<String, VetClinic>
        get() = clinics.associateBy { it.uuid }

    val doctorsById: Map<String, VetDoctor>
        get() = doctors.associateBy { it.uuid }

    val savedOsmIds: Set<String>
        get() = clinics.mapNotNull { it.osmId }.toSet()

    fun doctorsForClinic(clinicUuid: String): List<VetDoctor> =
        doctors.filter { it.clinicUuid == clinicUuid }

    val unassignedDoctors: List<VetDoctor>
        get() = doctors.filter { doc ->
            doc.clinicUuid == null || clinics.none { it.uuid == doc.clinicUuid }
        }
}

data class VisitSaveRequest(
    val existingVisit: VetVisit? = null,
    val petUuid: String,
    val episodeUuid: String?,
    val clinicUuid: String?,
    val doctorUuid: String?,
    val clinicName: String? = null,
    val doctorName: String? = null,
    val doctorSchedule: String? = null,
    val doctorPhone: String? = null,
    val visitedAt: Long,
    val reason: String,
    val diagnosis: String?,
    val prescriptionSummary: String?,
    val weightGramsAtVisit: Float?,
    val tempCelsiusAtVisit: Float?,
    val costAmount: Float?,
    val keptAttachmentPaths: List<String>,
    val newPhotoUris: List<Uri>,
    val newPdfUris: List<Uri>,
    val reminderLeadDaysCsv: String? = null,
    val syncVitalsToMedcard: Boolean = false,
    val note: String?
)

@HiltViewModel
class ClinicsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clinicRepository: ClinicRepository,
    private val petRepository: PetRepository,
    private val vitalsRepository: VitalsRepository,
    private val careRepository: CareRepository,
    private val customMetricRepository: CustomMetricRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val osmService: OsmVetClinicService,
    private val photoStorage: PetPhotoStorage,
    private val rescheduler: ReminderRescheduler,
    private val sessionStore: AccountSessionStore
) : ViewModel() {

    private val osmStateFlow = MutableStateFlow(OsmDirectoryState())
    private val generatingPdfFlow = MutableStateFlow(false)
    private var osmLoadJob: Job? = null
    private var isSavingVisit = false

    val uiState: StateFlow<ClinicsUiState> = combine(
        clinicRepository.observeClinics(),
        clinicRepository.observeDoctors(),
        clinicRepository.observeAllVisits(),
        preferencesRepository.preferences,
        osmStateFlow,
        generatingPdfFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val clinics = values[0] as List<VetClinic>
        @Suppress("UNCHECKED_CAST")
        val doctors = values[1] as List<VetDoctor>
        @Suppress("UNCHECKED_CAST")
        val visits = values[2] as List<VetVisit>
        val prefs = values[3] as com.petpulse.tracker.core.preferences.UserPreferences
        val osmState = values[4] as OsmDirectoryState
        val generatingPdf = values[5] as Boolean

        ClinicsUiState(
            clinics = clinics,
            doctors = doctors,
            visits = visits,
            selectedCity = prefs.selectedCity,
            osmState = osmState,
            isGeneratingPdf = generatingPdf
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ClinicsUiState()
    )

    fun setCity(city: String) {
        osmLoadJob?.cancel()
        viewModelScope.launch {
            preferencesRepository.setSelectedCity(city)
            val cached = clinicRepository.getCachedClinics(city)
            if (cached.isNotEmpty()) {
                osmStateFlow.value = OsmDirectoryState(
                    isLoading = false,
                    clinics = cached,
                    fromCache = true,
                    offlineFallback = false,
                    fetchedAt = cached.maxOf { it.fetchedAt },
                    errorMessage = null,
                    loadedCity = city.trim()
                )
            } else {
                osmStateFlow.value = OsmDirectoryState(loadedCity = city.trim())
            }
        }
    }

    fun loadOsmClinics(city: String = uiState.value.selectedCity, forceRefresh: Boolean = false) {
        val targetCity = city.trim()
        if (targetCity.isEmpty()) {
            osmStateFlow.value = OsmDirectoryState(errorMessage = "Сначала выберите город")
            return
        }
        osmLoadJob?.cancel()
        osmLoadJob = viewModelScope.launch {
            osmStateFlow.value = osmStateFlow.value.copy(
                isLoading = true,
                errorMessage = null,
                loadedCity = targetCity
            )
            when (val result = osmService.searchByCity(targetCity, forceRefresh = forceRefresh)) {
                is OsmSearchResult.Success -> {
                    osmStateFlow.value = OsmDirectoryState(
                        isLoading = false,
                        clinics = result.clinics,
                        fromCache = result.fromCache,
                        offlineFallback = result.offlineFallback,
                        fetchedAt = result.fetchedAt,
                        errorMessage = null,
                        loadedCity = targetCity
                    )
                }

                is OsmSearchResult.Error -> {
                    osmStateFlow.value = OsmDirectoryState(
                        isLoading = false,
                        clinics = emptyList(),
                        errorMessage = result.message,
                        loadedCity = targetCity
                    )
                }
            }
        }
    }

    fun preloadCachedCityIfNeeded(city: String) {
        val trimmed = city.trim()
        if (trimmed.isEmpty()) return
        val current = osmStateFlow.value
        if (current.loadedCity.equals(trimmed, ignoreCase = true) && (current.clinics.isNotEmpty() || current.isLoading)) {
            return
        }
        viewModelScope.launch {
            val cached = clinicRepository.getCachedClinics(trimmed)
            osmStateFlow.value = OsmDirectoryState(
                isLoading = false,
                clinics = cached,
                fromCache = cached.isNotEmpty(),
                offlineFallback = false,
                fetchedAt = cached.maxOfOrNull { it.fetchedAt },
                errorMessage = null,
                loadedCity = trimmed
            )
        }
    }

    fun saveCachedClinicToMine(cached: CachedCityClinic, cityDisplay: String, onSaved: (VetClinic) -> Unit) {
        viewModelScope.launch {
            val saved = clinicRepository.saveCachedClinicToMyClinics(cached, cityDisplay)
            onSaved(saved)
        }
    }

    fun saveClinic(clinic: VetClinic, onSaved: (VetClinic) -> Unit) {
        viewModelScope.launch {
            val saved = clinicRepository.saveClinic(clinic)
            onSaved(saved)
        }
    }

    fun toggleClinicFavorite(clinic: VetClinic) {
        viewModelScope.launch {
            clinicRepository.setClinicFavorite(clinic.uuid, !clinic.isFavorite)
        }
    }

    fun deleteClinic(uuid: String, onDone: () -> Unit) {
        viewModelScope.launch {
            clinicRepository.softDeleteClinic(uuid)
            onDone()
        }
    }

    fun saveDoctor(doctor: VetDoctor, onSaved: (VetDoctor) -> Unit) {
        viewModelScope.launch {
            val saved = clinicRepository.saveDoctor(doctor)
            onSaved(saved)
        }
    }

    fun deleteDoctor(uuid: String, onDone: () -> Unit) {
        viewModelScope.launch {
            clinicRepository.softDeleteDoctor(uuid)
            onDone()
        }
    }

    fun saveVisit(
        request: VisitSaveRequest,
        onWarning: ((String) -> Unit)? = null,
        onSaved: (VetVisit) -> Unit
    ) {
        if (isSavingVisit) return
        isSavingVisit = true
        viewModelScope.launch {
            try {
                val uuid = request.existingVisit?.uuid ?: UUID.randomUUID().toString()
                var failedAttachments = 0
                val savedPhotos = request.newPhotoUris.mapIndexedNotNull { idx, uri ->
                    val savedPath = photoStorage.saveVisitPhoto(uri, uuid, idx)
                    if (savedPath == null) failedAttachments++
                    savedPath
                }
                val savedPdfs = request.newPdfUris.mapNotNull { uri ->
                    val savedPath = photoStorage.saveVisitPdf(uri)
                    if (savedPath == null) failedAttachments++
                    savedPath
                }
                val allAttachments = (request.keptAttachmentPaths + savedPhotos + savedPdfs).distinct()
                val removedAttachments = request.existingVisit?.attachmentPaths
                    ?.filter { it !in allAttachments }
                    .orEmpty()
                val saved = clinicRepository.saveVisit(
                    VetVisit(
                        uuid = uuid,
                        petUuid = request.petUuid,
                        episodeUuid = request.episodeUuid,
                        clinicUuid = request.clinicUuid,
                        doctorUuid = request.doctorUuid,
                        clinicName = request.clinicName,
                        doctorName = request.doctorName,
                        doctorSchedule = request.doctorSchedule,
                        doctorPhone = request.doctorPhone,
                        visitedAt = request.visitedAt,
                        reason = request.reason,
                        diagnosis = request.diagnosis,
                        prescriptionSummary = request.prescriptionSummary,
                        weightGramsAtVisit = request.weightGramsAtVisit,
                        tempCelsiusAtVisit = request.tempCelsiusAtVisit,
                        costAmount = request.costAmount,
                        attachmentPaths = allAttachments,
                        reminderLeadDaysCsv = request.reminderLeadDaysCsv,
                        note = request.note,
                        createdAt = request.existingVisit?.createdAt ?: 0L,
                        updatedAt = 0L
                    )
                )
                removedAttachments.forEach { photoStorage.deleteVisitAttachment(it) }
                if (request.syncVitalsToMedcard) {
                    val now = System.currentTimeMillis()
                    request.weightGramsAtVisit?.let { grams ->
                        vitalsRepository.saveWeight(
                            com.petpulse.tracker.core.model.WeightRecord(
                                uuid = UUID.randomUUID().toString(),
                                petUuid = request.petUuid,
                                weightGrams = grams,
                                recordedAt = request.visitedAt,
                                note = "Из визита: ${request.reason}",
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                        val isPremium = runCatching { sessionStore.current().isPremium }.getOrDefault(false)
                        if (PremiumPolicy.isWeightAlertNotifyAllowed(isPremium)) {
                            petRepository.getPetById(request.petUuid)?.let { pet ->
                                val allWeights = vitalsRepository.observeWeightsForPet(request.petUuid).first()
                                WeightAlertNotifier.checkAndNotify(context, pet, allWeights)
                            }
                        }
                    }
                    request.tempCelsiusAtVisit?.let { temp ->
                        vitalsRepository.saveTemperature(
                            com.petpulse.tracker.core.model.TemperatureRecord(
                                uuid = UUID.randomUUID().toString(),
                                petUuid = request.petUuid,
                                tempCelsius = temp,
                                recordedAt = request.visitedAt,
                                note = "Из визита: ${request.reason}",
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                    }
                }
                rescheduler.rescheduleAll()
                if (failedAttachments > 0) {
                    onWarning?.invoke("Не удалось сохранить вложений: $failedAttachments")
                }
                onSaved(saved)
            } finally {
                isSavingVisit = false
            }
        }
    }

    fun deleteVisit(uuid: String, onDone: () -> Unit) {
        viewModelScope.launch {
            clinicRepository.softDeleteVisit(uuid)
            rescheduler.rescheduleAll()
            onDone()
        }
    }

    fun restoreVisit(uuid: String) {
        viewModelScope.launch {
            clinicRepository.restoreVisit(uuid)
            rescheduler.rescheduleAll()
        }
    }

    fun generateAndSharePdf(
        context: Context,
        pet: Pet,
        period: PdfReportPeriod,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (generatingPdfFlow.value) return
        viewModelScope.launch {
            generatingPdfFlow.value = true
            try {
                val weights = vitalsRepository.observeWeightsForPet(pet.uuid).first()
                val temps = vitalsRepository.observeTemperaturesForPet(pet.uuid).first()
                val breathings = vitalsRepository.observeBreathingsForPet(pet.uuid).first()
                val symptoms = vitalsRepository.observeSymptomsForPet(pet.uuid).first()
                val episodes = careRepository.observeEpisodesForPet(pet.uuid).first()
                    .filter { it.status == EpisodeStatus.ACTIVE }
                val schedules = careRepository.observeMedicationSchedulesForPet(pet.uuid).first()
                    .filter { it.isActive }
                val preventatives = careRepository.observePreventativesForPet(pet.uuid).first()
                val foodProfiles = careRepository.observeFoodProfilesForPet(pet.uuid).first()
                val customMetrics = customMetricRepository.observeMetricsForPet(pet.uuid).first()
                val customMetricRecords = customMetricRepository.observeRecordsForPet(pet.uuid).first()
                val visits = clinicRepository.observeVisitsForPet(pet.uuid).first()
                val clinicsById = uiState.value.clinicsById
                val doctorsById = uiState.value.doctorsById

                val input = VetReportInput(
                    pet = pet,
                    period = period,
                    weights = weights,
                    temperatures = temps,
                    symptoms = symptoms,
                    activeEpisodes = episodes,
                    activeSchedules = schedules,
                    preventatives = preventatives,
                    visits = visits,
                    clinicsById = clinicsById,
                    doctorsById = doctorsById,
                    breathings = breathings,
                    foodProfiles = foodProfiles,
                    customMetrics = customMetrics,
                    customMetricRecords = customMetricRecords
                )
                val result = VetReportPdfGenerator.generate(context, input)
                result.fold(
                    onSuccess = { file ->
                        val shared = VetReportPdfGenerator.sharePdf(context, file, pet.name)
                        if (shared) {
                            onSuccess()
                        } else {
                            onError("Не удалось открыть меню отправки PDF")
                        }
                    },
                    onFailure = { err ->
                        onError("Ошибка генерации PDF: ${err.localizedMessage ?: "неизвестно"}")
                    }
                )
            } finally {
                generatingPdfFlow.value = false
            }
        }
    }
}
