package com.petpulse.tracker.feature.settings

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.preferences.HandednessMode
import com.petpulse.tracker.core.preferences.PresetCities
import com.petpulse.tracker.core.preferences.ThemeMode
import com.petpulse.tracker.core.preferences.UserPreferences
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    visible: Boolean,
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onHandednessChange: (HandednessMode) -> Unit,
    onCitySelected: (String) -> Unit,
    cloudStatusLabel: String = "Локальный режим · вход не требуется",
    isCloudActive: Boolean = false,
    onOpenAccountClick: () -> Unit = {},
    onExportBackupClick: () -> Unit = {},
    onImportBackupClick: () -> Unit = {},
    onOpenShowcase: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var showCityPicker by remember(visible) { mutableStateOf(false) }
    var cityQuery by remember(visible, preferences.selectedCity) {
        mutableStateOf(preferences.selectedCity)
    }

    var notificationsGranted by remember(visible) {
        mutableStateOf(isNotificationsGranted(context))
    }
    var exactAlarmsGranted by remember(visible) {
        mutableStateOf(isExactAlarmGranted(context))
    }

    DisposableEffect(lifecycleOwner, visible) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsGranted = isNotificationsGranted(context)
                exactAlarmsGranted = isExactAlarmGranted(context)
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

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Настройки",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(colors.secondarySurface)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Account & Cloud entry
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                    .background(
                        if (isCloudActive) colors.primary.copy(alpha = if (colors.isDark) 0.2f else 0.11f)
                        else colors.secondarySurface
                    )
                    .border(
                        1.dp,
                        if (isCloudActive) colors.primary.copy(alpha = 0.45f) else colors.glassBorder,
                        RoundedCornerShape(PetPulseRadii.Medium)
                    )
                    .clickable {
                        haptics.tick()
                        onDismiss()
                        onOpenAccountClick()
                    }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isCloudActive) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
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

            // Theme mode
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Тема оформления",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        SelectablePillChip(
                            label = mode.labelRu,
                            selected = preferences.themeMode == mode,
                            onClick = {
                                haptics.tick()
                                onThemeModeChange(mode)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Handedness mode
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Управление одной рукой",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HandednessMode.entries.forEach { mode ->
                        SelectablePillChip(
                            label = mode.labelRu,
                            selected = preferences.handednessMode == mode,
                            onClick = {
                                haptics.tick()
                                onHandednessChange(mode)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // City selection for upcoming vet clinic directory
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Город (для справочника клиник)",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(colors.secondarySurface)
                        .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                        .clickable {
                            haptics.tick()
                            showCityPicker = !showCityPicker
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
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

            // Notifications & Exact Alarms status section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Уведомления",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )

                // POST_NOTIFICATIONS
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(colors.secondarySurface)
                        .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(colors.secondarySurface)
                            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                    text = if (exactAlarmsGranted) "Включены (минута в минуту)" else "Отключены (может быть задержка)",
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
                                    runCatching {
                                        val intent = Intent(
                                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        context.startActivity(intent)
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
                }
            }

            // Local JSON backup section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Резервная копия",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GlassSecondaryButton(
                        text = "Экспорт JSON",
                        leadingIcon = Icons.Rounded.Upload,
                        tintColor = colors.primary,
                        onClick = {
                            haptics.tick()
                            onExportBackupClick()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    GlassSecondaryButton(
                        text = "Импорт JSON",
                        leadingIcon = Icons.Rounded.Download,
                        onClick = {
                            haptics.tick()
                            onImportBackupClick()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Link to Design System Showcase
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

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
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
        }
        context.startActivity(intent)
    }
}
