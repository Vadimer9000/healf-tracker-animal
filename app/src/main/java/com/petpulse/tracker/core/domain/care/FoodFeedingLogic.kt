package com.petpulse.tracker.core.domain.care

import com.petpulse.tracker.core.model.FoodAmountUnit
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.TaskActionLog
import com.petpulse.tracker.core.model.TaskActionStatus
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class PortionPreset(
    val label: String,
    val fraction: Float
)

data class ActiveFoodResolution(
    val effectiveFood: FoodProfile?,
    val activeTemporaryFood: FoodProfile?,
    val pausedMainFood: FoodProfile?,
    val expiredTemporaryFood: FoodProfile?
) {
    val isTemporaryActive: Boolean get() = activeTemporaryFood != null
}

/**
 * Pure Kotlin domain logic for:
 * - temporary/therapeutic food overriding the main food
 * - portion fractions (0, 1/3, 1/2, 2/3, 1) and clean whole-gram rounding
 * - stock delta recalculation when adjusting past or current days
 * - idempotent auto-deduction checks
 */
object FoodFeedingLogic {

    val PORTION_PRESETS: List<PortionPreset> = listOf(
        PortionPreset(label = "0", fraction = 0f),
        PortionPreset(label = "1/3", fraction = 1f / 3f),
        PortionPreset(label = "1/2", fraction = 0.5f),
        PortionPreset(label = "2/3", fraction = 2f / 3f),
        PortionPreset(label = "1", fraction = 1f)
    )

    private const val MAX_AUTO_DEDUCT_LOOKBACK_DAYS = 7L

    fun roundGrams(value: Float): Float {
        if (!value.isFinite()) return 0f
        return BigDecimal(value.toString())
            .setScale(0, RoundingMode.HALF_UP)
            .toFloat()
            .coerceAtLeast(0f)
    }

    fun roundGramsInt(value: Float): Int = roundGrams(value).toInt()

    fun roundAmount(value: Float, unit: FoodAmountUnit): Float {
        if (!value.isFinite()) return 0f
        val scale = if (unit == FoodAmountUnit.GRAMS) 0 else 1
        return BigDecimal(value.toString())
            .setScale(scale, RoundingMode.HALF_UP)
            .toFloat()
            .coerceAtLeast(0f)
    }

    fun portionGrams(baseGrams: Float, fraction: Float): Float {
        if (!baseGrams.isFinite() || !fraction.isFinite() || baseGrams <= 0f || fraction <= 0f) return 0f
        val base = BigDecimal(baseGrams.toString())
        val frac = BigDecimal(fraction.toString())
        return base.multiply(frac)
            .setScale(0, RoundingMode.HALF_UP)
            .toFloat()
            .coerceAtLeast(0f)
    }

    fun portionAmount(baseAmount: Float, fraction: Float, unit: FoodAmountUnit): Float {
        if (!baseAmount.isFinite() || !fraction.isFinite() || baseAmount <= 0f || fraction <= 0f) return 0f
        val scale = if (unit == FoodAmountUnit.GRAMS) 0 else 1
        val base = BigDecimal(baseAmount.toString())
        val frac = BigDecimal(fraction.toString())
        return base.multiply(frac)
            .setScale(scale, RoundingMode.HALF_UP)
            .toFloat()
            .coerceAtLeast(0f)
    }

    fun fractionForPreset(fraction: Float?): String? {
        if (fraction == null) return null
        return when {
            kotlin.math.abs(fraction - 0f) < 0.02f -> "0"
            kotlin.math.abs(fraction - (1f / 3f)) < 0.03f -> "1/3"
            kotlin.math.abs(fraction - 0.5f) < 0.03f -> "1/2"
            kotlin.math.abs(fraction - (2f / 3f)) < 0.03f -> "2/3"
            kotlin.math.abs(fraction - 1f) < 0.02f -> "1"
            else -> null
        }
    }

