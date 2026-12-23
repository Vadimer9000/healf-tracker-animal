package com.petpulse.tracker.feature.medcard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MedicalInformation
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.vitals.BreathingCounterLogic
import com.petpulse.tracker.core.domain.vitals.TemperatureAnalyzer
import com.petpulse.tracker.core.domain.vitals.WeightTrendStatus
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.SymptomLog
import com.petpulse.tracker.core.model.SymptomSeverity
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightUnit
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.GlassToastState
import com.petpulse.tracker.core.ui.components.PetAvatar
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.feature.vitals.VitalSheetType
import com.petpulse.tracker.feature.vitals.breathingStatusBg
import com.petpulse.tracker.feature.vitals.breathingStatusText
import com.petpulse.tracker.feature.vitals.epochMillisToLocalDateTime
import com.petpulse.tracker.feature.vitals.formatDateHeaderRu
import com.petpulse.tracker.feature.vitals.formatSignedDelta
import com.petpulse.tracker.feature.vitals.formatTimeRu
import com.petpulse.tracker.feature.vitals.severityBg
import com.petpulse.tracker.feature.vitals.severityColor
import com.petpulse.tracker.feature.vitals.severityText
import com.petpulse.tracker.feature.vitals.temperatureStatusBg
import com.petpulse.tracker.feature.vitals.temperatureStatusText
import java.io.File
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

