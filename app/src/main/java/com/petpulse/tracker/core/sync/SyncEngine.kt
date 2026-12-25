package com.petpulse.tracker.core.sync

import android.content.Context
import androidx.room.withTransaction
import com.petpulse.tracker.core.database.AiChatDao
import com.petpulse.tracker.core.database.CareDao
import com.petpulse.tracker.core.database.ClinicDao
import com.petpulse.tracker.core.database.CustomMetricDao
import com.petpulse.tracker.core.database.PetDao
import com.petpulse.tracker.core.database.PetPulseDatabase
import com.petpulse.tracker.core.database.ReminderRescheduler
import com.petpulse.tracker.core.database.SyncAndAiDao
import com.petpulse.tracker.core.database.SyncedFileMappingEntity
import com.petpulse.tracker.core.database.VitalsDao
import com.petpulse.tracker.core.database.toDomain
import com.petpulse.tracker.core.database.toEntity
import com.petpulse.tracker.core.model.AiChangeLogEntry
import com.petpulse.tracker.core.model.AiChatMessage
import com.petpulse.tracker.core.model.AiChatThread
import com.petpulse.tracker.core.model.BreathingRecord
import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.CustomMetricRecord
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodTransition
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.SymptomLog
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.TaskActionLog
import com.petpulse.tracker.core.model.TemperatureRecord
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.model.WeightRecord
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.network.api.ApiJson
import com.petpulse.tracker.core.network.api.ApiResult
import com.petpulse.tracker.core.network.api.PetPulseApiClient
import com.petpulse.tracker.core.network.api.SyncChangeItemDto
import com.petpulse.tracker.core.network.api.SyncRequestDto
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SyncOutcome {
    data class Success(
        val pushedCount: Int,
        val pulledCount: Int,
        val serverTime: Long
    ) : SyncOutcome

    data class Skipped(val reason: String) : SyncOutcome
    data class PremiumRequired(val message: String) : SyncOutcome
    data class Error(val message: String, val isTokenRevoked: Boolean = false) : SyncOutcome
}

