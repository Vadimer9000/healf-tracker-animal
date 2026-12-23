package com.petpulse.tracker.core.database

import com.petpulse.tracker.core.model.EpisodeStatus
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodTransition
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.SkipReason
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.TaskActionLog
import com.petpulse.tracker.core.model.TaskActionStatus
import com.petpulse.tracker.core.model.TaskSourceType
import com.petpulse.tracker.core.model.TreatmentEpisode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight hook invoked whenever care data changes so alarm scheduling stays in sync
 * without introducing a circular dependency between CareRepository and ReminderScheduler.
 */
fun interface ReminderRescheduler {
    fun rescheduleAll()
}

interface CareRepository {
    fun observeAllEpisodes(): Flow<List<TreatmentEpisode>>
    fun observeEpisodesForPet(petUuid: String): Flow<List<TreatmentEpisode>>
    fun observeAllMedicationSchedules(): Flow<List<MedicationSchedule>>
    fun observeMedicationSchedulesForPet(petUuid: String): Flow<List<MedicationSchedule>>
    fun observeAllPreventatives(): Flow<List<PreventativeRecord>>
    fun observePreventativesForPet(petUuid: String): Flow<List<PreventativeRecord>>
    fun observeAllFoodProfiles(): Flow<List<FoodProfile>>
    fun observeFoodProfilesForPet(petUuid: String): Flow<List<FoodProfile>>
    fun observeAllFoodTransitions(): Flow<List<FoodTransition>>
    fun observeFoodTransitionsForPet(petUuid: String): Flow<List<FoodTransition>>
    fun observeAllTaskActionLogs(): Flow<List<TaskActionLog>>

    suspend fun saveEpisode(episode: TreatmentEpisode): TreatmentEpisode
    suspend fun completeEpisode(uuid: String, status: EpisodeStatus = EpisodeStatus.COMPLETED)
    suspend fun softDeleteEpisode(uuid: String)

    suspend fun saveMedicationSchedule(schedule: MedicationSchedule): MedicationSchedule
    suspend fun setMedicationScheduleActive(uuid: String, isActive: Boolean)
    suspend fun softDeleteMedicationSchedule(uuid: String)

    suspend fun savePreventative(record: PreventativeRecord): PreventativeRecord
    suspend fun softDeletePreventative(uuid: String)

    suspend fun saveFoodProfile(profile: FoodProfile): FoodProfile
    suspend fun deductFoodGrams(uuid: String, amountGrams: Float)
    suspend fun softDeleteFoodProfile(uuid: String)

    suspend fun saveFoodTransition(transition: FoodTransition): FoodTransition
    suspend fun finishFoodTransition(uuid: String)
    suspend fun softDeleteFoodTransition(uuid: String)

    suspend fun markTaskCompleted(
        petUuid: String,
        occurrenceKey: String,
        sourceType: TaskSourceType,
        sourceUuid: String,
        scheduledAt: Long,
        note: String? = null
    ): TaskActionLog

    suspend fun markTaskSnoozed(
        petUuid: String,
        occurrenceKey: String,
        sourceType: TaskSourceType,
        sourceUuid: String,
        scheduledAt: Long,
        snoozedUntil: Long
    ): TaskActionLog

    suspend fun markTaskSkipped(
        petUuid: String,
        occurrenceKey: String,
        sourceType: TaskSourceType,
        sourceUuid: String,
        scheduledAt: Long,
        skipReason: SkipReason,
        note: String? = null
    ): TaskActionLog

    suspend fun undoTaskAction(occurrenceKey: String)
}

