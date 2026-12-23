package com.petpulse.tracker.core.domain.care

import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType

data class VaccinationReminderPlan(
    val vaccinationDueEpochDay: Long,
    val dewormingEpochDay: Long?,
    val clinicBookingEpochDay: Long
)

object VaccinationReminderPlanner {
    const val CLINIC_BOOKING_DAYS_BEFORE = 7L
    const val DEFAULT_DEWORMING_DAYS_BEFORE = 14
    const val MIN_DEWORMING_DAYS_BEFORE = 10
    const val MAX_DEWORMING_DAYS_BEFORE = 14

    fun plan(record: PreventativeRecord): VaccinationReminderPlan? {
        if (record.type != PreventativeType.VACCINATION) return null
        val dueEpochDay = record.nextDueDateEpochDay ?: return null
        val dewormingDays = record.autoDewormingDaysBefore
            ?.takeIf { it in MIN_DEWORMING_DAYS_BEFORE..MAX_DEWORMING_DAYS_BEFORE }
        return VaccinationReminderPlan(
            vaccinationDueEpochDay = dueEpochDay,
            dewormingEpochDay = dewormingDays?.let { dueEpochDay - it.toLong() },
            clinicBookingEpochDay = dueEpochDay - CLINIC_BOOKING_DAYS_BEFORE
        )
    }
}
