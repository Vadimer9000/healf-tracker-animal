package com.petpulse.tracker.core.designsystem

import java.time.LocalDate
import java.time.Month
import java.time.Year

enum class SeasonalThemeOverlay(val labelRu: String) {
    NONE("Обычная"),
    NEW_YEAR("Новогодняя"),
    BIRTHDAY("С днём рождения!")
}

object SeasonalThemeResolver {

    /**
     * Mid-December (Dec 15) through mid-January (Jan 15) inclusive every year.
     */
    fun isNewYearSeason(date: LocalDate): Boolean =
        (date.month == Month.DECEMBER && date.dayOfMonth >= 15) ||
            (date.month == Month.JANUARY && date.dayOfMonth <= 15)

    /**
     * Matches month/day of an ISO date (`YYYY-MM-DD`). Leap-day birthdays (Feb 29)
     * are celebrated on Feb 28 in non-leap years.
     */
    fun isBirthdayOn(date: LocalDate, birthDateIso: String?): Boolean {
        val raw = birthDateIso?.trim().orEmpty()
        if (raw.isEmpty()) return false
        val birth = runCatching { LocalDate.parse(raw) }.getOrNull() ?: return false
        if (birth.month == Month.FEBRUARY && birth.dayOfMonth == 29 && !Year.isLeap(date.year.toLong())) {
            return date.month == Month.FEBRUARY && date.dayOfMonth == 28
        }
        return date.month == birth.month && date.dayOfMonth == birth.dayOfMonth
    }

    fun resolve(
        today: LocalDate,
        seasonalThemesEnabled: Boolean,
        birthdayThemeEnabled: Boolean,
        accountBirthDateIso: String?
    ): SeasonalThemeOverlay = when {
        birthdayThemeEnabled && isBirthdayOn(today, accountBirthDateIso) -> SeasonalThemeOverlay.BIRTHDAY
        seasonalThemesEnabled && isNewYearSeason(today) -> SeasonalThemeOverlay.NEW_YEAR
        else -> SeasonalThemeOverlay.NONE
    }
}
