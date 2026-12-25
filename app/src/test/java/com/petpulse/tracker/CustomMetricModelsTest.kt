package com.petpulse.tracker

import com.petpulse.tracker.core.model.CustomMetricDefinition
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
}
