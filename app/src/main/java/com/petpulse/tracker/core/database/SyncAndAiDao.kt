package com.petpulse.tracker.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SyncAndAiDao {
    // --- Synced File Mappings ---
    @Query("SELECT * FROM synced_file_mappings WHERE localPath = :localPath LIMIT 1")
    suspend fun getFileMappingByLocalPath(localPath: String): SyncedFileMappingEntity?

    @Query("SELECT * FROM synced_file_mappings WHERE remoteFileId = :remoteFileId LIMIT 1")
    suspend fun getFileMappingByRemoteId(remoteFileId: String): SyncedFileMappingEntity?

    @Upsert
    suspend fun upsertFileMapping(entity: SyncedFileMappingEntity)

    @Query("DELETE FROM synced_file_mappings")
    suspend fun clearFileMappings()

    // --- AI Analysis History ---
    @Query("SELECT * FROM ai_analysis_records ORDER BY createdAt DESC")
    fun observeAllAiRecords(): Flow<List<AiAnalysisRecordEntity>>

    @Query("SELECT * FROM ai_analysis_records WHERE petUuid = :petUuid ORDER BY createdAt DESC")
    fun observeAiRecordsForPet(petUuid: String): Flow<List<AiAnalysisRecordEntity>>

    @Query("SELECT * FROM ai_analysis_records WHERE uuid = :uuid LIMIT 1")
    suspend fun getAiRecordById(uuid: String): AiAnalysisRecordEntity?

    @Query("SELECT * FROM ai_analysis_records ORDER BY createdAt DESC")
    suspend fun getAllAiRecords(): List<AiAnalysisRecordEntity>

    @Upsert
    suspend fun upsertAiRecord(entity: AiAnalysisRecordEntity)

    @Upsert
    suspend fun upsertAiRecords(entities: List<AiAnalysisRecordEntity>)

    @Query("DELETE FROM ai_analysis_records WHERE uuid = :uuid")
    suspend fun deleteAiRecord(uuid: String)

    @Query("DELETE FROM ai_analysis_records")
    suspend fun deleteAllAiRecords()

    // --- Pending upload counter across all 19 synced tables ---
    @Query(
        "SELECT " +
            "(SELECT COUNT(*) FROM pets WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM weight_records WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM temperature_records WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM breathing_records WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM symptom_logs WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM treatment_episodes WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM medication_schedules WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM preventative_records WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM food_profiles WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM food_transitions WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM task_action_logs WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM vet_clinics WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM vet_doctors WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM vet_visits WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM ai_chat_threads WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM ai_chat_messages WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM ai_change_logs WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM custom_metrics WHERE syncStatus = 'PENDING_UPLOAD') + " +
            "(SELECT COUNT(*) FROM custom_metric_records WHERE syncStatus = 'PENDING_UPLOAD')"
    )
    fun observePendingUploadCount(): Flow<Int>
}
