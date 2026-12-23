package com.petpulse.tracker.core.ui.components

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class RulerZone {
    NORMAL,
    CAUTION,
    ALERT
}

object RulerPickerLogic {

    private fun exactDecimal(value: Float): BigDecimal =
        BigDecimal(value.toString())

    fun roundToDecimals(value: Float, decimals: Int): Float {
        val scale = decimals.coerceIn(0, 6)
        return exactDecimal(value).setScale(scale, RoundingMode.HALF_UP).toFloat()
    }

    fun totalTicks(minValue: Float, maxValue: Float, step: Float): Int {
        require(step > 0f) { "step must be positive" }
        require(maxValue >= minValue) { "maxValue must be >= minValue" }
        val minD = exactDecimal(minValue)
        val maxD = exactDecimal(maxValue)
        val stepD = exactDecimal(step)
        val span = maxD.subtract(minD)
        val count = span.divide(stepD, 6, RoundingMode.HALF_UP).toDouble().roundToInt()
        return max(1, count + 1)
    }

    fun decimalPlaces(step: Float): Int {
        val bd = exactDecimal(step).stripTrailingZeros()
        return max(0, bd.scale())
    }

    fun indexToValue(index: Int, minValue: Float, maxValue: Float, step: Float): Float {
        require(step > 0f) { "step must be positive" }
        val maxIndex = totalTicks(minValue, maxValue, step) - 1
        val clampedIndex = index.coerceIn(0, maxIndex)
        val scale = decimalPlaces(step)
        val computed = exactDecimal(minValue)
            .add(exactDecimal(step).multiply(BigDecimal.valueOf(clampedIndex.toLong())))
            .setScale(scale, RoundingMode.HALF_UP)
        val maxBd = exactDecimal(maxValue)
        return if (computed > maxBd) maxValue else computed.toFloat()
    }

    fun valueToIndex(value: Float, minValue: Float, maxValue: Float, step: Float): Int {
        require(step > 0f) { "step must be positive" }
        val maxIndex = totalTicks(minValue, maxValue, step) - 1
        val clampedValue = value.coerceIn(minValue, maxValue)
        val rawIndex = exactDecimal(clampedValue)
            .subtract(exactDecimal(minValue))
            .divide(exactDecimal(step), 6, RoundingMode.HALF_UP)
            .toDouble()
            .roundToInt()
        return rawIndex.coerceIn(0, maxIndex)
    }

    fun snapToStep(value: Float, minValue: Float, maxValue: Float, step: Float): Float {
        val index = valueToIndex(value, minValue, maxValue, step)
        return indexToValue(index, minValue, maxValue, step)
    }

    fun classifyZone(
        value: Float,
        normalRange: ClosedFloatingPointRange<Float>,
        cautionMargin: Float
    ): RulerZone {
        val eps = 1e-4f
        if (value >= normalRange.start - eps && value <= normalRange.endInclusive + eps) {
            return RulerZone.NORMAL
        }
        val margin = max(0f, cautionMargin)
        val distance = if (value < normalRange.start) {
            normalRange.start - value
        } else {
            value - normalRange.endInclusive
        }
        return if (distance <= margin + eps) RulerZone.CAUTION else RulerZone.ALERT
    }

    fun formatValue(
        value: Float,
        step: Float,
        unit: String,
        decimals: Int? = null
    ): String {
        val scale = (decimals ?: decimalPlaces(step)).coerceIn(0, 6)
        val rounded = exactDecimal(value).setScale(scale, RoundingMode.HALF_UP)
        val stripped = rounded.stripTrailingZeros()
        val formatted = if (stripped.compareTo(BigDecimal.ZERO) == 0) {
            "0"
        } else {
            stripped.toPlainString()
        }
        return if (unit.isBlank()) formatted else "$formatted $unit"
    }

    fun isMajorTick(index: Int, majorEvery: Int): Boolean =
        majorEvery > 0 && index % majorEvery == 0

    fun isMidTick(index: Int, majorEvery: Int): Boolean =
        majorEvery >= 2 && majorEvery % 2 == 0 && index % (majorEvery / 2) == 0 && !isMajorTick(index, majorEvery)

    fun defaultCautionMargin(normalRange: ClosedFloatingPointRange<Float>, step: Float): Float {
        val width = abs(normalRange.endInclusive - normalRange.start)
        return max(step * 4f, width * 0.35f)
    }
}
