package com.petpulse.tracker.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.petpulse.tracker.core.model.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface VitalsDao {
    // --- Weight ---
    @Query(
        "SELECT * FROM weight_records " +
            "WHERE petUuid = :petUuid AND isDeleted = 0 " +
            "ORDER BY recordedAt DESC, createdAt DESC"
    )
    fun observeWeightsForPet(petUuid: String): Flow<List<WeightRecordEntity>>

    @Query(
        "SELECT * FROM weight_records " +
            "WHERE isDeleted = 0 " +
            "ORDER BY recordedAt DESC, createdAt DESC"
    )
    fun observeAllWeights(): Flow<List<WeightRecordEntity>>

    @Query(
        "SELECT * FROM weight_records " +
            "WHERE petUuid = :petUuid AND isDeleted = 0 " +
            "ORDER BY recordedAt DESC, createdAt DESC LIMIT 1"
    )
    suspend fun getLatestWeightForPet(petUuid: String): WeightRecordEntity?

    @Query("SELECT * FROM weight_records WHERE uuid = :uuid LIMIT 1")
    suspend fun getWeightById(uuid: String): WeightRecordEntity?

    @Query("SELECT * FROM weight_records")
    suspend fun getAllWeightsIncludingDeleted(): List<WeightRecordEntity>

    @Upsert
    suspend fun upsertWeight(entity: WeightRecordEntity)

    @Upsert
    suspend fun upsertWeights(entities: List<WeightRecordEntity>)

    @Query("DELETE FROM weight_records")
    suspend fun deleteAllWeights()

    @Query(
        "UPDATE weight_records SET isDeleted = :isDeleted, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun setWeightDeleted(
        uuid: String,
        isDeleted: Boolean,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    // --- Temperature ---
    @Query(
        "SELECT * FROM temperature_records " +
            "WHERE petUuid = :petUuid AND isDeleted = 0 " +
            "ORDER BY recordedAt DESC, createdAt DESC"
    )
    fun observeTemperaturesForPet(petUuid: String): Flow<List<TemperatureRecordEntity>>

    @Query(
        "SELECT * FROM temperature_records " +
            "WHERE isDeleted = 0 " +
            "ORDER BY recordedAt DESC, createdAt DESC"
    )
    fun observeAllTemperatures(): Flow<List<TemperatureRecordEntity>>

    @Query(
        "SELECT * FROM temperature_records " +
            "WHERE petUuid = :petUuid AND isDeleted = 0 " +
            "ORDER BY recordedAt DESC, createdAt DESC LIMIT 1"
    )
    suspend fun getLatestTemperatureForPet(petUuid: String): TemperatureRecordEntity?

    @Query("SELECT * FROM temperature_records WHERE uuid = :uuid LIMIT 1")
    suspend fun getTemperatureById(uuid: String): TemperatureRecordEntity?

    @Query("SELECT * FROM temperature_records")
    suspend fun getAllTemperaturesIncludingDeleted(): List<TemperatureRecordEntity>

    @Upsert
    suspend fun upsertTemperature(entity: TemperatureRecordEntity)

    @Upsert
    suspend fun upsertTemperatures(entities: List<TemperatureRecordEntity>)

    @Query("DELETE FROM temperature_records")
    suspend fun deleteAllTemperatures()

    @Query(
        "UPDATE temperature_records SET isDeleted = :isDeleted, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun setTemperatureDeleted(
        uuid: String,
        isDeleted: Boolean,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    // --- Breathing ---
    @Query(
        "SELECT * FROM breathing_records " +
            "WHERE petUuid = :petUuid AND isDeleted = 0 " +
            "ORDER BY recordedAt DESC, createdAt DESC"
    )
    fun observeBreathingsForPet(petUuid: String): Flow<List<BreathingRecordEntity>>

    @Query(
        "SELECT * FROM breathing_records " +
            "WHERE isDeleted = 0 " +
            "ORDER BY recordedAt DESC, createdAt DESC"
    )
    fun observeAllBreathings(): Flow<List<BreathingRecordEntity>>

    @Query("SELECT * FROM breathing_records WHERE uuid = :uuid LIMIT 1")
    suspend fun getBreathingById(uuid: String): BreathingRecordEntity?

    @Query("SELECT * FROM breathing_records")
    suspend fun getAllBreathingsIncludingDeleted(): List<BreathingRecordEntity>

    @Upsert
    suspend fun upsertBreathing(entity: BreathingRecordEntity)

    @Upsert
    suspend fun upsertBreathings(entities: List<BreathingRecordEntity>)

    @Query("DELETE FROM breathing_records")
    suspend fun deleteAllBreathings()

    @Query(
        "UPDATE breathing_records SET isDeleted = :isDeleted, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun setBreathingDeleted(
        uuid: String,
        isDeleted: Boolean,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    // --- Symptoms ---
    @Query(
        "SELECT * FROM symptom_logs " +
            "WHERE petUuid = :petUuid AND isDeleted = 0 " +
            "ORDER BY recordedAt DESC, createdAt DESC"
    )
    fun observeSymptomsForPet(petUuid: String): Flow<List<SymptomLogEntity>>

    @Query(
        "SELECT * FROM symptom_logs " +
            "WHERE isDeleted = 0 " +
            "ORDER BY recordedAt DESC, createdAt DESC"
    )
    fun observeAllSymptoms(): Flow<List<SymptomLogEntity>>

    @Query("SELECT * FROM symptom_logs WHERE uuid = :uuid LIMIT 1")
    suspend fun getSymptomById(uuid: String): SymptomLogEntity?

    @Query("SELECT * FROM symptom_logs")
    suspend fun getAllSymptomsIncludingDeleted(): List<SymptomLogEntity>

    @Upsert
    suspend fun upsertSymptom(entity: SymptomLogEntity)

    @Upsert
    suspend fun upsertSymptoms(entities: List<SymptomLogEntity>)

    @Query("DELETE FROM symptom_logs")
    suspend fun deleteAllSymptoms()

    @Query(
        "UPDATE symptom_logs SET isDeleted = :isDeleted, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun setSymptomDeleted(
        uuid: String,
        isDeleted: Boolean,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    // --- Sync helpers ---
    @Query("SELECT * FROM weight_records WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingWeights(): List<WeightRecordEntity>

    @Query("UPDATE weight_records SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markWeightsSynced(uuids: List<String>)

    @Query("SELECT * FROM temperature_records WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingTemperatures(): List<TemperatureRecordEntity>

    @Query("UPDATE temperature_records SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markTemperaturesSynced(uuids: List<String>)

    @Query("SELECT * FROM breathing_records WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingBreathings(): List<BreathingRecordEntity>

    @Query("UPDATE breathing_records SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markBreathingsSynced(uuids: List<String>)

    @Query("SELECT * FROM symptom_logs WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingSymptoms(): List<SymptomLogEntity>

    @Query("UPDATE symptom_logs SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markSymptomsSynced(uuids: List<String>)
}
