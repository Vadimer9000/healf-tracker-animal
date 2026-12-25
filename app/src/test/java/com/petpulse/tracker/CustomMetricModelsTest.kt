package com.petpulse.tracker

import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.CustomMetricPresets
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PetModuleGroup
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.feature.medcard.ChartAxisMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomMetricModelsTest {

    @Test
    fun `formats values with configured decimals and non breaking space`() {
        val water = CustomMetricDefinition(uuid = "1", petUuid = "p", name = "Вода", unit = "мл", decimals = 0)
        assertEquals("120\u00A0мл", water.formatValue(120.4f))

        val glucose = CustomMetricDefinition(uuid = "2", petUuid = "p", name = "Глюкоза", unit = "ммоль/л", decimals = 1)
        assertEquals("5.4\u00A0ммоль/л", glucose.formatValue(5.42f))

        val ph = CustomMetricDefinition(uuid = "3", petUuid = "p", name = "pH", unit = "", decimals = 2)
        assertEquals("6.25", ph.formatValue(6.25f))
    }

    @Test
    fun `evaluates normal range boundaries safely`() {
        val metric = CustomMetricDefinition(
            uuid = "1",
            petUuid = "p",
            name = "Глюкоза",
            unit = "ммоль/л",
            normalMin = 3.8f,
            normalMax = 7.5f,
            decimals = 1
        )
        assertEquals(3.8f..7.5f, metric.effectiveNormalRange)
        assertFalse(metric.isOutOfRange(3.8f))
        assertFalse(metric.isOutOfRange(5.5f))
        assertFalse(metric.isOutOfRange(7.5f))
        assertTrue(metric.isOutOfRange(3.7f))
        assertTrue(metric.isOutOfRange(7.6f))

        val invalid = metric.copy(normalMin = 8f, normalMax = 4f)
        assertNull(invalid.effectiveNormalRange)
    }

    @Test
    fun `custom metric isEnabled defaults to true and species presets exclude irrelevant metrics`() {
        val def = CustomMetricDefinition(uuid = "1", petUuid = "p", name = "Вода")
        assertTrue(def.isEnabled)

        val dogNames = CustomMetricPresets.forSpecies(PetSpecies.DOG).map { it.name }
        val catNames = CustomMetricPresets.forSpecies(PetSpecies.CAT).map { it.name }
        val ratNames = CustomMetricPresets.forSpecies(PetSpecies.RAT).map { it.name }
        val guineaPigNames = CustomMetricPresets.forSpecies(PetSpecies.GUINEA_PIG).map { it.name }
        val parrotNames = CustomMetricPresets.forSpecies(PetSpecies.PARROT).map { it.name }

        assertFalse("Порфирин" in dogNames)
        assertFalse("Порфирин" in catNames)
        assertTrue("Вода" in dogNames)
        assertTrue("Порфирин" in ratNames)
        assertTrue("Витамин C" in guineaPigNames)
        assertTrue("Помёт" in parrotNames)
    }

    @Test
    fun `modules are grouped and filtered cleanly by species`() {
        assertEquals(PetModuleGroup.NUMERIC_METRICS, PetModule.WEIGHT.group)
        assertEquals(PetModuleGroup.NUMERIC_METRICS, PetModule.TEMPERATURE.group)
        assertEquals(PetModuleGroup.NUMERIC_METRICS, PetModule.BREATHING_RR.group)
        assertEquals(PetModuleGroup.EVENTS_AND_SECTIONS, PetModule.SYMPTOMS.group)
        assertEquals(PetModuleGroup.EVENTS_AND_SECTIONS, PetModule.VET_VISITS.group)

        val dogRelevant = SpeciesPresets.relevantModulesFor(PetSpecies.DOG)
        assertFalse(PetModule.VITAMIN_C in dogRelevant)
        assertFalse(PetModule.CAGE_CLEANING in dogRelevant)
        assertFalse(PetModule.MOLTING_DROPPINGS in dogRelevant)
        assertFalse(PetModule.TEETH_CLAWS_BEAK in dogRelevant)

        val dogOther = SpeciesPresets.otherSpeciesModulesFor(PetSpecies.DOG)
        assertTrue(PetModule.VITAMIN_C in dogOther)
        assertEquals("Зубы и когти", PetModule.TEETH_CLAWS_BEAK.titleForSpecies(PetSpecies.DOG))
        assertEquals("Когти и клюв", PetModule.TEETH_CLAWS_BEAK.titleForSpecies(PetSpecies.PARROT))
    }

    @Test
    fun `chart axis math produces clean rounded ticks without trailing zeros`() {
        val singleWeight = ChartAxisMath.computeScale(
            dataMin = 21f,
            dataMax = 21f,
            preferredSingleStep = 0.5f,
            integerOnly = false
        )
        assertEquals(listOf(21.5f, 21f, 20.5f), singleWeight.ticks)

        assertEquals("21", ChartAxisMath.formatClean(21.00f, 2))
        assertEquals("21.5", ChartAxisMath.formatClean(21.50f, 2))
        assertEquals("21.45", ChartAxisMath.formatClean(21.45f, 2))
        assertEquals("0", ChartAxisMath.formatClean(0.0f, 2))

        val singleBreathing = ChartAxisMath.computeScale(
            dataMin = 22f,
            dataMax = 22f,
            preferredSingleStep = 5f,
            integerOnly = true
        )
        assertEquals(3, singleBreathing.ticks.size)
        assertEquals(27f, singleBreathing.ticks[0], 0.001f)
        assertEquals(22f, singleBreathing.ticks[1], 0.001f)
        assertEquals(17f, singleBreathing.ticks[2], 0.001f)
    }
}
