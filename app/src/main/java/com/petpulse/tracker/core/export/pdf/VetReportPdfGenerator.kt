package com.petpulse.tracker.core.export.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.petpulse.tracker.core.model.BreathingRecord
import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.CustomMetricRecord
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodReaction
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetAgeFormatter
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.SchedulePattern
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.SymptomLog
import com.petpulse.tracker.core.model.TemperatureRecord
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightRecord
import com.petpulse.tracker.core.model.formatCustomMetricNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

enum class PdfReportPeriod(val labelRu: String, val days: Int?) {
    DAYS_14("14 дней", 14),
    DAYS_30("30 дней", 30),
    DAYS_90("90 дней", 90),
    ALL_TIME("Всё время", null)
}

data class VetReportInput(
    val pet: Pet,
    val period: PdfReportPeriod,
    val weights: List<WeightRecord>,
    val temperatures: List<TemperatureRecord>,
    val symptoms: List<SymptomLog>,
    val activeEpisodes: List<TreatmentEpisode>,
    val activeSchedules: List<MedicationSchedule>,
    val preventatives: List<PreventativeRecord>,
    val visits: List<VetVisit>,
    val clinicsById: Map<String, VetClinic>,
    val doctorsById: Map<String, VetDoctor>,
    val breathings: List<BreathingRecord> = emptyList(),
    val foodProfiles: List<FoodProfile> = emptyList(),
    val customMetrics: List<CustomMetricDefinition> = emptyList(),
    val customMetricRecords: List<CustomMetricRecord> = emptyList(),
    val generatedAtMillis: Long = System.currentTimeMillis()
)

object VetReportPdfGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN_X = 36f
    private const val MARGIN_TOP = 38f
    private const val MARGIN_BOTTOM = 44f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_X * 2f
    private const val MILLIS_PER_DAY = 86_400_000L

    private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.forLanguageTag("ru"))
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru"))
    private val fileDateFormatter = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.US)

    suspend fun generate(
        context: Context,
        input: VetReportInput
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val pdfDir = File(context.cacheDir, "shared_pdfs").apply {
                if (!exists()) mkdirs()
            }
            val safeName = sanitizeFileName(input.pet.name)
            val dateSlug = Instant.ofEpochMilli(input.generatedAtMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .format(fileDateFormatter)
            val timeSlug = (input.generatedAtMillis / 1000L) % 100_000L
            // Cleanup stale temp PDFs older than 24h
            val staleCutoff = System.currentTimeMillis() - MILLIS_PER_DAY
            pdfDir.listFiles()?.forEach { f ->
                if (f.isFile && f.lastModified() < staleCutoff) runCatching { f.delete() }
            }
            val outputFile = File(pdfDir, "PetPulse_${safeName}_${dateSlug}_$timeSlug.pdf")

            val doc = PdfDocument()
            try {
                val writer = PdfPageWriter(doc, input.pet.name, input.generatedAtMillis)
                writeReport(writer, input)
                writer.finishCurrentPage()

                FileOutputStream(outputFile).use { out ->
                    doc.writeTo(out)
                    out.flush()
                }
            } finally {
                doc.close()
            }
            outputFile
        }
    }

    fun sharePdf(context: Context, pdfFile: File, petName: String): Boolean = runCatching {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "PetPulse — анамнез: $petName")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Отправить PDF-анамнез")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
        true
    }.getOrDefault(false)

    private fun writeReport(writer: PdfPageWriter, input: VetReportInput) {
        val pet = input.pet
        val preset = SpeciesPresets.forSpecies(pet.species)
        val cutoff = input.period.days?.let { input.generatedAtMillis - it * MILLIS_PER_DAY } ?: Long.MIN_VALUE

        val periodWeights = input.weights.filter { !it.isDeleted && it.recordedAt >= cutoff }.sortedBy { it.recordedAt }
        val periodTemps = input.temperatures.filter { !it.isDeleted && it.recordedAt >= cutoff }.sortedBy { it.recordedAt }
        val periodBreathings = input.breathings.filter { !it.isDeleted && it.recordedAt >= cutoff }.sortedBy { it.recordedAt }
        val periodSymptoms = input.symptoms.filter { !it.isDeleted && it.recordedAt >= cutoff }.sortedByDescending { it.recordedAt }
        val periodVisits = input.visits.filter { !it.isDeleted && it.visitedAt >= cutoff }.sortedByDescending { it.visitedAt }
        val periodCustomRecords = input.customMetricRecords.filter { !it.isDeleted && it.recordedAt >= cutoff }.sortedBy { it.recordedAt }

        val generatedStr = formatDateTime(input.generatedAtMillis)

        // Header banner
        writer.drawHeader(
            title = "PetPulse — Выписка для врача",
            subtitle = "Сформировано: $generatedStr  ·  Период: ${input.period.labelRu}"
        )

        // 1. Passport
        writer.drawSectionTitle("1. Паспорт питомца")
        val ageText = PetAgeFormatter.format(pet.birthDateEpochDay, pet.isBirthDateApproximate)
        val passportLines = buildList {
            add("Имя: ${pet.name}")
            add("Вид / порода: ${pet.displaySpecies}${pet.breed?.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}")
            add("Возраст / пол: $ageText · ${pet.sex.labelRu} · ${pet.neuteredStatusRu}")
            if (!pet.microchipNumber.isNullOrBlank()) add("Микрочип: ${pet.microchipNumber}")
            if (!pet.bloodType.isNullOrBlank()) add("Группа крови: ${pet.bloodType}")
            if (!pet.chronicConditions.isNullOrBlank()) add("Хронические заболевания: ${pet.chronicConditions}")
            if (!pet.vetNotes.isNullOrBlank()) add("Заметки для врача: ${pet.vetNotes}")
        }
        writer.drawParagraphLines(passportLines)

        // Highlighted Allergies block
        if (!pet.allergies.isNullOrBlank()) {
            writer.drawAlertBox(
                title = "АЛЛЕРГИИ И НЕПЕРЕНОСИМОСТИ",
                body = pet.allergies
            )
        }

        // 2. Weight, Temperature & Breathing dynamics
        writer.drawSectionTitle("2. Динамика веса, температуры и ЧДД (${input.period.labelRu})")
        val weightSummary = if (periodWeights.isEmpty()) {
            "Вес: нет замеров за выбранный период."
        } else {
            val latest = periodWeights.last()
            val first = periodWeights.first()
            val minW = periodWeights.minOf { it.weightGrams }
            val maxW = periodWeights.maxOf { it.weightGrams }
            val delta = latest.weightGrams - first.weightGrams
            val sign = if (delta > 0f) "+" else if (delta < 0f) "−" else ""
            val absDelta = WeightFormatter.formatFromGrams(abs(delta), pet.weightUnit)
            val deltaPct = if (first.weightGrams > 0f) {
                String.format(Locale.US, " (%s%.1f%%)", sign, abs(delta / first.weightGrams * 100f))
            } else {
                ""
            }
            "Вес (${periodWeights.size} зам.): последний ${WeightFormatter.formatFromGrams(latest.weightGrams, pet.weightUnit)} " +
                "(${formatDate(latest.recordedAt)}), мин ${WeightFormatter.formatFromGrams(minW, pet.weightUnit)}, " +
                "макс ${WeightFormatter.formatFromGrams(maxW, pet.weightUnit)}, дельта $sign$absDelta$deltaPct."
        }
        val tempRange = pet.effectiveTempRange
        val tempSummary = if (periodTemps.isEmpty()) {
            "Температура: нет замеров за выбранный период (норма вида: ${formatTemp(tempRange.start)}–${formatTemp(tempRange.endInclusive)})."
        } else {
            val latest = periodTemps.last()
            val minT = periodTemps.minOf { it.tempCelsius }
            val maxT = periodTemps.maxOf { it.tempCelsius }
            "Температура (${periodTemps.size} зам.): последняя ${formatTemp(latest.tempCelsius)} " +
                "(${formatDate(latest.recordedAt)}, ${latest.measurementSite.labelRu}), " +
                "мин ${formatTemp(minT)}, макс ${formatTemp(maxT)} " +
                "(норма вида: ${formatTemp(tempRange.start)}–${formatTemp(tempRange.endInclusive)})."
        }
        val breathingSummary = if (periodBreathings.isEmpty()) {
            "ЧДД: нет замеров за выбранный период (норма во сне: ${preset.sleepingRrMin}–${preset.sleepingRrMax}/мин)."
        } else {
            val latest = periodBreathings.last()
            val sleeping = periodBreathings.filter { it.isSleeping }
            val minRr = periodBreathings.minOf { it.breathsPerMinute }
            val maxRr = periodBreathings.maxOf { it.breathsPerMinute }
            val aboveMax = sleeping.count { it.breathsPerMinute > preset.sleepingRrMax }
            val stateLabel = if (latest.isSleeping) "во сне" else "бодрствование"
            val warnSuffix = if (aboveMax > 0) " Выше нормы во сне: $aboveMax зам." else ""
            "ЧДД (${periodBreathings.size} зам.): последний ${latest.breathsPerMinute}/мин " +
                "(${formatDate(latest.recordedAt)}, $stateLabel), мин $minRr, макс $maxRr " +
                "(норма во сне: ${preset.sleepingRrMin}–${preset.sleepingRrMax}/мин).$warnSuffix"
        }
        writer.drawParagraphLines(listOf(weightSummary, tempSummary, breathingSummary))

        // 3. Active treatments & medications
        writer.drawSectionTitle("3. Активные курсы лечения и препараты")
        if (input.activeEpisodes.isEmpty() && input.activeSchedules.isEmpty()) {
            writer.drawMutedLine("Нет активных курсов или препаратов.")
        } else {
            if (input.activeEpisodes.isNotEmpty()) {
                val epLines = input.activeEpisodes.map { ep ->
                    val diag = ep.diagnosisNote?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
                    "• Курс «${ep.title}» с ${formatDate(ep.startedAt)}$diag"
                }
                writer.drawParagraphLines(epLines)
            }
            if (input.activeSchedules.isNotEmpty()) {
                val schedLines = input.activeSchedules.map { s ->
                    val timing = formatScheduleSummary(s)
                    val instr = s.instructions?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    "• ${s.medicationName}: ${s.dosageDisplay}, ${s.route.labelRu}, $timing$instr"
                }
                writer.drawParagraphLines(schedLines)
            }
        }

        // 4. Vaccinations & rabies
        writer.drawSectionTitle("4. Последние прививки и профилактика")
        val latestRabies = input.preventatives
            .filter { it.isRabies }
            .maxByOrNull { it.administeredAt }
        val vaccinations = input.preventatives
            .filter { it.type == PreventativeType.VACCINATION && it.uuid != latestRabies?.uuid }
            .sortedByDescending { it.administeredAt }
            .take(5)
        val otherPrev = input.preventatives
            .filter { it.type != PreventativeType.VACCINATION }
            .sortedByDescending { it.administeredAt }
            .take(4)

        val prevLines = buildList {
            if (latestRabies != null) {
                val batch = latestRabies.batchNumber?.let { ", серия: $it" }.orEmpty()
                val next = latestRabies.nextDueDateEpochDay?.let { ", след.: ${LocalDate.ofEpochDay(it).format(dateFormatter)}" }.orEmpty()
                add("• Бешенство: ${latestRabies.brandOrVaccine ?: latestRabies.title} от ${formatDate(latestRabies.administeredAt)}$batch$next")
            } else {
                add("• Бешенство: запись отсутствует.")
            }
            vaccinations.forEach { rec ->
                val batch = rec.batchNumber?.let { ", серия: $it" }.orEmpty()
                val next = rec.nextDueDateEpochDay?.let { ", след.: ${LocalDate.ofEpochDay(it).format(dateFormatter)}" }.orEmpty()
                add("• ${rec.title}${rec.brandOrVaccine?.let { " ($it)" }.orEmpty()} — ${formatDate(rec.administeredAt)}$batch$next")
            }
            otherPrev.forEach { rec ->
                val next = rec.nextDueDateEpochDay?.let { ", след.: ${LocalDate.ofEpochDay(it).format(dateFormatter)}" }.orEmpty()
                add("• ${rec.type.labelRu}: ${rec.title} — ${formatDate(rec.administeredAt)}$next")
            }
        }
        writer.drawParagraphLines(prevLines)

        // 5. Symptoms
        writer.drawSectionTitle("5. Симптомы за период (${periodSymptoms.size})")
        if (periodSymptoms.isEmpty()) {
            writer.drawMutedLine("За выбранный период симптомы не отмечались.")
        } else {
            val symptomLines = periodSymptoms.take(25).map { sym ->
                val tagsText = sym.tags.joinToString(", ") { it.labelRu }.ifBlank { "Без тега" }
                val desc = sym.description?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
                "• ${formatDateTime(sym.recordedAt)} [${sym.severity.labelRu}]: $tagsText$desc"
            }
            writer.drawParagraphLines(symptomLines)
            if (periodSymptoms.size > 25) {
                writer.drawMutedLine("…и ещё ${periodSymptoms.size - 25} записей.")
            }
        }

        // 6. Vet visits
        writer.drawSectionTitle("6. Визиты к врачам (${periodVisits.size})")
        if (periodVisits.isEmpty()) {
            writer.drawMutedLine("За выбранный период визиты не записаны.")
        } else {
            periodVisits.take(20).forEach { visit ->
                val clinicName = com.petpulse.tracker.core.domain.clinics.DoctorSuggestionHelper.resolveVisitClinicName(visit, input.clinicsById)
                val resolvedDoctor = com.petpulse.tracker.core.domain.clinics.DoctorSuggestionHelper.resolveVisitDoctor(visit, input.doctorsById)
                val doctorDisplay = listOfNotNull(resolvedDoctor.fullName, resolvedDoctor.schedule?.let { "($it)" }).joinToString(" ").takeIf { it.isNotBlank() }
                val place = listOfNotNull(clinicName, doctorDisplay).joinToString(" · ")
                val visitHeader = buildString {
                    append("• ")
                    append(formatDateTime(visit.visitedAt))
                    append(" — ")
                    append(visit.reason)
                    if (place.isNotEmpty()) append(" ($place)")
                }
                val details = buildList {
                    add(visitHeader)
                    visit.diagnosis?.takeIf { it.isNotBlank() }?.let { add("  Диагноз: $it") }
                    visit.prescriptionSummary?.takeIf { it.isNotBlank() }?.let { add("  Назначения: $it") }
                    val vitalsAtVisit = listOfNotNull(
                        visit.weightGramsAtVisit?.let { "вес ${WeightFormatter.formatFromGrams(it, pet.weightUnit)}" },
                        visit.tempCelsiusAtVisit?.let { "t ${formatTemp(it)}" },
                        visit.costAmount?.let { "стоимость ${String.format(Locale.US, "%.0f ₽", it)}" }
                    ).joinToString(", ")
                    if (vitalsAtVisit.isNotEmpty()) add("  Показатели: $vitalsAtVisit")
                }
                writer.drawParagraphLines(details, extraBottomGap = 4f)
            }
            if (periodVisits.size > 20) {
                writer.drawMutedLine("…и ещё ${periodVisits.size - 20} визитов.")
            }
        }

        // 7. Diet & forbidden foods
        val activeFoods = input.foodProfiles.filter { !it.isDeleted }
        if (activeFoods.isNotEmpty()) {
            writer.drawSectionTitle("7. Рацион и непереносимости")
            val currentFoods = activeFoods.filter { it.isCurrent }
            val avoidedFoods = activeFoods.filter { it.reaction == FoodReaction.ALLERGY_AVOID }
            val dietLines = buildList {
                currentFoods.forEach { f ->
                    val kind = if (f.isTemporary) " [временный]" else ""
                    val flavor = f.flavorOrType?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
                    add("• ${f.brandName}$flavor$kind — ${String.format(Locale.US, "%.0f", f.dailyAmount)} ${f.amountUnit.symbolRu}/день, реакция: ${f.reaction.labelRu}")
                    f.forbiddenFoodsNote?.takeIf { it.isNotBlank() }?.let { add("  Запрещено: $it") }
                }
                avoidedFoods.filter { !it.isCurrent }.forEach { f ->
                    add("• Нельзя / аллергия: ${f.brandName}${f.flavorOrType?.let { " ($it)" }.orEmpty()}")
                }
            }
            if (dietLines.isNotEmpty()) {
                writer.drawParagraphLines(dietLines)
            } else {
                writer.drawMutedLine("Текущий корм не отмечен.")
            }
        }

        // 8. Custom metrics
        val enabledMetrics = input.customMetrics.filter { !it.isDeleted && it.isEnabled }
        if (enabledMetrics.isNotEmpty()) {
            val sectionNum = if (activeFoods.isNotEmpty()) 8 else 7
            writer.drawSectionTitle("$sectionNum. Дополнительные показатели (${input.period.labelRu})")
            val metricLines = enabledMetrics.map { m ->
                val recs = periodCustomRecords.filter { it.metricUuid == m.uuid }
                val unitSuffix = m.unit.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
                val rangeText = m.effectiveNormalRange?.let {
                    " (норма ${formatCustomMetricNumber(it.start, m.decimals)}–${formatCustomMetricNumber(it.endInclusive, m.decimals)}$unitSuffix)"
                }.orEmpty()
                if (recs.isEmpty()) {
                    "• ${m.name}: нет замеров за период$rangeText"
                } else {
                    val last = recs.last()
                    val minV = recs.minOf { it.value }
                    val maxV = recs.maxOf { it.value }
                    "• ${m.name} (${recs.size} зам.): последний ${formatCustomMetricNumber(last.value, m.decimals)}$unitSuffix " +
                        "(${formatDate(last.recordedAt)}), мин ${formatCustomMetricNumber(minV, m.decimals)}, " +
                        "макс ${formatCustomMetricNumber(maxV, m.decimals)}$rangeText"
                }
            }
            writer.drawParagraphLines(metricLines)
        }

        // Footer disclaimer
        writer.drawMutedLine("Нормы ЧДД во сне для вида (${pet.displaySpecies}): ${preset.sleepingRrMin}–${preset.sleepingRrMax}/мин. Отчёт сформирован локально на устройстве.")
    }

    private fun formatScheduleSummary(s: MedicationSchedule): String = when (s.pattern) {
        SchedulePattern.INTERVAL_HOURS -> "каждые ${s.intervalHours ?: 12} ч"
        SchedulePattern.EVERY_N_DAYS -> {
            val times = s.timesOfDayMinutes.joinToString(", ") { "%02d:%02d".format(it / 60, it % 60) }
            "раз в ${s.intervalDays ?: 2} дн ($times)"
        }
        SchedulePattern.DAILY_FIXED_TIMES -> {
            val times = s.timesOfDayMinutes.joinToString(", ") { "%02d:%02d".format(it / 60, it % 60) }
            if (times.isNotEmpty()) "в $times" else "ежедневно"
        }
    }

    private fun formatDate(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(dateFormatter)

    private fun formatDateTime(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDateTime().format(dateTimeFormatter)

    private fun formatTemp(value: Float): String = String.format(Locale.US, "%.1f °C", value)

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^\\p{L}\\p{Nd}_-]+"), "_")
            .trim('_')
        return cleaned.ifEmpty { "pet" }.take(32)
    }

    private class PdfPageWriter(
        private val document: PdfDocument,
        private val petName: String,
        private val generatedAtMillis: Long
    ) {
        private var pageNumber = 0
        private var currentPage: PdfDocument.Page? = null
        private var canvas: Canvas? = null
        private var cursorY = MARGIN_TOP

        private val sageColor = Color.rgb(74, 124, 89)
        private val sageBg = Color.rgb(231, 240, 230)
        private val terracottaColor = Color.rgb(200, 90, 72)
        private val terracottaBg = Color.rgb(252, 236, 233)
        private val textPrimary = Color.rgb(30, 36, 32)
        private val textSecondary = Color.rgb(102, 109, 103)
        private val dividerColor = Color.rgb(228, 222, 210)

        private val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(231, 240, 230)
            textSize = 10f
        }
        private val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = sageColor
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 10f
        }
        private val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        }
        private val alertTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = terracottaColor
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            strokeWidth = 0.8f
        }
        private val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 8.5f
        }

        init {
            startNewPage()
        }

        private fun startNewPage() {
            finishCurrentPage()
            pageNumber += 1
            val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            val page = document.startPage(info)
            currentPage = page
            canvas = page.canvas
            cursorY = MARGIN_TOP
        }

        fun finishCurrentPage() {
            val page = currentPage ?: return
            val c = page.canvas
            val footerText = "PetPulse · $petName · ${dateFormatter.format(Instant.ofEpochMilli(generatedAtMillis).atZone(ZoneId.systemDefault()).toLocalDate())} · Стр. $pageNumber"
            c.drawText(footerText, MARGIN_X, PAGE_HEIGHT - 20f, footerPaint)
            document.finishPage(page)
            currentPage = null
            canvas = null
        }

        private fun ensureSpace(heightNeeded: Float) {
            if (cursorY + heightNeeded > PAGE_HEIGHT - MARGIN_BOTTOM) {
                startNewPage()
            }
        }

        fun drawHeader(title: String, subtitle: String) {
            val headerHeight = 62f
            ensureSpace(headerHeight + 12f)
            val c = canvas ?: return
            bgPaint.color = sageColor
            c.drawRoundRect(
                RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + headerHeight),
                12f,
                12f,
                bgPaint
            )
            c.drawText(title, MARGIN_X + 16f, cursorY + 28f, titlePaint)
            c.drawText(subtitle, MARGIN_X + 16f, cursorY + 46f, subtitlePaint)
            cursorY += headerHeight + 14f
        }

        fun drawSectionTitle(title: String) {
            ensureSpace(28f)
            val c = canvas ?: return
            cursorY += 4f
            bgPaint.color = sageBg
            c.drawRoundRect(
                RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + 22f),
                6f,
                6f,
                bgPaint
            )
            c.drawText(title, MARGIN_X + 10f, cursorY + 15f, sectionPaint)
            cursorY += 28f
        }

        fun drawAlertBox(title: String, body: String) {
            val bodyLayout = buildStaticLayout(body, bodyPaint, (CONTENT_WIDTH - 20f).toInt())
            val boxHeight = 24f + bodyLayout.height + 10f
            ensureSpace(boxHeight + 8f)
            val c = canvas ?: return
            bgPaint.color = terracottaBg
            c.drawRoundRect(
                RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + boxHeight),
                8f,
                8f,
                bgPaint
            )
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = terracottaColor
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
            c.drawRoundRect(
                RectF(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY + boxHeight),
                8f,
                8f,
                strokePaint
            )
            c.drawText(title, MARGIN_X + 10f, cursorY + 15f, alertTitlePaint)
            c.save()
            c.translate(MARGIN_X + 10f, cursorY + 22f)
            bodyLayout.draw(c)
            c.restore()
            cursorY += boxHeight + 8f
        }

        fun drawParagraphLines(lines: List<String>, extraBottomGap: Float = 6f) {
            lines.forEach { text ->
                val layout = buildStaticLayout(text, bodyPaint, CONTENT_WIDTH.toInt())
                ensureSpace(layout.height + 4f)
                val c = canvas ?: return
                c.save()
                c.translate(MARGIN_X, cursorY)
                layout.draw(c)
                c.restore()
                cursorY += layout.height + 3.5f
            }
            cursorY += extraBottomGap
        }

        fun drawMutedLine(text: String) {
            val layout = buildStaticLayout(text, mutedPaint, CONTENT_WIDTH.toInt())
            ensureSpace(layout.height + 8f)
            val c = canvas ?: return
            c.drawLine(MARGIN_X, cursorY, PAGE_WIDTH - MARGIN_X, cursorY, linePaint)
            cursorY += 5f
            c.save()
            c.translate(MARGIN_X, cursorY)
            layout.draw(c)
            c.restore()
            cursorY += layout.height + 8f
        }

        private fun buildStaticLayout(text: String, paint: TextPaint, widthPx: Int): StaticLayout =
            StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(10))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(2f, 1.0f)
                .setIncludePad(false)
                .build()
    }
}
