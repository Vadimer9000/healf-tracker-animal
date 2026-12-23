package com.petpulse.tracker.feature.ai

import com.petpulse.tracker.core.model.MedicationRoute
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.model.SchedulePattern
import com.petpulse.tracker.core.network.api.AnamnesisResponseDto
import com.petpulse.tracker.core.network.api.AnalyzeDocumentResponseDto
import com.petpulse.tracker.core.network.api.ApiJson
import com.petpulse.tracker.core.network.api.ProposedMedicationDraftDto
import com.petpulse.tracker.core.ui.components.DosageUnit

/**
 * Pure Kotlin mapper from backend AI DTOs to Android domain schedules (zero Android dependencies).
 */
object AiDraftMapper {
    const val DEFAULT_FALLBACK_TIME_MINUTES = 9 * 60 // 09:00

    fun decodeAnalyzeResponse(rawJson: String): AnalyzeDocumentResponseDto =
        ApiJson.instance.decodeFromString(AnalyzeDocumentResponseDto.serializer(), rawJson)

    fun decodeAnamnesisResponse(rawJson: String): AnamnesisResponseDto =
        ApiJson.instance.decodeFromString(AnamnesisResponseDto.serializer(), rawJson)

    fun mapDosageUnit(raw: String): DosageUnit =
        when (raw.trim().uppercase()) {
            "ML" -> DosageUnit.ML
            "TABLET", "TAB", "TABLETS" -> DosageUnit.TABLET
            "DROP", "DROPS" -> DosageUnit.DROP
            "GRAM", "GRAMS", "G" -> DosageUnit.GRAM
            else -> DosageUnit.ML
        }

    fun mapRoute(raw: String): MedicationRoute =
        MedicationRoute.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
            ?: MedicationRoute.ORAL

    fun mapPattern(raw: String): SchedulePattern =
        SchedulePattern.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
            ?: SchedulePattern.DAILY_FIXED_TIMES

    fun mapPriority(raw: String): ReminderPriority =
        ReminderPriority.entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
            ?: ReminderPriority.REGULAR

    fun toMedicationSchedule(
        draft: ProposedMedicationDraftDto,
        petUuid: String,
        episodeUuid: String?,
        startDateEpochDay: Long,
        uuid: String,
        nowMillis: Long
    ): MedicationSchedule {
        val unit = mapDosageUnit(draft.dosageUnitName)
        val route = mapRoute(draft.route)
        val pattern = mapPattern(draft.pattern)
        val priority = mapPriority(draft.priority)

        val cleanTimes = draft.timesOfDayMinutes
            .filter { it in 0..1439 }
            .distinct()
            .sorted()
            .ifEmpty {
                if (pattern == SchedulePattern.DAILY_FIXED_TIMES) {
                    listOf(DEFAULT_FALLBACK_TIME_MINUTES)
                } else {
                    emptyList()
                }
            }

        val endDateEpochDay = draft.durationDays
            ?.takeIf { it > 0 }
            ?.let { days -> startDateEpochDay + (days - 1).toLong() }

        val safeDosageValue = draft.dosageValue.takeIf { it.isFinite() && it > 0f } ?: unit.minValue.toFloat()

        return MedicationSchedule(
            uuid = uuid,
            petUuid = petUuid,
            episodeUuid = episodeUuid,
            medicationName = draft.medicationName.trim(),
            dosageDisplay = draft.dosageDisplay.trim(),
            dosageValue = safeDosageValue,
            dosageUnitName = unit.name,
            route = route,
            pattern = pattern,
            timesOfDayMinutes = cleanTimes,
            intervalHours = if (pattern == SchedulePattern.INTERVAL_HOURS) {
                (draft.intervalHours ?: 12).coerceIn(1, 168)
            } else {
                draft.intervalHours
            },
            intervalDays = if (pattern == SchedulePattern.EVERY_N_DAYS) {
                (draft.intervalDays ?: 2).coerceIn(1, 365)
            } else {
                draft.intervalDays
            },
            startDateEpochDay = startDateEpochDay,
            endDateEpochDay = endDateEpochDay,
            priority = priority,
            instructions = draft.instructions?.trim()?.takeIf { it.isNotEmpty() },
            isActive = true,
            createdAt = nowMillis,
            updatedAt = nowMillis,
            isDeleted = false
        )
    }
}
