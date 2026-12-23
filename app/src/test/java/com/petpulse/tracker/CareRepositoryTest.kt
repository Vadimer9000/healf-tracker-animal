package com.petpulse.tracker

import com.petpulse.tracker.core.database.CareDao
import com.petpulse.tracker.core.database.CareRepositoryImpl
import com.petpulse.tracker.core.database.FoodProfileEntity
import com.petpulse.tracker.core.database.FoodTransitionEntity
import com.petpulse.tracker.core.database.MedicationScheduleEntity
import com.petpulse.tracker.core.database.PreventativeRecordEntity
import com.petpulse.tracker.core.database.ReminderRescheduler
import com.petpulse.tracker.core.database.TaskActionLogEntity
import com.petpulse.tracker.core.database.TreatmentEpisodeEntity
import com.petpulse.tracker.core.model.EpisodeStatus
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.TaskSourceType
import com.petpulse.tracker.core.model.TreatmentEpisode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeCareDao : CareDao {
    private val episodes = MutableStateFlow<LinkedHashMap<String, TreatmentEpisodeEntity>>(linkedMapOf())
    private val schedules = MutableStateFlow<LinkedHashMap<String, MedicationScheduleEntity>>(linkedMapOf())
    private val preventatives = MutableStateFlow<LinkedHashMap<String, PreventativeRecordEntity>>(linkedMapOf())
    private val foods = MutableStateFlow<LinkedHashMap<String, FoodProfileEntity>>(linkedMapOf())
    private val transitions = MutableStateFlow<LinkedHashMap<String, FoodTransitionEntity>>(linkedMapOf())
    private val taskLogs = MutableStateFlow<LinkedHashMap<String, TaskActionLogEntity>>(linkedMapOf())

    fun rawEpisode(uuid: String) = episodes.value[uuid]
    fun rawSchedule(uuid: String) = schedules.value[uuid]
    fun rawTaskLogs() = taskLogs.value.values.toList()

    override fun observeAllEpisodes(): Flow<List<TreatmentEpisodeEntity>> =
        episodes.map { m -> m.values.filter { !it.isDeleted } }

    override fun observeEpisodesForPet(petUuid: String): Flow<List<TreatmentEpisodeEntity>> =
        episodes.map { m -> m.values.filter { it.petUuid == petUuid && !it.isDeleted } }

    override suspend fun getEpisodeById(uuid: String) = episodes.value[uuid]
    override suspend fun getAllEpisodesIncludingDeleted() = episodes.value.values.toList()
    override suspend fun upsertEpisode(entity: TreatmentEpisodeEntity) {
        episodes.value = LinkedHashMap(episodes.value).apply { put(entity.uuid, entity) }
    }

    override suspend fun upsertEpisodes(entities: List<TreatmentEpisodeEntity>) {
        episodes.value = LinkedHashMap(episodes.value).apply { entities.forEach { put(it.uuid, it) } }
    }

    override suspend fun updateEpisodeStatus(uuid: String, status: EpisodeStatus, endedAt: Long?, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = episodes.value[uuid] ?: return
        upsertEpisode(cur.copy(status = status, endedAt = endedAt, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun softDeleteEpisode(uuid: String, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = episodes.value[uuid] ?: return
        upsertEpisode(cur.copy(isDeleted = true, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun deleteAllEpisodes() {
        episodes.value = linkedMapOf()
    }

    override fun observeAllMedicationSchedules(): Flow<List<MedicationScheduleEntity>> =
        schedules.map { m -> m.values.filter { !it.isDeleted } }

    override fun observeMedicationSchedulesForPet(petUuid: String): Flow<List<MedicationScheduleEntity>> =
        schedules.map { m -> m.values.filter { it.petUuid == petUuid && !it.isDeleted } }

    override suspend fun getActiveMedicationSchedules() = schedules.value.values.filter { !it.isDeleted && it.isActive }
    override suspend fun getMedicationScheduleById(uuid: String) = schedules.value[uuid]
    override suspend fun getAllMedicationSchedulesIncludingDeleted() = schedules.value.values.toList()
    override suspend fun upsertMedicationSchedule(entity: MedicationScheduleEntity) {
        schedules.value = LinkedHashMap(schedules.value).apply { put(entity.uuid, entity) }
    }

    override suspend fun upsertMedicationSchedules(entities: List<MedicationScheduleEntity>) {
        schedules.value = LinkedHashMap(schedules.value).apply { entities.forEach { put(it.uuid, it) } }
    }

    override suspend fun setSchedulesActiveForEpisode(episodeUuid: String, isActive: Boolean, updatedAt: Long, syncStatus: SyncStatus) {
        val next = LinkedHashMap(schedules.value)
        next.values.filter { it.episodeUuid == episodeUuid && !it.isDeleted }.forEach { s ->
            next[s.uuid] = s.copy(isActive = isActive, updatedAt = updatedAt, syncStatus = syncStatus)
        }
        schedules.value = next
    }

    override suspend fun setScheduleActive(uuid: String, isActive: Boolean, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = schedules.value[uuid] ?: return
        upsertMedicationSchedule(cur.copy(isActive = isActive, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun softDeleteMedicationSchedule(uuid: String, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = schedules.value[uuid] ?: return
        upsertMedicationSchedule(cur.copy(isDeleted = true, isActive = false, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun deleteAllMedicationSchedules() {
        schedules.value = linkedMapOf()
    }

    override fun observeAllPreventatives(): Flow<List<PreventativeRecordEntity>> =
        preventatives.map { m -> m.values.filter { !it.isDeleted } }

    override fun observePreventativesForPet(petUuid: String): Flow<List<PreventativeRecordEntity>> =
        preventatives.map { m -> m.values.filter { it.petUuid == petUuid && !it.isDeleted } }

    override suspend fun getAllPreventatives() = preventatives.value.values.filter { !it.isDeleted }
    override suspend fun getPreventativeById(uuid: String) = preventatives.value[uuid]
    override suspend fun getAllPreventativesIncludingDeleted() = preventatives.value.values.toList()
    override suspend fun upsertPreventative(entity: PreventativeRecordEntity) {
        preventatives.value = LinkedHashMap(preventatives.value).apply { put(entity.uuid, entity) }
    }

    override suspend fun upsertPreventatives(entities: List<PreventativeRecordEntity>) {
        preventatives.value = LinkedHashMap(preventatives.value).apply { entities.forEach { put(it.uuid, it) } }
    }

    override suspend fun softDeletePreventative(uuid: String, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = preventatives.value[uuid] ?: return
        upsertPreventative(cur.copy(isDeleted = true, updatedAt = updatedAt, syncStatus = syncStatus))
    }

    override suspend fun deleteAllPreventatives() {
        preventatives.value = linkedMapOf()
    }

    override fun observeAllFoodProfiles(): Flow<List<FoodProfileEntity>> =
        foods.map { m -> m.values.filter { !it.isDeleted } }

    override fun observeFoodProfilesForPet(petUuid: String): Flow<List<FoodProfileEntity>> =
        foods.map { m -> m.values.filter { it.petUuid == petUuid && !it.isDeleted } }

    override suspend fun getCurrentFoodProfiles() = foods.value.values.filter { !it.isDeleted && it.isCurrent }
    override suspend fun getFoodProfileById(uuid: String) = foods.value[uuid]
    override suspend fun getAllFoodProfilesIncludingDeleted() = foods.value.values.toList()
    override suspend fun upsertFoodProfile(entity: FoodProfileEntity) {
        foods.value = LinkedHashMap(foods.value).apply { put(entity.uuid, entity) }
    }

    override suspend fun upsertFoodProfiles(entities: List<FoodProfileEntity>) {
        foods.value = LinkedHashMap(foods.value).apply { entities.forEach { put(it.uuid, it) } }
    }

    override suspend fun clearOtherCurrentFoodProfilesOfType(
        petUuid: String,
        excludeUuid: String,
        isTemporary: Boolean,
        updatedAt: Long,
        syncStatus: SyncStatus
    ) {
        val next = LinkedHashMap(foods.value)
        next.values
            .filter { it.petUuid == petUuid && it.uuid != excludeUuid && it.isTemporary == isTemporary && it.isCurrent && !it.isDeleted }
            .forEach { f -> next[f.uuid] = f.copy(isCurrent = false, updatedAt = updatedAt, syncStatus = syncStatus) }
        foods.value = next
    }

    override suspend fun clearOtherCurrentFoodProfiles(petUuid: String, excludeUuid: String, updatedAt: Long, syncStatus: SyncStatus) = Unit
    override suspend fun updateFoodRemainingGrams(uuid: String, remainingGrams: Float, updatedAt: Long, syncStatus: SyncStatus) {
        val cur = foods.value[uuid] ?: return
        upsertFoodProfile(cur.copy(remainingGrams = remainingGrams, updatedAt = updatedAt, syncStatus = syncStatus))
    }
    override suspend fun softDeleteFoodProfile(uuid: String, updatedAt: Long, syncStatus: SyncStatus) = Unit
    override suspend fun deleteAllFoodProfiles() {
        foods.value = linkedMapOf()
    }

    override fun observeAllFoodTransitions(): Flow<List<FoodTransitionEntity>> =
        transitions.map { m -> m.values.filter { !it.isDeleted } }

    override fun observeFoodTransitionsForPet(petUuid: String): Flow<List<FoodTransitionEntity>> =
        transitions.map { m -> m.values.filter { it.petUuid == petUuid && !it.isDeleted } }

    override suspend fun getActiveFoodTransitions() = transitions.value.values.filter { !it.isDeleted && it.isActive }
    override suspend fun getFoodTransitionById(uuid: String) = transitions.value[uuid]
    override suspend fun getAllFoodTransitionsIncludingDeleted() = transitions.value.values.toList()
    override suspend fun upsertFoodTransition(entity: FoodTransitionEntity) {
        transitions.value = LinkedHashMap(transitions.value).apply { put(entity.uuid, entity) }
    }

    override suspend fun upsertFoodTransitions(entities: List<FoodTransitionEntity>) {
        transitions.value = LinkedHashMap(transitions.value).apply { entities.forEach { put(it.uuid, it) } }
    }

    override suspend fun deactivateOtherFoodTransitions(petUuid: String, excludeUuid: String, updatedAt: Long, syncStatus: SyncStatus) = Unit
    override suspend fun finishFoodTransition(uuid: String, updatedAt: Long, syncStatus: SyncStatus) = Unit
    override suspend fun softDeleteFoodTransition(uuid: String, updatedAt: Long, syncStatus: SyncStatus) = Unit
    override suspend fun deleteAllFoodTransitions() {
        transitions.value = linkedMapOf()
    }

    override fun observeAllTaskActionLogs(): Flow<List<TaskActionLogEntity>> =
        taskLogs.map { m -> m.values.filter { !it.isDeleted } }

    override suspend fun getTaskActionLogsSince(sinceMillis: Long) =
        taskLogs.value.values.filter { !it.isDeleted && it.scheduledAt >= sinceMillis }

    override suspend fun getLatestTaskActionByKey(occurrenceKey: String) =
        taskLogs.value.values.filter { it.occurrenceKey == occurrenceKey && !it.isDeleted }
            .maxByOrNull { it.actedAt }

    override suspend fun getAllTaskActionLogsIncludingDeleted() = taskLogs.value.values.toList()
    override suspend fun upsertTaskActionLog(entity: TaskActionLogEntity) {
        taskLogs.value = LinkedHashMap(taskLogs.value).apply { put(entity.uuid, entity) }
    }

    override suspend fun upsertTaskActionLogs(entities: List<TaskActionLogEntity>) {
        taskLogs.value = LinkedHashMap(taskLogs.value).apply { entities.forEach { put(it.uuid, it) } }
    }

    override suspend fun softDeleteTaskActionsByKey(occurrenceKey: String, updatedAt: Long, syncStatus: SyncStatus) {
        val next = LinkedHashMap(taskLogs.value)
        next.values.filter { it.occurrenceKey == occurrenceKey && !it.isDeleted }.forEach { log ->
            next[log.uuid] = log.copy(isDeleted = true, updatedAt = updatedAt, syncStatus = syncStatus)
        }
        taskLogs.value = next
    }

    override suspend fun deleteAllTaskActionLogs() {
        taskLogs.value = linkedMapOf()
    }

    override suspend fun getPendingEpisodes(): List<TreatmentEpisodeEntity> =
        episodes.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markEpisodesSynced(uuids: List<String>) {
        val next = LinkedHashMap(episodes.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        episodes.value = next
    }

    override suspend fun getPendingMedicationSchedules(): List<MedicationScheduleEntity> =
        schedules.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markMedicationSchedulesSynced(uuids: List<String>) {
        val next = LinkedHashMap(schedules.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        schedules.value = next
    }

    override suspend fun getPendingPreventatives(): List<PreventativeRecordEntity> =
        preventatives.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markPreventativesSynced(uuids: List<String>) {
        val next = LinkedHashMap(preventatives.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        preventatives.value = next
    }

    override suspend fun getPendingFoodProfiles(): List<FoodProfileEntity> =
        foods.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markFoodProfilesSynced(uuids: List<String>) {
        val next = LinkedHashMap(foods.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        foods.value = next
    }

    override suspend fun getPendingFoodTransitions(): List<FoodTransitionEntity> =
        transitions.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markFoodTransitionsSynced(uuids: List<String>) {
        val next = LinkedHashMap(transitions.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        transitions.value = next
    }

    override suspend fun getPendingTaskActionLogs(): List<TaskActionLogEntity> =
        taskLogs.value.values.filter { it.syncStatus == SyncStatus.PENDING_UPLOAD }

    override suspend fun markTaskActionLogsSynced(uuids: List<String>) {
        val next = LinkedHashMap(taskLogs.value)
        uuids.forEach { id -> next[id]?.let { next[id] = it.copy(syncStatus = SyncStatus.SYNCED) } }
        taskLogs.value = next
    }

    override suspend fun getTaskActionLogById(uuid: String): TaskActionLogEntity? = taskLogs.value[uuid]
}

class CareRepositoryTest {

    @Test
    fun saveEpisodeAndMedicationSetsPendingUploadAndReschedules() = runTest {
        var rescheduleCount = 0
        val dao = FakeCareDao()
        val repo = CareRepositoryImpl(
            careDao = dao,
            rescheduler = ReminderRescheduler { rescheduleCount += 1 },
            clock = { 10_000L }
        )

        val ep = repo.saveEpisode(
            TreatmentEpisode(
                uuid = "ep-1",
                petUuid = "pet-1",
                title = "Отит",
                startedAt = 10_000L
            )
        )
        assertEquals(SyncStatus.PENDING_UPLOAD, ep.syncStatus)
        assertEquals(1, rescheduleCount)

        val med = repo.saveMedicationSchedule(
            MedicationSchedule(
                uuid = "med-1",
                petUuid = "pet-1",
                episodeUuid = "ep-1",
                medicationName = "Байтрил",
                dosageDisplay = "0.05 мл",
                dosageValue = 0.05f,
                dosageUnitName = "мл",
                timesOfDayMinutes = listOf(1260, 540),
                startDateEpochDay = 20_000L
            )
        )
        assertEquals(SyncStatus.PENDING_UPLOAD, med.syncStatus)
        assertEquals(listOf(540, 1260), med.timesOfDayMinutes)
        assertEquals(2, rescheduleCount)

        repo.softDeleteEpisode("ep-1")
        assertTrue(dao.rawEpisode("ep-1")!!.isDeleted)
        assertFalse(dao.rawSchedule("med-1")!!.isActive)
        assertEquals(3, rescheduleCount)
    }

    @Test
    fun markTaskCompletedAndUndoSoftDeletesLogAndReschedules() = runTest {
        var rescheduleCount = 0
        val dao = FakeCareDao()
        val repo = CareRepositoryImpl(
            careDao = dao,
            rescheduler = ReminderRescheduler { rescheduleCount += 1 },
            clock = { 5_000L }
        )

        repo.markTaskCompleted(
            petUuid = "pet-1",
            occurrenceKey = "med-1_20000_540",
            sourceType = TaskSourceType.MEDICATION,
            sourceUuid = "med-1",
            scheduledAt = 4_000L
        )
        assertEquals(1, repo.observeAllTaskActionLogs().first().size)
        assertEquals(1, rescheduleCount)

        repo.undoTaskAction("med-1_20000_540")
        assertTrue(repo.observeAllTaskActionLogs().first().isEmpty())
        assertTrue(dao.rawTaskLogs().single().isDeleted)
        assertEquals(2, rescheduleCount)
    }

    @Test
    fun temporaryFoodPreservesMainAndAutoMaintenanceIsIdempotent() = runTest {
        val zone = java.time.ZoneId.of("UTC")
        val baseDay = java.time.LocalDate.of(2026, 12, 20).toEpochDay()
        val startMillis = java.time.LocalDate.ofEpochDay(baseDay - 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val nowMillis = java.time.LocalDate.ofEpochDay(baseDay).atTime(22, 0).atZone(zone).toInstant().toEpochMilli()
        var currentClock = startMillis

        val dao = FakeCareDao()
        val repo = CareRepositoryImpl(
            careDao = dao,
            rescheduler = ReminderRescheduler {},
            clock = { currentClock }
        )

        val main = repo.saveFoodProfile(
            com.petpulse.tracker.core.model.FoodProfile(
                uuid = "main-1",
                petUuid = "pet-1",
                brandName = "MainBrand",
                dailyAmount = 210f,
                amountUnit = com.petpulse.tracker.core.model.FoodAmountUnit.GRAMS,
                feedingTimesMinutes = listOf(8 * 60, 20 * 60),
                isCurrent = true,
                packWeightGrams = 2000f,
                remainingGrams = 1000f,
                isTemporary = false,
                autoDeductEnabled = true
            )
        )

        currentClock = nowMillis
        val temp = repo.saveFoodProfile(
            com.petpulse.tracker.core.model.FoodProfile(
                uuid = "temp-1",
                petUuid = "pet-1",
                brandName = "Gastro",
                dailyAmount = 180f,
                amountUnit = com.petpulse.tracker.core.model.FoodAmountUnit.GRAMS,
                feedingTimesMinutes = listOf(8 * 60, 20 * 60),
                isCurrent = true,
                packWeightGrams = 1000f,
                remainingGrams = 1000f,
                isTemporary = true,
                overridesFoodUuid = main.uuid,
                autoDeductEnabled = true
            )
        )

        // Main food remains isCurrent=true (paused, NOT overwritten)
        assertTrue(dao.getFoodProfileById(main.uuid)!!.isCurrent)

        // Finish temporary food -> only main remains active
        repo.finishTemporaryFood(temp.uuid)
        assertFalse(dao.getFoodProfileById(temp.uuid)!!.isCurrent)
        assertTrue(dao.getFoodProfileById(main.uuid)!!.isCurrent)

        // First auto-maintenance deducts baseDay-1 and baseDay (2 * 210 = 420 g -> 580 g remaining)
        val firstRun = repo.runFoodAutoMaintenance(nowMillis = nowMillis, zoneId = zone)
        assertEquals(2, firstRun)
        assertEquals(580f, dao.getFoodProfileById(main.uuid)!!.remainingGrams!!, 0.001f)

        // Second auto-maintenance is strictly idempotent (0 new deductions)
        val secondRun = repo.runFoodAutoMaintenance(nowMillis = nowMillis, zoneId = zone)
        assertEquals(0, secondRun)
        assertEquals(580f, dao.getFoodProfileById(main.uuid)!!.remainingGrams!!, 0.001f)

        // Correcting yesterday from 1.0 (210 g) to 1/3 (70 g) restores 140 g -> 720 g
        repo.recordFoodPortion(
            profile = main,
            occurrenceKey = com.petpulse.tracker.core.domain.care.FoodFeedingLogic.dayOccurrenceKey(main.uuid, baseDay - 1),
            scheduledAt = startMillis,
            actualGrams = 70f,
            portionFraction = 1f / 3f,
            isAutoLogged = false
        )
        assertEquals(720f, dao.getFoodProfileById(main.uuid)!!.remainingGrams!!, 0.001f)
    }
}
