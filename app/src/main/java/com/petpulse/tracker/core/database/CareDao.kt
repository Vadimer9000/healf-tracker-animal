package com.petpulse.tracker.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.petpulse.tracker.core.model.EpisodeStatus
import com.petpulse.tracker.core.model.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface CareDao {
    // --- Treatment Episodes ---
    @Query(
        "SELECT * FROM treatment_episodes " +
            "WHERE isDeleted = 0 " +
            "ORDER BY status ASC, startedAt DESC"
    )
    fun observeAllEpisodes(): Flow<List<TreatmentEpisodeEntity>>

    @Query(
        "SELECT * FROM treatment_episodes " +
            "WHERE petUuid = :petUuid AND isDeleted = 0 " +
            "ORDER BY status ASC, startedAt DESC"
    )
    fun observeEpisodesForPet(petUuid: String): Flow<List<TreatmentEpisodeEntity>>

    @Query("SELECT * FROM treatment_episodes WHERE uuid = :uuid LIMIT 1")
    suspend fun getEpisodeById(uuid: String): TreatmentEpisodeEntity?

    @Query("SELECT * FROM treatment_episodes")
    suspend fun getAllEpisodesIncludingDeleted(): List<TreatmentEpisodeEntity>

    @Upsert
    suspend fun upsertEpisode(entity: TreatmentEpisodeEntity)

    @Upsert
    suspend fun upsertEpisodes(entities: List<TreatmentEpisodeEntity>)

    @Query("DELETE FROM treatment_episodes")
    suspend fun deleteAllEpisodes()

    @Query(
        "UPDATE treatment_episodes SET status = :status, endedAt = :endedAt, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun updateEpisodeStatus(
        uuid: String,
        status: EpisodeStatus,
        endedAt: Long?,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query(
        "UPDATE treatment_episodes SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun softDeleteEpisode(
        uuid: String,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    // --- Medication Schedules ---
    @Query(
        "SELECT * FROM medication_schedules " +
            "WHERE isDeleted = 0 " +
            "ORDER BY isActive DESC, startDateEpochDay DESC, createdAt DESC"
    )
    fun observeAllMedicationSchedules(): Flow<List<MedicationScheduleEntity>>

    @Query(
        "SELECT * FROM medication_schedules " +
            "WHERE petUuid = :petUuid AND isDeleted = 0 " +
            "ORDER BY isActive DESC, startDateEpochDay DESC, createdAt DESC"
    )
    fun observeMedicationSchedulesForPet(petUuid: String): Flow<List<MedicationScheduleEntity>>

    @Query("SELECT * FROM medication_schedules WHERE isDeleted = 0 AND isActive = 1")
    suspend fun getActiveMedicationSchedules(): List<MedicationScheduleEntity>

    @Query("SELECT * FROM medication_schedules WHERE uuid = :uuid LIMIT 1")
    suspend fun getMedicationScheduleById(uuid: String): MedicationScheduleEntity?

    @Query("SELECT * FROM medication_schedules")
    suspend fun getAllMedicationSchedulesIncludingDeleted(): List<MedicationScheduleEntity>

    @Upsert
    suspend fun upsertMedicationSchedule(entity: MedicationScheduleEntity)

    @Upsert
    suspend fun upsertMedicationSchedules(entities: List<MedicationScheduleEntity>)

    @Query("DELETE FROM medication_schedules")
    suspend fun deleteAllMedicationSchedules()

    @Query(
        "UPDATE medication_schedules SET isActive = :isActive, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE episodeUuid = :episodeUuid AND isDeleted = 0"
    )
    suspend fun setSchedulesActiveForEpisode(
        episodeUuid: String,
        isActive: Boolean,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query(
        "UPDATE medication_schedules SET isActive = :isActive, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun setScheduleActive(
        uuid: String,
        isActive: Boolean,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query(
        "UPDATE medication_schedules SET isDeleted = 1, isActive = 0, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun softDeleteMedicationSchedule(
        uuid: String,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    // --- Preventative Records ---
    @Query(
        "SELECT * FROM preventative_records " +
            "WHERE isDeleted = 0 " +
            "ORDER BY administeredAt DESC, createdAt DESC"
    )
    fun observeAllPreventatives(): Flow<List<PreventativeRecordEntity>>

    @Query(
        "SELECT * FROM preventative_records " +
            "WHERE petUuid = :petUuid AND isDeleted = 0 " +
            "ORDER BY administeredAt DESC, createdAt DESC"
    )
    fun observePreventativesForPet(petUuid: String): Flow<List<PreventativeRecordEntity>>

    @Query("SELECT * FROM preventative_records WHERE isDeleted = 0")
    suspend fun getAllPreventatives(): List<PreventativeRecordEntity>

    @Query("SELECT * FROM preventative_records WHERE uuid = :uuid LIMIT 1")
    suspend fun getPreventativeById(uuid: String): PreventativeRecordEntity?

    @Query("SELECT * FROM preventative_records")
    suspend fun getAllPreventativesIncludingDeleted(): List<PreventativeRecordEntity>

    @Upsert
    suspend fun upsertPreventative(entity: PreventativeRecordEntity)

    @Upsert
    suspend fun upsertPreventatives(entities: List<PreventativeRecordEntity>)

    @Query("DELETE FROM preventative_records")
    suspend fun deleteAllPreventatives()

    @Query(
        "UPDATE preventative_records SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun softDeletePreventative(
        uuid: String,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    // --- Food Profiles ---
    @Query(
        "SELECT * FROM food_profiles " +
            "WHERE isDeleted = 0 " +
            "ORDER BY isCurrent DESC, updatedAt DESC"
    )
    fun observeAllFoodProfiles(): Flow<List<FoodProfileEntity>>

    @Query(
        "SELECT * FROM food_profiles " +
            "WHERE petUuid = :petUuid AND isDeleted = 0 " +
            "ORDER BY isCurrent DESC, updatedAt DESC"
    )
    fun observeFoodProfilesForPet(petUuid: String): Flow<List<FoodProfileEntity>>

    @Query("SELECT * FROM food_profiles WHERE isDeleted = 0 AND isCurrent = 1")
    suspend fun getCurrentFoodProfiles(): List<FoodProfileEntity>

    @Query("SELECT * FROM food_profiles WHERE uuid = :uuid LIMIT 1")
    suspend fun getFoodProfileById(uuid: String): FoodProfileEntity?

    @Query("SELECT * FROM food_profiles")
    suspend fun getAllFoodProfilesIncludingDeleted(): List<FoodProfileEntity>

    @Upsert
    suspend fun upsertFoodProfile(entity: FoodProfileEntity)

    @Upsert
    suspend fun upsertFoodProfiles(entities: List<FoodProfileEntity>)

    @Query("DELETE FROM food_profiles")
    suspend fun deleteAllFoodProfiles()

    @Query(
        "UPDATE food_profiles SET isCurrent = 0, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE petUuid = :petUuid AND uuid != :excludeUuid AND isTemporary = :isTemporary AND isCurrent = 1 AND isDeleted = 0"
    )
    suspend fun clearOtherCurrentFoodProfilesOfType(
        petUuid: String,
        excludeUuid: String,
        isTemporary: Boolean,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query(
        "UPDATE food_profiles SET isCurrent = 0, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE petUuid = :petUuid AND uuid != :excludeUuid AND isCurrent = 1 AND isDeleted = 0"
    )
    suspend fun clearOtherCurrentFoodProfiles(
        petUuid: String,
        excludeUuid: String,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query(
        "UPDATE food_profiles SET remainingGrams = :remainingGrams, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun updateFoodRemainingGrams(
        uuid: String,
        remainingGrams: Float,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query(
        "UPDATE food_profiles SET isDeleted = 1, isCurrent = 0, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun softDeleteFoodProfile(
        uuid: String,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    // --- Food Transitions ---
    @Query(
        "SELECT * FROM food_transitions " +
            "WHERE isDeleted = 0 " +
            "ORDER BY isActive DESC, startDateEpochDay DESC"
    )
    fun observeAllFoodTransitions(): Flow<List<FoodTransitionEntity>>

    @Query(
        "SELECT * FROM food_transitions " +
            "WHERE petUuid = :petUuid AND isDeleted = 0 " +
            "ORDER BY isActive DESC, startDateEpochDay DESC"
    )
    fun observeFoodTransitionsForPet(petUuid: String): Flow<List<FoodTransitionEntity>>

    @Query("SELECT * FROM food_transitions WHERE isDeleted = 0 AND isActive = 1")
    suspend fun getActiveFoodTransitions(): List<FoodTransitionEntity>

    @Query("SELECT * FROM food_transitions WHERE uuid = :uuid LIMIT 1")
    suspend fun getFoodTransitionById(uuid: String): FoodTransitionEntity?

    @Query("SELECT * FROM food_transitions")
    suspend fun getAllFoodTransitionsIncludingDeleted(): List<FoodTransitionEntity>

    @Upsert
    suspend fun upsertFoodTransition(entity: FoodTransitionEntity)

    @Upsert
    suspend fun upsertFoodTransitions(entities: List<FoodTransitionEntity>)

    @Query("DELETE FROM food_transitions")
    suspend fun deleteAllFoodTransitions()

    @Query(
        "UPDATE food_transitions SET isActive = 0, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE petUuid = :petUuid AND uuid != :excludeUuid AND isActive = 1 AND isDeleted = 0"
    )
    suspend fun deactivateOtherFoodTransitions(
        petUuid: String,
        excludeUuid: String,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query(
        "UPDATE food_transitions SET isActive = 0, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun finishFoodTransition(
        uuid: String,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query(
        "UPDATE food_transitions SET isDeleted = 1, isActive = 0, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun softDeleteFoodTransition(
        uuid: String,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    // --- Task Action Logs ---
    @Query(
        "SELECT * FROM task_action_logs " +
            "WHERE isDeleted = 0 " +
            "ORDER BY actedAt DESC"
    )
    fun observeAllTaskActionLogs(): Flow<List<TaskActionLogEntity>>

    @Query(
        "SELECT * FROM task_action_logs " +
            "WHERE isDeleted = 0 AND scheduledAt >= :sinceMillis"
    )
    suspend fun getTaskActionLogsSince(sinceMillis: Long): List<TaskActionLogEntity>

    @Query(
        "SELECT * FROM task_action_logs " +
            "WHERE occurrenceKey = :occurrenceKey AND isDeleted = 0 " +
            "ORDER BY actedAt DESC LIMIT 1"
    )
    suspend fun getLatestTaskActionByKey(occurrenceKey: String): TaskActionLogEntity?

    @Query("SELECT * FROM task_action_logs")
    suspend fun getAllTaskActionLogsIncludingDeleted(): List<TaskActionLogEntity>

    @Upsert
    suspend fun upsertTaskActionLog(entity: TaskActionLogEntity)

    @Upsert
    suspend fun upsertTaskActionLogs(entities: List<TaskActionLogEntity>)

    @Query("DELETE FROM task_action_logs")
    suspend fun deleteAllTaskActionLogs()

    @Query(
        "UPDATE task_action_logs SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE occurrenceKey = :occurrenceKey AND isDeleted = 0"
    )
    suspend fun softDeleteTaskActionsByKey(
        occurrenceKey: String,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    // --- Sync helpers ---
    @Query("SELECT * FROM treatment_episodes WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingEpisodes(): List<TreatmentEpisodeEntity>

    @Query("UPDATE treatment_episodes SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markEpisodesSynced(uuids: List<String>)

    @Query("SELECT * FROM medication_schedules WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingMedicationSchedules(): List<MedicationScheduleEntity>

    @Query("UPDATE medication_schedules SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markMedicationSchedulesSynced(uuids: List<String>)

    @Query("SELECT * FROM preventative_records WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingPreventatives(): List<PreventativeRecordEntity>

    @Query("UPDATE preventative_records SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markPreventativesSynced(uuids: List<String>)

    @Query("SELECT * FROM food_profiles WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingFoodProfiles(): List<FoodProfileEntity>

    @Query("UPDATE food_profiles SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markFoodProfilesSynced(uuids: List<String>)

    @Query("SELECT * FROM food_transitions WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingFoodTransitions(): List<FoodTransitionEntity>

    @Query("UPDATE food_transitions SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markFoodTransitionsSynced(uuids: List<String>)

    @Query("SELECT * FROM task_action_logs WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingTaskActionLogs(): List<TaskActionLogEntity>

    @Query("UPDATE task_action_logs SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markTaskActionLogsSynced(uuids: List<String>)

    @Query("SELECT * FROM task_action_logs WHERE uuid = :uuid LIMIT 1")
    suspend fun getTaskActionLogById(uuid: String): TaskActionLogEntity?
}
