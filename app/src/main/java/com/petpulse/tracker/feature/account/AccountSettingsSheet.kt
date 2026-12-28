package com.petpulse.tracker.feature.account

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.ui.components.CollapsibleGlassSection
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassDestructiveTextButton
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPasswordField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun AccountSettingsSheet(
    visible: Boolean,
    state: AccountUiState,
    onDismiss: () -> Unit,
    onUploadAvatar: (Uri) -> Unit,
    onDeleteAvatar: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onUpdateBirthDate: (String?) -> Unit = {},
    onChangeEmail: (newEmail: String, currentPassword: String) -> Unit,
    onChangePassword: (currentPassword: String, newPassword: String, confirmPassword: String) -> Unit,
    onLogoutAll: () -> Unit,
    onDeleteAccount: (password: String) -> Unit,
    onCopyUserId: (String) -> Unit = {}
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val clipboardManager = LocalClipboardManager.current
    val session = state.session

    var nameExpanded by remember(visible) { mutableStateOf(false) }
    var emailExpanded by remember(visible) { mutableStateOf(false) }
    var passwordExpanded by remember(visible) { mutableStateOf(false) }
    var deleteExpanded by remember(visible) { mutableStateOf(false) }

    var newName by remember(visible, session.displayName) { mutableStateOf(session.displayName) }
    var newEmail by remember(visible, session.email) { mutableStateOf(session.email) }
    var emailCurrentPassword by remember(visible) { mutableStateOf("") }

    var currentPassword by remember(visible) { mutableStateOf("") }
    var newPassword by remember(visible) { mutableStateOf("") }
    var confirmNewPassword by remember(visible) { mutableStateOf("") }

    var deletePassword by remember(visible) { mutableStateOf("") }
    var showLogoutAllConfirm by remember(visible) { mutableStateOf(false) }
    var showDeleteAccountConfirm by remember(visible) { mutableStateOf(false) }
    var showBirthDatePicker by remember(visible) { mutableStateOf(false) }
    var pendingBirthDate by remember(visible) { mutableStateOf<LocalDate?>(null) }
    val birthDateFormatter = remember { DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ru")) }
    val parsedBirthDate = remember(session.birthDate) {
        session.birthDate?.let { raw -> runCatching { LocalDate.parse(raw) }.getOrNull() }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadAvatar(uri)
        }
    }

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Настройки аккаунта",
                        style = MaterialTheme.typography.titleLarge,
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
                                .background(colors.secondarySurface)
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
                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Закрыть",
                    onClick = onDismiss
                )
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

            // Avatar card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Card))
                    .background(colors.secondarySurface)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AccountAvatar(
                    localPath = session.localAvatarPath,
                    displayName = session.displayName,
                    sizeDp = 56
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Фото профиля",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassSecondaryButton(
                            text = "Загрузить",
                            leadingIcon = Icons.Rounded.PhotoCamera,
                            tintColor = colors.primary,
                            onClick = {
                                if (!state.isAuthBusy) {
                                    haptics.tick()
                                    avatarPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (!session.avatarFileId.isNullOrBlank()) {
                            GlassIconButton(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "Удалить фото",
                                onClick = {
                                    if (!state.isAuthBusy) {
                                        haptics.warning()
                                        onDeleteAvatar()
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Display name
            CollapsibleGlassSection(
                title = "Имя",
                subtitle = session.displayName.ifBlank { "Не указано" },
                expanded = nameExpanded,
                onToggle = {
                    haptics.tick()
                    nameExpanded = !nameExpanded
                }
            ) {
                GlassInputField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = "Отображаемое имя",
                    placeholder = "Анна"
                )
                GlassPrimaryButton(
                    text = if (state.isAuthBusy) "Сохранение..." else "Сохранить имя",
                    enabled = !state.isAuthBusy,
                    onClick = {
                        haptics.confirm()
                        onUpdateDisplayName(newName)
                    }
                )
            }

            // Birth date (can only be set once; activates birthday theme on that day)
            val isBirthDateLocked = parsedBirthDate != null
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Card))
                    .background(colors.secondarySurface)
                    .then(
                        if (!isBirthDateLocked) {
                            Modifier.clickable {
                                haptics.tick()
                                showBirthDatePicker = true
                            }
                        } else {
                            Modifier
                        }
                    )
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
                        imageVector = Icons.Rounded.Cake,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Дата рождения",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (parsedBirthDate != null) {
                                "${parsedBirthDate.format(birthDateFormatter)} · указана навсегда"
                            } else {
                                "Не указана · можно указать 1 раз"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (parsedBirthDate != null) colors.primary else colors.textSecondary
                        )
                    }
                }
                if (isBirthDateLocked) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Изменение недоступно",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = "Указать",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primary
                    )
                }
            }

            // Email
            CollapsibleGlassSection(
                title = "Email",
                subtitle = session.email,
                expanded = emailExpanded,
                onToggle = {
                    haptics.tick()
                    emailExpanded = !emailExpanded
                }
            ) {
                GlassInputField(
                    value = newEmail,
                    onValueChange = { newEmail = it },
                    label = "Новый email",
                    placeholder = "you@example.com",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                )
                GlassPasswordField(
                    value = emailCurrentPassword,
                    onValueChange = { emailCurrentPassword = it },
                    label = "Текущий пароль",
                    placeholder = "Для подтверждения"
                )
                GlassPrimaryButton(
                    text = if (state.isAuthBusy) "Сохранение..." else "Изменить email",
                    enabled = !state.isAuthBusy,
                    onClick = {
                        haptics.confirm()
                        onChangeEmail(newEmail, emailCurrentPassword)
                    }
                )
            }

            // Password
            val newPwMismatch = confirmNewPassword.isNotEmpty() && newPassword != confirmNewPassword
            CollapsibleGlassSection(
                title = "Пароль",
                subtitle = "Смена пароля завершит другие сессии",
                expanded = passwordExpanded,
                onToggle = {
                    haptics.tick()
                    passwordExpanded = !passwordExpanded
                }
            ) {
                GlassPasswordField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it },
                    label = "Текущий пароль",
                    placeholder = "••••••••"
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
                    isError = newPwMismatch
                )
                if (newPwMismatch) {
                    Text(
                        text = "Пароли не совпадают",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.terracotta
                    )
                }
                GlassPrimaryButton(
                    text = if (state.isAuthBusy) "Сохранение..." else "Сменить пароль",
                    enabled = !state.isAuthBusy && !newPwMismatch,
                    onClick = {
                        haptics.confirm()
                        onChangePassword(currentPassword, newPassword, confirmNewPassword)
                    }
                )
            }

            // Logout all devices
            GlassSecondaryButton(
                text = "Выйти на всех устройствах",
                leadingIcon = Icons.Rounded.Devices,
                tintColor = colors.honeyText,
                onClick = {
                    if (!state.isAuthBusy) {
                        haptics.warning()
                        showLogoutAllConfirm = true
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            // Danger zone: delete account
            CollapsibleGlassSection(
                title = "Удаление аккаунта",
                subtitle = "Безвозвратно удалит профиль из облака",
                expanded = deleteExpanded,
                onToggle = {
                    haptics.tick()
                    deleteExpanded = !deleteExpanded
                }
            ) {
                Text(
                    text = "Ваш облачный профиль будет удалён. Локальные данные питомцев на этом устройстве останутся. Если вы единственный участник семьи, облачные копии семьи также будут удалены.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                GlassPasswordField(
                    value = deletePassword,
                    onValueChange = { deletePassword = it },
                    label = "Подтвердите паролем",
                    placeholder = "Текущий пароль"
                )
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    GlassDestructiveTextButton(
                        text = "Удалить аккаунт навсегда",
                        icon = Icons.Rounded.DeleteForever,
                        onClick = {
                            if (!state.isAuthBusy && deletePassword.isNotBlank()) {
                                haptics.warning()
                                showDeleteAccountConfirm = true
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }

    if (showBirthDatePicker && parsedBirthDate == null) {
        GlassCalendarSheet(
            visible = true,
            initialDate = LocalDate.of(1995, 1, 1),
            maxDate = LocalDate.now(),
            minYear = 1920,
            title = "Дата рождения (1 раз)",
            onDismiss = { showBirthDatePicker = false },
            onConfirm = { picked ->
                showBirthDatePicker = false
                pendingBirthDate = picked
            }
        )
    }

    pendingBirthDate?.let { chosen ->
        AlertDialog(
            onDismissRequest = { pendingBirthDate = null },
            title = { Text("Сохранить дату рождения?") },
            text = {
                Text(
                    "Вы выбрали ${chosen.format(birthDateFormatter)}. " +
                        "Дату рождения можно указать только один раз — изменить или удалить её потом нельзя."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingBirthDate = null
                        haptics.confirm()
                        onUpdateBirthDate(chosen.toString())
                    }
                ) {
                    Text("Сохранить навсегда", color = colors.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBirthDate = null }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (showLogoutAllConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutAllConfirm = false },
            title = { Text("Выйти на всех устройствах?") },
            text = { Text("Все активные сессии, включая текущую, будут завершены. Локальные данные сохранятся.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutAllConfirm = false
                        onLogoutAll()
                    }
                ) {
                    Text("Выйти везде", color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutAllConfirm = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountConfirm = false },
            title = { Text("Удалить аккаунт?") },
            text = { Text("Это действие нельзя отменить. Облачный профиль ${session.email} будет удалён навсегда.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteAccountConfirm = false
                        onDeleteAccount(deletePassword)
                    }
                ) {
                    Text("Удалить", color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountConfirm = false }) {
                    Text("Отмена")
                }
            }
        )
    }
}

@Composable
fun AccountAvatar(
    localPath: String?,
    displayName: String,
    sizeDp: Int = 46,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val avatarFile = remember(localPath) {
        localPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
    }
    Box(
        modifier = modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(colors.primary.copy(alpha = if (colors.isDark) 0.28f else 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        if (avatarFile != null) {
            AsyncImage(
                model = avatarFile,
                contentDescription = "Аватар",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = displayName.firstOrNull()?.uppercase() ?: "P",
                style = MaterialTheme.typography.titleLarge,
                color = colors.primary
            )
        }
    }
}
