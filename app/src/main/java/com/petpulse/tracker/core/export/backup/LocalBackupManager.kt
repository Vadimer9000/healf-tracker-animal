package com.petpulse.tracker.core.export.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.petpulse.tracker.core.database.CareDao
import com.petpulse.tracker.core.database.ClinicDao
import com.petpulse.tracker.core.database.PetDao
import com.petpulse.tracker.core.database.PetPulseDatabase
import com.petpulse.tracker.core.database.ReminderRescheduler
import com.petpulse.tracker.core.database.VitalsDao
import com.petpulse.tracker.core.database.toDomain
import com.petpulse.tracker.core.database.toEntity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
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
    private val rescheduler: ReminderRescheduler
) {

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
            vetVisits = clinicDao.getAllVisitsIncludingDeleted().map { it.toDomain() }
        )
    }

    suspend fun exportToUri(uri: Uri, appVersion: String): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildSnapshot(appVersion)
            val json = BackupMergeEngine.encodePayload(payload)
            val out = context.contentResolver.openOutputStream(uri)
                ?: throw IOException("Не удалось открыть файл для записи")
            out.use { stream ->
                stream.write(json.toByteArray(Charsets.UTF_8))
                stream.flush()
            }
            BackupSummary(
                petsCount = payload.activePetsCount,
                totalRecordsCount = payload.totalRecordsCount
            )
        }
    }

    suspend fun parseFromUri(uri: Uri): Result<PetPulseBackupPayload> = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw IOException("Не удалось открыть выбранный файл")
            val raw = input.use { stream -> stream.bufferedReader(Charsets.UTF_8).readText() }
            if (raw.isBlank()) throw IllegalArgumentException("Файл резервной копии пуст")
            BackupMergeEngine.decodePayload(raw)
        }
    }

    suspend fun importPayload(
        incoming: PetPulseBackupPayload,
        mode: BackupImportMode,
        appVersion: String
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val finalPayload = if (mode == BackupImportMode.REPLACE_ALL) {
                incoming
            } else {
                val existing = buildSnapshot(appVersion)
                BackupMergeEngine.mergePayloads(existing = existing, incoming = incoming, mode = mode)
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
                }

                if (finalPayload.pets.isNotEmpty()) {
                    petDao.upsertPets(finalPayload.pets.map { it.toEntity() })
                }
                if (finalPayload.weightRecords.isNotEmpty()) {
                    vitalsDao.upsertWeights(finalPayload.weightRecords.map { it.toEntity() })
                }
                if (finalPayload.temperatureRecords.isNotEmpty()) {
                    vitalsDao.upsertTemperatures(finalPayload.temperatureRecords.map { it.toEntity() })
                }
                if (finalPayload.breathingRecords.isNotEmpty()) {
                    vitalsDao.upsertBreathings(finalPayload.breathingRecords.map { it.toEntity() })
                }
                if (finalPayload.symptomLogs.isNotEmpty()) {
                    vitalsDao.upsertSymptoms(finalPayload.symptomLogs.map { it.toEntity() })
                }
                if (finalPayload.treatmentEpisodes.isNotEmpty()) {
                    careDao.upsertEpisodes(finalPayload.treatmentEpisodes.map { it.toEntity() })
                }
                if (finalPayload.medicationSchedules.isNotEmpty()) {
                    careDao.upsertMedicationSchedules(finalPayload.medicationSchedules.map { it.toEntity() })
                }
                if (finalPayload.preventativeRecords.isNotEmpty()) {
                    careDao.upsertPreventatives(finalPayload.preventativeRecords.map { it.toEntity() })
                }
                if (finalPayload.foodProfiles.isNotEmpty()) {
                    careDao.upsertFoodProfiles(finalPayload.foodProfiles.map { it.toEntity() })
                }
                if (finalPayload.foodTransitions.isNotEmpty()) {
                    careDao.upsertFoodTransitions(finalPayload.foodTransitions.map { it.toEntity() })
                }
                if (finalPayload.taskActionLogs.isNotEmpty()) {
                    careDao.upsertTaskActionLogs(finalPayload.taskActionLogs.map { it.toEntity() })
                }
                if (finalPayload.vetClinics.isNotEmpty()) {
                    clinicDao.upsertClinics(finalPayload.vetClinics.map { it.toEntity() })
                }
                if (finalPayload.vetDoctors.isNotEmpty()) {
                    clinicDao.upsertDoctors(finalPayload.vetDoctors.map { it.toEntity() })
                }
                if (finalPayload.vetVisits.isNotEmpty()) {
                    clinicDao.upsertVisits(finalPayload.vetVisits.map { it.toEntity() })
                }
            }

            rescheduler.rescheduleAll()

            BackupSummary(
                petsCount = finalPayload.activePetsCount,
                totalRecordsCount = finalPayload.totalRecordsCount
            )
        }
    }
}
