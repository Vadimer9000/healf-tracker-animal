package com.petpulse.tracker.feature.aichat

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class FormattedActionField(
    val key: String,
    val label: String,
    val value: String
)

enum class EditableFieldKind {
    TEXT,
    MULTILINE,
    DECIMAL,
    INTEGER,
    BOOLEAN,
    ENUM_CHIPS,
    TIME_LIST
}

data class ActionEditableField(
    val key: String,
    val label: String,
    val kind: EditableFieldKind,
    val initialValue: String,
    val placeholder: String = "",
    val options: List<Pair<String, String>> = emptyList()
)

object AiChatActionFieldFormatter {

    private val dateTimeFmt: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.forLanguageTag("ru"))
    private val dateFmt: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("ru"))

    fun verificationStatusLabel(status: String): String = when (status.uppercase()) {
        "PASSED" -> "Проверено: орфография и логика"
        "CORRECTED" -> "Проверено и исправлено"
        "NEEDS_ATTENTION" -> "Требует вашей проверки"
        "SKIPPED" -> "Автопроверка не выполнилась"
        else -> "Статус проверки"
    }

    fun sourceLabelRu(code: String): String = when (code.uppercase()) {
        "TEXT" -> "Текст"
        "AUDIO" -> "Аудио"
        "IMAGE" -> "Фото"
        "PDF" -> "Документ"
        else -> code
    }

    fun issueCategoryLabelRu(category: String): String = when (category.uppercase()) {
        "SPELLING" -> "Орфография"
        "LOGIC" -> "Логика"
        "SOURCE_MISMATCH" -> "Сверка с источником"
        "SAFETY" -> "Безопасность"
        "MISSING_DATA" -> "Не хватает данных"
        else -> category
    }

    fun operationLabelRu(operation: String, entityType: String): String = when (operation.uppercase()) {
        "DELETE" -> "Удаление"
        "UPDATE" -> "Изменение"
        else -> if (entityType == "pets") "Новый питомец" else "Добавление"
    }

    fun fieldLabelRu(key: String): String = when (key) {
        "name" -> "Название / кличка"
        "species" -> "Вид"
        "customSpeciesName" -> "Свой вид"
        "breed" -> "Порода"
        "sex" -> "Пол"
        "isNeutered" -> "Стерилизован(а)"
        "allergies" -> "Аллергии"
        "chronicConditions" -> "Хронические болезни"
        "vetNotes" -> "Заметки врача"
        "targetWeightMinGrams" -> "Целевой вес (мин, г)"
        "targetWeightMaxGrams" -> "Целевой вес (макс, г)"
        "customTempMin" -> "Норма темп. (мин, °C)"
        "customTempMax" -> "Норма темп. (макс, °C)"
        "customWeightDropPercent" -> "Порог снижения веса (%)"
        "weightGrams" -> "Вес"
        "tempCelsius" -> "Температура"
        "measurementSite" -> "Место измерения"
        "breathsPerMinute" -> "ЧДД"
        "durationSeconds" -> "Длительность (сек)"
        "isSleeping" -> "Во сне"
        "tags" -> "Симптомы"
        "severity" -> "Выраженность"
        "description" -> "Описание"
        "title" -> "Название"
        "diagnosisNote", "diagnosis" -> "Диагноз"
        "status" -> "Статус"
        "medicationName" -> "Препарат"
        "dosageDisplay" -> "Доза (текст)"
        "dosageValue" -> "Доза (число)"
        "dosageUnitName" -> "Единица дозы"
        "route" -> "Способ приёма"
        "pattern" -> "Режим"
        "timesOfDayMinutes" -> "Время приёма"
        "intervalHours" -> "Интервал (часы)"
        "intervalDays" -> "Интервал (дни)"
        "startDateEpochDay" -> "Дата начала"
        "endDateEpochDay" -> "Дата окончания"
        "priority" -> "Важность"
        "instructions" -> "Инструкция"
        "isActive" -> "Активно"
        "type" -> "Тип"
        "brandOrVaccine" -> "Препарат / вакцина"
        "batchNumber" -> "Серия / партия"
        "isRabies" -> "Бешенство"
        "administeredAt" -> "Дата выполнения"
        "nextDueDateEpochDay" -> "Следующая дата"
        "brandName" -> "Корм"
        "flavorOrType" -> "Вкус / тип"
        "dailyAmount" -> "Норма в день"
        "amountUnit" -> "Единица"
        "feedingsPerDay" -> "Кормлений в день"
        "feedingTimesMinutes" -> "Время кормлений"
        "packWeightGrams" -> "Вес пачки (г)"
        "remainingGrams" -> "Остаток (г)"
        "reaction" -> "Реакция"
        "forbiddenFoodsNote" -> "Запрещённое"
        "fromFoodName" -> "С корма"
        "toFoodName" -> "На корм"
        "durationDays" -> "Длительность (дней)"
        "dailyTotalGrams" -> "Норма (г/день)"
        "sourceType" -> "Тип задачи"
        "skipReason" -> "Причина пропуска"
        "actualAmountGrams" -> "Фактически (г)"
        "city" -> "Город"
        "address" -> "Адрес"
        "phone" -> "Телефон"
        "workingHours" -> "Часы работы"
        "is24Hours" -> "Круглосуточно"
        "fullName" -> "ФИО врача"
        "specialization" -> "Специализация"
        "reason" -> "Причина визита"
        "prescriptionSummary" -> "Назначения"
        "weightGramsAtVisit" -> "Вес на приёме"
        "tempCelsiusAtVisit" -> "Темп. на приёме"
        "costAmount" -> "Стоимость"
        "recordedAt" -> "Дата и время"
        "visitedAt" -> "Дата визита"
        "startedAt" -> "Начало"
        "endedAt" -> "Окончание"
        "actedAt" -> "Время отметки"
        "note" -> "Заметка"
        else -> key
    }

    fun formatPreviewFields(
        entityType: String,
        data: JsonObject,
        zoneId: ZoneId = ZoneId.systemDefault(),
        maxItems: Int = 6
    ): List<FormattedActionField> {
        val hiddenKeys = setOf(
            "episodeUuid",
            "clinicUuid",
            "doctorUuid",
            "sourceUuid",
            "occurrenceKey",
            "overridesFoodUuid",
            "tapCount",
            "autoDeductEnabled",
            "autoDeductBufferMinutes",
            "lowStockAlertDays",
            "isBirthDateApproximate"
        )
        val orderedKeys = priorityOrder(entityType).filter { it in data.keys } +
            data.keys.filterNot { it in priorityOrder(entityType) || it in hiddenKeys }

        val out = mutableListOf<FormattedActionField>()
        for (key in orderedKeys) {
            if (key in hiddenKeys) continue
            val elem = data[key] ?: continue
            val formatted = formatValue(key, elem, zoneId) ?: continue
            out.add(FormattedActionField(key = key, label = fieldLabelRu(key), value = formatted))
            if (out.size >= maxItems) break
        }
        return out
    }

    private fun priorityOrder(entityType: String): List<String> = when (entityType) {
        "weightRecords" -> listOf("weightGrams", "recordedAt", "note")
        "temperatureRecords" -> listOf("tempCelsius", "measurementSite", "recordedAt", "note")
        "breathingRecords" -> listOf("breathsPerMinute", "isSleeping", "durationSeconds", "recordedAt", "note")
        "symptomLogs" -> listOf("tags", "severity", "description", "recordedAt")
        "medicationSchedules" -> listOf(
            "medicationName",
            "dosageDisplay",
            "dosageValue",
            "dosageUnitName",
            "route",
            "timesOfDayMinutes",
            "startDateEpochDay",
            "endDateEpochDay",
            "instructions"
        )
        "preventativeRecords" -> listOf("type", "title", "brandOrVaccine", "batchNumber", "administeredAt", "nextDueDateEpochDay", "note")
        "vetVisits" -> listOf("reason", "diagnosis", "prescriptionSummary", "weightGramsAtVisit", "tempCelsiusAtVisit", "visitedAt", "costAmount", "note")
        "treatmentEpisodes" -> listOf("title", "diagnosisNote", "status", "startedAt", "endedAt")
        "foodProfiles" -> listOf("brandName", "flavorOrType", "dailyAmount", "amountUnit", "feedingsPerDay", "feedingTimesMinutes", "remainingGrams", "note")
        "foodTransitions" -> listOf("fromFoodName", "toFoodName", "startDateEpochDay", "durationDays", "dailyTotalGrams")
        "taskActionLogs" -> listOf("sourceType", "status", "actedAt", "skipReason", "actualAmountGrams", "note")
        "vetClinics" -> listOf("name", "city", "address", "phone", "workingHours", "is24Hours")
        "vetDoctors" -> listOf("fullName", "specialization", "phone", "note")
        "pets" -> listOf(
            "name", "species", "breed", "sex", "allergies", "chronicConditions",
            "targetWeightMinGrams", "targetWeightMaxGrams",
            "customTempMin", "customTempMax", "customWeightDropPercent"
        )
        else -> emptyList()
    }

    private fun formatValue(key: String, elem: JsonElement, zoneId: ZoneId): String? {
        if (elem is JsonArray) {
            if (elem.isEmpty()) return null
            return if (key == "timesOfDayMinutes" || key == "feedingTimesMinutes") {
                elem.mapNotNull { (it as? JsonPrimitive)?.intOrNull }
                    .sorted()
                    .joinToString(", ") { formatMinutes(it) }
                    .ifBlank { null }
            } else {
                elem.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                    .joinToString(", ") { enumItemRu(key, it) }
                    .ifBlank { null }
            }
        }
        val prim = elem as? JsonPrimitive ?: return null
        val raw = prim.contentOrNull?.takeIf { it.isNotBlank() && it != "null" } ?: return null

        return when (key) {
            "weightGrams", "weightGramsAtVisit", "targetWeightMinGrams", "targetWeightMaxGrams" -> {
                val g = prim.doubleOrNull ?: raw.replace(',', '.').toDoubleOrNull() ?: return raw
                if (g >= 1000.0) {
                    val kg = g / 1000.0
                    val kgText = if (kg % 1.0 == 0.0) "${kg.toInt()}" else String.format(Locale.US, "%.2f", kg).trimEnd('0').trimEnd('.')
                    "$kgText кг (${g.toInt()} г)"
                } else {
                    "${formatCompactNumber(g)} г"
                }
            }
            "tempCelsius", "tempCelsiusAtVisit", "customTempMin", "customTempMax" -> "${raw.replace(',', '.')} °C"
            "customWeightDropPercent" -> "${raw.replace(',', '.')}%"
            "breathsPerMinute" -> "$raw/мин"
            "durationSeconds" -> "$raw сек"
            "costAmount" -> "$raw ₽"
            "recordedAt", "visitedAt", "administeredAt", "startedAt", "endedAt", "actedAt" -> {
                val ms = prim.longOrNull ?: prim.doubleOrNull?.toLong() ?: return raw
                Instant.ofEpochMilli(ms).atZone(zoneId).format(dateTimeFmt)
            }
            "startDateEpochDay", "endDateEpochDay", "nextDueDateEpochDay", "birthDateEpochDay" -> {
                val day = prim.longOrNull ?: prim.doubleOrNull?.toLong() ?: return raw
                LocalDate.ofEpochDay(day).format(dateFmt)
            }
            "isSleeping", "isActive", "isRabies", "is24Hours", "isNeutered" -> {
                if (prim.booleanOrNull == true || raw == "true") "Да" else "Нет"
            }
            "dosageUnitName", "route", "pattern", "priority", "severity", "measurementSite",
            "status", "type", "species", "sex", "reaction", "amountUnit", "sourceType", "skipReason" -> enumItemRu(key, raw)
            else -> raw
        }
    }

    private fun enumItemRu(key: String, raw: String): String = when (key) {
        "dosageUnitName" -> when (raw.uppercase()) {
            "ML" -> "мл"
            "TABLET" -> "табл."
            "DROP", "DROPS" -> "кап."
            "GRAM", "GRAMS" -> "г"
            else -> raw
        }
        "route" -> when (raw.uppercase()) {
            "ORAL" -> "В рот"
            "INJECTION" -> "Инъекция"
            "DROPS_EYES_EARS" -> "Глаза/уши"
            "TOPICAL" -> "Наружно"
            "INHALATION" -> "Ингаляция"
            else -> "Другое"
        }
        "severity" -> when (raw.uppercase()) {
            "MILD" -> "Лёгкий"
            "MODERATE" -> "Умеренный"
            "SEVERE" -> "Тяжёлый"
            else -> raw
        }
        "priority" -> when (raw.uppercase()) {
            "CRITICAL" -> "Критично"
            "REGULAR" -> "Обычно"
            "ADVANCE" -> "Заранее"
            else -> raw
        }
        "measurementSite" -> when (raw.uppercase()) {
            "RECTAL" -> "Ректально"
            "EAR" -> "В ухе"
            "SURFACE" -> "Бесконтактно"
            else -> "Другое"
        }
        "status" -> when (raw.uppercase()) {
            "ACTIVE" -> "Активен"
            "COMPLETED" -> "Выполнено"
            "CANCELLED" -> "Отменён"
            "SKIPPED" -> "Пропущено"
            "SNOOZED" -> "Отложено"
            else -> raw
        }
        "type" -> when (raw.uppercase()) {
            "VACCINATION" -> "Вакцинация"
            "DEWORMING" -> "Дегельминтизация"
            "FLEA_TICK" -> "Блохи/клещи"
            "CLAWS_BEAK_TEETH" -> "Когти/клюв/зубы"
            "CAGE_CLEANING" -> "Уборка"
            "VITAMIN_C" -> "Витамин C"
            else -> "Другое"
        }
        "species" -> when (raw.uppercase()) {
            "CAT" -> "Кошка"
            "DOG" -> "Собака"
            "RAT" -> "Крыса"
            "GUINEA_PIG" -> "Морская свинка"
            "PARROT" -> "Попугай"
            else -> "Другой вид"
        }
        "sex" -> when (raw.uppercase()) {
            "MALE" -> "Самец"
            "FEMALE" -> "Самка"
            else -> "Не указан"
        }
        else -> raw
    }

    fun buildEditableFields(entityType: String, data: JsonObject): List<ActionEditableField> {
        fun str(k: String): String = (data[k] as? JsonPrimitive)?.contentOrNull?.takeIf { it != "null" }.orEmpty()
        fun boolStr(k: String, default: Boolean = false): String =
            ((data[k] as? JsonPrimitive)?.booleanOrNull ?: default).toString()
        fun timeListStr(k: String): String =
            (data[k] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.intOrNull }
                ?.sorted()
                ?.joinToString(", ") { formatMinutes(it) }
                .orEmpty()

        return when (entityType) {
            "weightRecords" -> listOf(
                ActionEditableField("weightGrams", "Вес (в граммах)", EditableFieldKind.DECIMAL, str("weightGrams"), "Напр. 4200"),
                ActionEditableField("note", "Заметка", EditableFieldKind.MULTILINE, str("note"), "Необязательно")
            )
            "temperatureRecords" -> listOf(
                ActionEditableField("tempCelsius", "Температура (°C)", EditableFieldKind.DECIMAL, str("tempCelsius"), "Напр. 38.6"),
                ActionEditableField(
                    "measurementSite",
                    "Место измерения",
                    EditableFieldKind.ENUM_CHIPS,
                    str("measurementSite").ifBlank { "RECTAL" },
                    options = listOf(
                        "RECTAL" to "Ректально",
                        "EAR" to "В ухе",
                        "SURFACE" to "Бесконтактно",
                        "OTHER" to "Другое"
                    )
                ),
                ActionEditableField("note", "Заметка", EditableFieldKind.MULTILINE, str("note"))
            )
            "breathingRecords" -> listOf(
                ActionEditableField("breathsPerMinute", "ЧДД (вдохов/мин)", EditableFieldKind.INTEGER, str("breathsPerMinute"), "Напр. 24"),
                ActionEditableField("durationSeconds", "Длительность (сек)", EditableFieldKind.INTEGER, str("durationSeconds").ifBlank { "60" }),
                ActionEditableField("isSleeping", "Измерено во сне", EditableFieldKind.BOOLEAN, boolStr("isSleeping", true)),
                ActionEditableField("note", "Заметка", EditableFieldKind.MULTILINE, str("note"))
            )
            "symptomLogs" -> listOf(
                ActionEditableField(
                    "severity",
                    "Выраженность",
                    EditableFieldKind.ENUM_CHIPS,
                    str("severity").ifBlank { "MILD" },
                    options = listOf("MILD" to "Лёгкий", "MODERATE" to "Умеренный", "SEVERE" to "Тяжёлый")
                ),
                ActionEditableField("description", "Описание симптома", EditableFieldKind.MULTILINE, str("description"))
            )
            "medicationSchedules" -> listOf(
                ActionEditableField("medicationName", "Название препарата", EditableFieldKind.TEXT, str("medicationName")),
                ActionEditableField("dosageValue", "Доза (число)", EditableFieldKind.DECIMAL, str("dosageValue"), "Напр. 0.05"),
                ActionEditableField(
                    "dosageUnitName",
                    "Единица дозы",
                    EditableFieldKind.ENUM_CHIPS,
                    str("dosageUnitName").ifBlank { "ML" },
                    options = listOf("ML" to "мл", "TABLET" to "табл.", "DROP" to "кап.", "GRAM" to "г")
                ),
                ActionEditableField("dosageDisplay", "Отображение дозы", EditableFieldKind.TEXT, str("dosageDisplay"), "Напр. 0.05 мл"),
                ActionEditableField(
                    "route",
                    "Способ приёма",
                    EditableFieldKind.ENUM_CHIPS,
                    str("route").ifBlank { "ORAL" },
                    options = listOf(
                        "ORAL" to "В рот",
                        "INJECTION" to "Инъекция",
                        "DROPS_EYES_EARS" to "Глаза/уши",
                        "TOPICAL" to "Наружно",
                        "INHALATION" to "Ингаляция"
                    )
                ),
                ActionEditableField("timesOfDayMinutes", "Время приёма (ЧЧ:ММ)", EditableFieldKind.TIME_LIST, timeListStr("timesOfDayMinutes"), "09:00, 21:00"),
                ActionEditableField("instructions", "Инструкция", EditableFieldKind.MULTILINE, str("instructions"))
            )
            "preventativeRecords" -> listOf(
                ActionEditableField("title", "Название", EditableFieldKind.TEXT, str("title")),
                ActionEditableField("brandOrVaccine", "Вакцина / препарат", EditableFieldKind.TEXT, str("brandOrVaccine")),
                ActionEditableField("batchNumber", "Серия / партия", EditableFieldKind.TEXT, str("batchNumber")),
                ActionEditableField("isRabies", "Прививка от бешенства", EditableFieldKind.BOOLEAN, boolStr("isRabies", false)),
                ActionEditableField("note", "Заметка", EditableFieldKind.MULTILINE, str("note"))
            )
            "vetVisits" -> listOf(
                ActionEditableField("reason", "Причина визита", EditableFieldKind.TEXT, str("reason")),
                ActionEditableField("diagnosis", "Диагноз", EditableFieldKind.MULTILINE, str("diagnosis")),
                ActionEditableField("prescriptionSummary", "Назначения", EditableFieldKind.MULTILINE, str("prescriptionSummary")),
                ActionEditableField("weightGramsAtVisit", "Вес на приёме (г)", EditableFieldKind.DECIMAL, str("weightGramsAtVisit")),
                ActionEditableField("tempCelsiusAtVisit", "Температура (°C)", EditableFieldKind.DECIMAL, str("tempCelsiusAtVisit")),
                ActionEditableField("costAmount", "Стоимость", EditableFieldKind.DECIMAL, str("costAmount")),
                ActionEditableField("note", "Заметка", EditableFieldKind.MULTILINE, str("note"))
            )
            "treatmentEpisodes" -> listOf(
                ActionEditableField("title", "Название курса", EditableFieldKind.TEXT, str("title")),
                ActionEditableField("diagnosisNote", "Диагноз / комментарий", EditableFieldKind.MULTILINE, str("diagnosisNote")),
                ActionEditableField(
                    "status",
                    "Статус",
                    EditableFieldKind.ENUM_CHIPS,
                    str("status").ifBlank { "ACTIVE" },
                    options = listOf("ACTIVE" to "Активен", "COMPLETED" to "Завершён", "CANCELLED" to "Отменён")
                )
            )
            "foodProfiles" -> listOf(
                ActionEditableField("brandName", "Корм / бренд", EditableFieldKind.TEXT, str("brandName")),
                ActionEditableField("flavorOrType", "Вкус / тип", EditableFieldKind.TEXT, str("flavorOrType")),
                ActionEditableField("dailyAmount", "Норма в день", EditableFieldKind.DECIMAL, str("dailyAmount")),
                ActionEditableField("feedingsPerDay", "Кормлений в день", EditableFieldKind.INTEGER, str("feedingsPerDay")),
                ActionEditableField("feedingTimesMinutes", "Время кормлений (ЧЧ:ММ)", EditableFieldKind.TIME_LIST, timeListStr("feedingTimesMinutes"), "09:00, 19:00"),
                ActionEditableField("note", "Заметка", EditableFieldKind.MULTILINE, str("note"))
            )
            "pets" -> listOf(
                ActionEditableField("name", "Кличка", EditableFieldKind.TEXT, str("name")),
                ActionEditableField("breed", "Порода", EditableFieldKind.TEXT, str("breed")),
                ActionEditableField("allergies", "Аллергии", EditableFieldKind.MULTILINE, str("allergies")),
                ActionEditableField("chronicConditions", "Хронические болезни", EditableFieldKind.MULTILINE, str("chronicConditions")),
                ActionEditableField("vetNotes", "Заметки", EditableFieldKind.MULTILINE, str("vetNotes")),
                ActionEditableField("targetWeightMinGrams", "Целевой вес (мин, г)", EditableFieldKind.DECIMAL, str("targetWeightMinGrams")),
                ActionEditableField("targetWeightMaxGrams", "Целевой вес (макс, г)", EditableFieldKind.DECIMAL, str("targetWeightMaxGrams")),
                ActionEditableField("customTempMin", "Норма темп. (мин, °C)", EditableFieldKind.DECIMAL, str("customTempMin")),
                ActionEditableField("customTempMax", "Норма темп. (макс, °C)", EditableFieldKind.DECIMAL, str("customTempMax")),
                ActionEditableField("customWeightDropPercent", "Порог снижения веса (%)", EditableFieldKind.DECIMAL, str("customWeightDropPercent"))
            )
            "foodTransitions" -> listOf(
                ActionEditableField("fromFoodName", "С корма", EditableFieldKind.TEXT, str("fromFoodName")),
                ActionEditableField("toFoodName", "На корм", EditableFieldKind.TEXT, str("toFoodName")),
                ActionEditableField("durationDays", "Длительность (дней)", EditableFieldKind.INTEGER, str("durationDays")),
                ActionEditableField("dailyTotalGrams", "Норма (г/день)", EditableFieldKind.DECIMAL, str("dailyTotalGrams"))
            )
            "taskActionLogs" -> listOf(
                ActionEditableField(
                    "status",
                    "Статус",
                    EditableFieldKind.ENUM_CHIPS,
                    str("status").ifBlank { "COMPLETED" },
                    options = listOf("COMPLETED" to "Выполнено", "SKIPPED" to "Пропущено", "SNOOZED" to "Отложено")
                ),
                ActionEditableField("skipReason", "Причина пропуска", EditableFieldKind.TEXT, str("skipReason")),
                ActionEditableField("actualAmountGrams", "Фактически (г)", EditableFieldKind.DECIMAL, str("actualAmountGrams")),
                ActionEditableField("note", "Заметка", EditableFieldKind.MULTILINE, str("note"))
            )
            "vetClinics" -> listOf(
                ActionEditableField("name", "Название клиники", EditableFieldKind.TEXT, str("name")),
                ActionEditableField("city", "Город", EditableFieldKind.TEXT, str("city")),
                ActionEditableField("address", "Адрес", EditableFieldKind.TEXT, str("address")),
                ActionEditableField("phone", "Телефон", EditableFieldKind.TEXT, str("phone")),
                ActionEditableField("workingHours", "Часы работы", EditableFieldKind.TEXT, str("workingHours")),
                ActionEditableField("note", "Заметка", EditableFieldKind.MULTILINE, str("note"))
            )
            "vetDoctors" -> listOf(
                ActionEditableField("fullName", "ФИО врача", EditableFieldKind.TEXT, str("fullName")),
                ActionEditableField("specialization", "Специализация", EditableFieldKind.TEXT, str("specialization")),
                ActionEditableField("phone", "Телефон", EditableFieldKind.TEXT, str("phone")),
                ActionEditableField("note", "Заметка", EditableFieldKind.MULTILINE, str("note"))
            )
            else -> emptyList()
        }
    }

    /**
     * Merges edited field values back into [baseData], preserving untouched fields and native JSON types.
     * Returns null with an error message if a typed value (number or time list) cannot be parsed.
     */
    fun applyEditableFields(
        baseData: JsonObject,
        specs: List<ActionEditableField>,
        editedValues: Map<String, String>
    ): Pair<JsonObject?, String?> {
        val mutable = baseData.toMutableMap()
        for (spec in specs) {
            val raw = editedValues[spec.key] ?: continue
            val trimmed = raw.trim()
            when (spec.kind) {
                EditableFieldKind.TEXT, EditableFieldKind.MULTILINE, EditableFieldKind.ENUM_CHIPS -> {
                    if (trimmed.isEmpty()) {
                        mutable.remove(spec.key)
                    } else {
                        mutable[spec.key] = JsonPrimitive(trimmed)
                    }
                }
                EditableFieldKind.DECIMAL -> {
                    if (trimmed.isEmpty()) {
                        mutable.remove(spec.key)
                    } else {
                        val num = trimmed.replace(',', '.').toDoubleOrNull()
                            ?: return null to "Поле «${spec.label}»: введите число"
                        mutable[spec.key] = JsonPrimitive(num)
                    }
                }
                EditableFieldKind.INTEGER -> {
                    if (trimmed.isEmpty()) {
                        mutable.remove(spec.key)
                    } else {
                        val num = trimmed.toIntOrNull()
                            ?: return null to "Поле «${spec.label}»: введите целое число"
                        mutable[spec.key] = JsonPrimitive(num)
                    }
                }
                EditableFieldKind.BOOLEAN -> {
                    mutable[spec.key] = JsonPrimitive(trimmed.equals("true", ignoreCase = true))
                }
                EditableFieldKind.TIME_LIST -> {
                    if (trimmed.isEmpty()) {
                        mutable.remove(spec.key)
                    } else {
                        val parsed = parseMinutesList(trimmed)
                            ?: return null to "Поле «${spec.label}»: формат ЧЧ:ММ через запятую (напр. 09:00, 21:00)"
                        mutable[spec.key] = buildJsonArray {
                            parsed.forEach { add(JsonPrimitive(it)) }
                        }
                    }
                }
            }
        }
        val merged = buildJsonObject {
            mutable.forEach { (k, v) -> put(k, v) }
        }
        return merged to null
    }

    fun parseMinutesList(input: String): List<Int>? {
        val tokens = input.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        val result = mutableListOf<Int>()
        val re = Regex("^(\\d{1,2}):(\\d{2})$")
        for (tok in tokens) {
            val m = re.matchEntire(tok) ?: return null
            val h = m.groupValues[1].toIntOrNull() ?: return null
            val min = m.groupValues[2].toIntOrNull() ?: return null
            if (h !in 0..23 || min !in 0..59) return null
            result.add(h * 60 + min)
        }
        return result.distinct().sorted()
    }

    fun formatMinutes(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 1439)
        return "%02d:%02d".format(Locale.US, clamped / 60, clamped % 60)
    }

    private fun formatCompactNumber(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString()
        else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
}
