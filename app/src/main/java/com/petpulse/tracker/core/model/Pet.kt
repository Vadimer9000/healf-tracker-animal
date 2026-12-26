package com.petpulse.tracker.core.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
@Serializable
data class Pet(
    val uuid: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    val name: String,
    val species: PetSpecies,
    val customSpeciesName: String? = null,
    val breed: String? = null,
    val sex: PetSex = PetSex.UNKNOWN,
    val isNeutered: Boolean = false,
    val birthDateEpochDay: Long? = null,
    val isBirthDateApproximate: Boolean = false,
    val photoPath: String? = null,
    val accentColorIndex: Int = 0,
    val microchipNumber: String? = null,
    val bloodType: String? = null,
    val allergies: String? = null,
    val chronicConditions: String? = null,
    val vetNotes: String? = null,
    val weightUnit: WeightUnit,
    val customTempMin: Float? = null,
    val customTempMax: Float? = null,
    val customWeightDropPercent: Float? = null,
    val targetWeightMinGrams: Float? = null,
    val targetWeightMaxGrams: Float? = null,
    val enabledModules: Set<PetModule>,
    val latestWeightGrams: Float? = null,
    val latestTempCelsius: Float? = null,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    val ownerUserId: String? = null
) {
    val displaySpecies: String
        get() = if (species == PetSpecies.CUSTOM && !customSpeciesName.isNullOrBlank()) {
            customSpeciesName.trim()
        } else {
            species.labelRu
        }

    val effectiveTempRange: ClosedFloatingPointRange<Float>
        get() {
            val preset = SpeciesPresets.forSpecies(species)
            val min = customTempMin ?: preset.tempNormalMin
            val max = customTempMax ?: preset.tempNormalMax
            return if (min <= max) min..max else preset.tempNormalMin..preset.tempNormalMax
        }

    val effectiveWeightDropPercent: Float
        get() = customWeightDropPercent ?: SpeciesPresets.forSpecies(species).weightDropAlertPercent

    val effectiveWeightRangeGrams: ClosedFloatingPointRange<Float>?
        get() = if (targetWeightMinGrams != null && targetWeightMaxGrams != null && targetWeightMinGrams <= targetWeightMaxGrams) {
            targetWeightMinGrams..targetWeightMaxGrams
        } else {
            null
        }

    val latestWeightInUnit: Float?
        get() = latestWeightGrams?.let { grams ->
            when (weightUnit) {
                WeightUnit.GRAMS -> grams
                WeightUnit.KILOGRAMS -> grams / 1000f
            }
        }

    val formattedLatestWeight: String?
        get() = latestWeightGrams?.let { WeightFormatter.formatFromGrams(it, weightUnit) }

    val formattedLatestTemp: String?
        get() = latestTempCelsius?.let { String.format(Locale.US, "%.1f °C", it) }

    val neuteredStatusRu: String
        get() = when {
            !isNeutered -> when (sex) {
                PetSex.FEMALE -> "Не стерилизована"
                PetSex.MALE -> "Не кастрирован"
                PetSex.UNKNOWN -> "Не указано"
            }
            sex == PetSex.FEMALE -> "Стерилизована"
            sex == PetSex.MALE -> "Кастрирован"
            else -> "Стерилизован(а)"
        }
}

object WeightFormatter {
    private fun exactDecimal(value: Float): BigDecimal = BigDecimal(value.toString())

    fun toGrams(valueInUnit: Float, unit: WeightUnit): Float = when (unit) {
        WeightUnit.GRAMS -> exactDecimal(valueInUnit).setScale(1, RoundingMode.HALF_UP).toFloat()
        WeightUnit.KILOGRAMS -> exactDecimal(valueInUnit)
            .multiply(BigDecimal.valueOf(1000L))
            .setScale(1, RoundingMode.HALF_UP)
            .toFloat()
    }

    fun fromGrams(grams: Float, unit: WeightUnit): Float = when (unit) {
        WeightUnit.GRAMS -> exactDecimal(grams).setScale(1, RoundingMode.HALF_UP).toFloat()
        WeightUnit.KILOGRAMS -> exactDecimal(grams)
            .divide(BigDecimal.valueOf(1000L), 3, RoundingMode.HALF_UP)
            .toFloat()
    }

    fun formatFromGrams(grams: Float, unit: WeightUnit): String = when (unit) {
        WeightUnit.GRAMS -> "${grams.roundToInt()} ${unit.symbolRu}"
        WeightUnit.KILOGRAMS -> {
            val kg = exactDecimal(grams)
                .divide(BigDecimal.valueOf(1000L), 2, RoundingMode.HALF_UP)
                .stripTrailingZeros()
            val formatted = if (kg.compareTo(BigDecimal.ZERO) == 0) "0" else kg.toPlainString()
            "$formatted ${unit.symbolRu}"
        }
    }
}
