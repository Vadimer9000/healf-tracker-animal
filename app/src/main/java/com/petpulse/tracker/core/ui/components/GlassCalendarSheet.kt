package com.petpulse.tracker.core.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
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
import androidx.compose.ui.draw.alpha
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

private enum class CalendarViewMode {
    DAYS,
    MONTHS,
    YEARS
}

private val RussianMonths = listOf(
    "Январь", "Февраль", "Март", "Апрель", "Май", "Июнь",
    "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"
)

private val RussianMonthsShort = listOf(
    "Янв", "Фев", "Мар", "Апр", "Май", "Июн",
    "Июл", "Авг", "Сен", "Окт", "Ноя", "Дек"
)

private val RussianWeekdaysShort = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

private const val TOTAL_MONTH_PAGES = 1200
private const val CENTER_MONTH_PAGE = TOTAL_MONTH_PAGES / 2

/**
 * Custom month calendar inside a Liquid Glass bottom sheet (Monday-first, HorizontalPager).
 * Supports fast Year and Month grid selection by tapping the header, plus optional maxDate.
 */
@Composable
fun GlassCalendarSheet(
    visible: Boolean,
    initialDate: LocalDate,
    markers: Map<LocalDate, List<CalendarMarkerKind>> = emptyMap(),
    title: String = "Выберите дату",
    maxDate: LocalDate? = null,
    minYear: Int? = null,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val scope = rememberCoroutineScope()
    val today = remember { LocalDate.now() }
    val baseMonth = remember { YearMonth.from(today) }

    val clampedInitial = remember(initialDate, maxDate) {
        if (maxDate != null && initialDate.isAfter(maxDate)) maxDate else initialDate
    }

    var selectedDate by remember(visible, clampedInitial) { mutableStateOf(clampedInitial) }
    var viewMode by remember(visible) { mutableStateOf(CalendarViewMode.DAYS) }

    val yearRangeEnd = remember(maxDate, today) { maxDate?.year ?: (today.year + 10) }
    val yearRangeStart = remember(minYear, today) { minYear ?: (today.year - 50) }
    val selectableYears = remember(yearRangeStart, yearRangeEnd) {
        (yearRangeEnd downTo yearRangeStart).toList()
    }

    val initialOffset = remember(clampedInitial, baseMonth) {
        ChronoUnit.MONTHS.between(baseMonth, YearMonth.from(clampedInitial)).toInt()
    }
    val pagerState = rememberPagerState(
        initialPage = (CENTER_MONTH_PAGE + initialOffset).coerceIn(0, TOTAL_MONTH_PAGES - 1),
        pageCount = { TOTAL_MONTH_PAGES }
    )

    val jumpToMonth: (YearMonth) -> Unit = { target ->
        val safeTarget = if (maxDate != null && target.isAfter(YearMonth.from(maxDate))) {
            YearMonth.from(maxDate)
        } else {
            target
        }
        val offset = ChronoUnit.MONTHS.between(baseMonth, safeTarget).toInt()
        val page = (CENTER_MONTH_PAGE + offset).coerceIn(0, TOTAL_MONTH_PAGES - 1)
        scope.launch { pagerState.scrollToPage(page) }
    }

    LaunchedEffect(visible, clampedInitial) {
        if (visible) {
            selectedDate = clampedInitial
            viewMode = CalendarViewMode.DAYS
            val offset = ChronoUnit.MONTHS.between(baseMonth, YearMonth.from(clampedInitial)).toInt()
            pagerState.scrollToPage((CENTER_MONTH_PAGE + offset).coerceIn(0, TOTAL_MONTH_PAGES - 1))
        }
    }

    val displayedMonth = baseMonth.plusMonths((pagerState.currentPage - CENTER_MONTH_PAGE).toLong())
    val maxMonth = remember(maxDate) { maxDate?.let(YearMonth::from) }
    val canGoNextMonth = maxMonth == null || displayedMonth.isBefore(maxMonth)
    val isCurrentMonth = displayedMonth == baseMonth

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                if (!isCurrentMonth && (maxDate == null || !today.isAfter(maxDate))) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.12f))
                            .clickable {
                                haptics.tick()
                                selectedDate = today
                                viewMode = CalendarViewMode.DAYS
                                jumpToMonth(baseMonth)
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Сегодня",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Navigation header with clickable Month and Year pills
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
                        .alpha(if (viewMode == CalendarViewMode.DAYS) 1f else 0.35f)
                        .clickable(enabled = viewMode == CalendarViewMode.DAYS) {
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

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val monthActive = viewMode == CalendarViewMode.MONTHS
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(
                                if (monthActive) colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
                                else colors.secondarySurface
                            )
                            .border(
                                width = 1.dp,
                                color = if (monthActive) colors.primary else colors.glassBorder,
                                shape = RoundedCornerShape(PetPulseRadii.Pill)
                            )
                            .clickable {
                                haptics.tick()
                                viewMode = if (monthActive) CalendarViewMode.DAYS else CalendarViewMode.MONTHS
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = RussianMonths[displayedMonth.monthValue - 1],
                            style = MaterialTheme.typography.titleMedium,
                            color = if (monthActive) colors.primary else colors.textPrimary
                        )
                        Icon(
                            imageVector = if (monthActive) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Выбрать месяц",
                            tint = if (monthActive) colors.primary else colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    val yearActive = viewMode == CalendarViewMode.YEARS
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(
                                if (yearActive) colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
                                else colors.secondarySurface
                            )
                            .border(
                                width = 1.dp,
                                color = if (yearActive) colors.primary else colors.glassBorder,
                                shape = RoundedCornerShape(PetPulseRadii.Pill)
                            )
                            .clickable {
                                haptics.tick()
                                viewMode = if (yearActive) CalendarViewMode.DAYS else CalendarViewMode.YEARS
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = displayedMonth.year.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = if (yearActive) colors.primary else colors.textPrimary
                        )
                        Icon(
                            imageVector = if (yearActive) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = "Выбрать год",
                            tint = if (yearActive) colors.primary else colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.secondarySurface)
                        .alpha(if (viewMode == CalendarViewMode.DAYS && canGoNextMonth) 1f else 0.35f)
                        .clickable(enabled = viewMode == CalendarViewMode.DAYS && canGoNextMonth) {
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

            AnimatedContent(
                targetState = viewMode,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) },
                label = "calendarViewMode"
            ) { mode ->
                when (mode) {
                    CalendarViewMode.DAYS -> {
                        Column(modifier = Modifier.fillMaxWidth()) {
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
                                    maxDate = maxDate,
                                    markers = markers,
                                    onDayClick = { date ->
                                        haptics.tick()
                                        selectedDate = date
                                    }
                                )
                            }
                        }
                    }

                    CalendarViewMode.MONTHS -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                        ) {
                            items((1..12).toList()) { monthNum ->
                                val candidateMonth = YearMonth.of(displayedMonth.year, monthNum)
                                val disabled = maxMonth != null && candidateMonth.isAfter(maxMonth)
                                val isSelected = displayedMonth.monthValue == monthNum
                                val isThisMonth = candidateMonth == baseMonth

                                Box(
                                    modifier = Modifier
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                        .background(
                                            when {
                                                isSelected -> colors.primary
                                                else -> colors.secondarySurface
                                            }
                                        )
                                        .then(
                                            if (isThisMonth && !isSelected) {
                                                Modifier.border(
                                                    1.2.dp,
                                                    colors.primary.copy(alpha = 0.6f),
                                                    RoundedCornerShape(PetPulseRadii.Medium)
                                                )
                                            } else {
                                                Modifier.border(
                                                    1.dp,
                                                    colors.glassBorder,
                                                    RoundedCornerShape(PetPulseRadii.Medium)
                                                )
                                            }
                                        )
                                        .alpha(if (disabled) 0.35f else 1f)
                                        .clickable(enabled = !disabled) {
                                            haptics.tick()
                                            val targetDay = selectedDate.dayOfMonth.coerceAtMost(candidateMonth.lengthOfMonth())
                                            val updated = candidateMonth.atDay(targetDay)
                                            selectedDate = if (maxDate != null && updated.isAfter(maxDate)) maxDate else updated
                                            jumpToMonth(candidateMonth)
                                            viewMode = CalendarViewMode.DAYS
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = RussianMonthsShort[monthNum - 1],
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = if (isSelected || isThisMonth) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = when {
                                            isSelected -> colors.onPrimary
                                            isThisMonth -> colors.primary
                                            else -> colors.textPrimary
                                        }
                                    )
                                }
                            }
                        }
                    }

                    CalendarViewMode.YEARS -> {
                        val initialYearIndex = selectableYears.indexOf(displayedMonth.year).coerceAtLeast(0)
                        val yearGridState = rememberLazyGridState(
                            initialFirstVisibleItemIndex = (initialYearIndex - 3).coerceAtLeast(0)
                        )
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            state = yearGridState,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                        ) {
                            items(selectableYears, key = { it }) { year ->
                                val isSelected = displayedMonth.year == year
                                val isThisYear = year == today.year

                                Box(
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                        .background(if (isSelected) colors.primary else colors.secondarySurface)
                                        .then(
                                            if (isThisYear && !isSelected) {
                                                Modifier.border(
                                                    1.2.dp,
                                                    colors.primary.copy(alpha = 0.6f),
                                                    RoundedCornerShape(PetPulseRadii.Medium)
                                                )
                                            } else {
                                                Modifier.border(
                                                    1.dp,
                                                    colors.glassBorder,
                                                    RoundedCornerShape(PetPulseRadii.Medium)
                                                )
                                            }
                                        )
                                        .clickable {
                                            haptics.tick()
                                            val candidateMonth = YearMonth.of(year, displayedMonth.monthValue)
                                            val safeMonth = if (maxMonth != null && candidateMonth.isAfter(maxMonth)) maxMonth else candidateMonth
                                            val targetDay = selectedDate.dayOfMonth.coerceAtMost(safeMonth.lengthOfMonth())
                                            val updated = safeMonth.atDay(targetDay)
                                            selectedDate = if (maxDate != null && updated.isAfter(maxDate)) maxDate else updated
                                            jumpToMonth(safeMonth)
                                            viewMode = CalendarViewMode.DAYS
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = year.toString(),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = if (isSelected || isThisYear) FontWeight.SemiBold else FontWeight.Medium,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = when {
                                            isSelected -> colors.onPrimary
                                            isThisYear -> colors.primary
                                            else -> colors.textPrimary
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (markers.isNotEmpty() && viewMode == CalendarViewMode.DAYS) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MarkerLegendItem(color = colors.primary, label = "Прививка")
                    MarkerLegendItem(color = colors.honey, label = "Лекарство")
                    MarkerLegendItem(color = colors.terracotta, label = "Визит")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val confirmDateLabel = buildString {
                append("Выбрать ")
                append(selectedDate.dayOfMonth)
                append(" ")
                append(genitiveMonth(selectedDate.monthValue))
                if (selectedDate.year != today.year) {
                    append(" ")
                    append(selectedDate.year)
                }
            }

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
                    text = confirmDateLabel,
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
    maxDate: LocalDate?,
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
                        val isDisabled = maxDate != null && date.isAfter(maxDate)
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
                                .alpha(if (isDisabled) 0.30f else 1f)
                                .clickable(enabled = !isDisabled) { onDayClick(date) },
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
