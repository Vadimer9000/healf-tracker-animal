package com.petpulse.tracker.feature.main

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Thermostat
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petpulse.tracker.core.designsystem.OrganicMeshBackground
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.ui.components.DockTab
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.GlassToastHost
import com.petpulse.tracker.core.ui.components.RadialQuickAction
import com.petpulse.tracker.core.ui.components.SymmetricBottomDock
import com.petpulse.tracker.core.ui.components.rememberGlassToastState
import com.petpulse.tracker.feature.care.CarePlaceholderScreen
import com.petpulse.tracker.feature.medcard.MedcardScreen
import com.petpulse.tracker.feature.pet.PetProfileScreen
import com.petpulse.tracker.feature.pet.VetEmergencyCardSheet
import com.petpulse.tracker.feature.pet.wizard.AddEditPetSheet
import com.petpulse.tracker.feature.settings.SettingsSheet
import com.petpulse.tracker.feature.today.PetFilterPillBar
import com.petpulse.tracker.feature.today.TodayScreen
import com.petpulse.tracker.feature.vitals.AddSymptomSheet
import com.petpulse.tracker.feature.vitals.AddTemperatureSheet
import com.petpulse.tracker.feature.vitals.AddWeightSheet
import com.petpulse.tracker.feature.vitals.BreathingCounterSheet
import com.petpulse.tracker.feature.vitals.PhotoViewerSheet
import com.petpulse.tracker.feature.vitals.VitalSheetType

