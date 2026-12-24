package com.petpulse.tracker

import com.petpulse.tracker.core.model.PetAgeFormatter
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class PetAgeFormatterTest {

    private val today = LocalDate.of(2026, 6, 15)

    @Test
    fun nullAndFutureDatesHandledGracefully() {
        assertEquals("Возраст не указан", PetAgeFormatter.format(null as Long?, false, today))
        assertEquals("Дата в будущем", PetAgeFormatter.format(today.plusDays(1), false, today))
    }

    @Test
    fun lessThanMonthAndWeeks() {
        assertEquals("меньше месяца", PetAgeFormatter.format(today.minusDays(3), false, today))
        assertEquals("3 нед", PetAgeFormatter.format(today.minusDays(21), false, today))
        assertEquals("~3 нед", PetAgeFormatter.format(today.minusDays(21), true, today))
    }

    @Test
    fun monthsOnly() {
        assertEquals("8 мес", PetAgeFormatter.format(today.minusMonths(8), false, today))
        assertEquals("~8 мес", PetAgeFormatter.format(today.minusMonths(8), true, today))
    }

    @Test
    fun russianYearDeclensions() {
        assertEquals("1 год 2 мес", PetAgeFormatter.format(today.minusYears(1).minusMonths(2), false, today))
        assertEquals("2 года", PetAgeFormatter.format(today.minusYears(2), false, today))
        assertEquals("5 лет 1 мес", PetAgeFormatter.format(today.minusYears(5).minusMonths(1), false, today))
        assertEquals("11 лет", PetAgeFormatter.format(today.minusYears(11), false, today))
        assertEquals("21 год", PetAgeFormatter.format(today.minusYears(21), false, today))
        assertEquals("24 года", PetAgeFormatter.format(today.minusYears(24), false, today))
    }

    @Test
    fun approximatePrefixApplied() {
        assertEquals("~1 год 2 мес", PetAgeFormatter.format(today.minusYears(1).minusMonths(2), true, today))
        assertEquals("~меньше месяца", PetAgeFormatter.format(today.minusDays(2), true, today))
    }

    @Test
    fun estimateBirthDateCalculatesAndClamps() {
        assertEquals(LocalDate.of(2014, 3, 15), PetAgeFormatter.estimateBirthDate(12, 3, today))
        assertEquals(LocalDate.of(2014, 6, 15), PetAgeFormatter.estimateBirthDate(12, 0, today))
        assertEquals(today.minusYears(50).minusMonths(11), PetAgeFormatter.estimateBirthDate(99, 20, today))
        assertEquals(today, PetAgeFormatter.estimateBirthDate(-3, -2, today))
    }
}
