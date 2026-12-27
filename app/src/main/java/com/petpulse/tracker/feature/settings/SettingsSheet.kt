package com.petpulse.tracker.feature.settings

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.petpulse.tracker.BuildConfig
import com.petpulse.tracker.core.designsystem.OrganicMeshBackground
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.SeasonalThemeOverlay
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.designsystem.petPulseColorsFor
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.preferences.AppIconManager
import com.petpulse.tracker.core.preferences.AppIconOption
import com.petpulse.tracker.core.preferences.ColorPalette
import com.petpulse.tracker.core.preferences.PresetCities
import com.petpulse.tracker.core.preferences.ThemeMode
import com.petpulse.tracker.core.preferences.UserPreferences
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.GlassSwitchRow
import com.petpulse.tracker.core.ui.components.PetAvatar
import com.petpulse.tracker.core.ui.components.PetSegmentedControl
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.core.ui.components.WheelTimePickerSheet
import com.petpulse.tracker.feature.account.AccountAvatar
import java.time.LocalTime
import java.util.Locale

private val SNOOZE_OPTIONS_MINUTES = listOf(15, 30, 60, 120)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    visible: Boolean,
    preferences: UserPreferences,
    isPremium: Boolean = false,
    isAdmin: Boolean = false,
    onDismiss: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onColorPaletteChange: (ColorPalette) -> Unit,
    onAppIconChange: (AppIconOption) -> Unit = {},
    onLockedAppIconClick: () -> Unit = {},
    onSeasonalThemesEnabledChange: (Boolean) -> Unit = {},
    onBirthdayThemeEnabledChange: (Boolean) -> Unit = {},
    activeSeasonalOverlay: SeasonalThemeOverlay = SeasonalThemeOverlay.NONE,
    isNewYearSeasonActive: Boolean = false,
    isBirthdayActive: Boolean = false,
    onHapticsEnabledChange: (Boolean) -> Unit,
    onAutoSyncEnabledChange: (Boolean) -> Unit,
    onAutoSyncWifiOnlyChange: (Boolean) -> Unit,
    onQuietHoursEnabledChange: (Boolean) -> Unit,
    onQuietHoursStartChange: (Int) -> Unit,
    onQuietHoursEndChange: (Int) -> Unit,
    onSnoozeMinutesChange: (Int) -> Unit,
    onCitySelected: (String) -> Unit,
    loadCacheSizeBytes: suspend () -> Long = { 0L },
    onClearCacheClick: () -> Unit = {},
    onResetLocalDataClick: () -> Unit = {},
    cloudStatusLabel: String = "Требуется вход в аккаунт",
    accountDisplayName: String = "",
    accountLocalAvatarPath: String? = null,
    isCloudActive: Boolean = false,
    onOpenAccountClick: () -> Unit = {},
    onOpenAdminPanelClick: () -> Unit = {},
    onExportBackupClick: () -> Unit = {},
    onImportBackupClick: () -> Unit = {},
    onExactAlarmGranted: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    archivedPets: List<Pet> = emptyList(),
    onRestorePetClick: (Pet) -> Unit = {},
    onOpenShowcase: () -> Unit
) {
    BackHandler(enabled = visible) {
        onDismiss()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 10 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 10 })
    ) {
        val colors = PetPulseTheme.colors
        val haptics = currentAppHaptics()
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current

        var showCityPicker by remember(visible) { mutableStateOf(false) }
        var cityQuery by remember(visible) { mutableStateOf("") }
        var cacheSizeBytes by remember(visible) { mutableLongStateOf(0L) }
        var pickingQuietStart by remember(visible) { mutableStateOf(false) }
        var pickingQuietEnd by remember(visible) { mutableStateOf(false) }
        var showResetDialogStep1 by remember(visible) { mutableStateOf(false) }
        var showResetDialogStep2 by remember(visible) { mutableStateOf(false) }
        var showExactAlarmHelpDialog by remember(visible) { mutableStateOf(false) }
        var cacheReloadTick by remember(visible) { mutableLongStateOf(0L) }

        var notificationsGranted by remember(visible) {
            mutableStateOf(isNotificationsGranted(context))
        }
        var exactAlarmsGranted by remember(visible) {
            mutableStateOf(isExactAlarmGranted(context))
        }

        LaunchedEffect(visible, cacheReloadTick) {
            if (visible) {
                cacheSizeBytes = runCatching { loadCacheSizeBytes() }.getOrDefault(0L)
            }
        }

        DisposableEffect(lifecycleOwner, visible) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    notificationsGranted = isNotificationsGranted(context)
                    cacheReloadTick += 1L
                    val nowExact = isExactAlarmGranted(context)
                    val wasExact = exactAlarmsGranted
                    exactAlarmsGranted = nowExact
                    if (!wasExact && nowExact) {
                        onExactAlarmGranted()
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        val notificationPermLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            notificationsGranted = granted || isNotificationsGranted(context)
        }

        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        OrganicMeshBackground(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = statusTop + 10.dp, start = 16.dp, end = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Назад",
                        onClick = onDismiss
                    )
                    Text(
                        text = "Настройки",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = navBottom + 28.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // 1. Account entry
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Card))
                            .background(
                                if (isCloudActive) colors.primary.copy(alpha = if (colors.isDark) 0.16f else 0.11f)
                                else colors.secondarySurface
                            )
                            .clickable {
                                haptics.tick()
                                onOpenAccountClick()
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (accountDisplayName.isNotBlank() || !accountLocalAvatarPath.isNullOrBlank()) {
                                AccountAvatar(
                                    localPath = accountLocalAvatarPath,
                                    displayName = accountDisplayName,
                                    sizeDp = 42
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isCloudActive) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Аккаунт и облако",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = cloudStatusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCloudActive) colors.primary else colors.textSecondary
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.textSecondary
                        )
                    }

                    // 1b. Admin panel entry (visible strictly to administrators)
                    if (isAdmin) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Card))
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.12f))
                                .border(
                                    width = 1.dp,
                                    color = colors.primary.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(PetPulseRadii.Card)
                                )
                                .clickable {
                                    haptics.tick()
                                    onOpenAdminPanelClick()
                                }
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary.copy(alpha = if (colors.isDark) 0.30f else 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Админ-панель",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "Пользователи, Premium, блокировки, пароли",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.primary
                            )
                        }
                    }

                    // 2. Appearance (Theme Mode + Color Palettes)
                    SettingsSection(title = "Оформление") {
                        PetSegmentedControl(
                            items = ThemeMode.entries,
                            selectedItem = preferences.themeMode,
                            labelProvider = { it.labelRu },
                            onItemSelected = { mode ->
                                haptics.tick()
                                onThemeModeChange(mode)
                            }
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Цветовая палитра",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ColorPalette.entries.forEach { palette ->
                                val isSupported = palette != ColorPalette.DYNAMIC || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                                PaletteSwatchCard(
                                    palette = palette,
                                    isDark = colors.isDark,
                                    selected = preferences.colorPalette == palette,
                                    enabled = isSupported,
                                    onClick = {
                                        if (isSupported) {
                                            haptics.tick()
                                            onColorPaletteChange(palette)
                                        }
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Иконка приложения",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                            if (!isPremium) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.12f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Premium",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primary
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val effectiveSelectedIcon = if (isPremium) {
                                preferences.appIcon
                            } else {
                                AppIconOption.BASE
                            }
                            AppIconOption.entries.forEach { option ->
                                val locked = option.isPremium && !isPremium
                                val selected = effectiveSelectedIcon == option
                                AppIconPickerCard(
                                    option = option,
                                    selected = selected,
                                    locked = locked,
                                    onClick = {
                                        haptics.tick()
                                        if (locked) {
                                            onLockedAppIconClick()
                                        } else {
                                            onAppIconChange(option)
                                        }
                                    }
                                )
                            }
                        }

                        if (activeSeasonalOverlay != SeasonalThemeOverlay.NONE) {
                            Spacer(modifier = Modifier.height(6.dp))
                            val bannerLabel = when (activeSeasonalOverlay) {
                                SeasonalThemeOverlay.NEW_YEAR -> "Сейчас активна: Новогодняя тема (15 дек – 15 янв)"
                                SeasonalThemeOverlay.BIRTHDAY -> "Сейчас активна: Праздничная тема — с днём рождения!"
                                SeasonalThemeOverlay.NONE -> ""
                            }
                            Text(
                                text = bannerLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                    .background(colors.primary.copy(alpha = if (colors.isDark) 0.20f else 0.11f))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }

                        if (isNewYearSeasonActive) {
                            GlassSwitchRow(
                                title = "Новогодняя тема",
                                subtitle = "Действует с 15 декабря по 15 января",
                                checked = preferences.seasonalThemesEnabled,
                                onCheckedChange = {
                                    haptics.tick()
                                    onSeasonalThemesEnabledChange(it)
                                }
                            )
                        }
                        if (isBirthdayActive) {
                            GlassSwitchRow(
                                title = "Тема дня рождения",
                                subtitle = "Включена в ваш день рождения",
                                checked = preferences.birthdayThemeEnabled,
                                onCheckedChange = {
                                    haptics.tick()
                                    onBirthdayThemeEnabledChange(it)
                                }
                            )
                        }
                    }

                    // 3. Cloud Sync settings
                    SettingsSection(title = "Синхронизация") {
                        GlassSwitchRow(
                            title = "Автосинхронизация",
                            subtitle = "Мгновенная отправка изменений и автообновление с партнёром при открытом приложении",
                            checked = preferences.autoSyncEnabled,
                            onCheckedChange = {
                                haptics.tick()
                                onAutoSyncEnabledChange(it)
                            }
                        )
                        GlassSwitchRow(
                            title = "Только по Wi-Fi",
                            subtitle = "Экономить мобильный трафик",
                            checked = preferences.autoSyncWifiOnly,
                            onCheckedChange = {
                                haptics.tick()
                                onAutoSyncWifiOnlyChange(it)
                            }
                        )
                    }

                    // 4. Notifications & Quiet Hours & Snooze
                    SettingsSection(title = "Уведомления") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.10f))
                                .clickable {
                                    haptics.tick()
                                    onOpenNotificationSettings()
                                }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Тонкая настройка уведомлений",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primary
                                    )
                                    Text(
                                        text = "Прививки, глистогонка, визиты, корм и ответы ИИ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.primary
                            )
                        }

                        // POST_NOTIFICATIONS
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.secondarySurface)
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = null,
                                    tint = if (notificationsGranted) colors.primary else colors.terracotta,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Показ уведомлений",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = if (notificationsGranted) "Разрешено" else "Не разрешено",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (notificationsGranted) colors.primary else colors.terracotta
                                    )
                                }
                            }
                            if (!notificationsGranted) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                                        .clickable {
                                            haptics.tick()
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                openAppNotificationSettings(context)
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "Разрешить",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primary
                                    )
                                }
                            }
                        }

                        // SCHEDULE_EXACT_ALARM (API 31+)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                    .background(colors.secondarySurface)
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Alarm,
                                            contentDescription = null,
                                            tint = if (exactAlarmsGranted) colors.primary else colors.honeyText,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "Точные будильники",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.textPrimary
                                            )
                                            Text(
                                                text = if (exactAlarmsGranted) "Включены (минута в минуту)" else "Отключены (возможна задержка)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (exactAlarmsGranted) colors.primary else colors.honeyText
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                            .background(
                                                if (exactAlarmsGranted) colors.canvas.copy(alpha = 0.6f)
                                                else colors.honeyBg
                                            )
                                            .clickable {
                                                haptics.tick()
                                                if (!openExactAlarmSettings(context)) {
                                                    showExactAlarmHelpDialog = true
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = if (exactAlarmsGranted) "Настройки" else "Включить",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (exactAlarmsGranted) colors.textSecondary else colors.honeyText
                                        )
                                    }
                                }
                                if (!exactAlarmsGranted) {
                                    Text(
                                        text = "Если система не даёт включить переключатель, откройте «Инструкция» — на Android\u00A013+ для APK иногда нужно разрешить ограниченные настройки.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                                .background(colors.canvas.copy(alpha = 0.65f))
                                                .clickable {
                                                    haptics.tick()
                                                    openAppDetailsSettings(context)
                                                }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                text = "О приложении",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                color = colors.textPrimary
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                                .background(colors.canvas.copy(alpha = 0.65f))
                                                .clickable {
                                                    haptics.tick()
                                                    showExactAlarmHelpDialog = true
                                                }
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                text = "Инструкция",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                color = colors.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Quiet hours
                        GlassSwitchRow(
                            title = "Тихие часы",
                            subtitle = "Без звука для обычных напоминаний (критичные звучат всегда)",
                            checked = preferences.quietHoursEnabled,
                            onCheckedChange = {
                                haptics.tick()
                                onQuietHoursEnabledChange(it)
                            }
                        )
                        if (preferences.quietHoursEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                QuietTimeChip(
                                    label = "С",
                                    minutes = preferences.quietHoursStartMinutes,
                                    onClick = {
                                        haptics.tick()
                                        pickingQuietStart = true
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                QuietTimeChip(
                                    label = "До",
                                    minutes = preferences.quietHoursEndMinutes,
                                    onClick = {
                                        haptics.tick()
                                        pickingQuietEnd = true
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Snooze interval
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.secondarySurface)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Кнопка «Отложить» в уведомлении",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = colors.textPrimary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SNOOZE_OPTIONS_MINUTES.forEach { mins ->
                                    val label = if (mins >= 60) "${mins / 60} ч" else "$mins мин"
                                    SelectablePillChip(
                                        label = label,
                                        selected = preferences.snoozeMinutes == mins,
                                        onClick = {
                                            haptics.tick()
                                            onSnoozeMinutesChange(mins)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // 5. Interaction
                    SettingsSection(title = "Взаимодействие") {
                        GlassSwitchRow(
                            title = "Тактильный отклик",
                            subtitle = "Лёгкая вибрация при нажатиях и переключениях",
                            checked = preferences.hapticsEnabled,
                            onCheckedChange = { enabled ->
                                onHapticsEnabledChange(enabled)
                            }
                        )
                    }

                    // 6. City
                    SettingsSection(title = "Город (для справочника клиник)") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.secondarySurface)
                                .clickable {
                                    haptics.tick()
                                    showCityPicker = !showCityPicker
                                }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationCity,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = preferences.selectedCity.ifBlank { "Выбрать город" },
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = if (preferences.selectedCity.isBlank()) colors.textSecondary else colors.textPrimary
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.textSecondary
                            )
                        }

                        if (showCityPicker) {
                            GlassInputField(
                                value = cityQuery,
                                onValueChange = { cityQuery = it },
                                label = "Поиск или свой город",
                                placeholder = "Например, Калининград"
                            )

                            val filteredCities = remember(cityQuery) {
                                val trimmed = cityQuery.trim()
                                if (trimmed.isEmpty()) {
                                    PresetCities.majorRussianCities
                                } else {
                                    PresetCities.majorRussianCities.filter {
                                        it.contains(trimmed, ignoreCase = true)
                                    }
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                filteredCities.forEach { city ->
                                    SelectablePillChip(
                                        label = city,
                                        selected = preferences.selectedCity.equals(city, ignoreCase = true),
                                        onClick = {
                                            haptics.confirm()
                                            cityQuery = city
                                            onCitySelected(city)
                                            showCityPicker = false
                                        }
                                    )
                                }
                            }

                            if (cityQuery.trim().isNotEmpty() &&
                                PresetCities.majorRussianCities.none { it.equals(cityQuery.trim(), ignoreCase = true) }
                            ) {
                                GlassPrimaryButton(
                                    text = "Сохранить «${cityQuery.trim()}»",
                                    onClick = {
                                        haptics.confirm()
                                        onCitySelected(cityQuery.trim())
                                        showCityPicker = false
                                    }
                                )
                            }
                        }
                    }

                    // 7. Data, Cache & Backup
                    SettingsSection(title = "Данные и резервная копия") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassSecondaryButton(
                                text = "Экспорт ZIP",
                                leadingIcon = Icons.Rounded.Upload,
                                onClick = {
                                    haptics.tick()
                                    onExportBackupClick()
                                },
                                modifier = Modifier.weight(1f)
                            )
                            GlassSecondaryButton(
                                text = "Импорт ZIP/JSON",
                                leadingIcon = Icons.Rounded.Download,
                                onClick = {
                                    haptics.tick()
                                    onImportBackupClick()
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.secondarySurface)
                                .clickable {
                                    haptics.tick()
                                    onClearCacheClick()
                                    cacheSizeBytes = 0L
                                    cacheReloadTick += 1L
                                }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CleaningServices,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Очистить кэш",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "Временные файлы и кэш изображений",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            Text(
                                text = formatBytesRu(cacheSizeBytes),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textSecondary
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.terracotta.copy(alpha = if (colors.isDark) 0.16f else 0.08f))
                                .clickable {
                                    haptics.warning()
                                    showResetDialogStep1 = true
                                }
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteForever,
                                contentDescription = null,
                                tint = colors.terracotta,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Сбросить локальные данные",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.terracotta
                                )
                                Text(
                                    text = "Удалит питомцев, записи и фото на этом устройстве",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }

                    // 7.5 Archived pets (shown only when present)
                    if (archivedPets.isNotEmpty()) {
                        SettingsSection(title = "Архивные питомцы (${archivedPets.size})") {
                            archivedPets.forEach { pet ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                        .background(colors.secondarySurface)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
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
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                            .background(colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                                            .clickable {
                                                haptics.confirm()
                                                onRestorePetClick(pet)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Restore,
                                                contentDescription = "Вернуть из архива",
                                                tint = colors.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Вернуть",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = colors.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 8. About
                    SettingsSection(title = "О приложении") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.secondarySurface)
                                .padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "PetPulse",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Версия ${BuildConfig.VERSION_NAME} (сборка ${BuildConfig.VERSION_CODE}) · кг, °C",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        if (BuildConfig.DEBUG) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                    .background(colors.secondarySurface)
                                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                                    .clickable {
                                        haptics.tick()
                                        onDismiss()
                                        onOpenShowcase()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Palette,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "UI-витрина эталонного стиля",
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "Предпросмотр компонентов дизайн-системы",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                    }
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
            }
        }

        // Quiet hours time pickers
        WheelTimePickerSheet(
            visible = pickingQuietStart,
            initialTime = LocalTime.of(preferences.quietHoursStartMinutes / 60, preferences.quietHoursStartMinutes % 60),
            title = "Начало тихих часов",
            onDismiss = { pickingQuietStart = false },
            onConfirm = { time ->
                onQuietHoursStartChange(time.hour * 60 + time.minute)
                pickingQuietStart = false
            }
        )
        WheelTimePickerSheet(
            visible = pickingQuietEnd,
            initialTime = LocalTime.of(preferences.quietHoursEndMinutes / 60, preferences.quietHoursEndMinutes % 60),
            title = "Окончание тихих часов",
            onDismiss = { pickingQuietEnd = false },
            onConfirm = { time ->
                onQuietHoursEndChange(time.hour * 60 + time.minute)
                pickingQuietEnd = false
            }
        )

        if (showResetDialogStep1) {
            AlertDialog(
                onDismissRequest = { showResetDialogStep1 = false },
                title = { Text("Сбросить локальные данные?") },
                text = { Text("Все питомцы, замеры, курсы, визиты и фотографии на этом устройстве будут удалены. Рекомендуем сначала сделать экспорт ZIP. Если подключён облачный аккаунт, при следующей синхронизации данные подтянутся с сервера.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showResetDialogStep1 = false
                            showResetDialogStep2 = true
                        }
                    ) {
                        Text("Продолжить", color = colors.terracotta)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetDialogStep1 = false }) {
                        Text("Отмена")
                    }
                }
            )
        }

        if (showExactAlarmHelpDialog) {
            AlertDialog(
                onDismissRequest = { showExactAlarmHelpDialog = false },
                title = { Text("Как включить точные будильники") },
                text = {
                    Text(
                        "1. Откройте «Настройки» → «Приложения» → «PetPulse».\n" +
                            "2. Если переключатель «Будильники и напоминания» неактивен (Android\u00A013+ для APK), нажмите ⋮ в правом верхнем углу экрана «О приложении» → «Разрешить ограниченные настройки».\n" +
                            "3. Затем вернитесь и включите «Будильники и напоминания» (на некоторых прошивках также помогает отключить экономию заряда для PetPulse)."
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showExactAlarmHelpDialog = false
                            openAppDetailsSettings(context)
                        }
                    ) {
                        Text("Открыть настройки", color = colors.primary)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showExactAlarmHelpDialog = false }) {
                        Text("Закрыть")
                    }
                }
            )
        }

        if (showResetDialogStep2) {
            AlertDialog(
                onDismissRequest = { showResetDialogStep2 = false },
                title = { Text("Вы точно уверены?") },
                text = { Text("Локальные данные будут удалены без возможности восстановления на этом устройстве. Облачный аккаунт и данные на сервере не удаляются — при синхронизации они вернутся.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showResetDialogStep2 = false
                            onResetLocalDataClick()
                        }
                    ) {
                        Text("Удалить всё", color = colors.terracotta)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showResetDialogStep2 = false }) {
                        Text("Отмена")
                    }
                }
            )
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = PetPulseTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textSecondary,
            modifier = Modifier.padding(start = 2.dp)
        )
        content()
    }
}