@Singleton
class CareRepositoryImpl(
    private val careDao: CareDao,
    private val rescheduler: ReminderRescheduler = ReminderRescheduler {},
    private val clock: () -> Long = System::currentTimeMillis
) : CareRepository {

    @Inject
    constructor(
        careDao: CareDao,
        rescheduler: ReminderRescheduler
    ) : this(careDao = careDao, rescheduler = rescheduler, clock = System::currentTimeMillis)

    override fun observeAllEpisodes(): Flow<List<TreatmentEpisode>> =
        careDao.observeAllEpisodes().map { list -> list.map(TreatmentEpisodeEntity::toDomain) }

    override fun observeEpisodesForPet(petUuid: String): Flow<List<TreatmentEpisode>> =
        careDao.observeEpisodesForPet(petUuid).map { list -> list.map(TreatmentEpisodeEntity::toDomain) }

    override fun observeAllMedicationSchedules(): Flow<List<MedicationSchedule>> =
        careDao.observeAllMedicationSchedules().map { list -> list.map(MedicationScheduleEntity::toDomain) }

    override fun observeMedicationSchedulesForPet(petUuid: String): Flow<List<MedicationSchedule>> =
        careDao.observeMedicationSchedulesForPet(petUuid).map { list -> list.map(MedicationScheduleEntity::toDomain) }

    override fun observeAllPreventatives(): Flow<List<PreventativeRecord>> =
        careDao.observeAllPreventatives().map { list -> list.map(PreventativeRecordEntity::toDomain) }

    override fun observePreventativesForPet(petUuid: String): Flow<List<PreventativeRecord>> =
        careDao.observePreventativesForPet(petUuid).map { list -> list.map(PreventativeRecordEntity::toDomain) }

    override fun observeAllFoodProfiles(): Flow<List<FoodProfile>> =
        careDao.observeAllFoodProfiles().map { list -> list.map(FoodProfileEntity::toDomain) }

    override fun observeFoodProfilesForPet(petUuid: String): Flow<List<FoodProfile>> =
        careDao.observeFoodProfilesForPet(petUuid).map { list -> list.map(FoodProfileEntity::toDomain) }

    override fun observeAllFoodTransitions(): Flow<List<FoodTransition>> =
        careDao.observeAllFoodTransitions().map { list -> list.map(FoodTransitionEntity::toDomain) }

    override fun observeFoodTransitionsForPet(petUuid: String): Flow<List<FoodTransition>> =
        careDao.observeFoodTransitionsForPet(petUuid).map { list -> list.map(FoodTransitionEntity::toDomain) }

    override fun observeAllTaskActionLogs(): Flow<List<TaskActionLog>> =
        careDao.observeAllTaskActionLogs().map { list -> list.map(TaskActionLogEntity::toDomain) }

    override suspend fun saveEpisode(episode: TreatmentEpisode): TreatmentEpisode {
        val now = clock()
        val resolvedUuid = episode.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = careDao.getEpisodeById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (episode.createdAt > 0L) episode.createdAt else now
        val entity = episode.copy(
            uuid = resolvedUuid,
            title = episode.title.trim(),
            diagnosisNote = episode.diagnosisNote?.trim()?.takeIf { it.isNotEmpty() },
            startedAt = if (episode.startedAt > 0L) episode.startedAt else now,
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        careDao.upsertEpisode(entity)
        rescheduler.rescheduleAll()
        return entity.toDomain()
    }

    override suspend fun completeEpisode(uuid: String, status: EpisodeStatus) {
        val now = clock()
        careDao.updateEpisodeStatus(
            uuid = uuid,
            status = status,
            endedAt = now,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        careDao.setSchedulesActiveForEpisode(
            episodeUuid = uuid,
            isActive = false,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        rescheduler.rescheduleAll()
    }

    override suspend fun softDeleteEpisode(uuid: String) {
        val now = clock()
        careDao.softDeleteEpisode(uuid = uuid, updatedAt = now, syncStatus = SyncStatus.PENDING_UPLOAD)
        careDao.setSchedulesActiveForEpisode(
            episodeUuid = uuid,
            isActive = false,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        rescheduler.rescheduleAll()
    }

    override suspend fun saveMedicationSchedule(schedule: MedicationSchedule): MedicationSchedule {
        val now = clock()
        val resolvedUuid = schedule.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = careDao.getMedicationScheduleById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (schedule.createdAt > 0L) schedule.createdAt else now
        val entity = schedule.copy(
            uuid = resolvedUuid,
            medicationName = schedule.medicationName.trim(),
            dosageDisplay = schedule.dosageDisplay.trim(),
            instructions = schedule.instructions?.trim()?.takeIf { it.isNotEmpty() },
            timesOfDayMinutes = schedule.timesOfDayMinutes.distinct().sorted(),
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        careDao.upsertMedicationSchedule(entity)
        rescheduler.rescheduleAll()
        return entity.toDomain()
    }

    override suspend fun setMedicationScheduleActive(uuid: String, isActive: Boolean) {
        careDao.setScheduleActive(
            uuid = uuid,
            isActive = isActive,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        rescheduler.rescheduleAll()
    }

    override suspend fun softDeleteMedicationSchedule(uuid: String) {
        careDao.softDeleteMedicationSchedule(
            uuid = uuid,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        rescheduler.rescheduleAll()
    }

    override suspend fun savePreventative(record: PreventativeRecord): PreventativeRecord {
        val now = clock()
        val resolvedUuid = record.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = careDao.getPreventativeById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (record.createdAt > 0L) record.createdAt else now
        val entity = record.copy(
            uuid = resolvedUuid,
            title = record.title.trim(),
            brandOrVaccine = record.brandOrVaccine?.trim()?.takeIf { it.isNotEmpty() },
            batchNumber = record.batchNumber?.trim()?.takeIf { it.isNotEmpty() },
            note = record.note?.trim()?.takeIf { it.isNotEmpty() },
            administeredAt = if (record.administeredAt > 0L) record.administeredAt else now,
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        careDao.upsertPreventative(entity)
        rescheduler.rescheduleAll()
        return entity.toDomain()
    }

    override suspend fun softDeletePreventative(uuid: String) {
        careDao.softDeletePreventative(
            uuid = uuid,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        rescheduler.rescheduleAll()
    }

    override suspend fun saveFoodProfile(profile: FoodProfile): FoodProfile {
        val now = clock()
        val resolvedUuid = profile.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = careDao.getFoodProfileById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (profile.createdAt > 0L) profile.createdAt else now
        if (profile.isCurrent) {
            careDao.clearOtherCurrentFoodProfiles(
                petUuid = profile.petUuid,
                excludeUuid = resolvedUuid,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPLOAD
            )
        }
        val entity = profile.copy(
            uuid = resolvedUuid,
            brandName = profile.brandName.trim(),
            flavorOrType = profile.flavorOrType?.trim()?.takeIf { it.isNotEmpty() },
            feedingTimesMinutes = profile.feedingTimesMinutes.distinct().sorted(),
            forbiddenFoodsNote = profile.forbiddenFoodsNote?.trim()?.takeIf { it.isNotEmpty() },
            note = profile.note?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        careDao.upsertFoodProfile(entity)
        rescheduler.rescheduleAll()
        return entity.toDomain()
    }

    override suspend fun deductFoodGrams(uuid: String, amountGrams: Float) {
        val existing = careDao.getFoodProfileById(uuid) ?: return
        val current = existing.remainingGrams ?: return
        val updated = (current - amountGrams).coerceAtLeast(0f)
        careDao.updateFoodRemainingGrams(
            uuid = uuid,
            remainingGrams = updated,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        rescheduler.rescheduleAll()
    }

    override suspend fun softDeleteFoodProfile(uuid: String) {
        careDao.softDeleteFoodProfile(
            uuid = uuid,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        rescheduler.rescheduleAll()
    }

    override suspend fun saveFoodTransition(transition: FoodTransition): FoodTransition {
        val now = clock()
        val resolvedUuid = transition.uuid.ifBlank { UUID.randomUUID().toString() }
        val existing = careDao.getFoodTransitionById(resolvedUuid)
        val createdAt = existing?.createdAt ?: if (transition.createdAt > 0L) transition.createdAt else now
        if (transition.isActive) {
            careDao.deactivateOtherFoodTransitions(
                petUuid = transition.petUuid,
                excludeUuid = resolvedUuid,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPLOAD
            )
        }
        val entity = transition.copy(
            uuid = resolvedUuid,
            fromFoodName = transition.fromFoodName.trim(),
            toFoodName = transition.toFoodName.trim(),
            durationDays = transition.durationDays.coerceIn(4, 14),
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        ).toEntity()
        careDao.upsertFoodTransition(entity)
        rescheduler.rescheduleAll()
        return entity.toDomain()
    }

    override suspend fun finishFoodTransition(uuid: String) {
        careDao.finishFoodTransition(
            uuid = uuid,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        rescheduler.rescheduleAll()
    }

    override suspend fun softDeleteFoodTransition(uuid: String) {
        careDao.softDeleteFoodTransition(
            uuid = uuid,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        rescheduler.rescheduleAll()
    }

    override suspend fun markTaskCompleted(
        petUuid: String,
        occurrenceKey: String,
        sourceType: TaskSourceType,
        sourceUuid: String,
        scheduledAt: Long,
        note: String?
    ): TaskActionLog = saveTaskAction(
        petUuid = petUuid,
        occurrenceKey = occurrenceKey,
        sourceType = sourceType,
        sourceUuid = sourceUuid,
        scheduledAt = scheduledAt,
        status = TaskActionStatus.COMPLETED,
        snoozedUntil = null,
        skipReason = null,
        note = note
    )

    override suspend fun markTaskSnoozed(
        petUuid: String,
        occurrenceKey: String,
        sourceType: TaskSourceType,
        sourceUuid: String,
        scheduledAt: Long,
        snoozedUntil: Long
    ): TaskActionLog = saveTaskAction(
        petUuid = petUuid,
        occurrenceKey = occurrenceKey,
        sourceType = sourceType,
        sourceUuid = sourceUuid,
        scheduledAt = scheduledAt,
        status = TaskActionStatus.SNOOZED,
        snoozedUntil = snoozedUntil,
        skipReason = null,
        note = null
    )

    override suspend fun markTaskSkipped(
        petUuid: String,
        occurrenceKey: String,
        sourceType: TaskSourceType,
        sourceUuid: String,
        scheduledAt: Long,
        skipReason: SkipReason,
        note: String?
    ): TaskActionLog = saveTaskAction(
        petUuid = petUuid,
        occurrenceKey = occurrenceKey,
        sourceType = sourceType,
        sourceUuid = sourceUuid,
        scheduledAt = scheduledAt,
        status = TaskActionStatus.SKIPPED,
        snoozedUntil = null,
        skipReason = skipReason,
        note = note
    )

    override suspend fun undoTaskAction(occurrenceKey: String) {
        careDao.softDeleteTaskActionsByKey(
            occurrenceKey = occurrenceKey,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        rescheduler.rescheduleAll()
    }

    private suspend fun saveTaskAction(
        petUuid: String,
        occurrenceKey: String,
        sourceType: TaskSourceType,
        sourceUuid: String,
        scheduledAt: Long,
        status: TaskActionStatus,
        snoozedUntil: Long?,
        skipReason: SkipReason?,
        note: String?
    ): TaskActionLog {
        val now = clock()
        // Keep one active log row per occurrenceKey so repeated actions update cleanly
        val existing = careDao.getLatestTaskActionByKey(occurrenceKey)
        val uuid = existing?.uuid ?: UUID.randomUUID().toString()
        val createdAt = existing?.createdAt ?: now
        val entity = TaskActionLogEntity(
            uuid = uuid,
            petUuid = petUuid,
            occurrenceKey = occurrenceKey,
            sourceType = sourceType,
            sourceUuid = sourceUuid,
            scheduledAt = scheduledAt,
            status = status,
            actedAt = now,
            snoozedUntil = snoozedUntil,
            skipReason = skipReason,
            note = note?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = createdAt,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        careDao.upsertTaskActionLog(entity)
        rescheduler.rescheduleAll()
        return entity.toDomain()
    }
}
