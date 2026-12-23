package com.petpulse.tracker

import com.petpulse.tracker.core.network.osm.OsmResponseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OsmResponseParserTest {

    @Test
    fun parsesNodeAndWayWithCenterFiltersNamelessAndDeduplicates() {
        val sampleJson = """
            {
              "version": 0.6,
              "elements": [
                {
                  "type": "node",
                  "id": 101,
                  "lat": 59.9343,
                  "lon": 30.3351,
                  "tags": {
                    "amenity": "veterinary",
                    "name": "Ветклиника Друг",
                    "addr:street": "Невский проспект",
                    "addr:housenumber": "10",
                    "contact:phone": "+7 812 000-00-01",
                    "opening_hours": "24/7"
                  }
                },
                {
                  "type": "way",
                  "id": 202,
                  "center": { "lat": 59.9400, "lon": 30.3500 },
                  "tags": {
                    "amenity": "veterinary",
                    "name:ru": "Клиника Лапка",
                    "addr:full": "г. Санкт-Петербург, ул. Садовая, 5",
                    "phone": "+7 812 000-00-02",
                    "opening_hours": "Mo-Su 09:00-21:00"
                  }
                },
                {
                  "type": "node",
                  "id": 303,
                  "lat": 59.9500,
                  "lon": 30.3600,
                  "tags": {
                    "amenity": "veterinary"
                  }
                },
                {
                  "type": "way",
                  "id": 404,
                  "center": { "lat": 59.9343, "lon": 30.3351 },
                  "tags": {
                    "amenity": "veterinary",
                    "name": "Ветклиника Друг",
                    "addr:street": "Невский проспект",
                    "addr:housenumber": "10"
                  }
                }
              ]
            }
        """.trimIndent()

        val result = OsmResponseParser.parse(
            rawJson = sampleJson,
            cityKey = "Санкт-Петербург",
            fetchedAt = 123_456L
        )

        assertEquals(2, result.size)

        // 24/7 clinics sorted first
        val first = result[0]
        assertEquals("node/101", first.osmId)
        assertEquals("санкт-петербург", first.cityKey)
        assertEquals("Ветклиника Друг", first.name)
        assertEquals("Невский проспект, 10", first.address)
        assertEquals("+7 812 000-00-01", first.phone)
        assertTrue(first.is24Hours)
        assertEquals(59.9343, first.latitude!!, 0.0001)
        assertEquals(30.3351, first.longitude!!, 0.0001)
        assertEquals(123_456L, first.fetchedAt)

        val second = result[1]
        assertEquals("way/202", second.osmId)
        assertEquals("Клиника Лапка", second.name)
        assertEquals("г. Санкт-Петербург, ул. Садовая, 5", second.address)
        assertEquals("+7 812 000-00-02", second.phone)
        assertFalse(second.is24Hours)
        assertEquals(59.9400, second.latitude!!, 0.0001)
        assertEquals(30.3500, second.longitude!!, 0.0001)
    }

    @Test
    fun detects24HoursAndHandlesMissingFields() {
        val sampleJson = """
            {
              "elements": [
                {
                  "type": "node",
                  "id": 1,
                  "tags": {
                    "name": "Айболит",
                    "opening_hours": "Mo-Su 00:00-24:00"
                  }
                }
              ]
            }
        """.trimIndent()

        val result = OsmResponseParser.parse(sampleJson, "Казань", 999L)
        assertEquals(1, result.size)
        assertTrue(result[0].is24Hours)
        assertNull(result[0].address)
        assertNull(result[0].phone)
        assertNull(result[0].latitude)
    }
}
