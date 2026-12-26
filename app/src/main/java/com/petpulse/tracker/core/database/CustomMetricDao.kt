package com.petpulse.tracker.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.petpulse.tracker.core.model.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomMetricDao {
    // --- Definitions ---
    @Query("SELECT * FROM custom_metrics WHERE isDeleted = 0 ORDER BY createdAt ASC")
    fun observeAllMetrics(): Flow<List<CustomMetricEntity>>

    @Query("SELECT * FROM custom_metrics WHERE petUuid = :petUuid AND isDeleted = 0 ORDER BY createdAt ASC")
    fun observeMetricsForPet(petUuid: String): Flow<List<CustomMetricEntity>>

    @Query("SELECT * FROM custom_metrics WHERE uuid = :uuid LIMIT 1")
    suspend fun getMetricById(uuid: String): CustomMetricEntity?

    @Query("SELECT * FROM custom_metrics")
    suspend fun getAllMetricsIncludingDeleted(): List<CustomMetricEntity>

    @Upsert
    suspend fun upsertMetric(entity: CustomMetricEntity)

    @Upsert
    suspend fun upsertMetrics(entities: List<CustomMetricEntity>)

    @Query("UPDATE custom_metrics SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = :syncStatus WHERE uuid = :uuid")
    suspend fun softDeleteMetric(uuid: String, updatedAt: Long, syncStatus: SyncStatus)

    @Query("UPDATE custom_metric_records SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = :syncStatus WHERE metricUuid = :metricUuid AND isDeleted = 0")
    suspend fun softDeleteRecordsForMetric(metricUuid: String, updatedAt: Long, syncStatus: SyncStatus)

    @Query("UPDATE custom_metrics SET isEnabled = :isEnabled, updatedAt = :updatedAt, syncStatus = :syncStatus WHERE uuid = :uuid")
    suspend fun setMetricEnabled(uuid: String, isEnabled: Boolean, updatedAt: Long, syncStatus: SyncStatus)

    @Query("DELETE FROM custom_metrics")
    suspend fun deleteAllMetrics()

    @Query("SELECT * FROM custom_metrics WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingMetrics(): List<CustomMetricEntity>

    @Query("UPDATE custom_metrics SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markMetricsSynced(uuids: List<String>)

    // --- Records ---
    @Query("SELECT * FROM custom_metric_records WHERE isDeleted = 0 ORDER BY recordedAt DESC, createdAt DESC")
    fun observeAllRecords(): Flow<List<CustomMetricRecordEntity>>

    @Query("SELECT * FROM custom_metric_records WHERE petUuid = :petUuid AND isDeleted = 0 ORDER BY recordedAt DESC, createdAt DESC")
    fun observeRecordsForPet(petUuid: String): Flow<List<CustomMetricRecordEntity>>

    @Query("SELECT * FROM custom_metric_records WHERE uuid = :uuid LIMIT 1")
    suspend fun getRecordById(uuid: String): CustomMetricRecordEntity?

    @Query("SELECT * FROM custom_metric_records")
    suspend fun getAllRecordsIncludingDeleted(): List<CustomMetricRecordEntity>

    @Upsert
    suspend fun upsertRecord(entity: CustomMetricRecordEntity)

    @Upsert
    suspend fun upsertRecords(entities: List<CustomMetricRecordEntity>)

    @Query("UPDATE custom_metric_records SET isDeleted = :isDeleted, updatedAt = :updatedAt, syncStatus = :syncStatus WHERE uuid = :uuid")
    suspend fun setRecordDeleted(uuid: String, isDeleted: Boolean, updatedAt: Long, syncStatus: SyncStatus)

    @Query("DELETE FROM custom_metric_records")
    suspend fun deleteAllRecords()

    @Query("SELECT * FROM custom_metric_records WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingRecords(): List<CustomMetricRecordEntity>

    @Query("UPDATE custom_metric_records SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markRecordsSynced(uuids: List<String>)
}
