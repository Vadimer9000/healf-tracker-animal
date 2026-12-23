package com.petpulse.tracker.core.domain.care

import com.petpulse.tracker.core.model.FoodAmountUnit
import com.petpulse.tracker.core.model.FoodProfile
import kotlin.math.floor

data class FoodStockEstimate(
    val remainingGrams: Float,
    val dailyGrams: Float,
    val daysLeft: Int,
    val isLowStock: Boolean,
    val fillFraction: Float
)

object FoodStockEstimator {

    fun estimate(profile: FoodProfile): FoodStockEstimate? {
        val remaining = profile.remainingGrams?.takeIf { it >= 0f } ?: return null
        if (profile.amountUnit != FoodAmountUnit.GRAMS) return null
        val daily = profile.dailyAmount.takeIf { it > 0f } ?: return null

        val daysLeft = floor(remaining / daily).toInt().coerceAtLeast(0)
        val alertDays = profile.lowStockAlertDays.coerceAtLeast(1)
        val isLowStock = daysLeft <= alertDays
        val capacity = profile.packWeightGrams?.takeIf { it > 0f } ?: maxOf(remaining, daily)
        val fillFraction = (remaining / capacity).coerceIn(0f, 1f)

        return FoodStockEstimate(
            remainingGrams = remaining,
            dailyGrams = daily,
            daysLeft = daysLeft,
            isLowStock = isLowStock,
            fillFraction = fillFraction
        )
    }
}
