package com.petpulse.tracker.core.preferences

import com.petpulse.tracker.core.model.PetModule

/**
 * Single source of truth for Free vs Premium feature limits.
 * Existing user data created under Premium is never deleted on downgrade —
 * only new creation, editing of restricted norms/settings, and active alerts are gated.
 */
object PremiumPolicy {
    /** Total non-deleted pets allowed on Free (active + archived combined to prevent archive abuse). */
    const val FREE_MAX_PETS_TOTAL = 2

    /** Fixed vaccination lead days for Free users (1 day before and on the due date). */
    const val FREE_VACCINATION_LEAD_DAYS_CSV = "1,0"

    /** Fixed morning hour for advance notifications on Free (10:00). */
    const val FREE_ADVANCE_NOTIFY_MINUTES = 10 * 60

    /** Fixed snooze interval on Free (60 min). */
    const val FREE_SNOOZE_MINUTES = 60

    fun canCreatePet(isPremium: Boolean, totalNonDeletedPets: Int): Boolean =
        isPremium || totalNonDeletedPets < FREE_MAX_PETS_TOTAL

    fun isModuleAllowed(isPremium: Boolean, module: PetModule): Boolean =
        isPremium || module != PetModule.BREATHING_RR

    fun isBreathingAllowed(isPremium: Boolean): Boolean = isPremium

    fun isCustomMetricsAllowed(isPremium: Boolean): Boolean = isPremium

    fun isCustomNormsAllowed(isPremium: Boolean): Boolean = isPremium

    // Notifications: Free gets basic medication & vaccination reminders only.
    fun isFeedingNotifyAllowed(isPremium: Boolean): Boolean = isPremium
    fun isDewormingNotifyAllowed(isPremium: Boolean): Boolean = isPremium
    fun isFleaTickNotifyAllowed(isPremium: Boolean): Boolean = isPremium
    fun isCareEventsNotifyAllowed(isPremium: Boolean): Boolean = isPremium
    fun isVetVisitNotifyAllowed(isPremium: Boolean): Boolean = isPremium
    fun isLowFoodNotifyAllowed(isPremium: Boolean): Boolean = isPremium
    fun isClinicBookingNotifyAllowed(isPremium: Boolean): Boolean = isPremium
    fun isCustomLeadDaysAllowed(isPremium: Boolean): Boolean = isPremium
    fun isAdvanceTimeCustomAllowed(isPremium: Boolean): Boolean = isPremium
    fun isQuietHoursAllowed(isPremium: Boolean): Boolean = isPremium
    fun isCustomSnoozeAllowed(isPremium: Boolean): Boolean = isPremium
    fun isAiRepliesNotifyAllowed(isPremium: Boolean): Boolean = isPremium
    fun isWeightAlertNotifyAllowed(isPremium: Boolean): Boolean = isPremium

    const val MSG_PET_LIMIT =
        "На бесплатном тарифе доступно максимум $FREE_MAX_PETS_TOTAL питомца (включая архив). Перейдите на Premium для безлимита."
    const val MSG_BREATHING_PREMIUM =
        "Отслеживание ЧДД доступно в Premium"
    const val MSG_CUSTOM_METRICS_PREMIUM =
        "Пользовательские показатели доступны в Premium"
    const val MSG_CUSTOM_NORMS_PREMIUM =
        "Индивидуальные нормы и пороги доступны в Premium"
    const val MSG_NOTIFICATION_PREMIUM =
        "Гибкие напоминания, тихие часы, алерты и уведомления об ИИ доступны в Premium"
}
