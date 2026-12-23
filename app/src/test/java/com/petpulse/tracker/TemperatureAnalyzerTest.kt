package com.petpulse.tracker

import com.petpulse.tracker.core.domain.vitals.TemperatureAnalyzer
import com.petpulse.tracker.core.domain.vitals.TemperatureStatus
import com.petpulse.tracker.core.model.SpeciesPresets
import org.junit.Assert.assertEquals
import org.junit.Test

class TemperatureAnalyzerTest {

    @Test
    fun ratTemperatureBoundaries() {
        val preset = SpeciesPresets.rat // normal 37.5..38.5, caution 37.0..39.0
        assertEquals(TemperatureStatus.HYPOTHERMIA, TemperatureAnalyzer.analyze(36.8f, preset).status)
        assertEquals(TemperatureStatus.BELOW_NORMAL, TemperatureAnalyzer.analyze(37.2f, preset).status)
        assertEquals(TemperatureStatus.NORMAL, TemperatureAnalyzer.analyze(37.5f, preset).status)
        assertEquals(TemperatureStatus.NORMAL, TemperatureAnalyzer.analyze(38.5f, preset).status)
        assertEquals(TemperatureStatus.ELEVATED, TemperatureAnalyzer.analyze(38.8f, preset).status)
        assertEquals(TemperatureStatus.FEVER, TemperatureAnalyzer.analyze(39.2f, preset).status)
    }

    @Test
    fun catTemperatureBoundaries() {
        val preset = SpeciesPresets.cat // normal 38.0..39.2, caution 37.5..39.5
        assertEquals(TemperatureStatus.HYPOTHERMIA, TemperatureAnalyzer.analyze(37.3f, preset).status)
        assertEquals(TemperatureStatus.BELOW_NORMAL, TemperatureAnalyzer.analyze(37.7f, preset).status)
        assertEquals(TemperatureStatus.NORMAL, TemperatureAnalyzer.analyze(38.6f, preset).status)
        assertEquals(TemperatureStatus.ELEVATED, TemperatureAnalyzer.analyze(39.4f, preset).status)
        assertEquals(TemperatureStatus.FEVER, TemperatureAnalyzer.analyze(39.8f, preset).status)
    }

    @Test
    fun parrotTemperatureBoundaries() {
        val preset = SpeciesPresets.parrot // normal 40.5..42.0, caution 39.8..42.5
        assertEquals(TemperatureStatus.HYPOTHERMIA, TemperatureAnalyzer.analyze(39.5f, preset).status)
        assertEquals(TemperatureStatus.BELOW_NORMAL, TemperatureAnalyzer.analyze(40.1f, preset).status)
        assertEquals(TemperatureStatus.NORMAL, TemperatureAnalyzer.analyze(41.2f, preset).status)
        assertEquals(TemperatureStatus.ELEVATED, TemperatureAnalyzer.analyze(42.3f, preset).status)
        assertEquals(TemperatureStatus.FEVER, TemperatureAnalyzer.analyze(42.8f, preset).status)
    }

    @Test
    fun customPetRangeOverridesSpeciesPreset() {
        val resultNormal = TemperatureAnalyzer.analyze(
            tempCelsius = 37.9f,
            preset = SpeciesPresets.cat,
            customTempMin = 37.8f,
            customTempMax = 38.8f
        )
        assertEquals(TemperatureStatus.NORMAL, resultNormal.status)
        assertEquals(37.8f, resultNormal.normalMin, 0.001f)
        assertEquals(38.8f, resultNormal.normalMax, 0.001f)

        val resultElevated = TemperatureAnalyzer.analyze(
            tempCelsius = 39.0f,
            preset = SpeciesPresets.cat,
            customTempMin = 37.8f,
            customTempMax = 38.8f
        )
        assertEquals(TemperatureStatus.ELEVATED, resultElevated.status)
    }
}
