package com.petpulse.tracker

import com.petpulse.tracker.core.ui.components.DosageUnit
import com.petpulse.tracker.core.ui.components.MicroDosageLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MicroDosageLogicTest {

    @Test
    fun `formats tablet fractions cleanly`() {
        assertEquals("1/16", MicroDosageLogic.formatValue(0.0625, DosageUnit.TABLET))
        assertEquals("1/8", MicroDosageLogic.formatValue(0.125, DosageUnit.TABLET))
        assertEquals("1/4", MicroDosageLogic.formatValue(0.25, DosageUnit.TABLET))
        assertEquals("1/2", MicroDosageLogic.formatValue(0.5, DosageUnit.TABLET))
        assertEquals("3/4", MicroDosageLogic.formatValue(0.75, DosageUnit.TABLET))
        assertEquals("1", MicroDosageLogic.formatValue(1.0, DosageUnit.TABLET))
        assertEquals("1 1/4", MicroDosageLogic.formatValue(1.25, DosageUnit.TABLET))
    }

    @Test
    fun `steps microliters and tablets accurately without drift`() {
        val afterUp = MicroDosageLogic.stepDosage(0.02, DosageUnit.ML, +3)
        assertEquals(0.05, afterUp, 0.0001)

        val clampedLow = MicroDosageLogic.stepDosage(0.01, DosageUnit.ML, -5)
        assertEquals(0.01, clampedLow, 0.0001)

        assertEquals(0.0625, MicroDosageLogic.clampAndRound(0.0625, DosageUnit.TABLET), 0.0001)
        assertEquals("1/16 табл", MicroDosageLogic.formatWithUnit(0.0625, DosageUnit.TABLET))
        val tabUp = MicroDosageLogic.stepDosage(0.125, DosageUnit.TABLET, +1)
        assertEquals(0.25, tabUp, 0.0001)
        assertEquals("1/4 табл", MicroDosageLogic.formatWithUnit(tabUp, DosageUnit.TABLET))
    }

    @Test
    fun `parses decimals comma decimals and fractions`() {
        assertEquals(0.05, MicroDosageLogic.parseInput("0.05")!!, 0.0001)
        assertEquals(0.05, MicroDosageLogic.parseInput("0,05")!!, 0.0001)
        assertEquals(0.0625, MicroDosageLogic.parseInput("1/16")!!, 0.0001)
        assertEquals(0.125, MicroDosageLogic.parseInput("1/8")!!, 0.0001)
        assertEquals(0.25, MicroDosageLogic.parseInput("1/4")!!, 0.0001)
        assertEquals(1.5, MicroDosageLogic.parseInput("1 1/2")!!, 0.0001)

        assertNull(MicroDosageLogic.parseInput(""))
        assertNull(MicroDosageLogic.parseInput("1/0"))
        assertNull(MicroDosageLogic.parseInput("abc"))
        assertNull(MicroDosageLogic.parseInput("-0.5"))
    }

    @Test
    fun `pluralizes drops in russian`() {
        assertEquals("1 капля", MicroDosageLogic.formatWithUnit(1.0, DosageUnit.DROP))
        assertEquals("2 капли", MicroDosageLogic.formatWithUnit(2.0, DosageUnit.DROP))
        assertEquals("5 капель", MicroDosageLogic.formatWithUnit(5.0, DosageUnit.DROP))
        assertEquals("11 капель", MicroDosageLogic.formatWithUnit(11.0, DosageUnit.DROP))
        assertEquals("21 капля", MicroDosageLogic.formatWithUnit(21.0, DosageUnit.DROP))
    }
}
