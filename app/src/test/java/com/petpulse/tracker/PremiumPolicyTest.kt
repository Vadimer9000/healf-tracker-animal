package com.petpulse.tracker

import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.preferences.PremiumPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PremiumPolicyTest {

    @Test
    fun `free user can create up to 2 pets total`() {
        assertTrue(PremiumPolicy.canCreatePet(isPremium = false, totalNonDeletedPets = 0))
        assertTrue(PremiumPolicy.canCreatePet(isPremium = false, totalNonDeletedPets = 1))
        assertFalse(PremiumPolicy.canCreatePet(isPremium = false, totalNonDeletedPets = 2))
        assertFalse(PremiumPolicy.canCreatePet(isPremium = false, totalNonDeletedPets = 5))
    }

    @Test
    fun `premium user has unlimited pets`() {
        assertTrue(PremiumPolicy.canCreatePet(isPremium = true, totalNonDeletedPets = 2))
        assertTrue(PremiumPolicy.canCreatePet(isPremium = true, totalNonDeletedPets = 25))
    }

    @Test
    fun `breathing custom metrics and norms are gated behind premium`() {
        assertFalse(PremiumPolicy.isModuleAllowed(isPremium = false, module = PetModule.BREATHING_RR))
        assertTrue(PremiumPolicy.isModuleAllowed(isPremium = false, module = PetModule.WEIGHT))
        assertTrue(PremiumPolicy.isModuleAllowed(isPremium = false, module = PetModule.TEMPERATURE))
        assertTrue(PremiumPolicy.isModuleAllowed(isPremium = false, module = PetModule.SYMPTOMS))
        assertTrue(PremiumPolicy.isModuleAllowed(isPremium = true, module = PetModule.BREATHING_RR))

        assertFalse(PremiumPolicy.isCustomMetricsAllowed(isPremium = false))
        assertTrue(PremiumPolicy.isCustomMetricsAllowed(isPremium = true))

        assertFalse(PremiumPolicy.isCustomNormsAllowed(isPremium = false))
        assertTrue(PremiumPolicy.isCustomNormsAllowed(isPremium = true))
    }

    @Test
    fun `advanced notifications require premium`() {
        assertFalse(PremiumPolicy.isFeedingNotifyAllowed(false))
        assertFalse(PremiumPolicy.isDewormingNotifyAllowed(false))
        assertFalse(PremiumPolicy.isFleaTickNotifyAllowed(false))
        assertFalse(PremiumPolicy.isCareEventsNotifyAllowed(false))
        assertFalse(PremiumPolicy.isVetVisitNotifyAllowed(false))
        assertFalse(PremiumPolicy.isLowFoodNotifyAllowed(false))
        assertFalse(PremiumPolicy.isClinicBookingNotifyAllowed(false))
        assertFalse(PremiumPolicy.isQuietHoursAllowed(false))
        assertFalse(PremiumPolicy.isCustomSnoozeAllowed(false))
        assertFalse(PremiumPolicy.isAiRepliesNotifyAllowed(false))
        assertFalse(PremiumPolicy.isWeightAlertNotifyAllowed(false))

        assertEquals("1,0", PremiumPolicy.FREE_VACCINATION_LEAD_DAYS_CSV)
        assertTrue(PremiumPolicy.isFeedingNotifyAllowed(true))
        assertTrue(PremiumPolicy.isQuietHoursAllowed(true))
        assertTrue(PremiumPolicy.isWeightAlertNotifyAllowed(true))
    }
}
