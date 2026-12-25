package com.petpulse.tracker.feature.care

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.PetPulseDimens
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.care.CareFormatting
import com.petpulse.tracker.core.domain.care.FoodFeedingLogic
import com.petpulse.tracker.core.domain.care.FoodStockEstimate
import com.petpulse.tracker.core.domain.care.FoodTransitionDayPlan
import com.petpulse.tracker.core.domain.care.VaccinationReminderPlanner
import com.petpulse.tracker.feature.care.sheets.MedicationDisplayState
import com.petpulse.tracker.feature.care.sheets.resolveMedicationDisplayState
import com.petpulse.tracker.core.model.FoodAmountUnit
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodReaction
import com.petpulse.tracker.core.model.FoodTransition
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.model.SchedulePattern
import com.petpulse.tracker.core.model.TaskActionLog
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.model.CachedCityClinic
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.GlassToastState
import com.petpulse.tracker.core.ui.components.PetAvatar
import com.petpulse.tracker.core.ui.components.PetSegmentedControl
import com.petpulse.tracker.core.ui.components.formatThousandsRu
import com.petpulse.tracker.feature.clinics.ClinicsSubTab
import com.petpulse.tracker.feature.clinics.ClinicsViewModel
import com.petpulse.tracker.feature.clinics.clinicsTabItems
import com.petpulse.tracker.feature.vitals.formatShortDateRu
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

