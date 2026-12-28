package com.petpulse.tracker.feature.main

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.imageLoader
import com.petpulse.tracker.core.database.CareRepository
import com.petpulse.tracker.core.database.CustomMetricRepository
import com.petpulse.tracker.core.database.PetPhotoStorage
import com.petpulse.tracker.core.database.PetPulseDatabase
import com.petpulse.tracker.core.database.PetRepository
import com.petpulse.tracker.core.database.VitalsRepository
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.notifications.AiChatPendingJobsStore
import com.petpulse.tracker.core.notifications.ReminderScheduler
import com.petpulse.tracker.core.notifications.WeightAlertNotifier
import com.petpulse.tracker.core.preferences.ColorPalette
import com.petpulse.tracker.core.sync.AutoSyncScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import com.petpulse.tracker.core.domain.vitals.WeightAlertAnalyzer
import com.petpulse.tracker.core.domain.vitals.WeightAnalysisResult
import com.petpulse.tracker.core.export.backup.BackupImportMode
import com.petpulse.tracker.core.export.backup.BackupSummary
import com.petpulse.tracker.core.export.backup.LocalBackupManager
import com.petpulse.tracker.core.export.backup.PetPulseBackupPayload
import com.petpulse.tracker.core.model.BreathingRecord
import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.CustomMetricRecord
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PetSex
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.SymptomLog
import com.petpulse.tracker.core.model.SymptomSeverity
import com.petpulse.tracker.core.model.SymptomTag
import com.petpulse.tracker.core.model.TempMeasurementSite
import com.petpulse.tracker.core.model.TemperatureRecord
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightRecord
import com.petpulse.tracker.core.model.WeightUnit
import com.petpulse.tracker.core.preferences.AppIconManager
import com.petpulse.tracker.core.preferences.AppIconOption
import com.petpulse.tracker.core.preferences.PremiumPolicy
import com.petpulse.tracker.core.preferences.ThemeMode
import com.petpulse.tracker.core.preferences.UserPreferences
import com.petpulse.tracker.core.preferences.UserPreferencesRepository
import com.petpulse.tracker.core.ui.components.DockTab
import com.petpulse.tracker.core.ui.components.RulerPickerLogic
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

private const val MILLIS_PER_DAY = 86_400_000L

@Immutable
data class PetDraft(
    val existingPet: Pet? = null,
    val name: String,
    val species: PetSpecies,
    val customSpeciesName: String?,
    val breed: String?,
    val sex: PetSex,
    val isNeutered: Boolean,
    val birthDateEpochDay: Long?,
    val isBirthDateApproximate: Boolean,
    val accentColorIndex: Int,
    val microchipNumber: String?,
    val bloodType: String?,
    val allergies: String?,
    val chronicConditions: String?,
    val vetNotes: String?,
    val weightUnit: WeightUnit,
    val startWeightInUnit: Float?,
    val customTempMin: Float?,
    val customTempMax: Float?,
    val customWeightDropPercent: Float?,
    val targetWeightMinGrams: Float? = null,
    val targetWeightMaxGrams: Float? = null,
    val enabledModules: Set<PetModule>,
    val removeExistingPhoto: Boolean = false
)

