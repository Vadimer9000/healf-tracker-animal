package com.petpulse.tracker.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PetSex
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.WeightUnit

@Entity(tableName = "pets")
data class PetEntity(
    @PrimaryKey
    val uuid: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    val name: String,
    val species: PetSpecies,
    val customSpeciesName: String? = null,
    val breed: String? = null,
    val sex: PetSex = PetSex.UNKNOWN,
    val isNeutered: Boolean = false,
    val birthDateEpochDay: Long? = null,
    val isBirthDateApproximate: Boolean = false,
    val photoPath: String? = null,
    val accentColorIndex: Int = 0,
    val microchipNumber: String? = null,
    val bloodType: String? = null,
    val allergies: String? = null,
    val chronicConditions: String? = null,
    val vetNotes: String? = null,
    val weightUnit: WeightUnit,
    val customTempMin: Float? = null,
    val customTempMax: Float? = null,
    val customWeightDropPercent: Float? = null,
    val targetWeightMinGrams: Float? = null,
    val targetWeightMaxGrams: Float? = null,
    val enabledModules: Set<PetModule>,
    val latestWeightGrams: Float? = null,
    val latestTempCelsius: Float? = null,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val ownerUserId: String? = null
)

fun PetEntity.toDomain(): Pet = Pet(
    uuid = uuid,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus,
    name = name,
    species = species,
    customSpeciesName = customSpeciesName,
    breed = breed,
    sex = sex,
    isNeutered = isNeutered,
    birthDateEpochDay = birthDateEpochDay,
    isBirthDateApproximate = isBirthDateApproximate,
    photoPath = photoPath,
    accentColorIndex = accentColorIndex,
    microchipNumber = microchipNumber,
    bloodType = bloodType,
    allergies = allergies,
    chronicConditions = chronicConditions,
    vetNotes = vetNotes,
    weightUnit = weightUnit,
    customTempMin = customTempMin,
    customTempMax = customTempMax,
    customWeightDropPercent = customWeightDropPercent,
    targetWeightMinGrams = targetWeightMinGrams,
    targetWeightMaxGrams = targetWeightMaxGrams,
    enabledModules = enabledModules,
    latestWeightGrams = latestWeightGrams,
    latestTempCelsius = latestTempCelsius,
    isArchived = isArchived,
    sortOrder = sortOrder,
    ownerUserId = ownerUserId
)

fun Pet.toEntity(): PetEntity = PetEntity(
    uuid = uuid,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus,
    name = name,
    species = species,
    customSpeciesName = customSpeciesName,
    breed = breed,
    sex = sex,
    isNeutered = isNeutered,
    birthDateEpochDay = birthDateEpochDay,
    isBirthDateApproximate = isBirthDateApproximate,
    photoPath = photoPath,
    accentColorIndex = accentColorIndex,
    microchipNumber = microchipNumber,
    bloodType = bloodType,
    allergies = allergies,
    chronicConditions = chronicConditions,
    vetNotes = vetNotes,
    weightUnit = weightUnit,
    customTempMin = customTempMin,
    customTempMax = customTempMax,
    customWeightDropPercent = customWeightDropPercent,
    targetWeightMinGrams = targetWeightMinGrams,
    targetWeightMaxGrams = targetWeightMaxGrams,
    enabledModules = enabledModules,
    latestWeightGrams = latestWeightGrams,
    latestTempCelsius = latestTempCelsius,
    isArchived = isArchived,
    sortOrder = sortOrder,
    ownerUserId = ownerUserId
)
