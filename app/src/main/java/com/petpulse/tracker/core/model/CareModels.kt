package com.petpulse.tracker.core.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class EpisodeStatus(val labelRu: String) {
    ACTIVE("Активен"),
    COMPLETED("Завершён"),
    CANCELLED("Отменён")
}

@Serializable
enum class MedicationRoute(val labelRu: String) {
    ORAL("Перорально"),
    INJECTION("Инъекция"),
    DROPS_EYES_EARS("Капли (глаза/уши)"),
    TOPICAL("Наружно"),
    INHALATION("Ингаляция"),
    OTHER("Другое")
}

@Serializable
enum class SchedulePattern(val labelRu: String) {
    DAILY_FIXED_TIMES("По времени дня"),
    INTERVAL_HOURS("Каждые N ч"),
    EVERY_N_DAYS("Раз в N дн")
}

@Serializable
enum class ReminderPriority(val labelRu: String) {
    CRITICAL("Критический"),
    REGULAR("Обычный"),
    ADVANCE("Заблаговременно")
}

@Serializable
enum class PreventativeType(val labelRu: String) {
    VACCINATION("Прививка"),
    DEWORMING("Глистогонка"),
    FLEA_TICK("Блохи и клещи"),
    GROOMING_BATH("Груминг / купание"),
    EAR_CLEANING("Чистка ушей"),
    TEETH_CLEANING("Чистка зубов"),
    ANAL_GLANDS("Параанальные железы"),
    CHECKUP("Плановый осмотр"),
    CLAWS_BEAK_TEETH("Когти / клюв / зубы"),
    CAGE_CLEANING("Уборка клетки"),
    VITAMIN_C("Витамин C"),
    OTHER("Другое");

    fun defaultIntervalDays(): Long? = when (this) {
        VACCINATION -> 365L
        DEWORMING -> 90L
        FLEA_TICK -> 30L
        GROOMING_BATH -> 30L
        EAR_CLEANING -> 14L
        TEETH_CLEANING -> 7L
        ANAL_GLANDS -> 90L
        CHECKUP -> 180L
        CLAWS_BEAK_TEETH -> 21L
        CAGE_CLEANING -> 4L
        VITAMIN_C -> 1L
        OTHER -> null
    }

    companion object {
        fun orderedForSpecies(species: PetSpecies): List<PreventativeType> = when (species) {
            PetSpecies.CAT, PetSpecies.DOG -> listOf(
                VACCINATION,
                DEWORMING,
                FLEA_TICK,
                CHECKUP,
                GROOMING_BATH,
                EAR_CLEANING,
                TEETH_CLEANING,
                ANAL_GLANDS,
                CLAWS_BEAK_TEETH,
                OTHER
            )
            PetSpecies.GUINEA_PIG -> listOf(
                VITAMIN_C,
                CAGE_CLEANING,
                CLAWS_BEAK_TEETH,
                CHECKUP,
                FLEA_TICK,
                DEWORMING,
                GROOMING_BATH,
                OTHER
            )
            PetSpecies.RAT -> listOf(
                CAGE_CLEANING,
                CLAWS_BEAK_TEETH,
                CHECKUP,
                FLEA_TICK,
                DEWORMING,
                GROOMING_BATH,
                OTHER
            )
            PetSpecies.PARROT -> listOf(
                CLAWS_BEAK_TEETH,
                CAGE_CLEANING,
                CHECKUP,
                FLEA_TICK,
                DEWORMING,
                GROOMING_BATH,
                OTHER
            )
            PetSpecies.CUSTOM -> entries
        }
    }
}

@Serializable
enum class FoodAmountUnit(val labelRu: String, val symbolRu: String) {
    GRAMS("Граммы", "г"),
    SPOONS("Ложки", "лож."),
    SCOOPS("Мерки", "мер."),
    ML("Миллилитры", "мл")
}

@Serializable
enum class FoodReaction(val labelRu: String) {
    GOOD("Подходит"),
    NEUTRAL("Нейтрально"),
    ALLERGY_AVOID("Аллергия / избегать")
}

@Serializable
enum class TaskSourceType(val labelRu: String) {
    MEDICATION("Лекарство"),
    VACCINATION("Прививка"),
    DEWORMING_AUTO("Авто-глистогонка"),
    CLINIC_BOOKING_AUTO("Запись в клинику"),
    PREVENTATIVE("Уход"),
    VET_VISIT("Визит в клинику"),
    FOOD_FEEDING("Кормление"),
    FOOD_TRANSITION("Смена корма")
}