@Singleton
class SyncEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: PetPulseDatabase,
    private val petDao: PetDao,
    private val vitalsDao: VitalsDao,
    private val careDao: CareDao,
    private val clinicDao: ClinicDao,
    private val aiChatDao: AiChatDao,
    private val customMetricDao: CustomMetricDao,
    private val syncAndAiDao: SyncAndAiDao,
    private val sessionStore: AccountSessionStore,
    private val apiClient: PetPulseApiClient,
    private val rescheduler: ReminderRescheduler
) {
    private val syncMutex = Mutex()

    suspend fun syncNow(): SyncOutcome = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val session = sessionStore.current()
            if (!session.hasValidServerUrl) {
                return@withContext SyncOutcome.Skipped("Адрес сервера не задан")
            }
            if (!session.isAuthenticated) {
                return@withContext SyncOutcome.Skipped("Пользователь не авторизован")
            }
            if (!session.isPremium) {
                return@withContext SyncOutcome.PremiumRequired("Синхронизация доступна в Premium")
            }

            // 1. Collect all PENDING_UPLOAD changes across 17 tables & upload unmapped/changed files
            val outgoing = collectPendingChanges()
            val pendingUuidsByType = HashMap<String, MutableList<String>>()
            val sentUpdatedAtByKey = HashMap<Pair<String, String>, Long>(outgoing.size)
            outgoing.forEach { item ->
                pendingUuidsByType.getOrPut(item.entityType) { mutableListOf() }.add(item.uuid)
                sentUpdatedAtByKey[item.entityType to item.uuid] = item.updatedAt
            }

            // 2. Push in chunks (max 500 per request; backend allows up to 2000)
            var currentCursor = session.lastSyncServerTs
            val allAcceptedUuids = HashSet<String>()
            val allIncoming = ArrayList<SyncChangeItemDto>()
            val chunks = if (outgoing.isEmpty()) listOf(emptyList()) else outgoing.chunked(SYNC_CHUNK_SIZE)
            var latestServerTime = currentCursor

            for (chunk in chunks) {
                when (val result = apiClient.sync(SyncRequestDto(sinceServerTs = currentCursor, changes = chunk))) {
                    is ApiResult.Success -> {
                        val response = result.data
                        latestServerTime = maxOf(latestServerTime, response.serverTime)
                        currentCursor = response.serverTime
                        allAcceptedUuids.addAll(response.acceptedUuids)
                        allIncoming.addAll(response.changes)
                    }

                    is ApiResult.Error -> {
                        if (result.isPremiumRequired) {
                            sessionStore.setPremiumDenied()
                            return@withContext SyncOutcome.PremiumRequired(result.message)
                        }
                        return@withContext SyncOutcome.Error(
                            message = result.message,
                            isTokenRevoked = result.isTokenRevoked
                        )
                    }
                }
            }

            // 3. Mark accepted outgoing rows as SYNCED (only if not edited locally while request was in-flight)
            if (allAcceptedUuids.isNotEmpty()) {
                database.withTransaction {
                    markAcceptedSynced(pendingUuidsByType, allAcceptedUuids, sentUpdatedAtByKey)
                }
            }

            // 4. Download missing remote files referenced by incoming changes
            val resolvedIncoming = allIncoming.map { change ->
                val resolvedPayload = SyncPayloadHelper.transformFileFields(
                    entityType = change.entityType,
                    payload = change.payload
                ) { rawValue ->
                    resolveIncomingFileRef(change.entityType, rawValue)
                }
                change.copy(payload = resolvedPayload)
            }

            // 5. Apply incoming changes with LWW inside a Room transaction
            val affectedPetUuids = HashSet<String>()
            var appliedCount = 0
            if (resolvedIncoming.isNotEmpty()) {
                database.withTransaction {
                    for (change in resolvedIncoming) {
                        val applied = applyIncomingChange(change)
                        if (applied) {
                            appliedCount++
                            if (change.entityType == SyncPayloadHelper.ENTITY_WEIGHT_RECORDS ||
                                change.entityType == SyncPayloadHelper.ENTITY_TEMPERATURE_RECORDS
                            ) {
                                SyncPayloadHelper.extractPayloadString(change.payload, "petUuid")
                                    ?.let { affectedPetUuids.add(it) }
                            }
                        }
                    }
                }
            }

            // 6. Recalculate cached latest weight/temp for affected pets without bumping syncStatus
            for (petUuid in affectedPetUuids) {
                val latestWeight = vitalsDao.getLatestWeightForPet(petUuid)?.weightGrams
                val latestTemp = vitalsDao.getLatestTemperatureForPet(petUuid)?.tempCelsius
                petDao.updateLatestVitalsLocalOnly(
                    petUuid = petUuid,
                    weightGrams = latestWeight,
                    tempCelsius = latestTemp
                )
            }

            // 7. Reschedule reminders if care data changed
            if (resolvedIncoming.any { it.entityType in CARE_ENTITY_TYPES }) {
                rescheduler.rescheduleAll()
            }

            // 8. Persist new cursor
            val finalServerTs = if (latestServerTime > 0L) latestServerTime else System.currentTimeMillis()
            sessionStore.updateSyncCursor(serverTs = finalServerTs, localSyncedAt = System.currentTimeMillis())

            SyncOutcome.Success(
                pushedCount = allAcceptedUuids.size,
                pulledCount = appliedCount,
                serverTime = finalServerTs
            )
        }
    }

    private suspend fun collectPendingChanges(): List<SyncChangeItemDto> {
        val result = ArrayList<SyncChangeItemDto>()

        petDao.getPendingPets().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_PETS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), Pet.serializer())?.let(result::add)
        }
        vitalsDao.getPendingWeights().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_WEIGHT_RECORDS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), WeightRecord.serializer())?.let(result::add)
        }
        vitalsDao.getPendingTemperatures().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_TEMPERATURE_RECORDS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), TemperatureRecord.serializer())?.let(result::add)
        }
        vitalsDao.getPendingBreathings().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_BREATHING_RECORDS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), BreathingRecord.serializer())?.let(result::add)
        }
        vitalsDao.getPendingSymptoms().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_SYMPTOM_LOGS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), SymptomLog.serializer())?.let(result::add)
        }
        careDao.getPendingEpisodes().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_TREATMENT_EPISODES, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), TreatmentEpisode.serializer())?.let(result::add)
        }
        careDao.getPendingMedicationSchedules().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_MEDICATION_SCHEDULES, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), MedicationSchedule.serializer())?.let(result::add)
        }
        careDao.getPendingPreventatives().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_PREVENTATIVE_RECORDS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), PreventativeRecord.serializer())?.let(result::add)
        }
        careDao.getPendingFoodProfiles().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_FOOD_PROFILES, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), FoodProfile.serializer())?.let(result::add)
        }
        careDao.getPendingFoodTransitions().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_FOOD_TRANSITIONS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), FoodTransition.serializer())?.let(result::add)
        }
        careDao.getPendingTaskActionLogs().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_TASK_ACTION_LOGS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), TaskActionLog.serializer())?.let(result::add)
        }
        clinicDao.getPendingClinics().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_VET_CLINICS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), VetClinic.serializer())?.let(result::add)
        }
        clinicDao.getPendingDoctors().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_VET_DOCTORS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), VetDoctor.serializer())?.let(result::add)
        }
        clinicDao.getPendingVisits().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_VET_VISITS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), VetVisit.serializer())?.let(result::add)
        }
        aiChatDao.getPendingThreads().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_AI_CHAT_THREADS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), AiChatThread.serializer())?.let(result::add)
        }
        aiChatDao.getPendingMessages().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_AI_CHAT_MESSAGES, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), AiChatMessage.serializer())?.let(result::add)
        }
        aiChatDao.getPendingChangeLogs().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_AI_CHANGE_LOGS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), AiChangeLogEntry.serializer())?.let(result::add)
        }
        customMetricDao.getPendingMetrics().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_CUSTOM_METRICS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), CustomMetricDefinition.serializer())?.let(result::add)
        }
        customMetricDao.getPendingRecords().forEach { e ->
            encodeChangeOrNull(SyncPayloadHelper.ENTITY_CUSTOM_METRIC_RECORDS, e.uuid, e.updatedAt, e.isDeleted, e.toDomain(), CustomMetricRecord.serializer())?.let(result::add)
        }

        return result
    }

    private suspend fun <T> encodeChange(
        entityType: String,
        uuid: String,
        updatedAt: Long,
        isDeleted: Boolean,
        domainModel: T,
        serializer: KSerializer<T>
    ): SyncChangeItemDto = encodeChangeOrNull(entityType, uuid, updatedAt, isDeleted, domainModel, serializer)
        ?: SyncChangeItemDto(
            entityType = entityType,
            uuid = uuid,
            updatedAt = updatedAt,
            isDeleted = isDeleted,
            payload = ApiJson.instance.encodeToJsonElement(serializer, domainModel).jsonObject
        )

    private suspend fun <T> encodeChangeOrNull(
        entityType: String,
        uuid: String,
        updatedAt: Long,
        isDeleted: Boolean,
        domainModel: T,
        serializer: KSerializer<T>
    ): SyncChangeItemDto? {
        val rawObj = ApiJson.instance.encodeToJsonElement(serializer, domainModel).jsonObject
        var anyFileUploadFailed = false
        val transformed = SyncPayloadHelper.transformFileFields(entityType, rawObj) { localPath ->
            val uploadedRef = uploadLocalFileIfNeeded(localPath)
            if (uploadedRef == null) {
                anyFileUploadFailed = true
                localPath
            } else {
                uploadedRef
            }
        }
        // Keep record PENDING_UPLOAD instead of pushing raw device-local file paths
        if (anyFileUploadFailed) return null
        return SyncChangeItemDto(
            entityType = entityType,
            uuid = uuid,
            updatedAt = updatedAt,
            isDeleted = isDeleted,
            payload = transformed
        )
    }

    private suspend fun uploadLocalFileIfNeeded(path: String): String? {
        if (SyncPayloadHelper.isRemoteFileRef(path)) return path
        val file = File(path)
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            // File missing locally (e.g. deleted or broken path) -> don't block other syncs
            return ""
        }
        val currentSha = computeSha256(file)
        val cached = syncAndAiDao.getFileMappingByLocalPath(path)
        if (cached != null && cached.sha256.isNotBlank() && cached.sha256 == currentSha) {
            return SyncPayloadHelper.toRemoteFileRef(cached.remoteFileId)
        }

        val mimeType = SyncPayloadHelper.guessMimeType(path)
        return when (val uploaded = apiClient.uploadFile(file, mimeType)) {
            is ApiResult.Success -> {
                val dto = uploaded.data
                syncAndAiDao.upsertFileMapping(
                    SyncedFileMappingEntity(
                        localPath = path,
                        remoteFileId = dto.fileId,
                        sha256 = dto.sha256.ifBlank { currentSha },
                        syncedAt = System.currentTimeMillis()
                    )
                )
                SyncPayloadHelper.toRemoteFileRef(dto.fileId)
            }
            is ApiResult.Error -> null
        }
    }

    private fun computeSha256(file: File): String = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("")

    private suspend fun resolveIncomingFileRef(entityType: String, value: String): String {
        val fileId = SyncPayloadHelper.extractRemoteFileId(value) ?: return value
        val cached = syncAndAiDao.getFileMappingByRemoteId(fileId)
        if (cached != null && File(cached.localPath).exists() && File(cached.localPath).length() > 0L) {
            return cached.localPath
        }

        val folder = File(context.filesDir, SyncPayloadHelper.folderNameFor(entityType))
        if (!folder.exists()) folder.mkdirs()
        val needsSniff = entityType == SyncPayloadHelper.ENTITY_VET_VISITS ||
            entityType == SyncPayloadHelper.ENTITY_AI_CHAT_MESSAGES
        val ext = if (needsSniff) ".bin" else ".jpg"
        val destFile = File(folder, "$fileId$ext")

        return when (val downloaded = apiClient.downloadFile(fileId, destFile)) {
            is ApiResult.Success -> {
                val finalFile = adjustExtensionIfSniffed(downloaded.data, fileId, folder)
                syncAndAiDao.upsertFileMapping(
                    SyncedFileMappingEntity(
                        localPath = finalFile.absolutePath,
                        remoteFileId = fileId,
                        sha256 = computeSha256(finalFile),
                        syncedAt = System.currentTimeMillis()
                    )
                )
                finalFile.absolutePath
            }
            is ApiResult.Error -> value
        }
    }

    private fun adjustExtensionIfSniffed(file: File, fileId: String, folder: File): File {
        if (!file.name.endsWith(".bin")) return file
        val header = runCatching {
            file.inputStream().use { input ->
                val buf = ByteArray(12)
                val read = input.read(buf)
                if (read > 0) buf.copyOf(read) else ByteArray(0)
            }
        }.getOrDefault(ByteArray(0))
        val ext = when {
            header.size >= 4 && header[0] == 0x25.toByte() && header[1] == 0x50.toByte() &&
                header[2] == 0x44.toByte() && header[3] == 0x46.toByte() -> ".pdf"
            header.size >= 8 && header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() &&
                header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte() -> ".m4a"
            header.size >= 4 && header[0] == 'O'.code.toByte() && header[1] == 'g'.code.toByte() &&
                header[2] == 'g'.code.toByte() && header[3] == 'S'.code.toByte() -> ".ogg"
            header.size >= 4 && header[0] == 0x89.toByte() && header[1] == 0x50.toByte() -> ".png"
            else -> ".jpg"
        }
        val target = File(folder, "$fileId$ext")
        if (target.exists()) target.delete()
        return if (file.renameTo(target)) target else file
    }

    private suspend fun markAcceptedSynced(
        sentByType: Map<String, List<String>>,
        acceptedSet: Set<String>,
        sentUpdatedAtByKey: Map<Pair<String, String>, Long>
    ) {
        sentByType.forEach { (entityType, uuids) ->
            val acceptedForType = uuids.filter { uuid ->
                if (uuid !in acceptedSet) return@filter false
                val sentTs = sentUpdatedAtByKey[entityType to uuid] ?: return@filter false
                val currentLocalTs = currentLocalUpdatedAt(entityType, uuid)
                // Preserve PENDING_UPLOAD if the row was edited again while sync was in-flight
                currentLocalTs != null && currentLocalTs <= sentTs
            }
            if (acceptedForType.isEmpty()) return@forEach
            acceptedForType.chunked(SQL_IN_CHUNK_SIZE).forEach { batch ->
                when (entityType) {
                    SyncPayloadHelper.ENTITY_PETS -> petDao.markPetsSynced(batch)
                    SyncPayloadHelper.ENTITY_WEIGHT_RECORDS -> vitalsDao.markWeightsSynced(batch)
                    SyncPayloadHelper.ENTITY_TEMPERATURE_RECORDS -> vitalsDao.markTemperaturesSynced(batch)
                    SyncPayloadHelper.ENTITY_BREATHING_RECORDS -> vitalsDao.markBreathingsSynced(batch)
                    SyncPayloadHelper.ENTITY_SYMPTOM_LOGS -> vitalsDao.markSymptomsSynced(batch)
                    SyncPayloadHelper.ENTITY_TREATMENT_EPISODES -> careDao.markEpisodesSynced(batch)
                    SyncPayloadHelper.ENTITY_MEDICATION_SCHEDULES -> careDao.markMedicationSchedulesSynced(batch)
                    SyncPayloadHelper.ENTITY_PREVENTATIVE_RECORDS -> careDao.markPreventativesSynced(batch)
                    SyncPayloadHelper.ENTITY_FOOD_PROFILES -> careDao.markFoodProfilesSynced(batch)
                    SyncPayloadHelper.ENTITY_FOOD_TRANSITIONS -> careDao.markFoodTransitionsSynced(batch)
                    SyncPayloadHelper.ENTITY_TASK_ACTION_LOGS -> careDao.markTaskActionLogsSynced(batch)
                    SyncPayloadHelper.ENTITY_VET_CLINICS -> clinicDao.markClinicsSynced(batch)
                    SyncPayloadHelper.ENTITY_VET_DOCTORS -> clinicDao.markDoctorsSynced(batch)
                    SyncPayloadHelper.ENTITY_VET_VISITS -> clinicDao.markVisitsSynced(batch)
                    SyncPayloadHelper.ENTITY_AI_CHAT_THREADS -> aiChatDao.markThreadsSynced(batch)
                    SyncPayloadHelper.ENTITY_AI_CHAT_MESSAGES -> aiChatDao.markMessagesSynced(batch)
                    SyncPayloadHelper.ENTITY_AI_CHANGE_LOGS -> aiChatDao.markChangeLogsSynced(batch)
                    SyncPayloadHelper.ENTITY_CUSTOM_METRICS -> customMetricDao.markMetricsSynced(batch)
                    SyncPayloadHelper.ENTITY_CUSTOM_METRIC_RECORDS -> customMetricDao.markRecordsSynced(batch)
                }
            }
        }
    }

    private suspend fun currentLocalUpdatedAt(entityType: String, uuid: String): Long? = when (entityType) {
        SyncPayloadHelper.ENTITY_PETS -> petDao.getPetById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_WEIGHT_RECORDS -> vitalsDao.getWeightById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_TEMPERATURE_RECORDS -> vitalsDao.getTemperatureById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_BREATHING_RECORDS -> vitalsDao.getBreathingById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_SYMPTOM_LOGS -> vitalsDao.getSymptomById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_TREATMENT_EPISODES -> careDao.getEpisodeById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_MEDICATION_SCHEDULES -> careDao.getMedicationScheduleById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_PREVENTATIVE_RECORDS -> careDao.getPreventativeById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_FOOD_PROFILES -> careDao.getFoodProfileById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_FOOD_TRANSITIONS -> careDao.getFoodTransitionById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_TASK_ACTION_LOGS -> careDao.getTaskActionLogById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_VET_CLINICS -> clinicDao.getClinicById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_VET_DOCTORS -> clinicDao.getDoctorById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_VET_VISITS -> clinicDao.getVisitById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_AI_CHAT_THREADS -> aiChatDao.getThreadById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_AI_CHAT_MESSAGES -> aiChatDao.getMessageById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_AI_CHANGE_LOGS -> aiChatDao.getChangeLogById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_CUSTOM_METRICS -> customMetricDao.getMetricById(uuid)?.updatedAt
        SyncPayloadHelper.ENTITY_CUSTOM_METRIC_RECORDS -> customMetricDao.getRecordById(uuid)?.updatedAt
        else -> null
    }

    private suspend fun applyIncomingChange(change: SyncChangeItemDto): Boolean = runCatching {
        when (change.entityType) {
            SyncPayloadHelper.ENTITY_PETS -> {
                val local = petDao.getPetById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, Pet.serializer())
                petDao.upsertPet(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_WEIGHT_RECORDS -> {
                val local = vitalsDao.getWeightById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, WeightRecord.serializer())
                vitalsDao.upsertWeight(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_TEMPERATURE_RECORDS -> {
                val local = vitalsDao.getTemperatureById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, TemperatureRecord.serializer())
                vitalsDao.upsertTemperature(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_BREATHING_RECORDS -> {
                val local = vitalsDao.getBreathingById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, BreathingRecord.serializer())
                vitalsDao.upsertBreathing(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_SYMPTOM_LOGS -> {
                val local = vitalsDao.getSymptomById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, SymptomLog.serializer())
                vitalsDao.upsertSymptom(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_TREATMENT_EPISODES -> {
                val local = careDao.getEpisodeById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, TreatmentEpisode.serializer())
                careDao.upsertEpisode(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_MEDICATION_SCHEDULES -> {
                val local = careDao.getMedicationScheduleById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, MedicationSchedule.serializer())
                careDao.upsertMedicationSchedule(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_PREVENTATIVE_RECORDS -> {
                val local = careDao.getPreventativeById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, PreventativeRecord.serializer())
                careDao.upsertPreventative(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_FOOD_PROFILES -> {
                val local = careDao.getFoodProfileById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, FoodProfile.serializer())
                careDao.upsertFoodProfile(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_FOOD_TRANSITIONS -> {
                val local = careDao.getFoodTransitionById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, FoodTransition.serializer())
                careDao.upsertFoodTransition(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_TASK_ACTION_LOGS -> {
                val local = careDao.getTaskActionLogById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, TaskActionLog.serializer())
                careDao.upsertTaskActionLog(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_VET_CLINICS -> {
                val local = clinicDao.getClinicById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, VetClinic.serializer())
                clinicDao.upsertClinic(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_VET_DOCTORS -> {
                val local = clinicDao.getDoctorById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, VetDoctor.serializer())
                clinicDao.upsertDoctor(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_VET_VISITS -> {
                val local = clinicDao.getVisitById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, VetVisit.serializer())
                clinicDao.upsertVisit(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_AI_CHAT_THREADS -> {
                val local = aiChatDao.getThreadById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, AiChatThread.serializer())
                aiChatDao.upsertThread(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_AI_CHAT_MESSAGES -> {
                val local = aiChatDao.getMessageById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, AiChatMessage.serializer())
                aiChatDao.upsertMessage(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_AI_CHANGE_LOGS -> {
                val local = aiChatDao.getChangeLogById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, AiChangeLogEntry.serializer())
                aiChatDao.upsertChangeLog(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_CUSTOM_METRICS -> {
                val local = customMetricDao.getMetricById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, CustomMetricDefinition.serializer())
                customMetricDao.upsertMetric(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            SyncPayloadHelper.ENTITY_CUSTOM_METRIC_RECORDS -> {
                val local = customMetricDao.getRecordById(change.uuid)
                if (!SyncPayloadHelper.shouldApplyIncoming(change.updatedAt, local?.updatedAt)) return@runCatching false
                val item = decodePayload(change.payload, CustomMetricRecord.serializer())
                customMetricDao.upsertRecord(item.copy(uuid = change.uuid, updatedAt = change.updatedAt, isDeleted = change.isDeleted, syncStatus = SyncStatus.SYNCED).toEntity())
                true
            }
            else -> false
        }
    }.getOrDefault(false)

    private fun <T> decodePayload(payload: JsonObject, serializer: KSerializer<T>): T =
        ApiJson.instance.decodeFromJsonElement(serializer, payload)

    companion object {
        private const val SYNC_CHUNK_SIZE = 500
        private const val SQL_IN_CHUNK_SIZE = 500
        private val CARE_ENTITY_TYPES = setOf(
            SyncPayloadHelper.ENTITY_PETS,
            SyncPayloadHelper.ENTITY_TREATMENT_EPISODES,
            SyncPayloadHelper.ENTITY_MEDICATION_SCHEDULES,
            SyncPayloadHelper.ENTITY_PREVENTATIVE_RECORDS,
            SyncPayloadHelper.ENTITY_FOOD_PROFILES,
            SyncPayloadHelper.ENTITY_FOOD_TRANSITIONS,
            SyncPayloadHelper.ENTITY_TASK_ACTION_LOGS
        )
    }
}
