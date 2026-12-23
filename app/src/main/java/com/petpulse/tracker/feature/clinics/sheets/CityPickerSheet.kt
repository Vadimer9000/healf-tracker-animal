package com.petpulse.tracker.feature.clinics.sheets

import androidx.compose.foundation.background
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.preferences.PresetCities
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CityPickerSheet(
    visible: Boolean,
    currentCity: String,
    onDismiss: () -> Unit,
    onCitySelected: (String) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    var query by remember(visible, currentCity) { mutableStateOf(currentCity) }

    val filteredCities = remember(query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) PresetCities.majorRussianCities
        else PresetCities.majorRussianCities.filter { it.contains(trimmed, ignoreCase = true) }
    }

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Выбор города",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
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

            GlassInputField(
                value = query,
                onValueChange = { query = it },
                label = "Поиск или свой город",
                placeholder = "Например, Калининград"
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filteredCities.forEach { city ->
                    SelectablePillChip(
                        label = city,
                        selected = currentCity.equals(city, ignoreCase = true),
                        onClick = {
                            haptics.confirm()
                            onCitySelected(city)
                        }
                    )
                }
            }

            val trimmed = query.trim()
            if (trimmed.isNotEmpty() && PresetCities.majorRussianCities.none { it.equals(trimmed, ignoreCase = true) }) {
                GlassPrimaryButton(
                    text = "Выбрать «$trimmed»",
                    onClick = {
                        haptics.confirm()
                        onCitySelected(trimmed)
                    }
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
