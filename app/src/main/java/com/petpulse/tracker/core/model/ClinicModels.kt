package com.petpulse.tracker.core.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class ClinicSpecialization(val labelRu: String) {
    EMERGENCY_24_7("24/7"),
    INPATIENT_HOSPITAL("Стационар"),
    RATOLOGIST("Ратолог"),
    ORNITHOLOGIST("Орнитолог"),
    EXOTICS("Экзоты"),
    THERAPY("Терапия"),
    SURGERY("Хирургия"),
    DERMATOLOGY("Дерматология"),
    CARDIOLOGY("Кардиология"),
    DIAGNOSTICS_UZI_XRAY("УЗИ / Рентген")
}

@Immutable
@Serializable
data class VetClinic(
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
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Immutable
@Serializable
data class VetDoctor(
    val uuid: String,
    val clinicUuid: String? = null,
    val fullName: String,
    val specialization: String,
    val phone: String? = null,
    val note: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Immutable
@Serializable
data class VetVisit(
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
    val createdAt: Long = visitedAt,
    val updatedAt: Long = visitedAt,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Immutable
@Serializable
data class CachedCityClinic(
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