    fun formatPortionBadge(
        fraction: Float?,
        actualGrams: Float?,
        unitSymbol: String = "г",
        isAutoLogged: Boolean = false
    ): String {
        val preset = fractionForPreset(fraction)
        val gramsText = actualGrams?.takeIf { it.isFinite() }?.let { amount ->
            val formatted = if (unitSymbol == "г") {
                roundGramsInt(amount).toString()
            } else {
                val rounded = BigDecimal(amount.toString()).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros()
                rounded.toPlainString().replace('.', ',')
            }
            "$formatted $unitSymbol"
        }
        val base = when {
            preset == "0" -> if (gramsText != null) "Не ел ($gramsText)" else "Не ел (0 $unitSymbol)"
            preset != null && gramsText != null -> "$preset · $gramsText"
            gramsText != null -> gramsText
            preset != null -> preset
            else -> "Норма"
        }
        return if (isAutoLogged) "Авто · $base" else base
    }

    /**
     * Exact nominal grams for a single feeding occurrence on a day.
     */
    fun nominalFeedingGrams(profile: FoodProfile): Float {
        val count = profile.feedingTimesMinutes.distinct().size
            .takeIf { it > 0 }
            ?: profile.feedingsPerDay.coerceAtLeast(1)
        return roundGrams(profile.dailyAmount / count.toFloat())
    }

    /**
     * Recalculates remaining bag weight on the delta between old and new deducted grams.
     * Prevents double deduction when editing an already logged day.
     */
    fun computeRemainingAfterAdjustment(
        currentRemainingGrams: Float,
        previousDeductedGrams: Float,
        newDeductedGrams: Float
    ): Float {
        if (!currentRemainingGrams.isFinite()) return 0f
        val safePrev = if (previousDeductedGrams.isFinite()) previousDeductedGrams.coerceAtLeast(0f) else 0f
        val safeNext = if (newDeductedGrams.isFinite()) newDeductedGrams.coerceAtLeast(0f) else 0f
        val cur = BigDecimal(currentRemainingGrams.toString())
        val prev = BigDecimal(safePrev.toString())
        val next = BigDecimal(safeNext.toString())
        val delta = next.subtract(prev)
        return cur.subtract(delta)
            .setScale(0, RoundingMode.HALF_UP)
            .toFloat()
            .coerceAtLeast(0f)
    }

    fun dayOccurrenceKey(foodUuid: String, epochDay: Long): String =
        "food_day:$foodUuid:$epochDay"

    fun feedingOccurrenceKey(foodUuid: String, epochDay: Long, minuteOfDay: Int): String =
        "food:$foodUuid:$epochDay:$minuteOfDay"

    fun isLogForFoodAndDay(log: TaskActionLog, foodUuid: String, epochDay: Long): Boolean {
        if (log.isDeleted || log.sourceUuid != foodUuid) return false
        return log.occurrenceKey == dayOccurrenceKey(foodUuid, epochDay) ||
            log.occurrenceKey.startsWith("food:$foodUuid:$epochDay:")
    }

