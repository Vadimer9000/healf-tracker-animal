package com.petpulse.tracker.feature.medcard

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round

data class ChartAxisScale(
    val min: Float,
    val max: Float,
    val step: Float,
    val ticks: List<Float>
)

/**
 * Computes human-friendly Y-axis bounds and 3 evenly spaced ticks (top, mid, bottom)
 * so single-point charts like 21 kg display 21.5 / 21 / 20.5 instead of 21.29 / 21.00 / 20.71.
 */
object ChartAxisMath {

    fun computeScale(
        dataMin: Float,
        dataMax: Float,
        preferredSingleStep: Float,
        integerOnly: Boolean = false
    ): ChartAxisScale {
        val safeMin = minOf(dataMin, dataMax).let { if (it.isFinite()) it else 0f }
        val safeMax = maxOf(dataMin, dataMax).let { if (it.isFinite()) it else 0f }
        val rawSpan = safeMax - safeMin

        if (rawSpan < 1e-4f) {
            val step = if (integerOnly) {
                maxOf(1f, ceil(preferredSingleStep.toDouble()).toFloat())
            } else {
                preferredSingleStep.coerceAtLeast(0.01f)
            }
            val snapped = if (integerOnly) round(safeMin) else roundToStep(safeMin, step)
            val center = if (abs(safeMin - snapped) <= step * 0.45f) snapped else safeMin
            var lo = center - step
            var hi = center + step
            if (safeMin >= 0f && lo < 0f) {
                lo = 0f
                hi = maxOf(center * 2f, step * 2f)
            }
            val mid = (lo + hi) / 2f
            return ChartAxisScale(
                min = lo,
                max = hi,
                step = (hi - lo) / 2f,
                ticks = listOf(hi, mid, lo)
            )
        }

        val minStep = if (integerOnly) 1f else (preferredSingleStep / 2f).coerceAtLeast(0.01f)
        val step = niceStep(rawSpan / 2.2f, minStep = minStep, integerOnly = integerOnly)

        var lo = (floor((safeMin - rawSpan * 0.06f) / step) * step).toFloat()
        var hi = (ceil((safeMax + rawSpan * 0.06f) / step) * step).toFloat()
        if (hi <= lo) hi = lo + step * 2f

        // Ensure an even number of steps so the middle tick is an exact nice multiple
        val numSteps = round((hi - lo) / step).toInt().coerceAtLeast(2)
        if (numSteps % 2 != 0) {
            hi = lo + (numSteps + 1) * step
        }
        // Prevent negative Y axis when all data is non-negative and lo barely dipped below zero
        if (safeMin >= 0f && lo < 0f) {
            lo = 0f
            val adjSteps = ceil((hi - lo) / step).toInt().coerceAtLeast(2)
            val evenSteps = if (adjSteps % 2 == 0) adjSteps else adjSteps + 1
            hi = lo + evenSteps * step
        }

        val mid = (lo + hi) / 2f
        return ChartAxisScale(
            min = lo,
            max = hi,
            step = (hi - lo) / 2f,
            ticks = listOf(hi, mid, lo)
        )
    }

    private fun niceStep(rough: Float, minStep: Float, integerOnly: Boolean): Float {
        val target = maxOf(rough, minStep).toDouble()
        if (target <= 0.0) return if (integerOnly) 1f else 0.5f
        val exp = floor(log10(target))
        val fraction = target / 10.0.pow(exp)
        val niceFraction = when {
            fraction <= 1.0 -> 1.0
            fraction <= 2.0 -> 2.0
            fraction <= 2.5 && !integerOnly -> 2.5
            fraction <= 5.0 -> 5.0
            else -> 10.0
        }
        val result = (niceFraction * 10.0.pow(exp)).toFloat()
        return if (integerOnly) maxOf(1f, ceil(result.toDouble()).toFloat()) else result
    }

    private fun roundToStep(value: Float, step: Float): Float {
        if (step <= 0f) return value
        return round(value / step) * step
    }

    /**
     * Formats numbers without unnecessary trailing zeros:
     * 21.00 -> "21", 21.50 -> "21.5", 21.45 -> "21.45".
     */
    fun formatClean(value: Float, maxDecimals: Int = 2): String {
        if (!value.isFinite()) return "0"
        val rounded = BigDecimal.valueOf(value.toDouble())
            .setScale(maxDecimals.coerceIn(0, 3), RoundingMode.HALF_UP)
            .stripTrailingZeros()
        return if (rounded.compareTo(BigDecimal.ZERO) == 0) "0" else rounded.toPlainString()
    }
}
