package com.petpulse.tracker.feature.admin

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petpulse.tracker.core.designsystem.OrganicMeshBackground
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.network.api.AdminStatsResponse
import com.petpulse.tracker.core.network.api.AdminUserItemDto
import com.petpulse.tracker.core.network.api.AuthTokensResponse
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DATE_FMT = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.US)

@Composable
fun AdminPanelSheet(
    visible: Boolean,
    currentUserId: String,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit,
    onImpersonated: (AuthTokensResponse) -> Unit,
    viewModel: AdminViewModel = hiltViewModel()
) {
    BackHandler(enabled = visible) { onDismiss() }

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(visible) {
        if (visible) {
            viewModel.refreshAll()
        }
    }

    var selectedUser by remember(visible) { mutableStateOf<AdminUserItemDto?>(null) }

    // Keep selectedUser synced with refreshed list
    LaunchedEffect(state.users, selectedUser?.id) {
        val currentId = selectedUser?.id ?: return@LaunchedEffect
        state.users.firstOrNull { it.id == currentId }?.let { updated ->
            selectedUser = updated
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it / 10 }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 10 })
    ) {
        val colors = PetPulseTheme.colors
        val haptics = currentAppHaptics()
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        OrganicMeshBackground(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = statusTop + 10.dp, start = 16.dp, end = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Назад",
                            onClick = onDismiss
                        )
                        Column {
                            Text(
                                text = "Админ-панель",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Управление пользователями",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Обновить",
                        onClick = {
                            haptics.tick()
                            viewModel.refreshAll()
                        }
                    )
                }

                // Content
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    state.stats?.let { stats ->
                        item(key = "stats") {
                            AdminStatsRow(stats = stats)
                        }
                    }

                    item(key = "search_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassInputField(
                                value = state.searchQuery,
                                onValueChange = viewModel::updateSearchQuery,
                                label = "Поиск",
                                placeholder = "Email, имя или семья",
                                trailingContent = {
                                    if (state.searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { viewModel.updateSearchQuery("") },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Очистить",
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Search,
                                            contentDescription = null,
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AdminUserFilter.entries.forEach { flt ->
                                    SelectablePillChip(
                                        label = flt.labelRu,
                                        selected = state.filter == flt,
                                        onClick = {
                                            haptics.tick()
                                            viewModel.selectFilter(flt)
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (!state.errorMessage.isNullOrBlank()) {
                        item(key = "error") {
                            Text(
                                text = state.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.terracotta,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                    .background(colors.terracotta.copy(alpha = 0.14f))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }

                    if (state.isLoading && state.users.isEmpty()) {
                        item(key = "loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = colors.primary)
                            }
                        }
                    } else if (state.users.isEmpty()) {
                        item(key = "empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Пользователи не найдены",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    } else {
                        items(state.users, key = { it.id }) { user ->
                            AdminUserCard(
                                user = user,
                                isSelf = user.id == currentUserId,
                                onClick = {
                                    haptics.tick()
                                    selectedUser = user
                                }
                            )
                        }
                    }

                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(navBottom + 24.dp))
                    }
                }
            }
        }

        // Action dialog for selected user
        selectedUser?.let { user ->
            AdminUserActionsDialog(
                user = user,
                isSelf = user.id == currentUserId,
                busy = state.isActionBusy,
                onDismiss = { selectedUser = null },
                onGrantPremium = { days, lifetime, quota ->
                    viewModel.grantPremium(user, days, lifetime, quota) { _, msg ->
                        onToast(msg)
                    }
                },
                onRevokePremium = {
                    viewModel.revokePremium(user) { _, msg ->
                        onToast(msg)
                    }
                },
                onSetQuota = { quota ->
                    viewModel.setAiQuota(user, quota) { _, msg ->
                        onToast(msg)
                    }
                },
                onSetPassword = { newPass ->
                    viewModel.setPassword(user, newPass) { _, msg ->
                        onToast(msg)
                    }
                },
                onSetBlocked = { blocked, reason ->
                    viewModel.setBlocked(user, blocked, reason) { _, msg ->
                        onToast(msg)
                    }
                },
                onSetAdmin = { isAdmin ->
                    viewModel.setAdmin(user, isAdmin) { _, msg ->
                        onToast(msg)
                    }
                },
                onRevokeSessions = {
                    viewModel.revokeSessions(user) { _, msg ->
                        onToast(msg)
                    }
                },
                onImpersonate = {
                    viewModel.impersonate(user) { ok, msg, tokens ->
                        onToast(msg)
                        if (ok && tokens != null) {
                            selectedUser = null
                            onImpersonated(tokens)
                        }
                    }
                },
                onDeleteUser = {
                    viewModel.deleteUser(user) { ok, msg ->
                        onToast(msg)
                        if (ok) selectedUser = null
                    }
                }
            )
        }
    }
}

@Composable
private fun AdminStatsRow(stats: AdminStatsResponse) {
    val filesMb = String.format(Locale.US, "%.1f МБ", stats.storedFilesBytes / (1024.0 * 1024.0))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatChip(label = "Всего", value = stats.totalUsers.toString())
        StatChip(label = "Premium", value = stats.activePremiumUsers.toString())
        StatChip(label = "Блок", value = stats.blockedUsers.toString())
        StatChip(label = "Админы", value = stats.adminUsers.toString())
        StatChip(label = "AI/мес", value = stats.aiRequestsThisMonth.toString())
        StatChip(label = "Семьи", value = stats.totalHouseholds.toString())
        StatChip(label = "Файлы", value = "${stats.storedFilesCount} ($filesMb)")
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    val colors = PetPulseTheme.colors
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(colors.secondarySurface)
            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = colors.textPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminUserCard(
    user: AdminUserItemDto,
    isSelf: Boolean,
    onClick: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val initial = (user.displayName.firstOrNull() ?: user.email.firstOrNull() ?: '?')
        .uppercaseChar().toString()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Card))
            .background(
                if (user.isBlocked) colors.terracotta.copy(alpha = if (colors.isDark) 0.14f else 0.08f)
                else colors.secondarySurface
            )
            .border(
                width = 1.dp,
                color = if (user.isBlocked) colors.terracotta.copy(alpha = 0.45f) else colors.glassBorder,
                shape = RoundedCornerShape(PetPulseRadii.Card)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(
                    when {
                        user.isBlocked -> colors.terracotta.copy(alpha = 0.25f)
                        user.isAdmin -> colors.primary.copy(alpha = 0.25f)
                        else -> colors.surfaceLevel3
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = when {
                    user.isBlocked -> colors.terracotta
                    user.isAdmin -> colors.primary
                    else -> colors.textPrimary
                }
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (isSelf) "${user.displayName} (вы)" else user.displayName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            Text(
                text = user.email,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (user.isAdmin) {
                    StatusBadge("ADMIN", colors.primary, colors.primary.copy(alpha = 0.16f))
                }
                if (user.isBlocked) {
                    StatusBadge("БЛОК", colors.terracotta, colors.terracotta.copy(alpha = 0.18f))
                }
                if (user.isPremiumActive) {
                    val label = if (user.premiumUntil == null) {
                        "PREMIUM ∞"
                    } else {
                        "PREMIUM до ${formatDate(user.premiumUntil)}"
                    }
                    StatusBadge(label, Color(0xFF1F9D68), Color(0xFF1F9D68).copy(alpha = 0.16f))
                } else {
                    StatusBadge("FREE", colors.textSecondary, colors.surfaceLevel3)
                }
                StatusBadge(
                    "AI ${user.aiQuotaUsedThisMonth}/${user.aiQuotaLimit}",
                    colors.textSecondary,
                    colors.surfaceLevel3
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

@Composable
private fun StatusBadge(text: String, fg: Color, bg: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = fg,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminUserActionsDialog(
    user: AdminUserItemDto,
    isSelf: Boolean,
    busy: Boolean,
    onDismiss: () -> Unit,
    onGrantPremium: (days: Int?, lifetime: Boolean, quota: Int?) -> Unit,
    onRevokePremium: () -> Unit,
    onSetQuota: (Int) -> Unit,
    onSetPassword: (String) -> Unit,
    onSetBlocked: (Boolean, String?) -> Unit,
    onSetAdmin: (Boolean) -> Unit,
    onRevokeSessions: () -> Unit,
    onImpersonate: () -> Unit,
    onDeleteUser: () -> Unit
) {
    val colors = PetPulseTheme.colors
    var quotaInput by remember(user.id, user.aiQuotaLimit) { mutableStateOf(user.aiQuotaLimit.toString()) }
    var newPassword by remember(user.id) { mutableStateOf("") }
    var blockReason by remember(user.id, user.blockedReason) { mutableStateOf(user.blockedReason.orEmpty()) }
    var confirmImpersonate by remember(user.id) { mutableStateOf(false) }
    var confirmDelete by remember(user.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = colors.canvas,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Text(
                    text = user.email,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                if (!user.householdName.isNullOrBlank()) {
                    Text(
                        text = "Семья: ${user.householdName}" + if (user.isHouseholdOwner) " (владелец)" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Premium section
                Text(
                    text = "Подписка Premium",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(7, 30, 90, 365).forEach { days ->
                        SelectablePillChip(
                            label = "$days дн.",
                            selected = false,
                            onClick = { if (!busy) onGrantPremium(days, false, quotaInput.toIntOrNull()) }
                        )
                    }
                    SelectablePillChip(
                        label = "Навсегда",
                        selected = false,
                        icon = Icons.Rounded.WorkspacePremium,
                        onClick = { if (!busy) onGrantPremium(null, true, quotaInput.toIntOrNull()) }
                    )
                }
                if (user.isPremiumActive) {
                    GlassSecondaryButton(
                        text = "Забрать Premium",
                        tintColor = colors.terracotta,
                        leadingIcon = Icons.Rounded.Close,
                        onClick = { if (!busy) onRevokePremium() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // AI quota
                GlassInputField(
                    value = quotaInput,
                    onValueChange = { s -> quotaInput = s.filter { it.isDigit() } },
                    label = "Месячная квота AI (исп. ${user.aiQuotaUsedThisMonth})",
                    placeholder = "50",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    trailingContent = {
                        TextButton(
                            enabled = !busy && quotaInput.toIntOrNull() != null,
                            onClick = { quotaInput.toIntOrNull()?.let(onSetQuota) }
                        ) {
                            Text("OK")
                        }
                    }
                )

                // Password reset
                GlassInputField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    label = "Сменить пароль (мин. 8 символов)",
                    placeholder = "Новый пароль",
                    trailingContent = {
                        TextButton(
                            enabled = !busy && newPassword.length >= 8,
                            onClick = {
                                onSetPassword(newPassword)
                                newPassword = ""
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = "Сохранить пароль",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                )

                // Sessions revoke
                GlassSecondaryButton(
                    text = "Завершить все сессии",
                    leadingIcon = Icons.Rounded.Logout,
                    onClick = { if (!busy) onRevokeSessions() },
                    modifier = Modifier.fillMaxWidth()
                )

                // Impersonation (only for other non-blocked users)
                if (!isSelf && !user.isBlocked) {
                    GlassPrimaryButton(
                        text = "Войти в учётную запись",
                        leadingIcon = Icons.Rounded.SwapHoriz,
                        enabled = !busy,
                        onClick = { confirmImpersonate = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Admin role toggle (not self)
                if (!isSelf) {
                    GlassSecondaryButton(
                        text = if (user.isAdmin) "Снять права админа" else "Сделать администратором",
                        leadingIcon = Icons.Rounded.Shield,
                        tintColor = colors.primary,
                        onClick = { if (!busy) onSetAdmin(!user.isAdmin) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Block / unblock (not self)
                if (!isSelf) {
                    if (!user.isBlocked) {
                        GlassInputField(
                            value = blockReason,
                            onValueChange = { blockReason = it },
                            label = "Причина блокировки (необяз.)",
                            placeholder = "Например: нарушение правил"
                        )
                    }
                    GlassSecondaryButton(
                        text = if (user.isBlocked) "Разблокировать" else "Заблокировать",
                        leadingIcon = if (user.isBlocked) Icons.Rounded.LockOpen else Icons.Rounded.Block,
                        tintColor = if (user.isBlocked) Color(0xFF1F9D68) else colors.terracotta,
                        onClick = {
                            if (!busy) {
                                onSetBlocked(!user.isBlocked, blockReason.takeIf { it.isNotBlank() })
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Delete user (not self)
                if (!isSelf) {
                    GlassSecondaryButton(
                        text = "Удалить пользователя",
                        leadingIcon = Icons.Rounded.DeleteForever,
                        tintColor = colors.terracotta,
                        onClick = { confirmDelete = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("Закрыть")
            }
        }
    )

    if (confirmImpersonate) {
        AlertDialog(
            onDismissRequest = { confirmImpersonate = false },
            containerColor = colors.canvas,
            title = {
                Text("Войти как ${user.displayName}?", color = colors.textPrimary)
            },
            text = {
                Text(
                    "Текущая сессия администратора будет заменена на ${user.email}. Чтобы вернуться в админку, войдите обратно под своим аккаунтом администратора.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmImpersonate = false
                        onImpersonate()
                    }
                ) {
                    Text("Войти", color = colors.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmImpersonate = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colors.canvas,
            title = {
                Text("Удалить аккаунт?", color = colors.terracotta)
            },
            text = {
                Text(
                    "Пользователь ${user.email} будет удалён безвозвратно. Если он единственный участник семьи, её облачные данные тоже будут удалены.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDeleteUser()
                    }
                ) {
                    Text("Удалить", color = colors.terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Отмена")
                }
            }
        )
    }
}

private fun formatDate(epochMs: Long): String = runCatching {
    Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(DATE_FMT)
}.getOrDefault("—")