@Composable
private fun QuietTimeChip(
    label: String,
    minutes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val text = String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(colors.secondarySurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Bedtime,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = colors.textPrimary
        )
    }
}

@Composable
private fun PaletteSwatchCard(
    palette: ColorPalette,
    isDark: Boolean,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val preview = petPulseColorsFor(palette, isDark)
    val swatchBrush = if (palette == ColorPalette.DYNAMIC) {
        Brush.linearGradient(
            listOf(Color(0xFF4285F4), Color(0xFF34A853), Color(0xFFFBBC05), Color(0xFFEA4335))
        )
    } else {
        Brush.linearGradient(listOf(preview.primary, preview.blobPrimary))
    }

    Column(
        modifier = Modifier
            .width(104.dp)
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(
                if (selected) colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.11f)
                else colors.secondarySurface
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.primary else colors.glassBorder,
                shape = RoundedCornerShape(PetPulseRadii.Medium)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(swatchBrush)
                .border(1.dp, Color.Black.copy(alpha = 0.08f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (palette == ColorPalette.DYNAMIC) Color.White else preview.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Text(
            text = palette.labelRu,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = when {
                !enabled -> colors.textSecondary.copy(alpha = 0.5f)
                selected -> colors.primary
                else -> colors.textPrimary
            },
            maxLines = 1
        )
    }
}

@Composable
private fun AppIconPickerCard(
    option: AppIconOption,
    selected: Boolean,
    locked: Boolean,
    onClick: () -> Unit
) {
    val colors = PetPulseTheme.colors
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selected) colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                else colors.secondarySurface
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.primary else colors.glassBorder,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = AppIconManager.previewDrawableRes(option)),
            contentDescription = option.labelRu,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .alpha(if (locked) 0.55f else 1f)
        )
        if (locked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.36f)),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Доступно в Premium",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        } else if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(colors.primary)
                    .border(1.5.dp, colors.secondarySurface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Выбрано",
                    tint = colors.onPrimary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

private fun formatBytesRu(bytes: Long): String {
    if (bytes < 1024L) return "$bytes Б"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f КБ", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.1f МБ", mb)
}

private fun isNotificationsGranted(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
}

private fun isExactAlarmGranted(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        am?.canScheduleExactAlarms() == true
    } else {
        true
    }
}

private fun openAppNotificationSettings(context: Context) {
    runCatching {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        openAppDetailsSettings(context)
    }
}

private fun openExactAlarmSettings(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val packageUri = Uri.parse("package:${context.packageName}")
    val candidates = listOf(
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    for (intent in candidates) {
        val opened = runCatching {
            context.startActivity(intent)
        }.isSuccess
        if (opened) return true
    }
    return false
}

private fun openAppDetailsSettings(context: Context) {
    runCatching {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