@Serializable
enum class TaskActionStatus(val labelRu: String) {
    COMPLETED("Выполнено"),
    SKIPPED("Пропущено"),
    SNOOZED("Отложено")
}

@Serializable
enum class SkipReason(val labelRu: String) {
    SPAT_OUT("Выплюнул"),
    REFUSED_FOOD("Отказался от еды"),
    OUT_OF_MEDS("Нет препарата"),
    PET_STRESSED("Стресс питомца"),
    OTHER("Другое")
}

@Immutable
@Serializable
data class TreatmentEpisode(
    val uuid: String,
    val petUuid: String,
    val title: String,
    val diagnosisNote: String? = null,
    val status: EpisodeStatus = EpisodeStatus.ACTIVE,
    val startedAt: Long,
    val endedAt: Long? = null,
    val createdAt: Long = startedAt,
    val updatedAt: Long = startedAt,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Immutable
@Serializable
data class MedicationSchedule(
    val uuid: String,
    val petUuid: String,
    val episodeUuid: String? = null,
    val medicationName: String,
    val dosageDisplay: String,
    val dosageValue: Float,
    val dosageUnitName: String,
    val route: MedicationRoute = MedicationRoute.ORAL,
    val pattern: SchedulePattern = SchedulePattern.DAILY_FIXED_TIMES,
    val timesOfDayMinutes: List<Int> = emptyList(),
    val intervalHours: Int? = null,
    val intervalDays: Int? = null,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long? = null,
    val priority: ReminderPriority = ReminderPriority.REGULAR,
    val instructions: String? = null,
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Immutable
@Serializable
data class PreventativeRecord(
    val uuid: String,
    val petUuid: String,
    val type: PreventativeType,
    val title: String,
    val brandOrVaccine: String? = null,
    val batchNumber: String? = null,
    val isRabies: Boolean = false,
    val administeredAt: Long,
    val nextDueDateEpochDay: Long? = null,
    val autoDewormingDaysBefore: Int? = null,
    val reminderLeadDaysCsv: String? = null,
    val reminderTimeMinutes: Int? = null,
    val clinicBookingEnabled: Boolean = true,
    val stickerPhotoPath: String? = null,
    val note: String? = null,
    val createdAt: Long = administeredAt,
    val updatedAt: Long = administeredAt,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Immutable
@Serializable
data class FoodProfile(
    val uuid: String,
    val petUuid: String,
    val brandName: String,
    val flavorOrType: String? = null,
    val dailyAmount: Float,
    val amountUnit: FoodAmountUnit = FoodAmountUnit.GRAMS,
    val feedingsPerDay: Int = 2,
    val feedingTimesMinutes: List<Int> = emptyList(),
    val isCurrent: Boolean = true,
    val packWeightGrams: Float? = null,
    val remainingGrams: Float? = null,
    val lowStockAlertDays: Int = 5,
    val reaction: FoodReaction = FoodReaction.GOOD,
    val forbiddenFoodsNote: String? = null,
    val note: String? = null,
    val isTemporary: Boolean = false,
    val overridesFoodUuid: String? = null,
    val endDateEpochDay: Long? = null,
    val episodeUuid: String? = null,
    val autoDeductEnabled: Boolean = true,
    val autoDeductBufferMinutes: Int = 60,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Immutable
@Serializable
data class FoodTransition(
    val uuid: String,
    val petUuid: String,
    val fromFoodName: String,
    val toFoodName: String,
    val startDateEpochDay: Long,
    val durationDays: Int = 7,
    val dailyTotalGrams: Float? = null,
    val isActive: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Immutable
@Serializable
data class TaskActionLog(
    val uuid: String,
    val petUuid: String,
    val occurrenceKey: String,
    val sourceType: TaskSourceType,
    val sourceUuid: String,
    val scheduledAt: Long,
    val status: TaskActionStatus,
    val actedAt: Long,
    val snoozedUntil: Long? = null,
    val skipReason: SkipReason? = null,
    val note: String? = null,
    val actualAmountGrams: Float? = null,
    val portionFraction: Float? = null,
    val isAutoLogged: Boolean = false,
    val createdAt: Long = actedAt,
    val updatedAt: Long = actedAt,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)