@Immutable
data class MainAppUiState(
    val isLoaded: Boolean = false,
    val pets: List<Pet> = emptyList(),
    val archivedPets: List<Pet> = emptyList(),
    val userPreferences: UserPreferences = UserPreferences(),
    val selectedTab: DockTab = DockTab.TODAY,
    val selectedPetUuid: String? = null,
    val todayFilterPetUuid: String? = null,
    val weightsByPet: Map<String, List<WeightRecord>> = emptyMap(),
    val weightAnalysesByPet: Map<String, WeightAnalysisResult> = emptyMap(),
    val latestBreathingByPet: Map<String, BreathingRecord> = emptyMap(),
    val recentSymptomsByPet: Map<String, List<SymptomLog>> = emptyMap(),
    val activeSchedulesByPet: Map<String, List<MedicationSchedule>> = emptyMap(),
    val preventativesByPet: Map<String, List<PreventativeRecord>> = emptyMap(),
    val customMetricsByPet: Map<String, List<CustomMetricDefinition>> = emptyMap(),
    val latestCustomRecordsByMetric: Map<String, CustomMetricRecord> = emptyMap()
) {
    val activePet: Pet?
        get() = pets.firstOrNull { it.uuid == selectedPetUuid } ?: pets.firstOrNull()

    val todayFilteredPet: Pet?
        get() = todayFilterPetUuid?.let { id -> pets.firstOrNull { it.uuid == id } }

    val activeMeshAccentIndex: Int?
        get() = when (selectedTab) {
            DockTab.TODAY -> todayFilteredPet?.accentColorIndex
            DockTab.PET, DockTab.MEDCARD, DockTab.CARE -> activePet?.accentColorIndex
        }
}

