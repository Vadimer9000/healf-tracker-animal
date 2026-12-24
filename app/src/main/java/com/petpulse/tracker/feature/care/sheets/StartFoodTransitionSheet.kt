package com.petpulse.tracker.feature.care.sheets

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.FoodTransition
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import java.time.LocalDate

@Composable
fun StartFoodTransitionSheet(
    visible: Boolean,
    pet: Pet?,
    currentFoodName: String?,
    defaultDailyGrams: Float?,
    onDismiss: () -> Unit,
    onSave: (FoodTransition) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    if (pet == null) return

    val sessionKey = "${pet.uuid}_$visible"
    val today = remember { LocalDate.now() }

    var fromFood by remember(visible, sessionKey) { mutableStateOf(currentFoodName.orEmpty()) }
    var toFood by remember(visible, sessionKey) { mutableStateOf("") }
    var durationDays by remember(visible, sessionKey) { mutableIntStateOf(7) }
    var dailyGramsText by remember(visible, sessionKey) {
        mutableStateOf(defaultDailyGrams?.toString()?.removeSuffix(".0").orEmpty())
    }
    var startDate by remember(visible, sessionKey) { mutableStateOf(today) }
    var showCalendar by remember(visible, sessionKey) { mutableStateOf(false) }

    val canSave = fromFood.isNotBlank() && toFood.isNotBlank()

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 560.dp)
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
                            text = "Плавный переход на корм",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = pet.name,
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
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                    }
                }

                GlassInputField(
                    value = fromFood,
                    onValueChange = { fromFood = it },
                    label = "Текущий корм",
                    placeholder = "Старый корм"
                )
                GlassInputField(
                    value = toFood,
                    onValueChange = { toFood = it },
                    label = "Новый корм",
                    placeholder = "На какой переходим"
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Длительность перехода",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(7, 10, 14).forEach { days ->
                            SelectablePillChip(
                                label = "$days дней",
                                selected = durationDays == days,
                                onClick = {
                                    haptics.tick()
                                    durationDays = days
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                val scheduleHint = when (durationDays) {
                    7 -> "Дн. 1–2: 75/25 · Дн. 3–4: 50/50 · Дн. 5–6: 25/75 · Дн. 7: 0/100"
                    10 -> "Дн. 1–3: 75/25 · Дн. 4–6: 50/50 · Дн. 7–9: 25/75 · Дн. 10: 0/100"
                    else -> "Плавные пропорции 75/25 → 50/50 → 25/75 → 0/100"
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(colors.secondarySurface)
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = scheduleHint,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = colors.textSecondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    DatePickPill(
                        label = "Дата старта",
                        date = startDate,
                        onClick = { showCalendar = true },
                        modifier = Modifier.weight(1f)
                    )
                    GlassInputField(
                        value = dailyGramsText,
                        onValueChange = { dailyGramsText = it },
                        label = "Суточная порция (г)",
                        placeholder = "Необяз.",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                GlassPrimaryButton(
                    text = "Начать переход",
                    enabled = canSave,
                    onClick = {
                        haptics.confirm()
                        onSave(
                            FoodTransition(
                                uuid = "",
                                petUuid = pet.uuid,
                                fromFoodName = fromFood.trim(),
                                toFoodName = toFood.trim(),
                                startDateEpochDay = startDate.toEpochDay(),
                                durationDays = durationDays,
                                dailyTotalGrams = dailyGramsText.trim().replace(',', '.').toFloatOrNull()?.takeIf { it > 0f },
                                isActive = true
                            )
                        )
                    }
                )
            }
        }

        GlassCalendarSheet(
            visible = showCalendar,
            initialDate = startDate,
            title = "Старт смены корма",
            onDismiss = { showCalendar = false },
            onConfirm = { picked ->
                startDate = picked
                showCalendar = false
            }
        )
    }
}
