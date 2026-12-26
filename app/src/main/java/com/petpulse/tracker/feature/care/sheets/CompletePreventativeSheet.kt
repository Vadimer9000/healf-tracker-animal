package com.petpulse.tracker.feature.care.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompletePreventativeSheet(
    record: PreventativeRecord?,
    onDismiss: () -> Unit,
    onConfirm: (
        brandOrVaccine: String?,
        batchNumber: String?,
        nextDueDateEpochDay: Long?
    ) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val today = remember(record?.uuid) { LocalDate.now() }
    val defaultNextDate = remember(record?.uuid) {
        val interval = record?.type?.defaultIntervalDays()
        interval?.let { today.plusDays(it) }
    }

    var brandText by remember(record?.uuid) { mutableStateOf(record?.brandOrVaccine.orEmpty()) }
    var batchText by remember(record?.uuid) { mutableStateOf("") }
    var nextDueDate by remember(record?.uuid) { mutableStateOf(defaultNextDate) }
    var showDatePicker by remember(record?.uuid) { mutableStateOf(false) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.forLanguageTag("ru")) }

    GlassBottomSheet(visible = record != null, onDismiss = onDismiss) {
        if (record == null) return@GlassBottomSheet
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(26.dp)
                )
                Column {
                    Text(
                        text = "Выполнено: ${record.type.labelRu}",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = record.title.ifBlank { record.type.labelRu },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }

            GlassInputField(
                value = brandText,
                onValueChange = { brandText = it },
                label = "Препарат / вакцина (необязательно)",
                placeholder = "Напр.: Нобивак DHPPi, Мильбемакс"
            )

            GlassInputField(
                value = batchText,
                onValueChange = { batchText = it },
                label = "Серия / партия (необязательно)",
                placeholder = "Для ветпаспорта"
            )

            Text(
                text = "Запланировать следующий раз",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "+1 мес" to today.plusMonths(1),
                    "+3 мес" to today.plusMonths(3),
                    "+6 мес" to today.plusMonths(6),
                    "+1 год" to today.plusYears(1)
                ).forEach { (label, date) ->
                    SelectablePillChip(
                        label = label,
                        selected = nextDueDate == date,
                        onClick = {
                            haptics.tick()
                            nextDueDate = date
                        }
                    )
                }
                SelectablePillChip(
                    label = "Без повтора",
                    selected = nextDueDate == null,
                    onClick = {
                        haptics.tick()
                        nextDueDate = null
                    }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                    .background(colors.secondarySurface)
                    .clickable { showDatePicker = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = nextDueDate?.format(dateFormatter) ?: "Повтор не запланирован",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = if (nextDueDate != null) colors.textPrimary else colors.textSecondary
                )
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = "Выбрать дату",
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassSecondaryButton(
                    text = "Отмена",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                GlassPrimaryButton(
                    text = "Сохранить",
                    onClick = {
                        haptics.confirm()
                        onConfirm(
                            brandText.trim().takeIf { it.isNotEmpty() },
                            batchText.trim().takeIf { it.isNotEmpty() },
                            nextDueDate?.toEpochDay()
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    GlassCalendarSheet(
        visible = showDatePicker,
        initialDate = nextDueDate ?: today.plusMonths(1),
        minYear = today.year,
        title = "Следующая дата",
        onDismiss = { showDatePicker = false },
        onConfirm = { picked ->
            nextDueDate = if (picked.isBefore(today.plusDays(1))) today.plusDays(1) else picked
            showDatePicker = false
        }
    )
}
