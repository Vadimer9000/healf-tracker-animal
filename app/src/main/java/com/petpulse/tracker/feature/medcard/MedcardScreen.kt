package com.petpulse.tracker.feature.medcard

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MedicalInformation
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.care.CareFormatting
import com.petpulse.tracker.core.domain.clinics.DoctorSuggestionHelper
import com.petpulse.tracker.core.domain.vitals.BreathingCounterLogic
import com.petpulse.tracker.core.domain.vitals.TemperatureAnalyzer
import com.petpulse.tracker.core.domain.vitals.WeightTrendStatus
import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.EpisodeStatus
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.SpeciesPreset
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.SymptomLog
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightUnit
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.GlassToastState
import com.petpulse.tracker.core.ui.components.PetAvatar
import com.petpulse.tracker.core.ui.components.PetSegmentedControl
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.core.ui.components.formatThousandsRu
import com.petpulse.tracker.core.ui.components.moduleIcon
import com.petpulse.tracker.feature.vitals.VitalSheetType
import com.petpulse.tracker.feature.vitals.breathingStatusBg
import com.petpulse.tracker.feature.vitals.breathingStatusText
import com.petpulse.tracker.feature.vitals.epochMillisToLocalDateTime
import com.petpulse.tracker.feature.vitals.formatDateHeaderRu
import com.petpulse.tracker.feature.vitals.formatShortDateRu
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
    onOpenAddVisit: (Pet, VetVisit?) -> Unit = { _, _ -> },
    onOpenVisitDetail: (Pet, VetVisit) -> Unit = { _, _ -> },
    onOpenEpisodeInCare: (TreatmentEpisode) -> Unit = {},
    onExportPdfClick: (Pet) -> Unit = {},
    onOpenAiAnalysis: (Pet) -> Unit = {},
    onOpenManageModules: (Pet) -> Unit = {},
    onRequestEntryAction: (TimelineEntry) -> Unit = {},
    onOpenAddCustomMetric: (Pet, CustomMetricDefinition?) -> Unit = { _, _ -> },
    onOpenAddCustomMetricRecord: (Pet, CustomMetricDefinition, Float?) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: MedcardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val context = LocalContext.current
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val dockClearance = navBarBottom + 132.dp

    val activePet = state.activePet

    Box(modifier = modifier.fillMaxSize()) {
        if (activePet == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = dockClearance),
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
            val petAccent = colors.accentAt(activePet.accentColorIndex)
            val nowMillis = remember(
                state.weights,
                state.temperatures,
                state.breathings,
                state.customMetricRecords,
                state.period
            ) {
                System.currentTimeMillis()
            }

            val effectiveMode = state.effectiveMode
            val effectiveMetric = state.effectiveMetric
            val selectedCustomMetric = state.selectedCustomMetric
            val effectiveTimelineFilter = state.effectiveTimelineFilter

            // Group symptoms by LocalDate for chart overlay
            val symptomsByDate = remember(state.symptoms) {
                state.symptoms.groupBy { epochMillisToLocalDateTime(it.recordedAt).toLocalDate() }
            }

            // Build chart data points and stats for current metric (built-in or custom) + period
            val chartBundle = remember(
                effectiveMetric,
                selectedCustomMetric,
                state.period,
                state.weights,
                state.temperatures,
                state.breathings,
                state.customMetricRecords,
                symptomsByDate,
                activePet,
                preset,
                nowMillis
            ) {
                when {
                    selectedCustomMetric != null -> buildCustomChartBundle(
                        metric = selectedCustomMetric,
                        state = state,
                        symptomsByDate = symptomsByDate,
                        nowMillis = nowMillis
                    )
                    effectiveMetric != null -> buildChartBundle(
                        metric = effectiveMetric,
                        state = state,
                        pet = activePet,
                        preset = preset,
                        symptomsByDate = symptomsByDate,
                        nowMillis = nowMillis
                    )
                    else -> null
                }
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
                    bottom = dockClearance
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header: fixed min height matching CareScreen so pet switcher chips never jump
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Медкарта",
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.textPrimary
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(colors.primary.copy(alpha = if (colors.isDark) 0.20f else 0.12f))
                                    .border(
                                        1.dp,
                                        colors.primary.copy(alpha = 0.45f),
                                        RoundedCornerShape(PetPulseRadii.Pill)
                                    )
                                    .clickable {
                                        haptics.tick()
                                        onOpenAiAnalysis(activePet)
                                    }
                                    .padding(horizontal = 11.dp, vertical = 8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "ИИ-анализ",
                                        tint = colors.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "ИИ",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primary
                                    )
                                }
                            }

                            GlassIconButton(
                                icon = Icons.Rounded.PictureAsPdf,
                                contentDescription = "Экспорт PDF",
                                size = 38.dp,
                                tint = colors.primary,
                                onClick = {
                                    haptics.tick()
                                    onExportPdfClick(activePet)
                                }
                            )

                            GlassIconButton(
                                icon = Icons.Rounded.Tune,
                                contentDescription = "Настроить модули",
                                size = 38.dp,
                                tint = colors.textPrimary,
                                onClick = {
                                    haptics.tick()
                                    onOpenManageModules(activePet)
                                }
                            )
                        }
                    }
                }

                // Single horizontal pet switcher strip (matches Care tab; pet color only identifies pet)
                if (state.pets.size > 1) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            state.pets.forEach { pet ->
                                val isSelected = pet.uuid == activePet.uuid
                                val pAccent = colors.accentAt(pet.accentColorIndex)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(if (isSelected) pAccent.badgeBg else colors.secondarySurface)
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(
                                                    width = 1.25.dp,
                                                    color = pAccent.tint,
                                                    shape = RoundedCornerShape(PetPulseRadii.Pill)
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable {
                                            haptics.tick()
                                            viewModel.selectPet(pet.uuid)
                                        }
                                        .padding(start = 5.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    PetAvatar(
                                        pet = pet,
                                        size = 24.dp,
                                        borderWidth = if (isSelected) 1.5.dp else 1.dp
                                    )
                                    Text(
                                        text = pet.name,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) pAccent.badgeText else colors.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Unified segmented mode toggle (only enabled modules)
                item {
                    PetSegmentedControl(
                        items = state.enabledModes,
                        selectedItem = effectiveMode,
                        labelProvider = { it.labelRu },
                        onItemSelected = { tabMode ->
                            haptics.tick()
                            viewModel.setMode(tabMode)
                        }
                    )
                }

                if (effectiveMode == MedcardMode.GRAPHS) {
                    // Metric chips: enabled built-in + enabled custom + "+ Свой" (single plus!) + "Настроить"
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            state.enabledMetrics.forEach { item ->
                                val icon = when (item) {
                                    VitalsMetric.WEIGHT -> Icons.Rounded.MonitorWeight
                                    VitalsMetric.TEMPERATURE -> Icons.Rounded.Thermostat
                                    VitalsMetric.BREATHING -> Icons.Rounded.Air
                                }
                                SelectablePillChip(
                                    label = item.labelRu,
                                    selected = effectiveMetric == item,
                                    icon = icon,
                                    showSelectedBorder = true,
                                    onClick = {
                                        haptics.tick()
                                        viewModel.setMetric(item)
                                    }
                                )
                            }
                            state.enabledCustomMetrics.forEach { custom ->
                                SelectablePillChip(
                                    label = custom.name,
                                    selected = selectedCustomMetric?.uuid == custom.uuid,
                                    icon = Icons.Rounded.Tune,
                                    showSelectedBorder = true,
                                    onClick = {
                                        haptics.tick()
                                        viewModel.selectCustomMetric(custom.uuid)
                                    }
                                )
                            }
                            SelectablePillChip(
                                label = "Свой",
                                selected = false,
                                icon = Icons.Rounded.Add,
                                showSelectedBorder = true,
                                onClick = {
                                    haptics.tick()
                                    onOpenAddCustomMetric(activePet, null)
                                }
                            )
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.secondarySurface)
                                    .border(0.75.dp, colors.glassBorder, CircleShape)
                                    .clickable {
                                        haptics.tick()
                                        onOpenManageModules(activePet)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tune,
                                    contentDescription = "Настроить показатели",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    // Period chips (calm system blue accent instead of pet/honey yellow)
                    item {
                        PetSegmentedControl(
                            items = ChartPeriod.entries,
                            selectedItem = state.period,
                            labelProvider = { it.labelRu },
                            onItemSelected = { p ->
                                haptics.tick()
                                viewModel.setPeriod(p)
                            }
                        )
                    }

                    // Weight alert banner when out of normal range, ALERT_DROP or WATCH_DROP
                    val weightAnalysis = state.weightAnalysis
                    if (effectiveMetric == VitalsMetric.WEIGHT && weightAnalysis != null &&
                        (weightAnalysis.isCriticalAlert || weightAnalysis.status == WeightTrendStatus.WATCH_DROP)
                    ) {
                        item {
                            val isAlert = weightAnalysis.isCriticalAlert
                            val bannerColor = if (isAlert) colors.terracotta else colors.honey
                            val bannerBg = if (isAlert) {
                                colors.terracotta.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
                            } else {
                                colors.honeyBg
                            }
                            val bannerText = if (isAlert) colors.terracotta else colors.honeyText
                            val bannerTitle = when {
                                weightAnalysis.status == WeightTrendStatus.ALERT_DROP -> "Тревога снижения веса"
                                weightAnalysis.isBelowTarget -> "Вес ниже нижней границы"
                                weightAnalysis.isAboveTarget -> "Вес выше верхней границы"
                                else -> "Внимание: снижение веса"
                            }
                            val bannerBody = when {
                                weightAnalysis.isOutOfTargetRange -> {
                                    com.petpulse.tracker.core.domain.vitals.WeightAlertAnalyzer.buildAlertMessage(activePet, weightAnalysis)
                                        ?: "Вес вышел за установленные границы нормы"
                                }
                                else -> "Вес снизился на ${String.format(Locale.US, "%.1f", weightAnalysis.dropFromPeakPercent)}% за ${weightAnalysis.windowDays} дн от пика (${weightAnalysis.windowPeakGrams?.let { WeightFormatter.formatFromGrams(it, activePet.weightUnit) } ?: "—"})"
                            }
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
                                            text = bannerTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = bannerText
                                        )
                                        Text(
                                            text = bannerBody,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Interactive Chart card
                    if (chartBundle == null) {
                        item {
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = PetPulseRadii.Sheet
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Показатели отключены в карточке питомца",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "Включите нужные модули в настройках питомца или добавьте свой показатель.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        GlassSecondaryButton(
                                            text = "Настроить",
                                            leadingIcon = Icons.Rounded.Tune,
                                            onClick = { onOpenManageModules(activePet) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        GlassPrimaryButton(
                                            text = "Свой",
                                            leadingIcon = Icons.Rounded.Add,
                                            onClick = { onOpenAddCustomMetric(activePet, null) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val lastCustomVal = selectedCustomMetric?.let { cm ->
                            state.customMetricRecords.firstOrNull { it.metricUuid == cm.uuid }?.value
                        }
                        val onAddCurrentMetric: () -> Unit = {
                            haptics.tick()
                            if (selectedCustomMetric != null) {
                                onOpenAddCustomMetricRecord(activePet, selectedCustomMetric, lastCustomVal)
                            } else {
                                onOpenVitalSheet(chartBundle.sheetType, activePet)
                            }
                        }

                        if (selectedCustomMetric != null) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = selectedCustomMetric.name,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.textPrimary
                                        )
                                        val normHint = selectedCustomMetric.effectiveNormalRange?.let { r ->
                                            "Норма: ${selectedCustomMetric.formatAxis(r.start)}–${selectedCustomMetric.formatValue(r.endInclusive)}"
                                        } ?: if (selectedCustomMetric.unit.isNotBlank()) "Единица: ${selectedCustomMetric.unit}" else null
                                        if (normHint != null) {
                                            Text(
                                                text = normHint,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary
                                            )
                                        }
                                    }
                                    GlassSecondaryButton(
                                        text = "Изменить",
                                        leadingIcon = Icons.Rounded.Edit,
                                        onClick = {
                                            haptics.tick()
                                            onOpenAddCustomMetric(activePet, selectedCustomMetric)
                                        }
                                    )
                                }
                            }
                        }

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
                                                onClick = onAddCurrentMetric
                                            )
                                        }
                                    } else {
                                        val treatmentMarkers = remember(effectiveMetric, state.treatmentEpisodes) {
                                            if (effectiveMetric == VitalsMetric.WEIGHT || effectiveMetric == VitalsMetric.TEMPERATURE) {
                                                state.treatmentEpisodes.map { it.startedAt to it.title }
                                            } else {
                                                emptyList()
                                            }
                                        }
                                        InteractiveVitalsChart(
                                            points = chartBundle.points,
                                            accentColor = petAccent.tint,
                                            unitSuffix = chartBundle.unitSuffix,
                                            valueFormatter = chartBundle.axisFormatter,
                                            normalRange = chartBundle.normalRange,
                                            treatmentStartEvents = treatmentMarkers,
                                            preferredSingleStep = chartBundle.preferredSingleStep,
                                            integerOnly = chartBundle.integerOnly
                                        )
                                    }
                                }
                            }
                        }

                        // Stats row: only show Min / Avg / Max when there are 2+ measurements
                        if (chartBundle.points.size == 1) {
                            item {
                                GlassSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = PetPulseRadii.Medium
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Добавьте ещё один замер, чтобы увидеть динамику",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textSecondary
                                        )
                                        if (chartBundle.normalRange != null) {
                                            Text(
                                                text = "Норма вида: ${chartBundle.axisFormatter(chartBundle.normalRange.start)}–${chartBundle.axisFormatter(chartBundle.normalRange.endInclusive)} ${chartBundle.unitSuffix}".trim(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.primary
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (chartBundle.points.size >= 2) {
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
                        }

                        if (chartBundle.points.isNotEmpty()) {
                            item {
                                GlassPrimaryButton(
                                    text = chartBundle.addButtonLabel,
                                    leadingIcon = Icons.Rounded.Add,
                                    onClick = onAddCurrentMetric,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                } else if (effectiveMode == MedcardMode.TIMELINE) {
                    // TIMELINE MODE — unified chip style with soft right-edge fade gradient
                    if (state.enabledTimelineFilters.size > 1) {
                        item {
                            val filterScrollState = rememberScrollState()
                            val showRightFade = filterScrollState.canScrollForward
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    .drawWithContent {
                                        drawContent()
                                        if (showRightFade) {
                                            val fadeWidth = 42.dp.toPx()
                                            drawRect(
                                                brush = Brush.horizontalGradient(
                                                    colors = listOf(Color.Black, Color.Transparent),
                                                    startX = size.width - fadeWidth,
                                                    endX = size.width
                                                ),
                                                blendMode = BlendMode.DstIn
                                            )
                                        }
                                    }
                                    .horizontalScroll(filterScrollState)
                                    .padding(end = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.enabledTimelineFilters.forEach { filter ->
                                    SelectablePillChip(
                                        label = filter.labelRu,
                                        selected = effectiveTimelineFilter.key == filter.key,
                                        showSelectedBorder = true,
                                        onClick = {
                                            haptics.tick()
                                            viewModel.setTimelineFilter(filter)
                                        }
                                    )
                                }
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
                                        text = "Нажмите «+» в нижней панели, чтобы добавить первый замер, симптом или визит.",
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
                                    clinicsById = state.clinicsById,
                                    doctorsById = state.doctorsById,
                                    episodeSchedules = if (entry is TimelineEntry.Episode) state.schedulesForEpisode(entry.episode.uuid) else emptyList(),
                                    onPhotoClick = onViewPhoto,
                                    onCardClick = {
                                        when (entry) {
                                            is TimelineEntry.Visit -> {
                                                haptics.tick()
                                                onOpenVisitDetail(activePet, entry.visit)
                                            }
                                            is TimelineEntry.Episode -> {
                                                haptics.tick()
                                                onOpenEpisodeInCare(entry.episode)
                                            }
                                            is TimelineEntry.Weight,
                                            is TimelineEntry.Temperature,
                                            is TimelineEntry.Breathing,
                                            is TimelineEntry.CustomMetric,
                                            is TimelineEntry.Symptom -> {
                                                haptics.tick()
                                                onRequestEntryAction(entry)
                                            }
                                            is TimelineEntry.Preventative,
                                            is TimelineEntry.Food -> {
                                                haptics.tick()
                                                onRequestEntryAction(entry)
                                            }
                                        }
                                    },
                                    onLongPress = {
                                        haptics.heavyAction()
                                        onRequestEntryAction(entry)
                                    }
                                )
                            }
                        }
                    }
                } else {
                    // VISITS MODE — compact cards, search without redundant outer label, tonal + button
                    item {
                        GlassInputField(
                            value = state.visitSearchQuery,
                            onValueChange = viewModel::setVisitSearchQuery,
                            label = "",
                            placeholder = "Поиск: причина, диагноз, клиника, врач…",
                            trailingContent = {
                                if (state.visitSearchQuery.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .clickable { viewModel.setVisitSearchQuery("") },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Очистить поиск",
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .size(18.dp)
                                    )
                                }
                            }
                        )
                    }

                    item {
                        GlassSecondaryButton(
                            text = "Новый приём",
                            leadingIcon = Icons.Rounded.Add,
                            tintColor = colors.primary,
                            height = 42.dp,
                            onClick = {
                                haptics.tick()
                                onOpenAddVisit(activePet, null)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    val visitsList = state.filteredVisits
                    if (visitsList.isEmpty()) {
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
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(colors.secondarySurface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalHospital,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Text(
                                        text = if (state.visitSearchQuery.isBlank()) {
                                            "Приёмов пока нет"
                                        } else {
                                            "Ничего не найдено"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = if (state.visitSearchQuery.isBlank()) {
                                            "Фиксируйте визиты, диагнозы, назначения, фото анализов и PDF-выписки."
                                        } else {
                                            "Попробуйте изменить поисковый запрос."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        items(visitsList, key = { "visit_${it.uuid}" }) { visit ->
                            val linkedEpisode = visit.episodeUuid?.let { state.episodesById[it] }
                            CompactVisitCard(
                                visit = visit,
                                clinicsById = state.clinicsById,
                                doctorsById = state.doctorsById,
                                linkedEpisode = linkedEpisode,
                                onClick = {
                                    haptics.tick()
                                    onOpenVisitDetail(activePet, visit)
                                },
                                onEpisodeClick = { ep ->
                                    haptics.tick()
                                    onOpenEpisodeInCare(ep)
                                }
                            )
                        }
                    }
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
    val preferredSingleStep: Float,
    val integerOnly: Boolean,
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
    preset: SpeciesPreset,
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
            if (isGrams) "${v.toInt()}" else ChartAxisMath.formatClean(v, maxDecimals = 2)
        }
        val singleStep = if (isGrams) {
            val v = values.firstOrNull() ?: 100f
            if (v >= 500f) 50f else 20f
        } else {
            val v = values.firstOrNull() ?: 5f
            if (v >= 5f) 0.5f else 0.2f
        }
        ChartBundle(
            points = pts,
            unitSuffix = unit.symbolRu,
            axisFormatter = fmt,
            normalRange = null,
            preferredSingleStep = singleStep,
            integerOnly = isGrams,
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
                "$sign${ChartAxisMath.formatClean(abs(d), maxDecimals = 1)} °C"
            }
            val date = epochMillisToLocalDateTime(rec.recordedAt).toLocalDate()
            val daySymptoms = symptomsByDate[date].orEmpty()
            ChartDataPoint(
                id = rec.uuid,
                timestampMillis = rec.recordedAt,
                value = rec.tempCelsius,
                formattedValue = "${ChartAxisMath.formatClean(rec.tempCelsius, maxDecimals = 1)} °C",
                formattedDelta = deltaText,
                deltaIsNegative = prev != null && rec.tempCelsius > pet.effectiveTempRange.endInclusive,
                symptomTags = daySymptoms.flatMap { it.tags }.distinct(),
                symptomSeverity = daySymptoms.maxByOrNull { it.severity.ordinal }?.severity
            )
        }
        val values = pts.map { it.value }
        val fmt: (Float) -> String = { v -> ChartAxisMath.formatClean(v, maxDecimals = 1) }
        ChartBundle(
            points = pts,
            unitSuffix = "°C",
            axisFormatter = fmt,
            normalRange = pet.effectiveTempRange,
            preferredSingleStep = 0.5f,
            integerOnly = false,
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
            preferredSingleStep = 5f,
            integerOnly = true,
            minLabel = values.minOrNull()?.let { "${fmt(it)}/мин" } ?: "—",
            avgLabel = if (values.isNotEmpty()) "${fmt(values.average().toFloat())}/мин" else "—",
            maxLabel = values.maxOrNull()?.let { "${fmt(it)}/мин" } ?: "—",
            addButtonLabel = "Измерить ЧДД",
            sheetType = VitalSheetType.BREATHING
        )
    }
}

private fun buildCustomChartBundle(
    metric: CustomMetricDefinition,
    state: MedcardUiState,
    symptomsByDate: Map<LocalDate, List<SymptomLog>>,
    nowMillis: Long
): ChartBundle {
    val list = state.filteredCustomMetricRecords(metric.uuid, nowMillis)
    val pts = list.mapIndexed { idx, rec ->
        val prev = list.getOrNull(idx - 1)
        val deltaText = prev?.let { p ->
            val d = rec.value - p.value
            val sign = if (d > 0f) "+" else if (d < 0f) "−" else ""
            val unitSuffix = if (metric.unit.isNotBlank()) "\u00A0${metric.unit}" else ""
            "$sign${ChartAxisMath.formatClean(abs(d), metric.decimals)}$unitSuffix"
        }
        val date = epochMillisToLocalDateTime(rec.recordedAt).toLocalDate()
        val daySymptoms = symptomsByDate[date].orEmpty()
        ChartDataPoint(
            id = rec.uuid,
            timestampMillis = rec.recordedAt,
            value = rec.value,
            formattedValue = ChartAxisMath.formatClean(rec.value, metric.decimals) +
                if (metric.unit.isNotBlank()) "\u00A0${metric.unit.trim()}" else "",
            formattedDelta = deltaText,
            deltaIsNegative = metric.isOutOfRange(rec.value),
            symptomTags = daySymptoms.flatMap { it.tags }.distinct(),
            symptomSeverity = daySymptoms.maxByOrNull { it.severity.ordinal }?.severity
        )
    }
    val values = pts.map { it.value }
    val cleanFmt: (Float) -> String = { v -> ChartAxisMath.formatClean(v, metric.decimals) }
    val cleanWithUnit: (Float) -> String = { v ->
        cleanFmt(v) + if (metric.unit.isNotBlank()) "\u00A0${metric.unit.trim()}" else ""
    }
    val preferredStep = when (metric.decimals) {
        0 -> {
            val v = values.firstOrNull() ?: 10f
            when {
                v >= 500f -> 50f
                v >= 100f -> 20f
                v >= 20f -> 5f
                else -> 1f
            }
        }
        1 -> 0.5f
        else -> 0.1f
    }
    return ChartBundle(
        points = pts,
        unitSuffix = if (metric.unit.isNotBlank()) "\u00A0${metric.unit}" else "",
        axisFormatter = cleanFmt,
        normalRange = metric.effectiveNormalRange,
        preferredSingleStep = preferredStep,
        integerOnly = metric.decimals == 0,
        minLabel = values.minOrNull()?.let(cleanWithUnit) ?: "—",
        avgLabel = if (values.isNotEmpty()) cleanWithUnit(values.average().toFloat()) else "—",
        maxLabel = values.maxOrNull()?.let(cleanWithUnit) ?: "—",
        addButtonLabel = "Записать",
        sheetType = VitalSheetType.WEIGHT
    )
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
    preset: SpeciesPreset,
    clinicsById: Map<String, VetClinic> = emptyMap(),
    doctorsById: Map<String, VetDoctor> = emptyMap(),
    episodeSchedules: List<MedicationSchedule> = emptyList(),
    onPhotoClick: (String) -> Unit,
    onCardClick: () -> Unit = {},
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
                onClick = onCardClick,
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
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.textSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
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
                                text = "${ChartAxisMath.formatClean(entry.record.tempCelsius, 1)} °C",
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
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.textSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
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
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.textSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            is TimelineEntry.CustomMetric -> {
                val outOfRange = (entry.metric.normalMin != null || entry.metric.normalMax != null) &&
                    entry.metric.isOutOfRange(entry.record.value)
                val badgeBg = if (outOfRange) {
                    colors.terracotta.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
                } else {
                    colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
                }
                val badgeFg = if (outOfRange) colors.terracotta else colors.primary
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
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val formattedVal = ChartAxisMath.formatClean(entry.record.value, entry.metric.decimals) +
                                if (entry.metric.unit.isNotBlank()) "\u00A0${entry.metric.unit.trim()}" else ""
                            Text(
                                text = formattedVal,
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = colors.textPrimary
                            )
                            if (entry.metric.normalMin != null || entry.metric.normalMax != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(badgeBg)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (outOfRange) "Вне нормы" else "Норма",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = badgeFg
                                    )
                                }
                            }
                        }
                        Text(
                            text = buildString {
                                append(entry.metric.name)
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
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.textSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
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
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.textSecondary.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp)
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

            is TimelineEntry.Episode -> {
                val medCount = episodeSchedules.size
                val uniqueTimes = remember(episodeSchedules) {
                    episodeSchedules
                        .flatMap { it.timesOfDayMinutes }
                        .distinct()
                        .sorted()
                        .take(3)
                        .joinToString(", ") { "%02d:%02d".format(it / 60, it % 60) }
                }
                val episodeMeta = remember(medCount, uniqueTimes) {
                    buildList {
                        if (medCount > 0) add(CareFormatting.pluralMedications(medCount))
                        if (uniqueTimes.isNotBlank()) add(uniqueTimes)
                    }.joinToString(" · ")
                }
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
                            imageVector = Icons.Rounded.Medication,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = CareFormatting.withNbspUnits(entry.episode.title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (episodeMeta.isNotBlank()) {
                            Text(
                                text = episodeMeta,
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(
                                    if (entry.episode.status == EpisodeStatus.ACTIVE)
                                        colors.primary.copy(alpha = if (colors.isDark) 0.20f else 0.12f)
                                    else colors.secondarySurface
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = entry.episode.status.labelRu,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (entry.episode.status == EpisodeStatus.ACTIVE) colors.primary else colors.textSecondary
                            )
                        }
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.textSecondary
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.textSecondary.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            is TimelineEntry.Preventative -> {
                val mod = entry.record.type.toPetModule()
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
                            imageVector = moduleIcon(mod),
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = CareFormatting.withNbspUnits(entry.record.title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val prevMeta = listOfNotNull(
                            entry.record.type.labelRu,
                            entry.record.batchNumber?.takeIf { it.isNotBlank() }?.let { "№${CareFormatting.NBSP}${it.removePrefix("№").trim()}" }
                        ).joinToString(" · ")
                        Text(
                            text = prevMeta,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.textSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            is TimelineEntry.Food -> {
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
                            imageVector = Icons.Rounded.Restaurant,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.profile.brandName,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = buildString {
                                append("Рацион")
                                if (!entry.profile.flavorOrType.isNullOrBlank()) {
                                    append(" · ${entry.profile.flavorOrType}")
                                }
                                append(" · ${ChartAxisMath.formatClean(entry.profile.dailyAmount, 1)}${CareFormatting.NBSP}${entry.profile.amountUnit.symbolRu}/дн")
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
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
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.textSecondary.copy(alpha = 0.6f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            is TimelineEntry.Visit -> {
                val visit = entry.visit
                val clinicName = remember(visit, clinicsById) {
                    DoctorSuggestionHelper.resolveVisitClinicName(visit, clinicsById)
                }
                val photoCount = remember(visit.attachmentPaths) {
                    visit.attachmentPaths.count { !it.endsWith(".pdf", ignoreCase = true) }
                }
                val chips = remember(visit.diagnosis, visit.costAmount, photoCount) {
                    buildList {
                        visit.diagnosis?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it.lines().first().take(36)) }
                        visit.costAmount?.let { add("${formatThousandsRu(it)}${CareFormatting.NBSP}₽") }
                        if (photoCount > 0) add(CareFormatting.pluralPhotos(photoCount))
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.Top,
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
                            imageVector = Icons.Rounded.LocalHospital,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = CareFormatting.withNbspUnits(visit.reason),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.textSecondary
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.textSecondary.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (!clinicName.isNullOrBlank()) {
                            Text(
                                text = clinicName,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (chips.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                chips.forEach { badge ->
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                            .background(colors.secondarySurface)
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = badge,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Medium,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactVisitCard(
    visit: VetVisit,
    clinicsById: Map<String, VetClinic>,
    doctorsById: Map<String, VetDoctor>,
    linkedEpisode: TreatmentEpisode?,
    onClick: () -> Unit,
    onEpisodeClick: (TreatmentEpisode) -> Unit
) {
    val colors = PetPulseTheme.colors
    val dt = remember(visit.visitedAt) { epochMillisToLocalDateTime(visit.visitedAt) }
    val dateText = remember(dt) { formatShortDateRu(dt.toLocalDate()) }
    val timeText = remember(dt) { formatTimeRu(dt.toLocalTime()) }
    val clinicName = remember(visit, clinicsById) {
        DoctorSuggestionHelper.resolveVisitClinicName(visit, clinicsById)
    }
    val doctorInfo = remember(visit, doctorsById) {
        DoctorSuggestionHelper.resolveVisitDoctor(visit, doctorsById)
    }
    val subtitleText = remember(dateText, clinicName) {
        listOfNotNull(dateText, clinicName).joinToString(" · ")
    }
    val doctorLine = remember(doctorInfo.shortName, doctorInfo.schedule) {
        listOfNotNull(doctorInfo.shortName, doctorInfo.schedule?.take(28)).joinToString(" · ")
    }
    val photoCount = remember(visit.attachmentPaths) {
        visit.attachmentPaths.count { !it.endsWith(".pdf", ignoreCase = true) }
    }
    val pdfCount = remember(visit.attachmentPaths) {
        visit.attachmentPaths.count { it.endsWith(".pdf", ignoreCase = true) }
    }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        cornerRadius = PetPulseRadii.Card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = CareFormatting.withNbspUnits(visit.reason),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.textSecondary
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = colors.textSecondary.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (doctorLine.isNotBlank()) {
                Text(
                    text = doctorLine,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (visit.costAmount != null || photoCount > 0 || pdfCount > 0 || linkedEpisode != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    visit.costAmount?.let {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(colors.secondarySurface)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "${formatThousandsRu(it)}${CareFormatting.NBSP}₽",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = colors.textPrimary
                            )
                        }
                    }
                    if (photoCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(colors.secondarySurface)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = CareFormatting.pluralPhotos(photoCount),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.textSecondary
                            )
                        }
                    }
                    if (pdfCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(colors.secondarySurface)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "${pdfCount}${CareFormatting.NBSP}PDF",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = colors.textSecondary
                            )
                        }
                    }
                    if (linkedEpisode != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.11f))
                                .clickable { onEpisodeClick(linkedEpisode) }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = linkedEpisode.title,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun openPdfWithFileProvider(
    context: Context,
    path: String,
    toastState: GlassToastState
) {
    val file = File(path)
    if (!file.exists()) {
        toastState.show("Файл PDF не найден")
        return
    }
    try {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        toastState.show("Не установлено приложение для просмотра PDF")
    } catch (_: Throwable) {
        toastState.show("Не удалось открыть PDF-файл")
    }
}
