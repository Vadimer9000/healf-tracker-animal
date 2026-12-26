package com.petpulse.tracker.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.petpulse.tracker.core.model.CachedCityClinic
import com.petpulse.tracker.core.model.ClinicSpecialization
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit

@Entity(
    tableName = "vet_clinics",
    indices = [
        Index(value = ["city"])
    ]
)
data class VetClinicEntity(
    @PrimaryKey
    val uuid: String,
    val name: String,
    val city: String,
    val address: String? = null,
    val phone: String? = null,
    val workingHours: String? = null,
    val is24Hours: Boolean = false,
    val specializations: Set<ClinicSpecialization> = emptySet(),
    val osmId: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isFavorite: Boolean = false,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "vet_doctors",
    indices = [
        Index(value = ["clinicUuid"])
    ]
)
data class VetDoctorEntity(
    @PrimaryKey
    val uuid: String,
    val clinicUuid: String? = null,
    val fullName: String,
    val specialization: String,
    val phone: String? = null,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "vet_visits",
    indices = [
        Index(value = ["petUuid"]),
        Index(value = ["visitedAt"])
    ]
)
data class VetVisitEntity(
    @PrimaryKey
    val uuid: String,
    val petUuid: String,
    val episodeUuid: String? = null,
    val clinicUuid: String? = null,
    val doctorUuid: String? = null,
    val clinicName: String? = null,
    val doctorName: String? = null,
    val doctorSchedule: String? = null,
    val doctorPhone: String? = null,
    val visitedAt: Long,
    val reason: String,
    val diagnosis: String? = null,
    val prescriptionSummary: String? = null,
    val weightGramsAtVisit: Float? = null,
    val tempCelsiusAtVisit: Float? = null,
    val costAmount: Float? = null,
    val attachmentPaths: List<String> = emptyList(),
    val reminderLeadDaysCsv: String? = null,
    val reminderTimeMinutes: Int? = null,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "city_clinic_cache",
    indices = [
        Index(value = ["cityKey"])
    ]
)
data class CityClinicCacheEntity(
    @PrimaryKey
    val osmId: String,
    val cityKey: String,
    val name: String,
    val address: String? = null,
    val phone: String? = null,
    val workingHours: String? = null,
    val is24Hours: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val fetchedAt: Long
)

fun VetClinicEntity.toDomain(): VetClinic = VetClinic(
    uuid = uuid,
    name = name,
    city = city,
    address = address,
    phone = phone,
    workingHours = workingHours,
    is24Hours = is24Hours,
    specializations = specializations,
    osmId = osmId,
    latitude = latitude,
    longitude = longitude,
    isFavorite = isFavorite,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun VetClinic.toEntity(): VetClinicEntity = VetClinicEntity(
    uuid = uuid,
    name = name,
    city = city,
    address = address,
    phone = phone,
    workingHours = workingHours,
    is24Hours = is24Hours,
    specializations = specializations,
    osmId = osmId,
    latitude = latitude,
    longitude = longitude,
    isFavorite = isFavorite,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun VetDoctorEntity.toDomain(): VetDoctor = VetDoctor(
    uuid = uuid,
    clinicUuid = clinicUuid,
    fullName = fullName,
    specialization = specialization,
    phone = phone,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun VetDoctor.toEntity(): VetDoctorEntity = VetDoctorEntity(
    uuid = uuid,
    clinicUuid = clinicUuid,
    fullName = fullName,
    specialization = specialization,
    phone = phone,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun VetVisitEntity.toDomain(): VetVisit = VetVisit(
    uuid = uuid,
    petUuid = petUuid,
    episodeUuid = episodeUuid,
    clinicUuid = clinicUuid,
    doctorUuid = doctorUuid,
    clinicName = clinicName,
    doctorName = doctorName,
    doctorSchedule = doctorSchedule,
    doctorPhone = doctorPhone,
    visitedAt = visitedAt,
    reason = reason,
    diagnosis = diagnosis,
    prescriptionSummary = prescriptionSummary,
    weightGramsAtVisit = weightGramsAtVisit,
    tempCelsiusAtVisit = tempCelsiusAtVisit,
    costAmount = costAmount,
    attachmentPaths = attachmentPaths,
    reminderLeadDaysCsv = reminderLeadDaysCsv,
    reminderTimeMinutes = reminderTimeMinutes,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun VetVisit.toEntity(): VetVisitEntity = VetVisitEntity(
    uuid = uuid,
    petUuid = petUuid,
    episodeUuid = episodeUuid,
    clinicUuid = clinicUuid,
    doctorUuid = doctorUuid,
    clinicName = clinicName,
    doctorName = doctorName,
    doctorSchedule = doctorSchedule,
    doctorPhone = doctorPhone,
    visitedAt = visitedAt,
    reason = reason,
    diagnosis = diagnosis,
    prescriptionSummary = prescriptionSummary,
    weightGramsAtVisit = weightGramsAtVisit,
    tempCelsiusAtVisit = tempCelsiusAtVisit,
    costAmount = costAmount,
    attachmentPaths = attachmentPaths,
    reminderLeadDaysCsv = reminderLeadDaysCsv,
    reminderTimeMinutes = reminderTimeMinutes,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun CityClinicCacheEntity.toDomain(): CachedCityClinic = CachedCityClinic(
    osmId = osmId,
    cityKey = cityKey,
    name = name,
    address = address,
    phone = phone,
    workingHours = workingHours,
    is24Hours = is24Hours,
    latitude = latitude,
    longitude = longitude,
    fetchedAt = fetchedAt
)

fun CachedCityClinic.toEntity(): CityClinicCacheEntity = CityClinicCacheEntity(
    osmId = osmId,
    cityKey = cityKey,
    name = name,
    address = address,
    phone = phone,
    workingHours = workingHours,
    is24Hours = is24Hours,
    latitude = latitude,
    longitude = longitude,
    fetchedAt = fetchedAt
)
