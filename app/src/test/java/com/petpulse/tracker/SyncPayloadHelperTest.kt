package com.petpulse.tracker

import com.petpulse.tracker.core.sync.SyncPayloadHelper
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPayloadHelperTest {

    @Test
    fun `contains exactly 19 synced entity types matching backend config`() {
        val expected = listOf(
            "pets",
            "weightRecords",
            "temperatureRecords",
            "breathingRecords",
            "symptomLogs",
            "treatmentEpisodes",
            "medicationSchedules",
            "preventativeRecords",
            "foodProfiles",
            "foodTransitions",
            "taskActionLogs",
            "vetClinics",
            "vetDoctors",
            "vetVisits",
            "aiChatThreads",
            "aiChatMessages",
            "aiChangeLogs",
            "customMetrics",
            "customMetricRecords"
        )
        assertEquals(19, SyncPayloadHelper.ALL_ENTITY_TYPES.size)
        assertEquals(expected, SyncPayloadHelper.ALL_ENTITY_TYPES)
    }

    @Test
    fun `rewrites local file paths to remote refs on push and back on pull`() = runTest {
        val petPayload = JsonObject(
            mapOf(
                "uuid" to JsonPrimitive("pet-1"),
                "name" to JsonPrimitive("Буся"),
                "photoPath" to JsonPrimitive("/data/user/0/com.petpulse.tracker/files/pet_photos/pet-1.jpg")
            )
        )
        val pushedPet = SyncPayloadHelper.transformFileFields(SyncPayloadHelper.ENTITY_PETS, petPayload) { local ->
            assertTrue(local.endsWith("pet-1.jpg"))
            SyncPayloadHelper.toRemoteFileRef("file-abc")
        }
        assertEquals("petpulse-file://file-abc", pushedPet["photoPath"]?.jsonPrimitive?.content)

        val pulledPet = SyncPayloadHelper.transformFileFields(SyncPayloadHelper.ENTITY_PETS, pushedPet) { ref ->
            val id = SyncPayloadHelper.extractRemoteFileId(ref)
            assertEquals("file-abc", id)
            "/files/pet_photos/$id.jpg"
        }
        assertEquals("/files/pet_photos/file-abc.jpg", pulledPet["photoPath"]?.jsonPrimitive?.content)
    }

    @Test
    fun `rewrites array path fields for symptoms and visits`() = runTest {
        val visitPayload = JsonObject(
            mapOf(
                "uuid" to JsonPrimitive("v-1"),
                "attachmentPaths" to JsonArray(
                    listOf(
                        JsonPrimitive("/files/visit_attachments/a.jpg"),
                        JsonPrimitive("/files/visit_attachments/b.pdf")
                    )
                )
            )
        )
        val pushed = SyncPayloadHelper.transformFileFields(SyncPayloadHelper.ENTITY_VET_VISITS, visitPayload) { path ->
            if (path.endsWith(".pdf")) "petpulse-file://pdf-1" else "petpulse-file://img-1"
        }
        val refs = pushed["attachmentPaths"]!!.jsonArray.map { it.jsonPrimitive.content }
        assertEquals(listOf("petpulse-file://img-1", "petpulse-file://pdf-1"), refs)
    }

    @Test
    fun `LWW resolution follows incoming updatedAt greater or equal rule`() {
        assertTrue(SyncPayloadHelper.shouldApplyIncoming(incomingUpdatedAt = 100L, localUpdatedAt = null))
        assertTrue(SyncPayloadHelper.shouldApplyIncoming(incomingUpdatedAt = 200L, localUpdatedAt = 100L))
        assertTrue(SyncPayloadHelper.shouldApplyIncoming(incomingUpdatedAt = 100L, localUpdatedAt = 100L))
        assertFalse(SyncPayloadHelper.shouldApplyIncoming(incomingUpdatedAt = 99L, localUpdatedAt = 100L))
    }

    @Test
    fun `remote ref extraction and mime detection behave safely`() {
        assertEquals("abc-123", SyncPayloadHelper.extractRemoteFileId("petpulse-file://abc-123"))
        assertNull(SyncPayloadHelper.extractRemoteFileId("/local/path/a.jpg"))
        assertEquals("application/pdf", SyncPayloadHelper.guessMimeType("/x/report.PDF"))
        assertEquals("image/png", SyncPayloadHelper.guessMimeType("/x/a.png"))
        assertEquals("image/webp", SyncPayloadHelper.guessMimeType("/x/a.webp"))
        assertEquals("image/jpeg", SyncPayloadHelper.guessMimeType("/x/a.jpg"))
        assertEquals("audio/mp4", SyncPayloadHelper.guessMimeType("/x/voice.m4a"))
        assertEquals("audio/ogg", SyncPayloadHelper.guessMimeType("/x/voice.ogg"))
    }
}
