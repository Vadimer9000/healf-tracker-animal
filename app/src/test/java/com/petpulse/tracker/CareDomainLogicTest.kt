package com.petpulse.tracker

import com.petpulse.tracker.core.domain.care.FoodStockEstimator
import com.petpulse.tracker.core.domain.care.FoodTransitionCalculator
import com.petpulse.tracker.core.domain.care.TodaySection
import com.petpulse.tracker.core.domain.care.TodayTaskGenerator
import com.petpulse.tracker.core.domain.care.VaccinationReminderPlanner
import com.petpulse.tracker.core.model.FoodAmountUnit
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodTransition
import com.petpulse.tracker.core.model.MedicationRoute
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.model.SchedulePattern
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
import java.time.ZoneId

class CareDomainLogicTest {

    private val zone = ZoneId.of("UTC")
    private val baseDay = LocalDate.of(2026, 6, 10).toEpochDay()

    private fun testPet(uuid: String = "p1"): Pet = Pet(
        uuid = uuid,
        createdAt = 1L,
        updatedAt = 1L,
        name = "Марсик",
        species = PetSpecies.CAT,
        weightUnit = WeightUnit.KILOGRAMS,
        enabledModules = SpeciesPresets.cat.defaultModules
    )

    @Test
    fun vaccinationPlannerComputesDewormingAndClinicBooking() {
        val record = PreventativeRecord(
            uuid = "v1",
            petUuid = "p1",
            type = PreventativeType.VACCINATION,
            title = "Нобивак",
            administeredAt = 100L,
            nextDueDateEpochDay = baseDay + 30L,
            autoDewormingDaysBefore = 14
        )
        val plan = VaccinationReminderPlanner.plan(record)
        assertNotNull(plan)
        assertEquals(baseDay + 30L, plan?.vaccinationDueEpochDay)
        assertEquals(baseDay + 16L, plan?.dewormingEpochDay)
        assertEquals(baseDay + 23L, plan?.clinicBookingEpochDay)

        val nonVaccine = record.copy(type = PreventativeType.FLEA_TICK)
        assertNull(VaccinationReminderPlanner.plan(nonVaccine))
    }

    @Test
    fun foodTransitionCalculator7DaysAnd10Days() {
        val t7 = FoodTransition(
            uuid = "tr7",
            petUuid = "p1",
            fromFoodName = "Old",
            toFoodName = "New",
            startDateEpochDay = baseDay,
            durationDays = 7,
            dailyTotalGrams = 100f
        )
        assertEquals(75 to 25, FoodTransitionCalculator.planForDate(t7, baseDay)?.let { it.oldPercent to it.newPercent })
        assertEquals(50 to 50, FoodTransitionCalculator.planForDate(t7, baseDay + 2)?.let { it.oldPercent to it.newPercent })
        assertEquals(25 to 75, FoodTransitionCalculator.planForDate(t7, baseDay + 4)?.let { it.oldPercent to it.newPercent })
        assertEquals(0 to 100, FoodTransitionCalculator.planForDate(t7, baseDay + 6)?.let { it.oldPercent to it.newPercent })
        assertEquals(true, FoodTransitionCalculator.planForDate(t7, baseDay + 6)?.isFinished)
        assertNull(FoodTransitionCalculator.planForDate(t7, baseDay - 1))

        val t10 = t7.copy(durationDays = 10)
        assertEquals(75 to 25, FoodTransitionCalculator.planForDate(t10, baseDay + 2)?.let { it.oldPercent to it.newPercent })
        assertEquals(50 to 50, FoodTransitionCalculator.planForDate(t10, baseDay + 3)?.let { it.oldPercent to it.newPercent })
        assertEquals(25 to 75, FoodTransitionCalculator.planForDate(t10, baseDay + 8)?.let { it.oldPercent to it.newPercent })
        assertEquals(0 to 100, FoodTransitionCalculator.planForDate(t10, baseDay + 9)?.let { it.oldPercent to it.newPercent })
    }

    @Test
    fun foodStockEstimatorDetectsLowStock() {
        val profile = FoodProfile(
            uuid = "f1",
            petUuid = "p1",
            brandName = "Farmina",
            dailyAmount = 50f,
            amountUnit = FoodAmountUnit.GRAMS,
            packWeightGrams = 1000f,
            remainingGrams = 200f,
            lowStockAlertDays = 5
        )
        val est = FoodStockEstimator.estimate(profile)
        assertNotNull(est)
        assertEquals(4, est?.daysLeft)
        assertTrue(est?.isLowStock == true)

        val plenty = profile.copy(remainingGrams = 500f)
        assertFalse(FoodStockEstimator.estimate(plenty)!!.isLowStock)
    }

    @Test
    fun todayTaskGeneratorGroupsOverdueCompletedAndSnoozed() {
        val pet = testPet()
        val nowMillis = LocalDate.ofEpochDay(baseDay).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()

        val med = MedicationSchedule(
            uuid = "m1",
            petUuid = pet.uuid,
            medicationName = "Антибиотик",
            dosageDisplay = "0.05 мл",
            dosageValue = 0.05f,
            dosageUnitName = "ML",
            route = MedicationRoute.ORAL,
            pattern = SchedulePattern.DAILY_FIXED_TIMES,
            timesOfDayMinutes = listOf(8 * 60, 14 * 60, 20 * 60),
            startDateEpochDay = baseDay - 2,
            endDateEpochDay = baseDay + 7,
            priority = ReminderPriority.CRITICAL
        )

        val completedLog = TaskActionLog(
            uuid = "log1",
            petUuid = pet.uuid,
            occurrenceKey = "med:m1:$baseDay:${14 * 60}",
            sourceType = TaskSourceType.MEDICATION,
            sourceUuid = "m1",
            scheduledAt = nowMillis,
            status = TaskActionStatus.COMPLETED,
            actedAt = nowMillis
        )

        val feed = TodayTaskGenerator.generateForToday(
            todayEpochDay = baseDay,
            nowMillis = nowMillis,
            zoneId = zone,
            pets = listOf(pet),
            medicationSchedules = listOf(med),
            preventatives = emptyList(),
            foodProfiles = emptyList(),
            foodTransitions = emptyList(),
            actionLogs = listOf(completedLog),
            includeOverdueCarryOver = false
        )

        assertEquals(3, feed.totalCount)
        assertEquals(1, feed.completedCount)
        assertEquals(1, feed.overdueCriticalCount)
        assertEquals(1, feed.sections[TodaySection.OVERDUE]?.size)
        assertEquals(1, feed.sections[TodaySection.EVENING]?.size)
        assertEquals(1, feed.sections[TodaySection.COMPLETED_OR_SKIPPED]?.size)
        assertEquals("День 3 из 10", feed.allTasks.first().courseBadgeText)

        val feedWithCarryOver = TodayTaskGenerator.generateForToday(
            todayEpochDay = baseDay,
            nowMillis = nowMillis,
            zoneId = zone,
            pets = listOf(pet),
            medicationSchedules = listOf(med),
            preventatives = emptyList(),
            foodProfiles = emptyList(),
            foodTransitions = emptyList(),
            actionLogs = listOf(completedLog),
            includeOverdueCarryOver = true
        )
        assertEquals(6, feedWithCarryOver.totalCount)
        assertEquals(4, feedWithCarryOver.overdueCriticalCount)
        assertTrue(feedWithCarryOver.allTasks.any { it.subtitle.startsWith("Вчера · ") })
    }
}
