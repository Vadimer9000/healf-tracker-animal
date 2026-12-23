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

    fun totalTicks(minValue: Float, maxValue: Float, step: Float): Int {
        require(step > 0f) { "step must be positive" }
        require(maxValue >= minValue) { "maxValue must be >= minValue" }
        val minD = BigDecimal.valueOf(minValue.toDouble())
        val maxD = BigDecimal.valueOf(maxValue.toDouble())
        val stepD = BigDecimal.valueOf(step.toDouble())
        val span = maxD.subtract(minD)
        val count = span.divide(stepD, 6, RoundingMode.HALF_UP).toDouble().roundToInt()
        return max(1, count + 1)
    }

    fun decimalPlaces(step: Float): Int {
        val bd = BigDecimal.valueOf(step.toDouble()).stripTrailingZeros()
        return max(0, bd.scale())
    }

    fun indexToValue(index: Int, minValue: Float, maxValue: Float, step: Float): Float {
        require(step > 0f) { "step must be positive" }
        val maxIndex = totalTicks(minValue, maxValue, step) - 1
        val clampedIndex = index.coerceIn(0, maxIndex)
        val scale = decimalPlaces(step)
        val computed = BigDecimal.valueOf(minValue.toDouble())
            .add(BigDecimal.valueOf(step.toDouble()).multiply(BigDecimal.valueOf(clampedIndex.toLong())))
            .setScale(scale, RoundingMode.HALF_UP)
        val maxBd = BigDecimal.valueOf(maxValue.toDouble())
        return if (computed > maxBd) maxValue else computed.toFloat()
    }

    fun valueToIndex(value: Float, minValue: Float, maxValue: Float, step: Float): Int {
        require(step > 0f) { "step must be positive" }
        val maxIndex = totalTicks(minValue, maxValue, step) - 1
        val clampedValue = value.coerceIn(minValue, maxValue)
        val rawIndex = BigDecimal.valueOf(clampedValue.toDouble())
            .subtract(BigDecimal.valueOf(minValue.toDouble()))
            .divide(BigDecimal.valueOf(step.toDouble()), 6, RoundingMode.HALF_UP)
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

    fun formatValue(value: Float, step: Float, unit: String): String {
        val scale = decimalPlaces(step)
        val formatted = if (scale == 0) {
            value.roundToInt().toString()
        } else {
            BigDecimal.valueOf(value.toDouble())
                .setScale(scale, RoundingMode.HALF_UP)
                .toPlainString()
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
