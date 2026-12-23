package com.petpulse.tracker.feature.vitals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.vitals.WeightAlertAnalyzer
import com.petpulse.tracker.core.domain.vitals.WeightTrendStatus
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightRecord
import com.petpulse.tracker.core.model.WeightUnit
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.PrecisionRulerPicker
import com.petpulse.tracker.core.ui.components.RulerPickerLogic
import com.petpulse.tracker.core.ui.components.WheelTimePickerSheet
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale

@Composable
fun AddWeightSheet(
    visible: Boolean,
    pet: Pet?,
    weightHistory: List<WeightRecord>,
    onDismiss: () -> Unit,
    onSave: (weightGrams: Float, recordedAt: Long, note: String?) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    if (pet == null) return

    val sessionKey = "${pet.uuid}_$visible"
    val preset = remember(pet.species) { SpeciesPresets.forSpecies(pet.species) }
    val rulerConfig = remember(preset, pet.weightUnit) { preset.weightConfigFor(pet.weightUnit) }
    val latestGrams = remember(weightHistory, pet.latestWeightGrams) {
        weightHistory.firstOrNull { !it.isDeleted }?.weightGrams ?: pet.latestWeightGrams
    }
    val initialWeightInUnit = remember(visible, sessionKey, latestGrams, rulerConfig) {
        val raw = latestGrams?.let { WeightFormatter.fromGrams(it, rulerConfig.unit) }
            ?: rulerConfig.defaultValue
        RulerPickerLogic.snapToStep(raw, rulerConfig.min, rulerConfig.max, rulerConfig.step)
    }

    var weightInUnit by remember(visible, sessionKey) { mutableFloatStateOf(initialWeightInUnit) }
    var note by remember(visible, sessionKey) { mutableStateOf("") }
    var selectedDate by remember(visible, sessionKey) { mutableStateOf(LocalDate.now()) }
    var selectedTime by remember(visible, sessionKey) { mutableStateOf(LocalTime.now()) }
    var isNow by remember(visible, sessionKey) { mutableStateOf(true) }
    var showCalendar by remember(visible, sessionKey) { mutableStateOf(false) }
    var showTimePicker by remember(visible, sessionKey) { mutableStateOf(false) }

    val candidateGrams = WeightFormatter.toGrams(weightInUnit, rulerConfig.unit)
    val recordedAt = remember(selectedDate, selectedTime, isNow) {
        if (isNow) System.currentTimeMillis()
        else localDateTimeToEpochMillis(LocalDateTime.of(selectedDate, selectedTime))
    }

    val previewAnalysis = remember(weightHistory, candidateGrams, recordedAt, preset, pet.customWeightDropPercent) {
        WeightAlertAnalyzer.simulateWithCandidate(
            history = weightHistory,
            candidateGrams = candidateGrams,
            candidateRecordedAt = recordedAt,
            preset = preset,
            customWeightDropPercent = pet.customWeightDropPercent
        )
    }

    val normalRange = remember(latestGrams, rulerConfig, pet.effectiveWeightDropPercent) {
        val center = latestGrams?.let { WeightFormatter.fromGrams(it, rulerConfig.unit) }
            ?: rulerConfig.defaultValue
        val dropFrac = (pet.effectiveWeightDropPercent / 100f).coerceIn(0.02f, 0.25f)
        val minNormal = (center * (1f - dropFrac)).coerceAtLeast(rulerConfig.min)
        val maxNormal = (center * (1f + dropFrac * 2f)).coerceAtMost(rulerConfig.max)
        if (minNormal < maxNormal) minNormal..maxNormal else rulerConfig.min..rulerConfig.max
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Новый замер веса",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${pet.name} · ${pet.displaySpecies}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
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

                PrecisionRulerPicker(
                    label = "Вес (${rulerConfig.unit.symbolRu})",
                    value = weightInUnit,
                    minValue = rulerConfig.min,
                    maxValue = rulerConfig.max,
                    step = rulerConfig.step,
                    unit = rulerConfig.unit.symbolRu,
                    normalRange = normalRange,
                    onValueChange = { weightInUnit = it },
                    majorEvery = 10,
                    cautionMargin = (normalRange.endInclusive - normalRange.start) * 0.25f,
                    decimals = if (rulerConfig.unit == WeightUnit.GRAMS) 0 else if (rulerConfig.step == 0.05f) 2 else 1
                )

                // Real-time delta & alert preview
                val deltaGrams = previewAnalysis.deltaGrams
                if (deltaGrams != null) {
                    val deltaInUnit = WeightFormatter.fromGrams(deltaGrams, rulerConfig.unit)
                    val deltaText = formatSignedDelta(
                        deltaValue = deltaInUnit,
                        deltaPercent = previewAnalysis.deltaPercent,
                        unitSymbol = rulerConfig.unit.symbolRu,
                        isGrams = rulerConfig.unit == WeightUnit.GRAMS
                    )
                    val chipBg = weightStatusBg(previewAnalysis.status, colors)
                    val chipText = weightStatusText(previewAnalysis.status, colors)
                    val chipIcon = when {
                        previewAnalysis.status == WeightTrendStatus.ALERT_DROP -> Icons.Rounded.Warning
                        deltaGrams < -0.01f -> Icons.AutoMirrored.Rounded.TrendingDown
                        deltaGrams > 0.01f -> Icons.AutoMirrored.Rounded.TrendingUp
                        else -> null
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(chipBg)
                            .border(
                                width = 1.dp,
                                color = weightStatusColor(previewAnalysis.status, colors).copy(alpha = 0.45f),
                                shape = RoundedCornerShape(PetPulseRadii.Medium)
                            )
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (chipIcon != null) {
                            Icon(
                                imageVector = chipIcon,
                                contentDescription = null,
                                tint = chipText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "От прошлого замера: $deltaText",
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = chipText
                            )
                            if (previewAnalysis.status == WeightTrendStatus.ALERT_DROP) {
                                Text(
                                    text = "Тревога: снижение на ${String.format(Locale.US, "%.1f", previewAnalysis.dropFromPeakPercent)}% от пика за ${previewAnalysis.windowDays} дн",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chipText
                                )
                            } else if (previewAnalysis.status == WeightTrendStatus.WATCH_DROP) {
                                Text(
                                    text = "Внимание: снижение на ${String.format(Locale.US, "%.1f", previewAnalysis.dropFromPeakPercent)}% за ${previewAnalysis.windowDays} дн",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chipText
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Это будет первый замер веса для ${pet.name}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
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
                    placeholder = "После еды, утром натощак…",
                    singleLine = false,
                    maxLines = 2
                )

                Spacer(modifier = Modifier.height(4.dp))

                GlassPrimaryButton(
                    text = "Сохранить",
                    onClick = {
                        haptics.confirm()
                        val finalTimestamp = if (isNow) {
                            System.currentTimeMillis()
                        } else {
                            localDateTimeToEpochMillis(LocalDateTime.of(selectedDate, selectedTime))
                        }
                        onSave(candidateGrams, finalTimestamp, note.trim().takeIf { it.isNotEmpty() })
                    }
                )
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
