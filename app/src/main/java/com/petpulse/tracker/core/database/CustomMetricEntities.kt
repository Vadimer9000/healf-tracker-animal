package com.petpulse.tracker.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.CustomMetricRecord
import com.petpulse.tracker.core.model.SyncStatus

@Entity(
    tableName = "custom_metrics",
    indices = [
        Index(value = ["petUuid"])
    ]
)
data class CustomMetricEntity(
    @PrimaryKey
    val uuid: String,
    val petUuid: String,
    val name: String,
    val unit: String = "",
    val normalMin: Float? = null,
    val normalMax: Float? = null,
    val decimals: Int = 1,
    val isEnabled: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "custom_metric_records",
    indices = [
        Index(value = ["petUuid"]),
        Index(value = ["metricUuid"]),
        Index(value = ["recordedAt"])
    ]
)
data class CustomMetricRecordEntity(
    @PrimaryKey
    val uuid: String,
    val petUuid: String,
    val metricUuid: String,
    val value: Float,
    val recordedAt: Long,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

fun CustomMetricEntity.toDomain(): CustomMetricDefinition = CustomMetricDefinition(
    uuid = uuid,
    petUuid = petUuid,
    name = name,
    unit = unit,
    normalMin = normalMin,
    normalMax = normalMax,
    decimals = decimals,
    isEnabled = isEnabled,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun CustomMetricDefinition.toEntity(): CustomMetricEntity = CustomMetricEntity(
    uuid = uuid,
    petUuid = petUuid,
    name = name,
    unit = unit,
    normalMin = normalMin,
    normalMax = normalMax,
    decimals = decimals,
    isEnabled = isEnabled,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun CustomMetricRecordEntity.toDomain(): CustomMetricRecord = CustomMetricRecord(
    uuid = uuid,
    petUuid = petUuid,
    metricUuid = metricUuid,
    value = value,
    recordedAt = recordedAt,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun CustomMetricRecord.toEntity(): CustomMetricRecordEntity = CustomMetricRecordEntity(
    uuid = uuid,
    petUuid = petUuid,
    metricUuid = metricUuid,
    value = value,
    recordedAt = recordedAt,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)
