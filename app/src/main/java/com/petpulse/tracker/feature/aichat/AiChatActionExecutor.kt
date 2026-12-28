package com.petpulse.tracker.feature.aichat

import com.petpulse.tracker.core.database.AiChatRepository
import com.petpulse.tracker.core.database.CareDao
import com.petpulse.tracker.core.database.CareRepository
import com.petpulse.tracker.core.database.ClinicRepository
import com.petpulse.tracker.core.database.CustomMetricRepository
import com.petpulse.tracker.core.database.PetPhotoStorage
import com.petpulse.tracker.core.database.PetRepository
import com.petpulse.tracker.core.database.ReminderRescheduler
import com.petpulse.tracker.core.database.VitalsRepository
import com.petpulse.tracker.core.database.toEntity
import com.petpulse.tracker.core.model.AiChangeLogEntry
import com.petpulse.tracker.core.model.AiChangeOperation
import com.petpulse.tracker.core.model.BreathingRecord
import com.petpulse.tracker.core.model.ClinicSpecialization
import com.petpulse.tracker.core.model.EpisodeStatus
import com.petpulse.tracker.core.model.FoodAmountUnit
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodReaction
import com.petpulse.tracker.core.model.FoodTransition
import com.petpulse.tracker.core.model.MedicationRoute
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetAgeFormatter
import com.petpulse.tracker.core.model.PetSex
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.model.SchedulePattern
import com.petpulse.tracker.core.model.SkipReason
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.SymptomLog
import com.petpulse.tracker.core.model.SymptomSeverity
import android.content.Context
import com.petpulse.tracker.core.notifications.WeightAlertNotifier
import dagger.hilt.android.qualifiers.ApplicationContext
import com.petpulse.tracker.core.model.SymptomTag
import com.petpulse.tracker.core.model.SyncStatus
import com.petpulse.tracker.core.model.TaskActionLog
import com.petpulse.tracker.core.model.TaskActionStatus
import com.petpulse.tracker.core.model.TaskSourceType
import com.petpulse.tracker.core.model.TempMeasurementSite
import com.petpulse.tracker.core.model.TemperatureRecord
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.model.WeightRecord
import com.petpulse.tracker.core.model.WeightUnit
import com.petpulse.tracker.core.network.api.AccountSessionStore
import com.petpulse.tracker.core.network.api.ApiJson
import com.petpulse.tracker.core.network.api.ProposedChatActionDto
import com.petpulse.tracker.core.preferences.PremiumPolicy
import com.petpulse.tracker.core.sync.SyncPayloadHelper
import com.petpulse.tracker.feature.ai.AiDraftMapper
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AiChatActionExecutor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val petRepository: PetRepository,
    private val vitalsRepository: VitalsRepository,
    private val careRepository: CareRepository,
    private val careDao: CareDao,
    private val clinicRepository: ClinicRepository,
    private val customMetricRepository: CustomMetricRepository,
    private val aiChatRepository: AiChatRepository,
    private val photoStorage: PetPhotoStorage,
    private val rescheduler: ReminderRescheduler,
    private val sessionStore: AccountSessionStore
) {
    suspend fun buildHouseholdContextJson(activePetUuid: String?): String {
        val pets = petRepository.observeActivePets().first()
        val petPriority: (String) -> Int = { pid -> if (activePetUuid != null && pid == activePetUuid) 0 else 1 }
        val weights = vitalsRepository.observeAllWeights().first()
            .sortedWith(compareBy<WeightRecord> { petPriority(it.petUuid) }.thenByDescending { it.recordedAt })
            .take(40)
        val temps = vitalsRepository.observeAllTemperatures().first()
            .sortedWith(compareBy<TemperatureRecord> { petPriority(it.petUuid) }.thenByDescending { it.recordedAt })
            .take(25)
        val breathings = vitalsRepository.observeAllBreathings().first()
            .sortedWith(compareBy<BreathingRecord> { petPriority(it.petUuid) }.thenByDescending { it.recordedAt })
            .take(20)
        val symptoms = vitalsRepository.observeAllSymptoms().first()
            .sortedWith(compareBy<SymptomLog> { petPriority(it.petUuid) }.thenByDescending { it.recordedAt })
            .take(25)
        val episodes = careRepository.observeAllEpisodes().first()
            .filter { !it.isDeleted }
            .sortedWith(compareBy<TreatmentEpisode> { petPriority(it.petUuid) }.thenByDescending { it.updatedAt })
            .take(25)
        val schedules = careRepository.observeAllMedicationSchedules().first()
            .filter { !it.isDeleted }
            .sortedWith(compareBy<MedicationSchedule> { petPriority(it.petUuid) }.thenByDescending { it.isActive }.thenByDescending { it.updatedAt })
            .take(40)
        val preventatives = careRepository.observeAllPreventatives().first()
            .filter { !it.isDeleted }
            .sortedWith(compareBy<PreventativeRecord> { petPriority(it.petUuid) }.thenByDescending { it.administeredAt })
            .take(30)
        val foods = careRepository.observeAllFoodProfiles().first()
            .filter { !it.isDeleted }
            .sortedWith(compareBy<FoodProfile> { petPriority(it.petUuid) }.thenByDescending { it.isCurrent }.thenByDescending { it.updatedAt })
            .take(25)
        val transitions = careRepository.observeAllFoodTransitions().first()
            .filter { !it.isDeleted }
            .sortedWith(compareBy<FoodTransition> { petPriority(it.petUuid) }.thenByDescending { it.isActive }.thenByDescending { it.startDateEpochDay })
            .take(15)
        val taskLogs = careRepository.observeAllTaskActionLogs().first()
            .filter { !it.isDeleted }
            .sortedWith(compareBy<TaskActionLog> { petPriority(it.petUuid) }.thenByDescending { it.actedAt })
            .take(40)
        val clinics = clinicRepository.observeClinics().first()
            .filter { !it.isDeleted }
            .sortedWith(compareByDescending<VetClinic> { it.isFavorite }.thenByDescending { it.updatedAt })
            .take(25)
        val doctors = clinicRepository.observeDoctors().first()
            .filter { !it.isDeleted }
            .sortedByDescending { it.updatedAt }
            .take(25)
        val visits = clinicRepository.observeAllVisits().first()
            .sortedWith(compareBy<VetVisit> { petPriority(it.petUuid) }.thenByDescending { it.visitedAt })
            .take(20)
        val customMetrics = customMetricRepository.observeAllMetrics().first()
            .filter { !it.isDeleted }
            .sortedWith(compareBy<com.petpulse.tracker.core.model.CustomMetricDefinition> { petPriority(it.petUuid) }.thenByDescending { it.updatedAt })
            .take(30)
        val customMetricRecords = customMetricRepository.observeAllRecords().first()
            .filter { !it.isDeleted }
            .sortedWith(compareBy<com.petpulse.tracker.core.model.CustomMetricRecord> { petPriority(it.petUuid) }.thenByDescending { it.recordedAt })
            .take(40)
        val nowMs = System.currentTimeMillis()
        val zoneId = ZoneId.systemDefault()
        val tzId = zoneId.id
        val nowLocal = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zoneId)
        val todayLocal = nowLocal.toLocalDate()
        val isoDateTimeFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
        val ruDayFmt = DateTimeFormatter.ofPattern("EEEE", Locale.forLanguageTag("ru"))
        val fmtMillisIso: (Long) -> String = { ms ->
            Instant.ofEpochMilli(ms).atZone(zoneId).format(isoDateTimeFmt)
        }
        val fmtEpochDayIso: (Long) -> String = { day -> LocalDate.ofEpochDay(day).toString() }
        val fmtMinutesList: (List<Int>) -> List<String> = { list ->
            list.sorted().map { "%02d:%02d".format(it / 60, it % 60) }
        }

        val json = buildJsonObject {
            put("nowEpochMs", nowMs)
            put("nowLocalDateTime", nowLocal.format(isoDateTimeFmt))
            put("todayEpochDay", todayLocal.toEpochDay())
            put("todayDateIso", todayLocal.toString())
            put("yesterdayDateIso", todayLocal.minusDays(1).toString())
            put("dayOfWeekRu", todayLocal.format(ruDayFmt))
            put("timezoneId", tzId)
            if (activePetUuid != null) put("activePetUuid", activePetUuid)

            put("pets", buildJsonArray {
                pets.forEach { p ->
                    add(buildJsonObject {
                        put("uuid", p.uuid)
                        put("name", p.name)
                        put("species", p.species.name)
                        p.customSpeciesName?.let { put("customSpeciesName", it) }
                        p.breed?.let { put("breed", it) }
                        put("sex", p.sex.name)
                        put("isNeutered", p.isNeutered)
                        p.birthDateEpochDay?.let {
                            put("birthDateEpochDay", it)
                            put("birthDateIso", fmtEpochDayIso(it))
                        }
                        put("ageText", PetAgeFormatter.format(p.birthDateEpochDay, p.isBirthDateApproximate))
                        p.latestWeightGrams?.let { put("latestWeightGrams", it) }
                        put("weightUnit", p.weightUnit.name)
                        p.customTempMin?.let { put("customTempMin", it) }
                        p.customTempMax?.let { put("customTempMax", it) }
                        p.customWeightDropPercent?.let { put("customWeightDropPercent", it) }
                        p.targetWeightMinGrams?.let { put("targetWeightMinGrams", it) }
                        p.targetWeightMaxGrams?.let { put("targetWeightMaxGrams", it) }
                        p.microchipNumber?.let { put("microchipNumber", it) }
                        p.bloodType?.let { put("bloodType", it) }
                        p.allergies?.let { put("allergies", it) }
                        p.chronicConditions?.let { put("chronicConditions", it) }
                        p.vetNotes?.let { put("vetNotes", it) }
                    })
                }
            })

            put("recentRecords", buildJsonObject {
                put("weightRecords", buildJsonArray {
                    weights.forEach { w ->
                        add(buildJsonObject {
                            put("uuid", w.uuid)
                            put("petUuid", w.petUuid)
                            put("weightGrams", w.weightGrams)
                            put("recordedAt", w.recordedAt)
                            put("recordedAtIso", fmtMillisIso(w.recordedAt))
                            w.note?.let { put("note", it) }
                        })
                    }
                })
                put("temperatureRecords", buildJsonArray {
                    temps.forEach { t ->
                        add(buildJsonObject {
                            put("uuid", t.uuid)
                            put("petUuid", t.petUuid)
                            put("tempCelsius", t.tempCelsius)
                            put("site", t.measurementSite.name)
                            put("recordedAt", t.recordedAt)
                            put("recordedAtIso", fmtMillisIso(t.recordedAt))
                            t.note?.let { put("note", it) }
                        })
                    }
                })
                put("breathingRecords", buildJsonArray {
                    breathings.forEach { b ->
                        add(buildJsonObject {
                            put("uuid", b.uuid)
                            put("petUuid", b.petUuid)
                            put("bpm", b.breathsPerMinute)
                            put("durationSeconds", b.durationSeconds)
                            put("isSleeping", b.isSleeping)
                            put("recordedAt", b.recordedAt)
                            put("recordedAtIso", fmtMillisIso(b.recordedAt))
                            b.note?.let { put("note", it) }
                        })
                    }
                })
                put("symptomLogs", buildJsonArray {
                    symptoms.forEach { s ->
                        add(buildJsonObject {
                            put("uuid", s.uuid)
                            put("petUuid", s.petUuid)
                            put("tags", buildJsonArray { s.tags.forEach { add(JsonPrimitive(it.name)) } })
                            put("severity", s.severity.name)
                            s.description?.let { put("description", it) }
                            put("recordedAt", s.recordedAt)
                            put("recordedAtIso", fmtMillisIso(s.recordedAt))
                        })
                    }
                })
                put("treatmentEpisodes", buildJsonArray {
                    episodes.forEach { e ->
                        add(buildJsonObject {
                            put("uuid", e.uuid)
                            put("petUuid", e.petUuid)
                            put("title", e.title)
                            e.diagnosisNote?.let { put("diagnosisNote", it) }
                            put("status", e.status.name)
                            put("startedAtIso", fmtMillisIso(e.startedAt))
                            e.endedAt?.let { put("endedAtIso", fmtMillisIso(it)) }
                        })
                    }
                })
                put("medicationSchedules", buildJsonArray {
                    schedules.forEach { m ->
                        add(buildJsonObject {
                            put("uuid", m.uuid)
                            put("petUuid", m.petUuid)
                            m.episodeUuid?.let { put("episodeUuid", it) }
                            put("medicationName", m.medicationName)
                            put("dosageDisplay", m.dosageDisplay)
                            put("dosageValue", m.dosageValue)
                            put("dosageUnitName", m.dosageUnitName)
                            put("route", m.route.name)
                            put("pattern", m.pattern.name)
                            put("timesOfDayMinutes", buildJsonArray { m.timesOfDayMinutes.sorted().forEach { add(JsonPrimitive(it)) } })
                            put("timesOfDayFormatted", buildJsonArray { fmtMinutesList(m.timesOfDayMinutes).forEach { add(JsonPrimitive(it)) } })
                            m.intervalHours?.let { put("intervalHours", it) }
                            m.intervalDays?.let { put("intervalDays", it) }
                            put("priority", m.priority.name)
                            m.instructions?.let { put("instructions", it) }
                            put("isActive", m.isActive)
                            put("startDateEpochDay", m.startDateEpochDay)
                            put("startDateIso", fmtEpochDayIso(m.startDateEpochDay))
                            m.endDateEpochDay?.let {
                                put("endDateEpochDay", it)
                                put("endDateIso", fmtEpochDayIso(it))
                            }
                        })
                    }
                })
                put("preventativeRecords", buildJsonArray {
                    preventatives.forEach { pr ->
                        add(buildJsonObject {
                            put("uuid", pr.uuid)
                            put("petUuid", pr.petUuid)
                            put("type", pr.type.name)
                            put("title", pr.title)
                            pr.brandOrVaccine?.let { put("brandOrVaccine", it) }
                            pr.batchNumber?.let { put("batchNumber", it) }
                            put("isRabies", pr.isRabies)
                            put("administeredAt", pr.administeredAt)
                            put("administeredAtIso", fmtMillisIso(pr.administeredAt))
                            pr.nextDueDateEpochDay?.let {
                                put("nextDueDateEpochDay", it)
                                put("nextDueDateIso", fmtEpochDayIso(it))
                            }
                            pr.autoDewormingDaysBefore?.let { put("autoDewormingDaysBefore", it) }
                            pr.note?.let { put("note", it) }
                        })
                    }
                })
                put("foodProfiles", buildJsonArray {
                    foods.forEach { f ->
                        add(buildJsonObject {
                            put("uuid", f.uuid)
                            put("petUuid", f.petUuid)
                            put("brandName", f.brandName)
                            f.flavorOrType?.let { put("flavorOrType", it) }
                            put("dailyAmount", f.dailyAmount)
                            put("amountUnit", f.amountUnit.name)
                            put("feedingsPerDay", f.feedingsPerDay)
                            put("feedingTimesFormatted", buildJsonArray { fmtMinutesList(f.feedingTimesMinutes).forEach { add(JsonPrimitive(it)) } })
                            f.packWeightGrams?.let { put("packWeightGrams", it) }
                            f.remainingGrams?.let { put("remainingGrams", it) }
                            put("reaction", f.reaction.name)
                            f.forbiddenFoodsNote?.let { put("forbiddenFoodsNote", it) }
                            put("isCurrent", f.isCurrent)
                            put("isTemporary", f.isTemporary)
                            f.endDateEpochDay?.let { put("endDateIso", fmtEpochDayIso(it)) }
                            f.note?.let { put("note", it) }
                        })
                    }
                })
                put("foodTransitions", buildJsonArray {
                    transitions.forEach { tr ->
                        add(buildJsonObject {
                            put("uuid", tr.uuid)
                            put("petUuid", tr.petUuid)
                            put("fromFoodName", tr.fromFoodName)
                            put("toFoodName", tr.toFoodName)
                            put("startDateIso", fmtEpochDayIso(tr.startDateEpochDay))
                            put("durationDays", tr.durationDays)
                            tr.dailyTotalGrams?.let { put("dailyTotalGrams", it) }
                            put("isActive", tr.isActive)
                        })
                    }
                })
                put("taskActionLogs", buildJsonArray {
                    taskLogs.forEach { log ->
                        add(buildJsonObject {
                            put("uuid", log.uuid)
                            put("petUuid", log.petUuid)
                            put("sourceType", log.sourceType.name)
                            put("sourceUuid", log.sourceUuid)
                            put("status", log.status.name)
                            put("actedAt", log.actedAt)
                            put("actedAtIso", fmtMillisIso(log.actedAt))
                            put("scheduledAtIso", fmtMillisIso(log.scheduledAt))
                            log.skipReason?.let { put("skipReason", it.name) }
                            log.actualAmountGrams?.let { put("actualAmountGrams", it) }
                            log.portionFraction?.let { put("portionFraction", it) }
                            put("isAutoLogged", log.isAutoLogged)
                            log.note?.let { put("note", it) }
                        })
                    }
                })
                put("vetClinics", buildJsonArray {
                    clinics.forEach { c ->
                        add(buildJsonObject {
                            put("uuid", c.uuid)
                            put("name", c.name)
                            put("city", c.city)
                            c.phone?.let { put("phone", it) }
                            c.address?.let { put("address", it) }
                        })
                    }
                })
                put("vetDoctors", buildJsonArray {
                    doctors.forEach { d ->
                        add(buildJsonObject {
                            put("uuid", d.uuid)
                            d.clinicUuid?.let { put("clinicUuid", it) }
                            put("fullName", d.fullName)
                            put("specialization", d.specialization)
                            d.phone?.let { put("phone", it) }
                        })
                    }
                })
                put("vetVisits", buildJsonArray {
                    visits.forEach { v ->
                        add(buildJsonObject {
                            put("uuid", v.uuid)
                            put("petUuid", v.petUuid)
                            put("visitedAt", v.visitedAt)
                            put("visitedAtIso", fmtMillisIso(v.visitedAt))
                            put("reason", v.reason)
                            v.diagnosis?.let { put("diagnosis", it) }
                            v.prescriptionSummary?.let { put("prescriptionSummary", it) }
                            v.weightGramsAtVisit?.let { put("weightGramsAtVisit", it) }
                            v.tempCelsiusAtVisit?.let { put("tempCelsiusAtVisit", it) }
                            v.costAmount?.let { put("costAmount", it) }
                            v.note?.let { put("note", it) }
                        })
                    }
                })
                put("customMetrics", buildJsonArray {
                    customMetrics.forEach { m ->
                        add(buildJsonObject {
                            put("uuid", m.uuid)
                            put("petUuid", m.petUuid)
                            put("name", m.name)
                            put("unit", m.unit)
                            m.normalMin?.let { put("normalMin", it) }
                            m.normalMax?.let { put("normalMax", it) }
                            put("decimals", m.decimals)
                            put("isEnabled", m.isEnabled)
                        })
                    }
                })
                put("customMetricRecords", buildJsonArray {
                    customMetricRecords.forEach { r ->
                        add(buildJsonObject {
                            put("uuid", r.uuid)
                            put("petUuid", r.petUuid)
                            put("metricUuid", r.metricUuid)
                            put("value", r.value)
                            put("recordedAt", r.recordedAt)
                            put("recordedAtIso", fmtMillisIso(r.recordedAt))
                            r.note?.let { put("note", it) }
                        })
                    }
                })
            })
        }
        return ApiJson.instance.encodeToString(JsonObject.serializer(), json)
    }

    suspend fun applyAction(
        action: ProposedChatActionDto,
        threadUuid: String,
        messageUuid: String,
        sourceAttachmentPaths: List<String>,
        authorUserId: String?,
        authorName: String?,
        onAlert: (String) -> Unit = {}
    ): Result<AiChangeLogEntry> = runCatching {
        val now = System.currentTimeMillis()
        val op = runCatching { AiChangeOperation.valueOf(action.operation.uppercase()) }
            .getOrElse { throw IllegalArgumentException("Неизвестная операция: ${action.operation}") }
        val data = action.data
        val selectedFiles = action.attachUploadedIndices
            .distinct()
            .mapNotNull { idx -> sourceAttachmentPaths.getOrNull(idx) }
            .filter { File(it).exists() }

        val targetPetUuid = action.targetPetUuid?.takeIf { it.isNotBlank() }
        val resolvedPetName = action.targetPetName
            ?: targetPetUuid?.let { petRepository.getPetById(it)?.name }

        val (recordUuid, prevJson, appliedJson) = when (action.entityType) {
            SyncPayloadHelper.ENTITY_PETS -> applyPet(op, action, data, authorUserId, now)
            SyncPayloadHelper.ENTITY_WEIGHT_RECORDS -> applyWeight(op, action, data, targetPetUuid, now, onAlert)
            SyncPayloadHelper.ENTITY_TEMPERATURE_RECORDS -> applyTemperature(op, action, data, targetPetUuid, now)
            SyncPayloadHelper.ENTITY_BREATHING_RECORDS -> applyBreathing(op, action, data, targetPetUuid, now)
            SyncPayloadHelper.ENTITY_SYMPTOM_LOGS -> applySymptom(op, action, data, targetPetUuid, selectedFiles, now)
            SyncPayloadHelper.ENTITY_TREATMENT_EPISODES -> applyEpisode(op, action, data, targetPetUuid, now)
            SyncPayloadHelper.ENTITY_MEDICATION_SCHEDULES -> applyMedication(op, action, data, targetPetUuid, now)
            SyncPayloadHelper.ENTITY_PREVENTATIVE_RECORDS -> applyPreventative(op, action, data, targetPetUuid, selectedFiles, now)
            SyncPayloadHelper.ENTITY_FOOD_PROFILES -> applyFoodProfile(op, action, data, targetPetUuid, now)
            SyncPayloadHelper.ENTITY_FOOD_TRANSITIONS -> applyFoodTransition(op, action, data, targetPetUuid, now)
            SyncPayloadHelper.ENTITY_TASK_ACTION_LOGS -> applyTaskActionLog(op, action, data, targetPetUuid, now)
            SyncPayloadHelper.ENTITY_VET_CLINICS -> applyClinic(op, action, data, now)
            SyncPayloadHelper.ENTITY_VET_DOCTORS -> applyDoctor(op, action, data, now)
            SyncPayloadHelper.ENTITY_VET_VISITS -> applyVisit(op, action, data, targetPetUuid, selectedFiles, now)
            else -> throw IllegalArgumentException("Неподдерживаемый тип сущности: ${action.entityType}")
        }

        if (action.entityType in CARE_TYPES) {
            rescheduler.rescheduleAll()
        }

        val logPetUuid = if (action.entityType == SyncPayloadHelper.ENTITY_PETS && op == AiChangeOperation.CREATE) {
            recordUuid
        } else {
            targetPetUuid
        }
        val logPetName = when {
            action.entityType == SyncPayloadHelper.ENTITY_VET_CLINICS ||
                action.entityType == SyncPayloadHelper.ENTITY_VET_DOCTORS -> null
            action.entityType == SyncPayloadHelper.ENTITY_PETS -> resolvedPetName ?: data.str("name")
            else -> resolvedPetName
        }

        val entry = AiChangeLogEntry(
            uuid = UUID.randomUUID().toString(),
            threadUuid = threadUuid,
            messageUuid = messageUuid,
            petUuid = logPetUuid,
            petName = logPetName,
            entityType = action.entityType,
            recordUuid = recordUuid,
            operation = op,
            title = action.title.ifBlank { "${op.labelRu}: ${action.entityType}" },
            summary = action.summary,
            previousPayloadJson = prevJson,
            appliedPayloadJson = appliedJson,
            authorUserId = authorUserId,
            authorName = authorName,
            isReverted = false,
            createdAt = now,
            updatedAt = now
        )
        aiChatRepository.saveChangeLog(entry)
    }

    suspend fun revertChangeLog(entry: AiChangeLogEntry): Result<AiChangeLogEntry> = runCatching {
        if (entry.isReverted) return@runCatching entry
        val now = System.currentTimeMillis()
        when (entry.operation) {
            AiChangeOperation.CREATE -> {
                softDeleteByType(entry.entityType, entry.recordUuid)
            }
            AiChangeOperation.UPDATE, AiChangeOperation.DELETE -> {
                val prev = entry.previousPayloadJson
                    ?: throw IllegalStateException("Нет снимка предыдущего состояния для отката")
                restoreByType(entry.entityType, prev)
            }
        }
        if (entry.entityType in CARE_TYPES) {
            rescheduler.rescheduleAll()
        }
        val updated = entry.copy(isReverted = true, revertedAt = now, updatedAt = now)
        aiChatRepository.saveChangeLog(updated)
    }

    private suspend fun softDeleteByType(entityType: String, uuid: String) {
        when (entityType) {
            SyncPayloadHelper.ENTITY_PETS -> petRepository.softDeletePet(uuid)
            SyncPayloadHelper.ENTITY_WEIGHT_RECORDS -> vitalsRepository.softDeleteWeight(uuid)
            SyncPayloadHelper.ENTITY_TEMPERATURE_RECORDS -> vitalsRepository.softDeleteTemperature(uuid)
            SyncPayloadHelper.ENTITY_BREATHING_RECORDS -> vitalsRepository.softDeleteBreathing(uuid)
            SyncPayloadHelper.ENTITY_SYMPTOM_LOGS -> vitalsRepository.softDeleteSymptom(uuid)
            SyncPayloadHelper.ENTITY_TREATMENT_EPISODES -> careRepository.softDeleteEpisode(uuid)
            SyncPayloadHelper.ENTITY_MEDICATION_SCHEDULES -> careRepository.softDeleteMedicationSchedule(uuid)
            SyncPayloadHelper.ENTITY_PREVENTATIVE_RECORDS -> careRepository.softDeletePreventative(uuid)
            SyncPayloadHelper.ENTITY_FOOD_PROFILES -> careRepository.softDeleteFoodProfile(uuid)
            SyncPayloadHelper.ENTITY_FOOD_TRANSITIONS -> careRepository.softDeleteFoodTransition(uuid)
            SyncPayloadHelper.ENTITY_TASK_ACTION_LOGS -> {
                val now = System.currentTimeMillis()
                careRepository.observeAllTaskActionLogs().first().firstOrNull { it.uuid == uuid }?.let {
                    careDao.upsertTaskActionLog(
                        it.copy(isDeleted = true, updatedAt = now, syncStatus = SyncStatus.PENDING_UPLOAD).toEntity()
                    )
                }
            }
            SyncPayloadHelper.ENTITY_VET_CLINICS -> clinicRepository.softDeleteClinic(uuid)
            SyncPayloadHelper.ENTITY_VET_DOCTORS -> clinicRepository.softDeleteDoctor(uuid)
            SyncPayloadHelper.ENTITY_VET_VISITS -> clinicRepository.softDeleteVisit(uuid)
        }
    }

    private suspend fun restoreByType(entityType: String, jsonStr: String) {
        when (entityType) {
            SyncPayloadHelper.ENTITY_PETS -> petRepository.savePet(ApiJson.instance.decodeFromString(Pet.serializer(), jsonStr))
            SyncPayloadHelper.ENTITY_WEIGHT_RECORDS -> vitalsRepository.saveWeight(ApiJson.instance.decodeFromString(WeightRecord.serializer(), jsonStr))
            SyncPayloadHelper.ENTITY_TEMPERATURE_RECORDS -> vitalsRepository.saveTemperature(ApiJson.instance.decodeFromString(TemperatureRecord.serializer(), jsonStr))
            SyncPayloadHelper.ENTITY_BREATHING_RECORDS -> vitalsRepository.saveBreathing(ApiJson.instance.decodeFromString(BreathingRecord.serializer(), jsonStr))
            SyncPayloadHelper.ENTITY_SYMPTOM_LOGS -> vitalsRepository.saveSymptom(ApiJson.instance.decodeFromString(SymptomLog.serializer(), jsonStr))
            SyncPayloadHelper.ENTITY_TREATMENT_EPISODES -> careRepository.saveEpisode(ApiJson.instance.decodeFromString(TreatmentEpisode.serializer(), jsonStr))
            SyncPayloadHelper.ENTITY_MEDICATION_SCHEDULES -> careRepository.saveMedicationSchedule(ApiJson.instance.decodeFromString(MedicationSchedule.serializer(), jsonStr))
            SyncPayloadHelper.ENTITY_PREVENTATIVE_RECORDS -> careRepository.savePreventative(ApiJson.instance.decodeFromString(PreventativeRecord.serializer(), jsonStr))
            SyncPayloadHelper.ENTITY_FOOD_PROFILES -> careRepository.saveFoodProfile(ApiJson.instance.decodeFromString(FoodProfile.serializer(), jsonStr))
            SyncPayloadHelper.ENTITY_FOOD_TRANSITIONS -> careRepository.saveFoodTransition(ApiJson.instance.decodeFromString(FoodTransition.serializer(), jsonStr))
            SyncPayloadHelper.ENTITY_TASK_ACTION_LOGS -> {
                val restored = ApiJson.instance.decodeFromString(TaskActionLog.serializer(), jsonStr)
                careDao.upsertTaskActionLog(
                    restored.copy(
                        isDeleted = false,
                        updatedAt = System.currentTimeMillis(),
                        syncStatus = SyncStatus.PENDING_UPLOAD
                    ).toEntity()
                )
            }
            SyncPayloadHelper.ENTITY_VET_CLINICS -> clinicRepository.saveClinic(ApiJson.instance.decodeFromString(VetClinic.serializer(), jsonStr))
            SyncPayloadHelper.ENTITY_VET_DOCTORS -> clinicRepository.saveDoctor(ApiJson.instance.decodeFromString(VetDoctor.serializer(), jsonStr))
            SyncPayloadHelper.ENTITY_VET_VISITS -> clinicRepository.saveVisit(ApiJson.instance.decodeFromString(VetVisit.serializer(), jsonStr))
        }
    }

    private suspend fun applyPet(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        authorUserId: String?,
        now: Long
    ): Triple<String, String?, String?> {
        val id = action.targetRecordUuid ?: action.targetPetUuid
        if (op == AiChangeOperation.DELETE) {
            val existing = petRepository.getPetById(requireNotNull(id) { "Не указан питомец для удаления" })
                ?: throw IllegalStateException("Питомец не найден")
            val prev = ApiJson.instance.encodeToString(Pet.serializer(), existing)
            petRepository.softDeletePet(existing.uuid)
            return Triple(existing.uuid, prev, null)
        }
        val existing = id?.let { petRepository.getPetById(it) }
        val isPremium = runCatching { sessionStore.current().isPremium }.getOrDefault(false)
        if (existing == null && !PremiumPolicy.canCreatePet(isPremium, petRepository.countTotalNonDeletedPets())) {
            throw IllegalStateException(PremiumPolicy.MSG_PET_LIMIT)
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(Pet.serializer(), it) }
        val species = data.str("species")?.let { raw -> runCatching { PetSpecies.valueOf(raw) }.getOrNull() }
            ?: existing?.species ?: PetSpecies.DOG
        val preset = SpeciesPresets.forSpecies(species)
        val unit = data.str("weightUnit")?.let { raw -> runCatching { WeightUnit.valueOf(raw) }.getOrNull() }
            ?: existing?.weightUnit ?: preset.defaultWeightUnit
        val model = Pet(
            uuid = existing?.uuid ?: UUID.randomUUID().toString(),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            name = data.str("name")?.takeIf { it.isNotBlank() } ?: existing?.name ?: throw IllegalArgumentException("Не указана кличка питомца"),
            species = species,
            customSpeciesName = if (data.containsKey("customSpeciesName")) data.str("customSpeciesName") else existing?.customSpeciesName,
            breed = if (data.containsKey("breed")) data.str("breed") else existing?.breed,
            sex = data.str("sex")?.let { raw -> runCatching { PetSex.valueOf(raw) }.getOrNull() } ?: existing?.sex ?: PetSex.UNKNOWN,
            isNeutered = data.bool("isNeutered") ?: existing?.isNeutered ?: false,
            birthDateEpochDay = if (data.containsKey("birthDateEpochDay")) data.long("birthDateEpochDay") else existing?.birthDateEpochDay,
            isBirthDateApproximate = data.bool("isBirthDateApproximate") ?: existing?.isBirthDateApproximate ?: false,
            photoPath = existing?.photoPath,
            accentColorIndex = existing?.accentColorIndex ?: (petRepository.observeActivePets().first().size % 6),
            microchipNumber = if (data.containsKey("microchipNumber")) data.str("microchipNumber") else existing?.microchipNumber,
            bloodType = if (data.containsKey("bloodType")) data.str("bloodType") else existing?.bloodType,
            allergies = if (data.containsKey("allergies")) data.str("allergies") else existing?.allergies,
            chronicConditions = if (data.containsKey("chronicConditions")) data.str("chronicConditions") else existing?.chronicConditions,
            vetNotes = if (data.containsKey("vetNotes")) data.str("vetNotes") else existing?.vetNotes,
            weightUnit = unit,
            customTempMin = if (isPremium && data.containsKey("customTempMin")) data.float("customTempMin") else existing?.customTempMin,
            customTempMax = if (isPremium && data.containsKey("customTempMax")) data.float("customTempMax") else existing?.customTempMax,
            customWeightDropPercent = if (isPremium && data.containsKey("customWeightDropPercent")) data.float("customWeightDropPercent") else existing?.customWeightDropPercent,
            targetWeightMinGrams = if (isPremium && data.containsKey("targetWeightMinGrams")) data.float("targetWeightMinGrams") else existing?.targetWeightMinGrams,
            targetWeightMaxGrams = if (isPremium && data.containsKey("targetWeightMaxGrams")) data.float("targetWeightMaxGrams") else existing?.targetWeightMaxGrams,
            enabledModules = existing?.enabledModules ?: if (isPremium) preset.defaultModules else (preset.defaultModules - com.petpulse.tracker.core.model.PetModule.BREATHING_RR),
            latestWeightGrams = existing?.latestWeightGrams,
            latestTempCelsius = existing?.latestTempCelsius,
            isArchived = existing?.isArchived ?: false,
            sortOrder = existing?.sortOrder ?: 0,
            ownerUserId = existing?.ownerUserId ?: authorUserId
        )
        val saved = petRepository.savePet(model)
        return Triple(saved.uuid, prev, ApiJson.instance.encodeToString(Pet.serializer(), saved))
    }

    private suspend fun applyWeight(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        petUuid: String?,
        now: Long,
        onAlert: (String) -> Unit = {}
    ): Triple<String, String?, String?> {
        val existing = action.targetRecordUuid?.let { id ->
            vitalsRepository.observeAllWeights().first().firstOrNull { it.uuid == id }
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(WeightRecord.serializer(), it) }
        if (op == AiChangeOperation.DELETE) {
            val target = existing ?: throw IllegalStateException("Запись веса не найдена")
            vitalsRepository.softDeleteWeight(target.uuid)
            return Triple(target.uuid, prev, null)
        }
        val resolvedPet = petUuid ?: existing?.petUuid ?: throw IllegalArgumentException("Не выбран питомец для веса")
        val grams = data.float("weightGrams") ?: existing?.weightGrams ?: throw IllegalArgumentException("Не указан вес")
        if (!grams.isFinite() || grams <= 0f) {
            throw IllegalArgumentException("Вес должен быть положительным числом")
        }
        val model = WeightRecord(
            uuid = existing?.uuid ?: UUID.randomUUID().toString(),
            petUuid = resolvedPet,
            weightGrams = grams,
            recordedAt = data.long("recordedAt") ?: existing?.recordedAt ?: now,
            note = data.str("note") ?: existing?.note,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val saved = vitalsRepository.saveWeight(model)
        val pet = petRepository.getPetById(resolvedPet)
        val isPremium = runCatching { sessionStore.current().isPremium }.getOrDefault(false)
        if (pet != null && PremiumPolicy.isWeightAlertNotifyAllowed(isPremium)) {
            val allWeights = vitalsRepository.observeWeightsForPet(resolvedPet).first()
            WeightAlertNotifier.checkAndNotify(context, pet, allWeights)?.let(onAlert)
        }
        return Triple(saved.uuid, prev, ApiJson.instance.encodeToString(WeightRecord.serializer(), saved))
    }

    private suspend fun applyTemperature(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        petUuid: String?,
        now: Long
    ): Triple<String, String?, String?> {
        val existing = action.targetRecordUuid?.let { id ->
            vitalsRepository.observeAllTemperatures().first().firstOrNull { it.uuid == id }
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(TemperatureRecord.serializer(), it) }
        if (op == AiChangeOperation.DELETE) {
            val target = existing ?: throw IllegalStateException("Запись температуры не найдена")
            vitalsRepository.softDeleteTemperature(target.uuid)
            return Triple(target.uuid, prev, null)
        }
        val resolvedPet = petUuid ?: existing?.petUuid ?: throw IllegalArgumentException("Не выбран питомец")
        val temp = data.float("tempCelsius") ?: existing?.tempCelsius ?: throw IllegalArgumentException("Не указана температура")
        val site = data.str("measurementSite")?.let { raw -> runCatching { TempMeasurementSite.valueOf(raw) }.getOrNull() }
            ?: existing?.measurementSite ?: TempMeasurementSite.RECTAL
        val model = TemperatureRecord(
            uuid = existing?.uuid ?: UUID.randomUUID().toString(),
            petUuid = resolvedPet,
            tempCelsius = temp,
            measurementSite = site,
            recordedAt = data.long("recordedAt") ?: existing?.recordedAt ?: now,
            note = data.str("note") ?: existing?.note,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val saved = vitalsRepository.saveTemperature(model)
        return Triple(saved.uuid, prev, ApiJson.instance.encodeToString(TemperatureRecord.serializer(), saved))
    }

    private suspend fun applyBreathing(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        petUuid: String?,
        now: Long
    ): Triple<String, String?, String?> {
        val existing = action.targetRecordUuid?.let { id ->
            vitalsRepository.observeAllBreathings().first().firstOrNull { it.uuid == id }
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(BreathingRecord.serializer(), it) }
        if (op == AiChangeOperation.DELETE) {
            val target = existing ?: throw IllegalStateException("Запись ЧДД не найдена")
            vitalsRepository.softDeleteBreathing(target.uuid)
            return Triple(target.uuid, prev, null)
        }
        val isPremium = runCatching { sessionStore.current().isPremium }.getOrDefault(false)
        if (!PremiumPolicy.isBreathingAllowed(isPremium)) {
            throw IllegalStateException(PremiumPolicy.MSG_BREATHING_PREMIUM)
        }
        val resolvedPet = petUuid ?: existing?.petUuid ?: throw IllegalArgumentException("Не выбран питомец")
        val bpm = data.int("breathsPerMinute") ?: existing?.breathsPerMinute ?: throw IllegalArgumentException("Не указано значение ЧДД")
        val model = BreathingRecord(
            uuid = existing?.uuid ?: UUID.randomUUID().toString(),
            petUuid = resolvedPet,
            breathsPerMinute = bpm,
            durationSeconds = data.int("durationSeconds") ?: existing?.durationSeconds ?: 60,
            tapCount = data.int("tapCount") ?: existing?.tapCount ?: bpm,
            isSleeping = data.bool("isSleeping") ?: existing?.isSleeping ?: true,
            recordedAt = data.long("recordedAt") ?: existing?.recordedAt ?: now,
            note = data.str("note") ?: existing?.note,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val saved = vitalsRepository.saveBreathing(model)
        return Triple(saved.uuid, prev, ApiJson.instance.encodeToString(BreathingRecord.serializer(), saved))
    }

    private suspend fun applySymptom(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        petUuid: String?,
        selectedFiles: List<String>,
        now: Long
    ): Triple<String, String?, String?> {
        val existing = action.targetRecordUuid?.let { id ->
            vitalsRepository.observeAllSymptoms().first().firstOrNull { it.uuid == id }
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(SymptomLog.serializer(), it) }
        if (op == AiChangeOperation.DELETE) {
            val target = existing ?: throw IllegalStateException("Запись симптома не найдена")
            vitalsRepository.softDeleteSymptom(target.uuid)
            return Triple(target.uuid, prev, null)
        }
        val resolvedPet = petUuid ?: existing?.petUuid ?: throw IllegalArgumentException("Не выбран питомец")
        val logUuid = existing?.uuid ?: UUID.randomUUID().toString()
        val copiedPhotos = selectedFiles.filterNot { it.lowercase().endsWith(".pdf") }.mapIndexedNotNull { idx, src ->
            photoStorage.copyExistingFileToDir(src, "symptom_photos", "${logUuid}_${idx}_${UUID.randomUUID().toString().take(6)}.jpg")
        }
        val tags = data.strList("tags")
            .mapNotNull { raw -> runCatching { SymptomTag.valueOf(raw) }.getOrNull() }
            .toSet()
            .ifEmpty { existing?.tags ?: setOf(SymptomTag.OTHER) }
        val severity = data.str("severity")?.let { raw -> runCatching { SymptomSeverity.valueOf(raw) }.getOrNull() }
            ?: existing?.severity ?: SymptomSeverity.MILD
        val model = SymptomLog(
            uuid = logUuid,
            petUuid = resolvedPet,
            tags = tags,
            severity = severity,
            description = data.str("description") ?: existing?.description,
            photoPaths = (existing?.photoPaths.orEmpty() + copiedPhotos).distinct(),
            recordedAt = data.long("recordedAt") ?: existing?.recordedAt ?: now,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val saved = vitalsRepository.saveSymptom(model)
        return Triple(saved.uuid, prev, ApiJson.instance.encodeToString(SymptomLog.serializer(), saved))
    }

    private suspend fun applyEpisode(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        petUuid: String?,
        now: Long
    ): Triple<String, String?, String?> {
        val existing = action.targetRecordUuid?.let { id ->
            careRepository.observeAllEpisodes().first().firstOrNull { it.uuid == id }
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(TreatmentEpisode.serializer(), it) }
        if (op == AiChangeOperation.DELETE) {
            val target = existing ?: throw IllegalStateException("Курс лечения не найден")
            careRepository.softDeleteEpisode(target.uuid)
            return Triple(target.uuid, prev, null)
        }
        val resolvedPet = petUuid ?: existing?.petUuid ?: throw IllegalArgumentException("Не выбран питомец")
        val model = TreatmentEpisode(
            uuid = existing?.uuid ?: UUID.randomUUID().toString(),
            petUuid = resolvedPet,
            title = data.str("title") ?: existing?.title ?: "Курс лечения",
            diagnosisNote = data.str("diagnosisNote") ?: existing?.diagnosisNote,
            status = data.str("status")?.let { raw -> runCatching { EpisodeStatus.valueOf(raw) }.getOrNull() }
                ?: existing?.status ?: EpisodeStatus.ACTIVE,
            startedAt = data.long("startedAt") ?: existing?.startedAt ?: now,
            endedAt = data.long("endedAt") ?: existing?.endedAt,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val saved = careRepository.saveEpisode(model)
        return Triple(saved.uuid, prev, ApiJson.instance.encodeToString(TreatmentEpisode.serializer(), saved))
    }

    private suspend fun applyMedication(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        petUuid: String?,
        now: Long
    ): Triple<String, String?, String?> {
        val existing = action.targetRecordUuid?.let { id ->
            careRepository.observeAllMedicationSchedules().first().firstOrNull { it.uuid == id }
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(MedicationSchedule.serializer(), it) }
        if (op == AiChangeOperation.DELETE) {
            val target = existing ?: throw IllegalStateException("Назначение не найдено")
            careRepository.softDeleteMedicationSchedule(target.uuid)
            return Triple(target.uuid, prev, null)
        }
        val resolvedPet = petUuid ?: existing?.petUuid ?: throw IllegalArgumentException("Не выбран питомец")
        val unit = data.str("dosageUnitName")?.let { raw -> AiDraftMapper.mapDosageUnit(raw) }
            ?: existing?.dosageUnitName?.let { raw -> AiDraftMapper.mapDosageUnit(raw) }
            ?: com.petpulse.tracker.core.ui.components.DosageUnit.ML
        val unitName = unit.name
        val rawValue = data.float("dosageValue")?.takeIf { it.isFinite() && it > 0f }
            ?: existing?.dosageValue?.takeIf { it.isFinite() && it > 0f }
            ?: unit.minValue.toFloat()
        val value = rawValue.coerceAtLeast(0.01f)
        val pattern = data.str("pattern")?.let { AiDraftMapper.mapPattern(it) }
            ?: existing?.pattern ?: SchedulePattern.DAILY_FIXED_TIMES
        val cleanTimes = data.intList("timesOfDayMinutes")
            .filter { it in 0..1439 }
            .distinct()
            .sorted()
            .ifEmpty {
                existing?.timesOfDayMinutes?.filter { it in 0..1439 }?.distinct()?.sorted()
                    ?.ifEmpty { listOf(AiDraftMapper.DEFAULT_FALLBACK_TIME_MINUTES) }
                    ?: listOf(AiDraftMapper.DEFAULT_FALLBACK_TIME_MINUTES)
            }
        val startDay = data.long("startDateEpochDay")
            ?: existing?.startDateEpochDay
            ?: data.str("episodeUuid")?.let { epId ->
                careRepository.observeAllEpisodes().first().firstOrNull { it.uuid == epId }?.startedAt?.let {
                    java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay()
                }
            }
            ?: LocalDate.now().toEpochDay()
        val durationDays = data.int("durationDays")?.takeIf { it in 1..365 }
        val resolvedEndDay = data.long("endDateEpochDay")
            ?: durationDays?.let { startDay + (it - 1).toLong() }
            ?: existing?.endDateEpochDay
        val clampedEndDay = resolvedEndDay?.takeIf { it >= startDay }
        val model = MedicationSchedule(
            uuid = existing?.uuid ?: UUID.randomUUID().toString(),
            petUuid = resolvedPet,
            episodeUuid = data.str("episodeUuid") ?: existing?.episodeUuid,
            medicationName = data.str("medicationName") ?: existing?.medicationName ?: throw IllegalArgumentException("Не указано название лекарства"),
            dosageDisplay = data.str("dosageDisplay") ?: existing?.dosageDisplay ?: "$value ${unit.labelRu}",
            dosageValue = value,
            dosageUnitName = unitName,
            route = data.str("route")?.let { AiDraftMapper.mapRoute(it) }
                ?: existing?.route ?: MedicationRoute.ORAL,
            pattern = pattern,
            timesOfDayMinutes = cleanTimes,
            intervalHours = if (pattern == SchedulePattern.INTERVAL_HOURS) {
                (data.int("intervalHours") ?: existing?.intervalHours ?: 12).coerceIn(1, 168)
            } else {
                data.int("intervalHours")?.coerceIn(1, 168) ?: existing?.intervalHours
            },
            intervalDays = if (pattern == SchedulePattern.EVERY_N_DAYS) {
                (data.int("intervalDays") ?: existing?.intervalDays ?: 2).coerceIn(1, 365)
            } else {
                data.int("intervalDays")?.coerceIn(1, 365) ?: existing?.intervalDays
            },
            startDateEpochDay = startDay,
            endDateEpochDay = clampedEndDay,
            priority = data.str("priority")?.let { AiDraftMapper.mapPriority(it) }
                ?: existing?.priority ?: ReminderPriority.REGULAR,
            instructions = data.str("instructions") ?: existing?.instructions,
            isActive = data.bool("isActive") ?: existing?.isActive ?: true,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val saved = careRepository.saveMedicationSchedule(model)
        return Triple(saved.uuid, prev, ApiJson.instance.encodeToString(MedicationSchedule.serializer(), saved))
    }

    private suspend fun applyPreventative(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        petUuid: String?,
        selectedFiles: List<String>,
        now: Long
    ): Triple<String, String?, String?> {
        val existing = action.targetRecordUuid?.let { id ->
            careRepository.observeAllPreventatives().first().firstOrNull { it.uuid == id }
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(PreventativeRecord.serializer(), it) }
        if (op == AiChangeOperation.DELETE) {
            val target = existing ?: throw IllegalStateException("Запись профилактики не найдена")
            careRepository.softDeletePreventative(target.uuid)
            return Triple(target.uuid, prev, null)
        }
        val resolvedPet = petUuid ?: existing?.petUuid ?: throw IllegalArgumentException("Не выбран питомец")
        val recUuid = existing?.uuid ?: UUID.randomUUID().toString()
        val sticker = selectedFiles.firstOrNull { !it.lowercase().endsWith(".pdf") }?.let { src ->
            photoStorage.copyExistingFileToDir(src, "vaccine_stickers", "${recUuid}_${now}.jpg")
        }
        val model = PreventativeRecord(
            uuid = recUuid,
            petUuid = resolvedPet,
            type = data.str("type")?.let { raw -> runCatching { PreventativeType.valueOf(raw) }.getOrNull() }
                ?: existing?.type ?: PreventativeType.OTHER,
            title = data.str("title") ?: existing?.title ?: "Профилактика",
            brandOrVaccine = data.str("brandOrVaccine") ?: existing?.brandOrVaccine,
            batchNumber = data.str("batchNumber") ?: existing?.batchNumber,
            isRabies = data.bool("isRabies") ?: existing?.isRabies ?: false,
            administeredAt = data.long("administeredAt") ?: existing?.administeredAt ?: now,
            nextDueDateEpochDay = data.long("nextDueDateEpochDay") ?: existing?.nextDueDateEpochDay,
            autoDewormingDaysBefore = data.int("autoDewormingDaysBefore") ?: existing?.autoDewormingDaysBefore,
            stickerPhotoPath = sticker ?: existing?.stickerPhotoPath,
            note = data.str("note") ?: existing?.note,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val saved = careRepository.savePreventative(model)
        return Triple(saved.uuid, prev, ApiJson.instance.encodeToString(PreventativeRecord.serializer(), saved))
    }

    private suspend fun applyFoodProfile(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        petUuid: String?,
        now: Long
    ): Triple<String, String?, String?> {
        val existing = action.targetRecordUuid?.let { id ->
            careRepository.observeAllFoodProfiles().first().firstOrNull { it.uuid == id }
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(FoodProfile.serializer(), it) }
        if (op == AiChangeOperation.DELETE) {
            val target = existing ?: throw IllegalStateException("Корм не найден")
            careRepository.softDeleteFoodProfile(target.uuid)
            return Triple(target.uuid, prev, null)
        }
        val resolvedPet = petUuid ?: existing?.petUuid ?: throw IllegalArgumentException("Не выбран питомец")
        val model = FoodProfile(
            uuid = existing?.uuid ?: UUID.randomUUID().toString(),
            petUuid = resolvedPet,
            brandName = data.str("brandName") ?: existing?.brandName ?: "Корм",
            flavorOrType = data.str("flavorOrType") ?: existing?.flavorOrType,
            dailyAmount = data.float("dailyAmount") ?: existing?.dailyAmount ?: 100f,
            amountUnit = data.str("amountUnit")?.let { raw -> runCatching { FoodAmountUnit.valueOf(raw) }.getOrNull() }
                ?: existing?.amountUnit ?: FoodAmountUnit.GRAMS,
            feedingsPerDay = (data.int("feedingsPerDay") ?: existing?.feedingsPerDay ?: 2).coerceIn(1, 12),
            feedingTimesMinutes = data.intList("feedingTimesMinutes").ifEmpty { existing?.feedingTimesMinutes ?: listOf(540, 1140) },
            isCurrent = data.bool("isCurrent") ?: existing?.isCurrent ?: true,
            packWeightGrams = data.float("packWeightGrams") ?: existing?.packWeightGrams,
            remainingGrams = data.float("remainingGrams") ?: existing?.remainingGrams,
            lowStockAlertDays = data.int("lowStockAlertDays") ?: existing?.lowStockAlertDays ?: 5,
            reaction = data.str("reaction")?.let { raw -> runCatching { FoodReaction.valueOf(raw) }.getOrNull() }
                ?: existing?.reaction ?: FoodReaction.GOOD,
            forbiddenFoodsNote = data.str("forbiddenFoodsNote") ?: existing?.forbiddenFoodsNote,
            note = data.str("note") ?: existing?.note,
            isTemporary = data.bool("isTemporary") ?: existing?.isTemporary ?: false,
            overridesFoodUuid = data.str("overridesFoodUuid") ?: existing?.overridesFoodUuid,
            endDateEpochDay = data.long("endDateEpochDay") ?: existing?.endDateEpochDay,
            episodeUuid = data.str("episodeUuid") ?: existing?.episodeUuid,
            autoDeductEnabled = data.bool("autoDeductEnabled") ?: existing?.autoDeductEnabled ?: true,
            autoDeductBufferMinutes = data.int("autoDeductBufferMinutes") ?: existing?.autoDeductBufferMinutes ?: 60,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val saved = careRepository.saveFoodProfile(model)
        return Triple(saved.uuid, prev, ApiJson.instance.encodeToString(FoodProfile.serializer(), saved))
    }

    private suspend fun applyFoodTransition(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        petUuid: String?,
        now: Long
    ): Triple<String, String?, String?> {
        val existing = action.targetRecordUuid?.let { id ->
            careRepository.observeAllFoodTransitions().first().firstOrNull { it.uuid == id }
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(FoodTransition.serializer(), it) }
        if (op == AiChangeOperation.DELETE) {
            val target = existing ?: throw IllegalStateException("Переход корма не найден")
            careRepository.softDeleteFoodTransition(target.uuid)
            return Triple(target.uuid, prev, null)
        }
        val resolvedPet = petUuid ?: existing?.petUuid ?: throw IllegalArgumentException("Не выбран питомец")
        val model = FoodTransition(
            uuid = existing?.uuid ?: UUID.randomUUID().toString(),
            petUuid = resolvedPet,
            fromFoodName = data.str("fromFoodName") ?: existing?.fromFoodName ?: "Текущий корм",
            toFoodName = data.str("toFoodName") ?: existing?.toFoodName ?: "Новый корм",
            startDateEpochDay = data.long("startDateEpochDay") ?: existing?.startDateEpochDay ?: LocalDate.now().toEpochDay(),
            durationDays = (data.int("durationDays") ?: existing?.durationDays ?: 7).coerceIn(1, 60),
            dailyTotalGrams = data.float("dailyTotalGrams") ?: existing?.dailyTotalGrams,
            isActive = data.bool("isActive") ?: existing?.isActive ?: true,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val saved = careRepository.saveFoodTransition(model)
        return Triple(saved.uuid, prev, ApiJson.instance.encodeToString(FoodTransition.serializer(), saved))
    }

    private suspend fun applyTaskActionLog(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        petUuid: String?,
        now: Long
    ): Triple<String, String?, String?> {
        val existing = action.targetRecordUuid?.let { id ->
            careRepository.observeAllTaskActionLogs().first().firstOrNull { it.uuid == id }
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(TaskActionLog.serializer(), it) }
        if (op == AiChangeOperation.DELETE) {
            val target = existing ?: throw IllegalStateException("Отметка не найдена")
            careDao.upsertTaskActionLog(
                target.copy(isDeleted = true, updatedAt = now, syncStatus = SyncStatus.PENDING_UPLOAD).toEntity()
            )
            return Triple(target.uuid, prev, null)
        }
        val resolvedPet = petUuid ?: existing?.petUuid ?: throw IllegalArgumentException("Не выбран питомец")
        val sourceType = data.str("sourceType")?.let { raw -> runCatching { TaskSourceType.valueOf(raw) }.getOrNull() }
            ?: existing?.sourceType ?: TaskSourceType.FOOD_FEEDING
        val sourceUuid = data.str("sourceUuid") ?: existing?.sourceUuid ?: "ai_chat"
        val actedAt = data.long("actedAt") ?: existing?.actedAt ?: now
        val model = TaskActionLog(
            uuid = existing?.uuid ?: UUID.randomUUID().toString(),
            petUuid = resolvedPet,
            occurrenceKey = data.str("occurrenceKey") ?: existing?.occurrenceKey ?: "ai:${sourceType.name}:$sourceUuid:$actedAt",
            sourceType = sourceType,
            sourceUuid = sourceUuid,
            scheduledAt = data.long("scheduledAt") ?: existing?.scheduledAt ?: actedAt,
            status = data.str("status")?.let { raw -> runCatching { TaskActionStatus.valueOf(raw) }.getOrNull() }
                ?: existing?.status ?: TaskActionStatus.COMPLETED,
            actedAt = actedAt,
            snoozedUntil = data.long("snoozedUntil") ?: existing?.snoozedUntil,
            skipReason = data.str("skipReason")?.let { raw -> runCatching { SkipReason.valueOf(raw) }.getOrNull() }
                ?: existing?.skipReason,
            note = data.str("note") ?: existing?.note,
            actualAmountGrams = data.float("actualAmountGrams") ?: existing?.actualAmountGrams,
            portionFraction = data.float("portionFraction") ?: existing?.portionFraction,
            isAutoLogged = false,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            isDeleted = false,
            syncStatus = SyncStatus.PENDING_UPLOAD
        )
        careDao.upsertTaskActionLog(model.toEntity())
        return Triple(model.uuid, prev, ApiJson.instance.encodeToString(TaskActionLog.serializer(), model))
    }

    private suspend fun applyClinic(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        now: Long
    ): Triple<String, String?, String?> {
        val existing = action.targetRecordUuid?.let { id ->
            clinicRepository.observeClinics().first().firstOrNull { it.uuid == id }
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(VetClinic.serializer(), it) }
        if (op == AiChangeOperation.DELETE) {
            val target = existing ?: throw IllegalStateException("Клиника не найдена")
            clinicRepository.softDeleteClinic(target.uuid)
            return Triple(target.uuid, prev, null)
        }
        val specs = data.strList("specializations")
            .mapNotNull { raw -> runCatching { ClinicSpecialization.valueOf(raw) }.getOrNull() }
            .toSet()
            .ifEmpty { existing?.specializations.orEmpty() }
        val model = VetClinic(
            uuid = existing?.uuid ?: UUID.randomUUID().toString(),
            name = data.str("name") ?: existing?.name ?: throw IllegalArgumentException("Не указано название клиники"),
            city = data.str("city") ?: existing?.city ?: "",
            address = data.str("address") ?: existing?.address,
            phone = data.str("phone") ?: existing?.phone,
            workingHours = data.str("workingHours") ?: existing?.workingHours,
            is24Hours = data.bool("is24Hours") ?: existing?.is24Hours ?: false,
            specializations = specs,
            isFavorite = data.bool("isFavorite") ?: existing?.isFavorite ?: false,
            note = data.str("note") ?: existing?.note,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val saved = clinicRepository.saveClinic(model)
        return Triple(saved.uuid, prev, ApiJson.instance.encodeToString(VetClinic.serializer(), saved))
    }

    private suspend fun applyDoctor(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        now: Long
    ): Triple<String, String?, String?> {
        val existing = action.targetRecordUuid?.let { id ->
            clinicRepository.observeDoctors().first().firstOrNull { it.uuid == id }
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(VetDoctor.serializer(), it) }
        if (op == AiChangeOperation.DELETE) {
            val target = existing ?: throw IllegalStateException("Врач не найден")
            clinicRepository.softDeleteDoctor(target.uuid)
            return Triple(target.uuid, prev, null)
        }
        val model = VetDoctor(
            uuid = existing?.uuid ?: UUID.randomUUID().toString(),
            clinicUuid = data.str("clinicUuid") ?: existing?.clinicUuid,
            fullName = data.str("fullName") ?: existing?.fullName ?: throw IllegalArgumentException("Не указано ФИО врача"),
            specialization = data.str("specialization") ?: existing?.specialization ?: "Терапевт",
            phone = data.str("phone") ?: existing?.phone,
            note = data.str("note") ?: existing?.note,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val saved = clinicRepository.saveDoctor(model)
        return Triple(saved.uuid, prev, ApiJson.instance.encodeToString(VetDoctor.serializer(), saved))
    }

    private suspend fun applyVisit(
        op: AiChangeOperation,
        action: ProposedChatActionDto,
        data: JsonObject,
        petUuid: String?,
        selectedFiles: List<String>,
        now: Long
    ): Triple<String, String?, String?> {
        val existing = action.targetRecordUuid?.let { id ->
            clinicRepository.observeAllVisits().first().firstOrNull { it.uuid == id }
        }
        val prev = existing?.let { ApiJson.instance.encodeToString(VetVisit.serializer(), it) }
        if (op == AiChangeOperation.DELETE) {
            val target = existing ?: throw IllegalStateException("Визит не найден")
            clinicRepository.softDeleteVisit(target.uuid)
            return Triple(target.uuid, prev, null)
        }
        val resolvedPet = petUuid ?: existing?.petUuid ?: throw IllegalArgumentException("Не выбран питомец")
        val visitUuid = existing?.uuid ?: UUID.randomUUID().toString()
        val copied = selectedFiles.mapIndexedNotNull { idx, src ->
            val ext = if (src.lowercase().endsWith(".pdf")) "pdf" else "jpg"
            photoStorage.copyExistingFileToDir(src, "visit_attachments", "${visitUuid}_${idx}_${UUID.randomUUID().toString().take(6)}.$ext")
        }
        val model = VetVisit(
            uuid = visitUuid,
            petUuid = resolvedPet,
            episodeUuid = data.str("episodeUuid") ?: existing?.episodeUuid,
            clinicUuid = data.str("clinicUuid") ?: existing?.clinicUuid,
            doctorUuid = data.str("doctorUuid") ?: existing?.doctorUuid,
            clinicName = data.str("clinicName") ?: existing?.clinicName,
            doctorName = data.str("doctorName") ?: existing?.doctorName,
            doctorSchedule = data.str("doctorSchedule") ?: existing?.doctorSchedule,
            doctorPhone = data.str("doctorPhone") ?: existing?.doctorPhone,
            visitedAt = data.long("visitedAt") ?: existing?.visitedAt ?: now,
            reason = data.str("reason") ?: existing?.reason ?: "Осмотр",
            diagnosis = data.str("diagnosis") ?: existing?.diagnosis,
            prescriptionSummary = data.str("prescriptionSummary") ?: existing?.prescriptionSummary,
            weightGramsAtVisit = data.float("weightGramsAtVisit") ?: existing?.weightGramsAtVisit,
            tempCelsiusAtVisit = data.float("tempCelsiusAtVisit") ?: existing?.tempCelsiusAtVisit,
            costAmount = data.float("costAmount") ?: existing?.costAmount,
            attachmentPaths = (existing?.attachmentPaths.orEmpty() + copied).distinct(),
            note = data.str("note") ?: existing?.note,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val saved = clinicRepository.saveVisit(model)
        return Triple(saved.uuid, prev, ApiJson.instance.encodeToString(VetVisit.serializer(), saved))
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }

    private fun JsonObject.float(key: String): Float? =
        (this[key] as? JsonPrimitive)?.let { it.floatOrNull ?: it.contentOrNull?.replace(',', '.')?.toFloatOrNull() }

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.let { it.intOrNull ?: it.doubleOrNull?.toInt() }

    private fun JsonObject.long(key: String): Long? =
        (this[key] as? JsonPrimitive)?.let { it.longOrNull ?: it.doubleOrNull?.toLong() }

    private fun JsonObject.bool(key: String): Boolean? =
        (this[key] as? JsonPrimitive)?.booleanOrNull

    private fun JsonObject.strList(key: String): List<String> =
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()

    private fun JsonObject.intList(key: String): List<Int> =
        (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.intOrNull } ?: emptyList()

    companion object {
        private val CARE_TYPES = setOf(
            SyncPayloadHelper.ENTITY_TREATMENT_EPISODES,
            SyncPayloadHelper.ENTITY_MEDICATION_SCHEDULES,
            SyncPayloadHelper.ENTITY_PREVENTATIVE_RECORDS,
            SyncPayloadHelper.ENTITY_FOOD_PROFILES,
            SyncPayloadHelper.ENTITY_FOOD_TRANSITIONS,
            SyncPayloadHelper.ENTITY_TASK_ACTION_LOGS,
            SyncPayloadHelper.ENTITY_VET_VISITS
        )

        fun entityLabelRu(entityType: String): String = when (entityType) {
            SyncPayloadHelper.ENTITY_PETS -> "Питомец"
            SyncPayloadHelper.ENTITY_WEIGHT_RECORDS -> "Вес"
            SyncPayloadHelper.ENTITY_TEMPERATURE_RECORDS -> "Температура"
            SyncPayloadHelper.ENTITY_BREATHING_RECORDS -> "ЧДД"
            SyncPayloadHelper.ENTITY_SYMPTOM_LOGS -> "Симптомы"
            SyncPayloadHelper.ENTITY_TREATMENT_EPISODES -> "Курс лечения"
            SyncPayloadHelper.ENTITY_MEDICATION_SCHEDULES -> "Лекарство"
            SyncPayloadHelper.ENTITY_PREVENTATIVE_RECORDS -> "Профилактика"
            SyncPayloadHelper.ENTITY_FOOD_PROFILES -> "Корм"
            SyncPayloadHelper.ENTITY_FOOD_TRANSITIONS -> "Смена корма"
            SyncPayloadHelper.ENTITY_TASK_ACTION_LOGS -> "Отметка"
            SyncPayloadHelper.ENTITY_VET_CLINICS -> "Клиника"
            SyncPayloadHelper.ENTITY_VET_DOCTORS -> "Врач"
            SyncPayloadHelper.ENTITY_VET_VISITS -> "Визит"
            else -> entityType
        }
    }
}
