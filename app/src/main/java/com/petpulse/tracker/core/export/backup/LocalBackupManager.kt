package com.petpulse.tracker.core.export.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.petpulse.tracker.core.database.AiAnalysisRecordEntity
import com.petpulse.tracker.core.database.AiChatDao
import com.petpulse.tracker.core.database.CareDao
import com.petpulse.tracker.core.database.ClinicDao
import com.petpulse.tracker.core.database.CustomMetricDao
import com.petpulse.tracker.core.database.PetDao
import com.petpulse.tracker.core.database.PetPulseDatabase
import com.petpulse.tracker.core.database.ReminderRescheduler
import com.petpulse.tracker.core.database.SyncAndAiDao
import com.petpulse.tracker.core.database.VitalsDao
import com.petpulse.tracker.core.database.toDomain
import com.petpulse.tracker.core.database.toEntity
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.preferences.PremiumPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalBackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: PetPulseDatabase,
    private val petDao: PetDao,
    private val vitalsDao: VitalsDao,
    private val careDao: CareDao,
    private val clinicDao: ClinicDao,
    private val customMetricDao: CustomMetricDao,
    private val aiChatDao: AiChatDao,
    private val syncAndAiDao: SyncAndAiDao,
    private val sessionStore: AccountSessionStore,
    private val rescheduler: ReminderRescheduler
) {

    @Volatile
    private var lastParsedSourceUri: Uri? = null

    suspend fun buildSnapshot(appVersion: String): PetPulseBackupPayload = withContext(Dispatchers.IO) {
        PetPulseBackupPayload(
            schemaVersion = PetPulseBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAt = System.currentTimeMillis(),
            appVersion = appVersion,
            pets = petDao.getAllPetsIncludingDeleted().map { it.toDomain() },
            weightRecords = vitalsDao.getAllWeightsIncludingDeleted().map { it.toDomain() },
            temperatureRecords = vitalsDao.getAllTemperaturesIncludingDeleted().map { it.toDomain() },
            breathingRecords = vitalsDao.getAllBreathingsIncludingDeleted().map { it.toDomain() },
            symptomLogs = vitalsDao.getAllSymptomsIncludingDeleted().map { it.toDomain() },
            treatmentEpisodes = careDao.getAllEpisodesIncludingDeleted().map { it.toDomain() },
            medicationSchedules = careDao.getAllMedicationSchedulesIncludingDeleted().map { it.toDomain() },
            preventativeRecords = careDao.getAllPreventativesIncludingDeleted().map { it.toDomain() },
            foodProfiles = careDao.getAllFoodProfilesIncludingDeleted().map { it.toDomain() },
            foodTransitions = careDao.getAllFoodTransitionsIncludingDeleted().map { it.toDomain() },
            taskActionLogs = careDao.getAllTaskActionLogsIncludingDeleted().map { it.toDomain() },
            vetClinics = clinicDao.getAllClinicsIncludingDeleted().map { it.toDomain() },
            vetDoctors = clinicDao.getAllDoctorsIncludingDeleted().map { it.toDomain() },
            vetVisits = clinicDao.getAllVisitsIncludingDeleted().map { it.toDomain() },
            customMetrics = customMetricDao.getAllMetricsIncludingDeleted().map { it.toDomain() },
            customMetricRecords = customMetricDao.getAllRecordsIncludingDeleted().map { it.toDomain() },
            aiChatThreads = aiChatDao.getAllThreadsIncludingDeleted().map { it.toDomain() },
            aiChatMessages = aiChatDao.getAllMessagesIncludingDeleted().map { it.toDomain() },
            aiChangeLogs = aiChatDao.getAllChangeLogsIncludingDeleted().map { it.toDomain() },
            aiAnalysisRecords = syncAndAiDao.getAllAiRecords().map {
                BackupAiAnalysisRecord(
                    uuid = it.uuid,
                    petUuid = it.petUuid,
                    kind = it.kind,
                    title = it.title,
                    summary = it.summary,
                    responseJson = it.responseJson,
                    createdAt = it.createdAt
                )
            }
        )
    }

    suspend fun exportToUri(uri: Uri, appVersion: String): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val rawSnapshot = buildSnapshot(appVersion)
            val filesRoot = context.filesDir.canonicalFile
            val mediaEntries = LinkedHashMap<String, File>()

            fun registerMedia(localPath: String?): String? {
                if (localPath.isNullOrBlank()) return localPath
                if (localPath.startsWith("petpulse-file://")) return localPath
                val f = File(localPath)
                if (!f.exists() || !f.isFile || f.length() <= 0L) return localPath
                val canonical = runCatching { f.canonicalFile }.getOrNull() ?: return localPath
                val rootPath = filesRoot.canonicalPath + File.separator
                val canonicalPath = canonical.canonicalPath
                if (!canonicalPath.startsWith(rootPath)) return localPath
                val rel = canonicalPath.removePrefix(rootPath).replace(File.separatorChar, '/')
                if (rel.startsWith("datastore/") || rel.contains("..")) return localPath
                val zipPath = "$MEDIA_PREFIX$rel"
                mediaEntries[zipPath] = canonical
                return "$MEDIA_REF_SCHEME$rel"
            }

            val portablePayload = rawSnapshot.copy(
                pets = rawSnapshot.pets.map { it.copy(photoPath = registerMedia(it.photoPath)) },
                symptomLogs = rawSnapshot.symptomLogs.map { s ->
                    s.copy(photoPaths = s.photoPaths.mapNotNull { registerMedia(it) })
                },
                preventativeRecords = rawSnapshot.preventativeRecords.map { p ->
                    p.copy(stickerPhotoPath = registerMedia(p.stickerPhotoPath))
                },
                vetVisits = rawSnapshot.vetVisits.map { v ->
                    v.copy(attachmentPaths = v.attachmentPaths.mapNotNull { registerMedia(it) })
                },
                aiChatMessages = rawSnapshot.aiChatMessages.map { m ->
                    m.copy(
                        audioPath = registerMedia(m.audioPath),
                        attachmentPaths = m.attachmentPaths.mapNotNull { registerMedia(it) }
                    )
                },
                bundledMediaCount = mediaEntries.size
            )

            val jsonBytes = BackupMergeEngine.encodePayload(portablePayload).toByteArray(Charsets.UTF_8)
            val out = context.contentResolver.openOutputStream(uri, "wt")
                ?: throw IOException("Не удалось открыть файл для записи")

            out.use { rawOut ->
                ZipOutputStream(BufferedOutputStream(rawOut)).use { zos ->
                    zos.putNextEntry(ZipEntry(BACKUP_JSON_ENTRY))
                    zos.write(jsonBytes)
                    zos.closeEntry()

                    val buf = ByteArray(16 * 1024)
                    mediaEntries.forEach { (zipEntryName, file) ->
                        zos.putNextEntry(ZipEntry(zipEntryName))
                        file.inputStream().use { input ->
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                zos.write(buf, 0, read)
                            }
                        }
                        zos.closeEntry()
                    }
                    zos.finish()
                }
            }

            BackupSummary(
                petsCount = portablePayload.activePetsCount,
                totalRecordsCount = portablePayload.totalRecordsCount,
                mediaFilesCount = mediaEntries.size
            )
        }
    }

    suspend fun parseFromUri(uri: Uri): Result<PetPulseBackupPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val isZip = isZipUri(uri)
            val rawJson = if (isZip) {
                readJsonFromZip(uri)
            } else {
                readPlainJson(uri)
            }
            if (rawJson.isBlank()) throw IllegalArgumentException("Файл резервной копии пуст")
            val decoded = BackupMergeEngine.decodePayload(rawJson)
            if (decoded.schemaVersion > PetPulseBackupPayload.CURRENT_SCHEMA_VERSION) {
                throw IllegalArgumentException(
                    "Версия схемы (${decoded.schemaVersion}) новее поддерживаемой (${PetPulseBackupPayload.CURRENT_SCHEMA_VERSION}). Обновите приложение."
                )
            }
            lastParsedSourceUri = if (isZip) uri else null
            decoded
        }
    }

    suspend fun importPayload(
        incoming: PetPulseBackupPayload,
        mode: BackupImportMode,
        appVersion: String,
        sourceZipUri: Uri? = lastParsedSourceUri
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            if (incoming.schemaVersion > PetPulseBackupPayload.CURRENT_SCHEMA_VERSION) {
                throw IllegalArgumentException("Версия файла резервной копии не поддерживается")
            }

            // Extract bundled media files cleanly (if imported from a ZIP backup)
            val restoredMediaCount = if (sourceZipUri != null && isZipUri(sourceZipUri)) {
                extractMediaFromZip(sourceZipUri)
            } else {
                0
            }

            val filesRoot = context.filesDir.canonicalFile
            fun restoreMediaRef(path: String?): String? {
                if (path.isNullOrBlank()) return path
                if (!path.startsWith(MEDIA_REF_SCHEME)) return path
                val rel = path.removePrefix(MEDIA_REF_SCHEME)
                val target = resolveSafeMediaFile(filesRoot, rel) ?: return null
                return if (target.exists() && target.length() > 0L) target.absolutePath else null
            }

            val normalizedIncoming = incoming.copy(
                pets = incoming.pets.map { it.copy(photoPath = restoreMediaRef(it.photoPath), syncStatus = SyncStatus.PENDING_UPLOAD) },
                weightRecords = incoming.weightRecords.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) },
                temperatureRecords = incoming.temperatureRecords.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) },
                breathingRecords = incoming.breathingRecords.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) },
                symptomLogs = incoming.symptomLogs.map { s ->
                    s.copy(
                        photoPaths = s.photoPaths.mapNotNull { restoreMediaRef(it) },
                        syncStatus = SyncStatus.PENDING_UPLOAD
                    )
                },
                treatmentEpisodes = incoming.treatmentEpisodes.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) },
                medicationSchedules = incoming.medicationSchedules.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) },
                preventativeRecords = incoming.preventativeRecords.map { p ->
                    p.copy(
                        stickerPhotoPath = restoreMediaRef(p.stickerPhotoPath),
                        syncStatus = SyncStatus.PENDING_UPLOAD
                    )
                },
                foodProfiles = incoming.foodProfiles.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) },
                foodTransitions = incoming.foodTransitions.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) },
                taskActionLogs = incoming.taskActionLogs.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) },
                vetClinics = incoming.vetClinics.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) },
                vetDoctors = incoming.vetDoctors.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) },
                vetVisits = incoming.vetVisits.map { v ->
                    v.copy(
                        attachmentPaths = v.attachmentPaths.mapNotNull { restoreMediaRef(it) },
                        syncStatus = SyncStatus.PENDING_UPLOAD
                    )
                },
                customMetrics = incoming.customMetrics.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) },
                customMetricRecords = incoming.customMetricRecords.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) },
                aiChatThreads = incoming.aiChatThreads.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) },
                aiChatMessages = incoming.aiChatMessages.map { m ->
                    m.copy(
                        audioPath = restoreMediaRef(m.audioPath),
                        attachmentPaths = m.attachmentPaths.mapNotNull { restoreMediaRef(it) },
                        syncStatus = SyncStatus.PENDING_UPLOAD
                    )
                },
                aiChangeLogs = incoming.aiChangeLogs.map { it.copy(syncStatus = SyncStatus.PENDING_UPLOAD) }
            )

            val finalPayload = if (mode == BackupImportMode.REPLACE_ALL) {
                normalizedIncoming
            } else {
                val existing = buildSnapshot(appVersion)
                BackupMergeEngine.mergePayloads(existing = existing, incoming = normalizedIncoming, mode = mode)
            }

            // Prevent bypassing the Free 2-pet cap via backup import while allowing updates to already-existing pets
            val isPremium = runCatching { sessionStore.current().isPremium }.getOrDefault(false)
            if (!isPremium) {
                val existingUuids = petDao.getAllPetsIncludingDeleted()
                    .filter { !it.isDeleted }
                    .map { it.uuid }
                    .toSet()
                val resultingNonDeleted = finalPayload.pets.filter { !it.isDeleted }
                val introducesNewPet = resultingNonDeleted.any { it.uuid !in existingUuids }
                if (introducesNewPet && resultingNonDeleted.size > PremiumPolicy.FREE_MAX_PETS_TOTAL) {
                    throw IllegalStateException(PremiumPolicy.MSG_PET_LIMIT)
                }
            }

            database.withTransaction {
                if (mode == BackupImportMode.REPLACE_ALL) {
                    petDao.deleteAllPets()
                    vitalsDao.deleteAllWeights()
                    vitalsDao.deleteAllTemperatures()
                    vitalsDao.deleteAllBreathings()
                    vitalsDao.deleteAllSymptoms()
                    careDao.deleteAllEpisodes()
                    careDao.deleteAllMedicationSchedules()
                    careDao.deleteAllPreventatives()
                    careDao.deleteAllFoodProfiles()
                    careDao.deleteAllFoodTransitions()
                    careDao.deleteAllTaskActionLogs()
                    clinicDao.deleteAllClinics()
                    clinicDao.deleteAllDoctors()
                    clinicDao.deleteAllVisits()
                    customMetricDao.deleteAllMetrics()
                    customMetricDao.deleteAllRecords()
                    aiChatDao.deleteAllThreads()
                    aiChatDao.deleteAllMessages()
                    aiChatDao.deleteAllChangeLogs()
                    syncAndAiDao.deleteAllAiRecords()
                    syncAndAiDao.clearFileMappings()
                }

                if (finalPayload.pets.isNotEmpty()) petDao.upsertPets(finalPayload.pets.map { it.toEntity() })
                if (finalPayload.weightRecords.isNotEmpty()) vitalsDao.upsertWeights(finalPayload.weightRecords.map { it.toEntity() })
                if (finalPayload.temperatureRecords.isNotEmpty()) vitalsDao.upsertTemperatures(finalPayload.temperatureRecords.map { it.toEntity() })
                if (finalPayload.breathingRecords.isNotEmpty()) vitalsDao.upsertBreathings(finalPayload.breathingRecords.map { it.toEntity() })
                if (finalPayload.symptomLogs.isNotEmpty()) vitalsDao.upsertSymptoms(finalPayload.symptomLogs.map { it.toEntity() })
                if (finalPayload.treatmentEpisodes.isNotEmpty()) careDao.upsertEpisodes(finalPayload.treatmentEpisodes.map { it.toEntity() })
                if (finalPayload.medicationSchedules.isNotEmpty()) careDao.upsertMedicationSchedules(finalPayload.medicationSchedules.map { it.toEntity() })
                if (finalPayload.preventativeRecords.isNotEmpty()) careDao.upsertPreventatives(finalPayload.preventativeRecords.map { it.toEntity() })
                if (finalPayload.foodProfiles.isNotEmpty()) careDao.upsertFoodProfiles(finalPayload.foodProfiles.map { it.toEntity() })
                if (finalPayload.foodTransitions.isNotEmpty()) careDao.upsertFoodTransitions(finalPayload.foodTransitions.map { it.toEntity() })
                if (finalPayload.taskActionLogs.isNotEmpty()) careDao.upsertTaskActionLogs(finalPayload.taskActionLogs.map { it.toEntity() })
                if (finalPayload.vetClinics.isNotEmpty()) clinicDao.upsertClinics(finalPayload.vetClinics.map { it.toEntity() })
                if (finalPayload.vetDoctors.isNotEmpty()) clinicDao.upsertDoctors(finalPayload.vetDoctors.map { it.toEntity() })
                if (finalPayload.vetVisits.isNotEmpty()) clinicDao.upsertVisits(finalPayload.vetVisits.map { it.toEntity() })
                if (finalPayload.customMetrics.isNotEmpty()) customMetricDao.upsertMetrics(finalPayload.customMetrics.map { it.toEntity() })
                if (finalPayload.customMetricRecords.isNotEmpty()) customMetricDao.upsertRecords(finalPayload.customMetricRecords.map { it.toEntity() })
                if (finalPayload.aiChatThreads.isNotEmpty()) aiChatDao.upsertThreads(finalPayload.aiChatThreads.map { it.toEntity() })
                if (finalPayload.aiChatMessages.isNotEmpty()) aiChatDao.upsertMessages(finalPayload.aiChatMessages.map { it.toEntity() })
                if (finalPayload.aiChangeLogs.isNotEmpty()) aiChatDao.upsertChangeLogs(finalPayload.aiChangeLogs.map { it.toEntity() })
                if (finalPayload.aiAnalysisRecords.isNotEmpty()) {
                    syncAndAiDao.upsertAiRecords(
                        finalPayload.aiAnalysisRecords.map {
                            AiAnalysisRecordEntity(
                                uuid = it.uuid,
                                petUuid = it.petUuid,
                                kind = it.kind,
                                title = it.title,
                                summary = it.summary,
                                responseJson = it.responseJson,
                                createdAt = it.createdAt
                            )
                        }
                    )
                }
            }

            if (mode == BackupImportMode.REPLACE_ALL) {
                sessionStore.resetSyncCursor()
            }
            lastParsedSourceUri = null
            rescheduler.rescheduleAll()

            BackupSummary(
                petsCount = finalPayload.activePetsCount,
                totalRecordsCount = finalPayload.totalRecordsCount,
                mediaFilesCount = restoredMediaCount
            )
        }
    }

    private fun isZipUri(uri: Uri): Boolean {
        val input = context.contentResolver.openInputStream(uri) ?: return false
        return input.use { stream ->
            val header = ByteArray(4)
            val read = stream.read(header)
            read >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
        }
    }

    private fun readPlainJson(uri: Uri): String {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Не удалось открыть выбранный файл")
        return input.use { stream -> readStreamCapped(stream, MAX_JSON_BYTES).toString(Charsets.UTF_8) }
    }

    private fun readJsonFromZip(uri: Uri): String {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Не удалось открыть архив резервной копии")
        input.use { rawIn ->
            ZipInputStream(BufferedInputStream(rawIn)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory && entry.name == BACKUP_JSON_ENTRY) {
                        val bytes = readStreamCapped(zis, MAX_JSON_BYTES)
                        zis.closeEntry()
                        return bytes.toString(Charsets.UTF_8)
                    }
                    zis.closeEntry()
                }
            }
        }
        throw IllegalArgumentException("В архиве не найден файл $BACKUP_JSON_ENTRY")
    }

    private fun extractMediaFromZip(uri: Uri): Int {
        val filesRoot = context.filesDir.canonicalFile
        var extracted = 0
        var totalExtractedBytes = 0L
        val buf = ByteArray(16 * 1024)
        val input = context.contentResolver.openInputStream(uri) ?: return 0
        input.use { rawIn ->
            ZipInputStream(BufferedInputStream(rawIn)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val name = entry.name
                    if (!entry.isDirectory && name.startsWith(MEDIA_PREFIX)) {
                        val rel = name.removePrefix(MEDIA_PREFIX)
                        val dest = resolveSafeMediaFile(filesRoot, rel)
                        if (dest != null && !rel.startsWith("datastore/")) {
                            dest.parentFile?.mkdirs()
                            var fileBytes = 0L
                            var exceeded = false
                            FileOutputStream(dest).use { out ->
                                while (true) {
                                    val read = zis.read(buf)
                                    if (read <= 0) break
                                    fileBytes += read
                                    totalExtractedBytes += read
                                    if (fileBytes > MAX_SINGLE_MEDIA_BYTES || totalExtractedBytes > MAX_TOTAL_MEDIA_BYTES) {
                                        exceeded = true
                                        break
                                    }
                                    out.write(buf, 0, read)
                                }
                                out.flush()
                            }
                            if (exceeded) {
                                dest.delete()
                            } else if (fileBytes > 0L) {
                                extracted++
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }
        }
        return extracted
    }

    private fun resolveSafeMediaFile(filesRoot: File, relPath: String): File? {
        if (relPath.isBlank() || relPath.contains("..") || relPath.startsWith('/')) return null
        val rootCanonical = filesRoot.canonicalPath + File.separator
        val candidate = File(filesRoot, relPath).canonicalFile
        return if (candidate.canonicalPath.startsWith(rootCanonical)) candidate else null
    }

    private fun readStreamCapped(stream: java.io.InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = stream.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Файл резервной копии превышает допустимый размер (${maxBytes / (1024 * 1024)} МБ)")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    companion object {
        private const val BACKUP_JSON_ENTRY = "backup.json"
        private const val MEDIA_PREFIX = "media/"
        private const val MEDIA_REF_SCHEME = "backup-media://"
        private const val MAX_JSON_BYTES = 50L * 1024L * 1024L
        private const val MAX_SINGLE_MEDIA_BYTES = 25L * 1024L * 1024L
        private const val MAX_TOTAL_MEDIA_BYTES = 500L * 1024L * 1024L
    }
}
