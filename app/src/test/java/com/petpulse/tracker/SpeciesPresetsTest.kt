package com.petpulse.tracker

import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeciesPresetsTest {

    @Test
    fun allSixSpeciesArePresent() {
        assertEquals(6, SpeciesPresets.all.size)
        val speciesSet = SpeciesPresets.all.map { it.species }.toSet()
        assertEquals(PetSpecies.entries.toSet(), speciesSet)
    }

    @Test
    fun weightUnitsMatchSpeciesReference() {
        assertEquals(WeightUnit.KILOGRAMS, SpeciesPresets.forSpecies(PetSpecies.CAT).defaultWeightUnit)
        assertEquals(WeightUnit.KILOGRAMS, SpeciesPresets.forSpecies(PetSpecies.DOG).defaultWeightUnit)
        assertEquals(WeightUnit.GRAMS, SpeciesPresets.forSpecies(PetSpecies.RAT).defaultWeightUnit)
        assertEquals(WeightUnit.GRAMS, SpeciesPresets.forSpecies(PetSpecies.GUINEA_PIG).defaultWeightUnit)
        assertEquals(WeightUnit.GRAMS, SpeciesPresets.forSpecies(PetSpecies.PARROT).defaultWeightUnit)
    }

    @Test
    fun weightDropThresholdsAndWindowsAreCorrect() {
        val cat = SpeciesPresets.forSpecies(PetSpecies.CAT)
        assertEquals(5.0f, cat.weightDropAlertPercent, 0.001f)
        assertEquals(14, cat.weightDropWindowDays)

        val dog = SpeciesPresets.forSpecies(PetSpecies.DOG)
        assertEquals(5.0f, dog.weightDropAlertPercent, 0.001f)
        assertEquals(14, dog.weightDropWindowDays)

        val rat = SpeciesPresets.forSpecies(PetSpecies.RAT)
        assertEquals(3.0f, rat.weightDropAlertPercent, 0.001f)
        assertEquals(7, rat.weightDropWindowDays)

        val guineaPig = SpeciesPresets.forSpecies(PetSpecies.GUINEA_PIG)
        assertEquals(3.0f, guineaPig.weightDropAlertPercent, 0.001f)
        assertEquals(7, guineaPig.weightDropWindowDays)

        val parrot = SpeciesPresets.forSpecies(PetSpecies.PARROT)
        assertEquals(3.0f, parrot.weightDropAlertPercent, 0.001f)
        assertEquals(7, parrot.weightDropWindowDays)

        val custom = SpeciesPresets.forSpecies(PetSpecies.CUSTOM)
        assertEquals(5.0f, custom.weightDropAlertPercent, 0.001f)
        assertEquals(14, custom.weightDropWindowDays)
    }

    @Test
    fun temperatureAndRrRangesMatchReference() {
        val cat = SpeciesPresets.forSpecies(PetSpecies.CAT)
        assertEquals(38.0f, cat.tempNormalMin, 0.001f)
        assertEquals(39.2f, cat.tempNormalMax, 0.001f)
        assertEquals(37.5f, cat.tempCautionMin, 0.001f)
        assertEquals(39.5f, cat.tempCautionMax, 0.001f)
        assertEquals(15..30, cat.sleepingRrRange)

        val dog = SpeciesPresets.forSpecies(PetSpecies.DOG)
        assertEquals(37.5f, dog.tempNormalMin, 0.001f)
        assertEquals(39.0f, dog.tempNormalMax, 0.001f)
        assertEquals(37.0f, dog.tempCautionMin, 0.001f)
        assertEquals(39.4f, dog.tempCautionMax, 0.001f)
        assertEquals(15..30, dog.sleepingRrRange)

        val rat = SpeciesPresets.forSpecies(PetSpecies.RAT)
        assertEquals(37.5f, rat.tempNormalMin, 0.001f)
        assertEquals(38.5f, rat.tempNormalMax, 0.001f)
        assertEquals(37.0f, rat.tempCautionMin, 0.001f)
        assertEquals(39.0f, rat.tempCautionMax, 0.001f)
        assertEquals(70..115, rat.sleepingRrRange)

        val guineaPig = SpeciesPresets.forSpecies(PetSpecies.GUINEA_PIG)
        assertEquals(37.2f, guineaPig.tempNormalMin, 0.001f)
        assertEquals(39.5f, guineaPig.tempNormalMax, 0.001f)
        assertEquals(36.8f, guineaPig.tempCautionMin, 0.001f)
        assertEquals(40.0f, guineaPig.tempCautionMax, 0.001f)
        assertEquals(40..100, guineaPig.sleepingRrRange)

        val parrot = SpeciesPresets.forSpecies(PetSpecies.PARROT)
        assertEquals(40.5f, parrot.tempNormalMin, 0.001f)
        assertEquals(42.0f, parrot.tempNormalMax, 0.001f)
        assertEquals(39.8f, parrot.tempCautionMin, 0.001f)
        assertEquals(42.5f, parrot.tempCautionMax, 0.001f)
        assertEquals(40..85, parrot.sleepingRrRange)

        val custom = SpeciesPresets.forSpecies(PetSpecies.CUSTOM)
        assertEquals(37.5f, custom.tempNormalMin, 0.001f)
        assertEquals(39.5f, custom.tempNormalMax, 0.001f)
        assertEquals(20..60, custom.sleepingRrRange)
    }

    @Test
    fun defaultModulesIncludeSpeciesSpecificEntries() {
        assertTrue(PetModule.VACCINATIONS in SpeciesPresets.cat.defaultModules)
        assertTrue(PetModule.ANTIPARASITIC in SpeciesPresets.dog.defaultModules)
        assertTrue(PetModule.CAGE_CLEANING in SpeciesPresets.rat.defaultModules)
        assertTrue(PetModule.BREATHING_RR in SpeciesPresets.rat.defaultModules)
        assertTrue(PetModule.VITAMIN_C in SpeciesPresets.guineaPig.defaultModules)
        assertTrue(PetModule.MOLTING_DROPPINGS in SpeciesPresets.parrot.defaultModules)
        assertTrue(PetModule.TEETH_CLAWS_BEAK in SpeciesPresets.parrot.defaultModules)
        assertEquals(
            setOf(
                PetModule.WEIGHT,
                PetModule.TEMPERATURE,
                PetModule.SYMPTOMS,
                PetModule.MEDICATIONS,
                PetModule.FOOD,
                PetModule.VET_VISITS
            ),
            SpeciesPresets.custom.defaultModules
        )
    }

    @Test
    fun customWeightConfigAdaptsToUnit() {
        val custom = SpeciesPresets.custom
        val gramsConfig = custom.weightConfigFor(WeightUnit.GRAMS)
        val kgConfig = custom.weightConfigFor(WeightUnit.KILOGRAMS)
        assertEquals(WeightUnit.GRAMS, gramsConfig.unit)
        assertEquals(WeightUnit.KILOGRAMS, kgConfig.unit)
        assertTrue(gramsConfig.max > kgConfig.max)
    }
}
