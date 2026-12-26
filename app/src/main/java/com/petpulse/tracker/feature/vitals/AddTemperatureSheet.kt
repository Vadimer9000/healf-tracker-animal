package com.petpulse.tracker.feature.vitals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.Close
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
import com.petpulse.tracker.core.domain.vitals.TemperatureAnalyzer
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.TempMeasurementSite
import com.petpulse.tracker.core.model.TemperatureRecord
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.PrecisionRulerPicker
import com.petpulse.tracker.core.ui.components.RulerPickerLogic
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.core.ui.components.WheelTimePickerSheet
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@Composable
fun AddTemperatureSheet(
    visible: Boolean,
    pet: Pet?,
    editingRecord: TemperatureRecord? = null,
    onDismiss: () -> Unit,
    onSave: (tempCelsius: Float, site: TempMeasurementSite, recordedAt: Long, note: String?) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    if (pet == null) return

    val sessionKey = "${pet.uuid}_${editingRecord?.uuid ?: "new"}_$visible"
    val preset = remember(pet.species) { SpeciesPresets.forSpecies(pet.species) }
    val normalRange = pet.effectiveTempRange
    val minScale = remember(normalRange) { min(35.0f, normalRange.start - 3.0f) }
    val maxScale = remember(normalRange) { max(42.5f, normalRange.endInclusive + 2.0f) }
    val cautionMargin = remember(preset, pet.customTempMin, pet.customTempMax) {
        TemperatureAnalyzer.cautionMarginFor(preset, pet.customTempMin, pet.customTempMax)
    }

    val initialTemp = remember(visible, sessionKey, editingRecord?.tempCelsius, pet.latestTempCelsius, normalRange) {
        val raw = editingRecord?.tempCelsius ?: pet.latestTempCelsius ?: ((normalRange.start + normalRange.endInclusive) / 2f)
        RulerPickerLogic.snapToStep(raw, minScale, maxScale, 0.1f)
    }
    val editingDateTime = remember(editingRecord?.recordedAt) {
        editingRecord?.recordedAt?.let(::epochMillisToLocalDateTime)
    }

    var tempCelsius by remember(visible, sessionKey) { mutableFloatStateOf(initialTemp) }
    var site by remember(visible, sessionKey) { mutableStateOf(editingRecord?.measurementSite ?: TempMeasurementSite.RECTAL) }
    var note by remember(visible, sessionKey) { mutableStateOf(editingRecord?.note.orEmpty()) }
    var selectedDate by remember(visible, sessionKey) { mutableStateOf(editingDateTime?.toLocalDate() ?: LocalDate.now()) }
    var selectedTime by remember(visible, sessionKey) { mutableStateOf(editingDateTime?.toLocalTime() ?: LocalTime.now()) }
    var isNow by remember(visible, sessionKey) { mutableStateOf(editingRecord == null) }
    var showCalendar by remember(visible, sessionKey) { mutableStateOf(false) }
    var showTimePicker by remember(visible, sessionKey) { mutableStateOf(false) }

    val analysis = remember(tempCelsius, preset, pet.customTempMin, pet.customTempMax) {
        TemperatureAnalyzer.analyze(
            tempCelsius = tempCelsius,
            preset = preset,
            customTempMin = pet.customTempMin,
            customTempMax = pet.customTempMax
        )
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
                            text = "Температура тела",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${pet.name} · норма ${String.format(Locale.US, "%.1f", normalRange.start)}–${String.format(Locale.US, "%.1f", normalRange.endInclusive)} °C",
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

                // Prominent status badge
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(temperatureStatusBg(analysis.status, colors))
                        .border(
                            width = 1.dp,
                            color = temperatureStatusColor(analysis.status, colors).copy(alpha = 0.5f),
                            shape = RoundedCornerShape(PetPulseRadii.Medium)
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = analysis.status.labelRu,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = temperatureStatusText(analysis.status, colors)
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f °C", tempCelsius),
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        color = temperatureStatusText(analysis.status, colors)
                    )
                }

                PrecisionRulerPicker(
                    label = "Значение (°C)",
                    value = tempCelsius,
                    minValue = minScale,
                    maxValue = maxScale,
                    step = 0.1f,
                    unit = "°C",
                    normalRange = normalRange,
                    onValueChange = { tempCelsius = it },
                    majorEvery = 10,
                    cautionMargin = cautionMargin,
                    decimals = 1
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Способ измерения",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            TempMeasurementSite.RECTAL,
                            TempMeasurementSite.EAR,
                            TempMeasurementSite.SURFACE,
                            TempMeasurementSite.OTHER
                        ).forEach { candidate ->
                            SelectablePillChip(
                                label = candidate.labelRu,
                                selected = site == candidate,
                                onClick = {
                                    haptics.tick()
                                    site = candidate
                                }
                            )
                        }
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
                    placeholder = "После прогулки, питомец сонный…",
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
                        onSave(tempCelsius, site, finalTimestamp, note.trim().takeIf { it.isNotEmpty() })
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
