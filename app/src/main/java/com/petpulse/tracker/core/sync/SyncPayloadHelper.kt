package com.petpulse.tracker.core.sync

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

/**
 * Pure Kotlin helpers for delta-sync entity registry, file reference rewriting,
 * MIME detection and LWW conflict resolution (zero Android dependencies).
 */
object SyncPayloadHelper {
    const val FILE_REF_PREFIX = "petpulse-file://"

    // Strict 19 entityType names matching backend/app/config.py
    const val ENTITY_PETS = "pets"
    const val ENTITY_WEIGHT_RECORDS = "weightRecords"
    const val ENTITY_TEMPERATURE_RECORDS = "temperatureRecords"
    const val ENTITY_BREATHING_RECORDS = "breathingRecords"
    const val ENTITY_SYMPTOM_LOGS = "symptomLogs"
    const val ENTITY_TREATMENT_EPISODES = "treatmentEpisodes"
    const val ENTITY_MEDICATION_SCHEDULES = "medicationSchedules"
    const val ENTITY_PREVENTATIVE_RECORDS = "preventativeRecords"
    const val ENTITY_FOOD_PROFILES = "foodProfiles"
    const val ENTITY_FOOD_TRANSITIONS = "foodTransitions"
    const val ENTITY_TASK_ACTION_LOGS = "taskActionLogs"
    const val ENTITY_VET_CLINICS = "vetClinics"
    const val ENTITY_VET_DOCTORS = "vetDoctors"
    const val ENTITY_VET_VISITS = "vetVisits"
    const val ENTITY_AI_CHAT_THREADS = "aiChatThreads"
    const val ENTITY_AI_CHAT_MESSAGES = "aiChatMessages"
    const val ENTITY_AI_CHANGE_LOGS = "aiChangeLogs"
    const val ENTITY_CUSTOM_METRICS = "customMetrics"
    const val ENTITY_CUSTOM_METRIC_RECORDS = "customMetricRecords"

    val ALL_ENTITY_TYPES: List<String> = listOf(
        ENTITY_PETS,
        ENTITY_WEIGHT_RECORDS,
        ENTITY_TEMPERATURE_RECORDS,
        ENTITY_BREATHING_RECORDS,
        ENTITY_SYMPTOM_LOGS,
        ENTITY_TREATMENT_EPISODES,
        ENTITY_MEDICATION_SCHEDULES,
        ENTITY_PREVENTATIVE_RECORDS,
        ENTITY_FOOD_PROFILES,
        ENTITY_FOOD_TRANSITIONS,
        ENTITY_TASK_ACTION_LOGS,
        ENTITY_VET_CLINICS,
        ENTITY_VET_DOCTORS,
        ENTITY_VET_VISITS,
        ENTITY_AI_CHAT_THREADS,
        ENTITY_AI_CHAT_MESSAGES,
        ENTITY_AI_CHANGE_LOGS,
        ENTITY_CUSTOM_METRICS,
        ENTITY_CUSTOM_METRIC_RECORDS
    )

    private val FILE_FIELDS_BY_ENTITY: Map<String, List<String>> = mapOf(
        ENTITY_PETS to listOf("photoPath"),
        ENTITY_SYMPTOM_LOGS to listOf("photoPaths"),
        ENTITY_PREVENTATIVE_RECORDS to listOf("stickerPhotoPath"),
        ENTITY_VET_VISITS to listOf("attachmentPaths"),
        ENTITY_AI_CHAT_MESSAGES to listOf("audioPath", "attachmentPaths")
    )

    fun fileFieldsFor(entityType: String): List<String> =
        FILE_FIELDS_BY_ENTITY[entityType].orEmpty()

    fun folderNameFor(entityType: String): String = when (entityType) {
        ENTITY_PETS -> "pet_photos"
        ENTITY_SYMPTOM_LOGS -> "symptom_photos"
        ENTITY_PREVENTATIVE_RECORDS -> "vaccine_stickers"
        ENTITY_VET_VISITS -> "visit_attachments"
        ENTITY_AI_CHAT_MESSAGES -> "ai_chat_attachments"
        else -> "synced_files"
    }

