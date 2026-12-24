package com.petpulse.tracker.feature.care.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
            val today = remember { LocalDate.now().toEpochDay() }
            val displayState = remember(item.isActive, item.endDateEpochDay, today) {
                resolveMedicationDisplayState(item, today)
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

            val startDate = remember(item.startDateEpochDay) { LocalDate.ofEpochDay(item.startDateEpochDay) }
            val endDate = remember(item.endDateEpochDay) { item.endDateEpochDay?.let { LocalDate.ofEpochDay(it) } }
            val progressInfo = remember(item.startDateEpochDay, item.endDateEpochDay, today) {
                val end = item.endDateEpochDay
                if (end != null && end >= item.startDateEpochDay) {
                    val total = (end - item.startDateEpochDay + 1L).toInt().coerceAtLeast(1)
                    val day = (today - item.startDateEpochDay + 1L).toInt().coerceIn(1, total)
                    Triple(day, total, day.toFloat() / total.toFloat())
                } else null
            }

            val stateBg = when (displayState) {
                MedicationDisplayState.ACTIVE -> colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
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
                                else colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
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
                        if (episode != null) {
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
                        DetailInfoRow(
                            label = "Дозировка",
                            value = CareFormatting.withNbspUnits(item.dosageDisplay)
                        )
                        DetailInfoRow(
                            label = "Способ",
                            value = item.route.labelRu
                        )
                        DetailInfoRow(
                            label = "Схема",
                            value = CareFormatting.withNbspUnits(patternText)
                        )
                        DetailInfoRow(
                            label = "Курс",
                            value = if (endDate != null) {
                                "${formatShortDateRu(startDate)} — ${formatShortDateRu(endDate)}"
                            } else {
                                "с ${formatShortDateRu(startDate)} · бессрочно"
                            }
                        )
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
                        if (!item.instructions.isNullOrBlank()) {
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
                                    text = CareFormatting.withNbspUnits(item.instructions),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }

                    // Split suggestion card if multiple comma-separated medications are in the title
                    if (splitParts.size >= 2) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.honeyBg)
                                .border(1.dp, colors.honey.copy(alpha = 0.45f), RoundedCornerShape(PetPulseRadii.Medium))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Несколько препаратов в одной записи",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.honeyText
                            )
                            Text(
                                text = "Можно разделить на ${splitParts.size}\u00A0отдельных препарата, чтобы отслеживать и редактировать каждый независимо.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.honeyText
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                splitParts.forEachIndexed { idx, part ->
                                    DetailBadge(
                                        text = "№${CareFormatting.NBSP}${idx + 1}: $part",
                                        bg = colors.canvas.copy(alpha = 0.72f),
                                        fg = colors.textPrimary
                                    )
                                }
                            }
                            GlassSecondaryButton(
                                text = "Разделить на отдельные (${splitParts.size})",
                                leadingIcon = Icons.Rounded.CallSplit,
                                tintColor = colors.honeyText,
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

                    // Actions
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPrimaryButton(
                            text = "Редактировать",
                            leadingIcon = Icons.Rounded.Edit,
                            onClick = {
                                haptics.tick()
                                onEditClick(item)
                            }
                        )

                        // Full-width actions guarantee zero truncation on 360dp and large font scales
                        GlassSecondaryButton(
                            text = if (item.isActive) "Поставить на паузу" else "Возобновить приём",
                            leadingIcon = if (item.isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            onClick = {
                                haptics.tick()
                                onTogglePauseClick(item)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (displayState != MedicationDisplayState.COMPLETED) {
                            GlassSecondaryButton(
                                text = "Завершить препарат",
                                leadingIcon = Icons.Rounded.CheckCircle,
                                tintColor = colors.primary,
                                onClick = {
                                    haptics.tick()
                                    onCompleteClick(item)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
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
