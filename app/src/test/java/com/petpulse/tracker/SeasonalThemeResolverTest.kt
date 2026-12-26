package com.petpulse.tracker

import com.petpulse.tracker.core.designsystem.SeasonalThemeOverlay
import com.petpulse.tracker.core.designsystem.SeasonalThemeResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SeasonalThemeResolverTest {

    @Test
    fun newYearSeasonCoversDec15ThroughJan15Inclusive() {
        assertFalse(SeasonalThemeResolver.isNewYearSeason(LocalDate.of(2026, 12, 14)))
        assertTrue(SeasonalThemeResolver.isNewYearSeason(LocalDate.of(2026, 12, 15)))
        assertTrue(SeasonalThemeResolver.isNewYearSeason(LocalDate.of(2026, 12, 26)))
        assertTrue(SeasonalThemeResolver.isNewYearSeason(LocalDate.of(2026, 12, 31)))
        assertTrue(SeasonalThemeResolver.isNewYearSeason(LocalDate.of(2027, 1, 1)))
        assertTrue(SeasonalThemeResolver.isNewYearSeason(LocalDate.of(2027, 1, 15)))
        assertFalse(SeasonalThemeResolver.isNewYearSeason(LocalDate.of(2027, 1, 16)))
    }

    @Test
    fun resolveRespectsTogglesAndBirthdayPriority() {
        val dec26 = LocalDate.of(2026, 12, 26)
        assertEquals(
            SeasonalThemeOverlay.NEW_YEAR,
            SeasonalThemeResolver.resolve(dec26, seasonalThemesEnabled = true, birthdayThemeEnabled = true, accountBirthDateIso = null)
        )
        assertEquals(
            SeasonalThemeOverlay.NONE,
            SeasonalThemeResolver.resolve(dec26, seasonalThemesEnabled = false, birthdayThemeEnabled = true, accountBirthDateIso = null)
        )
        assertEquals(
            SeasonalThemeOverlay.BIRTHDAY,
            SeasonalThemeResolver.resolve(dec26, seasonalThemesEnabled = true, birthdayThemeEnabled = true, accountBirthDateIso = "1995-12-26")
        )
        assertEquals(
            SeasonalThemeOverlay.NEW_YEAR,
            SeasonalThemeResolver.resolve(dec26, seasonalThemesEnabled = true, birthdayThemeEnabled = false, accountBirthDateIso = "1995-12-26")
        )
    }

    @Test
    fun leapDayBirthdayAndInvalidInputsHandledGracefully() {
        assertTrue(SeasonalThemeResolver.isBirthdayOn(LocalDate.of(2026, 2, 28), "2000-02-29"))
        assertFalse(SeasonalThemeResolver.isBirthdayOn(LocalDate.of(2028, 2, 28), "2000-02-29"))
        assertTrue(SeasonalThemeResolver.isBirthdayOn(LocalDate.of(2028, 2, 29), "2000-02-29"))
        assertFalse(SeasonalThemeResolver.isBirthdayOn(LocalDate.of(2026, 5, 10), "not-a-date"))
        assertFalse(SeasonalThemeResolver.isBirthdayOn(LocalDate.of(2026, 5, 10), ""))
    }
}