@Composable
fun MedcardScreen(
    toastState: GlassToastState,
    onAddPetClick: () -> Unit,
    onOpenVitalSheet: (VitalSheetType, Pet) -> Unit,
    onViewPhoto: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MedcardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    var showPetPicker by remember { mutableStateOf(false) }
    var entryPendingAction by remember { mutableStateOf<TimelineEntry?>(null) }

    val activePet = state.activePet

    Box(modifier = modifier.fillMaxSize()) {
        if (activePet == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 112.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = PetPulseRadii.Sheet
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MedicalInformation,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Медкарта пуста",
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Добавьте питомца, чтобы вести графики веса, температуры, ЧДД во сне и журнал симптомов.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        GlassPrimaryButton(
                            text = "Добавить питомца",
                            leadingIcon = Icons.Rounded.Add,
                            onClick = onAddPetClick
                        )
                    }
                }
            }
        } else {
            val preset = remember(activePet.species) { SpeciesPresets.forSpecies(activePet.species) }
            val accent = colors.accentAt(activePet.accentColorIndex)
            val nowMillis = remember(state.weights, state.temperatures, state.breathings, state.period) {
                System.currentTimeMillis()
            }

            // Group symptoms by LocalDate for chart overlay
            val symptomsByDate = remember(state.symptoms) {
                state.symptoms.groupBy { epochMillisToLocalDateTime(it.recordedAt).toLocalDate() }
            }

            // Build chart data points and stats for current metric + period
            val chartBundle = remember(state.metric, state.period, state.weights, state.temperatures, state.breathings, symptomsByDate, activePet, preset, nowMillis) {
                buildChartBundle(
                    metric = state.metric,
                    state = state,
                    pet = activePet,
                    preset = preset,
                    symptomsByDate = symptomsByDate,
                    nowMillis = nowMillis
                )
            }

            val groupedTimeline = remember(state.timelineEntries) {
                state.timelineEntries.groupBy { epochMillisToLocalDateTime(it.recordedAt).toLocalDate() }
                    .toSortedMap(compareByDescending { it })
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 14.dp,
                    bottom = 120.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header + compact swipeable pet switcher pill
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Медкарта",
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.textPrimary
                        )

                        if (state.pets.isNotEmpty()) {
                            var totalDrag by remember { mutableFloatStateOf(0f) }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(colors.glassSurfaceFallback)
                                    .border(1.dp, accent.tint.copy(alpha = 0.55f), RoundedCornerShape(PetPulseRadii.Pill))
                                    .pointerInput(state.pets.size) {
                                        if (state.pets.size > 1) {
                                            detectHorizontalDragGestures(
                                                onDragStart = { totalDrag = 0f },
                                                onHorizontalDrag = { _, dragAmount ->
                                                    totalDrag += dragAmount
                                                },
                                                onDragEnd = {
                                                    if (totalDrag < -40f) {
                                                        haptics.tick()
                                                        viewModel.cyclePet(forward = true)
                                                    } else if (totalDrag > 40f) {
                                                        haptics.tick()
                                                        viewModel.cyclePet(forward = false)
                                                    }
                                                    totalDrag = 0f
                                                }
                                            )
                                        }
                                    }
                                    .clickable {
                                        if (state.pets.size > 1) {
                                            haptics.tick()
                                            showPetPicker = true
                                        }
                                    }
                                    .padding(start = 5.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                PetAvatar(pet = activePet, size = 28.dp, borderWidth = 1.5.dp)
                                Text(
                                    text = activePet.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (state.pets.size > 1) {
                                    Icon(
                                        imageVector = Icons.Rounded.UnfoldMore,
                                        contentDescription = "Сменить питомца",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Segmented mode toggle: Графики | Таймлайн
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.secondarySurface)
                            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                            .padding(4.dp)
                    ) {
                        MedcardMode.entries.forEach { tabMode ->
                            val isSelected = state.mode == tabMode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(if (isSelected) colors.primary else colors.canvas.copy(alpha = 0f))
                                    .clickable {
                                        haptics.tick()
                                        viewModel.setMode(tabMode)
                                    }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tabMode.labelRu,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) colors.onPrimary else colors.textSecondary
                                )
                            }
                        }
                    }
                }

                if (state.mode == MedcardMode.GRAPHS) {
                    // Metric chips
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VitalsMetric.entries.forEach { item ->
                                val icon = when (item) {
                                    VitalsMetric.WEIGHT -> Icons.Rounded.MonitorWeight
                                    VitalsMetric.TEMPERATURE -> Icons.Rounded.Thermostat
                                    VitalsMetric.BREATHING -> Icons.Rounded.Air
                                }
                                SelectablePillChip(
                                    label = item.labelRu,
                                    selected = state.metric == item,
                                    icon = icon,
                                    onClick = {
                                        haptics.tick()
                                        viewModel.setMetric(item)
                                    }
                                )
                            }
                        }
                    }

                    // Period chips
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChartPeriod.entries.forEach { p ->
                                val isSelected = state.period == p
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(
                                            if (isSelected) colors.honeyBg else colors.secondarySurface
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (isSelected) colors.honey else colors.glassBorder,
                                            shape = RoundedCornerShape(PetPulseRadii.Pill)
                                        )
                                        .clickable {
                                            haptics.tick()
                                            viewModel.setPeriod(p)
                                        }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = p.labelRu,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) colors.honeyText else colors.textSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Weight alert banner when ALERT_DROP or WATCH_DROP
                    val weightAnalysis = state.weightAnalysis
                    if (state.metric == VitalsMetric.WEIGHT && weightAnalysis != null &&
                        (weightAnalysis.status == WeightTrendStatus.ALERT_DROP || weightAnalysis.status == WeightTrendStatus.WATCH_DROP)
                    ) {
                        item {
                            val isAlert = weightAnalysis.status == WeightTrendStatus.ALERT_DROP
                            val bannerColor = if (isAlert) colors.terracotta else colors.honey
                            val bannerBg = if (isAlert) {
                                colors.terracotta.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
                            } else {
                                colors.honeyBg
                            }
                            val bannerText = if (isAlert) colors.terracotta else colors.honeyText
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = PetPulseRadii.Card,
                                tintColor = bannerBg,
                                borderColor = bannerColor.copy(alpha = 0.6f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Warning,
                                        contentDescription = null,
                                        tint = bannerText,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isAlert) "Тревога снижения веса" else "Внимание: снижение веса",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = bannerText
                                        )
                                        Text(
                                            text = "Вес снизился на ${String.format(Locale.US, "%.1f", weightAnalysis.dropFromPeakPercent)}% за ${weightAnalysis.windowDays} дн от пика (${weightAnalysis.windowPeakGrams?.let { WeightFormatter.formatFromGrams(it, activePet.weightUnit) } ?: "—"})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Interactive Chart card
                    item {
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = PetPulseRadii.Sheet
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (chartBundle.points.isEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "Пока нет замеров за выбранный период",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = colors.textSecondary
                                        )
                                        GlassSecondaryButton(
                                            text = chartBundle.addButtonLabel,
                                            leadingIcon = Icons.Rounded.Add,
                                            tintColor = colors.primary,
                                            onClick = { onOpenVitalSheet(chartBundle.sheetType, activePet) }
                                        )
                                    }
                                } else {
                                    InteractiveVitalsChart(
                                        points = chartBundle.points,
                                        accentColor = accent.tint,
                                        unitSuffix = chartBundle.unitSuffix,
                                        valueFormatter = chartBundle.axisFormatter,
                                        normalRange = chartBundle.normalRange
                                    )
                                }
                            }
                        }
                    }

                    // 3 compact stat tiles (Мин / Среднее / Макс)
                    if (chartBundle.points.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                StatTile(
                                    label = "Мин",
                                    value = chartBundle.minLabel,
                                    modifier = Modifier.weight(1f)
                                )
                                StatTile(
                                    label = "Среднее",
                                    value = chartBundle.avgLabel,
                                    modifier = Modifier.weight(1f)
                                )
                                StatTile(
                                    label = "Макс",
                                    value = chartBundle.maxLabel,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        item {
                            GlassPrimaryButton(
                                text = chartBundle.addButtonLabel,
                                leadingIcon = Icons.Rounded.Add,
                                onClick = {
                                    haptics.tick()
                                    onOpenVitalSheet(chartBundle.sheetType, activePet)
                                }
                            )
                        }
                    }
                } else {
                    // TIMELINE MODE
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TimelineFilter.entries.forEach { filter ->
                                SelectablePillChip(
                                    label = filter.labelRu,
                                    selected = state.timelineFilter == filter,
                                    onClick = {
                                        haptics.tick()
                                        viewModel.setTimelineFilter(filter)
                                    }
                                )
                            }
                        }
                    }

                    if (groupedTimeline.isEmpty()) {
                        item {
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = PetPulseRadii.Card
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Записей пока нет",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "Нажмите «+» в нижней панели, чтобы добавить первый замер или симптом.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        groupedTimeline.forEach { (date, entries) ->
                            item(key = "header_${date.toEpochDay()}") {
                                Text(
                                    text = formatDateHeaderRu(date),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textSecondary,
                                    modifier = Modifier.padding(top = 6.dp, start = 2.dp)
                                )
                            }

                            items(
                                items = entries,
                                key = { "${it::class.simpleName}_${it.uuid}" }
                            ) { entry ->
                                TimelineEntryCard(
                                    entry = entry,
                                    pet = activePet,
                                    preset = preset,
                                    onPhotoClick = onViewPhoto,
                                    onLongPress = {
                                        haptics.heavyAction()
                                        entryPendingAction = entry
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pet Switcher Glass Sheet
        GlassBottomSheet(
            visible = showPetPicker,
            onDismiss = { showPetPicker = false }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Выберите питомца",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                state.pets.forEach { pet ->
                    val isCurrent = pet.uuid == activePet?.uuid
                    val pAccent = colors.accentAt(pet.accentColorIndex)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(if (isCurrent) pAccent.badgeBg else colors.secondarySurface)
                            .border(
                                width = 1.dp,
                                color = if (isCurrent) pAccent.tint else colors.glassBorder,
                                shape = RoundedCornerShape(PetPulseRadii.Medium)
                            )
                            .clickable {
                                haptics.tick()
                                viewModel.selectPet(pet.uuid)
                                showPetPicker = false
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PetAvatar(pet = pet, size = 38.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pet.name,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = pet.displaySpecies,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                        if (isCurrent) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = pAccent.tint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Long-press entry action sheet (soft-delete + Undo toast)
        GlassBottomSheet(
            visible = entryPendingAction != null,
            onDismiss = { entryPendingAction = null }
        ) {
            val target = entryPendingAction ?: return@GlassBottomSheet
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Действие с записью",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = when (target) {
                        is TimelineEntry.Weight -> "Замер веса (${activePet?.let { WeightFormatter.formatFromGrams(target.record.weightGrams, it.weightUnit) } ?: ""})"
                        is TimelineEntry.Temperature -> "Температура ${String.format(Locale.US, "%.1f °C", target.record.tempCelsius)}"
                        is TimelineEntry.Breathing -> "ЧДД ${target.record.breathsPerMinute}/мин"
                        is TimelineEntry.Symptom -> "Запись симптома"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassSecondaryButton(
                        text = "Отмена",
                        onClick = { entryPendingAction = null },
                        modifier = Modifier.weight(1f)
                    )
                    GlassPrimaryButton(
                        text = "Удалить",
                        leadingIcon = Icons.Rounded.Delete,
                        containerColor = colors.terracotta,
                        contentColor = colors.onTerracotta,
                        onClick = {
                            haptics.warning()
                            entryPendingAction = null
                            viewModel.softDeleteEntry(target) {
                                toastState.show(
                                    text = "Запись удалена",
                                    actionLabel = "Отменить",
                                    durationMillis = 5000L,
                                    onAction = { viewModel.restoreEntry(target) }
                                )
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private data class ChartBundle(
    val points: List<ChartDataPoint>,
    val unitSuffix: String,
    val axisFormatter: (Float) -> String,
    val normalRange: ClosedFloatingPointRange<Float>?,
    val minLabel: String,
    val avgLabel: String,
    val maxLabel: String,
    val addButtonLabel: String,
    val sheetType: VitalSheetType
)

private fun buildChartBundle(
    metric: VitalsMetric,
    state: MedcardUiState,
    pet: Pet,
    preset: com.petpulse.tracker.core.model.SpeciesPreset,
    symptomsByDate: Map<LocalDate, List<SymptomLog>>,
    nowMillis: Long
): ChartBundle = when (metric) {
    VitalsMetric.WEIGHT -> {
        val list = state.filteredWeights(nowMillis)
        val unit = pet.weightUnit
        val isGrams = unit == WeightUnit.GRAMS
        val pts = list.mapIndexed { idx, rec ->
            val v = WeightFormatter.fromGrams(rec.weightGrams, unit)
            val prev = list.getOrNull(idx - 1)
            val deltaText = prev?.let { p ->
                val d = WeightFormatter.fromGrams(rec.weightGrams - p.weightGrams, unit)
                val pct = if (p.weightGrams > 0f) ((rec.weightGrams - p.weightGrams) / p.weightGrams) * 100f else null
                formatSignedDelta(d, pct, unit.symbolRu, isGrams)
            }
            val date = epochMillisToLocalDateTime(rec.recordedAt).toLocalDate()
            val daySymptoms = symptomsByDate[date].orEmpty()
            ChartDataPoint(
                id = rec.uuid,
                timestampMillis = rec.recordedAt,
                value = v,
                formattedValue = WeightFormatter.formatFromGrams(rec.weightGrams, unit),
                formattedDelta = deltaText,
                deltaIsNegative = prev != null && rec.weightGrams < prev.weightGrams - 0.01f,
                symptomTags = daySymptoms.flatMap { it.tags }.distinct(),
                symptomSeverity = daySymptoms.maxByOrNull { it.severity.ordinal }?.severity
            )
        }
        val values = pts.map { it.value }
        val fmt: (Float) -> String = { v ->
            if (isGrams) "${v.toInt()}" else String.format(Locale.US, "%.2f", v)
        }
        ChartBundle(
            points = pts,
            unitSuffix = unit.symbolRu,
            axisFormatter = fmt,
            normalRange = null,
            minLabel = values.minOrNull()?.let { "${fmt(it)} ${unit.symbolRu}" } ?: "—",
            avgLabel = if (values.isNotEmpty()) "${fmt(values.average().toFloat())} ${unit.symbolRu}" else "—",
            maxLabel = values.maxOrNull()?.let { "${fmt(it)} ${unit.symbolRu}" } ?: "—",
            addButtonLabel = "Записать вес",
            sheetType = VitalSheetType.WEIGHT
        )
    }

    VitalsMetric.TEMPERATURE -> {
        val list = state.filteredTemperatures(nowMillis)
        val pts = list.mapIndexed { idx, rec ->
            val prev = list.getOrNull(idx - 1)
            val deltaText = prev?.let { p ->
                val d = rec.tempCelsius - p.tempCelsius
                val sign = if (d > 0f) "+" else if (d < 0f) "−" else ""
                "$sign${String.format(Locale.US, "%.1f", abs(d))} °C"
            }
            val date = epochMillisToLocalDateTime(rec.recordedAt).toLocalDate()
            val daySymptoms = symptomsByDate[date].orEmpty()
            ChartDataPoint(
                id = rec.uuid,
                timestampMillis = rec.recordedAt,
                value = rec.tempCelsius,
                formattedValue = String.format(Locale.US, "%.1f °C", rec.tempCelsius),
                formattedDelta = deltaText,
                deltaIsNegative = prev != null && rec.tempCelsius > pet.effectiveTempRange.endInclusive,
                symptomTags = daySymptoms.flatMap { it.tags }.distinct(),
                symptomSeverity = daySymptoms.maxByOrNull { it.severity.ordinal }?.severity
            )
        }
        val values = pts.map { it.value }
        val fmt: (Float) -> String = { v -> String.format(Locale.US, "%.1f", v) }
        ChartBundle(
            points = pts,
            unitSuffix = "°C",
            axisFormatter = fmt,
            normalRange = pet.effectiveTempRange,
            minLabel = values.minOrNull()?.let { "${fmt(it)} °C" } ?: "—",
            avgLabel = if (values.isNotEmpty()) "${fmt(values.average().toFloat())} °C" else "—",
            maxLabel = values.maxOrNull()?.let { "${fmt(it)} °C" } ?: "—",
            addButtonLabel = "Замерить температуру",
            sheetType = VitalSheetType.TEMPERATURE
        )
    }

    VitalsMetric.BREATHING -> {
        val list = state.filteredBreathings(nowMillis)
        val pts = list.mapIndexed { idx, rec ->
            val prev = list.getOrNull(idx - 1)
            val deltaText = prev?.let { p ->
                val d = rec.breathsPerMinute - p.breathsPerMinute
                val sign = if (d > 0) "+" else if (d < 0) "−" else ""
                "$sign${abs(d)} /мин"
            }
            val date = epochMillisToLocalDateTime(rec.recordedAt).toLocalDate()
            val daySymptoms = symptomsByDate[date].orEmpty()
            ChartDataPoint(
                id = rec.uuid,
                timestampMillis = rec.recordedAt,
                value = rec.breathsPerMinute.toFloat(),
                formattedValue = "${rec.breathsPerMinute} /мин",
                formattedDelta = deltaText,
                deltaIsNegative = rec.breathsPerMinute > preset.sleepingRrMax,
                symptomTags = daySymptoms.flatMap { it.tags }.distinct(),
                symptomSeverity = daySymptoms.maxByOrNull { it.severity.ordinal }?.severity
            )
        }
        val values = pts.map { it.value }
        val fmt: (Float) -> String = { v -> "${v.toInt()}" }
        ChartBundle(
            points = pts,
            unitSuffix = "/мин",
            axisFormatter = fmt,
            normalRange = preset.sleepingRrMin.toFloat()..preset.sleepingRrMax.toFloat(),
            minLabel = values.minOrNull()?.let { "${fmt(it)}/мин" } ?: "—",
            avgLabel = if (values.isNotEmpty()) "${fmt(values.average().toFloat())}/мин" else "—",
            maxLabel = values.maxOrNull()?.let { "${fmt(it)}/мин" } ?: "—",
            addButtonLabel = "Измерить ЧДД",
            sheetType = VitalSheetType.BREATHING
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    GlassSurface(
        modifier = modifier,
        cornerRadius = PetPulseRadii.Medium
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimelineEntryCard(
    entry: TimelineEntry,
    pet: Pet,
    preset: com.petpulse.tracker.core.model.SpeciesPreset,
    onPhotoClick: (String) -> Unit,
    onLongPress: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val timeText = remember(entry.recordedAt) {
        formatTimeRu(epochMillisToLocalDateTime(entry.recordedAt).toLocalTime())
    }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = {},
                onLongClick = onLongPress
            ),
        cornerRadius = PetPulseRadii.Card
    ) {
        when (entry) {
            is TimelineEntry.Weight -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Small))
                            .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonitorWeight,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = WeightFormatter.formatFromGrams(entry.record.weightGrams, pet.weightUnit),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = colors.textPrimary
                        )
                        Text(
                            text = entry.record.note ?: "Взвешивание",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary
                    )
                }
            }

            is TimelineEntry.Temperature -> {
                val analysis = TemperatureAnalyzer.analyze(
                    tempCelsius = entry.record.tempCelsius,
                    preset = preset,
                    customTempMin = pet.customTempMin,
                    customTempMax = pet.customTempMax
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Small))
                            .background(temperatureStatusBg(analysis.status, colors)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Thermostat,
                            contentDescription = null,
                            tint = temperatureStatusText(analysis.status, colors),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1f °C", entry.record.tempCelsius),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = colors.textPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(temperatureStatusBg(analysis.status, colors))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = analysis.status.labelRu,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = temperatureStatusText(analysis.status, colors)
                                )
                            }
                        }
                        Text(
                            text = buildString {
                                append(entry.record.measurementSite.labelRu)
                                if (!entry.record.note.isNullOrBlank()) {
                                    append(" · ")
                                    append(entry.record.note)
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary
                    )
                }
            }

            is TimelineEntry.Breathing -> {
                val status = BreathingCounterLogic.evaluate(entry.record.breathsPerMinute, preset)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Small))
                            .background(breathingStatusBg(status, colors)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Air,
                            contentDescription = null,
                            tint = breathingStatusText(status, colors),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${entry.record.breathsPerMinute} /мин",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = colors.textPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(breathingStatusBg(status, colors))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = status.labelRu,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = breathingStatusText(status, colors)
                                )
                            }
                        }
                        Text(
                            text = buildString {
                                append(if (entry.record.isSleeping) "Во сне" else "В покое")
                                append(" · ${entry.record.durationSeconds}с (${entry.record.tapCount} вдох.)")
                                if (!entry.record.note.isNullOrBlank()) {
                                    append(" · ")
                                    append(entry.record.note)
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary
                    )
                }
            }

            is TimelineEntry.Symptom -> {
                val sevColor = severityColor(entry.log.severity, colors)
                val sevBg = severityBg(entry.log.severity, colors)
                val sevText = severityText(entry.log.severity, colors)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(PetPulseRadii.Small))
                                .background(sevBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReportProblem,
                                contentDescription = null,
                                tint = sevText,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Симптом",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(sevBg)
                                    .border(1.dp, sevColor.copy(alpha = 0.45f), RoundedCornerShape(PetPulseRadii.Pill))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = entry.log.severity.labelRu,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = sevText
                                )
                            }
                        }
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.textSecondary
                        )
                    }

                    if (entry.log.tags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            entry.log.tags.forEach { tag ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(colors.secondarySurface)
                                        .padding(horizontal = 9.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = tag.labelRu,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (!entry.log.description.isNullOrBlank()) {
                        Text(
                            text = entry.log.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }

                    if (entry.log.photoPaths.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            entry.log.photoPaths.forEach { path ->
                                val file = remember(path) { File(path) }
                                if (file.exists()) {
                                    AsyncImage(
                                        model = file,
                                        contentDescription = "Фото симптома",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(RoundedCornerShape(PetPulseRadii.Small))
                                            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Small))
                                            .clickable { onPhotoClick(path) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
