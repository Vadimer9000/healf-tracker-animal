package com.petpulse.tracker.core.model

import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit

object PetAgeFormatter {
    fun format(
        birthDateEpochDay: Long?,
        isBirthDateApproximate: Boolean = false,
        today: LocalDate = LocalDate.now()
    ): String {
        if (birthDateEpochDay == null) return "Возраст не указан"
        val birthDate = LocalDate.ofEpochDay(birthDateEpochDay)
        return format(birthDate, isBirthDateApproximate, today)
    }

    fun format(
        birthDate: LocalDate?,
        isBirthDateApproximate: Boolean = false,
        today: LocalDate = LocalDate.now()
    ): String {
        if (birthDate == null) return "Возраст не указан"
        if (birthDate.isAfter(today)) return "Дата в будущем"

        val period = Period.between(birthDate, today)
        val totalDays = ChronoUnit.DAYS.between(birthDate, today)
        val years = period.years
        val months = period.months

        val base = when {
            years > 0 && months > 0 -> "$years ${yearWordRu(years)} $months мес"
            years > 0 -> "$years ${yearWordRu(years)}"
            months > 0 -> "$months мес"
            totalDays >= 7L -> "${totalDays / 7L} нед"
            else -> "меньше месяца"
        }

        return if (isBirthDateApproximate) "~$base" else base
    }

    fun estimateBirthDate(
        years: Int,
        months: Int = 0,
        today: LocalDate = LocalDate.now()
    ): LocalDate {
        val safeYears = years.coerceIn(0, 50).toLong()
        val safeMonths = months.coerceIn(0, 11).toLong()
        return today.minusYears(safeYears).minusMonths(safeMonths)
    }

    internal fun yearWordRu(years: Int): String {
        val mod100 = years % 100
        if (mod100 in 11..14) return "лет"
        return when (years % 10) {
            1 -> "год"
            2, 3, 4 -> "года"
            else -> "лет"
        }
    }
}
