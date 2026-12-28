package com.petpulse.tracker

import com.petpulse.tracker.core.database.BreathingRecordEntity
import com.petpulse.tracker.core.database.PetDao
import com.petpulse.tracker.core.database.PetEntity
import com.petpulse.tracker.core.database.SymptomLogEntity
import com.petpulse.tracker.core.database.TemperatureRecordEntity
import com.petpulse.tracker.core.database.VitalsDao
import com.petpulse.tracker.core.database.VitalsRepositoryImpl
import com.petpulse.tracker.core.database.WeightRecordEntity
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.TempMeasurementSite
import com.petpulse.tracker.core.model.TemperatureRecord
import com.petpulse.tracker.core.model.WeightRecord
import com.petpulse.tracker.core.model.WeightUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private class VitalsTestPetDao : PetDao {
    private val store = MutableStateFlow<LinkedHashMap<String, PetEntity>>(linkedMapOf())

    fun rawEntity(uuid: String): PetEntity? = store.value[uuid]

    override fun observeActivePets(): Flow<List<PetEntity>> =
        store.map { it.values.filter { p -> !p.isDeleted && !p.isArchived } }

    override fun observeArchivedPets(): Flow<List<PetEntity>> =
        store.map { it.values.filter { p -> !p.isDeleted && p.isArchived } }

    override fun observePetById(uuid: String): Flow<PetEntity?> =
        store.map { it[uuid]?.takeIf { p -> !p.isDeleted } }

    override suspend fun getPetById(uuid: String): PetEntity? = store.value[uuid]

    override suspend fun getAllPetsIncludingDeleted(): List<PetEntity> = store.value.values.toList()

    override suspend fun countTotalNonDeletedPets(): Int = store.value.values.count { !it.isDeleted }

    override suspend fun upsertPet(entity: PetEntity) {
        val next = LinkedHashMap(store.value)
        next[entity.uuid] = entity
        store.value = next
    }

    override suspend fun upsertPets(entities: List<PetEntity>) {
        val next = LinkedHashMap(store.value)
        entities.forEach { next[it.uuid] = it }
        store.value = next
    }

    override suspend fun deleteAllPets() {
        store.value = linkedMapOf()
    }

    override suspend fun softDeletePet(uuid: String, updatedAt: Long, syncStatus: SyncStatus) {
        val current = store.value[uuid] ?: return
        upsertPet(current.copy(isDeleted = true, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun setArchived(uuid: String, isArchived: Boolean, updatedAt: Long, syncStatus: SyncStatus) {
        val current = store.value[uuid] ?: return
        upsertPet(current.copy(isArchived = isArchived, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun updateOrder(uuid: String, sortOrder: Int, updatedAt: Long, syncStatus: SyncStatus) {
        val current = store.value[uuid] ?: return
        upsertPet(current.copy(sortOrder = sortOrder, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun updateLatestWeight(petUuid: String, weightGrams: Float?, updatedAt: Long, syncStatus: SyncStatus) {
        val current = store.value[petUuid] ?: return
        upsertPet(current.copy(latestWeightGrams = weightGrams, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun updateLatestTemp(petUuid: String, tempCelsius: Float?, updatedAt: Long, syncStatus: SyncStatus) {
        val current = store.value[petUuid] ?: return
        upsertPet(current.copy(latestTempCelsius = tempCelsius, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun getPendingPets(): List<PetEntity> =
        store.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markPetsSynced(uuids: List<String>) {
        val next = LinkedHashMap(store.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        store.value = next
    }

    override suspend fun updateLatestVitalsLocalOnly(petUuid: String, weightGrams: Float?, tempCelsius: Float?) {
        val current = store.value[petUuid] ?: return
        upsertPet(current.copy(latestWeightGrams = weightGrams, latestTempCelsius = tempCelsius))
    }
}

private class FakeVitalsDao : VitalsDao {
    private val weights = MutableStateFlow<LinkedHashMap<String, WeightRecordEntity>>(linkedMapOf())
    private val temps = MutableStateFlow<LinkedHashMap<String, TemperatureRecordEntity>>(linkedMapOf())
    private val breathings = MutableStateFlow<LinkedHashMap<String, BreathingRecordEntity>>(linkedMapOf())
    private val symptoms = MutableStateFlow<LinkedHashMap<String, SymptomLogEntity>>(linkedMapOf())

    override fun observeWeightsForPet(petUuid: String): Flow<List<WeightRecordEntity>> =
        weights.map { m ->
            m.values.filter { it.petUuid == petUuid && !it.isDeleted }
                .sortedWith(compareByDescending<WeightRecordEntity> { it.recordedAt }.thenByDescending { it.createdAt })
        }

    override fun observeAllWeights(): Flow<List<WeightRecordEntity>> =
        weights.map { m ->
            m.values.filter { !it.isDeleted }
                .sortedWith(compareByDescending<WeightRecordEntity> { it.recordedAt }.thenByDescending { it.createdAt })
        }

    override suspend fun getLatestWeightForPet(petUuid: String): WeightRecordEntity? =
        weights.value.values.filter { it.petUuid == petUuid && !it.isDeleted }
            .maxWithOrNull(compareBy<WeightRecordEntity> { it.recordedAt }.thenBy { it.createdAt })

    override suspend fun getWeightById(uuid: String): WeightRecordEntity? = weights.value[uuid]

    override suspend fun getAllWeightsIncludingDeleted(): List<WeightRecordEntity> = weights.value.values.toList()

    override suspend fun upsertWeight(entity: WeightRecordEntity) {
        val next = LinkedHashMap(weights.value)
        next[entity.uuid] = entity
        weights.value = next
    }

    override suspend fun upsertWeights(entities: List<WeightRecordEntity>) {
        val next = LinkedHashMap(weights.value)
        entities.forEach { next[it.uuid] = it }
        weights.value = next
    }

    override suspend fun deleteAllWeights() {
        weights.value = linkedMapOf()
    }

    override suspend fun setWeightDeleted(uuid: String, isDeleted: Boolean, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = weights.value[uuid] ?: return
        upsertWeight(cur.copy(isDeleted = isDeleted, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override fun observeTemperaturesForPet(petUuid: String): Flow<List<TemperatureRecordEntity>> =
        temps.map { m ->
            m.values.filter { it.petUuid == petUuid && !it.isDeleted }
                .sortedWith(compareByDescending<TemperatureRecordEntity> { it.recordedAt }.thenByDescending { it.createdAt })
        }

    override fun observeAllTemperatures(): Flow<List<TemperatureRecordEntity>> =
        temps.map { m ->
            m.values.filter { !it.isDeleted }
                .sortedWith(compareByDescending<TemperatureRecordEntity> { it.recordedAt }.thenByDescending { it.createdAt })
        }

    override suspend fun getLatestTemperatureForPet(petUuid: String): TemperatureRecordEntity? =
        temps.value.values.filter { it.petUuid == petUuid && !it.isDeleted }
            .maxWithOrNull(compareBy<TemperatureRecordEntity> { it.recordedAt }.thenBy { it.createdAt })

    override suspend fun getTemperatureById(uuid: String): TemperatureRecordEntity? = temps.value[uuid]

    override suspend fun getAllTemperaturesIncludingDeleted(): List<TemperatureRecordEntity> = temps.value.values.toList()

    override suspend fun upsertTemperature(entity: TemperatureRecordEntity) {
        val next = LinkedHashMap(temps.value)
        next[entity.uuid] = entity
        temps.value = next
    }

    override suspend fun upsertTemperatures(entities: List<TemperatureRecordEntity>) {
        val next = LinkedHashMap(temps.value)
        entities.forEach { next[it.uuid] = it }
        temps.value = next
    }

    override suspend fun deleteAllTemperatures() {
        temps.value = linkedMapOf()
    }

    override suspend fun setTemperatureDeleted(uuid: String, isDeleted: Boolean, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = temps.value[uuid] ?: return
        upsertTemperature(cur.copy(isDeleted = isDeleted, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override fun observeBreathingsForPet(petUuid: String): Flow<List<BreathingRecordEntity>> =
        breathings.map { m -> m.values.filter { it.petUuid == petUuid && !it.isDeleted } }

    override fun observeAllBreathings(): Flow<List<BreathingRecordEntity>> =
        breathings.map { m -> m.values.filter { !it.isDeleted } }

    override suspend fun getBreathingById(uuid: String): BreathingRecordEntity? = breathings.value[uuid]

    override suspend fun getAllBreathingsIncludingDeleted(): List<BreathingRecordEntity> = breathings.value.values.toList()

    override suspend fun upsertBreathing(entity: BreathingRecordEntity) {
        val next = LinkedHashMap(breathings.value)
        next[entity.uuid] = entity
        breathings.value = next
    }

    override suspend fun upsertBreathings(entities: List<BreathingRecordEntity>) {
        val next = LinkedHashMap(breathings.value)
        entities.forEach { next[it.uuid] = it }
        breathings.value = next
    }

    override suspend fun deleteAllBreathings() {
        breathings.value = linkedMapOf()
    }

    override suspend fun setBreathingDeleted(uuid: String, isDeleted: Boolean, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = breathings.value[uuid] ?: return
        upsertBreathing(cur.copy(isDeleted = isDeleted, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override fun observeSymptomsForPet(petUuid: String): Flow<List<SymptomLogEntity>> =
        symptoms.map { m -> m.values.filter { it.petUuid == petUuid && !it.isDeleted } }

    override fun observeAllSymptoms(): Flow<List<SymptomLogEntity>> =
        symptoms.map { m -> m.values.filter { !it.isDeleted } }

    override suspend fun getSymptomById(uuid: String): SymptomLogEntity? = symptoms.value[uuid]

    override suspend fun getAllSymptomsIncludingDeleted(): List<SymptomLogEntity> = symptoms.value.values.toList()

    override suspend fun upsertSymptom(entity: SymptomLogEntity) {
        val next = LinkedHashMap(symptoms.value)
        next[entity.uuid] = entity
        symptoms.value = next
    }

    override suspend fun upsertSymptoms(entities: List<SymptomLogEntity>) {
        val next = LinkedHashMap(symptoms.value)
        entities.forEach { next[it.uuid] = it }
        symptoms.value = next
    }

    override suspend fun deleteAllSymptoms() {
        symptoms.value = linkedMapOf()
    }

    override suspend fun setSymptomDeleted(uuid: String, isDeleted: Boolean, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = symptoms.value[uuid] ?: return
        upsertSymptom(cur.copy(isDeleted = isDeleted, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun getPendingWeights(): List<WeightRecordEntity> =
        weights.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markWeightsSynced(uuids: List<String>) {
        val next = LinkedHashMap(weights.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        weights.value = next
    }

    override suspend fun getPendingTemperatures(): List<TemperatureRecordEntity> =
        temps.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markTemperaturesSynced(uuids: List<String>) {
        val next = LinkedHashMap(temps.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        temps.value = next
    }

    override suspend fun getPendingBreathings(): List<BreathingRecordEntity> =
        breathings.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markBreathingsSynced(uuids: List<String>) {
        val next = LinkedHashMap(breathings.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        breathings.value = next
    }

    override suspend fun getPendingSymptoms(): List<SymptomLogEntity> =
        symptoms.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markSymptomsSynced(uuids: List<String>) {
        val next = LinkedHashMap(symptoms.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        symptoms.value = next
    }
}

class VitalsRepositoryTest {

    private fun seedPet(petDao: VitalsTestPetDao, uuid: String = "pet-1"): PetEntity =
        PetEntity(
            uuid = uuid,
            createdAt = 100L,
            updatedAt = 100L,
            name = "Пухля",
            species = PetSpecies.RAT,
            weightUnit = WeightUnit.GRAMS,
            enabledModules = SpeciesPresets.rat.defaultModules
        )

    @Test
    fun saveSoftDeleteAndRestoreWeightSyncsPetLatestWeight() = runTest {
        var now = 1_000L
        val petDao = VitalsTestPetDao()
        val vitalsDao = FakeVitalsDao()
        petDao.upsertPet(seedPet(petDao))
        val repo = VitalsRepositoryImpl(vitalsDao = vitalsDao, petDao = petDao, clock = { now })

        repo.saveWeight(WeightRecord(uuid = "w1", petUuid = "pet-1", weightGrams = 420f, recordedAt = 1_000L))
        assertEquals(420f, petDao.rawEntity("pet-1")?.latestWeightGrams)
        assertEquals(SyncStatus.PENDING_UPLOAD, petDao.rawEntity("pet-1")?.syncStatus)

        now = 2_000L
        repo.saveWeight(WeightRecord(uuid = "w2", petUuid = "pet-1", weightGrams = 405f, recordedAt = 2_000L))
        assertEquals(405f, petDao.rawEntity("pet-1")?.latestWeightGrams)

        // Soft-delete latest -> reverts to w1 (420f)
        now = 3_000L
        repo.softDeleteWeight("w2")
        assertEquals(420f, petDao.rawEntity("pet-1")?.latestWeightGrams)

        // Restore w2 -> back to 405f
        now = 4_000L
        repo.restoreWeight("w2")
        assertEquals(405f, petDao.rawEntity("pet-1")?.latestWeightGrams)

        // Soft-delete both -> null
        now = 5_000L
        repo.softDeleteWeight("w2")
        repo.softDeleteWeight("w1")
        assertNull(petDao.rawEntity("pet-1")?.latestWeightGrams)
    }

    @Test
    fun saveSoftDeleteAndRestoreTemperatureSyncsPetLatestTemp() = runTest {
        var now = 1_000L
        val petDao = VitalsTestPetDao()
        val vitalsDao = FakeVitalsDao()
        petDao.upsertPet(seedPet(petDao))
        val repo = VitalsRepositoryImpl(vitalsDao = vitalsDao, petDao = petDao, clock = { now })

        repo.saveTemperature(
            TemperatureRecord(
                uuid = "t1",
                petUuid = "pet-1",
                tempCelsius = 38.0f,
                measurementSite = TempMeasurementSite.RECTAL,
                recordedAt = 1_000L
            )
        )
        assertEquals(38.0f, petDao.rawEntity("pet-1")?.latestTempCelsius)

        now = 2_000L
        repo.saveTemperature(
            TemperatureRecord(
                uuid = "t2",
                petUuid = "pet-1",
                tempCelsius = 39.1f,
                measurementSite = TempMeasurementSite.EAR,
                recordedAt = 2_000L
            )
        )
        assertEquals(39.1f, petDao.rawEntity("pet-1")?.latestTempCelsius)

        now = 3_000L
        repo.softDeleteTemperature("t2")
        assertEquals(38.0f, petDao.rawEntity("pet-1")?.latestTempCelsius)

        now = 4_000L
        repo.restoreTemperature("t2")
        assertEquals(39.1f, petDao.rawEntity("pet-1")?.latestTempCelsius)
    }
}
