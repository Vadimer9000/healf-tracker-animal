package com.petpulse.tracker.feature.today

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.LocalPetPulseSeasonalOverlay
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.SeasonalThemeOverlay
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.care.CareTaskItem
import com.petpulse.tracker.core.domain.care.FoodFeedingLogic
import com.petpulse.tracker.core.domain.care.TodaySection
import com.petpulse.tracker.core.domain.vitals.WeightAnalysisResult
import com.petpulse.tracker.core.domain.vitals.WeightTrendStatus
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetAgeFormatter
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.model.TaskSourceType
import com.petpulse.tracker.core.monetization.AdBannerSlot
import com.petpulse.tracker.core.monetization.AdPlacement
import com.petpulse.tracker.core.monetization.PremiumWelcomeBanner
import com.petpulse.tracker.core.notifications.ReminderScheduler
import com.petpulse.tracker.core.ui.components.AmbidextrousSwipeCard
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassToastState
import com.petpulse.tracker.core.ui.components.PetAvatar
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    pets: List<Pet>,
    selectedFilterPetUuid: String?,
    weightAnalysesByPet: Map<String, WeightAnalysisResult>,
    toastState: GlassToastState,
    onOpenSettings: () -> Unit,
    onOpenAccount: () -> Unit = {},
    onOpenAiChat: () -> Unit = {},
    onOpenCalendar: () -> Unit = {},
    isCloudActive: Boolean = false,
    isPremium: Boolean = false,
    showPromoBanner: Boolean = false,
    onOpenPremiumDetails: () -> Unit = {},
    onDismissPromoBanner: () -> Unit = {},
    onAddPetClick: () -> Unit,
    onPetCardClick: (Pet) -> Unit,
    onRequestSkip: (CareTaskItem) -> Unit,
    onRequestAdjustPortion: (CareTaskItem) -> Unit = {},
    onRequestCompletePreventative: (com.petpulse.tracker.core.model.PreventativeRecord) -> Unit = {},
    onOpenCareTab: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TodayViewModel = hiltViewModel()
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val context = LocalContext.current
    val careState by viewModel.uiState.collectAsStateWithLifecycle()

    var hasNotifPermission by remember {
        mutableStateOf(ReminderScheduler.canPostNotifications(context))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            toastState.show("Уведомления включены")
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = ReminderScheduler.canPostNotifications(context)
                viewModel.refreshClock()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            viewModel.refreshClock()
            delay(60_000L)
        }
    }

    val today = remember(careState.fullFeed.totalCount, careState) { LocalDate.now() }
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("ru"))
    }
    val formattedDate = remember(today) {
        today.format(dateFormatter).replaceFirstChar { it.titlecase(Locale.forLanguageTag("ru")) }
    }

    val feed = remember(careState, selectedFilterPetUuid) {
        careState.feedForFilter(selectedFilterPetUuid)
    }
    val visiblePets = remember(pets, selectedFilterPetUuid) {
        if (selectedFilterPetUuid == null) pets else pets.filter { it.uuid == selectedFilterPetUuid }
    }
    val weightDropAlertCount = remember(visiblePets, weightAnalysesByPet) {
        visiblePets.count { pet -> weightAnalysesByPet[pet.uuid]?.isCriticalAlert == true }
    }
    val lowStockCount = remember(careState, selectedFilterPetUuid) {
        careState.lowStockCountForFilter(selectedFilterPetUuid)
    }

    var showCompletedSection by remember { mutableStateOf(false) }

    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = navBarBottom + if (pets.isNotEmpty()) 176.dp else 118.dp
    val activeSections = remember(feed) {
        listOf(TodaySection.OVERDUE, TodaySection.MORNING, TodaySection.AFTERNOON, TodaySection.EVENING)
            .filter { feed.sections[it]?.isNotEmpty() == true }
    }
    val completedTasks = feed.sections[TodaySection.COMPLETED_OR_SKIPPED].orEmpty()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            top = 14.dp,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val isNewYear = LocalPetPulseSeasonalOverlay.current == SeasonalThemeOverlay.NEW_YEAR
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Сегодня",
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.textPrimary
                        )
                        if (isNewYear) {
                            SantaHatBadge(modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassIconButton(
                        icon = Icons.Rounded.CalendarMonth,
                        contentDescription = "Календарь",
                        size = 40.dp,
                        tint = colors.primary,
                        onClick = onOpenCalendar
                    )

                    GlassIconButton(
                        icon = Icons.Rounded.AutoAwesome,
                        contentDescription = "ИИ-чат",
                        size = 40.dp,
                        tint = colors.primary,
                        onClick = onOpenAiChat
                    )

                    GlassIconButton(
                        icon = if (isCloudActive) Icons.Rounded.CloudDone else Icons.Rounded.CloudQueue,
                        contentDescription = "Аккаунт и облако",
                        size = 40.dp,
                        tint = if (isCloudActive) colors.primary else colors.textSecondary,
                        onClick = onOpenAccount
                    )

                    GlassIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Настройки",
                        size = 40.dp,
                        tint = colors.textPrimary,
                        onClick = onOpenSettings
                    )
                }
            }
        }

        if (showPromoBanner && !isPremium) {
            item(key = "premium_welcome_banner") {
                PremiumWelcomeBanner(
                    onOpenDetails = onOpenPremiumDetails,
                    onDismiss = onDismissPromoBanner,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        if (pets.isEmpty()) {
            item {
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    cornerRadius = PetPulseRadii.Sheet
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pets,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Добавьте первого питомца",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "PetPulse автоматически подберёт нормы температуры, веса, ЧДД и нужные модули ухода под вид вашего питомца.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        GlassPrimaryButton(
                            text = "Создать профиль питомца",
                            leadingIcon = Icons.Rounded.Add,
                            onClick = onAddPetClick
                        )
                    }
                }
            }
        } else {
            // Optional notification permission banner on Android 13+
            if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable {
                                haptics.tick()
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            },
                        cornerRadius = PetPulseRadii.Card,
                        borderColor = colors.honey.copy(alpha = 0.65f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(colors.honeyBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = colors.honeyText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Включите уведомления",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Чтобы получать напоминания о лекарствах и прививках",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textSecondary)
                        }
                    }
                }
            }

            // Day summary glass card with progress bar & alert badges
            item {
                val done = feed.completedCount
                val total = feed.totalCount
                val targetProgress = if (total > 0) done.toFloat() / total.toFloat() else 0f
                val animatedProgress by animateFloatAsState(
                    targetValue = targetProgress.coerceIn(0f, 1f),
                    animationSpec = spring(),
                    label = "todayProgress"
                )

                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    cornerRadius = PetPulseRadii.Card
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
                            Text(
                                text = "Прогресс дня",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (total > 0) "$done из $total" else "Нет задач",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (total > 0 && done == total) colors.primary else colors.textSecondary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(colors.textSecondary.copy(alpha = if (colors.isDark) 0.28f else 0.16f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedProgress)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(colors.primary)
                            )
                        }

                        if (feed.overdueCriticalCount > 0 || weightDropAlertCount > 0 || lowStockCount > 0) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (feed.overdueCriticalCount > 0) {
                                    SummaryAlertBadge(
                                        icon = Icons.Rounded.WarningAmber,
                                        text = "Крит. просрочено: ${feed.overdueCriticalCount}",
                                        bg = colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f),
                                        fg = colors.terracotta
                                    )
                                }
                                if (weightDropAlertCount > 0) {
                                    SummaryAlertBadge(
                                        icon = Icons.Rounded.MonitorWeight,
                                        text = "Отклонение веса: $weightDropAlertCount",
                                        bg = colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f),
                                        fg = colors.terracotta
                                    )
                                }
                                if (lowStockCount > 0) {
                                    SummaryAlertBadge(
                                        icon = Icons.Rounded.Inventory2,
                                        text = "Мало корма: $lowStockCount",
                                        bg = colors.honeyBg,
                                        fg = colors.honeyText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Active task sections
            if (activeSections.isEmpty() && completedTasks.isEmpty()) {
                item {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clickable(onClick = onOpenCareTab),
                        cornerRadius = PetPulseRadii.Card
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                    .background(colors.secondarySurface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircleOutline,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "На сегодня задач нет",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Добавьте курс лечения, прививку или режим кормления во вкладке «Уход».",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textSecondary)
                        }
                    }
                }
            }

            activeSections.forEach { section ->
                val tasksInSection = feed.sections[section].orEmpty()
                val isOverdueSection = section == TodaySection.OVERDUE

                item(key = "header_${section.name}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = section.titleRu,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isOverdueSection) colors.terracotta else colors.textPrimary
                        )
                        Text(
                            text = "${tasksInSection.size}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = if (isOverdueSection) colors.terracotta else colors.textSecondary
                        )
                    }
                }

                items(items = tasksInSection, key = { it.occurrenceKey }) { task ->
                    val accent = colors.accentAt(task.petAccentColorIndex)
                    val isCritical = task.priority == ReminderPriority.CRITICAL
                    val badge = buildList {
                        if (isCritical) add("Крит.")
                        if (task.sourceType == TaskSourceType.FOOD_FEEDING && (task.portionFraction != null || task.isAutoLogged)) {
                            add(
                                FoodFeedingLogic.formatPortionBadge(
                                    fraction = task.portionFraction,
                                    actualGrams = task.actualAmountGrams,
                                    isAutoLogged = task.isAutoLogged
                                )
                            )
                        }
                        task.courseBadgeText?.let { add(it) }
                    }.joinToString(" · ").takeIf { it.isNotBlank() }

                    AmbidextrousSwipeCard(
                        title = task.title,
                        subtitle = task.subtitle,
                        timeBadge = task.timeBadge,
                        completed = task.isCompleted,
                        accentDotColor = accent.tint,
                        badgeText = badge,
                        isCritical = isCritical,
                        isOverdue = task.isOverdue,
                        isSkipped = task.isSkipped,
                        priorityIcon = if (isCritical) Icons.Rounded.PriorityHigh else null,
                        onAdjustPortion = if (task.sourceType == TaskSourceType.FOOD_FEEDING) {
                            { onRequestAdjustPortion(task) }
                        } else null,
                        onComplete = {
                            val isPrevDue = task.sourceType == TaskSourceType.VACCINATION || task.sourceType == TaskSourceType.PREVENTATIVE
                            val prevRec = if (isPrevDue) careState.preventativesById[task.sourceUuid] else null
                            if (!task.isCompleted && prevRec != null) {
                                onRequestCompletePreventative(prevRec)
                            } else {
                                viewModel.completeTask(task) {
                                    toastState.show(
                                        text = "Выполнено: ${task.title}",
                                        actionLabel = "Отменить",
                                        onAction = { viewModel.undoTaskAction(task.occurrenceKey) }
                                    )
                                }
                            }
                        },
                        onSnoozeOneHour = {
                            viewModel.snoozeOneHour(task) {
                                toastState.show(
                                    text = "Отложено на 1 ч: ${task.title}",
                                    actionLabel = "Отменить",
                                    onAction = { viewModel.undoTaskAction(task.occurrenceKey) }
                                )
                            }
                        },
                        onSkip = { onRequestSkip(task) }
                    )
                }
            }

            // Collapsible Completed / Skipped section
            if (completedTasks.isNotEmpty()) {
                item(key = "header_completed_toggle") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(colors.secondarySurface.copy(alpha = 0.7f))
                            .clickable {
                                haptics.tick()
                                showCompletedSection = !showCompletedSection
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Выполнено / Пропущено (${completedTasks.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textSecondary
                        )
                        Icon(
                            imageVector = if (showCompletedSection) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = colors.textSecondary
                        )
                    }
                }

                if (showCompletedSection) {
                    items(items = completedTasks, key = { "done_${it.occurrenceKey}" }) { task ->
                        val accent = colors.accentAt(task.petAccentColorIndex)
                        val doneSubtitle = if (task.isSkipped && task.skipReason != null) {
                            "${task.subtitle} · ${task.skipReason.labelRu}"
                        } else {
                            task.subtitle
                        }
                        AmbidextrousSwipeCard(
                            title = task.title,
                            subtitle = doneSubtitle,
                            timeBadge = if (task.isSkipped) "Пропуск" else task.timeBadge,
                            completed = task.isCompleted,
                            accentDotColor = accent.tint,
                            badgeText = if (task.sourceType == TaskSourceType.FOOD_FEEDING && (task.portionFraction != null || task.isAutoLogged)) {
                                FoodFeedingLogic.formatPortionBadge(
                                    fraction = task.portionFraction,
                                    actualGrams = task.actualAmountGrams,
                                    isAutoLogged = task.isAutoLogged
                                )
                            } else null,
                            isSkipped = task.isSkipped,
                            onAdjustPortion = if (task.sourceType == TaskSourceType.FOOD_FEEDING) {
                                { onRequestAdjustPortion(task) }
                            } else null,
                            onComplete = {
                                viewModel.undoTaskAction(task.occurrenceKey)
                                toastState.show("Возвращено в список: ${task.title}")
                            },
                            onSnoozeOneHour = {
                                viewModel.snoozeOneHour(task) {
                                    toastState.show("Отложено на 1 ч: ${task.title}")
                                }
                            },
                            onSkip = { onRequestSkip(task) }
                        )
                    }
                }
            }

            // Compact pets summary at bottom
            item {
                Text(
                    text = if (selectedFilterPetUuid == null) "Сводка питомцев" else "Выбранный питомец",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 6.dp)
                )
            }

            items(visiblePets, key = { "pet_${it.uuid}" }) { pet ->
                TodayPetSummaryCard(
                    pet = pet,
                    onClick = { onPetCardClick(pet) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            if (!isPremium) {
                item(key = "ad_slot_today_inline") {
                    AdBannerSlot(
                        placement = AdPlacement.TODAY_FEED_INLINE,
                        isPremium = isPremium,
                        onRemoveAdsClick = onOpenPremiumDetails,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryAlertBadge(
    icon: ImageVector,
    text: String,
    bg: Color,
    fg: Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1
        )
    }
}

@Composable
private fun TodayPetSummaryCard(
    pet: Pet,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val accent = colors.accentAt(pet.accentColorIndex)
    val ageText = remember(pet.birthDateEpochDay, pet.isBirthDateApproximate) {
        PetAgeFormatter.format(pet.birthDateEpochDay, pet.isBirthDateApproximate)
    }

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        cornerRadius = PetPulseRadii.Card,
        borderColor = accent.tint.copy(alpha = if (colors.isDark) 0.35f else 0.42f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PetAvatar(pet = pet, size = 50.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = pet.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(accent.badgeBg)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = pet.displaySpecies,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent.badgeText,
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = buildString {
                        append(ageText)
                        pet.formattedLatestWeight?.let {
                            append(" · ")
                            append(it)
                        }
                        pet.formattedLatestTemp?.let {
                            append(" · ")
                            append(it)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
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

/**
 * Floating thumb-zone pill filter placed directly above SymmetricBottomDock on the Today tab.
 * Supports both tap selection and horizontal swipe switching between pets.
 */
@Composable
fun PetFilterPillBar(
    pets: List<Pet>,
    selectedFilterPetUuid: String?,
    onSelectFilter: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (pets.isEmpty()) return

    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 42.dp.toPx() }
    val scrollState = rememberScrollState()
    var accumulatedDrag by remember { mutableFloatStateOf(0f) }

    val options = remember(pets) { listOf<String?>(null) + pets.map { it.uuid } }
    val shape = RoundedCornerShape(PetPulseRadii.Pill)

    GlassSurface(
        modifier = modifier
            .padding(horizontal = 20.dp)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = colors.dockShadow,
                spotColor = colors.dockShadow
            )
            .pointerInput(options, selectedFilterPetUuid) {
                detectHorizontalDragGestures(
                    onDragStart = { accumulatedDrag = 0f },
                    onDragCancel = { accumulatedDrag = 0f },
                    onDragEnd = {
                        val currentIndex = options.indexOf(selectedFilterPetUuid).coerceAtLeast(0)
                        if (accumulatedDrag <= -swipeThresholdPx && currentIndex < options.lastIndex) {
                            haptics.tick()
                            onSelectFilter(options[currentIndex + 1])
                        } else if (accumulatedDrag >= swipeThresholdPx && currentIndex > 0) {
                            haptics.tick()
                            onSelectFilter(options[currentIndex - 1])
                        }
                        accumulatedDrag = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        accumulatedDrag += dragAmount
                    }
                )
            },
        shape = shape,
        blurRadius = 22.dp
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val allSelected = selectedFilterPetUuid == null
            val allBg by animateColorAsState(
                targetValue = if (allSelected) colors.primary else colors.canvas.copy(alpha = 0f),
                label = "filterAllBg"
            )

            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(allBg)
                    .clickable {
                        if (!allSelected) {
                            haptics.tick()
                            onSelectFilter(null)
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Все",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (allSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (allSelected) colors.onPrimary else colors.textSecondary,
                    maxLines = 1
                )
            }

            pets.forEach { pet ->
                val selected = selectedFilterPetUuid == pet.uuid
                val accent = colors.accentAt(pet.accentColorIndex)
                val chipBg by animateColorAsState(
                    targetValue = if (selected) accent.badgeBg else colors.canvas.copy(alpha = 0f),
                    label = "filterPetBg_${pet.uuid}"
                )

                Row(
                    modifier = Modifier
                        .clip(shape)
                        .background(chipBg)
                        .then(
                            if (selected) {
                                Modifier.border(1.dp, accent.tint.copy(alpha = 0.6f), shape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable {
                            if (!selected) {
                                haptics.tick()
                                onSelectFilter(pet.uuid)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent.tint)
                    )
                    Text(
                        text = pet.name,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) accent.badgeText else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SantaHatBadge(modifier: Modifier = Modifier) {
    val isDark = PetPulseTheme.colors.isDark
    val hatRed = if (isDark) Color(0xFFE0525E) else Color(0xFFC42F3B)
    val hatShadow = if (isDark) Color(0xFFB3323E) else Color(0xFF96202A)
    val furColor = if (isDark) Color(0xFFF6F7F9) else Color(0xFFFFFFFF)
    val furBorder = if (isDark) Color(0xFFD0D6DE).copy(alpha = 0.55f) else Color(0xFFBFC8D2).copy(alpha = 0.65f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        withTransform({
            rotate(degrees = 14f, pivot = Offset(w * 0.45f, h * 0.68f))
        }) {
            val conePath = Path().apply {
                moveTo(w * 0.14f, h * 0.68f)
                quadraticTo(w * 0.34f, h * 0.10f, w * 0.78f, h * 0.24f)
                quadraticTo(w * 0.66f, h * 0.40f, w * 0.76f, h * 0.68f)
                close()
            }
            drawPath(path = conePath, color = hatRed)

            val foldPath = Path().apply {
                moveTo(w * 0.52f, h * 0.30f)
                quadraticTo(w * 0.68f, h * 0.44f, w * 0.76f, h * 0.68f)
                lineTo(w * 0.56f, h * 0.68f)
                close()
            }
            drawPath(path = foldPath, color = hatShadow.copy(alpha = 0.55f))

            drawRoundRect(
                color = furBorder,
                topLeft = Offset(w * 0.08f, h * 0.61f),
                size = Size(w * 0.74f, h * 0.24f),
                cornerRadius = CornerRadius(h * 0.12f, h * 0.12f)
            )
            drawRoundRect(
                color = furColor,
                topLeft = Offset(w * 0.10f, h * 0.62f),
                size = Size(w * 0.70f, h * 0.20f),
                cornerRadius = CornerRadius(h * 0.10f, h * 0.10f)
            )

            drawCircle(
                color = furBorder,
                radius = w * 0.135f,
                center = Offset(w * 0.84f, h * 0.28f)
            )
            drawCircle(
                color = furColor,
                radius = w * 0.115f,
                center = Offset(w * 0.84f, h * 0.28f)
            )
        }
    }
}
