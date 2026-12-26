package com.petpulse.tracker.core.database

import androidx.room.withTransaction
import com.petpulse.tracker.core.domain.care.FoodFeedingLogic
import com.petpulse.tracker.core.model.EpisodeStatus
import com.petpulse.tracker.core.model.FoodAmountUnit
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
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
    suspend fun finishTemporaryFood(tempFoodUuid: String)
    suspend fun recordFoodPortion(
        profile: FoodProfile,
        occurrenceKey: String,
        scheduledAt: Long,
        actualGrams: Float,
        portionFraction: Float?,
        isAutoLogged: Boolean = false,
        note: String? = null
    ): TaskActionLog
    suspend fun runFoodAutoMaintenance(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int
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
    private val clock: () -> Long = System::currentTimeMillis,
    private val database: PetPulseDatabase? = null
) : CareRepository {

    @Inject
    constructor(
        careDao: CareDao,
        rescheduler: ReminderRescheduler,
        database: PetPulseDatabase
    ) : this(
        careDao = careDao,
        rescheduler = rescheduler,
        clock = System::currentTimeMillis,
        database = database
    )

    private suspend fun <T> runInTx(block: suspend () -> T): T =
        if (database != null) database.withTransaction(block) else block()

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
        val entity = runInTx {
            if (profile.isCurrent) {
                // Only deactivate other foods of the same type so a temporary food pauses (never overwrites) the main food.
                careDao.clearOtherCurrentFoodProfilesOfType(
                    petUuid = profile.petUuid,
                    excludeUuid = resolvedUuid,
                    isTemporary = profile.isTemporary,
                    updatedAt = now,
                    syncStatus = SyncStatus.PENDING_UPLOAD
                )
            }
            val roundedDaily = FoodFeedingLogic.roundAmount(profile.dailyAmount, profile.amountUnit)
            val savedEntity = profile.copy(
                uuid = resolvedUuid,
                brandName = profile.brandName.trim(),
                flavorOrType = profile.flavorOrType?.trim()?.takeIf { it.isNotEmpty() },
                dailyAmount = roundedDaily,
                packWeightGrams = profile.packWeightGrams?.let { FoodFeedingLogic.roundGrams(it) },
                remainingGrams = profile.remainingGrams?.let { FoodFeedingLogic.roundGrams(it) },
                feedingTimesMinutes = profile.feedingTimesMinutes.distinct().sorted(),
                forbiddenFoodsNote = profile.forbiddenFoodsNote?.trim()?.takeIf { it.isNotEmpty() },
                note = profile.note?.trim()?.takeIf { it.isNotEmpty() },
                overridesFoodUuid = if (profile.isTemporary) profile.overridesFoodUuid else null,
                endDateEpochDay = if (profile.isTemporary) profile.endDateEpochDay else null,
                episodeUuid = if (profile.isTemporary) profile.episodeUuid else null,
                createdAt = createdAt,
                updatedAt = now,
                isDeleted = false,
                syncStatus = SyncStatus.PENDING_UPLOAD
            ).toEntity()
            careDao.upsertFoodProfile(savedEntity)
            savedEntity
        }
        rescheduler.rescheduleAll()
        return entity.toDomain()
    }

    override suspend fun deductFoodGrams(uuid: String, amountGrams: Float) {
        val existing = careDao.getFoodProfileById(uuid) ?: return
        val current = existing.remainingGrams ?: return
        val updated = FoodFeedingLogic.computeRemainingAfterAdjustment(
            currentRemainingGrams = current,
            previousDeductedGrams = 0f,
            newDeductedGrams = amountGrams
        )
        careDao.updateFoodRemainingGrams(
            uuid = uuid,
            remainingGrams = updated,
            updatedAt = clock(),
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        rescheduler.rescheduleAll()
    }

    override suspend fun finishTemporaryFood(tempFoodUuid: String) {
        val now = clock()
        runInTx {
            val temp = careDao.getFoodProfileById(tempFoodUuid) ?: return@runInTx
            careDao.upsertFoodProfile(
                temp.copy(
                    isCurrent = false,
                    updatedAt = now,
                    syncStatus = SyncStatus.PENDING_UPLOAD
                )
            )
            restoreMainFoodAfterTemp(temp, now)
        }
        rescheduler.rescheduleAll()
    }

    private suspend fun restoreMainFoodAfterTemp(temp: FoodProfileEntity, now: Long) {
        val mainTargetId = temp.overridesFoodUuid
        val target = if (!mainTargetId.isNullOrBlank()) {
            careDao.getFoodProfileById(mainTargetId)?.takeIf { !it.isDeleted && !it.isTemporary }
        } else {
            null
        } ?: careDao.observeFoodProfilesForPet(temp.petUuid).first()
            .filter { !it.isDeleted && !it.isTemporary }
            .maxByOrNull { it.updatedAt }
        if (target != null && !target.isCurrent) {
            careDao.upsertFoodProfile(
                target.copy(
                    isCurrent = true,
                    updatedAt = now,
                    syncStatus = SyncStatus.PENDING_UPLOAD
                )
            )
        }
    }

    override suspend fun recordFoodPortion(
        profile: FoodProfile,
        occurrenceKey: String,
        scheduledAt: Long,
        actualGrams: Float,
        portionFraction: Float?,
        isAutoLogged: Boolean,
        note: String?
    ): TaskActionLog {
        val now = clock()
        val cleanNewGrams = FoodFeedingLogic.roundAmount(actualGrams, profile.amountUnit)
        val entity = runInTx {
            val existingLog = careDao.getLatestTaskActionByKey(occurrenceKey)
            val previousDeducted = if (existingLog != null && !existingLog.isDeleted) {
                existingLog.actualAmountGrams ?: when {
                    existingLog.status == TaskActionStatus.COMPLETED -> {
                        if (occurrenceKey.startsWith("food_day:")) FoodFeedingLogic.roundGrams(profile.dailyAmount)
                        else FoodFeedingLogic.nominalFeedingGrams(profile)
                    }
                    else -> 0f
                }
            } else {
                0f
            }

            // Recalculate remainingGrams by delta only (never double deduct on edit)
            if (profile.amountUnit == FoodAmountUnit.GRAMS) {
                val freshProfile = careDao.getFoodProfileById(profile.uuid)
                val currentRemaining = freshProfile?.remainingGrams
                if (currentRemaining != null) {
                    val updatedRemaining = FoodFeedingLogic.computeRemainingAfterAdjustment(
                        currentRemainingGrams = currentRemaining,
                        previousDeductedGrams = previousDeducted,
                        newDeductedGrams = cleanNewGrams
                    )
                    careDao.updateFoodRemainingGrams(
                        uuid = profile.uuid,
                        remainingGrams = updatedRemaining,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING_UPLOAD
                    )
                }
            }

            val status = if (cleanNewGrams <= 0f && (portionFraction == null || portionFraction <= 0f)) {
                TaskActionStatus.SKIPPED
            } else {
                TaskActionStatus.COMPLETED
            }
            val skipReason = if (status == TaskActionStatus.SKIPPED) SkipReason.REFUSED_FOOD else null
            val uuid = existingLog?.uuid ?: UUID.randomUUID().toString()
            val createdAt = existingLog?.createdAt ?: now
            val savedEntity = TaskActionLogEntity(
                uuid = uuid,
                petUuid = profile.petUuid,
                occurrenceKey = occurrenceKey,
                sourceType = TaskSourceType.FOOD_FEEDING,
                sourceUuid = profile.uuid,
                scheduledAt = scheduledAt,
                status = status,
                actedAt = now,
                snoozedUntil = null,
                skipReason = skipReason,
                note = note?.trim()?.takeIf { it.isNotEmpty() },
                actualAmountGrams = cleanNewGrams,
                portionFraction = portionFraction,
                isAutoLogged = isAutoLogged,
                createdAt = createdAt,
                updatedAt = now,
                isDeleted = false,
                syncStatus = SyncStatus.PENDING_UPLOAD
            )
            careDao.upsertTaskActionLog(savedEntity)
            savedEntity
        }
        rescheduler.rescheduleAll()
        return entity.toDomain()
    }

    override suspend fun runFoodAutoMaintenance(nowMillis: Long, zoneId: ZoneId): Int {
        val todayEpochDay = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate().toEpochDay()
        val allFoods = careDao.observeAllFoodProfiles().first().map(FoodProfileEntity::toDomain)
        val allLogs = careDao.observeAllTaskActionLogs().first().map(TaskActionLogEntity::toDomain)
        var autoDeductedCount = 0

        val byPet = allFoods.groupBy { it.petUuid }
        byPet.forEach { (_, petFoods) ->
            val resolution = FoodFeedingLogic.resolveActiveFoodState(petFoods, todayEpochDay)

            // 1. Auto-deduct eligible past days of an expiring temporary food BEFORE ending it
            //    so yesterday's meal is never mistakenly deducted from the main food.
            val expiredTemp = resolution.expiredTemporaryFood
            val activeFood = if (expiredTemp != null) {
                val tempEligibleDays = FoodFeedingLogic.eligibleAutoDeductDays(
                    profile = expiredTemp,
                    isPaused = false,
                    nowMillis = nowMillis,
                    zoneId = zoneId,
                    existingLogs = allLogs
                ).filter { day -> expiredTemp.endDateEpochDay == null || day <= expiredTemp.endDateEpochDay }
                tempEligibleDays.forEach { dayEpochDay ->
                    val occKey = FoodFeedingLogic.dayOccurrenceKey(expiredTemp.uuid, dayEpochDay)
                    val scheduledAt = LocalDate.ofEpochDay(dayEpochDay)
                        .atTime(
                            (expiredTemp.feedingTimesMinutes.maxOrNull() ?: (20 * 60)) / 60,
                            (expiredTemp.feedingTimesMinutes.maxOrNull() ?: (20 * 60)) % 60
                        )
                        .atZone(zoneId)
                        .toInstant()
                        .toEpochMilli()
                    val dailyGrams = FoodFeedingLogic.roundGrams(expiredTemp.dailyAmount)
                    recordFoodPortion(
                        profile = expiredTemp,
                        occurrenceKey = occKey,
                        scheduledAt = scheduledAt,
                        actualGrams = dailyGrams,
                        portionFraction = 1f,
                        isAutoLogged = true,
                        note = "Автосписание"
                    )
                    autoDeductedCount++
                }
                finishTemporaryFood(expiredTemp.uuid)
                null
            } else {
                resolution.effectiveFood
            }

            // 2. Idempotent auto-deduction only for the effective active food (paused main is never deducted)
            if (activeFood == null) return@forEach
            val eligibleDays = FoodFeedingLogic.eligibleAutoDeductDays(
                profile = activeFood,
                isPaused = false,
                nowMillis = nowMillis,
                zoneId = zoneId,
                existingLogs = allLogs
            )
            eligibleDays.forEach { dayEpochDay ->
                val occKey = FoodFeedingLogic.dayOccurrenceKey(activeFood.uuid, dayEpochDay)
                val scheduledAt = LocalDate.ofEpochDay(dayEpochDay)
                    .atTime(
                        (activeFood.feedingTimesMinutes.maxOrNull() ?: (20 * 60)) / 60,
                        (activeFood.feedingTimesMinutes.maxOrNull() ?: (20 * 60)) % 60
                    )
                    .atZone(zoneId)
                    .toInstant()
                    .toEpochMilli()
                val dailyGrams = FoodFeedingLogic.roundGrams(activeFood.dailyAmount)
                recordFoodPortion(
                    profile = activeFood,
                    occurrenceKey = occKey,
                    scheduledAt = scheduledAt,
                    actualGrams = dailyGrams,
                    portionFraction = 1f,
                    isAutoLogged = true,
                    note = "Автосписание"
                )
                autoDeductedCount++
            }
        }
        return autoDeductedCount
    }

    override suspend fun softDeleteFoodProfile(uuid: String) {
        val now = clock()
        runInTx {
            val target = careDao.getFoodProfileById(uuid)
            careDao.softDeleteFoodProfile(
                uuid = uuid,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPLOAD
            )
            if (target != null && target.isTemporary && target.isCurrent) {
                restoreMainFoodAfterTemp(target, now)
            }
        }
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
    ): TaskActionLog {
        if (sourceType == TaskSourceType.FOOD_FEEDING) {
            val profile = careDao.getFoodProfileById(sourceUuid)?.toDomain()
            if (profile != null && !profile.isDeleted) {
                val nominal = if (occurrenceKey.startsWith("food_day:")) {
                    FoodFeedingLogic.roundAmount(profile.dailyAmount, profile.amountUnit)
                } else {
                    val count = profile.feedingTimesMinutes.distinct().size.takeIf { it > 0 }
                        ?: profile.feedingsPerDay.coerceAtLeast(1)
                    FoodFeedingLogic.roundAmount(profile.dailyAmount / count.toFloat(), profile.amountUnit)
                }
                return recordFoodPortion(
                    profile = profile,
                    occurrenceKey = occurrenceKey,
                    scheduledAt = scheduledAt,
                    actualGrams = nominal,
                    portionFraction = 1f,
                    isAutoLogged = false,
                    note = note
                )
            }
        }
        return saveTaskAction(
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
    }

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
        val now = clock()
        runInTx {
            val existing = careDao.getLatestTaskActionByKey(occurrenceKey)
            if (existing != null && !existing.isDeleted && existing.sourceType == TaskSourceType.FOOD_FEEDING) {
                refundFoodStockIfNeeded(existing, now)
            }
            careDao.softDeleteTaskActionsByKey(
                occurrenceKey = occurrenceKey,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPLOAD
            )
        }
        rescheduler.rescheduleAll()
    }

    private suspend fun refundFoodStockIfNeeded(existing: TaskActionLogEntity, now: Long) {
        val deducted = existing.actualAmountGrams ?: return
        if (!deducted.isFinite() || deducted <= 0f) return
        val profile = careDao.getFoodProfileById(existing.sourceUuid) ?: return
        if (profile.amountUnit != FoodAmountUnit.GRAMS) return
        val currentRemaining = profile.remainingGrams ?: return
        val restored = FoodFeedingLogic.computeRemainingAfterAdjustment(
            currentRemainingGrams = currentRemaining,
            previousDeductedGrams = deducted,
            newDeductedGrams = 0f
        )
        careDao.updateFoodRemainingGrams(
            uuid = profile.uuid,
            remainingGrams = restored,
            updatedAt = now,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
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
        val entity = runInTx {
            // Keep one active log row per occurrenceKey so repeated actions update cleanly
            val existing = careDao.getLatestTaskActionByKey(occurrenceKey)
            if (existing != null &&
                !existing.isDeleted &&
                existing.sourceType == TaskSourceType.FOOD_FEEDING &&
                status != TaskActionStatus.COMPLETED
            ) {
                refundFoodStockIfNeeded(existing, now)
            }
            val uuid = existing?.uuid ?: UUID.randomUUID().toString()
            val createdAt = existing?.createdAt ?: now
            val preserveFoodFields = existing != null &&
                existing.sourceType == TaskSourceType.FOOD_FEEDING &&
                status == TaskActionStatus.COMPLETED
            val savedEntity = TaskActionLogEntity(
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
                actualAmountGrams = if (preserveFoodFields) existing?.actualAmountGrams else if (sourceType == TaskSourceType.FOOD_FEEDING && status == TaskActionStatus.SKIPPED) 0f else null,
                portionFraction = if (preserveFoodFields) existing?.portionFraction else if (sourceType == TaskSourceType.FOOD_FEEDING && status == TaskActionStatus.SKIPPED) 0f else null,
                isAutoLogged = if (preserveFoodFields) (existing?.isAutoLogged ?: false) else false,
                createdAt = createdAt,
                updatedAt = now,
                isDeleted = false,
                syncStatus = SyncStatus.PENDING_UPLOAD
            )
            careDao.upsertTaskActionLog(savedEntity)
            savedEntity
        }
        rescheduler.rescheduleAll()
        return entity.toDomain()
    }
}
