package com.petpulse.tracker.core.database

import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.SyncStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface PetRepository {
    fun observeActivePets(): Flow<List<Pet>>
    fun observeArchivedPets(): Flow<List<Pet>>
    fun observePetById(uuid: String): Flow<Pet?>
    suspend fun getPetById(uuid: String): Pet?
    suspend fun countTotalNonDeletedPets(): Int
    suspend fun savePet(pet: Pet): Pet
    suspend fun softDeletePet(uuid: String)
    suspend fun archivePet(uuid: String, archived: Boolean = true)
    suspend fun updateOrder(orderedUuids: List<String>)
}

@Singleton
class PetRepositoryImpl(
    private val petDao: PetDao,
    private val clock: () -> Long,
    private val rescheduler: ReminderRescheduler? = null
) : PetRepository {

    @Inject
    constructor(petDao: PetDao, rescheduler: ReminderRescheduler) : this(
        petDao = petDao,
        clock = System::currentTimeMillis,
        rescheduler = rescheduler
    )

    override fun observeActivePets(): Flow<List<Pet>> =
        petDao.observeActivePets().map { list -> list.map(PetEntity::toDomain) }

    override fun observeArchivedPets(): Flow<List<Pet>> =
        petDao.observeArchivedPets().map { list -> list.map(PetEntity::toDomain) }

    override fun observePetById(uuid: String): Flow<Pet?> =
        petDao.observePetById(uuid).map { it?.toDomain() }

    override suspend fun getPetById(uuid: String): Pet? =
        petDao.getPetById(uuid)?.toDomain()

    override suspend fun countTotalNonDeletedPets(): Int =
        petDao.countTotalNonDeletedPets()

    override suspend fun savePet(pet: Pet): Pet {
        val now = clock()
        val resolvedUuid = pet.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = petDao.getPetById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (pet.createdAt > 0L) pet.createdAt else now
        val entity = pet.copy(
            uuid = resolvedUuid,
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        petDao.upsertPet(entity)
        rescheduler?.rescheduleAll()
        return entity.toDomain()
    }

    override suspend fun softDeletePet(uuid: String) {
        petDao.softDeletePet(
            uuid = uuid,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        rescheduler?.rescheduleAll()
    }

    override suspend fun archivePet(uuid: String, archived: Boolean) {
        petDao.setArchived(
            uuid = uuid,
            isArchived = archived,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        rescheduler?.rescheduleAll()
    }

    override suspend fun updateOrder(orderedUuids: List<String>) {
        val now = clock()
        orderedUuids.forEachIndexed { index, uuid ->
            petDao.updateOrder(
                uuid = uuid,
                sortOrder = index,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPLOAD
            )
        }
    }
}
