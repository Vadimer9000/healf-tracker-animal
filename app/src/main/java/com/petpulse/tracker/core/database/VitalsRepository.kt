package com.petpulse.tracker.core.database

import com.petpulse.tracker.core.model.BreathingRecord
import com.petpulse.tracker.core.model.SymptomLog
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.TemperatureRecord
import com.petpulse.tracker.core.model.WeightRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface VitalsRepository {
    fun observeWeightsForPet(petUuid: String): Flow<List<WeightRecord>>
    fun observeAllWeights(): Flow<List<WeightRecord>>
    fun observeTemperaturesForPet(petUuid: String): Flow<List<TemperatureRecord>>
    fun observeAllTemperatures(): Flow<List<TemperatureRecord>>
    fun observeBreathingsForPet(petUuid: String): Flow<List<BreathingRecord>>
    fun observeAllBreathings(): Flow<List<BreathingRecord>>
    fun observeSymptomsForPet(petUuid: String): Flow<List<SymptomLog>>
    fun observeAllSymptoms(): Flow<List<SymptomLog>>

    suspend fun saveWeight(record: WeightRecord): WeightRecord
    suspend fun saveTemperature(record: TemperatureRecord): TemperatureRecord
    suspend fun saveBreathing(record: BreathingRecord): BreathingRecord
    suspend fun saveSymptom(log: SymptomLog): SymptomLog

    suspend fun softDeleteWeight(uuid: String)
    suspend fun restoreWeight(uuid: String)
    suspend fun softDeleteTemperature(uuid: String)
    suspend fun restoreTemperature(uuid: String)
    suspend fun softDeleteBreathing(uuid: String)
    suspend fun restoreBreathing(uuid: String)
    suspend fun softDeleteSymptom(uuid: String)
    suspend fun restoreSymptom(uuid: String)
}

