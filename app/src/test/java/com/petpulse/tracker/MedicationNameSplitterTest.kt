package com.petpulse.tracker

import com.petpulse.tracker.core.domain.care.CareFormatting
import com.petpulse.tracker.core.domain.care.MedicationNameSplitter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MedicationNameSplitterTest {

    @Test
    fun `splits comma separated medication names cleanly`() {
        val result = MedicationNameSplitter.split("Синулокс, Мелоксидил, Габапентин")
        assertEquals(listOf("Синулокс", "Мелоксидил", "Габапентин"), result)
    }

    @Test
    fun `splits semicolon separated and deduplicates`() {
        val result = MedicationNameSplitter.split("Энрофлоксацин; Преднизолон; Энрофлоксацин")
        assertEquals(listOf("Энрофлоксацин", "Преднизолон"), result)
    }

    @Test
    fun `returns empty for single medication name`() {
        assertTrue(MedicationNameSplitter.split("Синулокс").isEmpty())
        assertTrue(MedicationNameSplitter.split("Синулокс, ").isEmpty())
        assertTrue(MedicationNameSplitter.split("А, Б").isEmpty())
    }

    @Test
    fun `adds non breaking spaces for numbers units and numero`() {
        assertEquals("0.05\u00A0мл · 10\u00A0дн.", CareFormatting.withNbspUnits("0.05 мл · 10 дн."))
        assertEquals("№\u00A0123 · Каждые 12\u00A0ч", CareFormatting.withNbspUnits("№ 123 · Каждые 12 ч"))
        assertEquals("День\u00A02\u00A0из\u00A010", CareFormatting.dayProgress(2, 10))
    }
}
