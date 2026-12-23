package com.petpulse.tracker.feature.care.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseDimens
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.care.FoodFeedingLogic
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import kotlin.math.abs

/**
 * Reusable bottom sheet for specifying actually eaten food portion
 * with quick presets (0, 1/3, 1/2, 2/3, 1) and manual gram entry.
 */
@Composable
fun PortionAdjustSheet(
    visible: Boolean,
    title: String,
    subtitle: String,
    baseGrams: Float,
    unitSymbol: String = "г",
    initialGrams: Float? = null,
    initialFraction: Float? = null,
    onDismiss: () -> Unit,
    onConfirm: (actualGrams: Float, fraction: Float?) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    val cleanBase = remember(baseGrams) { FoodFeedingLogic.roundGrams(baseGrams) }
    val sessionKey = "$visible|$title|$subtitle|$cleanBase|$initialGrams|$initialFraction"

    var selectedFraction by remember(sessionKey) {
        mutableStateOf(
            initialFraction ?: if (initialGrams == null) 1f else null
        )
    }
    var gramsText by remember(sessionKey) {
        val init = initialGrams ?: FoodFeedingLogic.portionGrams(cleanBase, initialFraction ?: 1f)
        mutableStateOf(FoodFeedingLogic.roundGramsInt(init).toString())
    }

    val parsedGrams = gramsText.trim().replace(',', '.').toFloatOrNull()
        ?.takeIf { it >= 0f }
        ?.let { FoodFeedingLogic.roundGrams(it) }

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$subtitle · норма ${FoodFeedingLogic.roundGramsInt(cleanBase)} $unitSymbol",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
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

            // Quick fraction presets: 0, 1/3, 1/2, 2/3, 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FoodFeedingLogic.PORTION_PRESETS.forEach { preset ->
                    val gramsForPreset = FoodFeedingLogic.roundGramsInt(
                        FoodFeedingLogic.portionGrams(cleanBase, preset.fraction)
                    )
                    val isSelected = selectedFraction != null && abs(selectedFraction!! - preset.fraction) < 0.02f
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(
                                if (isSelected) colors.primary.copy(alpha = if (colors.isDark) 0.26f else 0.16f)
                                else colors.secondarySurface
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) colors.primary else colors.glassBorder,
                                shape = RoundedCornerShape(PetPulseRadii.Medium)
                            )
                            .clickable {
                                haptics.tick()
                                selectedFraction = preset.fraction
                                gramsText = gramsForPreset.toString()
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (isSelected) colors.primary else colors.textPrimary,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$gramsForPreset $unitSymbol",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isSelected) colors.primary else colors.textSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            GlassInputField(
                value = gramsText,
                onValueChange = { raw ->
                    gramsText = raw
                    val num = raw.trim().replace(',', '.').toFloatOrNull()
                    selectedFraction = if (num != null) {
                        FoodFeedingLogic.PORTION_PRESETS.firstOrNull { preset ->
                            abs(FoodFeedingLogic.portionGrams(cleanBase, preset.fraction) - FoodFeedingLogic.roundGrams(num)) < 0.5f
                        }?.fraction
                    } else {
                        null
                    }
                },
                label = "Фактически съедено ($unitSymbol)",
                placeholder = "Например: ${FoodFeedingLogic.roundGramsInt(cleanBase)}",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )

            Text(
                text = when {
                    parsedGrams == null -> "Введите количество в $unitSymbol (или выберите пресет)"
                    parsedGrams <= 0f -> "Будет отмечено «Не ел» (0 $unitSymbol — из остатка не спишется)"
                    else -> "Из остатка будет учтено: ${FoodFeedingLogic.roundGramsInt(parsedGrams)} $unitSymbol (при правке пересчитается только разница)"
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )

            GlassPrimaryButton(
                text = "Сохранить порцию",
                height = PetPulseDimens.ButtonHeight,
                enabled = parsedGrams != null,
                onClick = {
                    val finalGrams = parsedGrams ?: return@GlassPrimaryButton
                    haptics.confirm()
                    onConfirm(finalGrams, selectedFraction)
                }
            )
        }
    }
}
