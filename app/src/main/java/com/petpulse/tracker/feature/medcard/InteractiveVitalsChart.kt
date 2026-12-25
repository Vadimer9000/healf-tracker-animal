package com.petpulse.tracker.feature.medcard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.SymptomSeverity
import com.petpulse.tracker.core.model.SymptomTag
import com.petpulse.tracker.feature.vitals.epochMillisToLocalDateTime
import com.petpulse.tracker.feature.vitals.formatAxisDateRu
import com.petpulse.tracker.feature.vitals.formatDateTimeCompactRu
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Immutable
data class ChartDataPoint(
    val id: String,
    val timestampMillis: Long,
    val value: Float,
    val formattedValue: String,
    val formattedDelta: String? = null,
    val deltaIsNegative: Boolean = false,
    val symptomTags: List<SymptomTag> = emptyList(),
    val symptomSeverity: SymptomSeverity? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InteractiveVitalsChart(
    points: List<ChartDataPoint>,
    accentColor: Color,
    unitSuffix: String,
    valueFormatter: (Float) -> String,
    normalRange: ClosedFloatingPointRange<Float>? = null,
    treatmentStartEvents: List<Pair<Long, String>> = emptyList(),
    preferredSingleStep: Float = 0.5f,
    integerOnly: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val textMeasurer = rememberTextMeasurer()

    if (points.isEmpty()) return

    var selectedIndex by remember(points) { mutableIntStateOf(points.lastIndex) }
    val safeIndex = selectedIndex.coerceIn(0, points.lastIndex)
    val activePoint = points[safeIndex]
    val activeDate = remember(activePoint.timestampMillis) {
        epochMillisToLocalDateTime(activePoint.timestampMillis).toLocalDate()
    }
    val minT = remember(points) { points.first().timestampMillis }
    val maxT = remember(points) { points.last().timestampMillis }
    val minDate = remember(minT) { epochMillisToLocalDateTime(minT).toLocalDate() }

    val visibleTreatmentEvents = remember(treatmentStartEvents, minT, maxT, minDate) {
        treatmentStartEvents.filter { (ts, _) ->
            if (maxT == minT) {
                epochMillisToLocalDateTime(ts).toLocalDate() == minDate
            } else {
                ts in minT..maxT
            }
        }
    }
    val matchingTreatments = remember(visibleTreatmentEvents, activeDate) {
        visibleTreatmentEvents.filter { (ts, _) ->
            epochMillisToLocalDateTime(ts).toLocalDate() == activeDate
        }
    }

    val axisStyle = TextStyle(
        fontSize = 10.sp,
        color = colors.textSecondary,
        fontFeatureSettings = "tnum"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Glass scrubbed readout header
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = PetPulseRadii.Medium,
            tintColor = colors.secondarySurface.copy(alpha = if (colors.isDark) 0.72f else 0.80f),
            borderColor = colors.glassBorder
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = formatDateTimeCompactRu(activePoint.timestampMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        Text(
                            text = activePoint.formattedValue,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.textPrimary
                        )
                    }

                    if (!activePoint.formattedDelta.isNullOrBlank()) {
                        val deltaBg = if (activePoint.deltaIsNegative) {
                            colors.terracotta.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
                        } else {
                            colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
                        }
                        val deltaFg = if (activePoint.deltaIsNegative) colors.terracotta else colors.primary
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(deltaBg)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = activePoint.formattedDelta,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = deltaFg
                            )
                        }
                    }
                }

                if (activePoint.symptomTags.isNotEmpty()) {
                    val isSevere = activePoint.symptomSeverity == SymptomSeverity.SEVERE
                    val dotColor = if (isSevere) colors.terracotta else colors.honey
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        activePoint.symptomTags.take(3).forEach { tag ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(dotColor.copy(alpha = if (colors.isDark) 0.22f else 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                )
                                Text(
                                    text = tag.labelRu,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSevere) colors.terracotta else colors.honeyText
                                )
                            }
                        }
                    }
                }
                if (matchingTreatments.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        matchingTreatments.take(3).forEach { (_, title) ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                                    .border(
                                        0.8.dp,
                                        colors.primary.copy(alpha = 0.45f),
                                        RoundedCornerShape(PetPulseRadii.Pill)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary)
                                )
                                Text(
                                    text = "Курс: $title",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pure Compose Canvas chart with scrubbing gesture
        val gridLineColor = colors.glassBorder.copy(alpha = if (colors.isDark) 0.65f else 0.9f)
        val normalBandColor = colors.primary.copy(alpha = if (colors.isDark) 0.16f else 0.11f)
        val treatmentMarkerColor = colors.primary
        val cursorColor = colors.textSecondary.copy(alpha = 0.55f)
        val severeDotColor = colors.terracotta
        val mildDotColor = colors.honey
        val pointBorderColor = colors.canvas

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .pointerInput(points) {
                        val leftPad = 48.dp.toPx()
                        val rightPad = 14.dp.toPx()
                        fun updateNearest(touchX: Float) {
                            if (points.size <= 1) {
                                if (selectedIndex != 0) {
                                    selectedIndex = 0
                                    haptics.tick()
                                }
                                return
                            }
                            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                            val minT = points.first().timestampMillis
                            val maxT = points.last().timestampMillis
                            val spanT = (maxT - minT).coerceAtLeast(1L)

                            val nearest = points.indices.minByOrNull { idx ->
                                val px = if (maxT == minT) {
                                    leftPad + chartW * (idx.toFloat() / (points.size - 1))
                                } else {
                                    leftPad + chartW * ((points[idx].timestampMillis - minT).toFloat() / spanT)
                                }
                                abs(px - touchX)
                            } ?: return
                            if (nearest != selectedIndex) {
                                selectedIndex = nearest
                                haptics.tick()
                            }
                        }

                        detectTapGestures { offset -> updateNearest(offset.x) }
                    }
                    .pointerInput(points) {
                        val leftPad = 48.dp.toPx()
                        val rightPad = 14.dp.toPx()
                        fun updateNearest(touchX: Float) {
                            if (points.size <= 1) return
                            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                            val minT = points.first().timestampMillis
                            val maxT = points.last().timestampMillis
                            val spanT = (maxT - minT).coerceAtLeast(1L)
                            val nearest = points.indices.minByOrNull { idx ->
                                val px = if (maxT == minT) {
                                    leftPad + chartW * (idx.toFloat() / (points.size - 1))
                                } else {
                                    leftPad + chartW * ((points[idx].timestampMillis - minT).toFloat() / spanT)
                                }
                                abs(px - touchX)
                            } ?: return
                            if (nearest != selectedIndex) {
                                selectedIndex = nearest
                                haptics.tick()
                            }
                        }

                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                updateNearest(change.position.x)
                            }
                        )
                    }
            ) {
                val leftPad = 48.dp.toPx()
                val rightPad = 14.dp.toPx()
                val topPad = 14.dp.toPx()
                val bottomPad = 28.dp.toPx()
                val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                val dataMin = points.minOf { it.value }
                val dataMax = points.maxOf { it.value }
                val rawMin = if (normalRange != null) min(dataMin, normalRange.start) else dataMin
                val rawMax = if (normalRange != null) max(dataMax, normalRange.endInclusive) else dataMax
                val axisScale = ChartAxisMath.computeScale(
                    dataMin = rawMin,
                    dataMax = rawMax,
                    preferredSingleStep = preferredSingleStep,
                    integerOnly = integerOnly
                )
                val yMin = axisScale.min
                val yMax = axisScale.max
                val ySpan = (yMax - yMin).coerceAtLeast(1e-3f)

                fun valueToY(v: Float): Float = topPad + chartH * (1f - (v - yMin) / ySpan)

                val minTime = points.first().timestampMillis
                val maxTime = points.last().timestampMillis
                val spanT = (maxTime - minTime).coerceAtLeast(1L)

                val coords = points.mapIndexed { idx, pt ->
                    val x = when {
                        points.size == 1 -> leftPad + chartW / 2f
                        maxTime == minTime -> leftPad + chartW * (idx.toFloat() / (points.size - 1))
                        else -> leftPad + chartW * ((pt.timestampMillis - minTime).toFloat() / spanT)
                    }
                    Offset(x, valueToY(pt.value))
                }

                // Species normal range band (for temperature, breathing, custom metrics with norms)
                if (normalRange != null) {
                    val bandTop = valueToY(normalRange.endInclusive).coerceIn(topPad, topPad + chartH)
                    val bandBottom = valueToY(normalRange.start).coerceIn(topPad, topPad + chartH)
                    if (bandBottom > bandTop) {
                        drawRect(
                            color = normalBandColor,
                            topLeft = Offset(leftPad, bandTop),
                            size = Size(chartW, bandBottom - bandTop)
                        )
                    }
                }

                // Horizontal grid lines & Y axis labels (3 nice rounded levels)
                axisScale.ticks.forEach { gVal ->
                    val y = valueToY(gVal)
                    drawLine(
                        color = gridLineColor,
                        start = Offset(leftPad, y),
                        end = Offset(leftPad + chartW, y),
                        strokeWidth = 1.dp.toPx()
                    )
                    val labelLayout = textMeasurer.measure(
                        text = valueFormatter(gVal),
                        style = axisStyle
                    )
                    drawText(
                        textLayoutResult = labelLayout,
                        topLeft = Offset(
                            x = (leftPad - labelLayout.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                            y = y - labelLayout.size.height / 2f
                        )
                    )
                }

                // Bottom X axis date labels (first, middle, last)
                val labelIndices = when {
                    points.size == 1 -> listOf(0)
                    points.size == 2 -> listOf(0, 1)
                    else -> listOf(0, points.lastIndex / 2, points.lastIndex)
                }
                labelIndices.forEach { idx ->
                    val dateLabel = formatAxisDateRu(points[idx].timestampMillis)
                    val layout = textMeasurer.measure(dateLabel, style = axisStyle)
                    val x = (coords[idx].x - layout.size.width / 2f)
                        .coerceIn(leftPad, size.width - layout.size.width)
                    drawText(
                        textLayoutResult = layout,
                        topLeft = Offset(x, topPad + chartH + 8.dp.toPx())
                    )
                }

                // Smooth Bezier curve path
                if (coords.size >= 2) {
                    val linePath = Path().apply {
                        moveTo(coords[0].x, coords[0].y)
                        for (i in 1 until coords.size) {
                            val prev = coords[i - 1]
                            val cur = coords[i]
                            val ctrlX = (prev.x + cur.x) / 2f
                            cubicTo(ctrlX, prev.y, ctrlX, cur.y, cur.x, cur.y)
                        }
                    }

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, topPad + chartH)
                        lineTo(coords.first().x, topPad + chartH)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                accentColor.copy(alpha = if (colors.isDark) 0.30f else 0.24f),
                                accentColor.copy(alpha = 0.01f)
                            ),
                            startY = topPad,
                            endY = topPad + chartH
                        )
                    )

                    drawPath(
                        path = linePath,
                        color = accentColor,
                        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Treatment episode start markers (only events actually in visible range)
                if (visibleTreatmentEvents.isNotEmpty()) {
                    val treatmentDash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                    visibleTreatmentEvents.forEach { (eventTs, _) ->
                        val rawX = if (maxTime == minTime) {
                            leftPad + chartW / 2f - 12.dp.toPx()
                        } else {
                            leftPad + chartW * ((eventTs - minTime).toFloat() / spanT)
                        }
                        val markerX = rawX.coerceIn(leftPad + 6.dp.toPx(), leftPad + chartW - 6.dp.toPx())
                        drawLine(
                            color = treatmentMarkerColor.copy(alpha = 0.72f),
                            start = Offset(markerX, topPad + 6.dp.toPx()),
                            end = Offset(markerX, topPad + chartH),
                            strokeWidth = 1.6.dp.toPx(),
                            pathEffect = treatmentDash
                        )
                        // Small top marker badge above chart line so it is never hidden by a point
                        val diamondR = 4.5.dp.toPx()
                        val cy = topPad + 4.dp.toPx()
                        val diamond = Path().apply {
                            moveTo(markerX, cy - diamondR)
                            lineTo(markerX + diamondR, cy)
                            lineTo(markerX, cy + diamondR)
                            lineTo(markerX - diamondR, cy)
                            close()
                        }
                        drawPath(path = diamond, color = pointBorderColor, style = Stroke(width = 2.dp.toPx()))
                        drawPath(path = diamond, color = treatmentMarkerColor)
                    }
                }

                // Vertical scrubbing cursor line
                val activeCoord = coords[safeIndex]
                drawLine(
                    color = cursorColor,
                    start = Offset(activeCoord.x, topPad),
                    end = Offset(activeCoord.x, topPad + chartH),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                )

                // Data points + symptom micro-dots
                coords.forEachIndexed { idx, coord ->
                    val isSelected = idx == safeIndex
                    val pt = points[idx]
                    val radius = if (isSelected) 6.dp.toPx() else 3.6.dp.toPx()

                    drawCircle(
                        color = pointBorderColor,
                        radius = radius + 2.dp.toPx(),
                        center = coord
                    )
                    drawCircle(
                        color = accentColor,
                        radius = radius,
                        center = coord
                    )

                    if (pt.symptomTags.isNotEmpty()) {
                        val markerColor = if (pt.symptomSeverity == SymptomSeverity.SEVERE) {
                            severeDotColor
                        } else {
                            mildDotColor
                        }
                        val markerCenter = Offset(coord.x, (coord.y - radius - 8.dp.toPx()).coerceAtLeast(topPad))
                        drawCircle(
                            color = markerColor,
                            radius = 3.5.dp.toPx(),
                            center = markerCenter
                        )
                    }
                }
            }
        }

        if (normalRange != null || visibleTreatmentEvents.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (normalRange != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 8.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.28f else 0.20f))
                                .border(0.8.dp, colors.primary.copy(alpha = 0.45f), RoundedCornerShape(3.dp))
                        )
                        Text(
                            text = "Норма вида: ${valueFormatter(normalRange.start)}–${valueFormatter(normalRange.endInclusive)} $unitSuffix".trim(),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
                if (visibleTreatmentEvents.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(colors.primary)
                        )
                        Text(
                            text = "Начало курса лечения",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }
    }
}