    /**
     * Resolves which food is active for a pet on [todayEpochDay]:
     * - active temporary food overrides its target main food (or the current/first main food)
     * - paused main food is returned so UI can show "На паузе · перекрыт: <name>"
     * - expired temporary food (endDateEpochDay < todayEpochDay) is surfaced for auto-return
     */
    fun resolveActiveFoodState(
        petFoods: List<FoodProfile>,
        todayEpochDay: Long
    ): ActiveFoodResolution {
        val alive = petFoods.filter { !it.isDeleted }
        val mainFoods = alive.filter { !it.isTemporary }
        val tempFoods = alive.filter { it.isTemporary }

        val activeTemp = tempFoods
            .filter { it.isCurrent && (it.endDateEpochDay == null || todayEpochDay <= it.endDateEpochDay) }
            .maxByOrNull { it.updatedAt }

        val expiredTemp = tempFoods
            .filter { it.isCurrent && it.endDateEpochDay != null && todayEpochDay > it.endDateEpochDay }
            .maxByOrNull { it.updatedAt }

        if (activeTemp != null) {
            val pausedMain = activeTemp.overridesFoodUuid
                ?.let { targetId -> mainFoods.firstOrNull { it.uuid == targetId } }
                ?: mainFoods.firstOrNull { it.isCurrent }
                ?: mainFoods.maxByOrNull { it.updatedAt }
            return ActiveFoodResolution(
                effectiveFood = activeTemp,
                activeTemporaryFood = activeTemp,
                pausedMainFood = pausedMain,
                expiredTemporaryFood = null
            )
        }

        val targetMain = expiredTemp?.overridesFoodUuid
            ?.let { targetId -> mainFoods.firstOrNull { it.uuid == targetId } }
            ?: mainFoods.firstOrNull { it.isCurrent }
            ?: mainFoods.maxByOrNull { it.updatedAt }

        return ActiveFoodResolution(
            effectiveFood = targetMain,
            activeTemporaryFood = null,
            pausedMainFood = null,
            expiredTemporaryFood = expiredTemp
        )
    }

    /**
     * Returns epochDays that qualify for safe idempotent auto-deduction for [profile].
     * Skips paused foods, disabled autoDeduct, non-gram foods, days before profile creation,
     * and any day that already has a completed/skipped/adjusted task log.
     */
    fun eligibleAutoDeductDays(
        profile: FoodProfile,
        isPaused: Boolean,
        nowMillis: Long,
        zoneId: ZoneId,
        existingLogs: List<TaskActionLog>
    ): List<Long> {
        if (isPaused || profile.isDeleted || !profile.isCurrent) return emptyList()
        if (!profile.autoDeductEnabled) return emptyList()
        if (profile.amountUnit != FoodAmountUnit.GRAMS) return emptyList()
        if (profile.remainingGrams == null || profile.dailyAmount <= 0f) return emptyList()

        val nowZoned = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val todayEpochDay = nowZoned.toLocalDate().toEpochDay()
        val createdEpochDay = if (profile.createdAt > 0L) {
            Instant.ofEpochMilli(profile.createdAt).atZone(zoneId).toLocalDate().toEpochDay()
        } else {
            todayEpochDay
        }
        val earliestDay = maxOf(createdEpochDay, todayEpochDay - MAX_AUTO_DEDUCT_LOOKBACK_DAYS)

        val candidates = ArrayList<Long>()
        var day = earliestDay
        while (day <= todayEpochDay) {
            val endDay = profile.endDateEpochDay
            if (profile.isTemporary && endDay != null && day > endDay) {
                day++
                continue
            }

            val dayEligible = if (day < todayEpochDay) {
                true
            } else {
                val lastFeedingMin = profile.feedingTimesMinutes.maxOrNull() ?: (20 * 60)
                val bufferMin = profile.autoDeductBufferMinutes.coerceIn(0, 360)
                val totalMin = lastFeedingMin + bufferMin
                val triggerDate = LocalDate.ofEpochDay(day).plusDays((totalMin / 1440).toLong())
                val minuteInDay = totalMin % 1440
                val triggerMillis = triggerDate
                    .atTime(minuteInDay / 60, minuteInDay % 60)
                    .atZone(zoneId)
                    .toInstant()
                    .toEpochMilli()
                nowMillis >= triggerMillis
            }

            if (dayEligible) {
                val hasExistingForDay = existingLogs.any { log ->
                    isLogForFoodAndDay(log, profile.uuid, day) &&
                        (log.status == TaskActionStatus.COMPLETED ||
                            log.status == TaskActionStatus.SKIPPED ||
                            log.actualAmountGrams != null ||
                            log.portionFraction != null)
                }
                if (!hasExistingForDay) {
                    candidates.add(day)
                }
            }
            day++
        }
        return candidates
    }
}
