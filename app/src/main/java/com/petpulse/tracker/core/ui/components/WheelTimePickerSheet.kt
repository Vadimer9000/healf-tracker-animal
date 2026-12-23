package com.petpulse.tracker.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Custom Liquid Glass wheel time picker sheet (00..23 / 00..59).
 * Replaces system TimePicker completely.
 */
@Composable
fun WheelTimePickerSheet(
    visible: Boolean,
    initialTime: LocalTime,
    title: String = "Время приёма",
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val scope = rememberCoroutineScope()

    var selectedHour by remember(visible, initialTime) { mutableIntStateOf(initialTime.hour) }
    var selectedMinute by remember(visible, initialTime) { mutableIntStateOf(initialTime.minute) }

    val hourState = rememberLazyListState(initialFirstVisibleItemIndex = initialTime.hour)
    val minuteState = rememberLazyListState(initialFirstVisibleItemIndex = initialTime.minute)

    LaunchedEffect(visible, initialTime) {
        if (visible) {
            selectedHour = initialTime.hour
            selectedMinute = initialTime.minute
            hourState.scrollToItem(initialTime.hour)
            minuteState.scrollToItem(initialTime.minute)
        }
    }

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "%02d:%02d".format(selectedHour, selectedMinute),
                style = MaterialTheme.typography.labelLarge,
                color = colors.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Dual wheel picker with highlighted center selection band
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(colors.secondarySurface.copy(alpha = 0.85f))
                        .border(
                            width = 1.dp,
                            color = colors.primary.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(PetPulseRadii.Medium)
                        )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WheelNumberColumn(
                        range = 0..23,
                        listState = hourState,
                        onValueChanged = { hour ->
                            if (selectedHour != hour) {
                                selectedHour = hour
                                haptics.tick()
                            }
                        },
                        modifier = Modifier.width(88.dp)
                    )

                    Text(
                        text = ":",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    WheelNumberColumn(
                        range = 0..59,
                        listState = minuteState,
                        onValueChanged = { minute ->
                            if (selectedMinute != minute) {
                                selectedMinute = minute
                                haptics.tick()
                            }
                        },
                        modifier = Modifier.width(88.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Quick preset chips
            val presets = remember {
                listOf(
                    "Сейчас" to null,
                    "08:00" to LocalTime.of(8, 0),
                    "14:00" to LocalTime.of(14, 0),
                    "20:00" to LocalTime.of(20, 0)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                presets.forEach { (label, targetTime) ->
                    val isSelected = targetTime != null &&
                        selectedHour == targetTime.hour &&
                        selectedMinute == targetTime.minute

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(if (isSelected) colors.honeyBg else colors.secondarySurface)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) colors.honey else colors.glassBorder,
                                shape = RoundedCornerShape(PetPulseRadii.Pill)
                            )
                            .clickable {
                                haptics.tick()
                                val time = targetTime ?: LocalTime.now()
                                selectedHour = time.hour
                                selectedMinute = time.minute
                                scope.launch {
                                    hourState.animateScrollToItem(time.hour)
                                }
                                scope.launch {
                                    minuteState.animateScrollToItem(time.minute)
                                }
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isSelected) colors.honeyText else colors.textPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Full-width confirm button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(colors.primary)
                    .clickable {
                        haptics.confirm()
                        onConfirm(LocalTime.of(selectedHour, selectedMinute))
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Выбрать",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                    color = colors.onPrimary
                )
            }
        }
    }
}

@Composable
private fun WheelNumberColumn(
    range: IntRange,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onValueChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val density = LocalDensity.current
    val itemHeight = 44.dp
    val itemHeightPx = with(density) { itemHeight.toPx() }
    val snapBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val values = remember(range) { range.toList() }

    LaunchedEffect(listState, values) {
        snapshotFlow {
            val idx = listState.firstVisibleItemIndex +
                (listState.firstVisibleItemScrollOffset / itemHeightPx).roundToInt()
            idx.coerceIn(0, values.lastIndex)
        }
            .distinctUntilChanged()
            .collect { centerIdx ->
                onValueChanged(values[centerIdx])
            }
    }

    val centerIndex by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex +
                (listState.firstVisibleItemScrollOffset / itemHeightPx)
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = snapBehavior,
        contentPadding = PaddingValues(vertical = 88.dp),
        modifier = modifier.height(220.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(count = values.size, key = { values[it] }) { index ->
            val distance = abs(index - centerIndex).coerceIn(0f, 2.5f)
            val scale = 1f - (distance * 0.14f)
            val alpha = (1f - (distance * 0.34f)).coerceIn(0.22f, 1f)
            val isCentered = distance < 0.4f

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .alpha(alpha),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "%02d".format(values[index]),
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 26.sp,
                        fontWeight = if (isCentered) FontWeight.SemiBold else FontWeight.Normal,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (isCentered) colors.textPrimary else colors.textSecondary
                )
            }
        }
    }
}
