package com.petpulse.tracker.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.petpulse.tracker.core.model.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface PetDao {
    @Query(
        "SELECT * FROM pets " +
            "WHERE isDeleted = 0 AND isArchived = 0 " +
            "ORDER BY sortOrder ASC, createdAt ASC"
    )
    fun observeActivePets(): Flow<List<PetEntity>>

    @Query(
        "SELECT * FROM pets " +
            "WHERE isDeleted = 0 AND isArchived = 1 " +
            "ORDER BY updatedAt DESC, createdAt DESC"
    )
    fun observeArchivedPets(): Flow<List<PetEntity>>

    @Query("SELECT * FROM pets WHERE uuid = :uuid AND isDeleted = 0 LIMIT 1")
    fun observePetById(uuid: String): Flow<PetEntity?>

    @Query("SELECT * FROM pets WHERE uuid = :uuid LIMIT 1")
    suspend fun getPetById(uuid: String): PetEntity?

    @Query("SELECT * FROM pets")
    suspend fun getAllPetsIncludingDeleted(): List<PetEntity>

    @Query("SELECT COUNT(*) FROM pets WHERE isDeleted = 0")
    suspend fun countTotalNonDeletedPets(): Int

    @Upsert
    suspend fun upsertPet(entity: PetEntity)

    @Upsert
    suspend fun upsertPets(entities: List<PetEntity>)

    @Query("DELETE FROM pets")
    suspend fun deleteAllPets()

    @Query(
        "UPDATE pets SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun softDeletePet(
        uuid: String,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query(
        "UPDATE pets SET isArchived = :isArchived, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun setArchived(
        uuid: String,
        isArchived: Boolean,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query(
        "UPDATE pets SET sortOrder = :sortOrder, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun updateOrder(
        uuid: String,
        sortOrder: Int,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query(
        "UPDATE pets SET latestWeightGrams = :weightGrams, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :petUuid"
    )
    suspend fun updateLatestWeight(
        petUuid: String,
        weightGrams: Float?,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query(
        "UPDATE pets SET latestTempCelsius = :tempCelsius, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :petUuid"
    )
    suspend fun updateLatestTemp(
        petUuid: String,
        tempCelsius: Float?,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query("SELECT * FROM pets WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingPets(): List<PetEntity>

    @Query("UPDATE pets SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markPetsSynced(uuids: List<String>)

    @Query("UPDATE pets SET latestWeightGrams = :weightGrams, latestTempCelsius = :tempCelsius WHERE uuid = :petUuid")
    suspend fun updateLatestVitalsLocalOnly(
        petUuid: String,
        weightGrams: Float?,
        tempCelsius: Float?
    )
}
