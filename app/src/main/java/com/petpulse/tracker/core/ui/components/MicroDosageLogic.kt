package com.petpulse.tracker.core.ui.components

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

enum class DosageUnit(
    val labelRu: String,
    val fineStep: Double,
    val minValue: Double,
    val maxValue: Double,
    val decimalScale: Int
) {
    ML("мл", fineStep = 0.01, minValue = 0.01, maxValue = 50.0, decimalScale = 2),
    TABLET("табл", fineStep = 0.125, minValue = 0.0625, maxValue = 10.0, decimalScale = 4),
    DROP("капли", fineStep = 1.0, minValue = 1.0, maxValue = 100.0, decimalScale = 0),
    GRAM("г", fineStep = 0.05, minValue = 0.05, maxValue = 500.0, decimalScale = 2)
}

data class DosagePreset(
    val label: String,
    val value: Double,
    val unit: DosageUnit
)

object MicroDosageLogic {

    val defaultPresets: List<DosagePreset> = listOf(
        DosagePreset("0.02 мл", 0.02, DosageUnit.ML),
        DosagePreset("0.05 мл", 0.05, DosageUnit.ML),
        DosagePreset("0.1 мл", 0.1, DosageUnit.ML),
        DosagePreset("0.2 мл", 0.2, DosageUnit.ML),
        DosagePreset("0.5 мл", 0.5, DosageUnit.ML),
        DosagePreset("1 мл", 1.0, DosageUnit.ML),
        DosagePreset("1/16 табл", 0.0625, DosageUnit.TABLET),
        DosagePreset("1/8 табл", 0.125, DosageUnit.TABLET),
        DosagePreset("1/4 табл", 0.25, DosageUnit.TABLET),
        DosagePreset("1/2 табл", 0.5, DosageUnit.TABLET),
        DosagePreset("1 табл", 1.0, DosageUnit.TABLET),
        DosagePreset("1 капля", 1.0, DosageUnit.DROP),
        DosagePreset("2 капли", 2.0, DosageUnit.DROP),
        DosagePreset("3 капли", 3.0, DosageUnit.DROP),
        DosagePreset("5 капель", 5.0, DosageUnit.DROP),
        DosagePreset("0.25 г", 0.25, DosageUnit.GRAM),
        DosagePreset("0.5 г", 0.5, DosageUnit.GRAM),
        DosagePreset("1 г", 1.0, DosageUnit.GRAM),
        DosagePreset("5 г", 5.0, DosageUnit.GRAM)
    )

    fun presetsForUnit(unit: DosageUnit): List<DosagePreset> =
        defaultPresets.filter { it.unit == unit }

    fun clampAndRound(value: Double, unit: DosageUnit): Double {
        val clamped = value.coerceIn(unit.minValue, unit.maxValue)
        if (unit == DosageUnit.TABLET) {
            // Preserve 1/16 tablet microdoses (common for rodents) instead of rounding UP 2x to 1/8
            val sixteenths = (clamped / 0.0625).roundToInt().coerceAtLeast(1)
            return BigDecimal.valueOf(sixteenths * 0.0625)
                .setScale(4, RoundingMode.HALF_UP)
                .toDouble()
        }
        val stepCount = (clamped / unit.fineStep).roundToInt().coerceAtLeast(1)
        val snapped = BigDecimal.valueOf(unit.fineStep)
            .multiply(BigDecimal.valueOf(stepCount.toLong()))
            .setScale(unit.decimalScale, RoundingMode.HALF_UP)
            .toDouble()
        return snapped.coerceIn(unit.minValue, unit.maxValue)
    }

    fun stepDosage(current: Double, unit: DosageUnit, deltaSteps: Int): Double {
        val next = BigDecimal.valueOf(current)
            .add(BigDecimal.valueOf(unit.fineStep).multiply(BigDecimal.valueOf(deltaSteps.toLong())))
            .toDouble()
        return clampAndRound(next, unit)
    }

    fun formatValue(value: Double, unit: DosageUnit): String {
        return when (unit) {
            DosageUnit.TABLET -> formatTabletFraction(value)
            DosageUnit.DROP -> value.roundToInt().toString()
            DosageUnit.ML, DosageUnit.GRAM -> {
                BigDecimal.valueOf(value)
                    .setScale(unit.decimalScale, RoundingMode.HALF_UP)
                    .stripTrailingZeros()
                    .toPlainString()
            }
        }
    }

    fun formatWithUnit(value: Double, unit: DosageUnit): String {
        val label = if (unit == DosageUnit.DROP) pluralDropsRu(value.roundToInt()) else unit.labelRu
        return "${formatValue(value, unit)} $label"
    }

    fun defaultValueForUnit(unit: DosageUnit): Double = when (unit) {
        DosageUnit.ML -> 0.1
        DosageUnit.TABLET -> 0.5
        DosageUnit.DROP -> 1.0
        DosageUnit.GRAM -> 0.5
    }

    private fun pluralDropsRu(count: Int): String {
        val absMod100 = abs(count) % 100
        val absMod10 = abs(count) % 10
        return when {
            absMod100 in 11..14 -> "капель"
            absMod10 == 1 -> "капля"
            absMod10 in 2..4 -> "капли"
            else -> "капель"
        }
    }

    private fun formatTabletFraction(value: Double): String {
        val totalSixteenths = (value * 16.0).roundToInt()
        val whole = totalSixteenths / 16
        val rem = totalSixteenths % 16
        if (rem == 0) return whole.toString()

        val g = gcd(rem, 16)
        val num = rem / g
        val den = 16 / g
        val frac = "$num/$den"
        return if (whole > 0) "$whole $frac" else frac
    }

    private fun gcd(a: Int, b: Int): Int {
        var x = abs(a)
        var y = abs(b)
        while (y != 0) {
            val t = x % y
            x = y
            y = t
        }
        return if (x == 0) 1 else x
    }

    /**
     * Parses user dosage strings such as "0.05", "0,05", "1/4", "1 1/2".
     */
    fun parseInput(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null

        // Mixed fraction e.g. "1 1/2"
        val mixedMatch = Regex("""^(\d+)\s+(\d+)/(\d+)$""").matchEntire(normalized)
        if (mixedMatch != null) {
            val whole = mixedMatch.groupValues[1].toDoubleOrNull() ?: return null
            val num = mixedMatch.groupValues[2].toDoubleOrNull() ?: return null
            val den = mixedMatch.groupValues[3].toDoubleOrNull() ?: return null
            if (den == 0.0) return null
            return whole + (num / den)
        }

        // Simple fraction e.g. "1/8"
        val fracMatch = Regex("""^(\d+)/(\d+)$""").matchEntire(normalized)
        if (fracMatch != null) {
            val num = fracMatch.groupValues[1].toDoubleOrNull() ?: return null
            val den = fracMatch.groupValues[2].toDoubleOrNull() ?: return null
            if (den == 0.0) return null
            return num / den
        }

        val parsed = normalized.toDoubleOrNull() ?: return null
        return if (parsed.isFinite() && parsed > 0.0) {
            if (floor(parsed) == parsed && parsed > 1000.0) null else parsed
        } else {
            null
        }
    }
}
