package com.petpulse.tracker.feature.vitals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseColors
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.vitals.BreathingStatus
import com.petpulse.tracker.core.domain.vitals.TemperatureStatus
import com.petpulse.tracker.core.domain.vitals.WeightTrendStatus
import com.petpulse.tracker.core.model.SymptomSeverity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlin.math.abs

enum class VitalSheetType {
    WEIGHT,
    TEMPERATURE,
    BREATHING,
    SYMPTOM
}

private val GenitiveMonthsRu = listOf(
    "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря"
)

private val ShortMonthsRu = listOf(
    "янв", "фев", "мар", "апр", "мая", "июн",
    "июл", "авг", "сен", "окт", "ноя", "дек"
)

fun epochMillisToLocalDateTime(epochMillis: Long): LocalDateTime =
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()

fun localDateTimeToEpochMillis(dateTime: LocalDateTime): Long =
    dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

fun formatDateHeaderRu(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Сегодня"
    today.minusDays(1) -> "Вчера"
    else -> {
        val month = GenitiveMonthsRu.getOrElse(date.monthValue - 1) { "" }
        if (date.year == today.year) {
            "${date.dayOfMonth} $month"
        } else {
            "${date.dayOfMonth} $month ${date.year}"
        }
    }
}

fun formatShortDateRu(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Сегодня"
    today.minusDays(1) -> "Вчера"
    else -> {
        val base = "${date.dayOfMonth} ${ShortMonthsRu.getOrElse(date.monthValue - 1) { "" }}"
        if (date.year != today.year) "$base ${date.year}" else base
    }
}

fun formatAxisDateRu(epochMillis: Long): String {
    val dt = epochMillisToLocalDateTime(epochMillis)
    return "%02d.%02d".format(dt.dayOfMonth, dt.monthValue)
}

fun formatTimeRu(time: LocalTime): String = "%02d:%02d".format(time.hour, time.minute)

fun formatDateTimeCompactRu(epochMillis: Long): String {
    val dt = epochMillisToLocalDateTime(epochMillis)
    return "${formatShortDateRu(dt.toLocalDate())}, ${formatTimeRu(dt.toLocalTime())}"
}

fun formatSignedDelta(deltaValue: Float, deltaPercent: Float?, unitSymbol: String, isGrams: Boolean): String {
    val sign = if (deltaValue > 0f) "+" else if (deltaValue < 0f) "−" else ""
    val absVal = abs(deltaValue)
    val valueStr = if (isGrams) {
        "${absVal.toInt()} $unitSymbol"
    } else {
        String.format(Locale.US, "%.2f %s", absVal, unitSymbol)
    }
    return if (deltaPercent != null) {
        val pSign = if (deltaPercent > 0f) "+" else if (deltaPercent < 0f) "−" else ""
        "$sign$valueStr ($pSign${String.format(Locale.US, "%.1f", abs(deltaPercent))}%)"
    } else {
        "$sign$valueStr"
    }
}

fun weightStatusColor(status: WeightTrendStatus, colors: PetPulseColors): Color = when (status) {
    WeightTrendStatus.ALERT_DROP, WeightTrendStatus.BELOW_RANGE, WeightTrendStatus.ABOVE_RANGE -> colors.terracotta
    WeightTrendStatus.WATCH_DROP -> colors.honey
    WeightTrendStatus.GAINING, WeightTrendStatus.STABLE -> colors.primary
    WeightTrendStatus.SINGLE, WeightTrendStatus.NO_DATA -> colors.textSecondary
}

fun weightStatusBg(status: WeightTrendStatus, colors: PetPulseColors): Color = when (status) {
    WeightTrendStatus.ALERT_DROP, WeightTrendStatus.BELOW_RANGE, WeightTrendStatus.ABOVE_RANGE -> colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
    WeightTrendStatus.WATCH_DROP -> colors.honeyBg
    WeightTrendStatus.GAINING, WeightTrendStatus.STABLE -> colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
    WeightTrendStatus.SINGLE, WeightTrendStatus.NO_DATA -> colors.secondarySurface
}

