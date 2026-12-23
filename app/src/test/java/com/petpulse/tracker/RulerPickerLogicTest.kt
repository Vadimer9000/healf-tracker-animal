package com.petpulse.tracker

import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightUnit
import com.petpulse.tracker.core.ui.components.RulerPickerLogic
import com.petpulse.tracker.core.ui.components.RulerZone
import com.petpulse.tracker.feature.showcase.DemoSpecies
import org.junit.Assert.assertEquals
import org.junit.Test

class RulerPickerLogicTest {

    @Test
    fun `temperature ticks and rounding are exact for rat`() {
        val rat = DemoSpecies.RAT
        assertEquals(61, RulerPickerLogic.totalTicks(rat.tempMin, rat.tempMax, rat.tempStep))
        assertEquals(35.0f, RulerPickerLogic.indexToValue(0, rat.tempMin, rat.tempMax, rat.tempStep), 0.0001f)
        assertEquals(37.5f, RulerPickerLogic.indexToValue(25, rat.tempMin, rat.tempMax, rat.tempStep), 0.0001f)
        assertEquals(25, RulerPickerLogic.valueToIndex(37.5f, rat.tempMin, rat.tempMax, rat.tempStep))
        assertEquals(37.6f, RulerPickerLogic.snapToStep(37.57f, rat.tempMin, rat.tempMax, rat.tempStep), 0.0001f)
    }

    @Test
    fun `weight step and clamping work for cat and parrot`() {
        val cat = DemoSpecies.CAT
        assertEquals(4.45f, RulerPickerLogic.snapToStep(4.44f, cat.weightMin, cat.weightMax, cat.weightStep), 0.0001f)
        assertEquals(1.0f, RulerPickerLogic.snapToStep(-2f, cat.weightMin, cat.weightMax, cat.weightStep), 0.0001f)
        assertEquals(10.0f, RulerPickerLogic.snapToStep(25f, cat.weightMin, cat.weightMax, cat.weightStep), 0.0001f)

        val parrot = DemoSpecies.PARROT
        assertEquals(181, RulerPickerLogic.totalTicks(parrot.weightMin, parrot.weightMax, parrot.weightStep))
        assertEquals("38 г", RulerPickerLogic.formatValue(38f, parrot.weightStep, parrot.weightUnit))
    }

    @Test
    fun `zone classification differentiates species normal caution and alert ranges`() {
        val rat = DemoSpecies.RAT
        val cat = DemoSpecies.CAT
        val parrot = DemoSpecies.PARROT

        // Rat normal: 37.0..38.0
        assertEquals(RulerZone.NORMAL, RulerPickerLogic.classifyZone(37.5f, rat.tempNormalRange, 0.5f))
        assertEquals(RulerZone.CAUTION, RulerPickerLogic.classifyZone(38.4f, rat.tempNormalRange, 0.5f))
        assertEquals(RulerZone.ALERT, RulerPickerLogic.classifyZone(39.0f, rat.tempNormalRange, 0.5f))

        // Cat normal: 38.0..39.2 (38.6 is normal, 40.5 is alert)
        assertEquals(RulerZone.NORMAL, RulerPickerLogic.classifyZone(38.6f, cat.tempNormalRange, 0.5f))
        assertEquals(RulerZone.CAUTION, RulerPickerLogic.classifyZone(37.7f, cat.tempNormalRange, 0.5f))
        assertEquals(RulerZone.ALERT, RulerPickerLogic.classifyZone(40.5f, cat.tempNormalRange, 0.5f))

        // Parrot normal: 40.5..42.0 (41.2 is normal, 38.6 would be critically low for a parrot)
        assertEquals(RulerZone.NORMAL, RulerPickerLogic.classifyZone(41.2f, parrot.tempNormalRange, 0.5f))
        assertEquals(RulerZone.ALERT, RulerPickerLogic.classifyZone(38.6f, parrot.tempNormalRange, 0.5f))
    }

