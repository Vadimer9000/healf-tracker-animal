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

    @Upsert
    suspend fun upsertWeight(entity: WeightRecordEntity)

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

    @Upsert
    suspend fun upsertTemperature(entity: TemperatureRecordEntity)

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

    @Upsert
    suspend fun upsertBreathing(entity: BreathingRecordEntity)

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

    @Upsert
    suspend fun upsertSymptom(entity: SymptomLogEntity)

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
}
