package com.petpulse.tracker

import com.petpulse.tracker.core.domain.care.FoodFeedingLogic
import com.petpulse.tracker.core.domain.care.TodayTaskGenerator
import com.petpulse.tracker.core.model.FoodAmountUnit
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.TaskActionLog
import com.petpulse.tracker.core.model.TaskActionStatus
import com.petpulse.tracker.core.model.TaskSourceType
import com.petpulse.tracker.core.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

class FoodFeedingLogicTest {

    private val zone = ZoneId.of("UTC")
    private val baseDay = LocalDate.of(2026, 12, 20).toEpochDay()

    private fun testPet(uuid: String = "p1"): Pet = Pet(
        uuid = uuid,
        createdAt = 1L,
        updatedAt = 1L,
        name = "Рекс",
        species = PetSpecies.DOG,
        weightUnit = WeightUnit.KILOGRAMS,
        enabledModules = SpeciesPresets.dog.defaultModules
    )

    private fun mainFood(
        uuid: String = "food-main",
        daily: Float = 210f,
        remaining: Float? = 1000f,
        autoDeduct: Boolean = true,
        createdAtMillis: Long = LocalDate.ofEpochDay(baseDay - 5).atStartOfDay(zone).toInstant().toEpochMilli()
    ): FoodProfile = FoodProfile(
        uuid = uuid,
        petUuid = "p1",
        brandName = "Grandorf",
        dailyAmount = daily,
        amountUnit = FoodAmountUnit.GRAMS,
        feedingsPerDay = 2,
        feedingTimesMinutes = listOf(8 * 60, 20 * 60),
        isCurrent = true,
        packWeightGrams = 2000f,
        remainingGrams = remaining,
        isTemporary = false,
        autoDeductEnabled = autoDeduct,
        autoDeductBufferMinutes = 60,
        createdAt = createdAtMillis,
        updatedAt = createdAtMillis
    )

    private fun tempFood(
        uuid: String = "food-temp",
        overridesUuid: String? = "food-main",
        endDateEpochDay: Long? = baseDay + 5
    ): FoodProfile = FoodProfile(
        uuid = uuid,
        petUuid = "p1",
        brandName = "Gastrointestinal",
        dailyAmount = 180f,
        amountUnit = FoodAmountUnit.GRAMS,
        feedingsPerDay = 2,
        feedingTimesMinutes = listOf(9 * 60, 19 * 60),
        isCurrent = true,
        packWeightGrams = 1500f,
        remainingGrams = 1500f,
        isTemporary = true,
        overridesFoodUuid = overridesUuid,
        endDateEpochDay = endDateEpochDay,
        autoDeductEnabled = true,
        createdAt = LocalDate.ofEpochDay(baseDay - 1).atStartOfDay(zone).toInstant().toEpochMilli(),
        updatedAt = LocalDate.ofEpochDay(baseDay).atStartOfDay(zone).toInstant().toEpochMilli()
    )

    @Test
    fun `portion presets round cleanly without IEEE 754 tails`() {
        // 210 g/day
        assertEquals(0f, FoodFeedingLogic.portionGrams(210f, 0f), 0.0001f)
        assertEquals(70f, FoodFeedingLogic.portionGrams(210f, 1f / 3f), 0.0001f)
        assertEquals(105f, FoodFeedingLogic.portionGrams(210f, 0.5f), 0.0001f)
        assertEquals(140f, FoodFeedingLogic.portionGrams(210f, 2f / 3f), 0.0001f)
        assertEquals(210f, FoodFeedingLogic.portionGrams(210f, 1f), 0.0001f)

        // 105 g single feeding
        assertEquals(35f, FoodFeedingLogic.portionGrams(105f, 1f / 3f), 0.0001f)
        assertEquals(53f, FoodFeedingLogic.portionGrams(105f, 0.5f), 0.0001f)
        assertEquals(70f, FoodFeedingLogic.portionGrams(105f, 2f / 3f), 0.0001f)
    }

    @Test
    fun `adjusting past day recalculates remaining by delta without double deduction`() {
        // Bag started at 1000 g. Yesterday deducted 1.0 (210 g) -> remaining 790 g.
        val afterFirst = FoodFeedingLogic.computeRemainingAfterAdjustment(1000f, 0f, 210f)
        assertEquals(790f, afterFirst, 0.0001f)

        // User corrects yesterday from 1.0 (210 g) to 1/3 (70 g) -> adds back 140 g -> 930 g.
        val afterCorrection = FoodFeedingLogic.computeRemainingAfterAdjustment(afterFirst, 210f, 70f)
        assertEquals(930f, afterCorrection, 0.0001f)

        // User corrects again to 0 (did not eat) -> adds back 70 g -> 1000 g.
        val afterZero = FoodFeedingLogic.computeRemainingAfterAdjustment(afterCorrection, 70f, 0f)
        assertEquals(1000f, afterZero, 0.0001f)
    }