@Composable
fun MainAppShell(
    viewModel: MainAppViewModel,
    onOpenShowcase: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val toastState = rememberGlassToastState()

    var showQuickAddSheet by remember { mutableStateOf(false) }
    var showAddEditSheet by remember { mutableStateOf(false) }
    var editingPet by remember { mutableStateOf<Pet?>(null) }
    var emergencyCardPet by remember { mutableStateOf<Pet?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var petPendingDelete by remember { mutableStateOf<Pet?>(null) }
    var petPendingArchive by remember { mutableStateOf<Pet?>(null) }
    var activeVitalSheet by remember { mutableStateOf<VitalSheetType?>(null) }
    var vitalSheetPetUuid by remember { mutableStateOf<String?>(null) }
    var viewingPhotoPath by remember { mutableStateOf<String?>(null) }

    val openAddWizard: () -> Unit = {
        editingPet = null
        showAddEditSheet = true
    }

    val openEditWizard: (Pet) -> Unit = { pet ->
        editingPet = pet
        showAddEditSheet = true
    }

    val openVitalForPet: (VitalSheetType, Pet?) -> Unit = { sheetType, pet ->
        if (pet == null) {
            toastState.show("Сначала добавьте питомца")
            openAddWizard()
        } else {
            vitalSheetPetUuid = pet.uuid
            activeVitalSheet = sheetType
        }
    }

    val vitalTargetPet = vitalSheetPetUuid?.let { id ->
        state.pets.firstOrNull { it.uuid == id }
    } ?: state.activePet

    OrganicMeshBackground(accentColorIndex = state.activeMeshAccentIndex) {
        Box(modifier = Modifier.fillMaxSize()) {
            Crossfade(
                targetState = state.selectedTab,
                animationSpec = tween(durationMillis = 220),
                label = "mainTabContent"
            ) { tab ->
                when (tab) {
                    DockTab.TODAY -> TodayScreen(
                        pets = state.pets,
                        selectedFilterPetUuid = state.todayFilterPetUuid,
                        onOpenSettings = { showSettingsSheet = true },
                        onAddPetClick = openAddWizard,
                        onPetCardClick = { pet ->
                            viewModel.selectPet(pet.uuid)
                            viewModel.selectTab(DockTab.PET)
                        }
                    )

                    DockTab.PET -> PetProfileScreen(
                        pets = state.pets,
                        selectedPetUuid = state.selectedPetUuid,
                        weightAnalysesByPet = state.weightAnalysesByPet,
                        onPetSwiped = { pet ->
                            if (pet.uuid != state.selectedPetUuid) {
                                viewModel.selectPet(pet.uuid)
                            }
                        },
                        onAddPetClick = openAddWizard,
                        onEditPetClick = openEditWizard,
                        onOpenEmergencyCard = { pet -> emergencyCardPet = pet },
                        onOpenVitalSheet = { sheetType, pet -> openVitalForPet(sheetType, pet) },
                        onArchivePetClick = { pet -> petPendingArchive = pet },
                        onDeletePetClick = { pet -> petPendingDelete = pet }
                    )

                    DockTab.MEDCARD -> MedcardScreen(
                        toastState = toastState,
                        onAddPetClick = openAddWizard,
                        onOpenVitalSheet = { sheetType, pet -> openVitalForPet(sheetType, pet) },
                        onViewPhoto = { path -> viewingPhotoPath = path }
                    )

                    DockTab.CARE -> CarePlaceholderScreen(
                        activePet = state.activePet,
                        selectedCity = state.userPreferences.selectedCity
                    )
                }
            }

            // Floating thumb-zone pet filter pill directly above SymmetricBottomDock on Today tab
            if (state.selectedTab == DockTab.TODAY && state.pets.isNotEmpty()) {
                PetFilterPillBar(
                    pets = state.pets,
                    selectedFilterPetUuid = state.todayFilterPetUuid,
                    onSelectFilter = viewModel::setTodayFilter,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 96.dp)
                )
            }

            // Glass Toast positioned cleanly above dock (and above filter pill on Today)
            val toastBottomPadding = if (state.selectedTab == DockTab.TODAY && state.pets.isNotEmpty()) {
                156.dp
            } else {
                104.dp
            }
            GlassToastHost(
                toastState = toastState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = toastBottomPadding)
            )

            // Main floating bottom dock
            SymmetricBottomDock(
                selectedTab = state.selectedTab,
                onTabSelected = viewModel::selectTab,
                onQuickAddClick = { showQuickAddSheet = true },
                onRadialAction = { action ->
                    when (action) {
                        RadialQuickAction.WEIGHT -> openVitalForPet(VitalSheetType.WEIGHT, state.activePet)
                        RadialQuickAction.TEMPERATURE -> openVitalForPet(VitalSheetType.TEMPERATURE, state.activePet)
                        RadialQuickAction.SYMPTOM -> openVitalForPet(VitalSheetType.SYMPTOM, state.activePet)
                        RadialQuickAction.DOSAGE -> toastState.show("Лечение и расписание — Этап 4")
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )

            // Quick-add actions sheet (opened by short tap on +)
            QuickAddSheet(
                visible = showQuickAddSheet,
                onDismiss = { showQuickAddSheet = false },
                onAddPet = {
                    showQuickAddSheet = false
                    openAddWizard()
                },
                onOpenVital = { sheetType ->
                    showQuickAddSheet = false
                    openVitalForPet(sheetType, state.activePet)
                },
                onMedicationUpcoming = {
                    showQuickAddSheet = false
                    toastState.show("Лечение и расписание — Этап 4")
                }
            )

            // Settings sheet
            SettingsSheet(
                visible = showSettingsSheet,
                preferences = state.userPreferences,
                onDismiss = { showSettingsSheet = false },
                onThemeModeChange = viewModel::setThemeMode,
                onHandednessChange = viewModel::setHandednessMode,
                onCitySelected = { city ->
                    viewModel.setSelectedCity(city)
                    toastState.show("Город сохранён: $city")
                },
                onOpenShowcase = onOpenShowcase
            )

            // Vet Emergency Card sheet
            val resolvedEmergencyPet = emergencyCardPet?.let { current ->
                state.pets.firstOrNull { it.uuid == current.uuid } ?: current
            }
            VetEmergencyCardSheet(
                visible = resolvedEmergencyPet != null,
                pet = resolvedEmergencyPet,
                weightAnalysis = resolvedEmergencyPet?.let { state.weightAnalysesByPet[it.uuid] },
                latestBreathing = resolvedEmergencyPet?.let { state.latestBreathingByPet[it.uuid] },
                recentSymptoms = resolvedEmergencyPet?.let { state.recentSymptomsByPet[it.uuid].orEmpty() }.orEmpty(),
                onDismiss = { emergencyCardPet = null },
                onChipCopied = { toastState.show("Номер чипа скопирован") }
            )

            // Archive confirmation sheet (no system AlertDialog)
            GlassBottomSheet(
                visible = petPendingArchive != null,
                onDismiss = { petPendingArchive = null }
            ) {
                val target = petPendingArchive ?: return@GlassBottomSheet
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Архивировать ${target.name}?",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Профиль скроется с главных вкладок, но данные останутся в локальной базе данных.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassSecondaryButton(
                            text = "Отмена",
                            onClick = { petPendingArchive = null },
                            modifier = Modifier.weight(1f)
                        )
                        GlassPrimaryButton(
                            text = "Архивировать",
                            onClick = {
                                haptics.confirm()
                                viewModel.archivePet(target) {
                                    petPendingArchive = null
                                    toastState.show("Профиль «${target.name}» архивирован")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Soft-delete confirmation sheet (no system AlertDialog)
            GlassBottomSheet(
                visible = petPendingDelete != null,
                onDismiss = { petPendingDelete = null }
            ) {
                val target = petPendingDelete ?: return@GlassBottomSheet
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = colors.terracotta,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "Удалить ${target.name}?",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                    }
                    Text(
                        text = "Профиль будет помечен как удалённый (soft-delete) и скрыт из списка питомцев.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassSecondaryButton(
                            text = "Отмена",
                            onClick = { petPendingDelete = null },
                            modifier = Modifier.weight(1f)
                        )
                        GlassPrimaryButton(
                            text = "Удалить",
                            containerColor = colors.terracotta,
                            contentColor = colors.onTerracotta,
                            onClick = {
                                haptics.warning()
                                viewModel.deletePet(target) {
                                    petPendingDelete = null
                                    toastState.show("Питомец «${target.name}» удалён")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3-step Add / Edit Pet Wizard
            AddEditPetSheet(
                visible = showAddEditSheet,
                editingPet = editingPet,
                nextAccentIndex = state.pets.size,
                onDismiss = { showAddEditSheet = false },
                onSave = { draft, photoUri ->
                    viewModel.savePet(draft, photoUri) { _, isNew ->
                        showAddEditSheet = false
                        editingPet = null
                        viewModel.selectTab(DockTab.PET)
                        toastState.show(if (isNew) "Питомец добавлен" else "Профиль обновлён")
                    }
                }
            )

            // Quick-entry Vitals sheets (Stage 3)
            AddWeightSheet(
                visible = activeVitalSheet == VitalSheetType.WEIGHT,
                pet = vitalTargetPet,
                weightHistory = vitalTargetPet?.let { state.weightsByPet[it.uuid].orEmpty() }.orEmpty(),
                onDismiss = { activeVitalSheet = null },
                onSave = { weightGrams, recordedAt, note ->
                    val target = vitalTargetPet ?: return@AddWeightSheet
                    viewModel.saveWeight(target.uuid, weightGrams, recordedAt, note) {
                        activeVitalSheet = null
                        toastState.show("Вес сохранён")
                    }
                }
            )

            AddTemperatureSheet(
                visible = activeVitalSheet == VitalSheetType.TEMPERATURE,
                pet = vitalTargetPet,
                onDismiss = { activeVitalSheet = null },
                onSave = { tempCelsius, site, recordedAt, note ->
                    val target = vitalTargetPet ?: return@AddTemperatureSheet
                    viewModel.saveTemperature(target.uuid, tempCelsius, site, recordedAt, note) {
                        activeVitalSheet = null
                        toastState.show("Температура сохранена")
                    }
                }
            )

            BreathingCounterSheet(
                visible = activeVitalSheet == VitalSheetType.BREATHING,
                pet = vitalTargetPet,
                onDismiss = { activeVitalSheet = null },
                onSave = { bpm, durationSec, tapCount, isSleeping, recordedAt, note ->
                    val target = vitalTargetPet ?: return@BreathingCounterSheet
                    viewModel.saveBreathing(target.uuid, bpm, durationSec, tapCount, isSleeping, recordedAt, note) {
                        activeVitalSheet = null
                        toastState.show("ЧДД сохранено: $bpm/мин")
                    }
                }
            )

            AddSymptomSheet(
                visible = activeVitalSheet == VitalSheetType.SYMPTOM,
                pet = vitalTargetPet,
                onDismiss = { activeVitalSheet = null },
                onSave = { tags, severity, description, photoUris, recordedAt ->
                    val target = vitalTargetPet ?: return@AddSymptomSheet
                    viewModel.saveSymptom(target.uuid, tags, severity, description, photoUris, recordedAt) {
                        activeVitalSheet = null
                        toastState.show("Симптом записан")
                    }
                }
            )

            // Full-screen symptom photo viewer with pinch-to-zoom & swipe-down dismiss
            PhotoViewerSheet(
                photoPath = viewingPhotoPath,
                onDismiss = { viewingPhotoPath = null }
            )
        }
    }
}

@Composable
private fun QuickAddSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onAddPet: () -> Unit,
    onOpenVital: (VitalSheetType) -> Unit,
    onMedicationUpcoming: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Быстрое добавление",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))

            QuickAddRow(
                icon = Icons.Rounded.MonitorWeight,
                title = "Вес",
                subtitle = "Точная линейка с расчётом тренда и тревоги",
                highlighted = true,
                onClick = {
                    haptics.tick()
                    onOpenVital(VitalSheetType.WEIGHT)
                }
            )
            QuickAddRow(
                icon = Icons.Rounded.Thermostat,
                title = "Температура",
                subtitle = "Сравнение с видовым диапазоном нормы",
                onClick = {
                    haptics.tick()
                    onOpenVital(VitalSheetType.TEMPERATURE)
                }
            )
            QuickAddRow(
                icon = Icons.Rounded.Air,
                title = "Счётчик ЧДД во сне",
                subtitle = "Таймер 30/60 сек, одна кнопка под палец",
                onClick = {
                    haptics.tick()
                    onOpenVital(VitalSheetType.BREATHING)
                }
            )
            QuickAddRow(
                icon = Icons.Rounded.ReportProblem,
                title = "Симптом",
                subtitle = "Теги для вида, тяжесть и до 3 фото",
                onClick = {
                    haptics.tick()
                    onOpenVital(VitalSheetType.SYMPTOM)
                }
            )
            QuickAddRow(
                icon = Icons.Rounded.Medication,
                title = "Лекарство",
                subtitle = "Лечение и расписание — Этап 4",
                onClick = {
                    haptics.tick()
                    onMedicationUpcoming()
                }
            )
            QuickAddRow(
                icon = Icons.Rounded.Pets,
                title = "Добавить питомца",
                subtitle = "Профиль, фото, видовые нормы и паспорт",
                onClick = {
                    haptics.confirm()
                    onAddPet()
                }
            )
        }
    }
}

@Composable
private fun QuickAddRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(
                if (highlighted) colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
                else colors.secondarySurface
            )
            .border(
                width = 1.dp,
                color = if (highlighted) colors.primary.copy(alpha = 0.45f) else colors.glassBorder,
                shape = RoundedCornerShape(PetPulseRadii.Medium)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(PetPulseRadii.Small))
                .background(if (highlighted) colors.primary else colors.canvas.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (highlighted) Icons.Rounded.Add else icon,
                contentDescription = null,
                tint = if (highlighted) colors.onPrimary else colors.textPrimary,
                modifier = Modifier.size(21.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
    }
}
