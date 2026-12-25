package com.petpulse.tracker.feature.vitals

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.formatCustomMetricNumber
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassDestructiveTextButton
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.PetSegmentedControl
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.core.ui.components.StickySheetFooter
import java.util.UUID

private data class CustomMetricPreset(
    val name: String,
    val unit: String,
    val decimals: Int,
    val normalMin: Float? = null,
    val normalMax: Float? = null
)

private val CUSTOM_METRIC_PRESETS = listOf(
    CustomMetricPreset("Вода", "мл", 0),
    CustomMetricPreset("Глюкоза", "ммоль/л", 1, 3.8f, 7.5f),
    CustomMetricPreset("Давление", "мм\u00A0рт.\u00A0ст.", 0, 90f, 140f),
    CustomMetricPreset("Обхват", "см", 1),
    CustomMetricPreset("Аппетит", "%", 0, 70f, 100f),
    CustomMetricPreset("Порфирин", "балл", 0, 0f, 1f)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditCustomMetricSheet(
    visible: Boolean,
    pet: Pet?,
    editingMetric: CustomMetricDefinition? = null,
    onDismiss: () -> Unit,
    onSave: (CustomMetricDefinition) -> Unit,
    onDeleteClick: ((CustomMetricDefinition) -> Unit)? = null
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    if (pet == null) return

    val isEditing = editingMetric != null
    val sessionKey = "${pet.uuid}_${editingMetric?.uuid}_$visible"

    var name by remember(visible, sessionKey) { mutableStateOf(editingMetric?.name.orEmpty()) }
    var unit by remember(visible, sessionKey) { mutableStateOf(editingMetric?.unit.orEmpty()) }
    var decimals by remember(visible, sessionKey) { mutableIntStateOf(editingMetric?.decimals ?: 1) }
    var normalMinText by remember(visible, sessionKey) {
        mutableStateOf(
            editingMetric?.normalMin?.let { formatCustomMetricNumber(it, editingMetric.decimals) }.orEmpty()
        )
    }
    var normalMaxText by remember(visible, sessionKey) {
        mutableStateOf(
            editingMetric?.normalMax?.let { formatCustomMetricNumber(it, editingMetric.decimals) }.orEmpty()
        )
    }

    val parsedMin = normalMinText.trim().replace(',', '.').toFloatOrNull()
    val parsedMax = normalMaxText.trim().replace(',', '.').toFloatOrNull()
    val rangeError = (normalMinText.isNotBlank() && parsedMin == null) ||
        (normalMaxText.isNotBlank() && parsedMax == null) ||
        (parsedMin != null && parsedMax != null && parsedMin > parsedMax)

    val canSave = name.trim().isNotEmpty() && !rangeError

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEditing) "Редактировать показатель" else "Свой показатель",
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
                    if (!isEditing) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Быстрый выбор",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CUSTOM_METRIC_PRESETS.forEach { preset ->
                                    SelectablePillChip(
                                        label = preset.name,
                                        selected = name.equals(preset.name, ignoreCase = true),
                                        onClick = {
                                            haptics.tick()
                                            name = preset.name
                                            unit = preset.unit
                                            decimals = preset.decimals
                                            normalMinText = preset.normalMin?.let {
                                                formatCustomMetricNumber(it, preset.decimals)
                                            }.orEmpty()
                                            normalMaxText = preset.normalMax?.let {
                                                formatCustomMetricNumber(it, preset.decimals)
                                            }.orEmpty()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    GlassInputField(
                        value = name,
                        onValueChange = { name = it },
                        label = "Название показателя",
                        placeholder = "Например: Выпито воды, Глюкоза, Обхват"
                    )

                    GlassInputField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = "Единица измерения (необязательно)",
                        placeholder = "мл, ммоль/л, см, балл, %"
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Точность (знаков после запятой)",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        PetSegmentedControl(
                            items = listOf(0, 1, 2),
                            selectedItem = decimals,
                            labelProvider = { d ->
                                when (d) {
                                    0 -> "Целое"
                                    1 -> "0.1"
                                    else -> "0.01"
                                }
                            },
                            onItemSelected = {
                                haptics.tick()
                                decimals = it
                            }
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Диапазон нормы (необязательно)",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GlassInputField(
                                value = normalMinText,
                                onValueChange = { normalMinText = it },
                                label = "Мин",
                                placeholder = "—",
                                isError = normalMinText.isNotBlank() && parsedMin == null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            GlassInputField(
                                value = normalMaxText,
                                onValueChange = { normalMaxText = it },
                                label = "Макс",
                                placeholder = "—",
                                isError = normalMaxText.isNotBlank() && parsedMax == null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rangeError) {
                            Text(
                                text = "Проверьте числа: минимум не должен превышать максимум",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.terracotta
                            )
                        }
                    }
                }

                StickySheetFooter {
                    GlassPrimaryButton(
                        text = if (isEditing) "Сохранить изменения" else "Добавить показатель",
                        enabled = canSave,
                        onClick = {
                            haptics.confirm()
                            val saved = editingMetric?.copy(
                                name = name.trim(),
                                unit = unit.trim(),
                                decimals = decimals,
                                normalMin = parsedMin,
                                normalMax = parsedMax
                            ) ?: CustomMetricDefinition(
                                uuid = UUID.randomUUID().toString(),
                                petUuid = pet.uuid,
                                name = name.trim(),
                                unit = unit.trim(),
                                decimals = decimals,
                                normalMin = parsedMin,
                                normalMax = parsedMax
                            )
                            onSave(saved)
                        }
                    )
                    if (isEditing && editingMetric != null && onDeleteClick != null) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassDestructiveTextButton(
                                text = "Удалить показатель",
                                icon = Icons.Rounded.DeleteOutline,
                                onClick = {
                                    haptics.warning()
                                    onDeleteClick(editingMetric)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