    @Test
    fun `temporary food overrides main food pauses it and returns after expiry`() {
        val main = mainFood()
        val temp = tempFood(endDateEpochDay = baseDay + 2)

        val activeRes = FoodFeedingLogic.resolveActiveFoodState(listOf(main, temp), baseDay)
        assertTrue(activeRes.isTemporaryActive)
        assertEquals(temp.uuid, activeRes.effectiveFood?.uuid)
        assertEquals(main.uuid, activeRes.pausedMainFood?.uuid)
        assertNull(activeRes.expiredTemporaryFood)

        // After end date -> main food becomes effective and expired temp is surfaced
        val expiredRes = FoodFeedingLogic.resolveActiveFoodState(listOf(main, temp), baseDay + 3)
        assertFalse(expiredRes.isTemporaryActive)
        assertEquals(main.uuid, expiredRes.effectiveFood?.uuid)
        assertEquals(temp.uuid, expiredRes.expiredTemporaryFood?.uuid)
    }

    @Test
    fun `today task generator creates tasks only for temporary food when active`() {
        val pet = testPet()
        val main = mainFood()
        val temp = tempFood(endDateEpochDay = baseDay + 5)
        val nowMillis = LocalDate.ofEpochDay(baseDay).atTime(LocalTime.of(10, 0)).atZone(zone).toInstant().toEpochMilli()

        val feed = TodayTaskGenerator.generateForToday(
            todayEpochDay = baseDay,
            nowMillis = nowMillis,
            zoneId = zone,
            pets = listOf(pet),
            medicationSchedules = emptyList(),
            preventatives = emptyList(),
            foodProfiles = listOf(main, temp),
            foodTransitions = emptyList(),
            actionLogs = emptyList()
        )

        assertEquals(2, feed.totalCount)
        assertTrue(feed.allTasks.all { it.sourceUuid == temp.uuid })
        assertTrue(feed.allTasks.none { it.sourceUuid == main.uuid })
    }

    @Test
    fun `eligibleAutoDeductDays is idempotent and skips paused or already logged days`() {
        val createdAt = LocalDate.ofEpochDay(baseDay - 2).atStartOfDay(zone).toInstant().toEpochMilli()
        val food = mainFood(createdAtMillis = createdAt)
        val nowAfterBuffer = LocalDate.ofEpochDay(baseDay).atTime(21, 30).atZone(zone).toInstant().toEpochMilli()

        // Paused food never auto-deducts
        assertTrue(
            FoodFeedingLogic.eligibleAutoDeductDays(food, isPaused = true, nowMillis = nowAfterBuffer, zoneId = zone, existingLogs = emptyList()).isEmpty()
        )

        // All 3 days (baseDay-2, baseDay-1, baseDay) eligible initially
        val initial = FoodFeedingLogic.eligibleAutoDeductDays(food, isPaused = false, nowMillis = nowAfterBuffer, zoneId = zone, existingLogs = emptyList())
        assertEquals(listOf(baseDay - 2, baseDay - 1, baseDay), initial)

        // Once baseDay-1 has a manual 1/3 log and baseDay has an auto-deduct log, only baseDay-2 remains
        val logs = listOf(
            TaskActionLog(
                uuid = "l1",
                petUuid = "p1",
                occurrenceKey = FoodFeedingLogic.feedingOccurrenceKey(food.uuid, baseDay - 1, 8 * 60),
                sourceType = TaskSourceType.FOOD_FEEDING,
                sourceUuid = food.uuid,
                scheduledAt = nowAfterBuffer,
                status = TaskActionStatus.COMPLETED,
                actedAt = nowAfterBuffer,
                actualAmountGrams = 35f,
                portionFraction = 1f / 3f
            ),
            TaskActionLog(
                uuid = "l2",
                petUuid = "p1",
                occurrenceKey = FoodFeedingLogic.dayOccurrenceKey(food.uuid, baseDay),
                sourceType = TaskSourceType.FOOD_FEEDING,
                sourceUuid = food.uuid,
                scheduledAt = nowAfterBuffer,
                status = TaskActionStatus.COMPLETED,
                actedAt = nowAfterBuffer,
                actualAmountGrams = 210f,
                portionFraction = 1f,
                isAutoLogged = true
            )
        )
        val remaining = FoodFeedingLogic.eligibleAutoDeductDays(food, isPaused = false, nowMillis = nowAfterBuffer, zoneId = zone, existingLogs = logs)
        assertEquals(listOf(baseDay - 2), remaining)
        assertNotNull(FoodFeedingLogic.fractionForPreset(1f / 3f))
    }
}
