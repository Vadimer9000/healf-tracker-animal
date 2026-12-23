package com.petpulse.tracker.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt

/**
 * Horizontal precision ruler picker inspired by camera zoom dials.
 * Highlights species-specific normal/caution/alert ranges directly on the scale ticks.
 */
@Composable
fun PrecisionRulerPicker(
    label: String,
    value: Float,
    minValue: Float,
    maxValue: Float,
    step: Float,
    unit: String,
    normalRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    majorEvery: Int = 10,
    cautionMargin: Float = RulerPickerLogic.defaultCautionMargin(normalRange, step),
    decimals: Int? = null
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val density = LocalDensity.current

    val tickSpacing = 12.dp
    val rulerHeight = 82.dp
    val tickSpacingPx = with(density) { tickSpacing.toPx() }
    val resolvedDecimals = remember(step, decimals) {
        decimals ?: RulerPickerLogic.decimalPlaces(step)
    }

    val totalTicks = remember(minValue, maxValue, step) {
        RulerPickerLogic.totalTicks(minValue, maxValue, step)
    }
    val initialIndex = remember(minValue, maxValue, step) {
        RulerPickerLogic.valueToIndex(value, minValue, maxValue, step)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState)

    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    // Re-center first on species range / step changes before emitting scroll updates
    LaunchedEffect(listState, minValue, maxValue, step) {
        val targetIdx = RulerPickerLogic.valueToIndex(currentValue, minValue, maxValue, step)
        listState.scrollToItem(targetIdx)

        snapshotFlow {
            val idx = listState.firstVisibleItemIndex +
                (listState.firstVisibleItemScrollOffset / tickSpacingPx).roundToInt()
            idx.coerceIn(0, totalTicks - 1)
        }
            .distinctUntilChanged()
            .collect { centerIdx ->
                val snapped = RulerPickerLogic.indexToValue(centerIdx, minValue, maxValue, step)
                if (snapped != currentValue) {
                    haptics.tick()
                    currentOnValueChange(snapped)
                }
            }
    }

    val currentZone = RulerPickerLogic.classifyZone(value, normalRange, cautionMargin)
    val zoneColor = when (currentZone) {
        RulerZone.NORMAL -> colors.primary
        RulerZone.CAUTION -> colors.honey
        RulerZone.ALERT -> colors.terracotta
    }
    val zoneBg = when (currentZone) {
        RulerZone.NORMAL -> colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
        RulerZone.CAUTION -> colors.honeyBg
        RulerZone.ALERT -> colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
    }
    val zoneTextColor = when (currentZone) {
        RulerZone.NORMAL -> colors.primary
        RulerZone.CAUTION -> colors.honeyText
        RulerZone.ALERT -> colors.terracotta
    }
    val zoneLabel = when (currentZone) {
        RulerZone.NORMAL -> "Норма"
        RulerZone.CAUTION -> "Внимание"
        RulerZone.ALERT -> "Вне нормы"
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = RulerPickerLogic.formatValue(value, step, unit, resolvedDecimals),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.wrapContentWidth()
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(zoneBg)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = zoneLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = zoneTextColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Норма: ${RulerPickerLogic.formatValue(normalRange.start, step, "", resolvedDecimals)}–" +
                        RulerPickerLogic.formatValue(normalRange.endInclusive, step, unit, resolvedDecimals),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(rulerHeight)
                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                .background(colors.secondarySurface.copy(alpha = 0.72f))
        ) {
            val sidePadding = (maxWidth - tickSpacing) / 2

            LazyRow(
                state = listState,
                flingBehavior = snapBehavior,
                contentPadding = PaddingValues(horizontal = sidePadding),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rulerHeight),
                verticalAlignment = Alignment.Top
            ) {
                items(count = totalTicks, key = { it }) { index ->
                    val tickValue = remember(index, minValue, maxValue, step) {
                        RulerPickerLogic.indexToValue(index, minValue, maxValue, step)
                    }
                    val tickZone = remember(tickValue, normalRange, cautionMargin) {
                        RulerPickerLogic.classifyZone(tickValue, normalRange, cautionMargin)
                    }
                    val isMajor = RulerPickerLogic.isMajorTick(index, majorEvery)
                    val isMid = RulerPickerLogic.isMidTick(index, majorEvery)

                    val tickColor = when (tickZone) {
                        RulerZone.NORMAL -> colors.primary
                        RulerZone.CAUTION -> colors.honey
                        RulerZone.ALERT -> colors.terracotta
                    }.copy(alpha = if (isMajor) 0.95f else if (isMid) 0.70f else 0.45f)

                    val tickHeight = when {
                        isMajor -> 28.dp
                        isMid -> 20.dp
                        else -> 13.dp
                    }

                    Box(
                        modifier = Modifier
                            .width(tickSpacing)
                            .height(rulerHeight),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        // Subtle colored track ribbon along top edge of each tick
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(
                                    when (tickZone) {
                                        RulerZone.NORMAL -> colors.primary.copy(alpha = 0.35f)
                                        RulerZone.CAUTION -> colors.honey.copy(alpha = 0.30f)
                                        RulerZone.ALERT -> colors.terracotta.copy(alpha = 0.30f)
                                    }
                                )
                        )

                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .width(if (isMajor) 2.dp else 1.25.dp)
                                .height(tickHeight)
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(tickColor)
                        )

                        if (isMajor) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .requiredWidth(60.dp)
                                    .padding(bottom = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = RulerPickerLogic.formatValue(tickValue, step, "", resolvedDecimals),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        fontFeatureSettings = "tnum",
                                        platformStyle = PlatformTextStyle(includeFontPadding = false)
                                    ),
                                    color = colors.textSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // Center active needle indicator
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .width(3.dp)
                    .height(42.dp)
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(zoneColor)
            )
        }
    }
}
