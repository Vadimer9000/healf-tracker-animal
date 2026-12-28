package com.petpulse.tracker.feature.account

import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HouseholdSheet(
    visible: Boolean,
    state: AccountUiState,
    onDismiss: () -> Unit,
    onLoadHousehold: () -> Unit,
    onCreateInvite: () -> Unit,
    onJoinHousehold: (String, onDone: (Boolean, String) -> Unit) -> Unit,
    onLeaveHousehold: (onDone: (Boolean, String) -> Unit) -> Unit,
    onShowToast: (String) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val context = LocalContext.current

    var joinCode by remember(visible) { mutableStateOf("") }
    var confirmLeave by remember(visible) { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (visible && state.session.isPremium) {
            onLoadHousehold()
        }
    }

    val expiresFormatter = remember {
        DateTimeFormatter.ofPattern("dd.MM в HH:mm", Locale.forLanguageTag("ru"))
    }

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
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
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Семья",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = state.household?.name ?: state.session.householdName.ifBlank { "Общие питомцы" },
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

            // Members list
            val members = state.household?.members.orEmpty()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Card))
                    .background(colors.secondarySurface)
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Card))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val maxMembers = state.household?.maxMembers ?: state.session.maxHouseholdMembers
                    Text(
                        text = "Участники (${members.size.coerceAtLeast(1)}/$maxMembers)",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary
                    )
                    if (state.isHouseholdBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colors.primary
                        )
                    }
                }

                if (members.isEmpty()) {
                    Text(
                        text = if (state.session.isPremium) {
                            "${state.session.displayName.ifBlank { state.session.email }} (вы)"
                        } else {
                            "Общий доступ доступен с Premium. Вы также можете присоединиться к семье по коду приглашения."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                } else {
                    members.forEach { member ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.canvas.copy(alpha = if (colors.isDark) 0.4f else 0.72f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.displayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = member.email,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            if (member.isOwner) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(colors.honeyBg)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = colors.honeyText,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Владелец",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.honeyText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Invite generation (Premium)
            if (state.session.isPremium) {
                val invite = state.activeInvite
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
                        text = "Пригласить в семью",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary
                    )
                    if (invite != null) {
                        val expiresStr = remember(invite.expiresAt) {
                            Instant.ofEpochMilli(invite.expiresAt)
                                .atZone(ZoneId.systemDefault())
                                .format(expiresFormatter)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.2f else 0.11f))
                                .border(1.dp, colors.primary.copy(alpha = 0.45f), RoundedCornerShape(PetPulseRadii.Medium))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = invite.code,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        letterSpacing = 4.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.primary
                                )
                                Text(
                                    text = "Действует 24 ч · до $expiresStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(colors.primary)
                                    .clickable {
                                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                                        clipboard?.setPrimaryClip(ClipData.newPlainText("Код семьи", invite.code))
                                        haptics.confirm()
                                        onShowToast("Код ${invite.code} скопирован")
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Копировать код",
                                    tint = colors.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    val maxMembers = state.household?.maxMembers ?: state.session.maxHouseholdMembers
                    val cooldownUntil = state.household?.cooldownUntil ?: state.session.householdCooldownUntil
                    val nowMs = System.currentTimeMillis()
                    val isFull = members.size >= maxMembers
                    val isOnCooldown = cooldownUntil != null && cooldownUntil > nowMs
                    if (isFull) {
                        Text(
                            text = "Семья заполнена ($maxMembers/$maxMembers). Одна подписка Premium действует на двоих.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    } else if (isOnCooldown && cooldownUntil != null) {
                        val untilStr = remember(cooldownUntil) {
                            Instant.ofEpochMilli(cooldownUntil)
                                .atZone(ZoneId.systemDefault())
                                .format(expiresFormatter)
                        }
                        Text(
                            text = "Заменить второго участника можно после $untilStr (ограничение 30 дней).",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.honeyText
                        )
                    } else {
                        GlassSecondaryButton(
                            text = if (invite == null) "Создать код приглашения" else "Создать новый код",
                            leadingIcon = Icons.Rounded.GroupAdd,
                            tintColor = colors.primary,
                            onClick = {
                                haptics.tick()
                                onCreateInvite()
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Join household by code
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Card))
                    .background(colors.secondarySurface)
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Card))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassInputField(
                    value = joinCode,
                    onValueChange = { joinCode = it.uppercase().take(10) },
                    label = "Присоединиться по коду",
                    placeholder = "Например, AB23CD",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
                )
                GlassPrimaryButton(
                    text = "Присоединиться",
                    enabled = joinCode.trim().length >= 6 && !state.isHouseholdBusy,
                    onClick = {
                        haptics.confirm()
                        onJoinHousehold(joinCode) { ok, msg ->
                            if (ok) joinCode = ""
                            onShowToast(msg)
                        }
                    }
                )
            }

            // Leave household (allowed for non-owner even if owner's Premium expired)
            val isOwner = state.session.isHouseholdOwner ||
                members.any { it.id == state.session.userId && it.isOwner }
            if (!isOwner && members.size > 1) {
                if (!confirmLeave) {
                    GlassSecondaryButton(
                        text = "Покинуть семью",
                        leadingIcon = Icons.Rounded.Logout,
                        tintColor = colors.terracotta,
                        onClick = {
                            haptics.tick()
                            confirmLeave = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Card))
                            .background(colors.terracotta.copy(alpha = if (colors.isDark) 0.22f else 0.12f))
                            .border(1.dp, colors.terracotta.copy(alpha = 0.5f), RoundedCornerShape(PetPulseRadii.Card))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Покинуть текущую семью?",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.terracotta
                        )
                        Text(
                            text = "Локальная база питомцев останется на устройстве. Будет создано новое личное домохозяйство.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GlassSecondaryButton(
                                text = "Отмена",
                                onClick = { confirmLeave = false },
                                modifier = Modifier.weight(1f)
                            )
                            GlassPrimaryButton(
                                text = "Покинуть",
                                containerColor = colors.terracotta,
                                contentColor = colors.onTerracotta,
                                enabled = !state.isHouseholdBusy,
                                onClick = {
                                    haptics.warning()
                                    onLeaveHousehold { ok, msg ->
                                        if (ok) confirmLeave = false
                                        onShowToast(msg)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
