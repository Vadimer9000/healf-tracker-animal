package com.petpulse.tracker.feature.pet

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.vitals.WeightAnalysisResult
import com.petpulse.tracker.core.domain.vitals.WeightTrendStatus
import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.CustomMetricRecord
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetAgeFormatter
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightUnit
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.HeaderNewButton
import com.petpulse.tracker.core.ui.components.PetAvatar
import com.petpulse.tracker.core.ui.components.RulerPickerLogic
import com.petpulse.tracker.core.ui.components.RulerZone
import com.petpulse.tracker.core.ui.components.moduleIcon
import com.petpulse.tracker.feature.vitals.VitalSheetType
import com.petpulse.tracker.feature.vitals.formatSignedDelta
import com.petpulse.tracker.feature.vitals.weightStatusBg
import com.petpulse.tracker.feature.vitals.weightStatusText
import kotlinx.coroutines.flow.distinctUntilChanged
import java.util.Locale

@Composable
fun PetProfileScreen(
    pets: List<Pet>,
    selectedPetUuid: String?,
    weightAnalysesByPet: Map<String, WeightAnalysisResult> = emptyMap(),
    customMetricsByPet: Map<String, List<CustomMetricDefinition>> = emptyMap(),
    latestCustomRecordsByMetric: Map<String, CustomMetricRecord> = emptyMap(),
    onPetSwiped: (Pet) -> Unit,
    onAddPetClick: () -> Unit,
    onEditPetClick: (Pet) -> Unit,
    onOpenEmergencyCard: (Pet) -> Unit,
    onOpenVitalSheet: (VitalSheetType, Pet) -> Unit = { _, _ -> },
    onOpenCareModule: (PetModule, Pet) -> Unit = { _, _ -> },
    onAddCustomMetricClick: (Pet, CustomMetricDefinition?) -> Unit = { _, _ -> },
    onRecordCustomMetricClick: (Pet, CustomMetricDefinition, Float?) -> Unit = { _, _, _ -> },
    onExportPdfClick: (Pet) -> Unit = {},
    onOpenAiAnalysis: (Pet) -> Unit = {},
    onOpenAiChat: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors

    if (pets.isEmpty()) {
        Box(
            modifier = modifier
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
                            .size(78.dp)
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Pets,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = "Познакомимся с питомцем?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Кошки, собаки, крысы, морские свинки, попугаи или свой вид — для каждого свой набор норм и пастельный цвет.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    GlassPrimaryButton(
                        text = "Добавить питомца",
                        leadingIcon = Icons.Rounded.Add,
                        onClick = onAddPetClick
                    )
                }
            }
        }
        return
    }

    val targetIndex = remember(pets, selectedPetUuid) {
        pets.indexOfFirst { it.uuid == selectedPetUuid }.coerceAtLeast(0)
    }
    val pagerState = rememberPagerState(
        initialPage = targetIndex,
        pageCount = { pets.size }
    )

    // Keep pager aligned if selectedPetUuid changed externally (e.g. from Today tab or after saving a new pet)
    LaunchedEffect(targetIndex, pets.size) {
        if (pagerState.currentPage != targetIndex && targetIndex in pets.indices) {
            pagerState.animateScrollToPage(targetIndex)
        }
    }

    // Notify parent when user swipes to another pet
    LaunchedEffect(pagerState, pets) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                pets.getOrNull(page)?.let(onPetSwiped)
            }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Header + compact page indicator + quick Add Pet button
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(top = 14.dp, bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Питомец",
                    style = MaterialTheme.typography.displaySmall,
                    color = colors.textPrimary
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        icon = Icons.Rounded.AutoAwesome,
                        contentDescription = "ИИ-чат",
                        tint = colors.primary,
                        onClick = onOpenAiChat
                    )

                    HeaderNewButton(
                        text = "Новый",
                        icon = Icons.Rounded.Add,
                        onClick = onAddPetClick
                    )
                }
            }

            if (pets.size > 1) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pets.forEachIndexed { idx, pet ->
                        val isActive = idx == pagerState.currentPage
                        val accent = colors.accentAt(pet.accentColorIndex)
                        val width by animateDpAsState(
                            targetValue = if (isActive) 22.dp else 7.dp,
                            animationSpec = spring(),
                            label = "pagerDot_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(7.dp)
                                .width(width)
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(
                                    if (isActive) accent.tint else colors.textSecondary.copy(alpha = 0.28f)
                                )
                        )
                    }
                }
            }
        }

        // Full-content HorizontalPager so user can swipe anywhere on the screen
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            val pet = pets.getOrNull(page) ?: return@HorizontalPager
            SinglePetPage(
                pet = pet,
                weightAnalysis = weightAnalysesByPet[pet.uuid],
                customMetrics = customMetricsByPet[pet.uuid].orEmpty(),
                latestCustomRecordsByMetric = latestCustomRecordsByMetric,
                onEditClick = { onEditPetClick(pet) },
                onEmergencyClick = { onOpenEmergencyCard(pet) },
                onOpenVitalSheet = { sheetType -> onOpenVitalSheet(sheetType, pet) },
                onOpenCareModule = { module -> onOpenCareModule(module, pet) },
                onAddCustomMetric = { editing -> onAddCustomMetricClick(pet, editing) },
                onRecordCustomMetric = { def, lastVal -> onRecordCustomMetricClick(pet, def, lastVal) },
                onExportPdfClick = { onExportPdfClick(pet) },
                onOpenAiAnalysis = { onOpenAiAnalysis(pet) }
            )
        }
    }
}

