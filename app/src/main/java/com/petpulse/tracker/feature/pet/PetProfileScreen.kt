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
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetAgeFormatter
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightUnit
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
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
    onPetSwiped: (Pet) -> Unit,
    onAddPetClick: () -> Unit,
    onEditPetClick: (Pet) -> Unit,
    onOpenEmergencyCard: (Pet) -> Unit,
    onOpenVitalSheet: (VitalSheetType, Pet) -> Unit = { _, _ -> },
    onOpenCareModule: (PetModule, Pet) -> Unit = { _, _ -> },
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
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(colors.glassSurfaceFallback)
                            .border(1.dp, colors.glassBorder, CircleShape)
                            .clickable(onClick = onOpenAiChat),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "ИИ-чат",
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.glassSurfaceFallback)
                            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                            .clickable(onClick = onAddPetClick)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Новый питомец",
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Новый",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary
                        )
                    }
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
                onEditClick = { onEditPetClick(pet) },
                onEmergencyClick = { onOpenEmergencyCard(pet) },
                onOpenVitalSheet = { sheetType -> onOpenVitalSheet(sheetType, pet) },
                onOpenCareModule = { module -> onOpenCareModule(module, pet) },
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
    onEditClick: () -> Unit,
    onEmergencyClick: () -> Unit,
    onOpenVitalSheet: (VitalSheetType) -> Unit,
    onOpenCareModule: (PetModule) -> Unit,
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

    val nestedScrollConnection = remember(pullThresholdPx, onEmergencyClick) {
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
                    onEmergencyClick()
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
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(colors.secondarySurface)
                                        .border(1.dp, colors.glassBorder, CircleShape)
                                        .clickable {
                                            haptics.tick()
                                            onEditClick()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Изменить профиль",
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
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

                    Spacer(modifier = Modifier.height(16.dp))

                    // Weight & Temperature vitals
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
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
                                if (wStatus == WeightTrendStatus.ALERT_DROP) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                            .background(weightStatusBg(wStatus, colors))
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "−${String.format(Locale.US, "%.1f", weightAnalysis.dropFromPeakPercent)}% тревога",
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
                                        text = "Порог: −${String.format(Locale.US, "%.0f", pet.effectiveWeightDropPercent)}% / ${preset.weightDropWindowDays} дн",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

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
                                    text = "Норма: ${String.format(Locale.US, "%.1f", pet.effectiveTempRange.start)}–${String.format(Locale.US, "%.1f", pet.effectiveTempRange.endInclusive)}°C",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Pull-down hint & direct button to open Vet Emergency Card
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.terracotta.copy(alpha = if (colors.isDark) 0.18f else 0.10f))
                            .border(
                                width = 1.dp,
                                color = colors.terracotta.copy(alpha = 0.38f),
                                shape = RoundedCornerShape(PetPulseRadii.Pill)
                            )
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
                            tint = colors.terracotta,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Потяните вниз — карта для врача",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.terracotta,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Species modules grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Подключённые модули (${pet.enabledModules.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )

                val moduleRows = remember(pet.enabledModules) {
                    pet.enabledModules.toList().chunked(2)
                }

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

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    moduleRows.forEach { rowItems ->
                        if (rowItems.size == 2) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { module ->
                                    GlassSurface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .heightIn(min = 128.dp)
                                            .clickable { onModuleClick(module) },
                                        cornerRadius = PetPulseRadii.Card
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(RoundedCornerShape(PetPulseRadii.Small))
                                                    .background(accent.badgeBg),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = moduleIcon(module),
                                                    contentDescription = null,
                                                    tint = accent.badgeText,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Column {
                                                Text(
                                                    text = module.titleRu,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = colors.textPrimary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = module.descriptionRu,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Odd trailing module stretches full width in a balanced horizontal layout
                            val module = rowItems.first()
                            GlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onModuleClick(module) },
                                cornerRadius = PetPulseRadii.Card
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(PetPulseRadii.Small))
                                            .background(accent.badgeBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = moduleIcon(module),
                                            contentDescription = null,
                                            tint = accent.badgeText,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = module.titleRu,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = module.descriptionRu,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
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
                            text = "Медкарта",
                            leadingIcon = Icons.Rounded.MedicalServices,
                            tintColor = colors.terracotta,
                            onClick = onEmergencyClick,
                            height = 48.dp,
                            horizontalPadding = 12.dp,
                            modifier = Modifier.weight(1f)
                        )
                        GlassSecondaryButton(
                            text = "PDF врачу",
                            leadingIcon = Icons.Rounded.PictureAsPdf,
                            tintColor = colors.primary,
                            onClick = onExportPdfClick,
                            height = 48.dp,
                            horizontalPadding = 12.dp,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    GlassSecondaryButton(
                        text = "ИИ-разбор документа",
                        leadingIcon = Icons.Rounded.AutoAwesome,
                        tintColor = colors.honeyText,
                        onClick = onOpenAiAnalysis,
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
