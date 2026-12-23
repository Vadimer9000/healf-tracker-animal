package com.petpulse.tracker.core.export.backup

import com.petpulse.tracker.core.model.BreathingRecord
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodTransition
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.SymptomLog
import com.petpulse.tracker.core.model.TaskActionLog
import com.petpulse.tracker.core.model.TemperatureRecord
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.model.WeightRecord
import kotlinx.serialization.Serializable

@Serializable
data class PetPulseBackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long,
    val appVersion: String,
    val pets: List<Pet> = emptyList(),
    val weightRecords: List<WeightRecord> = emptyList(),
    val temperatureRecords: List<TemperatureRecord> = emptyList(),
    val breathingRecords: List<BreathingRecord> = emptyList(),
    val symptomLogs: List<SymptomLog> = emptyList(),
    val treatmentEpisodes: List<TreatmentEpisode> = emptyList(),
    val medicationSchedules: List<MedicationSchedule> = emptyList(),
    val preventativeRecords: List<PreventativeRecord> = emptyList(),
    val foodProfiles: List<FoodProfile> = emptyList(),
    val foodTransitions: List<FoodTransition> = emptyList(),
    val taskActionLogs: List<TaskActionLog> = emptyList(),
    val vetClinics: List<VetClinic> = emptyList(),
    val vetDoctors: List<VetDoctor> = emptyList(),
    val vetVisits: List<VetVisit> = emptyList()
) {
    val activePetsCount: Int
        get() = pets.count { !it.isDeleted }

    val totalRecordsCount: Int
        get() = pets.size +
            weightRecords.size +
            temperatureRecords.size +
            breathingRecords.size +
            symptomLogs.size +
            treatmentEpisodes.size +
            medicationSchedules.size +
            preventativeRecords.size +
            foodProfiles.size +
            foodTransitions.size +
            taskActionLogs.size +
            vetClinics.size +
            vetDoctors.size +
            vetVisits.size

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

enum class BackupImportMode(val labelRu: String, val descriptionRu: String) {
    MERGE_BY_UPDATED_AT(
        labelRu = "Объединить",
        descriptionRu = "Для каждой записи сохраняется версия с более свежим updatedAt"
    ),
    REPLACE_ALL(
        labelRu = "Заменить всё",
        descriptionRu = "Полностью заменяет локальные данные содержимым файла"
    )
}

data class BackupSummary(
    val petsCount: Int,
    val totalRecordsCount: Int
)
