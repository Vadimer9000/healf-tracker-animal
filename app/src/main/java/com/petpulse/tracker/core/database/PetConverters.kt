package com.petpulse.tracker.core.database

import androidx.room.TypeConverter
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PetSex
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.WeightUnit

class PetConverters {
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
}