@Singleton
class VitalsRepositoryImpl(
    private val vitalsDao: VitalsDao,
    private val petDao: PetDao,
    private val clock: () -> Long
) : VitalsRepository {

    @Inject
    constructor(
        vitalsDao: VitalsDao,
        petDao: PetDao
    ) : this(vitalsDao = vitalsDao, petDao = petDao, clock = System::currentTimeMillis)

    override fun observeWeightsForPet(petUuid: String): Flow<List<WeightRecord>> =
        vitalsDao.observeWeightsForPet(petUuid).map { list -> list.map(WeightRecordEntity::toDomain) }

    override fun observeAllWeights(): Flow<List<WeightRecord>> =
        vitalsDao.observeAllWeights().map { list -> list.map(WeightRecordEntity::toDomain) }

    override fun observeTemperaturesForPet(petUuid: String): Flow<List<TemperatureRecord>> =
        vitalsDao.observeTemperaturesForPet(petUuid).map { list -> list.map(TemperatureRecordEntity::toDomain) }

    override fun observeAllTemperatures(): Flow<List<TemperatureRecord>> =
        vitalsDao.observeAllTemperatures().map { list -> list.map(TemperatureRecordEntity::toDomain) }

    override fun observeBreathingsForPet(petUuid: String): Flow<List<BreathingRecord>> =
        vitalsDao.observeBreathingsForPet(petUuid).map { list -> list.map(BreathingRecordEntity::toDomain) }

    override fun observeAllBreathings(): Flow<List<BreathingRecord>> =
        vitalsDao.observeAllBreathings().map { list -> list.map(BreathingRecordEntity::toDomain) }

    override fun observeSymptomsForPet(petUuid: String): Flow<List<SymptomLog>> =
        vitalsDao.observeSymptomsForPet(petUuid).map { list -> list.map(SymptomLogEntity::toDomain) }

    override fun observeAllSymptoms(): Flow<List<SymptomLog>> =
        vitalsDao.observeAllSymptoms().map { list -> list.map(SymptomLogEntity::toDomain) }

    override suspend fun saveWeight(record: WeightRecord): WeightRecord {
        val now = clock()
        val resolvedUuid = record.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = vitalsDao.getWeightById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (record.createdAt > 0L) record.createdAt else now
        val entity = record.copy(
            uuid = resolvedUuid,
            recordedAt = if (record.recordedAt > 0L) record.recordedAt else now,
            note = record.note?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        vitalsDao.upsertWeight(entity)
        syncLatestWeight(entity.petUuid, now)
        return entity.toDomain()
    }

    override suspend fun saveTemperature(record: TemperatureRecord): TemperatureRecord {
        val now = clock()
        val resolvedUuid = record.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = vitalsDao.getTemperatureById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (record.createdAt > 0L) record.createdAt else now
        val entity = record.copy(
            uuid = resolvedUuid,
            recordedAt = if (record.recordedAt > 0L) record.recordedAt else now,
            note = record.note?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        vitalsDao.upsertTemperature(entity)
        syncLatestTemp(entity.petUuid, now)
        return entity.toDomain()
    }

    override suspend fun saveBreathing(record: BreathingRecord): BreathingRecord {
        val now = clock()
        val resolvedUuid = record.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = vitalsDao.getBreathingById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (record.createdAt > 0L) record.createdAt else now
        val entity = record.copy(
            uuid = resolvedUuid,
            recordedAt = if (record.recordedAt > 0L) record.recordedAt else now,
            note = record.note?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        vitalsDao.upsertBreathing(entity)
        return entity.toDomain()
    }

    override suspend fun saveSymptom(log: SymptomLog): SymptomLog {
        val now = clock()
        val resolvedUuid = log.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = vitalsDao.getSymptomById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (log.createdAt > 0L) log.createdAt else now
        val entity = log.copy(
            uuid = resolvedUuid,
            recordedAt = if (log.recordedAt > 0L) log.recordedAt else now,
            description = log.description?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        vitalsDao.upsertSymptom(entity)
        return entity.toDomain()
    }

    override suspend fun softDeleteWeight(uuid: String) {
        val existing = vitalsDao.getWeightById(uuid) ?: return
        val now = clock()
        vitalsDao.setWeightDeleted(
            uuid = uuid,
            isDeleted = true,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        syncLatestWeight(existing.petUuid, now)
    }

    override suspend fun restoreWeight(uuid: String) {
        val existing = vitalsDao.getWeightById(uuid) ?: return
        val now = clock()
        vitalsDao.setWeightDeleted(
            uuid = uuid,
            isDeleted = false,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        syncLatestWeight(existing.petUuid, now)
    }

    override suspend fun softDeleteTemperature(uuid: String) {
        val existing = vitalsDao.getTemperatureById(uuid) ?: return
        val now = clock()
        vitalsDao.setTemperatureDeleted(
            uuid = uuid,
            isDeleted = true,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        syncLatestTemp(existing.petUuid, now)
    }

    override suspend fun restoreTemperature(uuid: String) {
        val existing = vitalsDao.getTemperatureById(uuid) ?: return
        val now = clock()
        vitalsDao.setTemperatureDeleted(
            uuid = uuid,
            isDeleted = false,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        syncLatestTemp(existing.petUuid, now)
    }

    override suspend fun softDeleteBreathing(uuid: String) {
        val now = clock()
        vitalsDao.setBreathingDeleted(
            uuid = uuid,
            isDeleted = true,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }

    override suspend fun restoreBreathing(uuid: String) {
        val now = clock()
        vitalsDao.setBreathingDeleted(
            uuid = uuid,
            isDeleted = false,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }

    override suspend fun softDeleteSymptom(uuid: String) {
        val now = clock()
        vitalsDao.setSymptomDeleted(
            uuid = uuid,
            isDeleted = true,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }

    override suspend fun restoreSymptom(uuid: String) {
        val now = clock()
        vitalsDao.setSymptomDeleted(
            uuid = uuid,
            isDeleted = false,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }

    private suspend fun syncLatestWeight(petUuid: String, now: Long) {
        val latest = vitalsDao.getLatestWeightForPet(petUuid)
        petDao.updateLatestWeight(
            petUuid = petUuid,
            weightGrams = latest?.weightGrams,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }

    private suspend fun syncLatestTemp(petUuid: String, now: Long) {
        val latest = vitalsDao.getLatestTemperatureForPet(petUuid)
        petDao.updateLatestTemp(
            petUuid = petUuid,
            tempCelsius = latest?.tempCelsius,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
    }
}
