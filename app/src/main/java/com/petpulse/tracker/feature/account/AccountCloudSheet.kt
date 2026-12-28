package com.petpulse.tracker.feature.account

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.BuildConfig
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.ui.components.CollapsibleGlassSection
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassDestructiveTextButton
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPasswordField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.PetSegmentedControl
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class AuthTab(val labelRu: String) {
    LOGIN("Вход"),
    REGISTER("Регистрация")
}

private enum class RecoveryStep {
    NONE,
    REQUEST_CODE,
    ENTER_CODE
}

@Composable
fun AccountCloudSheet(
    visible: Boolean,
    state: AccountUiState,
    onDismiss: () -> Unit,
    onCheckHealth: (String) -> Unit,
    onLogin: (url: String, email: String, password: String) -> Unit,
    onRegister: (url: String, email: String, password: String, confirmPassword: String, name: String) -> Unit,
    onForgotPassword: (url: String, email: String, onCodeSent: () -> Unit) -> Unit,
    onResetPassword: (url: String, email: String, code: String, newPassword: String, confirmPassword: String, onSuccess: () -> Unit) -> Unit,
    onRefreshProfile: () -> Unit,
    onLogout: () -> Unit,
    onSyncNow: () -> Unit,
    onForceFullPull: () -> Unit = {},
    onOpenHousehold: () -> Unit,
    onOpenAccountSettings: () -> Unit,
    onOpenSupport: () -> Unit = {},
    onCopyUserId: (String) -> Unit = {},
    onReturnToAdmin: () -> Unit = {}
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val clipboardManager = LocalClipboardManager.current

    var serverUrl by remember(visible, state.session.serverBaseUrl) {
        mutableStateOf(state.session.serverBaseUrl.ifBlank { BuildConfig.DEFAULT_API_BASE_URL })
    }
    var authTab by remember(visible) { mutableStateOf(AuthTab.LOGIN) }
    var recoveryStep by remember(visible) { mutableStateOf(RecoveryStep.NONE) }

    var email by remember(visible) { mutableStateOf("") }
    var password by remember(visible) { mutableStateOf("") }
    var confirmPassword by remember(visible) { mutableStateOf("") }
    var displayName by remember(visible) { mutableStateOf("") }
    var resetCode by remember(visible) { mutableStateOf("") }
    var newPassword by remember(visible) { mutableStateOf("") }
    var confirmNewPassword by remember(visible) { mutableStateOf("") }
    var serverExpanded by remember(visible) { mutableStateOf(false) }
    var confirmLogout by remember(visible) { mutableStateOf(false) }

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
                .heightIn(max = 620.dp)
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
                            text = if (recoveryStep != RecoveryStep.NONE) "Восстановление пароля" else "Аккаунт и облако",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (recoveryStep != RecoveryStep.NONE) "Одноразовый код на email" else "Синхронизация, семья и ИИ",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }

                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Закрыть",
                    onClick = onDismiss
                )
            }

            // Server URL section (debug builds only to prevent redirecting release builds)
            if (BuildConfig.DEBUG) {
                CollapsibleGlassSection(
                    title = "Настройки сервера",
                    subtitle = when (state.healthStatus) {
                        is HealthCheckStatus.Ok -> "Сервер доступен"
                        is HealthCheckStatus.Error -> "Ошибка подключения"
                        HealthCheckStatus.Checking -> "Проверка соединения..."
                        HealthCheckStatus.Idle -> "Сервер по умолчанию"
                    },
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
                        when (state.healthStatus) {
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
                when (recoveryStep) {
                    RecoveryStep.REQUEST_CODE -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Укажите email аккаунта — мы отправим одноразовый 6-значный код для сброса пароля.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                            GlassInputField(
                                value = email,
                                onValueChange = { email = it },
                                label = "Email",
                                placeholder = "you@example.com",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                            )
                            GlassPrimaryButton(
                                text = if (state.isAuthBusy) "Отправка..." else "Отправить код",
                                enabled = !state.isAuthBusy,
                                onClick = {
                                    haptics.confirm()
                                    onForgotPassword(serverUrl, email) {
                                        recoveryStep = RecoveryStep.ENTER_CODE
                                    }
                                }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TextButton(onClick = { recoveryStep = RecoveryStep.NONE }) {
                                    Text("Назад ко входу", color = colors.textSecondary)
                                }
                                TextButton(onClick = { recoveryStep = RecoveryStep.ENTER_CODE }) {
                                    Text("Уже есть код", color = colors.primary)
                                }
                            }
                        }
                    }

                    RecoveryStep.ENTER_CODE -> {
                        val mismatch = confirmNewPassword.isNotEmpty() && newPassword != confirmNewPassword
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassInputField(
                                value = email,
                                onValueChange = { email = it },
                                label = "Email",
                                placeholder = "you@example.com",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                            )
                            GlassInputField(
                                value = resetCode,
                                onValueChange = { raw -> resetCode = raw.filter { it.isDigit() }.take(6) },
                                label = "Код из письма (6 цифр)",
                                placeholder = "123456",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            GlassPasswordField(
                                value = newPassword,
                                onValueChange = { newPassword = it },
                                label = "Новый пароль",
                                placeholder = "Минимум 8 символов"
                            )
                            GlassPasswordField(
                                value = confirmNewPassword,
                                onValueChange = { confirmNewPassword = it },
                                label = "Повторите новый пароль",
                                placeholder = "Повторите пароль",
                                isError = mismatch
                            )
                            if (mismatch) {
                                Text(
                                    text = "Пароли не совпадают",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.terracotta
                                )
                            }
                            GlassPrimaryButton(
                                text = if (state.isAuthBusy) "Сохранение..." else "Сменить пароль",
                                enabled = !state.isAuthBusy && !mismatch,
                                onClick = {
                                    haptics.confirm()
                                    onResetPassword(
                                        serverUrl,
                                        email,
                                        resetCode,
                                        newPassword,
                                        confirmNewPassword
                                    ) {
                                        resetCode = ""
                                        newPassword = ""
                                        confirmNewPassword = ""
                                        password = ""
                                        recoveryStep = RecoveryStep.NONE
                                        authTab = AuthTab.LOGIN
                                    }
                                }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                TextButton(onClick = { recoveryStep = RecoveryStep.REQUEST_CODE }) {
                                    Text("Отправить снова", color = colors.primary)
                                }
                                TextButton(onClick = { recoveryStep = RecoveryStep.NONE }) {
                                    Text("Назад ко входу", color = colors.textSecondary)
                                }
                            }
                        }
                    }

                    RecoveryStep.NONE -> {
                        PetSegmentedControl(
                            items = AuthTab.entries,
                            selectedItem = authTab,
                            labelProvider = { it.labelRu },
                            onItemSelected = { tab ->
                                haptics.tick()
                                authTab = tab
                            }
                        )

                        val regMismatch = authTab == AuthTab.REGISTER &&
                            confirmPassword.isNotEmpty() &&
                            password != confirmPassword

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
                            GlassPasswordField(
                                value = password,
                                onValueChange = { password = it },
                                label = "Пароль",
                                placeholder = if (authTab == AuthTab.REGISTER) "Минимум 8 символов" else "••••••••"
                            )
                            if (authTab == AuthTab.REGISTER) {
                                GlassPasswordField(
                                    value = confirmPassword,
                                    onValueChange = { confirmPassword = it },
                                    label = "Повторите пароль",
                                    placeholder = "Введите пароль ещё раз",
                                    isError = regMismatch
                                )
                                if (regMismatch) {
                                    Text(
                                        text = "Пароли не совпадают",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.terracotta
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    TextButton(
                                        onClick = {
                                            haptics.tick()
                                            recoveryStep = RecoveryStep.REQUEST_CODE
                                        }
                                    ) {
                                        Text(
                                            text = "Забыли пароль?",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.primary
                                        )
                                    }
                                }
                            }

                            GlassPrimaryButton(
                                text = when {
                                    state.isAuthBusy -> "Подождите..."
                                    authTab == AuthTab.LOGIN -> "Войти"
                                    else -> "Создать аккаунт"
                                },
                                enabled = !state.isAuthBusy && !regMismatch,
                                onClick = {
                                    haptics.confirm()
                                    if (authTab == AuthTab.LOGIN) {
                                        onLogin(serverUrl, email, password)
                                    } else {
                                        onRegister(serverUrl, email, password, confirmPassword, displayName)
                                    }
                                }
                            )

                            Text(
                                text = "Для использования PetPulse требуется аккаунт. С тарифом Premium также доступны облачная синхронизация, семья и ИИ-помощник.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }
                    }
                }
            } else {
                val session = state.session
                // Profile card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Card))
                        .background(colors.secondarySurface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AccountAvatar(
                            localPath = session.localAvatarPath,
                            displayName = session.displayName,
                            sizeDp = 48
                        )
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
                            if (session.userId.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PetPulseRadii.Small))
                                        .background(colors.canvas.copy(alpha = if (colors.isDark) 0.45f else 0.7f))
                                        .clickable {
                                            haptics.tick()
                                            clipboardManager.setText(AnnotatedString(session.userId))
                                            onCopyUserId(session.userId)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "ID: ${session.userId}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Скопировать ID",
                                        tint = colors.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Premium badge
                    if (session.isImpersonating) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.honey.copy(alpha = if (colors.isDark) 0.24f else 0.16f))
                                .clickable {
                                    haptics.tick()
                                    onReturnToAdmin()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ManageAccounts,
                                contentDescription = null,
                                tint = colors.honey,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Вернуться в админ-аккаунт${session.adminReturnEmail?.let { " ($it)" }.orEmpty()}",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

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
                                trackColor = colors.surfaceLevel3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            )
                        }
                    }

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
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Account settings entry
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Card))
                        .background(colors.secondarySurface)
                        .clickable {
                            haptics.tick()
                            onOpenAccountSettings()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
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
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ManageAccounts,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Настройки аккаунта",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Имя, фото, email, пароль, сессии",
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

                // Cloud Sync section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Card))
                        .background(colors.secondarySurface)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            Spacer(modifier = Modifier.height(6.dp))
                            GlassSecondaryButton(
                                text = "Загрузить всё из облака",
                                leadingIcon = Icons.Rounded.CloudDownload,
                                onClick = {
                                    haptics.tick()
                                    onForceFullPull()
                                },
                                modifier = Modifier.fillMaxWidth()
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
                        .clickable {
                            haptics.tick()
                            onOpenHousehold()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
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

                // Support entry
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Card))
                        .background(colors.secondarySurface)
                        .clickable {
                            haptics.tick()
                            onOpenSupport()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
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
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SupportAgent,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Поддержка и баг-репорт",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "ИИ-помощь по приложению и заявки админу",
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

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    GlassDestructiveTextButton(
                        text = "Выйти из аккаунта",
                        icon = Icons.Rounded.Logout,
                        onClick = {
                            haptics.warning()
                            confirmLogout = true
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }

    if (confirmLogout) {
        val pendingText = if (state.pendingUploadCount > 0) {
            "\n\nНе отправлено в облако изменений: ${state.pendingUploadCount}. Они сохранятся на этом устройстве и будут доступны при следующем входе в этот аккаунт."
        } else {
            ""
        }
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("Выйти из аккаунта?") },
            text = { Text("Токены будут удалены. Локальные данные останутся привязаны к этому аккаунту до очистки данных или удаления приложения.$pendingText") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLogout = false
                        onLogout()
                    }
                ) {
                    Text("Выйти", color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogout = false }) {
                    Text("Отмена")
                }
            }
        )
    }
}