    fun isRemoteFileRef(value: String): Boolean = value.startsWith(FILE_REF_PREFIX)

    fun extractRemoteFileId(value: String): String? =
        if (isRemoteFileRef(value)) value.removePrefix(FILE_REF_PREFIX).takeIf { it.isNotBlank() } else null

    fun toRemoteFileRef(fileId: String): String = "$FILE_REF_PREFIX$fileId"

    fun guessMimeType(path: String): String {
        val lower = path.lowercase()
        return when {
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".pdf") -> "application/pdf"
            lower.endsWith(".m4a") -> "audio/mp4"
            lower.endsWith(".aac") -> "audio/aac"
            lower.endsWith(".ogg") -> "audio/ogg"
            lower.endsWith(".webm") -> "audio/webm"
            lower.endsWith(".wav") -> "audio/wav"
            lower.endsWith(".mp3") -> "audio/mpeg"
            else -> "image/jpeg"
        }
    }

    fun extensionForMimeOrName(mimeType: String?, fileId: String): String {
        val lowerId = fileId.lowercase()
        val lowerMime = mimeType?.lowercase().orEmpty()
        return when {
            lowerId.endsWith(".pdf") || lowerMime == "application/pdf" -> ".pdf"
            lowerId.endsWith(".png") || lowerMime == "image/png" -> ".png"
            lowerId.endsWith(".webp") || lowerMime == "image/webp" -> ".webp"
            lowerId.endsWith(".m4a") || lowerMime in setOf("audio/mp4", "audio/m4a", "audio/x-m4a") -> ".m4a"
            lowerId.endsWith(".aac") || lowerMime == "audio/aac" -> ".aac"
            lowerId.endsWith(".ogg") || lowerMime == "audio/ogg" -> ".ogg"
            lowerId.endsWith(".webm") || lowerMime == "audio/webm" -> ".webm"
            lowerId.endsWith(".wav") || lowerMime in setOf("audio/wav", "audio/x-wav") -> ".wav"
            lowerId.endsWith(".mp3") || lowerMime == "audio/mpeg" -> ".mp3"
            else -> ".jpg"
        }
    }

    /**
     * Last-Write-Wins rule matching backend API_CONTRACT.md:
     * incoming.updatedAt >= existing.updatedAt overwrites local state.
     */
    fun shouldApplyIncoming(incomingUpdatedAt: Long, localUpdatedAt: Long?): Boolean =
        localUpdatedAt == null || incomingUpdatedAt >= localUpdatedAt

    suspend fun transformFileFields(
        entityType: String,
        payload: JsonObject,
        transformer: suspend (String) -> String
    ): JsonObject {
        val fields = fileFieldsFor(entityType)
        if (fields.isEmpty()) return payload
        val mutable = LinkedHashMap<String, JsonElement>(payload.size)
        for ((key, value) in payload) {
            if (key !in fields) {
                mutable[key] = value
                continue
            }
            mutable[key] = when (value) {
                is JsonPrimitive -> {
                    if (value.isString && value.content.isNotBlank()) {
                        JsonPrimitive(transformer(value.content))
                    } else {
                        value
                    }
                }
                is JsonArray -> {
                    val mapped = value.map { element ->
                        if (element is JsonPrimitive && element.isString && element.content.isNotBlank()) {
                            JsonPrimitive(transformer(element.content))
                        } else {
                            element
                        }
                    }
                    JsonArray(mapped)
                }
                else -> value
            }
        }
        return JsonObject(mutable)
    }

    fun extractPayloadString(payload: JsonObject, key: String): String? {
        val el = payload[key] as? JsonPrimitive ?: return null
        return if (el.isString) el.jsonPrimitive.content.takeIf { it.isNotBlank() } else null
    }
}
