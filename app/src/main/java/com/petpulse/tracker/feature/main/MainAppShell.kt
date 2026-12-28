package com.petpulse.tracker.feature.main

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petpulse.tracker.BuildConfig
import com.petpulse.tracker.core.designsystem.OrganicMeshBackground
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.care.CareTaskItem
import com.petpulse.tracker.core.domain.care.FoodFeedingLogic
import com.petpulse.tracker.core.export.backup.PetPulseBackupPayload
import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.CustomMetricRecord
import com.petpulse.tracker.core.model.FoodAmountUnit
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.monetization.AdConfig
import com.petpulse.tracker.core.monetization.PremiumBenefitsSheet
import com.petpulse.tracker.core.preferences.PremiumPolicy
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.model.TemperatureRecord
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightRecord
import com.petpulse.tracker.core.ui.components.ConfirmActionSheet
import com.petpulse.tracker.core.ui.components.DockTab
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.GlassToastHost
import com.petpulse.tracker.core.ui.components.PetAvatar
import com.petpulse.tracker.core.ui.components.RadialQuickAction
import com.petpulse.tracker.core.ui.components.SymmetricBottomDock
import com.petpulse.tracker.core.ui.components.rememberGlassToastState
import com.petpulse.tracker.feature.account.AccountCloudSheet
import com.petpulse.tracker.feature.account.AccountSettingsSheet
import com.petpulse.tracker.feature.admin.AdminPanelSheet
import com.petpulse.tracker.feature.account.AccountViewModel
import com.petpulse.tracker.feature.account.HouseholdSheet
import com.petpulse.tracker.feature.ai.AiAssistantSheet
import com.petpulse.tracker.feature.ai.AiAssistantViewModel
import com.petpulse.tracker.feature.ai.AiSegment
import com.petpulse.tracker.feature.care.CareScreen
import com.petpulse.tracker.feature.care.CareSegment
import com.petpulse.tracker.feature.care.CareViewModel
import com.petpulse.tracker.feature.care.sheets.AddFoodProfileSheet
import com.petpulse.tracker.feature.care.sheets.AddPreventativeSheet
import com.petpulse.tracker.feature.care.sheets.AddTreatmentSheet
import com.petpulse.tracker.feature.care.sheets.EditEpisodeSheet
import com.petpulse.tracker.feature.care.sheets.LinkVisitToEpisodeSheet
import com.petpulse.tracker.feature.care.sheets.MedicationDetailSheet
import com.petpulse.tracker.feature.care.sheets.PortionAdjustSheet
import com.petpulse.tracker.feature.care.sheets.PreventativeDetailSheet
import com.petpulse.tracker.feature.care.sheets.SkipReasonSheet
import com.petpulse.tracker.feature.care.sheets.StartFoodTransitionSheet
import com.petpulse.tracker.feature.clinics.ClinicsViewModel
import com.petpulse.tracker.feature.clinics.sheets.AddEditClinicSheet
import com.petpulse.tracker.feature.clinics.sheets.AddEditDoctorSheet
import com.petpulse.tracker.feature.clinics.sheets.AddEditVisitSheet
import com.petpulse.tracker.feature.clinics.sheets.CityPickerSheet
import com.petpulse.tracker.feature.clinics.sheets.PdfExportSheet
import com.petpulse.tracker.feature.clinics.sheets.VisitDetailSheet
import com.petpulse.tracker.feature.medcard.MedcardMode
import com.petpulse.tracker.feature.medcard.MedcardScreen
import com.petpulse.tracker.feature.medcard.MedcardViewModel
import com.petpulse.tracker.feature.medcard.TimelineEntry
import com.petpulse.tracker.feature.medcard.openPdfWithFileProvider
import com.petpulse.tracker.feature.pet.PetProfileScreen
import com.petpulse.tracker.feature.pet.VetEmergencyCardSheet
import com.petpulse.tracker.feature.pet.wizard.AddEditPetSheet
import com.petpulse.tracker.feature.settings.BackupImportPreviewSheet
import com.petpulse.tracker.feature.settings.SettingsSheet
import com.petpulse.tracker.feature.today.PetFilterPillBar
import com.petpulse.tracker.feature.today.TodayScreen
import com.petpulse.tracker.feature.today.TodayViewModel
import com.petpulse.tracker.feature.vitals.AddCustomMetricRecordSheet
import com.petpulse.tracker.feature.vitals.AddEditCustomMetricSheet
import com.petpulse.tracker.feature.vitals.AddSymptomSheet
import com.petpulse.tracker.feature.vitals.AddTemperatureSheet
import com.petpulse.tracker.feature.vitals.AddWeightSheet
import com.petpulse.tracker.feature.vitals.BreathingCounterSheet
import com.petpulse.tracker.feature.vitals.PhotoViewerSheet
import com.petpulse.tracker.feature.vitals.VitalSheetType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MainAppShell(
    viewModel: MainAppViewModel,
    accountViewModel: AccountViewModel = hiltViewModel(),
    onOpenShowcase: () -> Unit,
    onOpenAiChat: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onOpenSupport: (openTicketsTab: Boolean) -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val todayViewModel: TodayViewModel = hiltViewModel()
    val todayState by todayViewModel.uiState.collectAsStateWithLifecycle()
    val careViewModel: CareViewModel = hiltViewModel()
    val careState by careViewModel.uiState.collectAsStateWithLifecycle()
    val clinicsViewModel: ClinicsViewModel = hiltViewModel()
    val clinicsState by clinicsViewModel.uiState.collectAsStateWithLifecycle()
    val accountState by accountViewModel.uiState.collectAsStateWithLifecycle()
    val aiViewModel: AiAssistantViewModel = hiltViewModel()
    val medcardViewModel: MedcardViewModel = hiltViewModel()
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val context = LocalContext.current
    val toastState = rememberGlassToastState()

    var showQuickAddSheet by remember { mutableStateOf(false) }
    var showAddEditSheet by remember { mutableStateOf(false) }
    var editingPet by remember { mutableStateOf<Pet?>(null) }
    var editPetExpandModules by remember { mutableStateOf(false) }
    var emergencyCardPet by remember { mutableStateOf<Pet?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var petPendingDelete by remember { mutableStateOf<Pet?>(null) }
    var petPendingArchive by remember { mutableStateOf<Pet?>(null) }
    var activeVitalSheet by remember { mutableStateOf<VitalSheetType?>(null) }
    var vitalSheetPetUuid by remember { mutableStateOf<String?>(null) }
    var editingWeightRecord by remember { mutableStateOf<WeightRecord?>(null) }
    var editingTempRecord by remember { mutableStateOf<TemperatureRecord?>(null) }
    var editingCustomRecord by remember { mutableStateOf<CustomMetricRecord?>(null) }
    var viewingPhotoPath by remember { mutableStateOf<String?>(null) }
    var taskPendingSkip by remember { mutableStateOf<CareTaskItem?>(null) }
    var showTreatmentSheet by remember { mutableStateOf(false) }
    var preselectedEpisodeUuid by remember { mutableStateOf<String?>(null) }
    var editingMedicationSchedule by remember { mutableStateOf<MedicationSchedule?>(null) }
    var detailMedicationUuid by remember { mutableStateOf<String?>(null) }
    var episodePendingComplete by remember { mutableStateOf<TreatmentEpisode?>(null) }
    var episodePendingEdit by remember { mutableStateOf<TreatmentEpisode?>(null) }
    var episodePendingLinkVisit by remember { mutableStateOf<TreatmentEpisode?>(null) }
    var episodePendingDelete by remember { mutableStateOf<TreatmentEpisode?>(null) }
    var detailPreventativeUuid by remember { mutableStateOf<String?>(null) }
    var detailVisitUuid by remember { mutableStateOf<String?>(null) }
    var detailVisitPet by remember { mutableStateOf<Pet?>(null) }
    var visitPendingDelete by remember { mutableStateOf<VetVisit?>(null) }
    var schedulePendingDelete by remember { mutableStateOf<MedicationSchedule?>(null) }
    var schedulePendingComplete by remember { mutableStateOf<MedicationSchedule?>(null) }
    var schedulePendingSplit by remember { mutableStateOf<Pair<MedicationSchedule, List<String>>?>(null) }
    var preventativePendingDelete by remember { mutableStateOf<PreventativeRecord?>(null) }
    var preventativePendingComplete by remember { mutableStateOf<PreventativeRecord?>(null) }
    var foodPendingDelete by remember { mutableStateOf<FoodProfile?>(null) }
    var clinicPendingDelete by remember { mutableStateOf<VetClinic?>(null) }
    var doctorPendingDelete by remember { mutableStateOf<VetDoctor?>(null) }
    var showPreventativeSheet by remember { mutableStateOf(false) }
    var initialPreventativeType by remember { mutableStateOf<PreventativeType?>(null) }
    var editingPreventative by remember { mutableStateOf<PreventativeRecord?>(null) }
    var showFoodSheet by remember { mutableStateOf(false) }
    var editingFoodProfile by remember { mutableStateOf<FoodProfile?>(null) }
    var showTransitionSheet by remember { mutableStateOf(false) }
    var taskPendingPortion by remember { mutableStateOf<CareTaskItem?>(null) }
    var dayPendingPortion by remember { mutableStateOf<Triple<FoodProfile, Long, Pair<Float?, Float?>>?>(null) }
    var showClinicSheet by remember { mutableStateOf(false) }
    var editingClinic by remember { mutableStateOf<VetClinic?>(null) }
    var showDoctorSheet by remember { mutableStateOf(false) }
    var editingDoctor by remember { mutableStateOf<VetDoctor?>(null) }
    var preselectedDoctorClinicUuid by remember { mutableStateOf<String?>(null) }
    var showVisitSheet by remember { mutableStateOf(false) }
    var editingVisit by remember { mutableStateOf<VetVisit?>(null) }
    var visitTargetPet by remember { mutableStateOf<Pet?>(null) }
    var showCityPickerSheet by remember { mutableStateOf(false) }
    var pdfExportPet by remember { mutableStateOf<Pet?>(null) }
    var pendingBackupPayload by remember { mutableStateOf<PetPulseBackupPayload?>(null) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showAccountSettingsSheet by remember { mutableStateOf(false) }
    var showAdminPanelSheet by remember { mutableStateOf(false) }
    var showPremiumBenefitsSheet by remember { mutableStateOf(false) }
    var showHouseholdSheet by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    var aiInitialSegment by remember { mutableStateOf(AiSegment.DOCUMENT) }
    var aiTargetPet by remember { mutableStateOf<Pet?>(null) }
    var medcardEntryPendingAction by remember { mutableStateOf<TimelineEntry?>(null) }
    var showCustomMetricSheet by remember { mutableStateOf(false) }
    var editingCustomMetric by remember { mutableStateOf<CustomMetricDefinition?>(null) }
    var customMetricTargetPet by remember { mutableStateOf<Pet?>(null) }
    var recordingCustomMetric by remember { mutableStateOf<Triple<Pet, CustomMetricDefinition, Float?>?>(null) }
    var customMetricPendingDelete by remember { mutableStateOf<CustomMetricDefinition?>(null) }
    var lastBackPressAt by remember { mutableLongStateOf(0L) }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(Unit) {
        careViewModel.runFoodAutoMaintenance()
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                careViewModel.runFoodAutoMaintenance()
                todayViewModel.refreshClock()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val hasActiveOverlay = showQuickAddSheet ||
        showAddEditSheet ||
        emergencyCardPet != null ||
        showSettingsSheet ||
        petPendingDelete != null ||
        petPendingArchive != null ||
        activeVitalSheet != null ||
        viewingPhotoPath != null ||
        taskPendingSkip != null ||
        taskPendingPortion != null ||
        dayPendingPortion != null ||
        showTreatmentSheet ||
        detailMedicationUuid != null ||
        episodePendingComplete != null ||
        episodePendingEdit != null ||
        episodePendingLinkVisit != null ||
        episodePendingDelete != null ||
        detailPreventativeUuid != null ||
        detailVisitUuid != null ||
        visitPendingDelete != null ||
        schedulePendingDelete != null ||
        schedulePendingComplete != null ||
        schedulePendingSplit != null ||
        preventativePendingDelete != null ||
        preventativePendingComplete != null ||
        foodPendingDelete != null ||
        clinicPendingDelete != null ||
        doctorPendingDelete != null ||
        showPreventativeSheet ||
        showFoodSheet ||
        showTransitionSheet ||
        showClinicSheet ||
        showDoctorSheet ||
        showVisitSheet ||
        showCityPickerSheet ||
        pdfExportPet != null ||
        pendingBackupPayload != null ||
        showAccountSheet ||
        showAccountSettingsSheet ||
        showAdminPanelSheet ||
        showPremiumBenefitsSheet ||
        showHouseholdSheet ||
        showAiSheet ||
        medcardEntryPendingAction != null ||
        showCustomMetricSheet ||
        recordingCustomMetric != null ||
        customMetricPendingDelete != null

    BackHandler(enabled = !hasActiveOverlay) {
        if (state.selectedTab != DockTab.TODAY) {
            lastBackPressAt = 0L
            viewModel.selectTab(DockTab.TODAY)
        } else {
            val now = System.currentTimeMillis()
            if (now - lastBackPressAt <= 2000L) {
                (context as? Activity)?.finish()
            } else {
                lastBackPressAt = now
                toastState.show(
                    text = "Нажмите «Назад» ещё раз для выхода",
                    durationMillis = 2000L
                )
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup(uri, BuildConfig.VERSION_NAME) { result ->
                result.fold(
                    onSuccess = { summary ->
                        val mediaNote = if (summary.mediaFilesCount > 0) ", ${summary.mediaFilesCount} файлов" else ""
                        toastState.show("Бэкап сохранён (${summary.petsCount} пит., ${summary.totalRecordsCount} зап.$mediaNote)")
                    },
                    onFailure = {
                        toastState.show("Ошибка экспорта бэкапа")
                    }
                )
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.parseBackup(uri) { result ->
                result.fold(
                    onSuccess = { payload ->
                        showSettingsSheet = false
                        pendingBackupPayload = payload
                    },
                    onFailure = {
                        toastState.show("Не удалось прочитать ZIP/JSON-бэкап")
                    }
                )
            }
        }
    }

    val openAddWizard: () -> Unit = {
        val totalPets = state.pets.size + state.archivedPets.size
        if (!PremiumPolicy.canCreatePet(accountState.session.isPremium, totalPets)) {
            toastState.show(PremiumPolicy.MSG_PET_LIMIT)
        } else {
            editingPet = null
            editPetExpandModules = false
            showAddEditSheet = true
        }
    }

    val openEditWizard: (Pet) -> Unit = { pet ->
        editingPet = pet
        editPetExpandModules = false
        showAddEditSheet = true
    }

    val openManageModulesWizard: (Pet) -> Unit = { pet ->
        editingPet = pet
        editPetExpandModules = true
        showAddEditSheet = true
    }

    val openVitalForPet: (VitalSheetType, Pet?) -> Unit = { sheetType, pet ->
        if (pet == null) {
            toastState.show("Сначала добавьте питомца")
            openAddWizard()
        } else if (sheetType == VitalSheetType.BREATHING && !PremiumPolicy.isBreathingAllowed(accountState.session.isPremium)) {
            toastState.show(PremiumPolicy.MSG_BREATHING_PREMIUM)
        } else {
            editingWeightRecord = null
            editingTempRecord = null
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
                        weightAnalysesByPet = state.weightAnalysesByPet,
                        toastState = toastState,
                        onOpenSettings = { showSettingsSheet = true },
                        onOpenAccount = { showAccountSheet = true },
                        onOpenAiChat = onOpenAiChat,
                        onOpenCalendar = onOpenCalendar,
                        isCloudActive = accountState.session.canUseCloudFeatures,
                        isPremium = accountState.session.isPremium,
                        showPromoBanner = AdConfig.shouldShowPromoBanner(
                            isPremium = accountState.session.isPremium,
                            dismissedUntilMs = state.userPreferences.promoBannerDismissedUntilMs
                        ),
                        onOpenPremiumDetails = { showPremiumBenefitsSheet = true },
                        onDismissPromoBanner = {
                            viewModel.dismissPromoBanner(AdConfig.PROMO_BANNER_DISMISS_MS)
                        },
                        onAddPetClick = openAddWizard,
                        onPetCardClick = { pet ->
                            viewModel.selectPet(pet.uuid)
                            viewModel.selectTab(DockTab.PET)
                        },
                        onRequestSkip = { task -> taskPendingSkip = task },
                        onRequestAdjustPortion = { task -> taskPendingPortion = task },
                        onRequestCompletePreventative = { rec -> preventativePendingComplete = rec },
                        onOpenCareTab = { viewModel.selectTab(DockTab.CARE) },
                        viewModel = todayViewModel
                    )

                    DockTab.PET -> PetProfileScreen(
                        pets = state.pets,
                        selectedPetUuid = state.selectedPetUuid,
                        weightAnalysesByPet = state.weightAnalysesByPet,
                        customMetricsByPet = state.customMetricsByPet,
                        latestCustomRecordsByMetric = state.latestCustomRecordsByMetric,
                        onPetSwiped = { pet ->
                            if (pet.uuid != state.selectedPetUuid) {
                                viewModel.selectPet(pet.uuid)
                            }
                        },
                        onAddPetClick = openAddWizard,
                        onEditPetClick = openEditWizard,
                        onOpenEmergencyCard = { pet -> emergencyCardPet = pet },
                        onOpenVitalSheet = { sheetType, pet -> openVitalForPet(sheetType, pet) },
                        onOpenCareModule = { module, pet ->
                            viewModel.selectPet(pet.uuid)
                            if (module == PetModule.VET_VISITS) {
                                medcardViewModel.setMode(MedcardMode.VISITS)
                                viewModel.selectTab(DockTab.MEDCARD)
                            } else {
                                val targetSegment = when (module) {
                                    PetModule.MEDICATIONS -> CareSegment.TREATMENT
                                    PetModule.FOOD -> CareSegment.FOOD
                                    else -> CareSegment.PREVENTATIVES
                                }
                                careViewModel.selectSegment(targetSegment)
                                viewModel.selectTab(DockTab.CARE)
                            }
                        },
                        onAddCustomMetricClick = { pet, editing ->
                            if (!PremiumPolicy.isCustomMetricsAllowed(accountState.session.isPremium)) {
                                toastState.show(PremiumPolicy.MSG_CUSTOM_METRICS_PREMIUM)
                            } else {
                                customMetricTargetPet = pet
                                editingCustomMetric = editing
                                showCustomMetricSheet = true
                            }
                        },
                        onRecordCustomMetricClick = { pet, def, lastVal ->
                            if (!PremiumPolicy.isCustomMetricsAllowed(accountState.session.isPremium)) {
                                toastState.show(PremiumPolicy.MSG_CUSTOM_METRICS_PREMIUM)
                            } else {
                                editingCustomRecord = null
                                recordingCustomMetric = Triple(pet, def, lastVal)
                            }
                        },
                        onExportPdfClick = { pet -> pdfExportPet = pet },
                        onOpenAiAnalysis = { pet ->
                            aiTargetPet = pet
                            aiInitialSegment = AiSegment.DOCUMENT
                            showAiSheet = true
                        },
                        onOpenAiChat = onOpenAiChat
                    )

                    DockTab.MEDCARD -> MedcardScreen(
                        toastState = toastState,
                        onAddPetClick = openAddWizard,
                        onOpenVitalSheet = { sheetType, pet -> openVitalForPet(sheetType, pet) },
                        onViewPhoto = { path -> viewingPhotoPath = path },
                        onOpenAddVisit = { pet, visit ->
                            visitTargetPet = pet
                            editingVisit = visit
                            showVisitSheet = true
                        },
                        onOpenVisitDetail = { pet, visit ->
                            detailVisitPet = pet
                            detailVisitUuid = visit.uuid
                        },
                        onOpenEpisodeInCare = { _ ->
                            careViewModel.selectSegment(CareSegment.TREATMENT)
                            viewModel.selectTab(DockTab.CARE)
                        },
                        onExportPdfClick = { pet -> pdfExportPet = pet },
                        onOpenAiAnalysis = { pet ->
                            aiTargetPet = pet
                            aiInitialSegment = AiSegment.DOCUMENT
                            showAiSheet = true
                        },
                        onOpenManageModules = openManageModulesWizard,
                        onRequestEntryAction = { entry -> medcardEntryPendingAction = entry },
                        onOpenAddCustomMetric = { pet, editing ->
                            if (!PremiumPolicy.isCustomMetricsAllowed(accountState.session.isPremium)) {
                                toastState.show(PremiumPolicy.MSG_CUSTOM_METRICS_PREMIUM)
                            } else {
                                customMetricTargetPet = pet
                                editingCustomMetric = editing
                                showCustomMetricSheet = true
                            }
                        },
                        onOpenAddCustomMetricRecord = { pet, def, lastVal ->
                            if (!PremiumPolicy.isCustomMetricsAllowed(accountState.session.isPremium)) {
                                toastState.show(PremiumPolicy.MSG_CUSTOM_METRICS_PREMIUM)
                            } else {
                                editingCustomRecord = null
                                recordingCustomMetric = Triple(pet, def, lastVal)
                            }
                        },
                        viewModel = medcardViewModel
                    )

                    DockTab.CARE -> CareScreen(
                        toastState = toastState,
                        onAddPetClick = openAddWizard,
                        onOpenAddTreatment = { epUuid ->
                            editingMedicationSchedule = null
                            preselectedEpisodeUuid = epUuid
                            showTreatmentSheet = true
                        },
                        onOpenMedicationDetail = { sched ->
                            detailMedicationUuid = sched.uuid
                        },
                        onRequestCompleteEpisode = { ep ->
                            episodePendingComplete = ep
                        },
                        onRequestEditEpisode = { ep ->
                            episodePendingEdit = ep
                        },
                        onRequestLinkVisitToEpisode = { ep ->
                            episodePendingLinkVisit = ep
                        },
                        onRequestDeleteEpisode = { ep ->
                            episodePendingDelete = ep
                        },
                        onOpenPreventativeDetail = { record ->
                            detailPreventativeUuid = record.uuid
                        },
                        onRequestDeleteFood = { food ->
                            foodPendingDelete = food
                        },
                        onOpenAddPreventative = { prevType ->
                            editingPreventative = null
                            initialPreventativeType = prevType
                            showPreventativeSheet = true
                        },
                        onOpenAddFood = { profile ->
                            editingFoodProfile = profile
                            showFoodSheet = true
                        },
                        onOpenStartTransition = { showTransitionSheet = true },
                        onRequestAdjustDayPortion = { profile, epochDay, existingGrams, existingFraction ->
                            dayPendingPortion = Triple(profile, epochDay, existingGrams to existingFraction)
                        },
                        onOpenCalendar = onOpenCalendar,
                        viewModel = careViewModel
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

            // Top floating status banners (admin impersonation return & initial cloud sync)
            if (accountState.session.isImpersonating || accountState.isInitialSyncRunning) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (accountState.session.isImpersonating) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.honey.copy(alpha = if (colors.isDark) 0.92f else 0.95f))
                                .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Режим просмотра: ${accountState.session.email}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.onPrimary,
                                maxLines = 1,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Вернуться",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.onPrimary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(colors.textPrimary.copy(alpha = 0.18f))
                                    .clickable {
                                        accountViewModel.returnToAdminAccount { _, msg ->
                                            toastState.show(msg)
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (accountState.isInitialSyncRunning) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.glassSurfaceFallback.copy(alpha = 0.94f))
                                .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.primary
                            )
                            Text(
                                text = "Синхронизация данных с облаком…",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }

            // Main floating bottom dock
            SymmetricBottomDock(
                selectedTab = state.selectedTab,
                onTabSelected = viewModel::selectTab,
                onQuickAddClick = { showQuickAddSheet = true },
                onRadialAction = { action ->
                    when (action) {
                        RadialQuickAction.WEIGHT -> openVitalForPet(VitalSheetType.WEIGHT, state.activePet)
                        RadialQuickAction.TEMPERATURE -> openVitalForPet(VitalSheetType.TEMPERATURE, state.activePet)
                        RadialQuickAction.AI_CHAT -> onOpenAiChat()
                        RadialQuickAction.SYMPTOM -> openVitalForPet(VitalSheetType.SYMPTOM, state.activePet)
                        RadialQuickAction.DOSAGE -> {
                            val target = state.activePet
                            if (target == null) {
                                toastState.show("Сначала добавьте питомца")
                                openAddWizard()
                            } else {
                                preselectedEpisodeUuid = null
                                showTreatmentSheet = true
                            }
                        }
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
                    val target = state.activePet
                    if (target == null) {
                        toastState.show("Сначала добавьте питомца")
                        openAddWizard()
                    } else {
                        preselectedEpisodeUuid = null
                        showTreatmentSheet = true
                    }
                },
                onAddVisit = {
                    showQuickAddSheet = false
                    val target = state.activePet
                    if (target == null) {
                        toastState.show("Сначала добавьте питомца")
                        openAddWizard()
                    } else {
                        visitTargetPet = target
                        editingVisit = null
                        showVisitSheet = true
                    }
                },
                onOpenAiAnalysis = {
                    showQuickAddSheet = false
                    val target = state.activePet
                    if (target == null) {
                        toastState.show("Сначала добавьте питомца")
                        openAddWizard()
                    } else {
                        aiTargetPet = target
                        aiInitialSegment = AiSegment.DOCUMENT
                        showAiSheet = true
                    }
                }
            )

            // Settings sheet
            val cloudStatusText = when {
                !accountState.session.isAuthenticated -> "Требуется вход в аккаунт"
                accountState.session.isPremium -> "Premium активен · ${accountState.session.email}"
                else -> "Тариф Free · ${accountState.session.email}"
            }
            val settingsToday = remember(showSettingsSheet, accountState.session.birthDate) { LocalDate.now() }
            val isNewYearSeasonActive = remember(settingsToday) {
                com.petpulse.tracker.core.designsystem.SeasonalThemeResolver.isNewYearSeason(settingsToday)
            }
            val isBirthdayActive = remember(settingsToday, accountState.session.birthDate) {
                com.petpulse.tracker.core.designsystem.SeasonalThemeResolver.isBirthdayOn(
                    settingsToday,
                    accountState.session.birthDate
                )
            }
            SettingsSheet(
                visible = showSettingsSheet,
                preferences = state.userPreferences,
                isPremium = accountState.session.isPremium,
                isAdmin = accountState.session.isAdmin,
                onDismiss = { showSettingsSheet = false },
                onThemeModeChange = viewModel::setThemeMode,
                onColorPaletteChange = viewModel::setColorPalette,
                onAppIconChange = { icon ->
                    viewModel.setAppIcon(icon) { applied ->
                        if (applied) {
                            toastState.show("Иконка изменена: ${icon.labelRu}")
                        } else {
                            toastState.show("Доступно в Premium")
                        }
                    }
                },
                onLockedAppIconClick = {
                    toastState.show("Эта иконка доступна в Premium")
                    showAccountSheet = true
                },
                onSeasonalThemesEnabledChange = viewModel::setSeasonalThemesEnabled,
                onBirthdayThemeEnabledChange = viewModel::setBirthdayThemeEnabled,
                activeSeasonalOverlay = com.petpulse.tracker.core.designsystem.LocalPetPulseSeasonalOverlay.current,
                isNewYearSeasonActive = isNewYearSeasonActive,
                isBirthdayActive = isBirthdayActive,
                onHapticsEnabledChange = viewModel::setHapticsEnabled,
                onAutoSyncEnabledChange = viewModel::setAutoSyncEnabled,
                onAutoSyncWifiOnlyChange = viewModel::setAutoSyncWifiOnly,
                onQuietHoursEnabledChange = viewModel::setQuietHoursEnabled,
                onQuietHoursStartChange = viewModel::setQuietHoursStartMinutes,
                onQuietHoursEndChange = viewModel::setQuietHoursEndMinutes,
                onSnoozeMinutesChange = viewModel::setSnoozeMinutes,
                onCitySelected = { city ->
                    viewModel.setSelectedCity(city)
                    toastState.show("Город сохранён: $city")
                },
                loadCacheSizeBytes = viewModel::getCacheSizeBytes,
                onClearCacheClick = {
                    viewModel.clearCache { freed ->
                        val label = if (freed >= 1024L * 1024L) {
                            String.format(Locale.US, "%.1f МБ", freed / (1024.0 * 1024.0))
                        } else if (freed >= 1024L) {
                            "${freed / 1024L} КБ"
                        } else {
                            "$freed Б"
                        }
                        toastState.show("Кэш очищен (освобождено $label)")
                    }
                },
                onResetLocalDataClick = {
                    viewModel.resetAllLocalData {
                        showSettingsSheet = false
                        toastState.show("Локальные данные сброшены")
                    }
                },
                cloudStatusLabel = cloudStatusText,
                accountDisplayName = accountState.session.displayName,
                accountLocalAvatarPath = accountState.session.localAvatarPath,
                isCloudActive = accountState.session.canUseCloudFeatures,
                onOpenAccountClick = { showAccountSheet = true },
                onOpenAdminPanelClick = {
                    if (accountState.session.isAdmin) {
                        showAdminPanelSheet = true
                    }
                },
                onExportBackupClick = {
                    val dateSlug = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd", Locale.US))
                    exportBackupLauncher.launch("petpulse_backup_$dateSlug.zip")
                },
                onImportBackupClick = {
                    importBackupLauncher.launch(arrayOf("application/zip", "application/json", "text/plain", "*/*"))
                },
                onExactAlarmGranted = {
                    viewModel.rescheduleReminders()
                    toastState.show("Точные будильники включены")
                },
                onOpenNotificationSettings = onOpenNotificationSettings,
                archivedPets = state.archivedPets,
                onRestorePetClick = { pet ->
                    viewModel.restorePet(pet) {
                        toastState.show("${pet.name} возвращён(а) из архива")
                    }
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
                activeSchedules = resolvedEmergencyPet?.let { state.activeSchedulesByPet[it.uuid].orEmpty() }.orEmpty(),
                preventatives = resolvedEmergencyPet?.let { state.preventativesByPet[it.uuid].orEmpty() }.orEmpty(),
                onDismiss = { emergencyCardPet = null },
                onChipCopied = { toastState.show("Номер чипа скопирован") },
                onExportPdfClick = resolvedEmergencyPet?.let { pet ->
                    {
                        emergencyCardPet = null
                        pdfExportPet = pet
                    }
                },
                onOpenAiAnamnesis = resolvedEmergencyPet?.let { pet ->
                    {
                        emergencyCardPet = null
                        aiTargetPet = pet
                        aiInitialSegment = AiSegment.ANAMNESIS
                        showAiSheet = true
                    }
                }
            )

            // Medcard tap / long-press entry action sheet (rendered above dock)
            GlassBottomSheet(
                visible = medcardEntryPendingAction != null,
                onDismiss = { medcardEntryPendingAction = null }
            ) {
                val target = medcardEntryPendingAction ?: return@GlassBottomSheet
                val canUndoDelete = target is TimelineEntry.Weight ||
                    target is TimelineEntry.Temperature ||
                    target is TimelineEntry.Breathing ||
                    target is TimelineEntry.Symptom ||
                    target is TimelineEntry.CustomMetric ||
                    target is TimelineEntry.Visit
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
                            is TimelineEntry.Weight -> "Замер веса (${state.activePet?.let { WeightFormatter.formatFromGrams(target.record.weightGrams, it.weightUnit) } ?: ""})"
                            is TimelineEntry.Temperature -> "Температура ${String.format(Locale.US, "%.1f °C", target.record.tempCelsius)}"
                            is TimelineEntry.Breathing -> "ЧДД ${target.record.breathsPerMinute}/мин"
                            is TimelineEntry.Symptom -> "Запись симптома"
                            is TimelineEntry.CustomMetric -> "${target.metric.name}: ${target.metric.formatValue(target.record.value)}"
                            is TimelineEntry.Episode -> "Курс лечения: ${target.episode.title}"
                            is TimelineEntry.Preventative -> "${target.record.type.labelRu}: ${target.record.title}"
                            is TimelineEntry.Food -> "Рацион: ${target.profile.brandName}"
                            is TimelineEntry.Visit -> "Приём: ${target.visit.reason}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    val canEditEntry = target is TimelineEntry.Weight ||
                        target is TimelineEntry.Temperature ||
                        target is TimelineEntry.CustomMetric ||
                        target is TimelineEntry.Visit
                    if (canEditEntry) {
                        GlassPrimaryButton(
                            text = "Изменить",
                            onClick = {
                                haptics.tick()
                                medcardEntryPendingAction = null
                                val pet = state.activePet
                                if (pet != null) {
                                    when (target) {
                                        is TimelineEntry.Weight -> {
                                            editingWeightRecord = target.record
                                            vitalSheetPetUuid = pet.uuid
                                            activeVitalSheet = VitalSheetType.WEIGHT
                                        }
                                        is TimelineEntry.Temperature -> {
                                            editingTempRecord = target.record
                                            vitalSheetPetUuid = pet.uuid
                                            activeVitalSheet = VitalSheetType.TEMPERATURE
                                        }
                                        is TimelineEntry.CustomMetric -> {
                                            if (!PremiumPolicy.isCustomMetricsAllowed(accountState.session.isPremium)) {
                                                toastState.show(PremiumPolicy.MSG_CUSTOM_METRICS_PREMIUM)
                                            } else {
                                                editingCustomRecord = target.record
                                                recordingCustomMetric = Triple(pet, target.metric, target.record.value)
                                            }
                                        }
                                        is TimelineEntry.Visit -> {
                                            visitTargetPet = pet
                                            editingVisit = target.visit
                                            showVisitSheet = true
                                        }
                                        else -> Unit
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassSecondaryButton(
                            text = "Отмена",
                            onClick = { medcardEntryPendingAction = null },
                            modifier = Modifier.weight(1f)
                        )
                        GlassPrimaryButton(
                            text = "Удалить",
                            leadingIcon = Icons.Rounded.Delete,
                            containerColor = colors.terracotta,
                            contentColor = colors.onTerracotta,
                            onClick = {
                                haptics.warning()
                                medcardEntryPendingAction = null
                                medcardViewModel.softDeleteEntry(target) {
                                    toastState.show(
                                        text = "Запись удалена",
                                        actionLabel = if (canUndoDelete) "Отменить" else null,
                                        durationMillis = 5000L,
                                        onAction = if (canUndoDelete) {
                                            { medcardViewModel.restoreEntry(target) }
                                        } else null
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Single-screen Add / Edit Pet form with dirty-state protection
            AddEditPetSheet(
                visible = showAddEditSheet,
                editingPet = editingPet,
                nextAccentIndex = state.pets.size,
                customMetrics = editingPet?.let { state.customMetricsByPet[it.uuid].orEmpty() }.orEmpty(),
                initialExpandModules = editPetExpandModules,
                isPremium = accountState.session.isPremium,
                onPremiumLocked = { msg -> toastState.show(msg) },
                onDismiss = {
                    showAddEditSheet = false
                    editingPet = null
                    editPetExpandModules = false
                },
                onSave = { draft, photoUri ->
                    val openedFromMedcard = editPetExpandModules
                    viewModel.savePet(
                        draft = draft,
                        newPhotoUri = photoUri,
                        onLimitReached = { msg ->
                            toastState.show(msg)
                        }
                    ) { _, isNew, photoError ->
                        showAddEditSheet = false
                        editingPet = null
                        editPetExpandModules = false
                        if (isNew || !openedFromMedcard) {
                            viewModel.selectTab(DockTab.PET)
                        }
                        val msg = when {
                            photoError != null -> "Профиль сохранён, но фото не загрузилось: $photoError"
                            isNew -> "Питомец добавлен"
                            else -> "Профиль обновлён"
                        }
                        toastState.show(msg)
                    }
                },
                onArchiveClick = { pet -> petPendingArchive = pet },
                onDeleteClick = { pet -> petPendingDelete = pet },
                onAddCustomMetric = { pet ->
                    if (!PremiumPolicy.isCustomMetricsAllowed(accountState.session.isPremium)) {
                        toastState.show(PremiumPolicy.MSG_CUSTOM_METRICS_PREMIUM)
                    } else {
                        customMetricTargetPet = pet
                        editingCustomMetric = null
                        showCustomMetricSheet = true
                    }
                },
                onEditCustomMetric = { pet, def ->
                    if (!PremiumPolicy.isCustomMetricsAllowed(accountState.session.isPremium)) {
                        toastState.show(PremiumPolicy.MSG_CUSTOM_METRICS_PREMIUM)
                    } else {
                        customMetricTargetPet = pet
                        editingCustomMetric = def
                        showCustomMetricSheet = true
                    }
                },
                onToggleCustomMetricEnabled = { def, enabled ->
                    medcardViewModel.setCustomMetricEnabled(def.uuid, enabled) {
                        toastState.show(
                            if (enabled) "Показатель «${def.name}» включён"
                            else "Показатель «${def.name}» скрыт с графиков"
                        )
                    }
                }
            )

            // Quick-entry Vitals sheets (Stage 3)
            AddWeightSheet(
                visible = activeVitalSheet == VitalSheetType.WEIGHT,
                pet = vitalTargetPet,
                weightHistory = vitalTargetPet?.let { state.weightsByPet[it.uuid].orEmpty() }.orEmpty(),
                editingRecord = editingWeightRecord,
                onDismiss = {
                    activeVitalSheet = null
                    editingWeightRecord = null
                },
                onSave = { weightGrams, recordedAt, note ->
                    val target = vitalTargetPet ?: return@AddWeightSheet
                    val editId = editingWeightRecord?.uuid
                    viewModel.saveWeight(target.uuid, weightGrams, recordedAt, note, existingUuid = editId) { alertMsg ->
                        activeVitalSheet = null
                        editingWeightRecord = null
                        toastState.show(alertMsg ?: if (editId != null) "Вес обновлён" else "Вес сохранён")
                    }
                }
            )

            AddTemperatureSheet(
                visible = activeVitalSheet == VitalSheetType.TEMPERATURE,
                pet = vitalTargetPet,
                editingRecord = editingTempRecord,
                onDismiss = {
                    activeVitalSheet = null
                    editingTempRecord = null
                },
                onSave = { tempCelsius, site, recordedAt, note ->
                    val target = vitalTargetPet ?: return@AddTemperatureSheet
                    val editId = editingTempRecord?.uuid
                    viewModel.saveTemperature(target.uuid, tempCelsius, site, recordedAt, note, existingUuid = editId) {
                        activeVitalSheet = null
                        editingTempRecord = null
                        toastState.show(if (editId != null) "Температура обновлена" else "Температура сохранена")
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

            // Full-screen photo viewer is rendered at the very end of MainAppShell so it always overlays detail sheets

            // Custom metric definition & record sheets (rendered after AddEditPetSheet so it overlays it)
            AddEditCustomMetricSheet(
                visible = showCustomMetricSheet,
                pet = customMetricTargetPet ?: state.activePet,
                editingMetric = editingCustomMetric,
                allPets = state.pets,
                onDismiss = {
                    showCustomMetricSheet = false
                    editingCustomMetric = null
                },
                onSave = { def ->
                    val wasEditing = editingCustomMetric != null
                    medcardViewModel.saveCustomMetric(def) {
                        showCustomMetricSheet = false
                        editingCustomMetric = null
                        toastState.show(if (wasEditing) "Показатель обновлён" else "Показатель «${def.name}» добавлен")
                    }
                },
                onSaveForPets = { template, targetPetUuids ->
                    medcardViewModel.saveCustomMetricForPets(template, targetPetUuids) { count ->
                        showCustomMetricSheet = false
                        editingCustomMetric = null
                        toastState.show("Показатель «${template.name}» добавлен ($count пит.)")
                    }
                },
                onToggleEnabled = { def, enabled ->
                    medcardViewModel.setCustomMetricEnabled(def.uuid, enabled) {
                        editingCustomMetric = def.copy(isEnabled = enabled)
                        toastState.show(
                            if (enabled) "Показатель снова на графиках"
                            else "Показатель скрыт с графиков"
                        )
                    }
                },
                onDeleteClick = { def ->
                    customMetricPendingDelete = def
                }
            )

            AddCustomMetricRecordSheet(
                visible = recordingCustomMetric != null,
                pet = recordingCustomMetric?.first,
                metric = recordingCustomMetric?.second,
                lastValue = recordingCustomMetric?.third,
                editingRecord = editingCustomRecord,
                onDismiss = {
                    recordingCustomMetric = null
                    editingCustomRecord = null
                },
                onSave = { rec ->
                    val metricName = recordingCustomMetric?.second?.name.orEmpty()
                    val wasEditing = editingCustomRecord != null
                    medcardViewModel.saveCustomMetricRecord(rec) {
                        recordingCustomMetric = null
                        editingCustomRecord = null
                        toastState.show(if (wasEditing) "Обновлено: $metricName" else "Записано: $metricName")
                    }
                }
            )

            ConfirmActionSheet(
                visible = customMetricPendingDelete != null,
                title = "Удалить показатель?",
                message = customMetricPendingDelete?.let {
                    "«${it.name}» скроется из графиков и карточки питомца. Точно удалить?"
                }.orEmpty(),
                confirmText = "Удалить",
                onDismiss = { customMetricPendingDelete = null },
                onConfirm = {
                    val target = customMetricPendingDelete ?: return@ConfirmActionSheet
                    customMetricPendingDelete = null
                    showCustomMetricSheet = false
                    editingCustomMetric = null
                    medcardViewModel.deleteCustomMetric(target.uuid) {
                        toastState.show("Показатель «${target.name}» удалён")
                    }
                }
            )

            // Care sheets hoisted above SymmetricBottomDock
            val careTargetPet = careState.activePet ?: state.activePet
            val detailMedicationSchedule = detailMedicationUuid?.let { id ->
                careState.schedules.firstOrNull { it.uuid == id }
            }
            MedicationDetailSheet(
                visible = detailMedicationSchedule != null,
                schedule = detailMedicationSchedule,
                episode = careState.episodeByUuid(detailMedicationSchedule?.episodeUuid),
                todayTasks = detailMedicationSchedule?.let { careState.todayTasksForSchedule(it.uuid) }.orEmpty(),
                onDismiss = { detailMedicationUuid = null },
                onEditClick = { sched ->
                    editingMedicationSchedule = sched
                    preselectedEpisodeUuid = sched.episodeUuid
                    showTreatmentSheet = true
                },
                onTogglePauseClick = { sched ->
                    careViewModel.toggleScheduleActive(sched)
                    toastState.show(if (sched.isActive) "Препарат поставлен на паузу" else "Препарат возобновлён")
                },
                onCompleteClick = { sched ->
                    schedulePendingComplete = sched
                },
                onSplitClick = { sched, parts ->
                    schedulePendingSplit = sched to parts
                },
                onDeleteClick = { sched ->
                    schedulePendingDelete = sched
                },
                onMarkTaskDone = { task ->
                    careViewModel.markMedicationTaskCompleted(task) {
                        toastState.show(
                            text = "Выполнено: ${task.title}",
                            actionLabel = "Отменить",
                            onAction = { careViewModel.undoMedicationTaskAction(task.occurrenceKey) }
                        )
                    }
                },
                onRequestSkipTask = { task ->
                    taskPendingSkip = task
                },
                onUndoTask = { task ->
                    careViewModel.undoMedicationTaskAction(task.occurrenceKey) {
                        toastState.show("Отметка отменена")
                    }
                }
            )

            // Skip reason bottom sheet (placed AFTER MedicationDetailSheet so it renders above it)
            val skipTarget = taskPendingSkip
            SkipReasonSheet(
                visible = skipTarget != null,
                taskTitle = skipTarget?.title.orEmpty(),
                sourceType = skipTarget?.sourceType,
                onDismiss = { taskPendingSkip = null },
                onConfirm = { reason, note ->
                    if (skipTarget != null) {
                        todayViewModel.skipTask(skipTarget, reason, note) {
                            taskPendingSkip = null
                            toastState.show(
                                text = "Пропущено: ${skipTarget.title}",
                                actionLabel = "Отменить",
                                onAction = { todayViewModel.undoTaskAction(skipTarget.occurrenceKey) }
                            )
                        }
                    }
                }
            )

            AddTreatmentSheet(
                visible = showTreatmentSheet,
                pet = careTargetPet,
                activeEpisodes = careState.activeEpisodes,
                preselectedEpisodeUuid = preselectedEpisodeUuid,
                editingSchedule = editingMedicationSchedule,
                onDismiss = {
                    showTreatmentSheet = false
                    editingMedicationSchedule = null
                    preselectedEpisodeUuid = null
                },
                onSave = { req ->
                    val target = careTargetPet ?: return@AddTreatmentSheet
                    val wasEditing = req.editingScheduleUuid != null
                    careViewModel.saveTreatment(target.uuid, req) {
                        showTreatmentSheet = false
                        editingMedicationSchedule = null
                        preselectedEpisodeUuid = null
                        toastState.show(if (wasEditing) "Препарат обновлён" else "Курс сохранён")
                    }
                }
            )

            // Confirmation sheets for Care & Clinics destructive / completion actions
            ConfirmActionSheet(
                visible = episodePendingComplete != null,
                title = "Завершить эпизод?",
                message = episodePendingComplete?.let {
                    "Эпизод «${it.title}» будет перенесён в архив, а все привязанные препараты остановятся."
                }.orEmpty(),
                confirmText = "Завершить",
                icon = Icons.Rounded.CheckCircle,
                isDestructive = false,
                onDismiss = { episodePendingComplete = null },
                onConfirm = {
                    val target = episodePendingComplete ?: return@ConfirmActionSheet
                    episodePendingComplete = null
                    careViewModel.completeEpisode(target.uuid) {
                        toastState.show("Эпизод «${target.title}» завершён")
                    }
                }
            )

            ConfirmActionSheet(
                visible = schedulePendingComplete != null,
                title = "Завершить препарат?",
                message = schedulePendingComplete?.let {
                    "«${it.medicationName}» будет завершён сегодня. Остальные препараты и весь эпизод останутся без изменений."
                }.orEmpty(),
                confirmText = "Завершить",
                icon = Icons.Rounded.CheckCircle,
                isDestructive = false,
                onDismiss = { schedulePendingComplete = null },
                onConfirm = {
                    val target = schedulePendingComplete ?: return@ConfirmActionSheet
                    schedulePendingComplete = null
                    careViewModel.completeMedicationSchedule(target) {
                        toastState.show("Препарат «${target.medicationName}» завершён")
                    }
                }
            )

            ConfirmActionSheet(
                visible = schedulePendingSplit != null,
                title = "Разделить препараты?",
                message = schedulePendingSplit?.let { (_, parts) ->
                    "Создадим ${parts.size}\u00A0отдельные карточки с одинаковой схемой: ${parts.joinToString(", ")}. После этого каждую можно редактировать отдельно."
                }.orEmpty(),
                confirmText = "Разделить",
                icon = Icons.Rounded.CallSplit,
                isDestructive = false,
                onDismiss = { schedulePendingSplit = null },
                onConfirm = {
                    val (target, parts) = schedulePendingSplit ?: return@ConfirmActionSheet
                    schedulePendingSplit = null
                    careViewModel.splitMedicationSchedule(target, parts) { count ->
                        toastState.show("Разделено на $count\u00A0препарата")
                    }
                }
            )

            ConfirmActionSheet(
                visible = schedulePendingDelete != null,
                title = "Удалить препарат?",
                message = schedulePendingDelete?.let {
                    "Запись «${it.medicationName}» и её напоминания будут удалены. Точно удалить?"
                }.orEmpty(),
                confirmText = "Удалить",
                onDismiss = { schedulePendingDelete = null },
                onConfirm = {
                    val target = schedulePendingDelete ?: return@ConfirmActionSheet
                    schedulePendingDelete = null
                    if (detailMedicationUuid == target.uuid) {
                        detailMedicationUuid = null
                    }
                    careViewModel.deleteSchedule(target.uuid) {
                        toastState.show("Препарат удалён")
                    }
                }
            )

            ConfirmActionSheet(
                visible = foodPendingDelete != null,
                title = "Удалить корм?",
                message = foodPendingDelete?.let {
                    "«${it.brandName}» будет удалён из истории кормов. Точно удалить?"
                }.orEmpty(),
                confirmText = "Удалить",
                onDismiss = { foodPendingDelete = null },
                onConfirm = {
                    val target = foodPendingDelete ?: return@ConfirmActionSheet
                    foodPendingDelete = null
                    careViewModel.deleteFoodProfile(target.uuid) {
                        toastState.show("Корм удалён")
                    }
                }
            )

            ConfirmActionSheet(
                visible = clinicPendingDelete != null,
                title = "Удалить клинику?",
                message = clinicPendingDelete?.let {
                    "Клиника «${it.name}» будет удалена из вашего списка. Точно удалить?"
                }.orEmpty(),
                confirmText = "Удалить",
                onDismiss = { clinicPendingDelete = null },
                onConfirm = {
                    val target = clinicPendingDelete ?: return@ConfirmActionSheet
                    clinicPendingDelete = null
                    clinicsViewModel.deleteClinic(target.uuid) {
                        toastState.show("Клиника «${target.name}» удалена")
                    }
                }
            )

            ConfirmActionSheet(
                visible = doctorPendingDelete != null,
                title = "Удалить врача?",
                message = doctorPendingDelete?.let {
                    "Врач «${it.fullName}» будет удалён из вашего списка. Точно удалить?"
                }.orEmpty(),
                confirmText = "Удалить",
                onDismiss = { doctorPendingDelete = null },
                onConfirm = {
                    val target = doctorPendingDelete ?: return@ConfirmActionSheet
                    doctorPendingDelete = null
                    clinicsViewModel.deleteDoctor(target.uuid) {
                        toastState.show("Врач «${target.fullName}» удалён")
                    }
                }
            )

            AddPreventativeSheet(
                visible = showPreventativeSheet,
                pet = careTargetPet,
                initialType = initialPreventativeType,
                editingRecord = editingPreventative,
                onDismiss = {
                    showPreventativeSheet = false
                    editingPreventative = null
                    initialPreventativeType = null
                },
                onSave = { req ->
                    val target = careTargetPet ?: return@AddPreventativeSheet
                    val wasEditing = req.editingUuid != null
                    careViewModel.savePreventative(target.uuid, req) {
                        showPreventativeSheet = false
                        editingPreventative = null
                        initialPreventativeType = null
                        toastState.show(if (wasEditing) "Запись обновлена" else "Запись сохранена")
                    }
                },
                onDeleteClick = { record ->
                    preventativePendingDelete = record
                }
            )

            // Rendered after AddPreventativeSheet so it always appears on top of the edit sheet
            ConfirmActionSheet(
                visible = preventativePendingDelete != null,
                title = "Удалить запись ухода?",
                message = preventativePendingDelete?.let {
                    "«${it.title}» (${it.type.labelRu}) будет удалено из журнала ухода и напоминаний. Точно удалить?"
                }.orEmpty(),
                confirmText = "Удалить",
                onDismiss = { preventativePendingDelete = null },
                onConfirm = {
                    val target = preventativePendingDelete ?: return@ConfirmActionSheet
                    preventativePendingDelete = null
                    if (editingPreventative?.uuid == target.uuid) {
                        showPreventativeSheet = false
                        editingPreventative = null
                        initialPreventativeType = null
                    }
                    careViewModel.deletePreventative(target) {
                        toastState.show("Запись удалена")
                    }
                }
            )

            AddFoodProfileSheet(
                visible = showFoodSheet,
                pet = careTargetPet,
                editingProfile = editingFoodProfile,
                mainFoods = careState.mainFoods,
                activeEpisodes = careState.activeEpisodes,
                onDismiss = { showFoodSheet = false },
                onSave = { profile ->
                    careViewModel.saveFoodProfile(profile) {
                        showFoodSheet = false
                        editingFoodProfile = null
                        toastState.show("Корм сохранён")
                    }
                }
            )

            // Portion adjust sheet for Today feeding task
            val portionTask = taskPendingPortion
            val portionTaskFood = portionTask?.let { todayState.foodProfilesById[it.sourceUuid] }
            PortionAdjustSheet(
                visible = portionTask != null && portionTaskFood != null,
                title = "Фактическая порция",
                subtitle = portionTask?.title.orEmpty(),
                baseGrams = portionTaskFood?.let { FoodFeedingLogic.nominalFeedingGrams(it) } ?: 100f,
                unitSymbol = portionTaskFood?.amountUnit?.symbolRu ?: "г",
                initialGrams = portionTask?.actualAmountGrams,
                initialFraction = portionTask?.portionFraction,
                onDismiss = { taskPendingPortion = null },
                onConfirm = { actualGrams, fraction ->
                    if (portionTask != null) {
                        todayViewModel.recordFoodTaskPortion(portionTask, actualGrams, fraction) {
                            taskPendingPortion = null
                            toastState.show(
                                "Учтено: ${FoodFeedingLogic.formatPortionBadge(fraction, actualGrams, portionTaskFood?.amountUnit?.symbolRu ?: "г")}"
                            )
                        }
                    }
                }
            )

            // Portion adjust sheet for Care food day history
            val dayPortionTarget = dayPendingPortion
            PortionAdjustSheet(
                visible = dayPortionTarget != null,
                title = dayPortionTarget?.let {
                    val d = LocalDate.ofEpochDay(it.second)
                    val today = LocalDate.now()
                    when (d) {
                        today -> "Порция за сегодня"
                        today.minusDays(1) -> "Порция за вчера"
                        else -> "Порция за ${d.format(DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("ru")))}"
                    }
                }.orEmpty(),
                subtitle = dayPortionTarget?.first?.brandName.orEmpty(),
                baseGrams = dayPortionTarget?.first?.dailyAmount ?: 100f,
                unitSymbol = dayPortionTarget?.first?.amountUnit?.symbolRu ?: "г",
                initialGrams = dayPortionTarget?.third?.first,
                initialFraction = dayPortionTarget?.third?.second,
                onDismiss = { dayPendingPortion = null },
                onConfirm = { actualGrams, fraction ->
                    val target = dayPortionTarget ?: return@PortionAdjustSheet
                    careViewModel.recordFoodPortionForDay(
                        profile = target.first,
                        epochDay = target.second,
                        actualGrams = actualGrams,
                        portionFraction = fraction
                    ) {
                        dayPendingPortion = null
                        toastState.show("Порция дня обновлена (остаток пересчитан)")
                    }
                }
            )

            StartFoodTransitionSheet(
                visible = showTransitionSheet,
                pet = careTargetPet,
                currentFoodName = careState.currentFood?.brandName,
                defaultDailyGrams = careState.currentFood
                    ?.takeIf { it.amountUnit == FoodAmountUnit.GRAMS }
                    ?.dailyAmount,
                onDismiss = { showTransitionSheet = false },
                onSave = { transition ->
                    careViewModel.startFoodTransition(transition) {
                        showTransitionSheet = false
                        toastState.show("Плавный переход запущен")
                    }
                }
            )

            // Stage 5 Clinic, Doctor, Visit, CityPicker, PDF Export & Backup sheets
            AddEditClinicSheet(
                visible = showClinicSheet,
                editingClinic = editingClinic,
                defaultCity = state.userPreferences.selectedCity,
                onDismiss = { showClinicSheet = false },
                onSave = { clinic ->
                    clinicsViewModel.saveClinic(clinic) {
                        showClinicSheet = false
                        editingClinic = null
                        toastState.show("Клиника сохранена")
                    }
                }
            )

            AddEditDoctorSheet(
                visible = showDoctorSheet,
                editingDoctor = editingDoctor,
                preselectedClinicUuid = preselectedDoctorClinicUuid,
                clinics = clinicsState.clinics,
                onDismiss = { showDoctorSheet = false },
                onSave = { doctor ->
                    clinicsViewModel.saveDoctor(doctor) {
                        showDoctorSheet = false
                        editingDoctor = null
                        preselectedDoctorClinicUuid = null
                        toastState.show("Врач сохранён")
                    }
                }
            )

            AddEditVisitSheet(
                visible = showVisitSheet,
                pet = visitTargetPet ?: state.activePet,
                editingVisit = editingVisit,
                clinics = clinicsState.clinics,
                doctors = clinicsState.doctors,
                allVisits = clinicsState.visits,
                episodes = careState.activeEpisodes,
                onDismiss = { showVisitSheet = false },
                onSave = { request ->
                    clinicsViewModel.saveVisit(
                        request = request,
                        onWarning = { warning -> toastState.show(warning) }
                    ) {
                        showVisitSheet = false
                        editingVisit = null
                        toastState.show("Приём сохранён")
                    }
                }
            )

            // Detail sheets (opened by tapping cards in Care & Medcard)
            val detailPreventative = detailPreventativeUuid?.let { id ->
                careState.preventatives.firstOrNull { it.uuid == id }
            }
            PreventativeDetailSheet(
                visible = detailPreventative != null,
                record = detailPreventative,
                onDismiss = { detailPreventativeUuid = null },
                onEditClick = { record ->
                    detailPreventativeUuid = null
                    initialPreventativeType = record.type
                    editingPreventative = record
                    showPreventativeSheet = true
                },
                onRepeatClick = { record ->
                    detailPreventativeUuid = null
                    editingPreventative = null
                    initialPreventativeType = record.type
                    showPreventativeSheet = true
                },
                onDeleteClick = { record ->
                    detailPreventativeUuid = null
                    preventativePendingDelete = record
                },
                onViewPhoto = { path -> viewingPhotoPath = path }
            )

            EditEpisodeSheet(
                visible = episodePendingEdit != null,
                episode = episodePendingEdit,
                onDismiss = { episodePendingEdit = null },
                onSave = { updated ->
                    careViewModel.updateEpisode(updated) {
                        episodePendingEdit = null
                        toastState.show("Эпизод обновлён")
                    }
                }
            )

            LinkVisitToEpisodeSheet(
                visible = episodePendingLinkVisit != null,
                episode = episodePendingLinkVisit,
                visits = careState.visits,
                clinicsById = clinicsState.clinicsById,
                onDismiss = { episodePendingLinkVisit = null },
                onToggleLink = { visit, link ->
                    val epId = episodePendingLinkVisit?.uuid ?: return@LinkVisitToEpisodeSheet
                    careViewModel.setVisitEpisodeLink(visit, if (link) epId else null) {
                        toastState.show(if (link) "Приём привязан" else "Привязка снята")
                    }
                }
            )

            ConfirmActionSheet(
                visible = episodePendingDelete != null,
                title = "Удалить эпизод?",
                message = episodePendingDelete?.let {
                    "Эпизод «${it.title}» будет удалён. Точно удалить?"
                }.orEmpty(),
                confirmText = "Удалить",
                onDismiss = { episodePendingDelete = null },
                onConfirm = {
                    val target = episodePendingDelete ?: return@ConfirmActionSheet
                    episodePendingDelete = null
                    careViewModel.deleteEpisode(target.uuid) {
                        toastState.show("Эпизод удалён")
                    }
                }
            )

            val resolvedDetailVisit = detailVisitUuid?.let { id ->
                clinicsState.visits.firstOrNull { it.uuid == id }
            }
            val resolvedDetailVisitPet = detailVisitPet ?: state.activePet
            val resolvedLinkedEpisode = resolvedDetailVisit?.episodeUuid?.let { epId ->
                careState.activeEpisodes.firstOrNull { it.uuid == epId }
                    ?: careState.archivedEpisodes.firstOrNull { it.uuid == epId }
            }
            VisitDetailSheet(
                visible = resolvedDetailVisit != null,
                visit = resolvedDetailVisit,
                pet = resolvedDetailVisitPet,
                clinicsById = clinicsState.clinicsById,
                doctorsById = clinicsState.doctorsById,
                linkedEpisode = resolvedLinkedEpisode,
                onDismiss = { detailVisitUuid = null },
                onEditClick = { visit ->
                    detailVisitUuid = null
                    visitTargetPet = resolvedDetailVisitPet
                    editingVisit = visit
                    showVisitSheet = true
                },
                onDeleteClick = { visit ->
                    detailVisitUuid = null
                    visitPendingDelete = visit
                },
                onPhotoClick = { path -> viewingPhotoPath = path },
                onOpenPdf = { path -> openPdfWithFileProvider(context, path, toastState) },
                onOpenEpisode = { _ ->
                    detailVisitUuid = null
                    careViewModel.selectSegment(CareSegment.TREATMENT)
                    viewModel.selectTab(DockTab.CARE)
                }
            )

            ConfirmActionSheet(
                visible = visitPendingDelete != null,
                title = "Удалить приём?",
                message = visitPendingDelete?.let {
                    "Запись «${it.reason}» будет удалена из медкарты. Точно удалить?"
                }.orEmpty(),
                confirmText = "Удалить",
                onDismiss = { visitPendingDelete = null },
                onConfirm = {
                    val target = visitPendingDelete ?: return@ConfirmActionSheet
                    visitPendingDelete = null
                    clinicsViewModel.deleteVisit(target.uuid) {
                        toastState.show(
                            text = "Приём удалён",
                            actionLabel = "Отменить",
                            durationMillis = 5000L,
                            onAction = { clinicsViewModel.restoreVisit(target.uuid) }
                        )
                    }
                }
            )

            CityPickerSheet(
                visible = showCityPickerSheet,
                currentCity = state.userPreferences.selectedCity,
                onDismiss = { showCityPickerSheet = false },
                onCitySelected = { city ->
                    clinicsViewModel.setCity(city)
                    showCityPickerSheet = false
                    toastState.show("Город выбран: $city")
                }
            )

            PdfExportSheet(
                visible = pdfExportPet != null,
                pet = pdfExportPet,
                isGenerating = clinicsState.isGeneratingPdf,
                onDismiss = { pdfExportPet = null },
                onExport = { period ->
                    val target = pdfExportPet ?: return@PdfExportSheet
                    clinicsViewModel.generateAndSharePdf(
                        context = context,
                        pet = target,
                        period = period,
                        onSuccess = {
                            pdfExportPet = null
                        },
                        onError = { msg ->
                            toastState.show(msg)
                        }
                    )
                }
            )

            BackupImportPreviewSheet(
                payload = pendingBackupPayload,
                onDismiss = { pendingBackupPayload = null },
                onConfirmImport = { mode ->
                    val payload = pendingBackupPayload ?: return@BackupImportPreviewSheet
                    viewModel.importBackup(payload, mode, BuildConfig.VERSION_NAME) { result ->
                        pendingBackupPayload = null
                        result.fold(
                            onSuccess = { summary ->
                                val mediaNote = if (summary.mediaFilesCount > 0) ", ${summary.mediaFilesCount} файлов" else ""
                                toastState.show("Импортировано: ${summary.petsCount} пит., ${summary.totalRecordsCount} зап.$mediaNote")
                            },
                            onFailure = {
                                toastState.show("Ошибка импорта бэкапа")
                            }
                        )
                    }
                }
            )

            // Stage 6B Account, Household & AI sheets
            AiAssistantSheet(
                visible = showAiSheet,
                pet = aiTargetPet ?: state.activePet,
                initialSegment = aiInitialSegment,
                viewModel = aiViewModel,
                onDismiss = { showAiSheet = false },
                onOpenAccount = { showAccountSheet = true },
                onShowToast = { msg -> toastState.show(msg) }
            )

            AccountCloudSheet(
                visible = showAccountSheet,
                state = accountState,
                onDismiss = { showAccountSheet = false },
                onCheckHealth = accountViewModel::checkHealth,
                onLogin = { url, email, pass ->
                    accountViewModel.login(url, email, pass) {
                        toastState.show("Вход выполнен")
                    }
                },
                onRegister = { url, email, pass, confirmPass, name ->
                    accountViewModel.register(url, email, pass, confirmPass, name) {
                        toastState.show("Аккаунт создан")
                    }
                },
                onForgotPassword = { url, email, onCodeSent ->
                    accountViewModel.forgotPassword(url, email) {
                        toastState.show("Код отправлен на email")
                        onCodeSent()
                    }
                },
                onResetPassword = { url, email, code, newPass, confirmNewPass, onSuccess ->
                    accountViewModel.resetPassword(url, email, code, newPass, confirmNewPass) {
                        toastState.show("Пароль обновлён")
                        onSuccess()
                    }
                },
                onRefreshProfile = {
                    accountViewModel.refreshProfile { msg -> toastState.show(msg) }
                },
                onLogout = {
                    accountViewModel.logout {
                        toastState.show("Вы вышли из аккаунта")
                    }
                },
                onSyncNow = {
                    accountViewModel.syncNow { msg -> toastState.show(msg) }
                },
                onForceFullPull = {
                    accountViewModel.forceFullPull { msg -> toastState.show(msg) }
                },
                onOpenHousehold = {
                    showAccountSheet = false
                    showHouseholdSheet = true
                },
                onOpenAccountSettings = {
                    showAccountSheet = false
                    showAccountSettingsSheet = true
                },
                onOpenSupport = {
                    showAccountSheet = false
                    onOpenSupport(false)
                },
                onCopyUserId = {
                    toastState.show("ID аккаунта скопирован")
                },
                onReturnToAdmin = {
                    showAccountSheet = false
                    accountViewModel.returnToAdminAccount { _, msg ->
                        toastState.show(msg)
                    }
                }
            )

            AccountSettingsSheet(
                visible = showAccountSettingsSheet,
                state = accountState,
                onDismiss = { showAccountSettingsSheet = false },
                onUploadAvatar = { uri ->
                    accountViewModel.uploadAvatar(uri) { _, msg -> toastState.show(msg) }
                },
                onDeleteAvatar = {
                    accountViewModel.deleteAvatar { _, msg -> toastState.show(msg) }
                },
                onUpdateDisplayName = { newName ->
                    accountViewModel.updateDisplayName(newName) { _, msg -> toastState.show(msg) }
                },
                onUpdateBirthDate = { isoDate ->
                    accountViewModel.updateBirthDate(isoDate) { _, msg -> toastState.show(msg) }
                },
                onChangeEmail = { newEmail, currentPass ->
                    accountViewModel.changeEmail(newEmail, currentPass) { _, msg -> toastState.show(msg) }
                },
                onChangePassword = { currentPass, newPass, confirmPass ->
                    accountViewModel.changePassword(currentPass, newPass, confirmPass) { _, msg -> toastState.show(msg) }
                },
                onLogoutAll = {
                    accountViewModel.logoutAll { ok, msg ->
                        if (ok) showAccountSettingsSheet = false
                        toastState.show(msg)
                    }
                },
                onDeleteAccount = { password ->
                    accountViewModel.deleteAccount(password) { ok, msg ->
                        if (ok) showAccountSettingsSheet = false
                        toastState.show(msg)
                    }
                },
                onCopyUserId = {
                    toastState.show("ID аккаунта скопирован")
                }
            )

            PremiumBenefitsSheet(
                visible = showPremiumBenefitsSheet,
                onDismiss = { showPremiumBenefitsSheet = false },
                onContactSupport = { onOpenSupport(false) }
            )

            AdminPanelSheet(
                visible = showAdminPanelSheet && accountState.session.isAdmin,
                currentUserId = accountState.session.userId,
                onDismiss = { showAdminPanelSheet = false },
                onToast = { msg -> toastState.show(msg) },
                onImpersonated = { tokens ->
                    showAdminPanelSheet = false
                    showSettingsSheet = false
                    accountViewModel.switchToImpersonatedSession(tokens)
                }
            )

            HouseholdSheet(
                visible = showHouseholdSheet,
                state = accountState,
                onDismiss = { showHouseholdSheet = false },
                onLoadHousehold = accountViewModel::loadHousehold,
                onCreateInvite = {
                    accountViewModel.createInvite { msg -> toastState.show(msg) }
                },
                onJoinHousehold = accountViewModel::joinHousehold,
                onLeaveHousehold = accountViewModel::leaveHousehold,
                onShowToast = { msg -> toastState.show(msg) }
            )

            // Archive / Delete pet confirmations rendered ABOVE AddEditPetSheet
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
                        text = "Профиль скроется с главных вкладок, но данные и история останутся в архиве — питомца можно вернуть в настройках.",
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

            // Complete preventative / schedule next cycle sheet
            com.petpulse.tracker.feature.care.sheets.CompletePreventativeSheet(
                record = preventativePendingComplete,
                onDismiss = { preventativePendingComplete = null },
                onConfirm = { brand, batch, nextDue ->
                    val rec = preventativePendingComplete ?: return@CompletePreventativeSheet
                    preventativePendingComplete = null
                    todayViewModel.completePreventativeCycle(rec, brand, batch, nextDue) {
                        toastState.show("Отмечено выполненным: ${rec.title}")
                    }
                }
            )

            // Full-screen photo viewer rendered above sheets
            PhotoViewerSheet(
                photoPath = viewingPhotoPath,
                onDismiss = { viewingPhotoPath = null }
            )

            // Glass Toast rendered last so it stays readable above every modal sheet & photo viewer
            val toastBottomPadding = if (state.selectedTab == DockTab.TODAY && state.pets.isNotEmpty() && !hasActiveOverlay) {
                156.dp
            } else if (hasActiveOverlay) {
                28.dp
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
        }
    }
}

@Composable
private fun QuickAddSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onAddPet: () -> Unit,
    onOpenVital: (VitalSheetType) -> Unit,
    onMedicationUpcoming: () -> Unit,
    onAddVisit: () -> Unit,
    onOpenAiAnalysis: () -> Unit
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
                subtitle = "Курс лечения, микродозы и напоминания",
                onClick = {
                    haptics.tick()
                    onMedicationUpcoming()
                }
            )
            QuickAddRow(
                icon = Icons.Rounded.LocalHospital,
                title = "Приём врача",
                subtitle = "Визит, диагноз, назначения, фото и PDF",
                onClick = {
                    haptics.tick()
                    onAddVisit()
                }
            )
            QuickAddRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "ИИ-разбор документа",
                subtitle = "Анализы, назначения и расписание в 1 тап",
                onClick = {
                    haptics.tick()
                    onOpenAiAnalysis()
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
