package com.petpulse.tracker.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.petpulse.tracker.core.model.EpisodeStatus
import com.petpulse.tracker.core.model.FoodAmountUnit
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodReaction
import com.petpulse.tracker.core.model.FoodTransition
import com.petpulse.tracker.core.model.MedicationRoute
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.model.SchedulePattern
import com.petpulse.tracker.core.model.SkipReason
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.TaskActionLog
import com.petpulse.tracker.core.model.TaskActionStatus
import com.petpulse.tracker.core.model.TaskSourceType
import com.petpulse.tracker.core.model.TreatmentEpisode

@Entity(
    tableName = "treatment_episodes",
    indices = [
        Index(value = ["petUuid"]),
        Index(value = ["status"])
    ]
)
data class TreatmentEpisodeEntity(
    @PrimaryKey
    val uuid: String,
    val petUuid: String,
    val title: String,
    val diagnosisNote: String? = null,
    val status: EpisodeStatus,
    val startedAt: Long,
    val endedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "medication_schedules",
    indices = [
        Index(value = ["petUuid"]),
        Index(value = ["episodeUuid"]),
        Index(value = ["isActive"])
    ]
)
data class MedicationScheduleEntity(
    @PrimaryKey
    val uuid: String,
    val petUuid: String,
    val episodeUuid: String? = null,
    val medicationName: String,
    val dosageDisplay: String,
    val dosageValue: Float,
    val dosageUnitName: String,
    val route: MedicationRoute,
    val pattern: SchedulePattern,
    val timesOfDayMinutes: List<Int>,
    val intervalHours: Int? = null,
    val intervalDays: Int? = null,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long? = null,
    val priority: ReminderPriority,
    val instructions: String? = null,
    val isActive: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "preventative_records",
    indices = [
        Index(value = ["petUuid"]),
        Index(value = ["type"]),
        Index(value = ["nextDueDateEpochDay"])
    ]
)
data class PreventativeRecordEntity(
    @PrimaryKey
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
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "food_profiles",
    indices = [
        Index(value = ["petUuid"]),
        Index(value = ["isCurrent"])
    ]
)
data class FoodProfileEntity(
    @PrimaryKey
    val uuid: String,
    val petUuid: String,
    val brandName: String,
    val flavorOrType: String? = null,
    val dailyAmount: Float,
    val amountUnit: FoodAmountUnit,
    val feedingsPerDay: Int,
    val feedingTimesMinutes: List<Int>,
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
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "food_transitions",
    indices = [
        Index(value = ["petUuid"]),
        Index(value = ["isActive"])
    ]
)
data class FoodTransitionEntity(
    @PrimaryKey
    val uuid: String,
    val petUuid: String,
    val fromFoodName: String,
    val toFoodName: String,
    val startDateEpochDay: Long,
    val durationDays: Int,
    val dailyTotalGrams: Float? = null,
    val isActive: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

@Entity(
    tableName = "task_action_logs",
    indices = [
        Index(value = ["petUuid"]),
        Index(value = ["occurrenceKey"]),
        Index(value = ["scheduledAt"])
    ]
)
data class TaskActionLogEntity(
    @PrimaryKey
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
    val createdAt: Long,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

fun TreatmentEpisodeEntity.toDomain(): TreatmentEpisode = TreatmentEpisode(
    uuid = uuid,
    petUuid = petUuid,
    title = title,
    diagnosisNote = diagnosisNote,
    status = status,
    startedAt = startedAt,
    endedAt = endedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun TreatmentEpisode.toEntity(): TreatmentEpisodeEntity = TreatmentEpisodeEntity(
    uuid = uuid,
    petUuid = petUuid,
    title = title,
    diagnosisNote = diagnosisNote,
    status = status,
    startedAt = startedAt,
    endedAt = endedAt,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun MedicationScheduleEntity.toDomain(): MedicationSchedule = MedicationSchedule(
    uuid = uuid,
    petUuid = petUuid,
    episodeUuid = episodeUuid,
    medicationName = medicationName,
    dosageDisplay = dosageDisplay,
    dosageValue = dosageValue,
    dosageUnitName = dosageUnitName,
    route = route,
    pattern = pattern,
    timesOfDayMinutes = timesOfDayMinutes,
    intervalHours = intervalHours,
    intervalDays = intervalDays,
    startDateEpochDay = startDateEpochDay,
    endDateEpochDay = endDateEpochDay,
    priority = priority,
    instructions = instructions,
    isActive = isActive,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun MedicationSchedule.toEntity(): MedicationScheduleEntity = MedicationScheduleEntity(
    uuid = uuid,
    petUuid = petUuid,
    episodeUuid = episodeUuid,
    medicationName = medicationName,
    dosageDisplay = dosageDisplay,
    dosageValue = dosageValue,
    dosageUnitName = dosageUnitName,
    route = route,
    pattern = pattern,
    timesOfDayMinutes = timesOfDayMinutes,
    intervalHours = intervalHours,
    intervalDays = intervalDays,
    startDateEpochDay = startDateEpochDay,
    endDateEpochDay = endDateEpochDay,
    priority = priority,
    instructions = instructions,
    isActive = isActive,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun PreventativeRecordEntity.toDomain(): PreventativeRecord = PreventativeRecord(
    uuid = uuid,
    petUuid = petUuid,
    type = type,
    title = title,
    brandOrVaccine = brandOrVaccine,
    batchNumber = batchNumber,
    isRabies = isRabies,
    administeredAt = administeredAt,
    nextDueDateEpochDay = nextDueDateEpochDay,
    autoDewormingDaysBefore = autoDewormingDaysBefore,
    reminderLeadDaysCsv = reminderLeadDaysCsv,
    reminderTimeMinutes = reminderTimeMinutes,
    clinicBookingEnabled = clinicBookingEnabled,
    stickerPhotoPath = stickerPhotoPath,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun PreventativeRecord.toEntity(): PreventativeRecordEntity = PreventativeRecordEntity(
    uuid = uuid,
    petUuid = petUuid,
    type = type,
    title = title,
    brandOrVaccine = brandOrVaccine,
    batchNumber = batchNumber,
    isRabies = isRabies,
    administeredAt = administeredAt,
    nextDueDateEpochDay = nextDueDateEpochDay,
    autoDewormingDaysBefore = autoDewormingDaysBefore,
    reminderLeadDaysCsv = reminderLeadDaysCsv,
    reminderTimeMinutes = reminderTimeMinutes,
    clinicBookingEnabled = clinicBookingEnabled,
    stickerPhotoPath = stickerPhotoPath,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun FoodProfileEntity.toDomain(): FoodProfile = FoodProfile(
    uuid = uuid,
    petUuid = petUuid,
    brandName = brandName,
    flavorOrType = flavorOrType,
    dailyAmount = dailyAmount,
    amountUnit = amountUnit,
    feedingsPerDay = feedingsPerDay,
    feedingTimesMinutes = feedingTimesMinutes,
    isCurrent = isCurrent,
    packWeightGrams = packWeightGrams,
    remainingGrams = remainingGrams,
    lowStockAlertDays = lowStockAlertDays,
    reaction = reaction,
    forbiddenFoodsNote = forbiddenFoodsNote,
    note = note,
    isTemporary = isTemporary,
    overridesFoodUuid = overridesFoodUuid,
    endDateEpochDay = endDateEpochDay,
    episodeUuid = episodeUuid,
    autoDeductEnabled = autoDeductEnabled,
    autoDeductBufferMinutes = autoDeductBufferMinutes,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun FoodProfile.toEntity(): FoodProfileEntity = FoodProfileEntity(
    uuid = uuid,
    petUuid = petUuid,
    brandName = brandName,
    flavorOrType = flavorOrType,
    dailyAmount = dailyAmount,
    amountUnit = amountUnit,
    feedingsPerDay = feedingsPerDay,
    feedingTimesMinutes = feedingTimesMinutes,
    isCurrent = isCurrent,
    packWeightGrams = packWeightGrams,
    remainingGrams = remainingGrams,
    lowStockAlertDays = lowStockAlertDays,
    reaction = reaction,
    forbiddenFoodsNote = forbiddenFoodsNote,
    note = note,
    isTemporary = isTemporary,
    overridesFoodUuid = overridesFoodUuid,
    endDateEpochDay = endDateEpochDay,
    episodeUuid = episodeUuid,
    autoDeductEnabled = autoDeductEnabled,
    autoDeductBufferMinutes = autoDeductBufferMinutes,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun FoodTransitionEntity.toDomain(): FoodTransition = FoodTransition(
    uuid = uuid,
    petUuid = petUuid,
    fromFoodName = fromFoodName,
    toFoodName = toFoodName,
    startDateEpochDay = startDateEpochDay,
    durationDays = durationDays,
    dailyTotalGrams = dailyTotalGrams,
    isActive = isActive,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun FoodTransition.toEntity(): FoodTransitionEntity = FoodTransitionEntity(
    uuid = uuid,
    petUuid = petUuid,
    fromFoodName = fromFoodName,
    toFoodName = toFoodName,
    startDateEpochDay = startDateEpochDay,
    durationDays = durationDays,
    dailyTotalGrams = dailyTotalGrams,
    isActive = isActive,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun TaskActionLogEntity.toDomain(): TaskActionLog = TaskActionLog(
    uuid = uuid,
    petUuid = petUuid,
    occurrenceKey = occurrenceKey,
    sourceType = sourceType,
    sourceUuid = sourceUuid,
    scheduledAt = scheduledAt,
    status = status,
    actedAt = actedAt,
    snoozedUntil = snoozedUntil,
    skipReason = skipReason,
    note = note,
    actualAmountGrams = actualAmountGrams,
    portionFraction = portionFraction,
    isAutoLogged = isAutoLogged,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)

fun TaskActionLog.toEntity(): TaskActionLogEntity = TaskActionLogEntity(
    uuid = uuid,
    petUuid = petUuid,
    occurrenceKey = occurrenceKey,
    sourceType = sourceType,
    sourceUuid = sourceUuid,
    scheduledAt = scheduledAt,
    status = status,
    actedAt = actedAt,
    snoozedUntil = snoozedUntil,
    skipReason = skipReason,
    note = note,
    actualAmountGrams = actualAmountGrams,
    portionFraction = portionFraction,
    isAutoLogged = isAutoLogged,
    createdAt = createdAt,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = syncStatus
)
