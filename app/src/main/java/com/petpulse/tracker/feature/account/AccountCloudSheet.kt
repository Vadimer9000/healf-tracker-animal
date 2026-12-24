package com.petpulse.tracker.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.BuildConfig
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.ui.components.CollapsibleGlassSection
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class AuthTab(val labelRu: String) {
    LOGIN("Вход"),
    REGISTER("Регистрация")
}

@Composable
fun AccountCloudSheet(
    visible: Boolean,
    state: AccountUiState,
    onDismiss: () -> Unit,
    onCheckHealth: (String) -> Unit,
    onLogin: (url: String, email: String, password: String) -> Unit,
    onRegister: (url: String, email: String, password: String, name: String) -> Unit,
    onRefreshProfile: () -> Unit,
    onLogout: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenHousehold: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    var serverUrl by remember(visible, state.session.serverBaseUrl) {
        mutableStateOf(state.session.serverBaseUrl.ifBlank { BuildConfig.DEFAULT_API_BASE_URL })
    }
    var authTab by remember(visible) { mutableStateOf(AuthTab.LOGIN) }
    var email by remember(visible) { mutableStateOf("") }
    var password by remember(visible) { mutableStateOf("") }
    var displayName by remember(visible) { mutableStateOf("") }
    var serverExpanded by remember(visible) { mutableStateOf(false) }

    val dateTimeFmt = remember {
        DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru"))
    }
    val dateFmt = remember {
        DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.forLanguageTag("ru"))
    }

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Small))
                            .background(colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (state.session.canUseCloudFeatures) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Аккаунт и облако",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Синхронизация, семья и ИИ",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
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

            // Server URL section (collapsed by default so login form stays clean)
            CollapsibleGlassSection(
                title = "Настройки сервера",
                subtitle = serverUrl,
                badgeText = if (state.healthStatus is HealthCheckStatus.Error) "Ошибка" else null,
                expanded = serverExpanded || state.healthStatus is HealthCheckStatus.Error,
                onToggle = {
                    haptics.tick()
                    serverExpanded = !serverExpanded
                }
            ) {
                GlassInputField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = "Адрес сервера",
                    placeholder = BuildConfig.DEFAULT_API_BASE_URL,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassSecondaryButton(
                        text = "Проверить связь",
                        leadingIcon = Icons.Rounded.Refresh,
                        tintColor = colors.primary,
                        onClick = {
                            haptics.tick()
                            onCheckHealth(serverUrl)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    when (val hs = state.healthStatus) {
                        HealthCheckStatus.Idle -> Unit
                        HealthCheckStatus.Checking -> CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.primary
                        )
                        is HealthCheckStatus.Ok -> Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Доступен",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary
                            )
                        }
                        is HealthCheckStatus.Error -> Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = colors.terracotta,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Ошибка",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.terracotta
                            )
                        }
                    }
                }
                if (state.healthStatus is HealthCheckStatus.Error) {
                    Text(
                        text = state.healthStatus.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.terracotta
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.terracotta,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(colors.terracotta.copy(alpha = if (colors.isDark) 0.22f else 0.12f))
                        .padding(12.dp)
                )
            }
            if (!state.infoMessage.isNullOrBlank()) {
                Text(
                    text = state.infoMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(colors.primary.copy(alpha = if (colors.isDark) 0.2f else 0.11f))
                        .padding(12.dp)
                )
            }

            if (!state.session.isAuthenticated) {
                // Auth segment
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(colors.secondarySurface)
                        .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                        .padding(4.dp)
                ) {
                    AuthTab.entries.forEach { tab ->
                        val selected = authTab == tab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(if (selected) colors.primary else colors.canvas.copy(alpha = 0f))
                                .clickable {
                                    haptics.tick()
                                    authTab = tab
                                }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.labelRu,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) colors.onPrimary else colors.textSecondary
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (authTab == AuthTab.REGISTER) {
                        GlassInputField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = "Имя",
                            placeholder = "Анна"
                        )
                    }
                    GlassInputField(
                        value = email,
                        onValueChange = { email = it },
                        label = "Email",
                        placeholder = "you@example.com",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                    GlassInputField(
                        value = password,
                        onValueChange = { password = it },
                        label = "Пароль",
                        placeholder = if (authTab == AuthTab.REGISTER) "Минимум 8 символов" else "••••••••",
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )

                    GlassPrimaryButton(
                        text = when {
                            state.isAuthBusy -> "Подождите..."
                            authTab == AuthTab.LOGIN -> "Войти"
                            else -> "Создать аккаунт"
                        },
                        enabled = !state.isAuthBusy,
                        onClick = {
                            haptics.confirm()
                            if (authTab == AuthTab.LOGIN) {
                                onLogin(serverUrl, email, password)
                            } else {
                                onRegister(serverUrl, email, password, displayName)
                            }
                        }
                    )

                    Text(
                        text = "Локальный трекер полностью работает без аккаунта и интернета. Вход нужен только для облачной синхронизации, семьи и ИИ-помощника.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            } else {
                val session = state.session
                // Profile card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Card))
                        .background(colors.secondarySurface)
                        .border(
                            1.dp,
                            if (session.isPremium) colors.primary.copy(alpha = 0.5f) else colors.glassBorder,
                            RoundedCornerShape(PetPulseRadii.Card)
                        )
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.28f else 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = session.displayName.firstOrNull()?.uppercase() ?: "P",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.primary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.displayName.ifBlank { "Пользователь" },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = session.email,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }

                    // Premium badge
                    val badgeBg = if (session.isPremium) colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f) else colors.canvas.copy(alpha = 0.6f)
                    val badgeFg = if (session.isPremium) colors.primary else colors.textSecondary
                    val statusText = if (session.isPremium) {
                        val untilText = session.premiumUntil?.let { ts ->
                            "до ${Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(dateFmt)}"
                        } ?: "бессрочно"
                        val suffix = if (session.inheritedFromHouseholdOwner && !session.hasOwnPremium) " · от семьи" else ""
                        "Premium активен · $untilText$suffix"
                    } else {
                        "Базовый тариф Free"
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(badgeBg)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (session.isPremium) Icons.Rounded.Verified else Icons.Rounded.CloudSync,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelLarge,
                            color = badgeFg
                        )
                    }

                    // AI Quota indicator
                    if (session.isPremium && session.aiQuotaLimit > 0) {
                        val progress = (session.aiQuotaRemaining.toFloat() / session.aiQuotaLimit.toFloat())
                            .coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = colors.honey,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "ИИ-квота за месяц",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary
                                    )
                                }
                                Text(
                                    text = "Осталось ${session.aiQuotaRemaining} из ${session.aiQuotaLimit}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.textPrimary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progress },
                                color = if (session.aiQuotaRemaining == 0) colors.terracotta else colors.primary,
                                trackColor = colors.canvas.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassSecondaryButton(
                            text = if (state.isRefreshingProfile) "Проверка..." else "Обновить права",
                            leadingIcon = Icons.Rounded.Refresh,
                            tintColor = colors.primary,
                            onClick = {
                                if (!state.isRefreshingProfile) {
                                    haptics.tick()
                                    onRefreshProfile()
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        GlassSecondaryButton(
                            text = "Выйти",
                            leadingIcon = Icons.Rounded.Logout,
                            tintColor = colors.terracotta,
                            onClick = {
                                haptics.warning()
                                onLogout()
                            }
                        )
                    }
                }

                // Cloud Sync section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Card))
                        .background(colors.secondarySurface)
                        .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Card))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Облачная синхронизация",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    if (session.isPremium) {
                        val lastSyncText = if (session.lastSyncLocalAt > 0L) {
                            Instant.ofEpochMilli(session.lastSyncLocalAt)
                                .atZone(ZoneId.systemDefault())
                                .format(dateTimeFmt)
                        } else {
                            "Ещё не выполнялась"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Последняя синхронизация",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = lastSyncText,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = colors.textPrimary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Не отправлено",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = "${state.pendingUploadCount}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (state.pendingUploadCount > 0) colors.honeyText else colors.primary
                                )
                            }
                        }

                        if (state.isSyncing) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(colors.primary.copy(alpha = 0.2f)),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.primary
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Синхронизация...",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.primary
                                )
                            }
                        } else {
                            GlassPrimaryButton(
                                text = "Синхронизировать сейчас",
                                leadingIcon = Icons.Rounded.Sync,
                                onClick = {
                                    haptics.confirm()
                                    onSyncNow()
                                }
                            )
                        }
                    } else {
                        Text(
                            text = "С Premium ваши питомцы, анализы, фото и курсы автоматически синхронизируются между устройствами и с семьёй, а также открывается ИИ-помощник для разбора документов и анамнеза.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }

                // Family block button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Card))
                        .background(colors.secondarySurface)
                        .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Card))
                        .clickable {
                            haptics.tick()
                            onOpenHousehold()
                        }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(PetPulseRadii.Small))
                                .background(colors.honeyBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                tint = colors.honeyText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Семья (Общие питомцы)",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = state.household?.name
                                    ?: session.householdName.ifBlank { "Коды приглашений и участники" },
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

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
