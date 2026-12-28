package com.petpulse.tracker

import com.petpulse.tracker.core.database.PetDao
import com.petpulse.tracker.core.database.PetEntity
import com.petpulse.tracker.core.database.PetRepositoryImpl
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetSex
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.WeightUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakePetDao : PetDao {
    private val store = MutableStateFlow<LinkedHashMap<String, PetEntity>>(linkedMapOf())

    fun rawEntity(uuid: String): PetEntity? = store.value[uuid]

    override fun observeActivePets(): Flow<List<PetEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && !it.isArchived }
                .sortedWith(compareBy<PetEntity> { it.sortOrder }.thenBy { it.createdAt })
        }

    override fun observeArchivedPets(): Flow<List<PetEntity>> =
        store.map { map ->
            map.values
                .filter { !it.isDeleted && it.isArchived }
                .sortedWith(compareByDescending<PetEntity> { it.updatedAt }.thenByDescending { it.createdAt })
        }

    override fun observePetById(uuid: String): Flow<PetEntity?> =
        store.map { map -> map[uuid]?.takeIf { !it.isDeleted } }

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

class PetRepositoryTest {

    @Test
    fun savePetSetsPendingUploadAndTimestamps() = runTest {
        var now = 1_000L
        val dao = FakePetDao()
        val repository = PetRepositoryImpl(petDao = dao, clock = { now })

        val pet = Pet(
            uuid = "pet-1",
            createdAt = 0L,
            updatedAt = 0L,
            syncStatus = SyncStatus.LOCAL_ONLY,
            name = "Бусинка",
            species = PetSpecies.RAT,
            sex = PetSex.FEMALE,
            weightUnit = WeightUnit.GRAMS,
            enabledModules = SpeciesPresets.rat.defaultModules,
            latestWeightGrams = 380f
        )

        val saved = repository.savePet(pet)
        assertEquals(SyncStatus.PENDING_UPLOAD, saved.syncStatus)
        assertEquals(1_000L, saved.createdAt)
        assertEquals(1_000L, saved.updatedAt)
        assertFalse(saved.isDeleted)

        val active = repository.observeActivePets().first()
        assertEquals(1, active.size)
        assertEquals("Бусинка", active.first().name)
    }

    @Test
    fun editPetUpdatesUpdatedAtAndPreservesCreatedAt() = runTest {
        var now = 1_000L
        val dao = FakePetDao()
        val repository = PetRepositoryImpl(petDao = dao, clock = { now })

        val created = repository.savePet(
            Pet(
                uuid = "pet-2",
                createdAt = 0L,
                updatedAt = 0L,
                name = "Марсик",
                species = PetSpecies.CAT,
                weightUnit = WeightUnit.KILOGRAMS,
                enabledModules = SpeciesPresets.cat.defaultModules
            )
        )

        now = 5_500L
        val updated = repository.savePet(created.copy(name = "Марс", syncStatus = SyncStatus.SYNCED))

        assertEquals("Марс", updated.name)
        assertEquals(1_000L, updated.createdAt)
        assertEquals(5_500L, updated.updatedAt)
        assertEquals(SyncStatus.PENDING_UPLOAD, updated.syncStatus)
    }

    @Test
    fun softDeleteMarksDeletedWithoutPhysicalRemoval() = runTest {
        var now = 2_000L
        val dao = FakePetDao()
        val repository = PetRepositoryImpl(petDao = dao, clock = { now })

        repository.savePet(
            Pet(
                uuid = "pet-3",
                createdAt = 0L,
                updatedAt = 0L,
                name = "Кеша",
                species = PetSpecies.PARROT,
                weightUnit = WeightUnit.GRAMS,
                enabledModules = SpeciesPresets.parrot.defaultModules
            )
        )

        now = 9_000L
        repository.softDeletePet("pet-3")

        val active = repository.observeActivePets().first()
        assertTrue(active.isEmpty())

        val stored = dao.rawEntity("pet-3")
        assertNotNull(stored)
        assertTrue(stored!!.isDeleted)
        assertEquals(9_000L, stored.updatedAt)
        assertEquals(SyncStatus.PENDING_UPLOAD, stored.syncStatus)
    }
}
