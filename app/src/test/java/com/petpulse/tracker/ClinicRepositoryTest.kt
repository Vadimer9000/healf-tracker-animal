package com.petpulse.tracker

import com.petpulse.tracker.core.database.CITY_CLINIC_CACHE_TTL_MILLIS
import com.petpulse.tracker.core.database.CityClinicCacheEntity
import com.petpulse.tracker.core.database.ClinicDao
import com.petpulse.tracker.core.database.ClinicRepositoryImpl
import com.petpulse.tracker.core.database.VetClinicEntity
import com.petpulse.tracker.core.database.VetDoctorEntity
import com.petpulse.tracker.core.database.VetVisitEntity
import com.petpulse.tracker.core.model.CachedCityClinic
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.VetClinic
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeClinicDao : ClinicDao {
    private val clinics = MutableStateFlow<LinkedHashMap<String, VetClinicEntity>>(linkedMapOf())
    private val doctors = MutableStateFlow<LinkedHashMap<String, VetDoctorEntity>>(linkedMapOf())
    private val visits = MutableStateFlow<LinkedHashMap<String, VetVisitEntity>>(linkedMapOf())
    private val cache = MutableStateFlow<List<CityClinicCacheEntity>>(emptyList())

    fun rawClinic(uuid: String): VetClinicEntity? = clinics.value[uuid]

    override fun observeClinics(): Flow<List<VetClinicEntity>> =
        clinics.map { m -> m.values.filter { !it.isDeleted } }

    override suspend fun getAllClinicsIncludingDeleted(): List<VetClinicEntity> = clinics.value.values.toList()
    override suspend fun getClinicById(uuid: String): VetClinicEntity? = clinics.value[uuid]
    override suspend fun getClinicByOsmId(osmId: String): VetClinicEntity? =
        clinics.value.values.firstOrNull { it.osmId == osmId }

    override suspend fun upsertClinic(entity: VetClinicEntity) {
        val next = LinkedHashMap(clinics.value)
        next[entity.uuid] = entity
        clinics.value = next
    }

    override suspend fun upsertClinics(entities: List<VetClinicEntity>) {
        val next = LinkedHashMap(clinics.value)
        entities.forEach { next[it.uuid] = it }
        clinics.value = next
    }

    override suspend fun setClinicFavorite(uuid: String, isFavorite: Boolean, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = clinics.value[uuid] ?: return
        upsertClinic(cur.copy(isFavorite = isFavorite, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun softDeleteClinic(uuid: String, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = clinics.value[uuid] ?: return
        upsertClinic(cur.copy(isDeleted = true, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun deleteAllClinics() {
        clinics.value = linkedMapOf()
    }

    override fun observeDoctors(): Flow<List<VetDoctorEntity>> =
        doctors.map { m -> m.values.filter { !it.isDeleted } }

    override suspend fun getAllDoctorsIncludingDeleted(): List<VetDoctorEntity> = doctors.value.values.toList()
    override suspend fun getDoctorById(uuid: String): VetDoctorEntity? = doctors.value[uuid]
    override suspend fun upsertDoctor(entity: VetDoctorEntity) {
        val next = LinkedHashMap(doctors.value)
        next[entity.uuid] = entity
        doctors.value = next
    }

    override suspend fun upsertDoctors(entities: List<VetDoctorEntity>) {
        val next = LinkedHashMap(doctors.value)
        entities.forEach { next[it.uuid] = it }
        doctors.value = next
    }

    override suspend fun softDeleteDoctor(uuid: String, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = doctors.value[uuid] ?: return
        upsertDoctor(cur.copy(isDeleted = true, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun deleteAllDoctors() {
        doctors.value = linkedMapOf()
    }

    override fun observeVisitsForPet(petUuid: String): Flow<List<VetVisitEntity>> =
        visits.map { m -> m.values.filter { it.petUuid == petUuid && !it.isDeleted } }

    override fun observeAllVisits(): Flow<List<VetVisitEntity>> =
        visits.map { m -> m.values.filter { !it.isDeleted } }

    override suspend fun getAllVisitsIncludingDeleted(): List<VetVisitEntity> = visits.value.values.toList()
    override suspend fun getVisitById(uuid: String): VetVisitEntity? = visits.value[uuid]
    override suspend fun upsertVisit(entity: VetVisitEntity) {
        val next = LinkedHashMap(visits.value)
        next[entity.uuid] = entity
        visits.value = next
    }

    override suspend fun upsertVisits(entities: List<VetVisitEntity>) {
        val next = LinkedHashMap(visits.value)
        entities.forEach { next[it.uuid] = it }
        visits.value = next
    }

    override suspend fun setVisitDeleted(uuid: String, isDeleted: Boolean, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = visits.value[uuid] ?: return
        upsertVisit(cur.copy(isDeleted = isDeleted, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun deleteAllVisits() {
        visits.value = linkedMapOf()
    }

    override fun observeCachedClinicsForCity(cityKey: String): Flow<List<CityClinicCacheEntity>> =
        cache.map { list -> list.filter { it.cityKey == cityKey } }

    override suspend fun getCachedClinicsForCity(cityKey: String): List<CityClinicCacheEntity> =
        cache.value.filter { it.cityKey == cityKey }

    override suspend fun getLatestCacheTimestamp(cityKey: String): Long? =
        cache.value.filter { it.cityKey == cityKey }.maxOfOrNull { it.fetchedAt }

    override suspend fun insertCachedClinics(entities: List<CityClinicCacheEntity>) {
        val map = cache.value.associateBy { it.osmId }.toMutableMap()
        entities.forEach { map[it.osmId] = it }
        cache.value = map.values.toList()
    }

    override suspend fun deleteCachedClinicsForCity(cityKey: String) {
        cache.value = cache.value.filterNot { it.cityKey == cityKey }
    }

    override suspend fun getPendingClinics(): List<VetClinicEntity> =
        clinics.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markClinicsSynced(uuids: List<String>) {
        val next = LinkedHashMap(clinics.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        clinics.value = next
    }

    override suspend fun getPendingDoctors(): List<VetDoctorEntity> =
        doctors.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markDoctorsSynced(uuids: List<String>) {
        val next = LinkedHashMap(doctors.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        doctors.value = next
    }

    override suspend fun getPendingVisits(): List<VetVisitEntity> =
        visits.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markVisitsSynced(uuids: List<String>) {
        val next = LinkedHashMap(visits.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        visits.value = next
    }
}

class ClinicRepositoryTest {

    @Test
    fun softDeleteMarksClinicDeletedWithPendingUpload() = runTest {
        var now = 1_000L
        val dao = FakeClinicDao()
        val repo = ClinicRepositoryImpl(clinicDao = dao, clock = { now })

        val saved = repo.saveClinic(
            VetClinic(uuid = "c1", name = "Айболит", city = "Москва")
        )
        assertEquals(SyncStatus.PENDING_UPLOAD, saved.syncStatus)

        now = 2_000L
        repo.softDeleteClinic("c1")

        assertTrue(repo.observeClinics().first().isEmpty())
        val raw = dao.rawClinic("c1")
        assertNotNull(raw)
        assertTrue(raw!!.isDeleted)
        assertEquals(2_000L, raw.updatedAt)
        assertEquals(SyncStatus.PENDING_UPLOAD, raw.syncStatus)
    }

    @Test
    fun saveFromOsmCachePreventsDuplicatesByOsmId() = runTest {
        val dao = FakeClinicDao()
        val repo = ClinicRepositoryImpl(clinicDao = dao, clock = { 5_000L })

        val cached = CachedCityClinic(
            osmId = "node/42",
            cityKey = "москва",
            name = "Ветпомощь 24",
            address = "ул. Ленина, 1",
            is24Hours = true,
            fetchedAt = 5_000L
        )

        val first = repo.saveCachedClinicToMyClinics(cached, "Москва")
        val second = repo.saveCachedClinicToMyClinics(cached, "Москва")

        assertEquals(first.uuid, second.uuid)
        assertEquals(1, repo.observeClinics().first().size)
        assertTrue(first.is24Hours)
    }

    @Test
    fun cacheTtlExpiresAfterSevenDays() = runTest {
        var now = 10_000L
        val dao = FakeClinicDao()
        val repo = ClinicRepositoryImpl(clinicDao = dao, clock = { now })

        repo.replaceCityCache(
            city = "Санкт-Петербург",
            clinics = listOf(
                CachedCityClinic(
                    osmId = "way/7",
                    cityKey = "санкт-петербург",
                    name = "ЗооЦентр",
                    fetchedAt = 10_000L
                )
            )
        )

        assertNotNull(repo.getFreshCachedClinics("Санкт-Петербург"))

        now = 10_000L + CITY_CLINIC_CACHE_TTL_MILLIS + 1L
        assertNull(repo.getFreshCachedClinics("Санкт-Петербург"))
        assertEquals(1, repo.getCachedClinics("Санкт-Петербург").size)
    }
}
