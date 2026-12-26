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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Save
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
import com.petpulse.tracker.core.ui.components.GlassDestructiveTextButton
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.PrecisionRulerPicker
import com.petpulse.tracker.core.ui.components.RulerPickerLogic
import com.petpulse.tracker.core.ui.components.WheelTimePickerSheet
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import kotlin.math.abs

@Composable
fun AddWeightSheet(
    visible: Boolean,
    pet: Pet?,
    weightHistory: List<WeightRecord>,
    editingRecord: WeightRecord? = null,
    onDismiss: () -> Unit,
    onSave: (weightGrams: Float, recordedAt: Long, note: String?) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    if (pet == null) return

    val sessionKey = "${pet.uuid}_${editingRecord?.uuid ?: "new"}_$visible"
    val preset = remember(pet.species) { SpeciesPresets.forSpecies(pet.species) }
    val rulerConfig = remember(preset, pet.weightUnit) { preset.weightConfigFor(pet.weightUnit) }
    val decimals = if (rulerConfig.unit == WeightUnit.GRAMS) 0 else if (rulerConfig.step == 0.05f) 2 else 1
    val latestGrams = remember(weightHistory, pet.latestWeightGrams, editingRecord) {
        editingRecord?.weightGrams ?: weightHistory.firstOrNull { !it.isDeleted }?.weightGrams ?: pet.latestWeightGrams
    }
    val initialWeightInUnit = remember(visible, sessionKey, latestGrams, rulerConfig) {
        val raw = latestGrams?.let { WeightFormatter.fromGrams(it, rulerConfig.unit) }
            ?: rulerConfig.defaultValue
        RulerPickerLogic.snapToStep(raw, rulerConfig.min, rulerConfig.max, rulerConfig.step)
    }
    val editingDateTime = remember(editingRecord?.recordedAt) {
        editingRecord?.recordedAt?.let(::epochMillisToLocalDateTime)
    }

    var weightInUnit by remember(visible, sessionKey) { mutableFloatStateOf(initialWeightInUnit) }
    var isEditingWeightText by remember(visible, sessionKey) { mutableStateOf(false) }
    var draftWeightText by remember(visible, sessionKey) { mutableStateOf("") }
    var pendingDraftWeight by remember(visible, sessionKey) { mutableStateOf<Float?>(null) }
    var note by remember(visible, sessionKey) { mutableStateOf(editingRecord?.note.orEmpty()) }
    var selectedDate by remember(visible, sessionKey) { mutableStateOf(editingDateTime?.toLocalDate() ?: LocalDate.now()) }
    var selectedTime by remember(visible, sessionKey) { mutableStateOf(editingDateTime?.toLocalTime() ?: LocalTime.now()) }
    var isNow by remember(visible, sessionKey) { mutableStateOf(editingRecord == null) }
    var showCalendar by remember(visible, sessionKey) { mutableStateOf(false) }
    var showTimePicker by remember(visible, sessionKey) { mutableStateOf(false) }
    var showDiscardDialog by remember(visible, sessionKey) { mutableStateOf(false) }
    var inputValidationError by remember(visible, sessionKey) { mutableStateOf<String?>(null) }

    // Effective weight includes unconfirmed manual input so users never lose typed values.
    val effectiveWeightInUnit = if (isEditingWeightText && pendingDraftWeight != null) {
        pendingDraftWeight!!
    } else {
        weightInUnit
    }
    val candidateGrams = WeightFormatter.toGrams(effectiveWeightInUnit, rulerConfig.unit)
    val recordedAt = remember(selectedDate, selectedTime, isNow) {
        if (isNow) System.currentTimeMillis()
        else localDateTimeToEpochMillis(LocalDateTime.of(selectedDate, selectedTime))
    }

    val isDirty = remember(
        effectiveWeightInUnit,
        initialWeightInUnit,
        rulerConfig.step,
        isEditingWeightText,
        draftWeightText,
        note,
        isNow
    ) {
        val weightChanged = abs(effectiveWeightInUnit - initialWeightInUnit) > (rulerConfig.step * 0.4f)
        val initialFormatted = RulerPickerLogic.formatValue(initialWeightInUnit, rulerConfig.step, "", decimals)
        val typedChanged = isEditingWeightText && draftWeightText.trim().isNotEmpty() &&
            draftWeightText.trim().replace(',', '.') != initialFormatted.replace(',', '.')
        weightChanged || typedChanged || note != editingRecord?.note.orEmpty() ||
            (editingRecord == null && !isNow) ||
            (editingRecord != null && !isNow &&
                localDateTimeToEpochMillis(LocalDateTime.of(selectedDate, selectedTime)) != editingRecord.recordedAt)
    }

    val performSave: () -> Unit = {
        if (isEditingWeightText && draftWeightText.isNotBlank() && pendingDraftWeight == null) {
            haptics.warning()
            inputValidationError = "Введите корректное число веса"
        } else {
            inputValidationError = null
            haptics.confirm()
            val finalTimestamp = if (isNow) {
                System.currentTimeMillis()
            } else {
                localDateTimeToEpochMillis(LocalDateTime.of(selectedDate, selectedTime))
            }
            val finalGrams = WeightFormatter.toGrams(effectiveWeightInUnit, rulerConfig.unit)
            showDiscardDialog = false
            onSave(finalGrams, finalTimestamp, note.trim().takeIf { it.isNotEmpty() })
        }
    }

    val requestDismiss: () -> Unit = {
        if (isDirty) {
            haptics.tick()
            showDiscardDialog = true
        } else {
            onDismiss()
        }
    }

    val previewAnalysis = remember(
        weightHistory,
        candidateGrams,
        recordedAt,
        preset,
        pet.customWeightDropPercent,
        pet.targetWeightMinGrams,
        pet.targetWeightMaxGrams
    ) {
        WeightAlertAnalyzer.simulateWithCandidate(
            history = weightHistory,
            candidateGrams = candidateGrams,
            candidateRecordedAt = recordedAt,
            preset = preset,
            customWeightDropPercent = pet.customWeightDropPercent,
            targetMinGrams = pet.targetWeightMinGrams,
            targetMaxGrams = pet.targetWeightMaxGrams
        )
    }

    val normalRange = remember(
        latestGrams,
        rulerConfig,
        pet.effectiveWeightDropPercent,
        pet.targetWeightMinGrams,
        pet.targetWeightMaxGrams
    ) {
        val explicitMin = pet.targetWeightMinGrams?.let { WeightFormatter.fromGrams(it, rulerConfig.unit) }
        val explicitMax = pet.targetWeightMaxGrams?.let { WeightFormatter.fromGrams(it, rulerConfig.unit) }
        if (explicitMin != null && explicitMax != null && explicitMin < explicitMax) {
            explicitMin.coerceAtLeast(rulerConfig.min)..explicitMax.coerceAtMost(rulerConfig.max)
        } else {
            val center = latestGrams?.let { WeightFormatter.fromGrams(it, rulerConfig.unit) }
                ?: rulerConfig.defaultValue
            val dropFrac = (pet.effectiveWeightDropPercent / 100f).coerceIn(0.02f, 0.25f)
            val minNormal = (explicitMin ?: (center * (1f - dropFrac))).coerceAtLeast(rulerConfig.min)
            val maxNormal = (explicitMax ?: (center * (1f + dropFrac * 2f))).coerceAtMost(rulerConfig.max)
            if (minNormal < maxNormal) minNormal..maxNormal else rulerConfig.min..rulerConfig.max
        }
    }

    val formattedEffectiveWeight = remember(effectiveWeightInUnit, rulerConfig, decimals) {
        RulerPickerLogic.formatValue(effectiveWeightInUnit, rulerConfig.step, "", decimals) +
            "\u00A0" + rulerConfig.unit.symbolRu
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible, onDismiss = requestDismiss) {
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (editingRecord != null) "Редактирование веса" else "Новый замер веса",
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
                            .clickable(onClick = requestDismiss),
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
                    onValueChange = {
                        weightInUnit = it
                        inputValidationError = null
                    },
                    majorEvery = 10,
                    cautionMargin = (normalRange.endInclusive - normalRange.start) * 0.25f,
                    decimals = decimals,
                    onDraftStateChange = { editing, raw, snapped ->
                        isEditingWeightText = editing
                        draftWeightText = raw
                        pendingDraftWeight = snapped
                        if (snapped != null || !editing) {
                            inputValidationError = null
                        }
                    }
                )

                if (inputValidationError != null) {
                    Text(
                        text = inputValidationError!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.terracotta
                    )
                }

                // Real-time delta & bounds alert preview
                val deltaGrams = previewAnalysis.deltaGrams
                val rangeAlertMsg = WeightAlertAnalyzer.buildAlertMessage(pet, previewAnalysis)
                    ?.takeIf { previewAnalysis.isOutOfTargetRange }
                if (deltaGrams != null || rangeAlertMsg != null) {
                    val deltaText = deltaGrams?.let {
                        formatSignedDelta(
                            deltaValue = WeightFormatter.fromGrams(it, rulerConfig.unit),
                            deltaPercent = previewAnalysis.deltaPercent,
                            unitSymbol = rulerConfig.unit.symbolRu,
                            isGrams = rulerConfig.unit == WeightUnit.GRAMS
                        )
                    }
                    val chipBg = weightStatusBg(previewAnalysis.status, colors)
                    val chipText = weightStatusText(previewAnalysis.status, colors)
                    val chipIcon = when {
                        previewAnalysis.isCriticalAlert -> Icons.Rounded.Warning
                        deltaGrams != null && deltaGrams < -0.01f -> Icons.AutoMirrored.Rounded.TrendingDown
                        deltaGrams != null && deltaGrams > 0.01f -> Icons.AutoMirrored.Rounded.TrendingUp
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
                            if (deltaText != null) {
                                Text(
                                    text = "От прошлого замера: $deltaText",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = chipText
                                )
                            }
                            if (rangeAlertMsg != null) {
                                Text(
                                    text = rangeAlertMsg,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = chipText
                                )
                            } else if (previewAnalysis.status == WeightTrendStatus.ALERT_DROP) {
                                Text(
                                    text = "Тревога: снижение на ${String.format(Locale.US, "%.1f", previewAnalysis.dropFromPeakPercent)}%\u00A0от пика за ${previewAnalysis.windowDays}\u00A0дн.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = chipText
                                )
                            } else if (previewAnalysis.status == WeightTrendStatus.WATCH_DROP) {
                                Text(
                                    text = "Внимание: снижение на ${String.format(Locale.US, "%.1f", previewAnalysis.dropFromPeakPercent)}%\u00A0за ${previewAnalysis.windowDays}\u00A0дн.",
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
                    onClick = performSave
                )
            }
        }

        GlassBottomSheet(
            visible = showDiscardDialog,
            onDismiss = { showDiscardDialog = false }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = "Сохранить вес?",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                }
                Text(
                    text = "Вы изменили замер ($formattedEffectiveWeight). Сохранить его перед выходом?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                GlassPrimaryButton(
                    text = "Сохранить ($formattedEffectiveWeight)",
                    onClick = performSave
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassSecondaryButton(
                        text = "Вернуться",
                        onClick = { showDiscardDialog = false },
                        modifier = Modifier.weight(1f)
                    )
                    GlassDestructiveTextButton(
                        text = "Не сохранять",
                        onClick = {
                            haptics.tick()
                            showDiscardDialog = false
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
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
