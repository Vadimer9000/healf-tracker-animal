package com.petpulse.tracker.feature.main

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.petpulse.tracker.core.database.PetPhotoStorage
import com.petpulse.tracker.core.database.PetRepository
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PetSex
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightUnit
import com.petpulse.tracker.core.preferences.HandednessMode
import com.petpulse.tracker.core.preferences.ThemeMode
import com.petpulse.tracker.core.preferences.UserPreferences
import com.petpulse.tracker.core.preferences.UserPreferencesRepository
import com.petpulse.tracker.core.ui.components.DockTab
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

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
    val enabledModules: Set<PetModule>,
    val removeExistingPhoto: Boolean = false
)

@Immutable
data class MainAppUiState(
    val isLoaded: Boolean = false,
    val pets: List<Pet> = emptyList(),
    val userPreferences: UserPreferences = UserPreferences(),
    val selectedTab: DockTab = DockTab.TODAY,
    val selectedPetUuid: String? = null,
    val todayFilterPetUuid: String? = null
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
    private val petRepository: PetRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val photoStorage: PetPhotoStorage
) : ViewModel() {

    private val selectedTab = MutableStateFlow(DockTab.TODAY)
    private val todayFilterPetUuid = MutableStateFlow<String?>(null)

    val uiState: StateFlow<MainAppUiState> = combine(
        petRepository.observeActivePets(),
        preferencesRepository.preferences,
        selectedTab,
        todayFilterPetUuid
    ) { pets, prefs, tab, filterUuid ->
        val resolvedSelectedUuid = prefs.lastSelectedPetUuid
            ?.takeIf { id -> pets.any { it.uuid == id } }
            ?: pets.firstOrNull()?.uuid
        val resolvedFilterUuid = filterUuid
            ?.takeIf { id -> pets.any { it.uuid == id } }

        MainAppUiState(
            isLoaded = true,
            pets = pets,
            userPreferences = prefs,
            selectedTab = tab,
            selectedPetUuid = resolvedSelectedUuid,
            todayFilterPetUuid = resolvedFilterUuid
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
        onSaved: (pet: Pet, isNew: Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val isNew = draft.existingPet == null
            val uuid = draft.existingPet?.uuid ?: UUID.randomUUID().toString()
            val existingPhotoPath = draft.existingPet?.photoPath

            val resolvedPhotoPath = when {
                newPhotoUri != null -> photoStorage.savePetPhoto(newPhotoUri, uuid) ?: existingPhotoPath
                draft.removeExistingPhoto -> {
                    photoStorage.deletePetPhoto(existingPhotoPath)
                    null
                }
                else -> existingPhotoPath
            }

            val latestWeightGrams = draft.startWeightInUnit
                ?.takeIf { it > 0f }
                ?.let { WeightFormatter.toGrams(it, draft.weightUnit) }
                ?: draft.existingPet?.latestWeightGrams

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
                customTempMin = draft.customTempMin,
                customTempMax = draft.customTempMax,
                customWeightDropPercent = draft.customWeightDropPercent,
                enabledModules = draft.enabledModules,
                latestWeightGrams = latestWeightGrams,
                latestTempCelsius = draft.existingPet?.latestTempCelsius,
                isArchived = false,
                sortOrder = draft.existingPet?.sortOrder ?: uiState.value.pets.size
            )

            val saved = petRepository.savePet(petToSave)
            preferencesRepository.setLastSelectedPetUuid(saved.uuid)
            onSaved(saved, isNew)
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

    fun setHandednessMode(mode: HandednessMode) {
        viewModelScope.launch {
            preferencesRepository.setHandednessMode(mode)
        }
    }

    fun setSelectedCity(city: String) {
        viewModelScope.launch {
            preferencesRepository.setSelectedCity(city)
        }
    }
}
