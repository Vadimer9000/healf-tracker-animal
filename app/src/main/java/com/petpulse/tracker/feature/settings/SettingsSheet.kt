package com.petpulse.tracker.feature.settings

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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Palette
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
import com.petpulse.tracker.core.preferences.HandednessMode
import com.petpulse.tracker.core.preferences.PresetCities
import com.petpulse.tracker.core.preferences.ThemeMode
import com.petpulse.tracker.core.preferences.UserPreferences
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    visible: Boolean,
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onHandednessChange: (HandednessMode) -> Unit,
    onCitySelected: (String) -> Unit,
    onOpenShowcase: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    var showCityPicker by remember(visible) { mutableStateOf(false) }
    var cityQuery by remember(visible, preferences.selectedCity) {
        mutableStateOf(preferences.selectedCity)
    }

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Настройки",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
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

            // Theme mode
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Тема оформления",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        SelectablePillChip(
                            label = mode.labelRu,
                            selected = preferences.themeMode == mode,
                            onClick = {
                                haptics.tick()
                                onThemeModeChange(mode)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Handedness mode
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Управление одной рукой",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HandednessMode.entries.forEach { mode ->
                        SelectablePillChip(
                            label = mode.labelRu,
                            selected = preferences.handednessMode == mode,
                            onClick = {
                                haptics.tick()
                                onHandednessChange(mode)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // City selection for upcoming vet clinic directory
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Город (для справочника клиник)",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(colors.secondarySurface)
                        .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                        .clickable {
                            haptics.tick()
                            showCityPicker = !showCityPicker
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationCity,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = preferences.selectedCity.ifBlank { "Выбрать город" },
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = if (preferences.selectedCity.isBlank()) colors.textSecondary else colors.textPrimary
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.textSecondary
                    )
                }

                if (showCityPicker) {
                    GlassInputField(
                        value = cityQuery,
                        onValueChange = { cityQuery = it },
                        label = "Поиск или свой город",
                        placeholder = "Например, Калининград"
                    )

                    val filteredCities = remember(cityQuery) {
                        val trimmed = cityQuery.trim()
                        if (trimmed.isEmpty()) {
                            PresetCities.majorRussianCities
                        } else {
                            PresetCities.majorRussianCities.filter {
                                it.contains(trimmed, ignoreCase = true)
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filteredCities.forEach { city ->
                            SelectablePillChip(
                                label = city,
                                selected = preferences.selectedCity.equals(city, ignoreCase = true),
                                onClick = {
                                    haptics.confirm()
                                    cityQuery = city
                                    onCitySelected(city)
                                    showCityPicker = false
                                }
                            )
                        }
                    }

                    if (cityQuery.trim().isNotEmpty() &&
                        PresetCities.majorRussianCities.none { it.equals(cityQuery.trim(), ignoreCase = true) }
                    ) {
                        GlassPrimaryButton(
                            text = "Сохранить «${cityQuery.trim()}»",
                            onClick = {
                                haptics.confirm()
                                onCitySelected(cityQuery.trim())
                                showCityPicker = false
                            }
                        )
                    }
                }
            }

            // Link to Design System Showcase
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                    .background(colors.secondarySurface)
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                    .clickable {
                        haptics.tick()
                        onDismiss()
                        onOpenShowcase()
                    }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "UI-витрина эталонного стиля",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Предпросмотр компонентов дизайн-системы",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = colors.textSecondary
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
