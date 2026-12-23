package com.petpulse.tracker.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.petpulse.tracker.core.model.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface ClinicDao {
    // --- Vet Clinics ---
    @Query(
        "SELECT * FROM vet_clinics " +
            "WHERE isDeleted = 0 " +
            "ORDER BY isFavorite DESC, name ASC"
    )
    fun observeClinics(): Flow<List<VetClinicEntity>>

    @Query("SELECT * FROM vet_clinics")
    suspend fun getAllClinicsIncludingDeleted(): List<VetClinicEntity>

    @Query("SELECT * FROM vet_clinics WHERE uuid = :uuid LIMIT 1")
    suspend fun getClinicById(uuid: String): VetClinicEntity?

    @Query("SELECT * FROM vet_clinics WHERE osmId = :osmId LIMIT 1")
    suspend fun getClinicByOsmId(osmId: String): VetClinicEntity?

    @Upsert
    suspend fun upsertClinic(entity: VetClinicEntity)

    @Upsert
    suspend fun upsertClinics(entities: List<VetClinicEntity>)

    @Query(
        "UPDATE vet_clinics SET isFavorite = :isFavorite, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun setClinicFavorite(
        uuid: String,
        isFavorite: Boolean,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query(
        "UPDATE vet_clinics SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun softDeleteClinic(
        uuid: String,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query("DELETE FROM vet_clinics")
    suspend fun deleteAllClinics()

    // --- Vet Doctors ---
    @Query(
        "SELECT * FROM vet_doctors " +
            "WHERE isDeleted = 0 " +
            "ORDER BY fullName ASC"
    )
    fun observeDoctors(): Flow<List<VetDoctorEntity>>

    @Query("SELECT * FROM vet_doctors")
    suspend fun getAllDoctorsIncludingDeleted(): List<VetDoctorEntity>

    @Query("SELECT * FROM vet_doctors WHERE uuid = :uuid LIMIT 1")
    suspend fun getDoctorById(uuid: String): VetDoctorEntity?

    @Upsert
    suspend fun upsertDoctor(entity: VetDoctorEntity)

    @Upsert
    suspend fun upsertDoctors(entities: List<VetDoctorEntity>)

    @Query(
        "UPDATE vet_doctors SET isDeleted = 1, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun softDeleteDoctor(
        uuid: String,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query("DELETE FROM vet_doctors")
    suspend fun deleteAllDoctors()

    // --- Vet Visits ---
    @Query(
        "SELECT * FROM vet_visits " +
            "WHERE petUuid = :petUuid AND isDeleted = 0 " +
            "ORDER BY visitedAt DESC, createdAt DESC"
    )
    fun observeVisitsForPet(petUuid: String): Flow<List<VetVisitEntity>>

    @Query(
        "SELECT * FROM vet_visits " +
            "WHERE isDeleted = 0 " +
            "ORDER BY visitedAt DESC, createdAt DESC"
    )
    fun observeAllVisits(): Flow<List<VetVisitEntity>>

    @Query("SELECT * FROM vet_visits")
    suspend fun getAllVisitsIncludingDeleted(): List<VetVisitEntity>

    @Query("SELECT * FROM vet_visits WHERE uuid = :uuid LIMIT 1")
    suspend fun getVisitById(uuid: String): VetVisitEntity?

    @Upsert
    suspend fun upsertVisit(entity: VetVisitEntity)

    @Upsert
    suspend fun upsertVisits(entities: List<VetVisitEntity>)

    @Query(
        "UPDATE vet_visits SET isDeleted = :isDeleted, updatedAt = :updatedAt, syncStatus = :syncStatus " +
            "WHERE uuid = :uuid"
    )
    suspend fun setVisitDeleted(
        uuid: String,
        isDeleted: Boolean,
        updatedAt: Long,
        syncStatus: SyncStatus
    )

    @Query("DELETE FROM vet_visits")
    suspend fun deleteAllVisits()

    // --- City Clinic Cache (local OSM directory) ---
    @Query(
        "SELECT * FROM city_clinic_cache " +
            "WHERE cityKey = :cityKey " +
            "ORDER BY is24Hours DESC, name ASC"
    )
    fun observeCachedClinicsForCity(cityKey: String): Flow<List<CityClinicCacheEntity>>

    @Query(
        "SELECT * FROM city_clinic_cache " +
            "WHERE cityKey = :cityKey " +
            "ORDER BY is24Hours DESC, name ASC"
    )
    suspend fun getCachedClinicsForCity(cityKey: String): List<CityClinicCacheEntity>

    @Query("SELECT MAX(fetchedAt) FROM city_clinic_cache WHERE cityKey = :cityKey")
    suspend fun getLatestCacheTimestamp(cityKey: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCachedClinics(entities: List<CityClinicCacheEntity>)

    @Query("DELETE FROM city_clinic_cache WHERE cityKey = :cityKey")
    suspend fun deleteCachedClinicsForCity(cityKey: String)

    // --- Sync helpers ---
    @Query("SELECT * FROM vet_clinics WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingClinics(): List<VetClinicEntity>

    @Query("UPDATE vet_clinics SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markClinicsSynced(uuids: List<String>)

    @Query("SELECT * FROM vet_doctors WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingDoctors(): List<VetDoctorEntity>

    @Query("UPDATE vet_doctors SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markDoctorsSynced(uuids: List<String>)

    @Query("SELECT * FROM vet_visits WHERE syncStatus = 'PENDING_UPLOAD'")
    suspend fun getPendingVisits(): List<VetVisitEntity>

    @Query("UPDATE vet_visits SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markVisitsSynced(uuids: List<String>)
}
