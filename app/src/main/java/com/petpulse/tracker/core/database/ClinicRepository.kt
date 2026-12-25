package com.petpulse.tracker.core.database

import com.petpulse.tracker.core.model.CachedCityClinic
import com.petpulse.tracker.core.model.ClinicSpecialization
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

const val CITY_CLINIC_CACHE_TTL_MILLIS: Long = 7L * 24L * 60L * 60L * 1000L

interface ClinicRepository {
    fun observeClinics(): Flow<List<VetClinic>>
    fun observeDoctors(): Flow<List<VetDoctor>>
    fun observeVisitsForPet(petUuid: String): Flow<List<VetVisit>>
    fun observeAllVisits(): Flow<List<VetVisit>>
    fun observeCachedClinicsForCity(city: String): Flow<List<CachedCityClinic>>

    suspend fun saveClinic(clinic: VetClinic): VetClinic
    suspend fun setClinicFavorite(uuid: String, isFavorite: Boolean)
    suspend fun softDeleteClinic(uuid: String)

    suspend fun saveDoctor(doctor: VetDoctor): VetDoctor
    suspend fun softDeleteDoctor(uuid: String)

    suspend fun saveVisit(visit: VetVisit): VetVisit
    suspend fun softDeleteVisit(uuid: String)
    suspend fun restoreVisit(uuid: String)

    suspend fun getCachedClinics(city: String): List<CachedCityClinic>
    suspend fun getFreshCachedClinics(city: String, ttlMillis: Long = CITY_CLINIC_CACHE_TTL_MILLIS): List<CachedCityClinic>?
    suspend fun replaceCityCache(city: String, clinics: List<CachedCityClinic>)
    suspend fun saveCachedClinicToMyClinics(cached: CachedCityClinic, cityDisplay: String): VetClinic
}

