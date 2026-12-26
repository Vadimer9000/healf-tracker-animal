package com.petpulse.tracker.core.database

import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.CustomMetricRecord
import com.petpulse.tracker.core.model.SyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface CustomMetricRepository {
    fun observeAllMetrics(): Flow<List<CustomMetricDefinition>>
    fun observeMetricsForPet(petUuid: String): Flow<List<CustomMetricDefinition>>
    fun observeAllRecords(): Flow<List<CustomMetricRecord>>
    fun observeRecordsForPet(petUuid: String): Flow<List<CustomMetricRecord>>

    suspend fun saveMetric(metric: CustomMetricDefinition): CustomMetricDefinition
    suspend fun setMetricEnabled(uuid: String, isEnabled: Boolean)
    suspend fun softDeleteMetric(uuid: String)

    suspend fun saveRecord(record: CustomMetricRecord): CustomMetricRecord
    suspend fun softDeleteRecord(uuid: String)
    suspend fun restoreRecord(uuid: String)
}

@Singleton
class CustomMetricRepositoryImpl @Inject constructor(
    private val dao: CustomMetricDao
) : CustomMetricRepository {

    override fun observeAllMetrics(): Flow<List<CustomMetricDefinition>> =
        dao.observeAllMetrics().map { list -> list.map(CustomMetricEntity::toDomain) }

    override fun observeMetricsForPet(petUuid: String): Flow<List<CustomMetricDefinition>> =
        dao.observeMetricsForPet(petUuid).map { list -> list.map(CustomMetricEntity::toDomain) }

    override fun observeAllRecords(): Flow<List<CustomMetricRecord>> =
        dao.observeAllRecords().map { list -> list.map(CustomMetricRecordEntity::toDomain) }

    override fun observeRecordsForPet(petUuid: String): Flow<List<CustomMetricRecord>> =
        dao.observeRecordsForPet(petUuid).map { list -> list.map(CustomMetricRecordEntity::toDomain) }

    override suspend fun saveMetric(metric: CustomMetricDefinition): CustomMetricDefinition {
        val now = System.currentTimeMillis()
        val resolvedUuid = metric.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = dao.getMetricById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (metric.createdAt > 0L) metric.createdAt else now
        val entity = metric.copy(
            uuid = resolvedUuid,
            name = metric.name.trim(),
            unit = metric.unit.trim(),
            decimals = metric.decimals.coerceIn(0, 2),
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        dao.upsertMetric(entity)
        return entity.toDomain()
    }

    override suspend fun setMetricEnabled(uuid: String, isEnabled: Boolean) {
        dao.setMetricEnabled(
            uuid = uuid,
            isEnabled = isEnabled,
            updatedAt = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }

    override suspend fun softDeleteMetric(uuid: String) {
        val now = System.currentTimeMillis()
        dao.softDeleteMetric(
            uuid = uuid,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        dao.softDeleteRecordsForMetric(
            metricUuid = uuid,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }

    override suspend fun saveRecord(record: CustomMetricRecord): CustomMetricRecord {
        val now = System.currentTimeMillis()
        val resolvedUuid = record.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = dao.getRecordById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (record.createdAt > 0L) record.createdAt else now
        val entity = record.copy(
            uuid = resolvedUuid,
            note = record.note?.trim()?.takeIf { it.isNotEmpty() },
            recordedAt = if (record.recordedAt > 0L) record.recordedAt else now,
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        dao.upsertRecord(entity)
        return entity.toDomain()
    }

    override suspend fun softDeleteRecord(uuid: String) {
        dao.setRecordDeleted(
            uuid = uuid,
            isDeleted = true,
            updatedAt = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }

    override suspend fun restoreRecord(uuid: String) {
        dao.setRecordDeleted(
            uuid = uuid,
            isDeleted = false,
            updatedAt = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }
}
