package com.petpulse.tracker.feature.care.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.care.CareFormatting
import com.petpulse.tracker.core.domain.care.CareTaskItem
import com.petpulse.tracker.core.domain.care.MedicationNameSplitter
import com.petpulse.tracker.core.domain.clinics.DoctorSuggestionHelper
import com.petpulse.tracker.core.model.MedicationRoute
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.model.SchedulePattern
import com.petpulse.tracker.core.model.TaskActionStatus
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassDestructiveTextButton
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.StickySheetFooter
import com.petpulse.tracker.feature.vitals.epochMillisToLocalDateTime
import com.petpulse.tracker.feature.vitals.formatShortDateRu
import java.time.LocalDate

enum class MedicationDisplayState(val labelRu: String) {
    ACTIVE("Активен"),
    PAUSED("На паузе"),
    COMPLETED("Завершён")
}

fun resolveMedicationDisplayState(
    schedule: MedicationSchedule,
    todayEpochDay: Long = LocalDate.now().toEpochDay()
): MedicationDisplayState = when {
    schedule.isActive -> MedicationDisplayState.ACTIVE
    schedule.endDateEpochDay != null && schedule.endDateEpochDay <= todayEpochDay -> MedicationDisplayState.COMPLETED
    else -> MedicationDisplayState.PAUSED
}

/**
 * Returns a clean dosage string without repeating the medication name list.
 */
fun resolveCleanDosageDisplay(schedule: MedicationSchedule): String {
    val raw = schedule.dosageDisplay.trim()
    val medNorm = DoctorSuggestionHelper.normalizeKey(schedule.medicationName)
    val dosNorm = DoctorSuggestionHelper.normalizeKey(raw)
    val looksLikeMedList = raw.contains(',') && raw.length > 24 && !Regex("\\d").containsMatchIn(raw)
    return when {
        raw.isBlank() -> "По назначениям"
        dosNorm == medNorm -> "По назначениям"
        looksLikeMedList -> "По назначениям"
        dosNorm.contains(medNorm) && medNorm.length >= 6 -> "По назначениям"
        else -> CareFormatting.withNbspUnits(raw)
    }
}

/**
 * Hides instruction text if it merely duplicates the medication name or dosage display.
 */
