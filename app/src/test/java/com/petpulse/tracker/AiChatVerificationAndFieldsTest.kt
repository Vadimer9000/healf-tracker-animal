package com.petpulse.tracker

import com.petpulse.tracker.core.network.api.AiChatResponseDto
import com.petpulse.tracker.core.network.api.ApiJson
import com.petpulse.tracker.feature.aichat.AiChatActionFieldFormatter
import com.petpulse.tracker.feature.aichat.AiChatViewModel
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class AiChatVerificationAndFieldsTest {

    @Test
    fun `decodes chat response with and without verification report`() {
        val withVerification = """
            {
              "threadTitle": "Вес Рекса",
              "replyText": "Исправила вес на 4.2 кг.",
              "proposedActions": [
                {
                  "actionId": "act_1",
                  "operation": "CREATE",
                  "entityType": "weightRecords",
                  "targetPetUuid": "pet-1",
                  "targetPetName": "Рекс",
                  "title": "Вес: 4.2 кг",
                  "data": { "weightGrams": 4200.0 }
                }
              ],
              "verification": {
                "status": "CORRECTED",
                "summary": "Исправлена ошибка единиц.",
                "checkedSources": ["TEXT", "IMAGE"],
                "corrections": [
                  {
                    "actionId": "act_1",
                    "field": "weightGrams",
                    "before": "420",
                    "after": "4200",
                    "reason": "Перевод кг в граммы"
                  }
                ],
                "issues": []
              },
              "quotaRemaining": 12
            }
        """.trimIndent()

        val decoded = ApiJson.instance.decodeFromString(AiChatResponseDto.serializer(), withVerification)
        assertNotNull(decoded.verification)
        assertEquals("CORRECTED", decoded.verification?.status)
        assertEquals(listOf("TEXT", "IMAGE"), decoded.verification?.checkedSources)
        assertEquals(1, decoded.verification?.corrections?.size)

        val legacyWithoutVerification = """
            {
              "replyText": "Ок",
              "proposedActions": [],
              "quotaRemaining": 11
            }
        """.trimIndent()
        val legacy = ApiJson.instance.decodeFromString(AiChatResponseDto.serializer(), legacyWithoutVerification)
        assertNull(legacy.verification)
        assertNull(AiChatViewModel.decodeVerification(null))
    }

    @Test
    fun `formats preview fields for weight and medication schedules`() {
        val weightData = buildJsonObject {
            put("weightGrams", 4200.0)
            put("note", "натощак")
        }
        val weightFields = AiChatActionFieldFormatter.formatPreviewFields(
            entityType = "weightRecords",
            data = weightData,
            zoneId = ZoneOffset.UTC
        )
        assertEquals("4.2 кг (4200 г)", weightFields.first { it.key == "weightGrams" }.value)
        assertEquals("натощак", weightFields.first { it.key == "note" }.value)

        val medData = buildJsonObject {
            put("medicationName", "Синулокс")
            put("dosageValue", 0.5)
            put("dosageUnitName", "ML")
            put("route", "ORAL")
            put("timesOfDayMinutes", buildJsonArray {
                add(JsonPrimitive(1260))
                add(JsonPrimitive(540))
            })
        }
        val medFields = AiChatActionFieldFormatter.formatPreviewFields(
            entityType = "medicationSchedules",
            data = medData,
            zoneId = ZoneOffset.UTC
        )
        assertEquals("09:00, 21:00", medFields.first { it.key == "timesOfDayMinutes" }.value)
        assertEquals("мл", medFields.first { it.key == "dosageUnitName" }.value)
        assertEquals("В рот", medFields.first { it.key == "route" }.value)
    }

    @Test
    fun `applies editable fields while preserving untouched keys and native types`() {
        val base = buildJsonObject {
            put("medicationName", "Энрофлоксацин")
            put("dosageValue", 0.1)
            put("dosageUnitName", "ML")
            put("episodeUuid", "ep-42")
            put("timesOfDayMinutes", buildJsonArray { add(JsonPrimitive(540)) })
        }
        val specs = AiChatActionFieldFormatter.buildEditableFields("medicationSchedules", base)
        val (updated, err) = AiChatActionFieldFormatter.applyEditableFields(
            baseData = base,
            specs = specs,
            editedValues = mapOf(
                "medicationName" to "Синулокс 50 мг",
                "dosageValue" to "0,25",
                "timesOfDayMinutes" to "08:30, 20:30"
            )
        )
        assertNull(err)
        assertNotNull(updated)
        assertEquals("ep-42", updated!!["episodeUuid"]?.jsonPrimitive?.content)
        assertEquals("Синулокс 50 мг", updated["medicationName"]?.jsonPrimitive?.content)
        assertEquals(0.25, updated["dosageValue"]?.jsonPrimitive?.doubleOrNull ?: -1.0, 0.0001)
        val mins = updated["timesOfDayMinutes"]?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull }
        assertEquals(listOf(510, 1230), mins)
    }

    @Test
    fun `rejects invalid numeric or time list input`() {
        val base = buildJsonObject { put("weightGrams", 4000.0) }
        val specs = AiChatActionFieldFormatter.buildEditableFields("weightRecords", base)
        val (badWeight, err) = AiChatActionFieldFormatter.applyEditableFields(
            baseData = base,
            specs = specs,
            editedValues = mapOf("weightGrams" to "abc")
        )
        assertNull(badWeight)
        assertNotNull(err)
        assertTrue(err!!.contains("Вес"))

        assertNull(AiChatActionFieldFormatter.parseMinutesList("25:00"))
        assertNull(AiChatActionFieldFormatter.parseMinutesList("9 утра"))
        assertEquals(listOf(540, 1260), AiChatActionFieldFormatter.parseMinutesList("21:00; 09:00"))
    }
}
