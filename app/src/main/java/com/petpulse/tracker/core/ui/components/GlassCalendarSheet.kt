package com.petpulse.tracker.core.ui.components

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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class CalendarMarkerKind {
    VACCINE,
    MEDICATION,
    VISIT
}

private val RussianMonths = listOf(
    "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
    "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
)

private val RussianWeekdaysShort = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

private const val TOTAL_MONTH_PAGES = 1200
private const val CENTER_MONTH_PAGE = TOTAL_MONTH_PAGES / 2

/**
 * Custom month calendar inside a Liquid Glass bottom sheet (Monday-first, HorizontalPager).
 * Replaces system DatePicker completely.
 */
@Composable
fun GlassCalendarSheet(
    visible: Boolean,
    initialDate: LocalDate,
    markers: Map<LocalDate, List<CalendarMarkerKind>> = emptyMap(),
    title: String = "Выберите дату",
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val baseMonth = remember { YearMonth.from(today) }

    var selectedDate by remember(visible, initialDate) { mutableStateOf(initialDate) }

    val initialOffset = remember(initialDate, baseMonth) {
        ChronoUnit.MONTHS.between(baseMonth, YearMonth.from(initialDate)).toInt()
    }
    val pagerState = rememberPagerState(
        initialPage = (CENTER_MONTH_PAGE + initialOffset).coerceIn(0, TOTAL_MONTH_PAGES - 1),
        pageCount = { TOTAL_MONTH_PAGES }
    )

    LaunchedEffect(visible, initialDate) {
        if (visible) {
            selectedDate = initialDate
            val offset = ChronoUnit.MONTHS.between(baseMonth, YearMonth.from(initialDate)).toInt()
            pagerState.scrollToPage((CENTER_MONTH_PAGE + offset).coerceIn(0, TOTAL_MONTH_PAGES - 1))
        }
    }

    val displayedMonth = baseMonth.plusMonths((pagerState.currentPage - CENTER_MONTH_PAGE).toLong())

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

            Spacer(modifier = Modifier.height(12.dp))

            // Month navigation header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.secondarySurface)
                        .clickable {
                            haptics.tick()
                            scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Предыдущий месяц",
                        tint = colors.textPrimary
                    )
                }

                Text(
                    text = "${RussianMonths[displayedMonth.monthValue - 1]} ${displayedMonth.year}",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.secondarySurface)
                        .clickable {
                            haptics.tick()
                            scope.launch {
                                pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(TOTAL_MONTH_PAGES - 1))
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Следующий месяц",
                        tint = colors.textPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Weekday labels (Monday first)
            Row(modifier = Modifier.fillMaxWidth()) {
                RussianWeekdaysShort.forEachIndexed { index, label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (index >= 5) colors.honey else colors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Swipeable month grid
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(276.dp)
            ) { page ->
                val month = baseMonth.plusMonths((page - CENTER_MONTH_PAGE).toLong())
                MonthDaysGrid(
                    yearMonth = month,
                    today = today,
                    selectedDate = selectedDate,
                    markers = markers,
                    onDayClick = { date ->
                        haptics.tick()
                        selectedDate = date
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Legend for colored micro-dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MarkerLegendItem(color = colors.primary, label = "Прививка")
                MarkerLegendItem(color = colors.honey, label = "Лекарство")
                MarkerLegendItem(color = colors.terracotta, label = "Визит")
            }

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(colors.primary)
                    .clickable {
                        haptics.confirm()
                        onConfirm(selectedDate)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Выбрать ${selectedDate.dayOfMonth} ${genitiveMonth(selectedDate.monthValue)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
                    color = colors.onPrimary
                )
            }
        }
    }
}

@Composable
private fun MonthDaysGrid(
    yearMonth: YearMonth,
    today: LocalDate,
    selectedDate: LocalDate,
    markers: Map<LocalDate, List<CalendarMarkerKind>>,
    onDayClick: (LocalDate) -> Unit
) {
    val colors = PetPulseTheme.colors
    val firstDay = yearMonth.atDay(1)
    val leadingEmpty = firstDay.dayOfWeek.value - 1 // Monday = 1 -> 0 empty cells
    val totalDays = yearMonth.lengthOfMonth()
    val cells = leadingEmpty + totalDays
    val rows = ((cells + 6) / 7).coerceAtLeast(5)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (row in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (col in 0 until 7) {
                    val slot = row * 7 + col
                    val dayNumber = slot - leadingEmpty + 1
                    if (dayNumber in 1..totalDays) {
                        val date = yearMonth.atDay(dayNumber)
                        val isSelected = date == selectedDate
                        val isToday = date == today
                        val dayMarkers = markers[date].orEmpty()

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(
                                    if (isSelected) colors.primary else colors.canvas.copy(alpha = 0f)
                                )
                                .then(
                                    if (isToday && !isSelected) {
                                        Modifier.border(
                                            width = 1.2.dp,
                                            color = colors.primary.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(PetPulseRadii.Pill)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onDayClick(date) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = dayNumber.toString(),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = when {
                                    isSelected -> colors.onPrimary
                                    isToday -> colors.primary
                                    else -> colors.textPrimary
                                }
                            )
                            if (dayMarkers.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    dayMarkers.take(3).forEach { kind ->
                                        val dotColor = if (isSelected) {
                                            colors.onPrimary.copy(alpha = 0.9f)
                                        } else {
                                            when (kind) {
                                                CalendarMarkerKind.VACCINE -> colors.primary
                                                CalendarMarkerKind.MEDICATION -> colors.honey
                                                CalendarMarkerKind.VISIT -> colors.terracotta
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(4.5.dp)
                                                .clip(CircleShape)
                                                .background(dotColor)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f).height(42.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkerLegendItem(
    color: androidx.compose.ui.graphics.Color,
    label: String
) {
    val colors = PetPulseTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
    }
}

private fun genitiveMonth(month: Int): String = when (month) {
    1 -> "янв."
    2 -> "фев."
    3 -> "мар."
    4 -> "апр."
    5 -> "мая"
    6 -> "июн."
    7 -> "июл."
    8 -> "авг."
    9 -> "сен."
    10 -> "окт."
    11 -> "ноя."
    12 -> "дек."
    else -> ""
}
