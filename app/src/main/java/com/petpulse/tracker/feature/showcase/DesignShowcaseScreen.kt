package com.petpulse.tracker.feature.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.OrganicMeshBackground
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.preferences.HandednessMode
import com.petpulse.tracker.core.preferences.PresetCities
import com.petpulse.tracker.core.preferences.ThemeMode
import com.petpulse.tracker.core.ui.components.AmbidextrousSwipeCard
import com.petpulse.tracker.core.ui.components.CalendarMarkerKind
import com.petpulse.tracker.core.ui.components.DockTab
import com.petpulse.tracker.core.ui.components.DosageUnit
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassToastHost
import com.petpulse.tracker.core.ui.components.HandednessLogic
import com.petpulse.tracker.core.ui.components.MicroDosageLogic
import com.petpulse.tracker.core.ui.components.MicroDosageStepper
import com.petpulse.tracker.core.ui.components.PrecisionRulerPicker
import com.petpulse.tracker.core.ui.components.RadialQuickAction
import com.petpulse.tracker.core.ui.components.SymmetricBottomDock
import com.petpulse.tracker.core.ui.components.WheelTimePickerSheet
import com.petpulse.tracker.core.ui.components.rememberGlassToastState
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesignShowcaseScreen(
    viewModel: ShowcaseViewModel = hiltViewModel()
) {
    val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val toastState = rememberGlassToastState()

    var selectedTab by remember { mutableStateOf(DockTab.TODAY) }
    var tasks by remember { mutableStateOf(ShowcaseSeed.defaultTasks()) }

    var selectedSpecies by remember { mutableStateOf(DemoSpecies.RAT) }
    var temperature by remember { mutableFloatStateOf(selectedSpecies.defaultTemp) }
    var weight by remember { mutableFloatStateOf(selectedSpecies.defaultWeight) }

    var pickedTime by remember { mutableStateOf(LocalTime.of(14, 0)) }
    var pickedDate by remember { mutableStateOf(LocalDate.now()) }
    var dosageValue by remember { mutableDoubleStateOf(0.05) }
    var dosageUnit by remember { mutableStateOf(DosageUnit.ML) }

    var showTimeSheet by remember { mutableStateOf(false) }
    var showCalendarSheet by remember { mutableStateOf(false) }
    var showDosageSheet by remember { mutableStateOf(false) }
    var showCitySheet by remember { mutableStateOf(false) }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("ru")) }
    val demoMarkers = remember {
        val today = LocalDate.now()
        mapOf(
            today to listOf(CalendarMarkerKind.MEDICATION),
            today.plusDays(2) to listOf(CalendarMarkerKind.VACCINE, CalendarMarkerKind.MEDICATION),
            today.plusDays(5) to listOf(CalendarMarkerKind.VISIT),
            today.minusDays(3) to listOf(CalendarMarkerKind.MEDICATION),
            today.plusDays(9) to listOf(CalendarMarkerKind.VACCINE)
        )
    }

    OrganicMeshBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(top = 16.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header (no mandatory action buttons in top corners)
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Pets,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "PetPulse",
                                style = MaterialTheme.typography.headlineMedium,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(colors.honeyBg)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Этап 1",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.honeyText
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Интерактивная витрина дизайн-системы, жестов и кастомных пикеров",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }

                // Preferences block: Theme, Handedness, City (DataStore)
                item {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SectionTitle("Оформление и эргономика")

                            SegmentedOptionRow(
                                options = ThemeMode.entries,
                                selected = prefs.themeMode,
                                labelOf = { it.labelRu },
                                onSelect = { mode ->
                                    haptics.tick()
                                    viewModel.setThemeMode(mode)
                                }
                            )

                            SegmentedOptionRow(
                                options = HandednessMode.entries,
                                selected = prefs.handednessMode,
                                labelOf = { it.labelRu },
                                onSelect = { mode ->
                                    haptics.tick()
                                    viewModel.setHandednessMode(mode)
                                    toastState.show("Режим: ${mode.labelRu}")
                                }
                            )

                            // City picker trigger
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                    .background(colors.secondarySurface)
                                    .clickable {
                                        haptics.tick()
                                        showCitySheet = true
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationCity,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Город ветклиник",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                    Text(
                                        text = prefs.selectedCity.ifBlank { "Не выбран — нажмите для выбора" },
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        color = if (prefs.selectedCity.isBlank()) colors.textSecondary else colors.textPrimary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textSecondary
                                )
                            }
                        }
                    }
                }

                // Swipe cards section header
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    ) {
                        SectionTitle("Задачи дня (Ambidextrous Swipe)")
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${HandednessLogic.swipeHint(prefs.handednessMode)} · удержание — панель действий",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }

                // 3 live demo tasks
                items(count = tasks.size, key = { tasks[it].id }) { idx ->
                    val task = tasks[idx]
                    AmbidextrousSwipeCard(
                        title = task.title,
                        subtitle = task.subtitle,
                        timeBadge = task.timeBadge,
                        completed = task.completed,
                        handednessMode = prefs.handednessMode,
                        onComplete = {
                            val prev = task
                            val updated = task.copy(completed = !task.completed, skipped = false)
                            tasks = tasks.map { if (it.id == task.id) updated else it }
                            val msg = if (updated.completed) "Выполнено: ${task.title}" else "Возвращено: ${task.title}"
                            toastState.show(msg, actionLabel = "Отменить") {
                                tasks = tasks.map { if (it.id == prev.id) prev else it }
                            }
                        },
                        onSnoozeOneHour = {
                            val prev = task
                            val shifted = task.copy(time = task.time.plusHours(1), skipped = false)
                            tasks = tasks.map { if (it.id == task.id) shifted else it }
                            toastState.show("Перенесено на ${shifted.timeBadge}", actionLabel = "Отменить") {
                                tasks = tasks.map { if (it.id == prev.id) prev else it }
                            }
                        },
                        onSkip = {
                            val prev = task
                            val skipped = task.copy(completed = false, skipped = true)
                            tasks = tasks.map { if (it.id == task.id) skipped else it }
                            toastState.show("Пропущено: ${task.title}", actionLabel = "Отменить") {
                                tasks = tasks.map { if (it.id == prev.id) prev else it }
                            }
                        }
                    )
                }

                // Species & PrecisionRulerPicker section
                item {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Column {
                                SectionTitle("Линейка норм по виду")
                                Text(
                                    text = "Питомец: ${selectedSpecies.petName} — зелёная зона адаптируется автоматически",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }

                            SegmentedOptionRow(
                                options = DemoSpecies.entries,
                                selected = selectedSpecies,
                                labelOf = { it.labelRu },
                                onSelect = { species ->
                                    haptics.tick()
                                    selectedSpecies = species
                                    temperature = species.defaultTemp
                                    weight = species.defaultWeight
                                }
                            )

                            PrecisionRulerPicker(
                                label = "Температура тела",
                                value = temperature,
                                minValue = selectedSpecies.tempMin,
                                maxValue = selectedSpecies.tempMax,
                                step = selectedSpecies.tempStep,
                                unit = "°C",
                                normalRange = selectedSpecies.tempNormalRange,
                                majorEvery = 10,
                                decimals = 1,
                                onValueChange = { temperature = it }
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(colors.glassBorder)
                            )

                            PrecisionRulerPicker(
                                label = "Вес питомца",
                                value = weight,
                                minValue = selectedSpecies.weightMin,
                                maxValue = selectedSpecies.weightMax,
                                step = selectedSpecies.weightStep,
                                unit = selectedSpecies.weightUnit,
                                normalRange = selectedSpecies.weightNormalRange,
                                majorEvery = selectedSpecies.weightMajorEvery,
                                decimals = if (selectedSpecies.weightStep >= 1f) 0 else 2,
                                onValueChange = { weight = it }
                            )
                        }
                    }
                }

                // Bottom-sheet custom pickers launcher
                item {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SectionTitle("Кастомные шторки и пикеры")

                            PickerLaunchRow(
                                icon = Icons.Rounded.Schedule,
                                title = "Wheel TimePicker",
                                value = "%02d:%02d".format(pickedTime.hour, pickedTime.minute),
                                onClick = {
                                    haptics.tick()
                                    showTimeSheet = true
                                }
                            )

                            PickerLaunchRow(
                                icon = Icons.Rounded.CalendarMonth,
                                title = "Glass Calendar",
                                value = pickedDate.format(dateFormatter),
                                onClick = {
                                    haptics.tick()
                                    showCalendarSheet = true
                                }
                            )

                            PickerLaunchRow(
                                icon = Icons.Rounded.Medication,
                                title = "Micro-Dosage Stepper",
                                value = MicroDosageLogic.formatWithUnit(dosageValue, dosageUnit),
                                onClick = {
                                    haptics.tick()
                                    showDosageSheet = true
                                }
                            )
                        }
                    }
                }

                // Dock radial hint card
                item {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        tintColor = colors.secondarySurface.copy(alpha = 0.78f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TouchApp,
                                contentDescription = null,
                                tint = colors.honey,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Удерживайте кнопку «+» в нижнем доке и потяните палец к иконке, чтобы открыть веер быстрых замеров.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Floating Glass Toast Island directly above the dock
            GlassToastHost(
                toastState = toastState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 112.dp)
            )

            // Symmetric floating glass dock with Radial Arc Menu
            SymmetricBottomDock(
                selectedTab = selectedTab,
                onTabSelected = { tab ->
                    selectedTab = tab
                    toastState.show("Раздел «${tab.labelRu}» (будет на следующих этапах)")
                },
                onQuickAddClick = {
                    toastState.show("Быстрое действие «+»")
                    showDosageSheet = true
                },
                onRadialAction = { action ->
                    when (action) {
                        RadialQuickAction.DOSAGE -> {
                            toastState.show("Веер: ${action.labelRu}")
                            showDosageSheet = true
                        }
                        RadialQuickAction.WEIGHT,
                        RadialQuickAction.TEMPERATURE,
                        RadialQuickAction.SYMPTOM -> {
                            toastState.show("Выбрано из веера: ${action.labelRu}")
                        }
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )

            // Custom bottom sheets (0% system dialogs)
            WheelTimePickerSheet(
                visible = showTimeSheet,
                initialTime = pickedTime,
                onDismiss = { showTimeSheet = false },
                onConfirm = { newTime ->
                    pickedTime = newTime
                    showTimeSheet = false
                    toastState.show("Время выбрано: %02d:%02d".format(newTime.hour, newTime.minute))
                }
            )

            GlassCalendarSheet(
                visible = showCalendarSheet,
                initialDate = pickedDate,
                markers = demoMarkers,
                onDismiss = { showCalendarSheet = false },
                onConfirm = { newDate ->
                    pickedDate = newDate
                    showCalendarSheet = false
                    toastState.show("Дата выбрана: ${newDate.format(dateFormatter)}")
                }
            )

            GlassBottomSheet(
                visible = showDosageSheet,
                onDismiss = { showDosageSheet = false }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Микродозировка",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    MicroDosageStepper(
                        value = dosageValue,
                        unit = dosageUnit,
                        onDosageChange = { newValue, newUnit ->
                            dosageValue = newValue
                            dosageUnit = newUnit
                        }
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.primary)
                            .clickable {
                                haptics.confirm()
                                showDosageSheet = false
                                toastState.show("Доза: ${MicroDosageLogic.formatWithUnit(dosageValue, dosageUnit)}")
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Сохранить дозу",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                            color = colors.onPrimary
                        )
                    }
                }
            }

            CityPickerSheet(
                visible = showCitySheet,
                currentCity = prefs.selectedCity,
                onDismiss = { showCitySheet = false },
                onConfirm = { city ->
                    viewModel.setSelectedCity(city)
                    showCitySheet = false
                    toastState.show(
                        if (city.isBlank()) "Город сброшен" else "Город сохранён: $city"
                    )
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CityPickerSheet(
    visible: Boolean,
    currentCity: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    var query by remember(visible, currentCity) { mutableStateOf(currentCity) }
    val filtered = remember(query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) PresetCities.majorRussianCities
        else PresetCities.majorRussianCities.filter { it.contains(trimmed, ignoreCase = true) }
    }

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Город ветклиник",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                    .background(colors.secondarySurface)
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Введите свой город...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filtered.take(12).forEach { city ->
                    val selected = city.equals(query.trim(), ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(if (selected) colors.primary else colors.secondarySurface)
                            .border(
                                width = 1.dp,
                                color = if (selected) colors.primary else colors.glassBorder,
                                shape = RoundedCornerShape(PetPulseRadii.Pill)
                            )
                            .clickable {
                                haptics.tick()
                                query = city
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = city,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) colors.onPrimary else colors.textPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(colors.primary)
                    .clickable {
                        haptics.confirm()
                        onConfirm(query.trim())
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Сохранить город",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                    color = colors.onPrimary
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = PetPulseTheme.colors.textPrimary
    )
}

@Composable
private fun <T> SegmentedOptionRow(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(colors.secondarySurface)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(if (isSelected) colors.primary else colors.canvas.copy(alpha = 0f))
                    .clickable { onSelect(option) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelOf(option),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (isSelected) colors.onPrimary else colors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PickerLaunchRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(colors.secondarySurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                .background(colors.honeyBg)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.honeyText
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = colors.textSecondary
        )
    }
}