    @Test
    fun `tick hierarchy identifies major and mid ticks accurately`() {
        assertEquals(true, RulerPickerLogic.isMajorTick(0, 10))
        assertEquals(true, RulerPickerLogic.isMajorTick(20, 10))
        assertEquals(false, RulerPickerLogic.isMidTick(20, 10))
        assertEquals(true, RulerPickerLogic.isMidTick(5, 10))
        assertEquals(false, RulerPickerLogic.isMidTick(3, 10))
    }

    @Test
    fun `decimalPlaces and formatValue avoid IEEE 754 noise and strip trailing zeros`() {
        assertEquals(2, RulerPickerLogic.decimalPlaces(0.05f))
        assertEquals(1, RulerPickerLogic.decimalPlaces(0.1f))
        assertEquals(0, RulerPickerLogic.decimalPlaces(1.0f))
        assertEquals(0, RulerPickerLogic.decimalPlaces(5.0f))

        assertEquals("4.95 кг", RulerPickerLogic.formatValue(4.95f, 0.05f, "кг"))
        assertEquals("15 кг", RulerPickerLogic.formatValue(15.0f, 0.05f, "кг"))
        assertEquals("21 кг", RulerPickerLogic.formatValue(21.0f, 0.1f, "кг"))
        assertEquals("37.5 °C", RulerPickerLogic.formatValue(37.5f, 0.1f, "°C"))
        assertEquals("430 г", RulerPickerLogic.formatValue(430f, 5f, "г"))
        assertEquals("0", RulerPickerLogic.formatValue(0.0f, 0.1f, ""))

        // Verify exact tick values for dog weight (21 kg) and rat weight (400/450 g)
        val dog = SpeciesPresets.dog
        val dogIdx21 = RulerPickerLogic.valueToIndex(21.0f, dog.weightMin, dog.weightMax, dog.weightStep)
        val dogVal21 = RulerPickerLogic.indexToValue(dogIdx21, dog.weightMin, dog.weightMax, dog.weightStep)
        assertEquals(21.0f, dogVal21, 0.0001f)
        assertEquals("21 кг", RulerPickerLogic.formatValue(dogVal21, dog.weightStep, "кг"))

        val rat = DemoSpecies.RAT
        val ratIdx400 = RulerPickerLogic.valueToIndex(400f, rat.weightMin, rat.weightMax, rat.weightStep)
        val ratVal400 = RulerPickerLogic.indexToValue(ratIdx400, rat.weightMin, rat.weightMax, rat.weightStep)
        assertEquals("400", RulerPickerLogic.formatValue(ratVal400, rat.weightStep, ""))

        val ratIdx450 = RulerPickerLogic.valueToIndex(450f, rat.weightMin, rat.weightMax, rat.weightStep)
        val ratVal450 = RulerPickerLogic.indexToValue(ratIdx450, rat.weightMin, rat.weightMax, rat.weightStep)
        assertEquals("450", RulerPickerLogic.formatValue(ratVal450, rat.weightStep, ""))

        // Verify WeightFormatter exact decimal conversion and formatting
        assertEquals(4950f, WeightFormatter.toGrams(4.95f, WeightUnit.KILOGRAMS), 0.0001f)
        assertEquals(4.95f, WeightFormatter.fromGrams(4950f, WeightUnit.KILOGRAMS), 0.0001f)
        assertEquals("4.95 кг", WeightFormatter.formatFromGrams(4950f, WeightUnit.KILOGRAMS))
        assertEquals("15 кг", WeightFormatter.formatFromGrams(15000f, WeightUnit.KILOGRAMS))
        assertEquals("21 кг", WeightFormatter.formatFromGrams(21000f, WeightUnit.KILOGRAMS))
        assertEquals("430 г", WeightFormatter.formatFromGrams(430f, WeightUnit.GRAMS))
        assertEquals(37.5f, RulerPickerLogic.roundToDecimals(37.500004f, 1), 0.0001f)
    }
}
