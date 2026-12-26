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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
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
import com.petpulse.tracker.core.domain.clinics.DoctorSuggestionHelper
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodReaction
import com.petpulse.tracker.core.model.FoodTransition
import com.petpulse.tracker.core.model.MedicationRoute
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.model.SchedulePattern
import com.petpulse.tracker.core.model.TaskActionLog
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.GlassToastState
import com.petpulse.tracker.core.ui.components.PetAvatar
import com.petpulse.tracker.core.ui.components.PetSegmentedControl
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.core.ui.components.formatThousandsRu
import com.petpulse.tracker.feature.care.sheets.MedicationDisplayState
import com.petpulse.tracker.feature.care.sheets.preventativeCategoryIcon
import com.petpulse.tracker.feature.care.sheets.resolveCleanDosageDisplay
import com.petpulse.tracker.feature.care.sheets.resolveMedicationDisplayState
import com.petpulse.tracker.feature.vitals.epochMillisToLocalDateTime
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
    onOpenAddTreatment: (preselectedEpisodeUuid: String?) -> Unit,
    onOpenMedicationDetail: (MedicationSchedule) -> Unit = {},
    onRequestCompleteEpisode: (TreatmentEpisode) -> Unit = {},
    onRequestEditEpisode: (TreatmentEpisode) -> Unit = {},
    onRequestLinkVisitToEpisode: (TreatmentEpisode) -> Unit = {},
    onRequestDeleteEpisode: (TreatmentEpisode) -> Unit = {},
    onOpenPreventativeDetail: (PreventativeRecord) -> Unit = {},
    onRequestDeleteFood: (FoodProfile) -> Unit = {},
    onOpenAddPreventative: (initialType: PreventativeType?) -> Unit,
    onOpenAddFood: (editingProfile: FoodProfile?) -> Unit,
    onOpenStartTransition: () -> Unit,
    onRequestAdjustDayPortion: (profile: FoodProfile, epochDay: Long, existingGrams: Float?, existingFraction: Float?) -> Unit = { _, _, _, _ -> },
    onOpenCalendar: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: CareViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val dockClearance = navBarBottom + 132.dp

    var showArchivedEpisodes by remember { mutableStateOf(false) }
    var preventativeFilter by remember { mutableStateOf(PreventativeFilter.ALL) }

    Box(modifier = modifier.fillMaxSize()) {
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
            // Fixed-height header row matching MedcardScreen so pet chips never jump
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 42.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Уход и запасы",
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.CalendarMonth,
                        contentDescription = "Календарь мероприятий",
                        size = 44.dp,
                        tint = colors.primary,
                        onClick = {
                            haptics.tick()
                            onOpenCalendar()
                        }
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

                // Pet switcher bar matching MedcardScreen dimensions exactly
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
                                val selected = pet.uuid == activePet.uuid
                                val accent = colors.accentAt(pet.accentColorIndex)
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(if (selected) accent.badgeBg else colors.secondarySurface)
                                        .then(
                                            if (selected) {
                                                Modifier.border(
                                                    width = 1.25.dp,
                                                    color = accent.tint,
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
                                    PetAvatar(pet = pet, size = 24.dp, borderWidth = if (selected) 1.5.dp else 1.dp)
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

                // 3-tab segmented control: Лечение · Уход · Корм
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
                            GlassSecondaryButton(
                                text = "Новый эпизод / лекарство",
                                leadingIcon = Icons.Rounded.Add,
                                tintColor = colors.primary,
                                height = 42.dp,
                                onClick = {
                                    haptics.tick()
                                    onOpenAddTreatment(null)
                                },
                                modifier = Modifier.fillMaxWidth()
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
                                linkedVisit = state.linkedVisitForEpisode(episode.uuid),
                                clinicsById = state.clinicsById,
                                onAddMedication = { onOpenAddTreatment(episode.uuid) },
                                onCompleteEpisode = { onRequestCompleteEpisode(episode) },
                                onEditEpisode = { onRequestEditEpisode(episode) },
                                onLinkVisit = { onRequestLinkVisitToEpisode(episode) },
                                onDeleteEpisode = { onRequestDeleteEpisode(episode) },
                                onOpenScheduleDetail = onOpenMedicationDetail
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
                                        showStatusBadge = true,
                                        onOpenDetail = { onOpenMedicationDetail(schedule) },
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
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
                                    GlassSurface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                haptics.tick()
                                                onRequestEditEpisode(ep)
                                            },
                                        cornerRadius = PetPulseRadii.Card
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = ep.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = colors.textSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                val epDate = formatShortDateRu(epochMillisToLocalDateTime(ep.startedAt).toLocalDate())
                                                Text(
                                                    text = "$epDate · ${ep.status.labelRu}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.textSecondary
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = colors.textSecondary.copy(alpha = 0.6f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CareSegment.PREVENTATIVES -> {
                        // Adaptive quick tiles for species that have them (e.g. guinea pig / rat / parrot)
                        val moduleTiles = buildSpeciesCareTiles(activePet)
                        if (moduleTiles.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Быстрые отметки",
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

                        // Compact filter chips: Все, Прививки, Глистогонка, Блохи и клещи, Другое
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PreventativeFilter.entries.forEach { filter ->
                                    SelectablePillChip(
                                        label = filter.labelRu,
                                        selected = preventativeFilter == filter,
                                        showSelectedBorder = true,
                                        onClick = {
                                            haptics.tick()
                                            preventativeFilter = filter
                                        }
                                    )
                                }
                            }
                        }

                        item {
                            GlassSecondaryButton(
                                text = "Добавить прививку / обработку",
                                leadingIcon = Icons.Rounded.Add,
                                tintColor = colors.primary,
                                height = 42.dp,
                                onClick = {
                                    haptics.tick()
                                    onOpenAddPreventative(null)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        val filteredPrevs = state.preventatives.filter { preventativeFilter.matches(it.type) }
                        if (filteredPrevs.isEmpty()) {
                            item {
                                EmptyCareCard(
                                    icon = Icons.Rounded.Vaccines,
                                    title = "Записей пока нет",
                                    body = "Сохраняйте прививки с фото наклейки, серией партии и авто-напоминанием о глистогонке."
                                )
                            }
                        } else {
                            val todayEpochDay = LocalDate.now().toEpochDay()
                            val upcoming = filteredPrevs
                                .filter { it.nextDueDateEpochDay != null && it.nextDueDateEpochDay >= todayEpochDay }
                                .sortedBy { it.nextDueDateEpochDay }
                            val pastOrNoDue = filteredPrevs
                                .filter { it.nextDueDateEpochDay == null || it.nextDueDateEpochDay < todayEpochDay }
                            val byYear = pastOrNoDue
                                .groupBy {
                                    Instant.ofEpochMilli(it.administeredAt).atZone(ZoneId.systemDefault()).toLocalDate().year
                                }
                                .toSortedMap(compareByDescending { it })

                            if (upcoming.isNotEmpty()) {
                                item(key = "prev_header_upcoming") {
                                    Text(
                                        text = "Ближайшие сроки",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                                    )
                                }
                                items(upcoming, key = { "up_${it.uuid}" }) { record ->
                                    PreventativeCard(
                                        record = record,
                                        onOpenDetail = { onOpenPreventativeDetail(record) }
                                    )
                                }
                            }

                            byYear.forEach { (year, recordsInYear) ->
                                item(key = "prev_header_$year") {
                                    Text(
                                        text = year.toString(),
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        color = colors.textSecondary,
                                        modifier = Modifier.padding(top = 6.dp, start = 2.dp)
                                    )
                                }
                                items(recordsInYear, key = { "yr_${it.uuid}" }) { record ->
                                    PreventativeCard(
                                        record = record,
                                        onOpenDetail = { onOpenPreventativeDetail(record) }
                                    )
                                }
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
                                    height = 42.dp,
                                    horizontalPadding = 12.dp,
                                    onClick = { onOpenAddFood(null) },
                                    modifier = Modifier.weight(1f)
                                )
                                GlassSecondaryButton(
                                    text = "Переход",
                                    leadingIcon = Icons.Rounded.SwapHoriz,
                                    height = 42.dp,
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
                                    onDelete = { onRequestDeleteFood(currentFood) },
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
                                    onEdit = { onOpenAddFood(pausedMain) },
                                    onDelete = { onRequestDeleteFood(pausedMain) }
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
                                GlassSurface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptics.tick()
                                            onOpenAddFood(food)
                                        },
                                    cornerRadius = PetPulseRadii.Card
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = colors.textSecondary.copy(alpha = 0.6f),
                                            modifier = Modifier.size(18.dp)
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

@Composable
private fun EpisodeCard(
    episode: TreatmentEpisode,
    schedules: List<MedicationSchedule>,
    linkedVisit: VetVisit?,
    clinicsById: Map<String, VetClinic>,
    onAddMedication: () -> Unit,
    onCompleteEpisode: () -> Unit,
    onEditEpisode: () -> Unit,
    onLinkVisit: () -> Unit,
    onDeleteEpisode: () -> Unit,
    onOpenScheduleDetail: (MedicationSchedule) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val today = remember { LocalDate.now().toEpochDay() }
    var menuExpanded by remember { mutableStateOf(false) }

    val startDate = remember(episode.startedAt) {
        epochMillisToLocalDateTime(episode.startedAt).toLocalDate()
    }
    val clinicName = remember(linkedVisit, clinicsById) {
        linkedVisit?.let { DoctorSuggestionHelper.resolveVisitClinicName(it, clinicsById) }
    }
    val subtitleText = remember(startDate, schedules.size, clinicName) {
        buildList {
            add("с ${formatShortDateRu(startDate)}")
            add(CareFormatting.pluralAppointments(schedules.size))
            if (!clinicName.isNullOrBlank()) add(clinicName)
        }.joinToString(" · ")
    }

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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = CareFormatting.withNbspUnits(episode.title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitleText,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable {
                                haptics.tick()
                                menuExpanded = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Действия",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = colors.glassSurfaceFallback
                    ) {
                        DropdownMenuItem(
                            text = { Text("Редактировать эпизод", color = colors.textPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = colors.textSecondary) },
                            onClick = {
                                menuExpanded = false
                                onEditEpisode()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Привязать приём", color = colors.textPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.Link, null, tint = colors.textSecondary) },
                            onClick = {
                                menuExpanded = false
                                onLinkVisit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Удалить", color = colors.terracotta) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = colors.terracotta) },
                            onClick = {
                                menuExpanded = false
                                onDeleteEpisode()
                            }
                        )
                    }
                }
            }

            // Course duration indicator: neutral chip "1 день" without full bar for single-day courses
            if (progressInfo != null) {
                if (progressInfo.second == 1) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.secondarySurface)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "1${CareFormatting.NBSP}день",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = colors.textSecondary
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = CareFormatting.dayProgress(progressInfo.first, progressInfo.second),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.primary
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(colors.secondarySurface)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progressInfo.third.coerceIn(0f, 1f))
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(colors.primary)
                            )
                        }
                    }
                }
            }

            if (schedules.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    schedules.forEach { sched ->
                        MedicationScheduleRow(
                            schedule = sched,
                            showStatusBadge = !sched.isActive,
                            onOpenDetail = { onOpenScheduleDetail(sched) },
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.secondarySurface.copy(alpha = 0.72f))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Soft tonal fill button (+ Препарат)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(colors.primary.copy(alpha = if (colors.isDark) 0.16f else 0.10f))
                        .clickable {
                            haptics.tick()
                            onAddMedication()
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Препарат",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primary,
                        maxLines = 1
                    )
                }

                // Quiet outline button (Завершить) without filled blue checkmark
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .border(0.75.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                        .clickable {
                            haptics.tick()
                            onCompleteEpisode()
                        },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Завершить",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun MedicationScheduleRow(
    schedule: MedicationSchedule,
    showStatusBadge: Boolean,
    onOpenDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val today = remember { LocalDate.now().toEpochDay() }
    val displayState = remember(schedule.isActive, schedule.endDateEpochDay, today) {
        resolveMedicationDisplayState(schedule, today)
    }

    val timesText = remember(schedule.pattern, schedule.intervalHours, schedule.intervalDays, schedule.timesOfDayMinutes) {
        when (schedule.pattern) {
            SchedulePattern.INTERVAL_HOURS -> CareFormatting.everyHours(schedule.intervalHours ?: 12)
            SchedulePattern.EVERY_N_DAYS -> {
                val base = CareFormatting.everyDays(schedule.intervalDays ?: 2)
                val t = schedule.timesOfDayMinutes.sorted().joinToString(", ") { "%02d:%02d".format(it / 60, it % 60) }
                if (t.isNotBlank()) "$base · $t" else base
            }
            SchedulePattern.DAILY_FIXED_TIMES -> schedule.timesOfDayMinutes.sorted().joinToString(", ") { "%02d:%02d".format(it / 60, it % 60) }
        }
    }

    // Subtitle: only time + informative route / numeric dose (hide "Другое", never duplicate title)
    val subtitleText = remember(schedule, timesText) {
        val cleanDose = resolveCleanDosageDisplay(schedule).takeIf {
            !it.equals("По назначениям", ignoreCase = true)
        }
        val routeLabel = schedule.route.takeIf { it != MedicationRoute.OTHER }?.labelRu
        listOfNotNull(
            timesText.takeIf { it.isNotBlank() },
            routeLabel,
            cleanDose
        ).joinToString(" · ")
    }

    val isCritical = schedule.priority == ReminderPriority.CRITICAL

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                haptics.tick()
                onOpenDetail()
            },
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
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (schedule.isActive) colors.textPrimary else colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (isCritical) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.terracotta.copy(alpha = if (colors.isDark) 0.22f else 0.12f))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "Крит.",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.terracotta
                        )
                    }
                }
            }
            if (subtitleText.isNotBlank()) {
                Text(
                    text = CareFormatting.withNbspUnits(subtitleText),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (showStatusBadge && displayState != MedicationDisplayState.ACTIVE) {
            val statusBg = when (displayState) {
                MedicationDisplayState.PAUSED -> colors.honeyBg
                else -> colors.surfaceLevel3
            }
            val statusFg = when (displayState) {
                MedicationDisplayState.PAUSED -> colors.honeyText
                else -> colors.textSecondary
            }
            Text(
                text = if (displayState == MedicationDisplayState.PAUSED) "Пауза" else "Завершён",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = statusFg,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(statusBg)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.textSecondary.copy(alpha = 0.6f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreventativeCard(
    record: PreventativeRecord,
    onOpenDetail: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val adminDate = remember(record.administeredAt) {
        Instant.ofEpochMilli(record.administeredAt).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    val nextDate = remember(record.nextDueDateEpochDay) {
        record.nextDueDateEpochDay?.let { LocalDate.ofEpochDay(it) }
    }
    val stickerFile = remember(record.stickerPhotoPath) {
        record.stickerPhotoPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
    }

    // Line 2: Category · [№ batch ·] date (no duplicate title, no "Внесено из ветпаспорта")
    val metaLine = remember(record.type, record.batchNumber, adminDate) {
        buildList {
            add(record.type.labelRu)
            if (record.type == PreventativeType.VACCINATION && !record.batchNumber.isNullOrBlank()) {
                add("№${CareFormatting.NBSP}${record.batchNumber.removePrefix("№").trim()}")
            }
            add(formatShortDateRu(adminDate))
        }.joinToString(" · ")
    }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                haptics.tick()
                onOpenDetail()
            },
        cornerRadius = PetPulseRadii.Card
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Fixed 48x48 dp rounded-12 slot so text never shifts left
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.secondarySurface),
                contentAlignment = Alignment.Center
            ) {
                if (stickerFile != null) {
                    AsyncImage(
                        model = stickerFile,
                        contentDescription = "Наклейка вакцины",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = preventativeCategoryIcon(record.type),
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = CareFormatting.withNbspUnits(record.title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = CareFormatting.withNbspUnits(metaLine),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (nextDate != null || record.isRabies) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (nextDate != null) {
                            TinyChip(text = "След. ${formatShortDateRu(nextDate)}", isAccent = true)
                        }
                        if (record.isRabies) {
                            TinyChip(text = "Бешенство")
                        }
                    }
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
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
    onDelete: () -> Unit = {},
    onDeductDay: () -> Unit,
    onFinishTemporary: (() -> Unit)? = null,
    onAdjustDay: (epochDay: Long, existingGrams: Float?, existingFraction: Float?) -> Unit = { _, _, _ -> }
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val isAllergy = profile.reaction == FoodReaction.ALLERGY_AVOID
    val today = remember { LocalDate.now() }
    val todayEpochDay = today.toEpochDay()
    val recentDays = remember(today) { (0L..4L).map { today.minusDays(it) } }

    // Check if today's daily norm is already logged (double-deduct protection)
    val todayDayLog = remember(recentLogs, profile.uuid, todayEpochDay) {
        recentLogs.firstOrNull { it.occurrenceKey == FoodFeedingLogic.dayOccurrenceKey(profile.uuid, todayEpochDay) }
    }
    val todayFeedLogs = remember(recentLogs, profile.uuid, todayEpochDay) {
        recentLogs.filter { it.occurrenceKey.startsWith("food:${profile.uuid}:$todayEpochDay:") }
    }
    val todayLoggedGrams = todayDayLog?.actualAmountGrams
        ?: todayFeedLogs.takeIf { it.any { l -> l.actualAmountGrams != null } }
            ?.sumOf { (it.actualAmountGrams ?: 0f).toDouble() }?.toFloat()
    val isTodayNormLogged = todayLoggedGrams != null && todayLoggedGrams >= profile.dailyAmount * 0.99f

    val hasPackWeight = profile.packWeightGrams != null && profile.packWeightGrams > 0f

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
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = profile.brandName,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    val subtitle = listOfNotNull(
                        profile.flavorOrType,
                        "${formatShortNum(profile.dailyAmount)}${CareFormatting.NBSP}${profile.amountUnit.symbolRu}/день"
                    ).joinToString(" · ")
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassIconButton(
                        icon = Icons.Rounded.Edit,
                        contentDescription = "Редактировать",
                        size = 40.dp,
                        onClick = onEdit
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.DeleteOutline,
                        contentDescription = "Удалить корм",
                        size = 40.dp,
                        tint = colors.terracotta,
                        onClick = onDelete
                    )
                }
            }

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
                    TinyChip(
                        text = profile.reaction.labelRu,
                        isDanger = isAllergy,
                        isAccent = profile.reaction == FoodReaction.GOOD
                    )
                }
                val metaParts = buildList {
                    if (profile.feedingTimesMinutes.isNotEmpty()) {
                        add(profile.feedingTimesMinutes.sorted().joinToString(", ") { "%02d:%02d".format(it / 60, it % 60) })
                    }
                    if (profile.autoDeductEnabled) {
                        add("авто")
                    }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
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
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    val remainingText = "${formatThousandsRu(FoodFeedingLogic.roundGramsInt(estimate.remainingGrams))}${CareFormatting.NBSP}г"
                    val stockLabel = if (hasPackWeight) {
                        val packText = "${formatThousandsRu(FoodFeedingLogic.roundGramsInt(profile.packWeightGrams!!))}${CareFormatting.NBSP}г"
                        "$remainingText из $packText · ~${estimate.daysLeft}${CareFormatting.NBSP}дн."
                    } else {
                        "$remainingText · ~${estimate.daysLeft}${CareFormatting.NBSP}дн."
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stockLabel,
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

                    // Show progress bar only when pack weight context is set
                    if (hasPackWeight) {
                        val fraction = (estimate.remainingGrams / profile.packWeightGrams!!).coerceIn(0f, 1f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(colors.textSecondary.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(if (estimate.isLowStock) colors.honey else colors.primary)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isTodayNormLogged) {
                            // Calm state preventing accidental double deduction; opens portion sheet to adjust/add
                            GlassSecondaryButton(
                                text = "Норма списана",
                                leadingIcon = Icons.Rounded.Check,
                                tintColor = colors.textSecondary,
                                height = 44.dp,
                                horizontalPadding = 12.dp,
                                onClick = {
                                    haptics.tick()
                                    onAdjustDay(todayEpochDay, todayLoggedGrams, todayDayLog?.portionFraction)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            GlassPrimaryButton(
                                text = "Списать день (−${formatThousandsRu(FoodFeedingLogic.roundGramsInt(estimate.dailyGrams))}${CareFormatting.NBSP}г)",
                                height = 44.dp,
                                horizontalPadding = 12.dp,
                                onClick = onDeductDay,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        GlassSecondaryButton(
                            text = "Порция",
                            height = 44.dp,
                            horizontalPadding = 14.dp,
                            onClick = {
                                onAdjustDay(todayEpochDay, todayLoggedGrams, todayDayLog?.portionFraction)
                            }
                        )
                    }
                }
            }

            // Recent days portion tiles: distinct look for full norm vs partial vs empty
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Порция по дням",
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
                        val isComplete = loggedGrams != null && loggedGrams >= profile.dailyAmount * 0.99f
                        val isPartial = loggedGrams != null && !isComplete && loggedGrams > 0f
                        val dayLabel = when (idx) {
                            0 -> "Сегодня"
                            1 -> "Вчера"
                            else -> formatShortDateRu(date)
                        }
                        val valueLabel = when {
                            loggedGrams != null -> {
                                val preset = FoodFeedingLogic.fractionForPreset(loggedFraction)
                                val gText = "${FoodFeedingLogic.roundGramsInt(loggedGrams)}${CareFormatting.NBSP}${profile.amountUnit.symbolRu}"
                                when {
                                    isPartial && preset != null && preset != "1" -> "$preset · $gText"
                                    else -> gText
                                }
                            }
                            else -> "—"
                        }
                        val tileBg = when {
                            isComplete -> colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                            isPartial -> colors.secondarySurface
                            else -> colors.secondarySurface.copy(alpha = 0.6f)
                        }
                        val tileBorder = when {
                            isComplete -> colors.primary.copy(alpha = 0.45f)
                            isPartial -> colors.glassBorder
                            else -> Color.Transparent
                        }

                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(tileBg)
                                .then(
                                    if (tileBorder != Color.Transparent) {
                                        Modifier.border(0.75.dp, tileBorder, RoundedCornerShape(PetPulseRadii.Medium))
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onAdjustDay(epochDay, loggedGrams, loggedFraction) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                if (isComplete) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(
                                    text = dayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isComplete) colors.primary else colors.textSecondary,
                                    maxLines = 1
                                )
                            }
                            if (loggedGrams != null) {
                                Text(
                                    text = valueLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isComplete) colors.primary else colors.textPrimary,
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
    onEdit: () -> Unit,
    onDelete: () -> Unit = {}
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
                            text = "Остаток: ${formatThousandsRu(FoodFeedingLogic.roundGramsInt(it.remainingGrams))}${CareFormatting.NBSP}г · на паузе",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = colors.textSecondary
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.canvas.copy(alpha = 0.6f))
                            .clickable(onClick = onEdit),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Редактировать", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.terracotta.copy(alpha = if (colors.isDark) 0.18f else 0.10f))
                            .clickable(onClick = onDelete),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить корм", tint = colors.terracotta, modifier = Modifier.size(18.dp))
                    }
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
                    "Старый: ${plan.oldPercent}% (${formatShortNum(plan.oldGrams)}${CareFormatting.NBSP}г) · " +
                        "Новый: ${plan.newPercent}% (${formatShortNum(plan.newGrams)}${CareFormatting.NBSP}г)"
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
                text = "След. $nextLabel",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.12f))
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
        isDanger -> colors.terracotta.copy(alpha = if (colors.isDark) 0.22f else 0.12f)
        isHoney -> colors.honeyBg
        isAccent -> colors.primary.copy(alpha = if (colors.isDark) 0.20f else 0.12f)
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