fun weightStatusText(status: WeightTrendStatus, colors: PetPulseColors): Color = when (status) {
    WeightTrendStatus.ALERT_DROP, WeightTrendStatus.BELOW_RANGE, WeightTrendStatus.ABOVE_RANGE -> colors.terracotta
    WeightTrendStatus.WATCH_DROP -> colors.honeyText
    WeightTrendStatus.GAINING, WeightTrendStatus.STABLE -> colors.primary
    WeightTrendStatus.SINGLE, WeightTrendStatus.NO_DATA -> colors.textSecondary
}

fun temperatureStatusColor(status: TemperatureStatus, colors: PetPulseColors): Color = when (status) {
    TemperatureStatus.NORMAL -> colors.primary
    TemperatureStatus.BELOW_NORMAL, TemperatureStatus.ELEVATED -> colors.honey
    TemperatureStatus.HYPOTHERMIA, TemperatureStatus.FEVER -> colors.terracotta
}

fun temperatureStatusBg(status: TemperatureStatus, colors: PetPulseColors): Color = when (status) {
    TemperatureStatus.NORMAL -> colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
    TemperatureStatus.BELOW_NORMAL, TemperatureStatus.ELEVATED -> colors.honeyBg
    TemperatureStatus.HYPOTHERMIA, TemperatureStatus.FEVER -> colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
}

fun temperatureStatusText(status: TemperatureStatus, colors: PetPulseColors): Color = when (status) {
    TemperatureStatus.NORMAL -> colors.primary
    TemperatureStatus.BELOW_NORMAL, TemperatureStatus.ELEVATED -> colors.honeyText
    TemperatureStatus.HYPOTHERMIA, TemperatureStatus.FEVER -> colors.terracotta
}

fun breathingStatusColor(status: BreathingStatus, colors: PetPulseColors): Color = when (status) {
    BreathingStatus.NORMAL -> colors.primary
    BreathingStatus.LOW, BreathingStatus.ELEVATED -> colors.honey
    BreathingStatus.HIGH -> colors.terracotta
}

fun breathingStatusBg(status: BreathingStatus, colors: PetPulseColors): Color = when (status) {
    BreathingStatus.NORMAL -> colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
    BreathingStatus.LOW, BreathingStatus.ELEVATED -> colors.honeyBg
    BreathingStatus.HIGH -> colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
}

fun breathingStatusText(status: BreathingStatus, colors: PetPulseColors): Color = when (status) {
    BreathingStatus.NORMAL -> colors.primary
    BreathingStatus.LOW, BreathingStatus.ELEVATED -> colors.honeyText
    BreathingStatus.HIGH -> colors.terracotta
}

fun severityColor(severity: SymptomSeverity, colors: PetPulseColors): Color = when (severity) {
    SymptomSeverity.MILD -> colors.primary
    SymptomSeverity.MODERATE -> colors.honey
    SymptomSeverity.SEVERE -> colors.terracotta
}

fun severityBg(severity: SymptomSeverity, colors: PetPulseColors): Color = when (severity) {
    SymptomSeverity.MILD -> colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
    SymptomSeverity.MODERATE -> colors.honeyBg
    SymptomSeverity.SEVERE -> colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
}

fun severityText(severity: SymptomSeverity, colors: PetPulseColors): Color = when (severity) {
    SymptomSeverity.MILD -> colors.primary
    SymptomSeverity.MODERATE -> colors.honeyText
    SymptomSeverity.SEVERE -> colors.terracotta
}

@Composable
fun DateTimeChipRow(
    date: LocalDate,
    time: LocalTime,
    isNow: Boolean,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                .background(colors.secondarySurface)
                .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                .clickable {
                    haptics.tick()
                    onDateClick()
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = "Дата",
                tint = colors.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isNow) "Сейчас · ${formatShortDateRu(date)}" else formatShortDateRu(date),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                .background(colors.secondarySurface)
                .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                .clickable {
                    haptics.tick()
                    onTimeClick()
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = "Время",
                tint = colors.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = formatTimeRu(time),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = colors.textPrimary
            )
        }
    }
}
