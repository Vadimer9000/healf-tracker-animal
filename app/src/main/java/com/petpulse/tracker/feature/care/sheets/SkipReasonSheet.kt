package com.petpulse.tracker.feature.care.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.SkipReason
import com.petpulse.tracker.core.model.TaskSourceType
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkipReasonSheet(
    visible: Boolean,
    taskTitle: String,
    sourceType: TaskSourceType? = null,
    onDismiss: () -> Unit,
    onConfirm: (SkipReason, String?) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    val availableReasons = remember(sourceType) {
        when (sourceType) {
            TaskSourceType.FOOD_FEEDING, TaskSourceType.FOOD_TRANSITION ->
                listOf(SkipReason.REFUSED_FOOD, SkipReason.PET_STRESSED, SkipReason.OTHER)
            TaskSourceType.VACCINATION, TaskSourceType.CLINIC_BOOKING_AUTO,
            TaskSourceType.PREVENTATIVE, TaskSourceType.VET_VISIT ->
                listOf(SkipReason.PET_STRESSED, SkipReason.OUT_OF_MEDS, SkipReason.OTHER)
            TaskSourceType.MEDICATION, TaskSourceType.DEWORMING_AUTO, null ->
                SkipReason.entries
        }
    }
    val defaultReason = remember(sourceType) {
        when (sourceType) {
            TaskSourceType.FOOD_FEEDING, TaskSourceType.FOOD_TRANSITION -> SkipReason.REFUSED_FOOD
            TaskSourceType.VACCINATION, TaskSourceType.CLINIC_BOOKING_AUTO,
            TaskSourceType.PREVENTATIVE, TaskSourceType.VET_VISIT -> SkipReason.OTHER
            TaskSourceType.MEDICATION, TaskSourceType.DEWORMING_AUTO, null -> SkipReason.SPAT_OUT
        }
    }

    var selectedReason by remember(visible, taskTitle, sourceType) { mutableStateOf(defaultReason) }
    var note by remember(visible, taskTitle) { mutableStateOf("") }

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Причина пропуска",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = taskTitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                availableReasons.forEach { reason ->
                    SelectablePillChip(
                        label = reason.labelRu,
                        selected = selectedReason == reason,
                        accentTint = colors.terracotta,
                        accentBg = colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f),
                        accentText = colors.terracotta,
                        onClick = {
                            haptics.tick()
                            selectedReason = reason
                        }
                    )
                }
            }

            GlassInputField(
                value = note,
                onValueChange = { note = it },
                label = "Комментарий (необязательно)",
                placeholder = "Подробности для врача…",
                singleLine = false,
                maxLines = 2
            )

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
                    text = "Пропустить",
                    containerColor = colors.terracotta,
                    contentColor = colors.onTerracotta,
                    onClick = {
                        haptics.warning()
                        onConfirm(selectedReason, note.trim().takeIf { it.isNotEmpty() })
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
