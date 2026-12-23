package com.petpulse.tracker

import com.petpulse.tracker.core.export.backup.BackupImportMode
import com.petpulse.tracker.core.export.backup.BackupMergeEngine
import com.petpulse.tracker.core.export.backup.PetPulseBackupPayload
import com.petpulse.tracker.core.model.ClinicSpecialization
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.model.WeightRecord
import com.petpulse.tracker.core.model.WeightUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupMergeEngineTest {

    private fun samplePet(uuid: String, name: String, updatedAt: Long, isDeleted: Boolean = false) = Pet(
        uuid = uuid,
        createdAt = 100L,
        updatedAt = updatedAt,
        isDeleted = isDeleted,
        name = name,
        species = PetSpecies.RAT,
        weightUnit = WeightUnit.GRAMS,
        enabledModules = SpeciesPresets.rat.defaultModules
    )

    @Test
    fun roundTripSerializationPreservesAllFieldsIncludingSoftDeleted() {
        val original = PetPulseBackupPayload(
            schemaVersion = 1,
            exportedAt = 5_000L,
            appVersion = "0.1.0",
            pets = listOf(
                samplePet("p1", "Бусинка", updatedAt = 1_000L),
                samplePet("p2", "Архив", updatedAt = 2_000L, isDeleted = true)
            ),
            weightRecords = listOf(
                WeightRecord("w1", "p1", 390f, recordedAt = 1_500L, updatedAt = 1_500L)
            ),
            vetClinics = listOf(
                VetClinic(
                    uuid = "c1",
                    name = "ЗооВет",
                    city = "Москва",
                    is24Hours = true,
                    specializations = setOf(ClinicSpecialization.RATOLOGIST, ClinicSpecialization.EMERGENCY_24_7),
                    createdAt = 1_000L,
                    updatedAt = 2_000L
                )
            ),
            vetVisits = listOf(
                VetVisit(
                    uuid = "v1",
                    petUuid = "p1",
                    clinicUuid = "c1",
                    visitedAt = 3_000L,
                    reason = "Осмотр",
                    diagnosis = "Здорова",
                    createdAt = 3_000L,
                    updatedAt = 3_000L
                )
            )
        )

        val encoded = BackupMergeEngine.encodePayload(original)
        val decoded = BackupMergeEngine.decodePayload(encoded)

        assertEquals(original, decoded)
        assertEquals(1, decoded.activePetsCount)
        assertTrue(decoded.pets[1].isDeleted)
        assertEquals(5, decoded.totalRecordsCount)
    }

    @Test
    fun mergeByUpdatedAtPicksNewerAndAddsMissing() {
        val existing = PetPulseBackupPayload(
            exportedAt = 1_000L,
            appVersion = "0.1.0",
            pets = listOf(
                samplePet("p1", "Старое имя", updatedAt = 200L),
                samplePet("p2", "Локальный новее", updatedAt = 900L)
            ),
            weightRecords = listOf(
                WeightRecord("w1", "p1", 350f, recordedAt = 100L, updatedAt = 100L)
            )
        )
        val incoming = PetPulseBackupPayload(
            exportedAt = 2_000L,
            appVersion = "0.2.0",
            pets = listOf(
                samplePet("p1", "Новое имя", updatedAt = 500L),
                samplePet("p2", "Старое из файла", updatedAt = 400L),
                samplePet("p3", "Новый питомец", updatedAt = 600L)
            ),
            weightRecords = listOf(
                WeightRecord("w2", "p3", 410f, recordedAt = 600L, updatedAt = 600L)
            )
        )

        val merged = BackupMergeEngine.mergePayloads(
            existing = existing,
            incoming = incoming,
            mode = BackupImportMode.MERGE_BY_UPDATED_AT,
            nowMillis = 9_999L
        )

        val petsById = merged.pets.associateBy { it.uuid }
        assertEquals(3, petsById.size)
        assertEquals("Новое имя", petsById["p1"]?.name)
        assertEquals("Локальный новее", petsById["p2"]?.name)
        assertEquals("Новый питомец", petsById["p3"]?.name)
        assertEquals(2, merged.weightRecords.size)
        assertEquals(9_999L, merged.exportedAt)
    }

    @Test
    fun replaceAllUsesIncomingPayload() {
        val existing = PetPulseBackupPayload(
            exportedAt = 1_000L,
            appVersion = "0.1.0",
            pets = listOf(samplePet("p1", "Старый", updatedAt = 9_000L))
        )
        val incoming = PetPulseBackupPayload(
            exportedAt = 2_000L,
            appVersion = "0.2.0",
            pets = listOf(samplePet("p2", "Только новый", updatedAt = 100L))
        )

        val replaced = BackupMergeEngine.mergePayloads(
            existing = existing,
            incoming = incoming,
            mode = BackupImportMode.REPLACE_ALL,
            nowMillis = 5_000L
        )

        assertEquals(1, replaced.pets.size)
        assertEquals("p2", replaced.pets.first().uuid)
        assertEquals("Только новый", replaced.pets.first().name)
    }
}
