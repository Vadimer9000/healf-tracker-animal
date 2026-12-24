package com.petpulse.tracker.core.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class TempMeasurementSite(val labelRu: String) {
    RECTAL("Ректально"),
    EAR("Ушной"),
    SURFACE("Поверхность"),
    OTHER("Другое")
}

@Serializable
enum class SymptomSeverity(val labelRu: String) {
    MILD("Лёгкий"),
    MODERATE("Средний"),
    SEVERE("Тяжёлый")
}

@Serializable
enum class SymptomTag(val labelRu: String) {
    APPETITE_LOSS("Снижение/отказ от еды"),
    LETHARGY("Вялость"),
    SNEEZING_WHEEZING("Чихание / хрипы"),
    PORPHYRIN("Порфирин"),
    VOMITING("Рвота"),
    STOOL_DROPPINGS("Стул / помёт"),
    EXCESSIVE_THIRST("Жажда"),
    ITCHING_SKIN("Зуд / расчёсы"),
    LIMPING("Хромота"),
    DISCHARGE("Выделения"),
    FEATHER_MOLTING("Линька / хохлится"),
    BEHAVIOR_STRESS("Беспокойство / стресс"),
    OTHER("Другое");

    companion object {
        fun orderedForSpecies(species: PetSpecies): List<SymptomTag> {
            val priority = when (species) {
                PetSpecies.RAT -> listOf(
                    PORPHYRIN,
                    SNEEZING_WHEEZING,
                    APPETITE_LOSS,
                    LETHARGY,
                    DISCHARGE,
                    STOOL_DROPPINGS,
                    ITCHING_SKIN,
                    BEHAVIOR_STRESS,
                    LIMPING,
                    EXCESSIVE_THIRST,
                    VOMITING,
                    FEATHER_MOLTING
                )

                PetSpecies.GUINEA_PIG -> listOf(
                    APPETITE_LOSS,
                    STOOL_DROPPINGS,
                    SNEEZING_WHEEZING,
                    LETHARGY,
                    ITCHING_SKIN,
                    DISCHARGE,
                    LIMPING,
                    EXCESSIVE_THIRST,
                    BEHAVIOR_STRESS,
                    PORPHYRIN,
                    VOMITING,
                    FEATHER_MOLTING
                )

                PetSpecies.PARROT -> listOf(
                    STOOL_DROPPINGS,
                    FEATHER_MOLTING,
                    LETHARGY,
                    APPETITE_LOSS,
                    SNEEZING_WHEEZING,
                    DISCHARGE,
                    BEHAVIOR_STRESS,
                    ITCHING_SKIN,
                    VOMITING,
                    LIMPING,
                    EXCESSIVE_THIRST,
                    PORPHYRIN
                )

                PetSpecies.CAT, PetSpecies.DOG -> listOf(
                    VOMITING,
                    STOOL_DROPPINGS,
                    APPETITE_LOSS,
                    LETHARGY,
                    EXCESSIVE_THIRST,
                    ITCHING_SKIN,
                    LIMPING,
                    SNEEZING_WHEEZING,
                    DISCHARGE,
                    BEHAVIOR_STRESS,
                    PORPHYRIN,
                    FEATHER_MOLTING
                )

                PetSpecies.CUSTOM -> listOf(
                    APPETITE_LOSS,
                    LETHARGY,
                    STOOL_DROPPINGS,
                    SNEEZING_WHEEZING,
                    DISCHARGE,
                    VOMITING,
                    EXCESSIVE_THIRST,
                    ITCHING_SKIN,
                    LIMPING,
                    BEHAVIOR_STRESS,
                    PORPHYRIN,
                    FEATHER_MOLTING
                )
            }
            val result = ArrayList<SymptomTag>(entries.size)
            result.addAll(priority)
            entries.forEach { tag ->
                if (tag != OTHER && tag !in result) {
                    result.add(tag)
                }
            }
            result.add(OTHER)
            return result
        }

        fun primaryForSpecies(species: PetSpecies): List<SymptomTag> {
            val excluded = when (species) {
                PetSpecies.CAT, PetSpecies.DOG -> setOf(PORPHYRIN, FEATHER_MOLTING)
                PetSpecies.RAT -> setOf(FEATHER_MOLTING, VOMITING)
                PetSpecies.GUINEA_PIG -> setOf(PORPHYRIN, FEATHER_MOLTING, VOMITING)
                PetSpecies.PARROT -> setOf(PORPHYRIN, VOMITING)
                PetSpecies.CUSTOM -> emptySet()
            }
            return orderedForSpecies(species).filterNot { it in excluded }
        }
    }
}

@Immutable
@Serializable
data class WeightRecord(
    val uuid: String,
    val petUuid: String,
    val weightGrams: Float,
    val recordedAt: Long,
    val note: String? = null,
    val createdAt: Long = recordedAt,
    val updatedAt: Long = recordedAt,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Immutable
@Serializable
data class TemperatureRecord(
    val uuid: String,
    val petUuid: String,
    val tempCelsius: Float,
    val measurementSite: TempMeasurementSite = TempMeasurementSite.RECTAL,
    val recordedAt: Long,
    val note: String? = null,
    val createdAt: Long = recordedAt,
    val updatedAt: Long = recordedAt,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Immutable
@Serializable
data class BreathingRecord(
    val uuid: String,
    val petUuid: String,
    val breathsPerMinute: Int,
    val durationSeconds: Int,
    val tapCount: Int,
    val isSleeping: Boolean = true,
    val recordedAt: Long,
    val note: String? = null,
    val createdAt: Long = recordedAt,
    val updatedAt: Long = recordedAt,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Immutable
@Serializable
data class SymptomLog(
    val uuid: String,
    val petUuid: String,
    val tags: Set<SymptomTag>,
    val severity: SymptomSeverity = SymptomSeverity.MILD,
    val description: String? = null,
    val photoPaths: List<String> = emptyList(),
    val recordedAt: Long,
    val createdAt: Long = recordedAt,
    val updatedAt: Long = recordedAt,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)
