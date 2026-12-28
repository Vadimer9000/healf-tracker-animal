package com.petpulse.tracker.feature.account

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.BuildConfig
import com.petpulse.tracker.core.designsystem.OrganicMeshBackground
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.ui.components.CollapsibleGlassSection
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPasswordField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.PetSegmentedControl

private enum class GateAuthTab(val labelRu: String) {
    LOGIN("Вход"),
    REGISTER("Регистрация")
}

private enum class GateRecoveryStep {
    NONE,
    REQUEST_CODE,
    ENTER_CODE
}

@Composable
fun AuthLoadingScreen() {
    val colors = PetPulseTheme.colors
    OrganicMeshBackground(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pets,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(36.dp)
                    )
                }
                CircularProgressIndicator(
                    modifier = Modifier.size(26.dp),
                    strokeWidth = 2.5.dp,
                    color = colors.primary
                )
            }
        }
    }
}

@Composable
fun AuthGateScreen(
    state: AccountUiState,
    onCheckHealth: (String) -> Unit,
    onLogin: (url: String, email: String, password: String) -> Unit,
    onRegister: (url: String, email: String, password: String, confirmPassword: String, name: String) -> Unit,
    onForgotPassword: (url: String, email: String, onCodeSent: () -> Unit) -> Unit,
    onResetPassword: (url: String, email: String, code: String, newPassword: String, confirmPassword: String, onSuccess: () -> Unit) -> Unit,
    onClearMessages: () -> Unit = {}
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    var serverUrl by remember(state.session.serverBaseUrl) {
        mutableStateOf(state.session.serverBaseUrl.ifBlank { BuildConfig.DEFAULT_API_BASE_URL })
    }
    var authTab by remember { mutableStateOf(GateAuthTab.LOGIN) }
    var recoveryStep by remember { mutableStateOf(GateRecoveryStep.NONE) }

    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var resetCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmNewPassword by remember { mutableStateOf("") }
    var serverExpanded by remember { mutableStateOf(false) }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    OrganicMeshBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(top = statusTop + 28.dp, bottom = navBottom + 24.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Brand header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pets,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(38.dp)
                    )
                }
                Text(
                    text = "PetPulse",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = when (recoveryStep) {
                        GateRecoveryStep.NONE -> "Войдите или создайте аккаунт,\nчтобы начать пользоваться трекером"
                        GateRecoveryStep.REQUEST_CODE -> "Восстановление доступа по email"
                        GateRecoveryStep.ENTER_CODE -> "Введите код из письма и новый пароль"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }

            // Auth card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Card))
                    .background(colors.glassSurface)
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Card))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                            .background(colors.primary.copy(alpha = if (colors.isDark) 0.20f else 0.11f))
                            .padding(12.dp)
                    )
                }

                when (recoveryStep) {
                    GateRecoveryStep.REQUEST_CODE -> {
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
                                    recoveryStep = GateRecoveryStep.ENTER_CODE
                                }
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                onClick = {
                                    onClearMessages()
                                    recoveryStep = GateRecoveryStep.NONE
                                }
                            ) {
                                Text("Назад ко входу", color = colors.textSecondary)
                            }
                            TextButton(
                                onClick = {
                                    onClearMessages()
                                    recoveryStep = GateRecoveryStep.ENTER_CODE
                                }
                            ) {
                                Text("Уже есть код", color = colors.primary)
                            }
                        }
                    }

                    GateRecoveryStep.ENTER_CODE -> {
                        val mismatch = confirmNewPassword.isNotEmpty() && newPassword != confirmNewPassword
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
                                    recoveryStep = GateRecoveryStep.NONE
                                    authTab = GateAuthTab.LOGIN
                                }
                            }
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            TextButton(
                                onClick = {
                                    onClearMessages()
                                    recoveryStep = GateRecoveryStep.REQUEST_CODE
                                }
                            ) {
                                Text("Отправить снова", color = colors.primary)
                            }
                            TextButton(
                                onClick = {
                                    onClearMessages()
                                    recoveryStep = GateRecoveryStep.NONE
                                }
                            ) {
                                Text("Назад ко входу", color = colors.textSecondary)
                            }
                        }
                    }

                    GateRecoveryStep.NONE -> {
                        PetSegmentedControl(
                            items = GateAuthTab.entries,
                            selectedItem = authTab,
                            labelProvider = { it.labelRu },
                            onItemSelected = { tab ->
                                haptics.tick()
                                onClearMessages()
                                authTab = tab
                            }
                        )

                        val regMismatch = authTab == GateAuthTab.REGISTER &&
                            confirmPassword.isNotEmpty() &&
                            password != confirmPassword

                        if (authTab == GateAuthTab.REGISTER) {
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
                            placeholder = if (authTab == GateAuthTab.REGISTER) "Минимум 8 символов" else "••••••••"
                        )
                        if (authTab == GateAuthTab.REGISTER) {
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
                                        onClearMessages()
                                        recoveryStep = GateRecoveryStep.REQUEST_CODE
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
                                authTab == GateAuthTab.LOGIN -> "Войти"
                                else -> "Создать аккаунт"
                            },
                            enabled = !state.isAuthBusy && !regMismatch,
                            onClick = {
                                haptics.confirm()
                                if (authTab == GateAuthTab.LOGIN) {
                                    onLogin(serverUrl, email, password)
                                } else {
                                    onRegister(serverUrl, email, password, confirmPassword, displayName)
                                }
                            }
                        )
                    }
                }
            }

            // Optional collapsible server settings (debug builds only to prevent redirecting release builds)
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
        }
    }
}
