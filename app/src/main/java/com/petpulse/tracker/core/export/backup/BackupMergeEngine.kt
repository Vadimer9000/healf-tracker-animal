package com.petpulse.tracker.core.export.backup

import kotlinx.serialization.json.Json

/**
 * Pure Kotlin backup serialization and conflict-resolution engine (zero Android dependencies).
 */
object BackupMergeEngine {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun encodePayload(payload: PetPulseBackupPayload): String =
        json.encodeToString(PetPulseBackupPayload.serializer(), payload)

    fun decodePayload(rawJson: String): PetPulseBackupPayload =
        json.decodeFromString(PetPulseBackupPayload.serializer(), rawJson)

    fun mergePayloads(
        existing: PetPulseBackupPayload,
        incoming: PetPulseBackupPayload,
        mode: BackupImportMode,
        nowMillis: Long = System.currentTimeMillis()
    ): PetPulseBackupPayload = when (mode) {
        BackupImportMode.REPLACE_ALL -> incoming.copy(
            schemaVersion = PetPulseBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAt = nowMillis
        )

        BackupImportMode.MERGE_BY_UPDATED_AT -> PetPulseBackupPayload(
            schemaVersion = PetPulseBackupPayload.CURRENT_SCHEMA_VERSION,
            exportedAt = nowMillis,
            appVersion = incoming.appVersion.ifBlank { existing.appVersion },
            pets = mergeByUuid(existing.pets, incoming.pets, { it.uuid }, { it.updatedAt }),
            weightRecords = mergeByUuid(existing.weightRecords, incoming.weightRecords, { it.uuid }, { it.updatedAt }),
            temperatureRecords = mergeByUuid(existing.temperatureRecords, incoming.temperatureRecords, { it.uuid }, { it.updatedAt }),
            breathingRecords = mergeByUuid(existing.breathingRecords, incoming.breathingRecords, { it.uuid }, { it.updatedAt }),
            symptomLogs = mergeByUuid(existing.symptomLogs, incoming.symptomLogs, { it.uuid }, { it.updatedAt }),
            treatmentEpisodes = mergeByUuid(existing.treatmentEpisodes, incoming.treatmentEpisodes, { it.uuid }, { it.updatedAt }),
            medicationSchedules = mergeByUuid(existing.medicationSchedules, incoming.medicationSchedules, { it.uuid }, { it.updatedAt }),
            preventativeRecords = mergeByUuid(existing.preventativeRecords, incoming.preventativeRecords, { it.uuid }, { it.updatedAt }),
            foodProfiles = mergeByUuid(existing.foodProfiles, incoming.foodProfiles, { it.uuid }, { it.updatedAt }),
            foodTransitions = mergeByUuid(existing.foodTransitions, incoming.foodTransitions, { it.uuid }, { it.updatedAt }),
            taskActionLogs = mergeByUuid(existing.taskActionLogs, incoming.taskActionLogs, { it.uuid }, { it.updatedAt }),
            vetClinics = mergeByUuid(existing.vetClinics, incoming.vetClinics, { it.uuid }, { it.updatedAt }),
            vetDoctors = mergeByUuid(existing.vetDoctors, incoming.vetDoctors, { it.uuid }, { it.updatedAt }),
            vetVisits = mergeByUuid(existing.vetVisits, incoming.vetVisits, { it.uuid }, { it.updatedAt }),
            customMetrics = mergeByUuid(existing.customMetrics, incoming.customMetrics, { it.uuid }, { it.updatedAt }),
            customMetricRecords = mergeByUuid(existing.customMetricRecords, incoming.customMetricRecords, { it.uuid }, { it.updatedAt }),
            aiChatThreads = mergeByUuid(existing.aiChatThreads, incoming.aiChatThreads, { it.uuid }, { it.updatedAt }),
            aiChatMessages = mergeByUuid(existing.aiChatMessages, incoming.aiChatMessages, { it.uuid }, { it.updatedAt }),
            aiChangeLogs = mergeByUuid(existing.aiChangeLogs, incoming.aiChangeLogs, { it.uuid }, { it.updatedAt }),
            aiAnalysisRecords = mergeByUuid(existing.aiAnalysisRecords, incoming.aiAnalysisRecords, { it.uuid }, { it.createdAt }),
            bundledMediaCount = maxOf(existing.bundledMediaCount, incoming.bundledMediaCount)
        )
    }

    fun <T> mergeByUuid(
        existing: List<T>,
        incoming: List<T>,
        uuidSelector: (T) -> String,
        updatedAtSelector: (T) -> Long
    ): List<T> {
        val merged = LinkedHashMap<String, T>(existing.size + incoming.size)
        existing.forEach { item ->
            val key = uuidSelector(item)
            val prev = merged[key]
            if (prev == null || updatedAtSelector(item) > updatedAtSelector(prev)) {
                merged[key] = item
            }
        }
        incoming.forEach { item ->
            val key = uuidSelector(item)
            val prev = merged[key]
            if (prev == null || updatedAtSelector(item) > updatedAtSelector(prev)) {
                merged[key] = item
            }
        }
        return merged.values.toList()
    }
}
