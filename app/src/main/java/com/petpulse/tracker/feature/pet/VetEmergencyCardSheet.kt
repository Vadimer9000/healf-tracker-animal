package com.petpulse.tracker.feature.pet

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.vitals.BreathingCounterLogic
import com.petpulse.tracker.core.domain.vitals.WeightAnalysisResult
import com.petpulse.tracker.core.domain.vitals.WeightTrendStatus
import com.petpulse.tracker.core.model.BreathingRecord
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetAgeFormatter
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.SchedulePattern
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.SymptomLog
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightUnit
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.PetAvatar
import com.petpulse.tracker.feature.vitals.breathingStatusBg
import com.petpulse.tracker.feature.vitals.breathingStatusText
import com.petpulse.tracker.feature.vitals.formatSignedDelta
import com.petpulse.tracker.feature.vitals.severityBg
import com.petpulse.tracker.feature.vitals.severityText
import com.petpulse.tracker.feature.vitals.weightStatusBg
import com.petpulse.tracker.feature.vitals.weightStatusText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VetEmergencyCardSheet(
    visible: Boolean,
    pet: Pet?,
    weightAnalysis: WeightAnalysisResult? = null,
    latestBreathing: BreathingRecord? = null,
    recentSymptoms: List<SymptomLog> = emptyList(),
    activeSchedules: List<MedicationSchedule> = emptyList(),
    preventatives: List<PreventativeRecord> = emptyList(),
    onDismiss: () -> Unit,
    onChipCopied: () -> Unit,
    onExportPdfClick: (() -> Unit)? = null,
    onOpenAiAnamnesis: (() -> Unit)? = null
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val context = LocalContext.current

    GlassBottomSheet(visible = visible && pet != null, onDismiss = onDismiss) {
        if (pet == null) return@GlassBottomSheet
        val accent = colors.accentAt(pet.accentColorIndex)
        val ageText = remember(pet.birthDateEpochDay, pet.isBirthDateApproximate) {
            PetAgeFormatter.format(pet.birthDateEpochDay, pet.isBirthDateApproximate)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top header bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Small))
                            .background(colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MedicalServices,
                            contentDescription = null,
                            tint = colors.terracotta,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Карта для врача",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Экстренная сводка для приёма",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(colors.secondarySurface)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // High-contrast identity card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Card))
                    .background(accent.badgeBg)
                    .border(1.dp, accent.tint.copy(alpha = 0.55f), RoundedCornerShape(PetPulseRadii.Card))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PetAvatar(pet = pet, size = 66.dp)
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pet.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = accent.badgeText
                    )
                    Text(
                        text = buildString {
                            append(pet.displaySpecies)
                            if (!pet.breed.isNullOrBlank()) {
                                append(" · ")
                                append(pet.breed)
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = accent.badgeText.copy(alpha = 0.88f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$ageText · ${pet.sex.labelRu} · ${pet.neuteredStatusRu}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent.badgeText.copy(alpha = 0.82f)
                    )
                }
            }

            // Current vitals row
            val preset = remember(pet.species) { SpeciesPresets.forSpecies(pet.species) }
            val weightSubtitle = weightAnalysis?.let { wa ->
                when {
                    wa.status == WeightTrendStatus.ALERT_DROP ->
                        "Тревога: −${String.format(Locale.US, "%.1f", wa.dropFromPeakPercent)}% / ${wa.windowDays} дн"
                    wa.isBelowTarget && wa.targetMinGrams != null ->
                        "Ниже нормы (${WeightFormatter.formatFromGrams(wa.targetMinGrams, pet.weightUnit)})"
                    wa.isAboveTarget && wa.targetMaxGrams != null ->
                        "Выше нормы (${WeightFormatter.formatFromGrams(wa.targetMaxGrams, pet.weightUnit)})"
                    wa.deltaGrams != null -> formatSignedDelta(
                        deltaValue = WeightFormatter.fromGrams(wa.deltaGrams, pet.weightUnit),
                        deltaPercent = wa.deltaPercent,
                        unitSymbol = pet.weightUnit.symbolRu,
                        isGrams = pet.weightUnit == WeightUnit.GRAMS
                    )
                    else -> null
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EmergencyMetricTile(
                    label = "Актуальный вес",
                    value = pet.formattedLatestWeight ?: "Не указан",
                    subtitle = weightSubtitle,
                    highlightBg = weightAnalysis?.status?.takeIf {
                        it == WeightTrendStatus.ALERT_DROP ||
                            it == WeightTrendStatus.BELOW_RANGE ||
                            it == WeightTrendStatus.ABOVE_RANGE ||
                            it == WeightTrendStatus.WATCH_DROP
                    }?.let { weightStatusBg(it, colors) },
                    highlightColor = weightAnalysis?.status?.takeIf {
                        it == WeightTrendStatus.ALERT_DROP ||
                            it == WeightTrendStatus.BELOW_RANGE ||
                            it == WeightTrendStatus.ABOVE_RANGE ||
                            it == WeightTrendStatus.WATCH_DROP
                    }?.let { weightStatusText(it, colors) },
                    modifier = Modifier.weight(1f)
                )
                EmergencyMetricTile(
                    label = "Температура",
                    value = pet.formattedLatestTemp ?: "Нет замера",
                    modifier = Modifier.weight(1f)
                )
            }

            // Latest sleeping breathing rate (ЧДД)
            val breathingStatus = latestBreathing?.let {
                BreathingCounterLogic.evaluate(it.breathsPerMinute, preset)
            }
            EmergencyMetricTile(
                label = "Последнее ЧДД",
                value = latestBreathing?.let {
                    "${it.breathsPerMinute} /мин (${if (it.isSleeping) "во сне" else "в покое"})"
                } ?: "Нет замера",
                subtitle = latestBreathing?.let {
                    "Норма: ${preset.sleepingRrMin}–${preset.sleepingRrMax}/мин · ${breathingStatus?.labelRu.orEmpty()}"
                },
                highlightBg = breathingStatus?.let { breathingStatusBg(it, colors) },
                highlightColor = breathingStatus?.let { breathingStatusText(it, colors) },
                modifier = Modifier.fillMaxWidth()
            )

            // Recent symptoms (last 7 days)
            if (recentSymptoms.isNotEmpty()) {
                val maxSeverity = recentSymptoms.maxByOrNull { it.severity.ordinal }?.severity
                    ?: recentSymptoms.first().severity
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(severityBg(maxSeverity, colors))
                        .border(1.dp, severityText(maxSeverity, colors).copy(alpha = 0.4f), RoundedCornerShape(PetPulseRadii.Medium))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Симптомы за последние 7 дней (${recentSymptoms.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = severityText(maxSeverity, colors)
                    )
                    val uniqueTags = recentSymptoms.flatMap { it.tags }.distinct()
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uniqueTags.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(colors.canvas.copy(alpha = if (colors.isDark) 0.45f else 0.72f))
                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = tag.labelRu,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }

            // Allergies (highlighted in terracotta if present)
            if (!pet.allergies.isNullOrBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Card))
                        .background(colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                        .border(1.5.dp, colors.terracotta, RoundedCornerShape(PetPulseRadii.Card))
                        .padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = colors.terracotta,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = "Аллергии и непереносимости",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.terracotta
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = pet.allergies,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                }
            } else {
                EmergencyInfoRow(
                    title = "Аллергии и непереносимости",
                    value = "Не указаны"
                )
            }

            // Chronic conditions
            EmergencyInfoRow(
                title = "Хронические заболевания",
                value = pet.chronicConditions?.takeIf { it.isNotBlank() } ?: "Не указаны"
            )

            // Microchip + copy button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                    .background(colors.secondarySurface)
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Номер чипа",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        Text(
                            text = pet.microchipNumber?.takeIf { it.isNotBlank() } ?: "Не указан",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.textPrimary
                        )
                    }
                }

                if (!pet.microchipNumber.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                            .clickable {
                                val clipboard = context.getSystemService(ClipboardManager::class.java)
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText("Номер чипа", pet.microchipNumber)
                                )
                                haptics.confirm()
                                onChipCopied()
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Копировать номер чипа",
                            tint = colors.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Копия",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primary
                        )
                    }
                }
            }

            // Blood type
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                    .background(colors.secondarySurface)
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bloodtype,
                    contentDescription = null,
                    tint = colors.terracotta,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Группа крови",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                    Text(
                        text = pet.bloodType?.takeIf { it.isNotBlank() } ?: "Не указана",
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                }
            }

            if (!pet.vetNotes.isNullOrBlank()) {
                EmergencyInfoRow(
                    title = "Заметки для врача",
                    value = pet.vetNotes
                )
            }

            // Active medications & rabies / latest vaccination from CareRepository
            val runningSchedules = remember(activeSchedules) {
                activeSchedules.filter { it.isActive && !it.isDeleted }
            }
            val latestRabies = remember(preventatives) {
                preventatives.filter { it.isRabies && !it.isDeleted }.maxByOrNull { it.administeredAt }
            }
            val latestCoreVaccine = remember(preventatives, latestRabies?.uuid) {
                preventatives
                    .filter { it.type == PreventativeType.VACCINATION && !it.isDeleted && it.uuid != latestRabies?.uuid }
                    .maxByOrNull { it.administeredAt }
            }
            val todayEpochDay = remember { LocalDate.now().toEpochDay() }
            val isRabiesExpired = latestRabies?.nextDueDateEpochDay?.let { it < todayEpochDay } == true
            val shownVaccines = remember(latestRabies, latestCoreVaccine) {
                listOfNotNull(
                    latestRabies?.let { "Бешенство" to it },
                    latestCoreVaccine?.let { "Вакцинация" to it }
                )
            }
            val ruDateFmt = remember {
                DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.forLanguageTag("ru"))
            }

            // Active medications block
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                    .background(colors.secondarySurface)
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Medication,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Активные препараты (${runningSchedules.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary
                    )
                }
                if (runningSchedules.isEmpty()) {
                    Text(
                        text = "Нет активных курсов или препаратов.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                } else {
                    runningSchedules.forEach { sched ->
                        val timing = when (sched.pattern) {
                            SchedulePattern.INTERVAL_HOURS -> "каждые ${sched.intervalHours ?: 12} ч"
                            SchedulePattern.EVERY_N_DAYS -> {
                                val t = sched.timesOfDayMinutes.joinToString(", ") { "%02d:%02d".format(it / 60, it % 60) }
                                "раз в ${sched.intervalDays ?: 2} дн" + if (t.isNotEmpty()) " ($t)" else ""
                            }
                            SchedulePattern.DAILY_FIXED_TIMES -> {
                                val t = sched.timesOfDayMinutes.joinToString(", ") { "%02d:%02d".format(it / 60, it % 60) }
                                if (t.isNotEmpty()) "в $t" else "ежедневно"
                            }
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Small))
                                .background(colors.canvas.copy(alpha = if (colors.isDark) 0.4f else 0.72f))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "${sched.medicationName} · ${sched.dosageDisplay}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "${sched.route.labelRu} · $timing",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Rabies + latest core vaccination block (expired rabies never masks another vaccine)
            val rabiesBg = when {
                latestRabies != null && isRabiesExpired -> colors.honeyBg
                latestRabies != null -> colors.primary.copy(alpha = if (colors.isDark) 0.16f else 0.09f)
                else -> colors.secondarySurface.copy(alpha = 0.78f)
            }
            val rabiesBorder = when {
                latestRabies != null && isRabiesExpired -> colors.honey.copy(alpha = 0.55f)
                latestRabies != null -> colors.primary.copy(alpha = 0.4f)
                else -> colors.glassBorder
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                    .background(rabiesBg)
                    .border(1.dp, rabiesBorder, RoundedCornerShape(PetPulseRadii.Medium))
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (shownVaccines.isNotEmpty()) Icons.Rounded.Vaccines else Icons.Rounded.Info,
                    contentDescription = null,
                    tint = when {
                        isRabiesExpired -> colors.honeyText
                        shownVaccines.isNotEmpty() -> colors.primary
                        else -> colors.textSecondary
                    },
                    modifier = Modifier.size(18.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (shownVaccines.size > 1) "Вакцинация и бешенство" else if (latestRabies != null) "Прививка от бешенства" else "Последняя вакцинация",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary
                    )
                    if (shownVaccines.isEmpty()) {
                        Text(
                            text = "Прививки ещё не добавлены.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    } else {
                        shownVaccines.forEach { (kindLabel, rec) ->
                            val dateStr = Instant.ofEpochMilli(rec.administeredAt)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                                .format(ruDateFmt)
                            val expired = rec.nextDueDateEpochDay?.let { it < todayEpochDay } == true
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = "$kindLabel: ${rec.brandOrVaccine?.takeIf { it.isNotBlank() } ?: rec.title} · $dateStr",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (expired) colors.terracotta else colors.textPrimary
                                )
                                val meta = buildList {
                                    rec.batchNumber?.takeIf { it.isNotBlank() }?.let { add("Серия: $it") }
                                    rec.nextDueDateEpochDay?.let {
                                        val nextStr = LocalDate.ofEpochDay(it).format(ruDateFmt)
                                        add(if (expired) "Просрочено (срок $nextStr)" else "След.: $nextStr")
                                    }
                                }.joinToString(" · ")
                                if (meta.isNotEmpty()) {
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (expired) colors.terracotta else colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (onOpenAiAnamnesis != null) {
                GlassSecondaryButton(
                    text = "Собрать ИИ-анамнез",
                    leadingIcon = Icons.Rounded.AutoAwesome,
                    tintColor = colors.honeyText,
                    onClick = {
                        haptics.confirm()
                        onOpenAiAnamnesis()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (onExportPdfClick != null) {
                GlassPrimaryButton(
                    text = "PDF для врача",
                    leadingIcon = Icons.Rounded.PictureAsPdf,
                    onClick = {
                        haptics.confirm()
                        onExportPdfClick()
                    }
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun EmergencyMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    highlightBg: androidx.compose.ui.graphics.Color? = null,
    highlightColor: androidx.compose.ui.graphics.Color? = null
) {
    val colors = PetPulseTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(highlightBg ?: colors.secondarySurface)
            .border(
                width = 1.dp,
                color = highlightColor?.copy(alpha = 0.4f) ?: colors.glassBorder,
                shape = RoundedCornerShape(PetPulseRadii.Medium)
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = colors.textPrimary
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = highlightColor ?: colors.textSecondary
            )
        }
    }
}

@Composable
private fun EmergencyInfoRow(
    title: String,
    value: String
) {
    val colors = PetPulseTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(colors.secondarySurface)
            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary
        )
    }
}
