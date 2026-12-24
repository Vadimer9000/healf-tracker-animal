package com.petpulse.tracker.core.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import kotlin.math.abs

/**
 * Custom micro-dosage control supporting microliters, tablet fractions, drops, and grams.
 * Provides unit-filtered preset chips, balanced -/+ stepping, and a unified segmented unit control.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MicroDosageStepper(
    value: Double,
    unit: DosageUnit,
    onDosageChange: (Double, DosageUnit) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val unitPresets = remember(unit) { MicroDosageLogic.presetsForUnit(unit) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Unified segmented unit switcher capsule
        PetSegmentedControl(
            items = DosageUnit.entries,
            selectedItem = unit,
            labelProvider = { it.labelRu },
            onItemSelected = { candidate ->
                haptics.tick()
                val clamped = MicroDosageLogic.clampAndRound(value, candidate)
                onDosageChange(clamped, candidate)
            }
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Main fine stepper (-  value  +) with balanced tonal buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceLevel3)
                    .clickable {
                        haptics.tick()
                        onDosageChange(MicroDosageLogic.stepDosage(value, unit, -1), unit)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Уменьшить дозу",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = MicroDosageLogic.formatWithUnit(value, unit),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.textPrimary
                )
                Text(
                    text = "Шаг: ${MicroDosageLogic.formatWithUnit(unit.fineStep, unit)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }

            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(colors.primary)
                    .clickable {
                        haptics.tick()
                        onDosageChange(MicroDosageLogic.stepDosage(value, unit, +1), unit)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Увеличить дозу",
                    tint = colors.onPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Quick preset chips filtered to active unit, wrapped cleanly (no right-edge clipping)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            unitPresets.forEach { preset ->
                val isSelected = abs(preset.value - value) < 1e-4
                SelectablePillChip(
                    label = preset.label,
                    selected = isSelected,
                    onClick = {
                        haptics.tick()
                        onDosageChange(preset.value, preset.unit)
                    }
                )
            }
        }
    }
}
