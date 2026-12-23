package com.petpulse.tracker

import com.petpulse.tracker.core.domain.vitals.BreathingCounterLogic
import com.petpulse.tracker.core.domain.vitals.BreathingStatus
import com.petpulse.tracker.core.model.SpeciesPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BreathingCounterLogicTest {

    @Test
    fun calculateBpmFor30And60Seconds() {
        assertEquals(24, BreathingCounterLogic.calculateBpm(tapCount = 12, elapsedSeconds = 30))
        assertEquals(24, BreathingCounterLogic.calculateBpm(tapCount = 24, elapsedSeconds = 60))
        assertEquals(0, BreathingCounterLogic.calculateBpm(tapCount = 0, elapsedSeconds = 30))
        assertEquals(0, BreathingCounterLogic.calculateBpm(tapCount = 5, elapsedSeconds = 0))
    }

    @Test
    fun earlyFinishAllowedAt15SecondsWithTaps() {
        assertFalse(BreathingCounterLogic.canFinishEarly(elapsedSeconds = 14, tapCount = 6))
        assertFalse(BreathingCounterLogic.canFinishEarly(elapsedSeconds = 15, tapCount = 0))
        assertTrue(BreathingCounterLogic.canFinishEarly(elapsedSeconds = 15, tapCount = 6))
        assertEquals(24, BreathingCounterLogic.calculateBpm(tapCount = 6, elapsedSeconds = 15))
    }

    @Test
    fun catBreathingStatusEvaluation() {
        val cat = SpeciesPresets.cat // 15..30
        assertEquals(BreathingStatus.LOW, BreathingCounterLogic.evaluate(12, cat))
        assertEquals(BreathingStatus.NORMAL, BreathingCounterLogic.evaluate(15, cat))
        assertEquals(BreathingStatus.NORMAL, BreathingCounterLogic.evaluate(30, cat))
        assertEquals(BreathingStatus.ELEVATED, BreathingCounterLogic.evaluate(36, cat))
        assertEquals(BreathingStatus.HIGH, BreathingCounterLogic.evaluate(42, cat))
    }

    @Test
    fun ratBreathingStatusEvaluation() {
        val rat = SpeciesPresets.rat // 70..115
        assertEquals(BreathingStatus.LOW, BreathingCounterLogic.evaluate(60, rat))
        assertEquals(BreathingStatus.NORMAL, BreathingCounterLogic.evaluate(90, rat))
        assertEquals(BreathingStatus.ELEVATED, BreathingCounterLogic.evaluate(130, rat))
        assertEquals(BreathingStatus.HIGH, BreathingCounterLogic.evaluate(155, rat))
    }
}
