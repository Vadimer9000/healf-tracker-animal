package com.petpulse.tracker.core.domain.care

import com.petpulse.tracker.core.model.FoodTransition
import kotlin.math.roundToInt

data class FoodTransitionDayPlan(
    val dayNumber: Int,
    val totalDays: Int,
    val oldPercent: Int,
    val newPercent: Int,
    val oldGrams: Float?,
    val newGrams: Float?,
    val isFinished: Boolean
)

object FoodTransitionCalculator {

    fun planForDate(
        transition: FoodTransition,
        todayEpochDay: Long
    ): FoodTransitionDayPlan? {
        val totalDays = transition.durationDays.coerceIn(4, 14)
        val dayIndex = todayEpochDay - transition.startDateEpochDay
        if (dayIndex < 0L) return null

        val dayNumber = (dayIndex + 1L).toInt()
        if (dayNumber > totalDays) {
            val totalGrams = transition.dailyTotalGrams?.takeIf { it > 0f }
            return FoodTransitionDayPlan(
                dayNumber = totalDays,
                totalDays = totalDays,
                oldPercent = 0,
                newPercent = 100,
                oldGrams = totalGrams?.let { 0f },
                newGrams = totalGrams,
                isFinished = true
            )
        }

        val (oldPercent, newPercent) = percentagesForDay(dayNumber = dayNumber, totalDays = totalDays)
        val totalGrams = transition.dailyTotalGrams?.takeIf { it > 0f }
        val oldGrams = totalGrams?.let { ((it * oldPercent / 100f) * 10f).roundToInt() / 10f }
        val newGrams = totalGrams?.let { ((it - (oldGrams ?: 0f)) * 10f).roundToInt() / 10f }

        return FoodTransitionDayPlan(
            dayNumber = dayNumber,
            totalDays = totalDays,
            oldPercent = oldPercent,
            newPercent = newPercent,
            oldGrams = oldGrams,
            newGrams = newGrams,
            isFinished = dayNumber >= totalDays && newPercent == 100
        )
    }

    private fun percentagesForDay(dayNumber: Int, totalDays: Int): Pair<Int, Int> {
        return when (totalDays) {
            7 -> when (dayNumber) {
                1, 2 -> 75 to 25
                3, 4 -> 50 to 50
                5, 6 -> 25 to 75
                else -> 0 to 100
            }
            10 -> when (dayNumber) {
                1, 2, 3 -> 75 to 25
                4, 5, 6 -> 50 to 50
                7, 8, 9 -> 25 to 75
                else -> 0 to 100
            }
            else -> {
                if (dayNumber >= totalDays) return 0 to 100
                val phaseSpan = (totalDays - 1).coerceAtLeast(1)
                val progress = (dayNumber - 1).toFloat() / phaseSpan.toFloat()
                when {
                    progress < 1f / 3f -> 75 to 25
                    progress < 2f / 3f -> 50 to 50
                    else -> 25 to 75
                }
            }
        }
    }
}