@Singleton
class ClinicRepositoryImpl(
    private val clinicDao: ClinicDao,
    private val clock: () -> Long = System::currentTimeMillis
) : ClinicRepository {

    @Inject
    constructor(clinicDao: ClinicDao) : this(clinicDao = clinicDao, clock = System::currentTimeMillis)

    override fun observeClinics(): Flow<List<VetClinic>> =
        clinicDao.observeClinics().map { list -> list.map(VetClinicEntity::toDomain) }

    override fun observeDoctors(): Flow<List<VetDoctor>> =
        clinicDao.observeDoctors().map { list -> list.map(VetDoctorEntity::toDomain) }

    override fun observeVisitsForPet(petUuid: String): Flow<List<VetVisit>> =
        clinicDao.observeVisitsForPet(petUuid).map { list -> list.map(VetVisitEntity::toDomain) }

    override fun observeAllVisits(): Flow<List<VetVisit>> =
        clinicDao.observeAllVisits().map { list -> list.map(VetVisitEntity::toDomain) }

    override fun observeCachedClinicsForCity(city: String): Flow<List<CachedCityClinic>> =
        clinicDao.observeCachedClinicsForCity(normalizeCityKey(city))
            .map { list -> list.map(CityClinicCacheEntity::toDomain) }

    override suspend fun saveClinic(clinic: VetClinic): VetClinic {
        val now = clock()
        val resolvedUuid = clinic.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = clinicDao.getClinicById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (clinic.createdAt > 0L) clinic.createdAt else now
        val entity = clinic.copy(
            uuid = resolvedUuid,
            name = clinic.name.trim(),
            city = clinic.city.trim(),
            address = clinic.address?.trim()?.takeIf { it.isNotEmpty() },
            phone = clinic.phone?.trim()?.takeIf { it.isNotEmpty() },
            workingHours = clinic.workingHours?.trim()?.takeIf { it.isNotEmpty() },
            osmId = clinic.osmId?.trim()?.takeIf { it.isNotEmpty() },
            note = clinic.note?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        clinicDao.upsertClinic(entity)
        return entity.toDomain()
    }

    override suspend fun setClinicFavorite(uuid: String, isFavorite: Boolean) {
        clinicDao.setClinicFavorite(
            uuid = uuid,
            isFavorite = isFavorite,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }

    override suspend fun softDeleteClinic(uuid: String) {
        clinicDao.softDeleteClinic(
            uuid = uuid,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }

    override suspend fun saveDoctor(doctor: VetDoctor): VetDoctor {
        val now = clock()
        val resolvedUuid = doctor.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = clinicDao.getDoctorById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (doctor.createdAt > 0L) doctor.createdAt else now
        val entity = doctor.copy(
            uuid = resolvedUuid,
            fullName = doctor.fullName.trim(),
            specialization = doctor.specialization.trim(),
            phone = doctor.phone?.trim()?.takeIf { it.isNotEmpty() },
            note = doctor.note?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        clinicDao.upsertDoctor(entity)
        return entity.toDomain()
    }

    override suspend fun softDeleteDoctor(uuid: String) {
        clinicDao.softDeleteDoctor(
            uuid = uuid,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }

    override suspend fun saveVisit(visit: VetVisit): VetVisit {
        val now = clock()
        val resolvedUuid = visit.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = clinicDao.getVisitById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (visit.createdAt > 0L) visit.createdAt else now
        val visitedAt = if (visit.visitedAt > 0L) visit.visitedAt else now
        val entity = visit.copy(
            uuid = resolvedUuid,
            clinicName = visit.clinicName?.trim()?.takeIf { it.isNotEmpty() },
            doctorName = visit.doctorName?.trim()?.takeIf { it.isNotEmpty() },
            doctorSchedule = visit.doctorSchedule?.trim()?.takeIf { it.isNotEmpty() },
            doctorPhone = visit.doctorPhone?.trim()?.takeIf { it.isNotEmpty() },
            reason = visit.reason.trim(),
            diagnosis = visit.diagnosis?.trim()?.takeIf { it.isNotEmpty() },
            prescriptionSummary = visit.prescriptionSummary?.trim()?.takeIf { it.isNotEmpty() },
            note = visit.note?.trim()?.takeIf { it.isNotEmpty() },
            visitedAt = visitedAt,
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        clinicDao.upsertVisit(entity)
        return entity.toDomain()
    }

    override suspend fun softDeleteVisit(uuid: String) {
        clinicDao.setVisitDeleted(
            uuid = uuid,
            isDeleted = true,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }

    override suspend fun restoreVisit(uuid: String) {
        clinicDao.setVisitDeleted(
            uuid = uuid,
            isDeleted = false,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }

    override suspend fun getCachedClinics(city: String): List<CachedCityClinic> {
        val key = normalizeCityKey(city)
        if (key.isEmpty()) return emptyList()
        return clinicDao.getCachedClinicsForCity(key).map(CityClinicCacheEntity::toDomain)
    }

    override suspend fun getFreshCachedClinics(
        city: String,
        ttlMillis: Long
    ): List<CachedCityClinic>? {
        val key = normalizeCityKey(city)
        if (key.isEmpty()) return null
        val fetchedAt = clinicDao.getLatestCacheTimestamp(key) ?: return null
        val age = clock() - fetchedAt
        if (age < 0L || age > ttlMillis) return null
        val cached = clinicDao.getCachedClinicsForCity(key)
        return cached.takeIf { it.isNotEmpty() }?.map(CityClinicCacheEntity::toDomain)
    }

    override suspend fun replaceCityCache(city: String, clinics: List<CachedCityClinic>) {
        val key = normalizeCityKey(city)
        if (key.isEmpty()) return
        val now = clock()
        clinicDao.deleteCachedClinicsForCity(key)
        if (clinics.isNotEmpty()) {
            clinicDao.insertCachedClinics(
                clinics.map { item ->
                    item.copy(
                        cityKey = key,
                        fetchedAt = if (item.fetchedAt > 0L) item.fetchedAt else now
                    ).toEntity()
                }
            )
        }
    }

    override suspend fun saveCachedClinicToMyClinics(
        cached: CachedCityClinic,
        cityDisplay: String
    ): VetClinic {
        val existingByOsm = clinicDao.getClinicByOsmId(cached.osmId)
        val now = clock()
        if (existingByOsm != null && !existingByOsm.isDeleted) {
            return existingByOsm.toDomain()
        }
        val specs = if (cached.is24Hours) {
            setOf(ClinicSpecialization.EMERGENCY_24_7)
        } else {
            emptySet()
        }
        val entity = if (existingByOsm != null) {
            existingByOsm.copy(
                name = cached.name.trim(),
                city = cityDisplay.trim(),
                address = cached.address?.trim()?.takeIf { it.isNotEmpty() } ?: existingByOsm.address,
                phone = cached.phone?.trim()?.takeIf { it.isNotEmpty() } ?: existingByOsm.phone,
                workingHours = cached.workingHours?.trim()?.takeIf { it.isNotEmpty() } ?: existingByOsm.workingHours,
                is24Hours = cached.is24Hours,
                specializations = existingByOsm.specializations + specs,
                latitude = cached.latitude ?: existingByOsm.latitude,
                longitude = cached.longitude ?: existingByOsm.longitude,
                updatedAt = now,
                isDeleted = false,
                syncStatus = SyncStatus.PENDING_UPLOAD
            )
        } else {
            VetClinicEntity(
                uuid = UUID.randomUUID().toString(),
                name = cached.name.trim(),
                city = cityDisplay.trim(),
                address = cached.address?.trim()?.takeIf { it.isNotEmpty() },
                phone = cached.phone?.trim()?.takeIf { it.isNotEmpty() },
                workingHours = cached.workingHours?.trim()?.takeIf { it.isNotEmpty() },
                is24Hours = cached.is24Hours,
                specializations = specs,
                osmId = cached.osmId,
                latitude = cached.latitude,
                longitude = cached.longitude,
                isFavorite = false,
                note = null,
                createdAt = now,
                updatedAt = now,
                isDeleted = false,
                syncStatus = SyncStatus.PENDING_UPLOAD
            )
        }
        clinicDao.upsertClinic(entity)
        return entity.toDomain()
    }

    companion object {
        fun normalizeCityKey(city: String): String = city.trim().lowercase()
    }
}
