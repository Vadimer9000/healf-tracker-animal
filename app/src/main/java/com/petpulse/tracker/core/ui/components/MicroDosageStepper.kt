package com.petpulse.tracker.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
 * Provides quick preset chips, fine -/+ stepping, and inline unit switching.
 */
@Composable
fun MicroDosageStepper(
    value: Double,
    unit: DosageUnit,
    onDosageChange: (Double, DosageUnit) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Unit switcher capsule
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                .background(colors.secondarySurface)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DosageUnit.entries.forEach { candidate ->
                val selected = candidate == unit
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(if (selected) colors.primary else colors.canvas.copy(alpha = 0f))
                        .clickable {
                            haptics.tick()
                            val clamped = MicroDosageLogic.clampAndRound(value, candidate)
                            onDosageChange(clamped, candidate)
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = candidate.labelRu,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) colors.onPrimary else colors.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Main fine stepper (-  value  +)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.secondarySurface)
                    .border(1.dp, colors.glassBorder, CircleShape)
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
                    .size(48.dp)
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

        Spacer(modifier = Modifier.height(14.dp))

        // Quick preset chips (micro-liquids & tablet fractions)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MicroDosageLogic.defaultPresets.forEach { preset ->
                val isSelected = preset.unit == unit && abs(preset.value - value) < 1e-4
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(if (isSelected) colors.honeyBg else colors.secondarySurface)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) colors.honey else colors.glassBorder,
                            shape = RoundedCornerShape(PetPulseRadii.Pill)
                        )
                        .clickable {
                            haptics.tick()
                            onDosageChange(preset.value, preset.unit)
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isSelected) colors.honeyText else colors.textPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