@Composable
private fun SinglePetPage(
    pet: Pet,
    weightAnalysis: WeightAnalysisResult?,
    customMetrics: List<CustomMetricDefinition>,
    latestCustomRecordsByMetric: Map<String, CustomMetricRecord>,
    onEditClick: () -> Unit,
    onEmergencyClick: () -> Unit,
    onOpenVitalSheet: (VitalSheetType) -> Unit,
    onOpenCareModule: (PetModule) -> Unit,
    onAddCustomMetric: (CustomMetricDefinition?) -> Unit,
    onRecordCustomMetric: (CustomMetricDefinition, Float?) -> Unit,
    onExportPdfClick: () -> Unit,
    onOpenAiAnalysis: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val density = LocalDensity.current
    val accent = colors.accentAt(pet.accentColorIndex)
    val preset = remember(pet.species) { SpeciesPresets.forSpecies(pet.species) }
    val scrollState = rememberScrollState()

    val pullThresholdPx = with(density) { 84.dp.toPx() }
    var pullDistancePx by remember { mutableFloatStateOf(0f) }
    var thresholdReached by remember { mutableStateOf(false) }
    val latestOnEmergencyClick by rememberUpdatedState(onEmergencyClick)

    val nestedScrollConnection = remember(pullThresholdPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pullDistancePx > 0f && available.y < 0f) {
                    val consumed = available.y.coerceAtLeast(-pullDistancePx)
                    pullDistancePx += consumed
                    if (pullDistancePx < pullThresholdPx) {
                        thresholdReached = false
                    }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && scrollState.value == 0) {
                    pullDistancePx = (pullDistancePx + available.y * 0.55f).coerceAtMost(pullThresholdPx * 1.35f)
                    if (pullDistancePx >= pullThresholdPx && !thresholdReached) {
                        thresholdReached = true
                        haptics.confirm()
                    }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullDistancePx >= pullThresholdPx) {
                    latestOnEmergencyClick()
                }
                pullDistancePx = 0f
                thresholdReached = false
                return Velocity.Zero
            }
        }
    }

    val pullProgress = (pullDistancePx / pullThresholdPx).coerceIn(0f, 1f)
    val ageText = remember(pet.birthDateEpochDay, pet.isBirthDateApproximate) {
        PetAgeFormatter.format(pet.birthDateEpochDay, pet.isBirthDateApproximate)
    }

    val tempZone = remember(pet.latestTempCelsius, pet.effectiveTempRange) {
        pet.latestTempCelsius?.let { temp ->
            val margin = RulerPickerLogic.defaultCautionMargin(pet.effectiveTempRange, 0.1f)
            RulerPickerLogic.classifyZone(temp, pet.effectiveTempRange, margin)
        }
    }
    val tempDotColor = when (tempZone) {
        RulerZone.NORMAL -> colors.primary
        RulerZone.CAUTION -> colors.honey
        RulerZone.ALERT -> colors.terracotta
        null -> colors.textSecondary.copy(alpha = 0.45f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(nestedScrollConnection)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp)
                .padding(bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Pull-down progress indicator for VetEmergencyCardSheet
            if (pullProgress > 0.04f) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = PetPulseRadii.Medium,
                    borderColor = if (thresholdReached) colors.terracotta else colors.glassBorder
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (thresholdReached) {
                                "Отпустите, чтобы открыть карту для врача"
                            } else {
                                "Потяните ниже — карта для врача"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (thresholdReached) colors.terracotta else colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { pullProgress },
                            color = if (thresholdReached) colors.terracotta else colors.primary,
                            trackColor = colors.secondarySurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        )
                    }
                }
            }

            // Main Live Pet Card
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = PetPulseRadii.Sheet,
                borderColor = accent.tint.copy(alpha = if (colors.isDark) 0.42f else 0.50f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PetAvatar(
                            pet = pet,
                            size = 82.dp,
                            borderWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = pet.name,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                GlassIconButton(
                                    icon = Icons.Rounded.Edit,
                                    contentDescription = "Изменить профиль",
                                    size = 34.dp,
                                    onClick = {
                                        haptics.tick()
                                        onEditClick()
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(accent.badgeBg)
                                    .padding(horizontal = 10.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = buildString {
                                        append(pet.displaySpecies)
                                        if (!pet.breed.isNullOrBlank()) {
                                            append(" · ")
                                            append(pet.breed)
                                        }
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = accent.badgeText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "$ageText · ${pet.sex.labelRu}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                            Text(
                                text = pet.neuteredStatusRu,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }

                    val showWeightTile = PetModule.WEIGHT in pet.enabledModules
                    val showTempTile = PetModule.TEMPERATURE in pet.enabledModules
                    if (showWeightTile || showTempTile) {
                        Spacer(modifier = Modifier.height(16.dp))

                        // Weight & Temperature vitals (only shown if enabled in modules)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (showWeightTile) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                        .background(colors.secondarySurface)
                                        .clickable {
                                            haptics.tick()
                                            onOpenVitalSheet(VitalSheetType.WEIGHT)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = "Текущий вес",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = pet.formattedLatestWeight ?: "—",
                                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                            color = colors.textPrimary
                                        )
                                        val wStatus = weightAnalysis?.status
                                        val deltaG = weightAnalysis?.deltaGrams
                                        if (wStatus == WeightTrendStatus.ALERT_DROP ||
                                            wStatus == WeightTrendStatus.BELOW_RANGE ||
                                            wStatus == WeightTrendStatus.ABOVE_RANGE
                                        ) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            val badgeLabel = when (wStatus) {
                                                WeightTrendStatus.ALERT_DROP -> "−${String.format(Locale.US, "%.1f", weightAnalysis.dropFromPeakPercent)}% тревога"
                                                WeightTrendStatus.BELOW_RANGE -> "Ниже нормы"
                                                else -> "Выше нормы"
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                                    .background(weightStatusBg(wStatus, colors))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = badgeLabel,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = weightStatusText(wStatus, colors),
                                                    maxLines = 1
                                                )
                                            }
                                        } else if (deltaG != null && wStatus != null) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                                    .background(weightStatusBg(wStatus, colors))
                                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = formatSignedDelta(
                                                        deltaValue = WeightFormatter.fromGrams(deltaG, pet.weightUnit),
                                                        deltaPercent = weightAnalysis.deltaPercent,
                                                        unitSymbol = pet.weightUnit.symbolRu,
                                                        isGrams = pet.weightUnit == WeightUnit.GRAMS
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = weightStatusText(wStatus, colors),
                                                    maxLines = 1
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = "Порог: −${String.format(Locale.US, "%.0f", pet.effectiveWeightDropPercent)}%\u00A0/ ${preset.weightDropWindowDays}\u00A0дн.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            if (showTempTile) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                        .background(colors.secondarySurface)
                                        .clickable {
                                            haptics.tick()
                                            onOpenVitalSheet(VitalSheetType.TEMPERATURE)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Column {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(tempDotColor)
                                            )
                                            Text(
                                                text = "Температура",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = pet.formattedLatestTemp ?: "—",
                                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "Норма: ${String.format(Locale.US, "%.1f", pet.effectiveTempRange.start)}–${String.format(Locale.US, "%.1f", pet.effectiveTempRange.endInclusive)}\u00A0°C",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Calm neutral-tonal button & swipe hint to open Vet Emergency Card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.secondarySurface)
                            .clickable {
                                haptics.tick()
                                onEmergencyClick()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Карта для врача · или потяните вниз",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Custom metrics section + add button (only enabled metrics match Medcard -> Graphs)
            val enabledCustomMetrics = remember(customMetrics) { customMetrics.filter { it.isEnabled } }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (enabledCustomMetrics.isEmpty()) "Свои показатели" else "Свои показатели (${enabledCustomMetrics.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    HeaderNewButton(
                        text = "Добавить",
                        icon = Icons.Rounded.Add,
                        onClick = {
                            haptics.tick()
                            onAddCustomMetric(null)
                        }
                    )
                }

                if (enabledCustomMetrics.isNotEmpty()) {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PetPulseRadii.Card
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            enabledCustomMetrics.forEachIndexed { idx, def ->
                                val latest = latestCustomRecordsByMetric[def.uuid]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptics.tick()
                                            onRecordCustomMetric(def, latest?.value)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(PetPulseRadii.Small))
                                            .background(colors.secondarySurface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = def.name,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            color = colors.textPrimary
                                        )
                                        val sub = def.effectiveNormalRange?.let { r ->
                                            "Норма: ${def.formatAxis(r.start)}–${def.formatValue(r.endInclusive)}"
                                        } ?: if (def.unit.isNotBlank()) "Единица: ${def.unit}" else "Нажмите, чтобы записать"
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                    if (latest != null) {
                                        Text(
                                            text = def.formatValue(latest.value),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = if ((def.normalMin != null || def.normalMax != null) && def.isOutOfRange(latest.value)) {
                                                colors.terracotta
                                            } else {
                                                colors.primary
                                            }
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Редактировать показатель",
                                        tint = colors.textSecondary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable {
                                                haptics.tick()
                                                onAddCustomMetric(def)
                                            }
                                    )
                                }
                                if (idx < enabledCustomMetrics.lastIndex) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp)
                                            .height(1.dp)
                                            .background(colors.glassBorder)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Species modules grouped logically (eliminates 9th orphan card)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Подключённые модули (${pet.enabledModules.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )

                val onModuleClick: (PetModule) -> Unit = { module ->
                    val linkedSheet = when (module) {
                        PetModule.WEIGHT -> VitalSheetType.WEIGHT
                        PetModule.TEMPERATURE -> VitalSheetType.TEMPERATURE
                        PetModule.BREATHING_RR -> VitalSheetType.BREATHING
                        PetModule.SYMPTOMS -> VitalSheetType.SYMPTOM
                        else -> null
                    }
                    when {
                        linkedSheet != null -> {
                            haptics.tick()
                            onOpenVitalSheet(linkedSheet)
                        }
                        module in setOf(
                            PetModule.MEDICATIONS,
                            PetModule.VACCINATIONS,
                            PetModule.ANTIPARASITIC,
                            PetModule.FOOD,
                            PetModule.VITAMIN_C,
                            PetModule.CAGE_CLEANING,
                            PetModule.TEETH_CLAWS_BEAK,
                            PetModule.MOLTING_DROPPINGS,
                            PetModule.VET_VISITS
                        ) -> {
                            haptics.tick()
                            onOpenCareModule(module)
                        }
                    }
                }

                val vitalsGroup = pet.enabledModules.filter {
                    it in setOf(PetModule.WEIGHT, PetModule.TEMPERATURE, PetModule.BREATHING_RR, PetModule.SYMPTOMS)
                }
                val careGroup = pet.enabledModules.filter {
                    it in setOf(
                        PetModule.MEDICATIONS,
                        PetModule.VACCINATIONS,
                        PetModule.ANTIPARASITIC,
                        PetModule.FOOD,
                        PetModule.VITAMIN_C,
                        PetModule.CAGE_CLEANING,
                        PetModule.TEETH_CLAWS_BEAK,
                        PetModule.MOLTING_DROPPINGS
                    )
                }
                val visitsGroup = pet.enabledModules.filter { it == PetModule.VET_VISITS }
                val groups = listOf(
                    "Показатели" to vitalsGroup,
                    "Уход и питание" to careGroup,
                    "Здоровье и визиты" to visitsGroup
                ).filter { it.second.isNotEmpty() }

                groups.forEach { (groupTitle, items) ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = groupTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = PetPulseRadii.Card
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                items.forEachIndexed { idx, module ->
                                    val liveHint = when (module) {
                                        PetModule.WEIGHT -> pet.formattedLatestWeight
                                        PetModule.TEMPERATURE -> pet.formattedLatestTemp
                                        else -> null
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onModuleClick(module) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(PetPulseRadii.Small))
                                                .background(colors.secondarySurface),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = moduleIcon(module),
                                                contentDescription = null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = module.titleForSpecies(pet.species),
                                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                                color = colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = module.descriptionForSpecies(pet.species),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (!liveHint.isNullOrBlank()) {
                                            Text(
                                                text = liveHint,
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = colors.textPrimary
                                            )
                                        }
                                    }
                                    if (idx < items.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 60.dp, end = 14.dp)
                                                .height(0.5.dp)
                                                .background(colors.glassBorder)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Focused medical card & reports panel (Edit is in card header, Archive/Delete inside Edit)
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = PetPulseRadii.Card
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Медкарта и отчёты",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassSecondaryButton(
                            text = "PDF врачу",
                            leadingIcon = Icons.Rounded.PictureAsPdf,
                            tintColor = colors.primary,
                            onClick = onExportPdfClick,
                            height = 46.dp,
                            horizontalPadding = 12.dp,
                            modifier = Modifier.weight(1f)
                        )
                        GlassSecondaryButton(
                            text = "Экстренно",
                            leadingIcon = Icons.Rounded.MedicalServices,
                            tintColor = colors.textPrimary,
                            onClick = onEmergencyClick,
                            height = 46.dp,
                            horizontalPadding = 12.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    GlassSecondaryButton(
                        text = "ИИ-разбор документа",
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        tintColor = colors.primary,
                        onClick = onOpenAiAnalysis,
                        height = 46.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
