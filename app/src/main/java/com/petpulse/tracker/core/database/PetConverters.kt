package com.petpulse.tracker.core.database

import androidx.room.TypeConverter
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PetSex
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.SymptomSeverity
import com.petpulse.tracker.core.model.SymptomTag
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.TempMeasurementSite
import com.petpulse.tracker.core.model.WeightUnit
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class PetConverters {
    private val stringListSerializer = ListSerializer(String.serializer())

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
}
