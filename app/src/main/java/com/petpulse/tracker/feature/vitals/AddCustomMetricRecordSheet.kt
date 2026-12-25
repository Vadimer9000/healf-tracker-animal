package com.petpulse.tracker.feature.vitals

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.CustomMetricRecord
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.formatCustomMetricNumber
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.StickySheetFooter
import com.petpulse.tracker.core.ui.components.WheelTimePickerSheet
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

@Composable
fun AddCustomMetricRecordSheet(
    visible: Boolean,
    pet: Pet?,
    metric: CustomMetricDefinition?,
    lastValue: Float? = null,
    editingRecord: CustomMetricRecord? = null,
    onDismiss: () -> Unit,
    onSave: (CustomMetricRecord) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    if (pet == null || metric == null) return

    val sessionKey = "${pet.uuid}_${metric.uuid}_${editingRecord?.uuid ?: "new"}_$visible"
    val editingDateTime = remember(editingRecord?.recordedAt) {
        editingRecord?.recordedAt?.let(::epochMillisToLocalDateTime)
    }
    var valueText by remember(visible, sessionKey) {
        val seed = editingRecord?.value ?: lastValue
        mutableStateOf(
            seed?.let { formatCustomMetricNumber(it, metric.decimals) }.orEmpty()
        )
    }
    var note by remember(visible, sessionKey) { mutableStateOf(editingRecord?.note.orEmpty()) }
    var selectedDate by remember(visible, sessionKey) { mutableStateOf(editingDateTime?.toLocalDate() ?: LocalDate.now()) }
    var selectedTime by remember(visible, sessionKey) { mutableStateOf(editingDateTime?.toLocalTime() ?: LocalTime.now()) }
    var isNow by remember(visible, sessionKey) { mutableStateOf(editingRecord == null) }
    var showCalendar by remember(visible, sessionKey) { mutableStateOf(false) }
    var showTimePicker by remember(visible, sessionKey) { mutableStateOf(false) }

    val parsedValue = valueText.trim().replace(',', '.').toFloatOrNull()
    val hasRange = metric.normalMin != null || metric.normalMax != null
    val outOfRange = parsedValue != null && hasRange && metric.isOutOfRange(parsedValue)

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = metric.name,
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${pet.name} · ${pet.displaySpecies}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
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
                    val unitLabel = if (metric.unit.isNotBlank()) " (${metric.unit})" else ""
                    GlassInputField(
                        value = valueText,
                        onValueChange = { valueText = it },
                        label = "Значение$unitLabel",
                        placeholder = if (metric.decimals == 0) "0" else "0.0",
                        isError = valueText.isNotBlank() && parsedValue == null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (metric.decimals == 0) KeyboardType.Number else KeyboardType.Decimal
                        )
                    )

                    if (parsedValue != null && hasRange) {
                        val bg = if (outOfRange) {
                            colors.terracotta.copy(alpha = if (colors.isDark) 0.22f else 0.12f)
                        } else {
                            colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.12f)
                        }
                        val fg = if (outOfRange) colors.terracotta else colors.primary
                        val normText = buildString {
                            if (metric.normalMin != null && metric.normalMax != null) {
                                append("норма: ${formatCustomMetricNumber(metric.normalMin, metric.decimals)}–${formatCustomMetricNumber(metric.normalMax, metric.decimals)}")
                            } else if (metric.normalMin != null) {
                                append("норма: от ${formatCustomMetricNumber(metric.normalMin, metric.decimals)}")
                            } else if (metric.normalMax != null) {
                                append("норма: до ${formatCustomMetricNumber(metric.normalMax, metric.decimals)}")
                            }
                            if (metric.unit.isNotBlank()) append("\u00A0${metric.unit}")
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(bg)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (outOfRange) "Вне нормы" else "В пределах нормы",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = fg
                            )
                            Text(
                                text = normText,
                                style = MaterialTheme.typography.labelSmall,
                                color = fg
                            )
                        }
                    }

                    DateTimeChipRow(
                        date = selectedDate,
                        time = selectedTime,
                        isNow = isNow,
                        onDateClick = { showCalendar = true },
                        onTimeClick = { showTimePicker = true }
                    )

                    GlassInputField(
                        value = note,
                        onValueChange = { note = it },
                        label = "Заметка (необязательно)",
                        placeholder = "Комментарий к замеру…",
                        singleLine = false,
                        maxLines = 2
                    )
                }

                StickySheetFooter {
                    GlassPrimaryButton(
                        text = "Сохранить",
                        enabled = parsedValue != null,
                        onClick = {
                            val value = parsedValue ?: return@GlassPrimaryButton
                            haptics.confirm()
                            val recordedAt = if (isNow) {
                                System.currentTimeMillis()
                            } else {
                                localDateTimeToEpochMillis(LocalDateTime.of(selectedDate, selectedTime))
                            }
                            onSave(
                                CustomMetricRecord(
                                    uuid = editingRecord?.uuid ?: UUID.randomUUID().toString(),
                                    petUuid = pet.uuid,
                                    metricUuid = metric.uuid,
                                    value = value,
                                    recordedAt = recordedAt,
                                    note = note.trim().takeIf { it.isNotEmpty() },
                                    createdAt = editingRecord?.createdAt ?: recordedAt
                                )
                            )
                        }
                    )
                }
            }
        }

        GlassCalendarSheet(
            visible = showCalendar,
            initialDate = selectedDate,
            title = "Дата замера",
            onDismiss = { showCalendar = false },
            onConfirm = { picked ->
                selectedDate = picked
                isNow = false
                showCalendar = false
            }
        )

        WheelTimePickerSheet(
            visible = showTimePicker,
            initialTime = selectedTime,
            title = "Время замера",
            onDismiss = { showTimePicker = false },
            onConfirm = { picked ->
                selectedTime = picked
                isNow = false
                showTimePicker = false
            }
        )
    }
}
