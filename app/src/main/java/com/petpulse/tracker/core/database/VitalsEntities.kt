package com.petpulse.tracker.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.petpulse.tracker.core.model.BreathingRecord
import com.petpulse.tracker.core.model.SymptomLog
import com.petpulse.tracker.core.model.SymptomSeverity
import com.petpulse.tracker.core.model.SymptomTag
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.TempMeasurementSite
import com.petpulse.tracker.core.model.TemperatureRecord
import com.petpulse.tracker.core.model.WeightRecord

@Entity(
    tableName = "weight_records",
    indices = [
        Index(value = ["petUuid"]),
        Index(value = ["recordedAt"])
    ]
)
data class WeightRecordEntity(
    @PrimaryKey
    val uuid: String,
    val petUuid: String,
    val weightGrams: Float,
    val recordedAt: Long,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "temperature_records",
    indices = [
        Index(value = ["petUuid"]),
        Index(value = ["recordedAt"])
    ]
)
data class TemperatureRecordEntity(
    @PrimaryKey
    val uuid: String,
    val petUuid: String,
    val tempCelsius: Float,
    val measurementSite: TempMeasurementSite,
    val recordedAt: Long,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "breathing_records",
    indices = [
        Index(value = ["petUuid"]),
        Index(value = ["recordedAt"])
    ]
)
data class BreathingRecordEntity(
    @PrimaryKey
    val uuid: String,
    val petUuid: String,
    val breathsPerMinute: Int,
    val durationSeconds: Int,
    val tapCount: Int,
    val isSleeping: Boolean,
    val recordedAt: Long,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "symptom_logs",
    indices = [
        Index(value = ["petUuid"]),
        Index(value = ["recordedAt"])
    ]
)
data class SymptomLogEntity(
    @PrimaryKey
    val uuid: String,
    val petUuid: String,
    val tags: Set<SymptomTag>,
    val severity: SymptomSeverity,
    val description: String? = null,
    val photoPaths: List<String>,
    val recordedAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

fun WeightRecordEntity.toDomain(): WeightRecord = WeightRecord(
    uuid = uuid,
    petUuid = petUuid,
    weightGrams = weightGrams,
    recordedAt = recordedAt,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun WeightRecord.toEntity(): WeightRecordEntity = WeightRecordEntity(
    uuid = uuid,
    petUuid = petUuid,
    weightGrams = weightGrams,
    recordedAt = recordedAt,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun TemperatureRecordEntity.toDomain(): TemperatureRecord = TemperatureRecord(
    uuid = uuid,
    petUuid = petUuid,
    tempCelsius = tempCelsius,
    measurementSite = measurementSite,
    recordedAt = recordedAt,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun TemperatureRecord.toEntity(): TemperatureRecordEntity = TemperatureRecordEntity(
    uuid = uuid,
    petUuid = petUuid,
    tempCelsius = tempCelsius,
    measurementSite = measurementSite,
    recordedAt = recordedAt,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun BreathingRecordEntity.toDomain(): BreathingRecord = BreathingRecord(
    uuid = uuid,
    petUuid = petUuid,
    breathsPerMinute = breathsPerMinute,
    durationSeconds = durationSeconds,
    tapCount = tapCount,
    isSleeping = isSleeping,
    recordedAt = recordedAt,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun BreathingRecord.toEntity(): BreathingRecordEntity = BreathingRecordEntity(
    uuid = uuid,
    petUuid = petUuid,
    breathsPerMinute = breathsPerMinute,
    durationSeconds = durationSeconds,
    tapCount = tapCount,
    isSleeping = isSleeping,
    recordedAt = recordedAt,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun SymptomLogEntity.toDomain(): SymptomLog = SymptomLog(
    uuid = uuid,
    petUuid = petUuid,
    tags = tags,
    severity = severity,
    description = description,
    photoPaths = photoPaths,
    recordedAt = recordedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun SymptomLog.toEntity(): SymptomLogEntity = SymptomLogEntity(
    uuid = uuid,
    petUuid = petUuid,
    tags = tags,
    severity = severity,
    description = description,
    photoPaths = photoPaths,
    recordedAt = recordedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)