@Composable
fun CareScreen(
    toastState: GlassToastState,
    onAddPetClick: () -> Unit,
    onViewPhoto: (String) -> Unit,
    onOpenAddTreatment: (preselectedEpisodeUuid: String?) -> Unit,
    onOpenMedicationDetail: (MedicationSchedule) -> Unit = {},
    onRequestCompleteEpisode: (TreatmentEpisode) -> Unit = {},
    onRequestDeleteSchedule: (MedicationSchedule) -> Unit = {},
    onRequestDeletePreventative: (PreventativeRecord) -> Unit = {},
    onRequestDeleteFood: (FoodProfile) -> Unit = {},
    onRequestDeleteClinic: (VetClinic) -> Unit = {},
    onRequestDeleteDoctor: (VetDoctor) -> Unit = {},
    onOpenAddPreventative: (initialType: PreventativeType?) -> Unit,
    onEditPreventative: (PreventativeRecord) -> Unit = {},
    onOpenAddFood: (editingProfile: FoodProfile?) -> Unit,
    onOpenStartTransition: () -> Unit,
    onRequestAdjustDayPortion: (profile: FoodProfile, epochDay: Long, existingGrams: Float?, existingFraction: Float?) -> Unit = { _, _, _, _ -> },
    onOpenAddClinic: (VetClinic?) -> Unit = {},
    onOpenAddDoctor: (editingDoctor: VetDoctor?, preselectedClinicUuid: String?) -> Unit = { _, _ -> },
    onOpenCityPicker: () -> Unit = {},
    clinicsViewModel: ClinicsViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
    viewModel: CareViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clinicsState by clinicsViewModel.uiState.collectAsStateWithLifecycle()
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    var showArchivedEpisodes by remember { mutableStateOf(false) }
    var clinicsSubTab by remember { mutableStateOf(ClinicsSubTab.MY_CLINICS) }
    var osmSearchQuery by remember { mutableStateOf("") }
    var osmOnly24Hours by remember { mutableStateOf(false) }

    LaunchedEffect(state.segment, clinicsSubTab, clinicsState.selectedCity) {
        if (state.segment == CareSegment.CLINICS && clinicsSubTab == ClinicsSubTab.CITY_SEARCH) {
            clinicsViewModel.preloadCachedCityIfNeeded(clinicsState.selectedCity)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = 122.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Уход и запасы",
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Курсы лечения, прививки, профилактика и корм",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }

            if (state.pets.isEmpty() || state.activePet == null) {
                item {
                    GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = PetPulseRadii.Sheet) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Rounded.Pets, contentDescription = null, tint = colors.primary, modifier = Modifier.size(34.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Сначала добавьте питомца", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                            Spacer(modifier = Modifier.height(16.dp))
                            GlassPrimaryButton(text = "Создать профиль", onClick = onAddPetClick)
                        }
                    }
                }
            } else {
                val activePet = state.activePet!!

                // Pet switcher bar with mini-avatars & distinct pet accent colors
                if (state.pets.size > 1) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.pets.forEach { pet ->
                                val selected = pet.uuid == activePet.uuid
                                val accent = colors.accentAt(pet.accentColorIndex)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(if (selected) accent.badgeBg else colors.secondarySurface)
                                        .clickable {
                                            haptics.tick()
                                            viewModel.selectPet(pet.uuid)
                                        }
                                        .padding(start = 5.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    PetAvatar(pet = pet, size = 22.dp, borderWidth = if (selected) 1.5.dp else 1.dp)
                                    Text(
                                        text = pet.name,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (selected) accent.badgeText else colors.textPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Unified segmented control
                item {
                    PetSegmentedControl(
                        items = CareSegment.entries,
                        selectedItem = state.segment,
                        labelProvider = { it.labelRu },
                        onItemSelected = { seg ->
                            haptics.tick()
                            viewModel.selectSegment(seg)
                        }
                    )
                }

                when (state.segment) {
                    CareSegment.TREATMENT -> {
                        item {
                            GlassPrimaryButton(
                                text = "Новый эпизод / лекарство",
                                leadingIcon = Icons.Rounded.Add,
                                onClick = { onOpenAddTreatment(null) }
                            )
                        }

                        if (state.activeEpisodes.isEmpty() && state.standaloneSchedules.isEmpty()) {
                            item {
                                EmptyCareCard(
                                    icon = Icons.Rounded.Medication,
                                    title = "Нет активных курсов",
                                    body = "Создайте эпизод лечения и добавьте препараты с точными микродозами и напоминаниями."
                                )
                            }
                        }

                        items(state.activeEpisodes, key = { it.uuid }) { episode ->
                            EpisodeCard(
                                episode = episode,
                                schedules = state.schedulesForEpisode(episode.uuid),
                                onAddMedication = { onOpenAddTreatment(episode.uuid) },
                                onCompleteEpisode = { onRequestCompleteEpisode(episode) },
                                onOpenScheduleDetail = onOpenMedicationDetail,
                                onToggleSchedule = viewModel::toggleScheduleActive,
                                onDeleteSchedule = onRequestDeleteSchedule
                            )
                        }

                        if (state.standaloneSchedules.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Регулярные препараты",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                            }
                            items(state.standaloneSchedules, key = { "solo_${it.uuid}" }) { schedule ->
                                GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = PetPulseRadii.Card) {
                                    MedicationScheduleRow(
                                        schedule = schedule,
                                        onOpenDetail = { onOpenMedicationDetail(schedule) },
                                        onToggleActive = { viewModel.toggleScheduleActive(schedule) },
                                        onDelete = { onRequestDeleteSchedule(schedule) },
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                            }
                        }

                        if (state.archivedEpisodes.isNotEmpty()) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                        .background(colors.secondarySurface.copy(alpha = 0.7f))
                                        .clickable {
                                            haptics.tick()
                                            showArchivedEpisodes = !showArchivedEpisodes
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Архив эпизодов (${state.archivedEpisodes.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textSecondary
                                    )
                                    Icon(
                                        imageVector = if (showArchivedEpisodes) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = colors.textSecondary
                                    )
                                }
                            }
                            if (showArchivedEpisodes) {
                                items(state.archivedEpisodes, key = { "arch_${it.uuid}" }) { ep ->
                                    GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = PetPulseRadii.Card) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = ep.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = colors.textSecondary
                                                )
                                                Text(
                                                    text = ep.status.labelRu,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.primary
                                                )
                                            }
                                            if (!ep.diagnosisNote.isNullOrBlank()) {
                                                Text(
                                                    text = ep.diagnosisNote,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.textSecondary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CareSegment.PREVENTATIVES -> {
                        // Adaptive quick tiles based on active species modules
                        val moduleTiles = buildSpeciesCareTiles(activePet)
                        if (moduleTiles.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Быстрые отметки для вида",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                            }
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    moduleTiles.forEach { tile ->
                                        val lastRecord = state.preventatives.firstOrNull { it.type == tile.type }
                                        SpeciesCareTile(
                                            tile = tile,
                                            lastRecord = lastRecord,
                                            onQuickDone = {
                                                viewModel.logQuickCareDone(activePet.uuid, tile.type, tile.defaultIntervalDays) {
                                                    toastState.show("Отмечено: ${tile.type.labelRu}")
                                                }
                                            },
                                            onOpenForm = { onOpenAddPreventative(tile.type) }
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            GlassPrimaryButton(
                                text = "Добавить прививку / обработку",
                                leadingIcon = Icons.Rounded.Add,
                                onClick = { onOpenAddPreventative(null) }
                            )
                        }

                        if (state.preventatives.isEmpty()) {
                            item {
                                EmptyCareCard(
                                    icon = Icons.Rounded.Vaccines,
                                    title = "Записей пока нет",
                                    body = "Сохраняйте прививки с фото наклейки, серией партии и авто-напоминанием о глистогонке за 10–14 дней."
                                )
                            }
                        } else {
                            items(state.preventatives, key = { it.uuid }) { record ->
                                PreventativeCard(
                                    record = record,
                                    onEdit = { onEditPreventative(record) },
                                    onViewSticker = { path -> onViewPhoto(path) },
                                    onDelete = { onRequestDeletePreventative(record) }
                                )
                            }
                        }
                    }

                    CareSegment.FOOD -> {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassSecondaryButton(
                                    text = if (state.currentFood == null) "Добавить корм" else "Новый корм",
                                    leadingIcon = Icons.Rounded.Add,
                                    tintColor = colors.primary,
                                    height = 40.dp,
                                    horizontalPadding = 12.dp,
                                    onClick = { onOpenAddFood(null) },
                                    modifier = Modifier.weight(1f)
                                )
                                GlassSecondaryButton(
                                    text = "Переход",
                                    leadingIcon = Icons.Rounded.SwapHoriz,
                                    height = 40.dp,
                                    horizontalPadding = 12.dp,
                                    onClick = onOpenStartTransition,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val activeTransition = state.activeTransition
                        if (activeTransition != null) {
                            item {
                                FoodTransitionCard(
                                    transition = activeTransition,
                                    plan = state.transitionDayPlan,
                                    onFinish = {
                                        viewModel.finishFoodTransition(activeTransition.uuid) {
                                            toastState.show("Переход на корм завершён")
                                        }
                                    }
                                )
                            }
                        }

                        val expiredTemp = state.expiredTemporaryFood
                        if (expiredTemp != null) {
                            item {
                                GlassSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = PetPulseRadii.Card,
                                    borderColor = colors.honey.copy(alpha = 0.7f)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "Срок временного корма «${expiredTemp.brandName}» истёк",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.honeyText
                                        )
                                        GlassSecondaryButton(
                                            text = "Вернуть основной корм",
                                            tintColor = colors.primary,
                                            height = PetPulseDimens.SecondaryButtonHeight,
                                            onClick = {
                                                viewModel.finishTemporaryFood(expiredTemp.uuid) {
                                                    toastState.show("Основной корм возвращён")
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        val currentFood = state.currentFood
                        val activeTemp = state.activeTemporaryFood
                        val pausedMain = state.pausedMainFood

                        if (currentFood != null) {
                            item {
                                CurrentFoodCard(
                                    profile = currentFood,
                                    estimate = state.foodStockEstimate,
                                    isTemporaryActive = activeTemp != null,
                                    overriddenMainName = pausedMain?.brandName,
                                    recentLogs = state.foodLogs,
                                    onEdit = { onOpenAddFood(currentFood) },
                                    onDeductDay = {
                                        viewModel.deductOneDayFood(currentFood) {
                                            toastState.show("Списана суточная норма")
                                        }
                                    },
                                    onFinishTemporary = if (activeTemp != null) {
                                        {
                                            viewModel.finishTemporaryFood(activeTemp.uuid) {
                                                toastState.show("Временный корм завершён, основной возвращён")
                                            }
                                        }
                                    } else null,
                                    onAdjustDay = { epochDay, existingGrams, existingFraction ->
                                        onRequestAdjustDayPortion(currentFood, epochDay, existingGrams, existingFraction)
                                    }
                                )
                            }
                        } else if (activeTransition == null) {
                            item {
                                EmptyCareCard(
                                    icon = Icons.Rounded.Restaurant,
                                    title = "Рацион не задан",
                                    body = "Укажите текущий корм, время кормлений и остаток пачки, чтобы получать напоминания о покупке."
                                )
                            }
                        }

                        if (pausedMain != null && activeTemp != null) {
                            item {
                                PausedMainFoodCard(
                                    profile = pausedMain,
                                    estimate = state.pausedMainStockEstimate,
                                    tempFoodName = activeTemp.brandName,
                                    tempEndDateEpochDay = activeTemp.endDateEpochDay,
                                    onEdit = { onOpenAddFood(pausedMain) }
                                )
                            }
                        }

                        if (state.previousFoods.isNotEmpty()) {
                            item {
                                Text(
                                    text = "История кормов",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                            }
                            items(state.previousFoods, key = { it.uuid }) { food ->
                                GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = PetPulseRadii.Card) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = food.brandName,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.textPrimary
                                            )
                                            Text(
                                                text = listOfNotNull(food.flavorOrType, food.reaction.labelRu).joinToString(" · "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (food.reaction == FoodReaction.ALLERGY_AVOID) colors.terracotta else colors.textSecondary
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Удалить",
                                            tint = colors.textSecondary,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clickable { onRequestDeleteFood(food) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CareSegment.CLINICS -> {
                        clinicsTabItems(
                            state = clinicsState,
                            subTab = clinicsSubTab,
                            onSubTabChange = { clinicsSubTab = it },
                            searchQuery = osmSearchQuery,
                            onSearchQueryChange = { osmSearchQuery = it },
                            only24Hours = osmOnly24Hours,
                            onToggleOnly24Hours = { osmOnly24Hours = !osmOnly24Hours },
                            onOpenCityPicker = onOpenCityPicker,
                            onLoadOsmClinics = { force ->
                                clinicsViewModel.loadOsmClinics(clinicsState.selectedCity, forceRefresh = force)
                            },
                            onAddClinicClick = { onOpenAddClinic(null) },
                            onEditClinicClick = { clinic -> onOpenAddClinic(clinic) },
                            onToggleFavoriteClinic = clinicsViewModel::toggleClinicFavorite,
                            onDeleteClinic = onRequestDeleteClinic,
                            onAddDoctorClick = { clinicUuid -> onOpenAddDoctor(null, clinicUuid) },
                            onEditDoctorClick = { doctor -> onOpenAddDoctor(doctor, doctor.clinicUuid) },
                            onDeleteDoctor = onRequestDeleteDoctor,
                            onSaveOsmClinic = { cached: CachedCityClinic ->
                                clinicsViewModel.saveCachedClinicToMine(cached, clinicsState.selectedCity) { saved ->
                                    toastState.show("Сохранено: ${saved.name}")
                                }
                            },
                            toastState = toastState
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeCard(
    episode: TreatmentEpisode,
    schedules: List<MedicationSchedule>,
    onAddMedication: () -> Unit,
    onCompleteEpisode: () -> Unit,
    onOpenScheduleDetail: (MedicationSchedule) -> Unit,
    onToggleSchedule: (MedicationSchedule) -> Unit,
    onDeleteSchedule: (MedicationSchedule) -> Unit
) {
    val colors = PetPulseTheme.colors
    val today = remember { LocalDate.now().toEpochDay() }
    val progressInfo = remember(schedules, today) {
        val withEnd = schedules.filter { it.endDateEpochDay != null && it.endDateEpochDay >= it.startDateEpochDay }
        if (withEnd.isEmpty()) null
        else {
            val minStart = withEnd.minOf { it.startDateEpochDay }
            val maxEnd = withEnd.maxOf { it.endDateEpochDay!! }
            val total = (maxEnd - minStart + 1L).toInt().coerceAtLeast(1)
            val day = (today - minStart + 1L).toInt().coerceIn(1, total)
            Triple(day, total, day.toFloat() / total.toFloat())
        }
    }

    GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = PetPulseRadii.Card) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = episode.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    if (!episode.diagnosisNote.isNullOrBlank()) {
                        Text(
                            text = episode.diagnosisNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = progressInfo?.let { CareFormatting.dayProgress(it.first, it.second) } ?: episode.status.labelRu,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primary
                    )
                }
            }

            if (progressInfo != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(colors.secondarySurface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressInfo.third.coerceIn(0f, 1f))
                            .height(6.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.primary)
                    )
                }
            }

            schedules.forEach { sched ->
                MedicationScheduleRow(
                    schedule = sched,
                    onOpenDetail = { onOpenScheduleDetail(sched) },
                    onToggleActive = { onToggleSchedule(sched) },
                    onDelete = { onDeleteSchedule(sched) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassSecondaryButton(
                    text = "+ Препарат",
                    onClick = onAddMedication,
                    modifier = Modifier.weight(1f)
                )
                GlassSecondaryButton(
                    text = "Завершить",
                    tintColor = colors.primary,
                    leadingIcon = Icons.Rounded.CheckCircle,
                    onClick = onCompleteEpisode,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MedicationScheduleRow(
    schedule: MedicationSchedule,
    onOpenDetail: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val today = remember { LocalDate.now().toEpochDay() }
    val displayState = remember(schedule.isActive, schedule.endDateEpochDay, today) {
        resolveMedicationDisplayState(schedule, today)
    }
    val timesText = when (schedule.pattern) {
        SchedulePattern.INTERVAL_HOURS -> CareFormatting.everyHours(schedule.intervalHours ?: 12)
        SchedulePattern.EVERY_N_DAYS -> CareFormatting.everyDays(schedule.intervalDays ?: 2) + " · " +
            schedule.timesOfDayMinutes.joinToString(", ") { "%02d:%02d".format(it / 60, it % 60) }
        SchedulePattern.DAILY_FIXED_TIMES -> schedule.timesOfDayMinutes.joinToString(", ") { "%02d:%02d".format(it / 60, it % 60) }
    }
    val isCritical = schedule.priority == ReminderPriority.CRITICAL
    val statusBg = when (displayState) {
        MedicationDisplayState.ACTIVE -> colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
        MedicationDisplayState.PAUSED -> colors.honeyBg
        MedicationDisplayState.COMPLETED -> colors.surfaceLevel3
    }
    val statusFg = when (displayState) {
        MedicationDisplayState.ACTIVE -> colors.primary
        MedicationDisplayState.PAUSED -> colors.honeyText
        MedicationDisplayState.COMPLETED -> colors.textSecondary
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(colors.secondarySurface.copy(alpha = 0.85f))
            .clickable {
                haptics.tick()
                onOpenDetail()
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = CareFormatting.withNbspUnits(schedule.medicationName),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (schedule.isActive) colors.textPrimary else colors.textSecondary,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isCritical) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Крит.",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.terracotta
                        )
                    }
                }
            }
            Text(
                text = CareFormatting.withNbspUnits("${schedule.dosageDisplay} · ${schedule.route.labelRu} · $timesText"),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
        Text(
            text = when (displayState) {
                MedicationDisplayState.ACTIVE -> "Активен"
                MedicationDisplayState.PAUSED -> "Пауза"
                MedicationDisplayState.COMPLETED -> "Завершён"
            },
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = statusFg,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                .background(statusBg)
                .clickable(onClick = onToggleActive)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
        Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Удалить",
            tint = colors.textSecondary,
            modifier = Modifier
                .size(20.dp)
                .clickable(onClick = onDelete)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreventativeCard(
    record: PreventativeRecord,
    onEdit: () -> Unit,
    onViewSticker: (String) -> Unit,
    onDelete: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val adminDate = remember(record.administeredAt) {
        Instant.ofEpochMilli(record.administeredAt).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    val nextDate = remember(record.nextDueDateEpochDay) {
        record.nextDueDateEpochDay?.let { LocalDate.ofEpochDay(it) }
    }
    val plan = remember(record) { VaccinationReminderPlanner.plan(record) }
    val stickerFile = remember(record.stickerPhotoPath) {
        record.stickerPhotoPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptics.tick()
                onEdit()
            },
        cornerRadius = PetPulseRadii.Card
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (stickerFile != null) {
                AsyncImage(
                    model = stickerFile,
                    contentDescription = "Наклейка вакцины",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                        .clickable { onViewSticker(stickerFile.absolutePath) }
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = CareFormatting.withNbspUnits(record.title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Редактировать",
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(19.dp)
                            .clickable {
                                haptics.tick()
                                onEdit()
                            }
                    )
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Удалить",
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable(onClick = onDelete)
                    )
                }

                val meta = listOfNotNull(
                    record.type.labelRu,
                    record.brandOrVaccine,
                    record.batchNumber?.let { "Серия: $it" }
                ).joinToString(" · ")
                Text(text = CareFormatting.withNbspUnits(meta), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)

                if (!record.note.isNullOrBlank()) {
                    Text(
                        text = CareFormatting.withNbspUnits(record.note),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TinyChip(text = "Сделано: ${formatShortDateRu(adminDate)}", isAccent = false)
                    if (nextDate != null) {
                        TinyChip(text = "След.: ${formatShortDateRu(nextDate)}", isAccent = true)
                    }
                    if (record.isRabies) {
                        TinyChip(text = "Бешенство", isDanger = true)
                    }
                    if (plan?.dewormingEpochDay != null) {
                        TinyChip(
                            text = "Глистогонка за ${CareFormatting.durationDays(record.autoDewormingDaysBefore?.toLong() ?: 10L)}",
                            isHoney = true
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CurrentFoodCard(
    profile: FoodProfile,
    estimate: FoodStockEstimate?,
    isTemporaryActive: Boolean,
    overriddenMainName: String?,
    recentLogs: List<TaskActionLog>,
    onEdit: () -> Unit,
    onDeductDay: () -> Unit,
    onFinishTemporary: (() -> Unit)? = null,
    onAdjustDay: (epochDay: Long, existingGrams: Float?, existingFraction: Float?) -> Unit = { _, _, _ -> }
) {
    val colors = PetPulseTheme.colors
    val isAllergy = profile.reaction == FoodReaction.ALLERGY_AVOID
    val today = remember { LocalDate.now() }
    val recentDays = remember(today) { (0L..4L).map { today.minusDays(it) } }

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = PetPulseRadii.Card,
        borderColor = when {
            isAllergy -> colors.terracotta.copy(alpha = 0.65f)
            isTemporaryActive -> colors.honey.copy(alpha = 0.72f)
            estimate?.isLowStock == true -> colors.honey.copy(alpha = 0.7f)
            else -> colors.glassBorder
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.brandName,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    val subtitle = listOfNotNull(
                        profile.flavorOrType,
                        "${formatShortNum(profile.dailyAmount)} ${profile.amountUnit.symbolRu}/день"
                    ).joinToString(" · ")
                    Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                }
                GlassIconButton(
                    icon = Icons.Rounded.Edit,
                    contentDescription = "Редактировать",
                    size = 36.dp,
                    onClick = onEdit
                )
            }

            // Separated visual hierarchy: status badge vs muted schedule & auto-deduct metadata
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isTemporaryActive) {
                        val endText = profile.endDateEpochDay?.let {
                            " до ${formatShortDateRu(LocalDate.ofEpochDay(it))}"
                        }.orEmpty()
                        TinyChip(
                            text = if (overriddenMainName != null) "Временный · перекрывает $overriddenMainName$endText"
                            else "Временный корм$endText",
                            isHoney = true
                        )
                    }
                    TinyChip(text = profile.reaction.labelRu, isDanger = isAllergy, isAccent = profile.reaction == FoodReaction.GOOD)
                }
                val metaParts = buildList {
                    if (profile.feedingTimesMinutes.isNotEmpty()) {
                        add(profile.feedingTimesMinutes.joinToString(", ") { "%02d:%02d".format(it / 60, it % 60) })
                    }
                    if (profile.autoDeductEnabled) {
                        add("Автосписание вкл.")
                    }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }

            if (!profile.forbiddenFoodsNote.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(colors.terracotta.copy(alpha = if (colors.isDark) 0.2f else 0.11f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = colors.terracotta, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Нельзя: ${profile.forbiddenFoodsNote}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.terracotta
                    )
                }
            }

            if (estimate != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Остаток: ${formatThousandsRu(FoodFeedingLogic.roundGramsInt(estimate.remainingGrams))}\u00A0г (~${estimate.daysLeft}\u00A0дн.)",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (estimate.isLowStock) colors.honeyText else colors.textPrimary
                        )
                        if (estimate.isLowStock) {
                            Text(
                                text = "Пора купить",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.terracotta
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.textSecondary.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(estimate.fillFraction)
                                .height(7.dp)
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(if (estimate.isLowStock) colors.honey else colors.primary)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassPrimaryButton(
                            text = "Списать день (−${formatThousandsRu(FoodFeedingLogic.roundGramsInt(estimate.dailyGrams))}\u00A0г)",
                            height = 44.dp,
                            horizontalPadding = 12.dp,
                            onClick = onDeductDay,
                            modifier = Modifier.weight(1f)
                        )
                        GlassSecondaryButton(
                            text = "Порция",
                            height = 44.dp,
                            horizontalPadding = 14.dp,
                            onClick = {
                                val todayDay = today.toEpochDay()
                                val dayLog = recentLogs.firstOrNull {
                                    it.occurrenceKey == FoodFeedingLogic.dayOccurrenceKey(profile.uuid, todayDay)
                                }
                                onAdjustDay(todayDay, dayLog?.actualAmountGrams, dayLog?.portionFraction)
                            }
                        )
                    }
                }
            }

            // Recent days portion history (tap any day to set 0, 1/3, 1/2, 2/3, 1 or custom grams)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Порция по дням (нажмите, чтобы изменить)",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    recentDays.forEachIndexed { idx, date ->
                        val epochDay = date.toEpochDay()
                        val dayKey = FoodFeedingLogic.dayOccurrenceKey(profile.uuid, epochDay)
                        val dayLog = recentLogs.firstOrNull { it.occurrenceKey == dayKey }
                        val feedLogs = recentLogs.filter { it.occurrenceKey.startsWith("food:${profile.uuid}:$epochDay:") }
                        val loggedGrams = dayLog?.actualAmountGrams
                            ?: feedLogs.takeIf { it.any { l -> l.actualAmountGrams != null } }
                                ?.sumOf { (it.actualAmountGrams ?: 0f).toDouble() }?.toFloat()
                        val loggedFraction = dayLog?.portionFraction
                        val isAuto = dayLog?.isAutoLogged == true
                        val dayLabel = when (idx) {
                            0 -> "Сегодня"
                            1 -> "Вчера"
                            else -> formatShortDateRu(date)
                        }
                        val valueLabel = when {
                            loggedGrams != null -> {
                                val preset = FoodFeedingLogic.fractionForPreset(loggedFraction)
                                val gText = "${FoodFeedingLogic.roundGramsInt(loggedGrams)} ${profile.amountUnit.symbolRu}"
                                when {
                                    isAuto -> "Авто · $gText"
                                    preset != null && preset != "1" -> "$preset · $gText"
                                    else -> gText
                                }
                            }
                            else -> "—"
                        }
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(
                                    if (loggedGrams != null) colors.primary.copy(alpha = if (colors.isDark) 0.16f else 0.11f)
                                    else colors.secondarySurface
                                )
                                .clickable { onAdjustDay(epochDay, loggedGrams, loggedFraction) }
                                .padding(horizontal = 13.dp, vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1
                            )
                            if (loggedGrams != null) {
                                Text(
                                    text = valueLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.primary,
                                    maxLines = 1
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(colors.textSecondary.copy(alpha = 0.35f))
                                )
                            }
                        }
                    }
                }
            }

            if (onFinishTemporary != null) {
                GlassPrimaryButton(
                    text = "Завершить и вернуть основной корм",
                    height = PetPulseDimens.SecondaryButtonHeight,
                    containerColor = colors.honey,
                    contentColor = colors.honeyText,
                    onClick = onFinishTemporary
                )
            }
        }
    }
}

@Composable
private fun PausedMainFoodCard(
    profile: FoodProfile,
    estimate: FoodStockEstimate?,
    tempFoodName: String,
    tempEndDateEpochDay: Long?,
    onEdit: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val untilSuffix = tempEndDateEpochDay?.let { " до ${formatShortDateRu(LocalDate.ofEpochDay(it))}" }.orEmpty()

    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = PetPulseRadii.Card,
        tintColor = colors.secondarySurface.copy(alpha = 0.7f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.brandName,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textSecondary
                    )
                    estimate?.let {
                        Text(
                            text = "Остаток: ${FoodFeedingLogic.roundGramsInt(it.remainingGrams)} г · на паузе",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.textSecondary
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.canvas.copy(alpha = 0.6f))
                        .clickable(onClick = onEdit),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Редактировать", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
            TinyChip(
                text = "На паузе · перекрыт: $tempFoodName$untilSuffix",
                isHoney = true
            )
        }
    }
}

@Composable
private fun FoodTransitionCard(
    transition: FoodTransition,
    plan: FoodTransitionDayPlan?,
    onFinish: () -> Unit
) {
    val colors = PetPulseTheme.colors
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = PetPulseRadii.Card,
        borderColor = colors.honey.copy(alpha = 0.65f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Плавный переход",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                if (plan != null) {
                    TinyChip(text = CareFormatting.dayProgress(plan.dayNumber, plan.totalDays), isHoney = true)
                }
            }
            Text(
                text = "${transition.fromFoodName} → ${transition.toFoodName}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            if (plan != null) {
                val ratioText = if (plan.oldGrams != null && plan.newGrams != null) {
                    "Старый: ${plan.oldPercent}% (${formatShortNum(plan.oldGrams)} г) · " +
                        "Новый: ${plan.newPercent}% (${formatShortNum(plan.newGrams)} г)"
                } else {
                    "Старый: ${plan.oldPercent}% · Новый: ${plan.newPercent}%"
                }
                Text(
                    text = ratioText,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primary
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(colors.secondarySurface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((plan.newPercent / 100f).coerceIn(0f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.primary)
                    )
                }
            }
            GlassSecondaryButton(
                text = "Завершить переход",
                onClick = onFinish,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private data class SpeciesCareTileModel(
    val type: PreventativeType,
    val icon: ImageVector,
    val title: String,
    val defaultIntervalDays: Long
)

private fun buildSpeciesCareTiles(pet: Pet): List<SpeciesCareTileModel> {
    val modules = pet.enabledModules
    return buildList {
        if (PetModule.VITAMIN_C in modules) {
            add(SpeciesCareTileModel(PreventativeType.VITAMIN_C, Icons.Rounded.Spa, "Витамин C", 1L))
        }
        if (PetModule.CAGE_CLEANING in modules) {
            add(SpeciesCareTileModel(PreventativeType.CAGE_CLEANING, Icons.Rounded.CleaningServices, "Уборка клетки", 4L))
        }
        if (PetModule.TEETH_CLAWS_BEAK in modules) {
            add(SpeciesCareTileModel(PreventativeType.CLAWS_BEAK_TEETH, Icons.Rounded.ContentCut, "Когти / клюв", 21L))
        }
    }
}

@Composable
private fun SpeciesCareTile(
    tile: SpeciesCareTileModel,
    lastRecord: PreventativeRecord?,
    onQuickDone: () -> Unit,
    onOpenForm: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val nextLabel = lastRecord?.nextDueDateEpochDay?.let {
        formatShortDateRu(LocalDate.ofEpochDay(it))
    } ?: "Не задано"

    GlassSurface(
        modifier = Modifier
            .width(156.dp)
            .clickable(onClick = onOpenForm),
        cornerRadius = PetPulseRadii.Card
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(tile.icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "След.: $nextLabel",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                    .clickable(onClick = onQuickDone)
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Выполнено",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primary
                )
            }
        }
    }
}

@Composable
private fun EmptyCareCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    val colors = PetPulseTheme.colors
    GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = PetPulseRadii.Card) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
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
                Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
    }
}

@Composable
private fun TinyChip(
    text: String,
    isAccent: Boolean = false,
    isHoney: Boolean = false,
    isDanger: Boolean = false
) {
    val colors = PetPulseTheme.colors
    val bg = when {
        isDanger -> colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
        isHoney -> colors.honeyBg
        isAccent -> colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
        else -> colors.secondarySurface
    }
    val fg = when {
        isDanger -> colors.terracotta
        isHoney -> colors.honeyText
        isAccent -> colors.primary
        else -> colors.textSecondary
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1
        )
    }
}

private fun formatShortNum(value: Float): String {
    val intVal = value.toInt()
    return if (value == intVal.toFloat()) intVal.toString()
    else String.format(Locale.US, "%.1f", value)
}