fun resolveCleanInstructions(schedule: MedicationSchedule, cleanDosage: String): String? {
    val raw = schedule.instructions?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val instrNorm = DoctorSuggestionHelper.normalizeKey(raw)
    val medNorm = DoctorSuggestionHelper.normalizeKey(schedule.medicationName)
    val dosNorm = DoctorSuggestionHelper.normalizeKey(schedule.dosageDisplay)
    val cleanDosNorm = DoctorSuggestionHelper.normalizeKey(cleanDosage)
    if (instrNorm == medNorm || instrNorm == dosNorm || instrNorm == cleanDosNorm) return null
    if (medNorm.length >= 8 && instrNorm.startsWith(medNorm) && instrNorm.length <= medNorm.length + 4) return null
    return CareFormatting.withNbspUnits(raw)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicationDetailSheet(
    visible: Boolean,
    schedule: MedicationSchedule?,
    episode: TreatmentEpisode?,
    todayTasks: List<CareTaskItem>,
    onDismiss: () -> Unit,
    onEditClick: (MedicationSchedule) -> Unit,
    onTogglePauseClick: (MedicationSchedule) -> Unit,
    onCompleteClick: (MedicationSchedule) -> Unit,
    onSplitClick: (MedicationSchedule, List<String>) -> Unit,
    onDeleteClick: (MedicationSchedule) -> Unit,
    onMarkTaskDone: (CareTaskItem) -> Unit,
    onRequestSkipTask: (CareTaskItem) -> Unit,
    onUndoTask: (CareTaskItem) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible && schedule != null, onDismiss = onDismiss) {
            val item = schedule ?: return@GlassBottomSheet
            val today = remember { LocalDate.now() }
            val todayEpoch = today.toEpochDay()
            val displayState = remember(item.isActive, item.endDateEpochDay, todayEpoch) {
                resolveMedicationDisplayState(item, todayEpoch)
            }
            val isCritical = item.priority == ReminderPriority.CRITICAL
            val splitParts = remember(item.medicationName) {
                MedicationNameSplitter.split(item.medicationName)
            }

            val patternText = remember(item.pattern, item.intervalHours, item.intervalDays, item.timesOfDayMinutes) {
                val times = item.timesOfDayMinutes.sorted().joinToString(", ") { "%02d:%02d".format(it / 60, it % 60) }
                when (item.pattern) {
                    SchedulePattern.INTERVAL_HOURS -> {
                        val base = CareFormatting.everyHours(item.intervalHours ?: 12)
                        val anchor = item.timesOfDayMinutes.firstOrNull()?.let { " · с %02d:%02d".format(it / 60, it % 60) }.orEmpty()
                        base + anchor
                    }
                    SchedulePattern.EVERY_N_DAYS -> {
                        val base = CareFormatting.everyDays(item.intervalDays ?: 2)
                        if (times.isNotBlank()) "$base · $times" else base
                    }
                    SchedulePattern.DAILY_FIXED_TIMES -> times.ifBlank { "По расписанию" }
                }
            }

            val rawStartDate = remember(item.startDateEpochDay) { LocalDate.ofEpochDay(item.startDateEpochDay) }
            val rawEndDate = remember(item.endDateEpochDay) { item.endDateEpochDay?.let { LocalDate.ofEpochDay(it) } }
            val episodeStartDate = remember(episode?.startedAt) {
                episode?.startedAt?.let { epochMillisToLocalDateTime(it).toLocalDate() }
            }
            // Avoid misleading "Сегодня — Сегодня" when course was created from an earlier episode date
            val isFallbackSameDayToday = rawStartDate == today && (rawEndDate == null || rawEndDate == today) &&
                episodeStartDate != null && episodeStartDate.isBefore(today)
            val startDate = if (isFallbackSameDayToday && episodeStartDate != null) episodeStartDate else rawStartDate
            val endDate = if (isFallbackSameDayToday) null else rawEndDate

            val courseDateLabel = remember(startDate, endDate) {
                when {
                    endDate == null -> "с ${formatShortDateRu(startDate)}"
                    startDate == endDate -> "${formatShortDateRu(startDate)} · 1${CareFormatting.NBSP}день"
                    else -> "${formatShortDateRu(startDate)} — ${formatShortDateRu(endDate)}"
                }
            }
            val progressInfo = remember(startDate, endDate, todayEpoch) {
                if (endDate != null && endDate.isAfter(startDate)) {
                    val startEpoch = startDate.toEpochDay()
                    val endEpoch = endDate.toEpochDay()
                    val total = (endEpoch - startEpoch + 1L).toInt().coerceAtLeast(1)
                    val day = (todayEpoch - startEpoch + 1L).toInt().coerceIn(1, total)
                    Triple(day, total, day.toFloat() / total.toFloat())
                } else null
            }

            val cleanDosage = remember(item.dosageDisplay, item.medicationName) {
                resolveCleanDosageDisplay(item)
            }
            val cleanInstructions = remember(item.instructions, item.medicationName, item.dosageDisplay, cleanDosage) {
                resolveCleanInstructions(item, cleanDosage)
            }

            val stateBg = when (displayState) {
                MedicationDisplayState.ACTIVE -> colors.primary.copy(alpha = if (colors.isDark) 0.20f else 0.12f)
                MedicationDisplayState.PAUSED -> colors.honeyBg
                MedicationDisplayState.COMPLETED -> colors.surfaceLevel3
            }
            val stateFg = when (displayState) {
                MedicationDisplayState.ACTIVE -> colors.primary
                MedicationDisplayState.PAUSED -> colors.honeyText
                MedicationDisplayState.COMPLETED -> colors.textSecondary
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 650.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (isCritical) colors.terracotta.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
                                else colors.primary.copy(alpha = if (colors.isDark) 0.20f else 0.12f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Medication,
                            contentDescription = null,
                            tint = if (isCritical) colors.terracotta else colors.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = CareFormatting.withNbspUnits(item.medicationName),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        if (episode != null &&
                            DoctorSuggestionHelper.normalizeKey(episode.title) != DoctorSuggestionHelper.normalizeKey(item.medicationName)
                        ) {
                            Text(
                                text = CareFormatting.withNbspUnits(episode.title),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DetailBadge(text = displayState.labelRu, bg = stateBg, fg = stateFg)
                            if (isCritical) {
                                DetailBadge(
                                    text = "Критический",
                                    bg = colors.terracotta.copy(alpha = if (colors.isDark) 0.22f else 0.13f),
                                    fg = colors.terracotta
                                )
                            }
                        }
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        onClick = onDismiss
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Key info card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(colors.secondarySurface)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DetailInfoRow(label = "Дозировка", value = cleanDosage)
                        if (item.route != MedicationRoute.OTHER) {
                            DetailInfoRow(label = "Способ", value = item.route.labelRu)
                        }
                        DetailInfoRow(label = "Схема", value = CareFormatting.withNbspUnits(patternText))
                        DetailInfoRow(label = "Курс", value = courseDateLabel)

                        if (progressInfo != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = CareFormatting.dayProgress(progressInfo.first, progressInfo.second),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.primary
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(colors.surfaceLevel3)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(progressInfo.third.coerceIn(0f, 1f))
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                            .background(colors.primary)
                                    )
                                }
                            }
                        }

                        if (cleanInstructions != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(PetPulseRadii.Small))
                                    .background(colors.canvas.copy(alpha = 0.65f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Инструкция",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = cleanInstructions,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }

                    // Calm tonal split suggestion card (no alarming yellow border, no № prefixes)
                    if (splitParts.size >= 2) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.secondarySurface)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Несколько препаратов в одной записи",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Можно разделить на ${CareFormatting.pluralMedications(splitParts.size)}, чтобы отслеживать каждый независимо.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                splitParts.forEach { part ->
                                    DetailBadge(
                                        text = part,
                                        bg = colors.canvas.copy(alpha = 0.72f),
                                        fg = colors.textPrimary
                                    )
                                }
                            }
                            GlassSecondaryButton(
                                text = "Разделить (${splitParts.size})",
                                leadingIcon = Icons.Rounded.CallSplit,
                                tintColor = colors.primary,
                                onClick = {
                                    haptics.tick()
                                    onSplitClick(item, splitParts)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Quick today slots
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(colors.secondarySurface)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Сегодняшние приёмы",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )

                        if (todayTasks.isEmpty()) {
                            Text(
                                text = when (displayState) {
                                    MedicationDisplayState.PAUSED -> "Препарат на паузе — сегодняшние напоминания отключены."
                                    MedicationDisplayState.COMPLETED -> "Препарат завершён."
                                    MedicationDisplayState.ACTIVE -> "На сегодня запланированных приёмов нет."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        } else {
                            todayTasks.forEach { task ->
                                TodaySlotQuickRow(
                                    task = task,
                                    onDone = {
                                        haptics.confirm()
                                        onMarkTaskDone(task)
                                    },
                                    onSkip = {
                                        haptics.tick()
                                        onRequestSkipTask(task)
                                    },
                                    onUndo = {
                                        haptics.tick()
                                        onUndoTask(task)
                                    }
                                )
                            }
                        }
                    }

                    // Compact actions: Primary Edit + row with Pause & Complete
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPrimaryButton(
                            text = "Редактировать",
                            leadingIcon = Icons.Rounded.Edit,
                            onClick = {
                                haptics.tick()
                                onEditClick(item)
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassSecondaryButton(
                                text = if (item.isActive) "Пауза" else "Возобновить",
                                leadingIcon = if (item.isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                onClick = {
                                    haptics.tick()
                                    onTogglePauseClick(item)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (displayState != MedicationDisplayState.COMPLETED) {
                                GlassSecondaryButton(
                                    text = "Завершить",
                                    leadingIcon = Icons.Rounded.CheckCircle,
                                    tintColor = colors.primary,
                                    onClick = {
                                        haptics.tick()
                                        onCompleteClick(item)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                StickySheetFooter {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassDestructiveTextButton(
                            text = "Удалить препарат",
                            icon = Icons.Rounded.DeleteOutline,
                            onClick = {
                                haptics.warning()
                                onDeleteClick(item)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.weight(0.36f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = colors.textPrimary,
            modifier = Modifier.weight(0.64f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodaySlotQuickRow(
    task: CareTaskItem,
    onDone: () -> Unit,
    onSkip: () -> Unit,
    onUndo: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val statusBadge: Triple<String, androidx.compose.ui.graphics.Color, androidx.compose.ui.graphics.Color> = when {
        task.actionStatus == TaskActionStatus.COMPLETED -> Triple(
            "Выполнено",
            colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f),
            colors.primary
        )
        task.actionStatus == TaskActionStatus.SKIPPED -> Triple(
            task.skipReason?.let { "Пропущено (${it.labelRu})" } ?: "Пропущено",
            colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f),
            colors.terracotta
        )
        task.isOverdue -> Triple(
            "Просрочено",
            colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f),
            colors.terracotta
        )
        task.isSnoozed -> Triple(
            "Отложено",
            colors.honeyBg,
            colors.honeyText
        )
        else -> Triple(
            "Запланировано",
            colors.surfaceLevel3,
            colors.textSecondary
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(colors.canvas.copy(alpha = 0.65f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = task.timeBadge,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.textPrimary
                )
            }
            DetailBadge(
                text = statusBadge.first,
                bg = statusBadge.second,
                fg = statusBadge.third
            )
        }

        if (task.isCompleted || task.isSkipped) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(colors.secondarySurface)
                    .clickable(onClick = onUndo)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Undo,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Отменить отметку",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.textPrimary
                )
            }
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(colors.primary)
                        .clickable(onClick = onDone)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = colors.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Выполнено",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.onPrimary
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(colors.surfaceLevel3)
                        .clickable(onClick = onSkip)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Пропустить",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailBadge(
    text: String,
    bg: androidx.compose.ui.graphics.Color,
    fg: androidx.compose.ui.graphics.Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg
        )
    }
}
