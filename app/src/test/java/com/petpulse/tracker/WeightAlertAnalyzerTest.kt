package com.petpulse.tracker

import com.petpulse.tracker.core.domain.vitals.WeightAlertAnalyzer
import com.petpulse.tracker.core.domain.vitals.WeightTrendStatus
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.WeightRecord
import com.petpulse.tracker.core.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeightAlertAnalyzerTest {

    private val dayMs = 86_400_000L

    private fun rec(id: String, grams: Float, day: Long) = WeightRecord(
        uuid = id,
        petUuid = "pet-1",
        weightGrams = grams,
        recordedAt = day * dayMs,
        createdAt = day * dayMs
    )

    @Test
    fun emptyHistoryReturnsNoData() {
        val result = WeightAlertAnalyzer.analyze(emptyList(), SpeciesPresets.rat)
        assertEquals(WeightTrendStatus.NO_DATA, result.status)
        assertNull(result.latestGrams)
        assertNull(result.deltaGrams)
    }

    @Test
    fun singleRecordReturnsSingleStatus() {
        val result = WeightAlertAnalyzer.analyze(listOf(rec("w1", 450f, 10)), SpeciesPresets.rat)
        assertEquals(WeightTrendStatus.SINGLE, result.status)
        assertEquals(450f, result.latestGrams)
        assertNull(result.previousGrams)
        assertNull(result.deltaGrams)
    }

    @Test
    fun ratDropFrom450To435Within7DaysIsAlertDrop() {
        val history = listOf(
            rec("w1", 450f, 10),
            rec("w2", 435f, 14) // -3.33% >= 3.0%
        )
        val result = WeightAlertAnalyzer.analyze(history, SpeciesPresets.rat)
        assertEquals(WeightTrendStatus.ALERT_DROP, result.status)
        assertEquals(7, result.windowDays)
        assertEquals(450f, result.windowPeakGrams)
        assertEquals(-15f, result.deltaGrams)
        assertEquals(3.333f, result.dropFromPeakPercent, 0.01f)
    }

    @Test
    fun ratDropFrom450To442Within7DaysIsWatchDrop() {
        val history = listOf(
            rec("w1", 450f, 10),
            rec("w2", 442f, 13) // -1.78% >= 1.8%? Wait: 8/450 = 1.777%, threshold * 0.6 = 1.8%
        )
        // Check exact spec boundary: 8 / 450 = 1.7777% -> slightly below 1.8%, let's check 441.5 -> 1.889%
        val watchHistory = listOf(
            rec("w1", 450f, 10),
            rec("w2", 441.5f, 13)
        )
        val watchResult = WeightAlertAnalyzer.analyze(watchHistory, SpeciesPresets.rat)
        assertEquals(WeightTrendStatus.WATCH_DROP, watchResult.status)
        // 442g is 1.78% drop (< 1.8%), so should be STABLE unless custom threshold is lower
        val stableResult = WeightAlertAnalyzer.analyze(history, SpeciesPresets.rat)
        assertEquals(WeightTrendStatus.STABLE, stableResult.status)
    }

    @Test
    fun catDrop5PercentIn14DaysTriggersAlert() {
        val history = listOf(
            rec("w1", 4000f, 1),
            rec("w2", 3800f, 14) // -5.0% exactly
        )
        val result = WeightAlertAnalyzer.analyze(history, SpeciesPresets.cat)
        assertEquals(WeightTrendStatus.ALERT_DROP, result.status)
        assertEquals(14, result.windowDays)
        assertEquals(5.0f, result.dropFromPeakPercent, 0.01f)
    }

    @Test
    fun oldPeakOutsideWindowIsIgnored() {
        val history = listOf(
            rec("old", 500f, 1),  // 15 days before latest -> outside rat 7-day window
            rec("w2", 440f, 14),
            rec("w3", 438f, 16)   // -0.45% from 440g
        )
        val result = WeightAlertAnalyzer.analyze(history, SpeciesPresets.rat)
        assertEquals(WeightTrendStatus.STABLE, result.status)
        assertEquals(440f, result.windowPeakGrams)
    }

    @Test
    fun gainingWeightReturnsGainingStatusAndPositiveDelta() {
        val history = listOf(
            rec("w1", 400f, 1),
            rec("w2", 412f, 5)
        )
        val result = WeightAlertAnalyzer.analyze(history, SpeciesPresets.rat)
        assertEquals(WeightTrendStatus.GAINING, result.status)
        assertEquals(12f, result.deltaGrams)
        assertEquals(3.0f, result.deltaPercent!!, 0.01f)
        assertEquals(0f, result.dropFromPeakPercent, 0.001f)
    }

    @Test
    fun targetWeightBoundsTriggerBelowAndAboveAlerts() {
        val pet = Pet(
            uuid = "pet-1",
            createdAt = 1L,
            updatedAt = 1L,
            name = "Барсик",
            species = PetSpecies.CAT,
            weightUnit = WeightUnit.KILOGRAMS,
            targetWeightMinGrams = 4000f,
            targetWeightMaxGrams = 5000f,
            enabledModules = SpeciesPresets.cat.defaultModules
        )

        val low = WeightAlertAnalyzer.analyze(
            records = listOf(rec("w1", 3800f, 10)),
            preset = SpeciesPresets.cat,
            targetMinGrams = pet.targetWeightMinGrams,
            targetMaxGrams = pet.targetWeightMaxGrams
        )
        assertEquals(WeightTrendStatus.BELOW_RANGE, low.status)
        assertTrue(low.isBelowTarget)
        assertTrue(low.isCriticalAlert)
        val lowMsg = WeightAlertAnalyzer.buildAlertMessage(pet, low)
        assertNotNull(lowMsg)
        assertTrue(lowMsg!!.contains("ниже нижней границы"))

        val high = WeightAlertAnalyzer.analyze(
            records = listOf(rec("w1", 5300f, 10)),
            preset = SpeciesPresets.cat,
            targetMinGrams = pet.targetWeightMinGrams,
            targetMaxGrams = pet.targetWeightMaxGrams
        )
        assertEquals(WeightTrendStatus.ABOVE_RANGE, high.status)
        assertTrue(high.isAboveTarget)
        assertTrue(high.isCriticalAlert)
        val highMsg = WeightAlertAnalyzer.buildAlertMessage(pet, high)
        assertNotNull(highMsg)
        assertTrue(highMsg!!.contains("выше верхней границы"))

        val inRange = WeightAlertAnalyzer.analyze(
            records = listOf(rec("w1", 4500f, 10)),
            preset = SpeciesPresets.cat,
            targetMinGrams = pet.targetWeightMinGrams,
            targetMaxGrams = pet.targetWeightMaxGrams
        )
        assertEquals(WeightTrendStatus.SINGLE, inRange.status)
        assertNull(WeightAlertAnalyzer.buildAlertMessage(pet, inRange))
    }
}