@HiltViewModel
class MainAppViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val petRepository: PetRepository,
    private val vitalsRepository: VitalsRepository,
    private val careRepository: CareRepository,
    private val customMetricRepository: CustomMetricRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val photoStorage: PetPhotoStorage,
    private val backupManager: LocalBackupManager,
    private val database: PetPulseDatabase,
    private val sessionStore: AccountSessionStore,
    private val autoSyncScheduler: AutoSyncScheduler,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    private val selectedTab = MutableStateFlow(DockTab.TODAY)
    private val todayFilterPetUuid = MutableStateFlow<String?>(null)

    private data class VitalsSnapshot(
        val weights: List<WeightRecord>,
        val breathings: List<BreathingRecord>,
        val symptoms: List<SymptomLog>,
        val schedules: List<MedicationSchedule>,
        val preventatives: List<PreventativeRecord>,
        val customMetrics: List<CustomMetricDefinition>,
        val customRecords: List<CustomMetricRecord>
    )

    private val customMetricsPairFlow = combine(
        customMetricRepository.observeAllMetrics(),
        customMetricRepository.observeAllRecords()
    ) { defs, recs -> defs to recs }

    private val vitalsSnapshotFlow = combine(
        combine(
            vitalsRepository.observeAllWeights(),
            vitalsRepository.observeAllBreathings(),
            vitalsRepository.observeAllSymptoms()
        ) { w, b, s -> Triple(w, b, s) },
        careRepository.observeAllMedicationSchedules(),
        careRepository.observeAllPreventatives(),
        customMetricsPairFlow
    ) { (weights, breathings, symptoms), schedules, preventatives, (customMetrics, customRecords) ->
        VitalsSnapshot(
            weights = weights,
            breathings = breathings,
            symptoms = symptoms,
            schedules = schedules,
            preventatives = preventatives,
            customMetrics = customMetrics,
            customRecords = customRecords
        )
    }

    private val petsPairFlow = combine(
        petRepository.observeActivePets(),
        petRepository.observeArchivedPets()
    ) { active, archived -> active to archived }

    val uiState: StateFlow<MainAppUiState> = combine(
        petsPairFlow,
        preferencesRepository.preferences,
        selectedTab,
        todayFilterPetUuid,
        vitalsSnapshotFlow
    ) { (pets, archivedPets), prefs, tab, filterUuid, vitals ->
        val resolvedSelectedUuid = prefs.lastSelectedPetUuid
            ?.takeIf { id -> pets.any { it.uuid == id } }
            ?: pets.firstOrNull()?.uuid
        val resolvedFilterUuid = filterUuid
            ?.takeIf { id -> pets.any { it.uuid == id } }

        val weightsByPet = vitals.weights.groupBy { it.petUuid }
        val weightAnalysesByPet = pets.associate { pet ->
            val petWeights = weightsByPet[pet.uuid].orEmpty()
            pet.uuid to WeightAlertAnalyzer.analyze(
                records = petWeights,
                preset = SpeciesPresets.forSpecies(pet.species),
                customWeightDropPercent = pet.customWeightDropPercent,
                targetMinGrams = pet.targetWeightMinGrams,
                targetMaxGrams = pet.targetWeightMaxGrams
            )
        }
        val latestBreathingByPet = vitals.breathings
            .groupBy { it.petUuid }
            .mapValues { (_, list) ->
                list.maxWith(compareBy<BreathingRecord> { it.recordedAt }.thenBy { it.createdAt })
            }
        val sevenDaysAgo = System.currentTimeMillis() - 7L * MILLIS_PER_DAY
        val recentSymptomsByPet = vitals.symptoms
            .filter { it.recordedAt >= sevenDaysAgo }
            .groupBy { it.petUuid }
            .mapValues { (_, list) -> list.sortedByDescending { it.recordedAt } }
        val activeSchedulesByPet = vitals.schedules
            .filter { it.isActive && !it.isDeleted }
            .groupBy { it.petUuid }
        val preventativesByPet = vitals.preventatives
            .filter { !it.isDeleted }
            .groupBy { it.petUuid }
        val customMetricsByPet = vitals.customMetrics
            .filter { !it.isDeleted }
            .groupBy { it.petUuid }
        val latestCustomRecordsByMetric = vitals.customRecords
            .filter { !it.isDeleted }
            .groupBy { it.metricUuid }
            .mapValues { (_, list) ->
                list.maxWith(compareBy<CustomMetricRecord> { it.recordedAt }.thenBy { it.createdAt })
            }

        MainAppUiState(
            isLoaded = true,
            pets = pets,
            archivedPets = archivedPets,
            userPreferences = prefs,
            selectedTab = tab,
            selectedPetUuid = resolvedSelectedUuid,
            todayFilterPetUuid = resolvedFilterUuid,
            weightsByPet = weightsByPet,
            weightAnalysesByPet = weightAnalysesByPet,
            latestBreathingByPet = latestBreathingByPet,
            recentSymptomsByPet = recentSymptomsByPet,
            activeSchedulesByPet = activeSchedulesByPet,
            preventativesByPet = preventativesByPet,
            customMetricsByPet = customMetricsByPet,
            latestCustomRecordsByMetric = latestCustomRecordsByMetric
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainAppUiState()
    )

    fun selectTab(tab: DockTab) {
        selectedTab.value = tab
    }

    fun selectPet(uuid: String) {
        viewModelScope.launch {
            preferencesRepository.setLastSelectedPetUuid(uuid)
        }
    }

    fun setTodayFilter(uuid: String?) {
        todayFilterPetUuid.value = uuid
    }

    fun savePet(
        draft: PetDraft,
        newPhotoUri: Uri?,
        onLimitReached: (String) -> Unit = {},
        onSaved: (pet: Pet, isNew: Boolean, photoError: String?) -> Unit
    ) {
        viewModelScope.launch {
            val isNew = draft.existingPet == null
            val session = sessionStore.current()
            val isPremium = session.isPremium
            if (isNew) {
                val totalPets = petRepository.countTotalNonDeletedPets()
                if (!PremiumPolicy.canCreatePet(isPremium, totalPets)) {
                    onLimitReached(PremiumPolicy.MSG_PET_LIMIT)
                    return@launch
                }
            }
            val uuid = draft.existingPet?.uuid ?: UUID.randomUUID().toString()
            val existingPhotoPath = draft.existingPet?.photoPath
            var photoError: String? = null
            var oldPhotoToDelete: String? = null

            val resolvedPhotoPath = when {
                newPhotoUri != null -> {
                    val result = photoStorage.savePetPhotoResult(newPhotoUri, uuid)
                    result.fold(
                        onSuccess = { newPath ->
                            if (!existingPhotoPath.isNullOrBlank() && existingPhotoPath != newPath) {
                                oldPhotoToDelete = existingPhotoPath
                            }
                            newPath
                        },
                        onFailure = { err ->
                            photoError = err.message ?: "Не удалось сохранить фотографию"
                            existingPhotoPath
                        }
                    )
                }
                draft.removeExistingPhoto -> {
                    oldPhotoToDelete = existingPhotoPath
                    null
                }
                else -> existingPhotoPath
            }

            val initialWeightGrams = if (isNew) {
                draft.startWeightInUnit
                    ?.takeIf { it > 0f }
                    ?.let { WeightFormatter.toGrams(it, draft.weightUnit) }
            } else {
                null
            }

            val petToSave = Pet(
                uuid = uuid,
                createdAt = draft.existingPet?.createdAt ?: 0L,
                updatedAt = 0L,
                name = draft.name.trim(),
                species = draft.species,
                customSpeciesName = draft.customSpeciesName?.trim()?.takeIf {
                    draft.species == PetSpecies.CUSTOM && it.isNotEmpty()
                },
                breed = draft.breed?.trim()?.takeIf { it.isNotEmpty() },
                sex = draft.sex,
                isNeutered = draft.isNeutered,
                birthDateEpochDay = draft.birthDateEpochDay,
                isBirthDateApproximate = draft.birthDateEpochDay != null && draft.isBirthDateApproximate,
                photoPath = resolvedPhotoPath,
                accentColorIndex = draft.accentColorIndex,
                microchipNumber = draft.microchipNumber?.trim()?.takeIf { it.isNotEmpty() },
                bloodType = draft.bloodType?.trim()?.takeIf { it.isNotEmpty() },
                allergies = draft.allergies?.trim()?.takeIf { it.isNotEmpty() },
                chronicConditions = draft.chronicConditions?.trim()?.takeIf { it.isNotEmpty() },
                vetNotes = draft.vetNotes?.trim()?.takeIf { it.isNotEmpty() },
                weightUnit = draft.weightUnit,
                customTempMin = if (isPremium) draft.customTempMin else draft.existingPet?.customTempMin,
                customTempMax = if (isPremium) draft.customTempMax else draft.existingPet?.customTempMax,
                customWeightDropPercent = if (isPremium) draft.customWeightDropPercent else draft.existingPet?.customWeightDropPercent,
                targetWeightMinGrams = if (isPremium) draft.targetWeightMinGrams else draft.existingPet?.targetWeightMinGrams,
                targetWeightMaxGrams = if (isPremium) draft.targetWeightMaxGrams else draft.existingPet?.targetWeightMaxGrams,
                enabledModules = if (isPremium) {
                    draft.enabledModules
                } else {
                    val existingHasBreathing = draft.existingPet?.enabledModules?.contains(PetModule.BREATHING_RR) == true
                    if (existingHasBreathing) draft.enabledModules + PetModule.BREATHING_RR
                    else draft.enabledModules - PetModule.BREATHING_RR
                },
                latestWeightGrams = if (isNew) initialWeightGrams else draft.existingPet?.latestWeightGrams,
                latestTempCelsius = draft.existingPet?.latestTempCelsius,
                isArchived = false,
                sortOrder = draft.existingPet?.sortOrder ?: uiState.value.pets.size,
                ownerUserId = draft.existingPet?.ownerUserId ?: session.userId.takeIf { it.isNotBlank() }
            )

            val saved = petRepository.savePet(petToSave)
            oldPhotoToDelete?.let { photoStorage.deletePetPhoto(it) }
            if (isNew && initialWeightGrams != null) {
                vitalsRepository.saveWeight(
                    WeightRecord(
                        uuid = UUID.randomUUID().toString(),
                        petUuid = saved.uuid,
                        weightGrams = RulerPickerLogic.roundToDecimals(initialWeightGrams, 1),
                        recordedAt = System.currentTimeMillis(),
                        note = "Стартовый вес"
                    )
                )
            }
            preferencesRepository.setLastSelectedPetUuid(saved.uuid)
            onSaved(saved, isNew, photoError)
        }
    }

    fun saveWeight(
        petUuid: String,
        weightGrams: Float,
        recordedAt: Long,
        note: String?,
        existingUuid: String? = null,
        onSaved: (alertMessage: String?) -> Unit
    ) {
        viewModelScope.launch {
            vitalsRepository.saveWeight(
                WeightRecord(
                    uuid = existingUuid ?: UUID.randomUUID().toString(),
                    petUuid = petUuid,
                    weightGrams = RulerPickerLogic.roundToDecimals(weightGrams, 1),
                    recordedAt = recordedAt,
                    note = note
                )
            )
            val pet = petRepository.getPetById(petUuid)
            val isPremium = sessionStore.current().isPremium
            val alertMessage = if (pet != null && PremiumPolicy.isWeightAlertNotifyAllowed(isPremium)) {
                val allWeights = vitalsRepository.observeWeightsForPet(petUuid).first()
                WeightAlertNotifier.checkAndNotify(
                    context = context,
                    pet = pet,
                    allPetWeights = allWeights,
                    editedRecordedAtMillis = recordedAt
                )
            } else {
                null
            }
            onSaved(alertMessage)
        }
    }

    fun saveTemperature(
        petUuid: String,
        tempCelsius: Float,
        site: TempMeasurementSite,
        recordedAt: Long,
        note: String?,
        existingUuid: String? = null,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            vitalsRepository.saveTemperature(
                TemperatureRecord(
                    uuid = existingUuid ?: UUID.randomUUID().toString(),
                    petUuid = petUuid,
                    tempCelsius = RulerPickerLogic.roundToDecimals(tempCelsius, 1),
                    measurementSite = site,
                    recordedAt = recordedAt,
                    note = note
                )
            )
            onSaved()
        }
    }

    fun saveBreathing(
        petUuid: String,
        breathsPerMinute: Int,
        durationSeconds: Int,
        tapCount: Int,
        isSleeping: Boolean,
        recordedAt: Long,
        note: String?,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            if (!PremiumPolicy.isBreathingAllowed(sessionStore.current().isPremium)) {
                return@launch
            }
            vitalsRepository.saveBreathing(
                BreathingRecord(
                    uuid = UUID.randomUUID().toString(),
                    petUuid = petUuid,
                    breathsPerMinute = breathsPerMinute,
                    durationSeconds = durationSeconds,
                    tapCount = tapCount,
                    isSleeping = isSleeping,
                    recordedAt = recordedAt,
                    note = note
                )
            )
            onSaved()
        }
    }

    fun saveSymptom(
        petUuid: String,
        tags: Set<SymptomTag>,
        severity: SymptomSeverity,
        description: String?,
        photoUris: List<Uri>,
        recordedAt: Long,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            val logUuid = UUID.randomUUID().toString()
            val savedPaths = photoUris.take(3).mapIndexedNotNull { idx, uri ->
                photoStorage.saveSymptomPhoto(uri, logUuid, idx)
            }
            vitalsRepository.saveSymptom(
                SymptomLog(
                    uuid = logUuid,
                    petUuid = petUuid,
                    tags = tags,
                    severity = severity,
                    description = description,
                    photoPaths = savedPaths,
                    recordedAt = recordedAt
                )
            )
            onSaved()
        }
    }

    fun archivePet(pet: Pet, onDone: () -> Unit) {
        viewModelScope.launch {
            petRepository.archivePet(pet.uuid, archived = true)
            if (todayFilterPetUuid.value == pet.uuid) {
                todayFilterPetUuid.value = null
            }
            onDone()
        }
    }

    fun restorePet(pet: Pet, onDone: () -> Unit) {
        viewModelScope.launch {
            petRepository.archivePet(pet.uuid, archived = false)
            onDone()
        }
    }

    fun deletePet(pet: Pet, onDone: () -> Unit) {
        viewModelScope.launch {
            petRepository.softDeletePet(pet.uuid)
            if (todayFilterPetUuid.value == pet.uuid) {
                todayFilterPetUuid.value = null
            }
            onDone()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setColorPalette(palette: ColorPalette) {
        viewModelScope.launch {
            preferencesRepository.setColorPalette(palette)
        }
    }

    fun setAppIcon(option: AppIconOption, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val allowed = !option.isPremium || sessionStore.current().isPremium
            if (!allowed) {
                onResult(false)
                return@launch
            }
            AppIconManager.applyLauncherIcon(context, option)
            preferencesRepository.setAppIcon(option)
            onResult(true)
        }
    }

    fun setSeasonalThemesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setSeasonalThemesEnabled(enabled)
        }
    }

    fun setBirthdayThemeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBirthdayThemeEnabled(enabled)
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setHapticsEnabled(enabled)
        }
    }

    fun setAutoSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoSyncEnabled(enabled)
            autoSyncScheduler.applyPreferencesChange()
        }
    }

    fun setAutoSyncWifiOnly(wifiOnly: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoSyncWifiOnly(wifiOnly)
            autoSyncScheduler.applyPreferencesChange()
        }
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setQuietHoursEnabled(enabled)
        }
    }

    fun setQuietHoursStartMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setQuietHoursStartMinutes(minutes)
        }
    }

    fun setQuietHoursEndMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setQuietHoursEndMinutes(minutes)
        }
    }

    fun setSnoozeMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setSnoozeMinutes(minutes)
        }
    }

    suspend fun getCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        fun dirSize(file: File?): Long {
            if (file == null || !file.exists()) return 0L
            if (file.isFile) return file.length()
            return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
        }
        dirSize(context.cacheDir)
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun clearCache(onDone: (Long) -> Unit) {
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) {
                val before = getCacheSizeBytes()
                runCatching { context.imageLoader.memoryCache?.clear() }
                runCatching { context.imageLoader.diskCache?.clear() }
                context.cacheDir?.listFiles()?.forEach { child ->
                    runCatching { child.deleteRecursively() }
                }
                val after = getCacheSizeBytes()
                (before - after).coerceAtLeast(0L)
            }
            onDone(freed)
        }
    }

    @OptIn(coil.annotation.ExperimentalCoilApi::class)
    fun resetAllLocalData(onDone: () -> Unit) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                AiChatPendingJobsStore.clearAll(context)
                context.getSharedPreferences("petpulse_alarm_prefs", Context.MODE_PRIVATE).edit().clear().apply()
                database.clearAllTables()
                photoStorage.clearAllMedia()
                runCatching { context.imageLoader.memoryCache?.clear() }
                runCatching { context.imageLoader.diskCache?.clear() }
                sessionStore.resetSyncCursor()
                preferencesRepository.setLastSelectedPetUuid(null)
            }
            todayFilterPetUuid.value = null
            reminderScheduler.rescheduleAll()
            onDone()
        }
    }

    fun setSelectedCity(city: String) {
        viewModelScope.launch {
            preferencesRepository.setSelectedCity(city)
        }
    }

    fun dismissPromoBanner(cooldownMs: Long) {
        viewModelScope.launch {
            preferencesRepository.setPromoBannerDismissedUntilMs(System.currentTimeMillis() + cooldownMs)
        }
    }

    fun rescheduleReminders() {
        reminderScheduler.rescheduleAll()
    }

    fun exportBackup(
        uri: Uri,
        appVersion: String,
        onResult: (Result<BackupSummary>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(backupManager.exportToUri(uri, appVersion))
        }
    }

    fun parseBackup(
        uri: Uri,
        onResult: (Result<PetPulseBackupPayload>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(backupManager.parseFromUri(uri))
        }
    }

    fun importBackup(
        payload: PetPulseBackupPayload,
        mode: BackupImportMode,
        appVersion: String,
        onResult: (Result<BackupSummary>) -> Unit
    ) {
        viewModelScope.launch {
            onResult(backupManager.importPayload(payload, mode, appVersion))
        }
    }
}
