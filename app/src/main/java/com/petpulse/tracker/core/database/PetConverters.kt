package com.petpulse.tracker.core.database

import androidx.room.TypeConverter
import com.petpulse.tracker.core.model.ClinicSpecialization
import com.petpulse.tracker.core.model.EpisodeStatus
import com.petpulse.tracker.core.model.FoodAmountUnit
import com.petpulse.tracker.core.model.FoodReaction
import com.petpulse.tracker.core.model.MedicationRoute
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PetSex
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.model.SchedulePattern
import com.petpulse.tracker.core.model.SkipReason
import com.petpulse.tracker.core.model.SymptomSeverity
import com.petpulse.tracker.core.model.SymptomTag
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.TaskActionStatus
import com.petpulse.tracker.core.model.TaskSourceType
import com.petpulse.tracker.core.model.TempMeasurementSite
import com.petpulse.tracker.core.model.WeightUnit
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class PetConverters {
    private val stringListSerializer = ListSerializer(String.serializer())
    private val intListSerializer = ListSerializer(Int.serializer())

    @TypeConverter
    fun fromPetSpecies(value: PetSpecies): String = value.name

    @TypeConverter
    fun toPetSpecies(raw: String): PetSpecies =
        PetSpecies.entries.firstOrNull { it.name == raw } ?: PetSpecies.CUSTOM

    @TypeConverter
    fun fromPetSex(value: PetSex): String = value.name

    @TypeConverter
    fun toPetSex(raw: String): PetSex =
        PetSex.entries.firstOrNull { it.name == raw } ?: PetSex.UNKNOWN

    @TypeConverter
    fun fromWeightUnit(value: WeightUnit): String = value.name

    @TypeConverter
    fun toWeightUnit(raw: String): WeightUnit =
        WeightUnit.entries.firstOrNull { it.name == raw } ?: WeightUnit.KILOGRAMS

    @TypeConverter
    fun fromSyncStatus(value: SyncStatus): String = value.name

    @TypeConverter
    fun toSyncStatus(raw: String): SyncStatus =
        SyncStatus.entries.firstOrNull { it.name == raw } ?: SyncStatus.LOCAL_ONLY

    @TypeConverter
    fun fromPetModules(modules: Set<PetModule>): String =
        modules.joinToString(separator = ",") { it.name }

    @TypeConverter
    fun toPetModules(raw: String): Set<PetModule> {
        if (raw.isBlank()) return emptySet()
        return raw.split(',')
            .mapNotNull { name ->
                val trimmed = name.trim()
                PetModule.entries.firstOrNull { it.name == trimmed }
            }
            .toCollection(linkedSetOf())
    }

    @TypeConverter
    fun fromTempMeasurementSite(value: TempMeasurementSite): String = value.name

    @TypeConverter
    fun toTempMeasurementSite(raw: String): TempMeasurementSite =
        TempMeasurementSite.entries.firstOrNull { it.name == raw } ?: TempMeasurementSite.OTHER

    @TypeConverter
    fun fromSymptomSeverity(value: SymptomSeverity): String = value.name

    @TypeConverter
    fun toSymptomSeverity(raw: String): SymptomSeverity =
        SymptomSeverity.entries.firstOrNull { it.name == raw } ?: SymptomSeverity.MILD

    @TypeConverter
    fun fromSymptomTags(tags: Set<SymptomTag>): String =
        tags.joinToString(separator = ",") { it.name }

    @TypeConverter
    fun toSymptomTags(raw: String): Set<SymptomTag> {
        if (raw.isBlank()) return emptySet()
        return raw.split(',')
            .mapNotNull { name ->
                val trimmed = name.trim()
                SymptomTag.entries.firstOrNull { it.name == trimmed }
            }
            .toCollection(linkedSetOf())
    }

    @TypeConverter
    fun fromStringList(paths: List<String>): String =
        if (paths.isEmpty()) "[]" else Json.encodeToString(stringListSerializer, paths)

    @TypeConverter
    fun toStringList(raw: String): List<String> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        return runCatching {
            Json.decodeFromString(stringListSerializer, raw)
        }.getOrElse {
            raw.split('|').mapNotNull { it.trim().takeIf(String::isNotEmpty) }
        }
    }

    @TypeConverter
    fun fromIntList(values: List<Int>): String =
        if (values.isEmpty()) "[]" else Json.encodeToString(intListSerializer, values)

    @TypeConverter
    fun toIntList(raw: String): List<Int> {
        if (raw.isBlank() || raw == "[]") return emptyList()
        return runCatching {
            Json.decodeFromString(intListSerializer, raw)
        }.getOrElse {
            raw.split(',').mapNotNull { it.trim().toIntOrNull() }
        }
    }

    @TypeConverter
    fun fromEpisodeStatus(value: EpisodeStatus): String = value.name

    @TypeConverter
    fun toEpisodeStatus(raw: String): EpisodeStatus =
        EpisodeStatus.entries.firstOrNull { it.name == raw } ?: EpisodeStatus.ACTIVE

    @TypeConverter
    fun fromMedicationRoute(value: MedicationRoute): String = value.name

    @TypeConverter
    fun toMedicationRoute(raw: String): MedicationRoute =
        MedicationRoute.entries.firstOrNull { it.name == raw } ?: MedicationRoute.ORAL

    @TypeConverter
    fun fromSchedulePattern(value: SchedulePattern): String = value.name

    @TypeConverter
    fun toSchedulePattern(raw: String): SchedulePattern =
        SchedulePattern.entries.firstOrNull { it.name == raw } ?: SchedulePattern.DAILY_FIXED_TIMES

    @TypeConverter
    fun fromReminderPriority(value: ReminderPriority): String = value.name

    @TypeConverter
    fun toReminderPriority(raw: String): ReminderPriority =
        ReminderPriority.entries.firstOrNull { it.name == raw } ?: ReminderPriority.REGULAR

    @TypeConverter
    fun fromPreventativeType(value: PreventativeType): String = value.name

    @TypeConverter
    fun toPreventativeType(raw: String): PreventativeType =
        PreventativeType.entries.firstOrNull { it.name == raw } ?: PreventativeType.OTHER

    @TypeConverter
    fun fromFoodAmountUnit(value: FoodAmountUnit): String = value.name

    @TypeConverter
    fun toFoodAmountUnit(raw: String): FoodAmountUnit =
        FoodAmountUnit.entries.firstOrNull { it.name == raw } ?: FoodAmountUnit.GRAMS

    @TypeConverter
    fun fromFoodReaction(value: FoodReaction): String = value.name

    @TypeConverter
    fun toFoodReaction(raw: String): FoodReaction =
        FoodReaction.entries.firstOrNull { it.name == raw } ?: FoodReaction.GOOD

    @TypeConverter
    fun fromTaskSourceType(value: TaskSourceType): String = value.name

    @TypeConverter
    fun toTaskSourceType(raw: String): TaskSourceType =
        TaskSourceType.entries.firstOrNull { it.name == raw } ?: TaskSourceType.MEDICATION

    @TypeConverter
    fun fromTaskActionStatus(value: TaskActionStatus): String = value.name

    @TypeConverter
    fun toTaskActionStatus(raw: String): TaskActionStatus =
        TaskActionStatus.entries.firstOrNull { it.name == raw } ?: TaskActionStatus.COMPLETED

    @TypeConverter
    fun fromSkipReason(value: SkipReason?): String? = value?.name

    @TypeConverter
    fun toSkipReason(raw: String?): SkipReason? =
        raw?.let { name -> SkipReason.entries.firstOrNull { it.name == name } }

    @TypeConverter
    fun fromClinicSpecializations(specs: Set<ClinicSpecialization>): String =
        specs.joinToString(separator = ",") { it.name }

    @TypeConverter
    fun toClinicSpecializations(raw: String): Set<ClinicSpecialization> {
        if (raw.isBlank()) return emptySet()
        return raw.split(',')
            .mapNotNull { name ->
                val trimmed = name.trim()
                ClinicSpecialization.entries.firstOrNull { it.name == trimmed }
            }
            .toCollection(linkedSetOf())
    }
}
