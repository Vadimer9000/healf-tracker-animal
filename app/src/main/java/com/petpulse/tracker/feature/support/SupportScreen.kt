package com.petpulse.tracker.feature.support

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petpulse.tracker.core.designsystem.OrganicMeshBackground
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.network.api.SupportTicketDetailDto
import com.petpulse.tracker.core.network.api.SupportTicketSummaryDto
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.PetSegmentedControl
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class SupportTab(val labelRu: String) {
    AI_CHAT("ИИ-помощь"),
    TICKETS("Мои заявки")
}

private val SUPPORT_DT_FMT = DateTimeFormatter.ofPattern("dd.MM HH:mm", Locale.forLanguageTag("ru"))

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SupportScreen(
    onBack: () -> Unit,
    initialTabTickets: Boolean = false,
    viewModel: SupportViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val clipboard = LocalClipboardManager.current

    var activeTab by remember {
        mutableStateOf(if (initialTabTickets) SupportTab.TICKETS else SupportTab.AI_CHAT)
    }
    var aiDraft by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }

    LaunchedEffect(activeTab) {
        if (activeTab == SupportTab.TICKETS) {
            viewModel.loadTickets()
        }
    }

    BackHandler {
        if (state.selectedTicket != null) {
            viewModel.closeTicket()
        } else {
            onBack()
        }
    }

    OrganicMeshBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Назад",
                    size = 40.dp,
                    onClick = {
                        haptics.tick()
                        onBack()
                    }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Поддержка PetPulse",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    if (state.userId.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable {
                                haptics.tick()
                                clipboard.setText(AnnotatedString(state.userId))
                            }
                        ) {
                            Text(
                                text = "ID: ${state.userId.take(18)}…",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Скопировать ID",
                                tint = colors.primary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                if (activeTab == SupportTab.TICKETS) {
                    GlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Обновить",
                        size = 40.dp,
                        onClick = {
                            haptics.tick()
                            viewModel.loadTickets()
                        }
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Новая заявка",
                        size = 40.dp,
                        tint = colors.primary,
                        onClick = {
                            haptics.tick()
                            showCreateDialog = true
                        }
                    )
                }
            }

            // Tab selector
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                PetSegmentedControl(
                    items = SupportTab.entries,
                    selectedItem = activeTab,
                    labelProvider = { it.labelRu },
                    onItemSelected = { tab ->
                        haptics.tick()
                        activeTab = tab
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            state.errorMessage?.let { err ->
                SupportStatusBanner(text = err, isError = true, onDismiss = viewModel::clearMessages)
            }
            state.infoMessage?.let { info ->
                SupportStatusBanner(text = info, isError = false, onDismiss = viewModel::clearMessages)
            }

            if (activeTab == SupportTab.AI_CHAT) {
                SupportAiChatContent(
                    messages = state.aiMessages,
                    isSending = state.isAiSending,
                    isEscalating = state.isEscalating,
                    draft = aiDraft,
                    onDraftChange = { aiDraft = it },
                    onSend = {
                        val txt = aiDraft
                        aiDraft = ""
                        viewModel.sendAiMessage(txt)
                    },
                    onEscalate = { bubble ->
                        haptics.confirm()
                        viewModel.escalateFromAi(bubble) {
                            activeTab = SupportTab.TICKETS
                        }
                    },
                    onOpenManualForm = {
                        haptics.tick()
                        showCreateDialog = true
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                SupportTicketsListContent(
                    tickets = state.tickets,
                    isLoading = state.isTicketsLoading,
                    onOpenTicket = { t ->
                        haptics.tick()
                        viewModel.openTicket(t.id)
                    },
                    onCreateNew = {
                        haptics.tick()
                        showCreateDialog = true
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showCreateDialog) {
        CreateTicketDialog(
            busy = state.isTicketBusy,
            onDismiss = { showCreateDialog = false },
            onSubmit = { category, subject, message ->
                viewModel.createTicket(category, subject, message) {
                    showCreateDialog = false
                    activeTab = SupportTab.TICKETS
                }
            }
        )
    }

    state.selectedTicket?.let { ticket ->
        TicketDetailSheet(
            ticket = ticket,
            busy = state.isTicketBusy,
            onDismiss = viewModel::closeTicket,
            onSendMessage = { body -> viewModel.sendTicketMessage(ticket.id, body) }
        )
    }
}

@Composable
private fun SupportStatusBanner(
    text: String,
    isError: Boolean,
    onDismiss: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val tint = if (isError) colors.terracotta else colors.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(tint.copy(alpha = if (colors.isDark) 0.22f else 0.12f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = tint, modifier = Modifier.weight(1f))
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Закрыть",
            tint = tint,
            modifier = Modifier
                .size(16.dp)
                .clickable(onClick = onDismiss)
        )
    }
}

@Composable
private fun SupportAiChatContent(
    messages: List<SupportAiBubble>,
    isSending: Boolean,
    isEscalating: Boolean,
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onEscalate: (SupportAiBubble?) -> Unit,
    onOpenManualForm: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { bubble ->
                val isUser = bubble.role == "USER"
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 310.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Card))
                            .background(
                                if (isUser) colors.primary.copy(alpha = if (colors.isDark) 0.28f else 0.16f)
                                else colors.secondarySurface
                            )
                            .border(
                                width = 1.dp,
                                color = if (isUser) colors.primary.copy(alpha = 0.35f) else colors.glassBorder,
                                shape = RoundedCornerShape(PetPulseRadii.Card)
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!isUser) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "ИИ-поддержка",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.primary
                                )
                            }
                        }
                        Text(
                            text = bubble.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                        val meta = bubble.meta
                        if (!isUser && meta != null && !meta.suggestedAction.isNullOrBlank()) {
                            Text(
                                text = "Совет: ${meta.suggestedAction}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                        if (!isUser && meta != null && meta.shouldEscalate) {
                            GlassPrimaryButton(
                                text = if (isEscalating) "Отправка..." else "Передать заявку админу",
                                leadingIcon = Icons.Rounded.SupportAgent,
                                enabled = !isEscalating,
                                onClick = { onEscalate(bubble) }
                            )
                        }
                    }
                }
            }

            if (isSending) {
                item(key = "typing") {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Card))
                            .background(colors.secondarySurface)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.primary)
                        Text("Думаю над ответом...", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    }
                }
            }
        }

        // Quick actions row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassSecondaryButton(
                text = "Сообщить об ошибке админу",
                leadingIcon = Icons.Rounded.SupportAgent,
                onClick = {
                    if (messages.size > 1 && !isEscalating) {
                        onEscalate(messages.lastOrNull { it.role == "AI" })
                    } else {
                        onOpenManualForm()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                GlassInputField(
                    value = draft,
                    onValueChange = onDraftChange,
                    label = "",
                    placeholder = "Опишите вопрос или ошибку..."
                )
            }
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.Send,
                contentDescription = "Отправить",
                size = 48.dp,
                tint = if (draft.isNotBlank() && !isSending) colors.primary else colors.textSecondary,
                onClick = {
                    if (draft.isNotBlank() && !isSending) onSend()
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SupportTicketsListContent(
    tickets: List<SupportTicketSummaryDto>,
    isLoading: Boolean,
    onOpenTicket: (SupportTicketSummaryDto) -> Unit,
    onCreateNew: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    if (isLoading && tickets.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = colors.primary)
        }
        return
    }
    if (tickets.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SupportAgent,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text("Обращений пока нет", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Если возникла ошибка или не прошёл платёж — создайте заявку, и к ней прикрепится ID аккаунта.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
            Spacer(modifier = Modifier.height(16.dp))
            GlassPrimaryButton(
                text = "Создать заявку",
                leadingIcon = Icons.Rounded.Add,
                onClick = onCreateNew
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(tickets, key = { it.id }) { ticket ->
            val stColor = when (ticket.status) {
                "OPEN" -> colors.terracotta
                "IN_PROGRESS" -> colors.honeyText
                "RESOLVED" -> Color(0xFF1F9D68)
                else -> colors.textSecondary
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Card))
                    .background(colors.secondarySurface)
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Card))
                    .clickable { onOpenTicket(ticket) }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = ticket.subject,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatSupportTime(ticket.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
                if (!ticket.lastMessagePreview.isNullOrBlank()) {
                    Text(
                        text = ticket.lastMessagePreview,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = ticketStatusRu(ticket.status),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = stColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(stColor.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                    Text(
                        text = ticketCategoryRu(ticket.category),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.primary.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateTicketDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (category: String, subject: String, message: String) -> Unit
) {
    val colors = PetPulseTheme.colors
    var category by remember { mutableStateOf("BUG") }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = colors.canvas,
        title = { Text("Новое обращение", color = colors.textPrimary) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("BUG" to "Ошибка", "BILLING" to "Оплата", "QUESTION" to "Вопрос", "FEATURE" to "Идея").forEach { (code, label) ->
                        SelectablePillChip(
                            label = label,
                            selected = category == code,
                            onClick = { category = code }
                        )
                    }
                }
                GlassInputField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = "Тема",
                    placeholder = "Например: не активировался Premium"
                )
                GlassInputField(
                    value = message,
                    onValueChange = { message = it },
                    label = "Описание",
                    placeholder = "Расскажите, что произошло и что вы нажимали..."
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && subject.isNotBlank() && message.isNotBlank(),
                onClick = { onSubmit(category, subject, message) }
            ) {
                Text(if (busy) "Отправка..." else "Отправить", color = colors.primary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text("Отмена")
            }
        }
    )
}

@Composable
private fun TicketDetailSheet(
    ticket: SupportTicketDetailDto,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSendMessage: (String) -> Unit
) {
    val colors = PetPulseTheme.colors
    var reply by remember(ticket.id) { mutableStateOf("") }

    GlassBottomSheet(visible = true, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ticket.subject,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${ticketStatusRu(ticket.status)} · ${ticketCategoryRu(ticket.category)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.primary
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Закрыть",
                    onClick = onDismiss
                )
            }

            ticket.messages.forEach { msg ->
                val bg = when (msg.senderRole) {
                    "ADMIN" -> colors.primary.copy(alpha = 0.16f)
                    "AI" -> colors.honeyBg
                    else -> colors.secondarySurface
                }
                val sender = when (msg.senderRole) {
                    "ADMIN" -> "Администратор"
                    "AI" -> "ИИ-поддержка"
                    else -> "Вы"
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(bg)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = sender,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = colors.textPrimary
                        )
                        Text(
                            text = formatSupportTime(msg.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                    Text(
                        text = msg.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textPrimary
                    )
                }
            }

            GlassInputField(
                value = reply,
                onValueChange = { reply = it },
                label = "Добавить сообщение",
                placeholder = "Напишите уточнение..."
            )
            GlassPrimaryButton(
                text = if (busy) "Отправка..." else "Отправить",
                enabled = !busy && reply.isNotBlank(),
                onClick = {
                    val txt = reply
                    reply = ""
                    onSendMessage(txt)
                }
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

private fun ticketStatusRu(status: String): String = when (status) {
    "OPEN" -> "Открыта"
    "IN_PROGRESS" -> "В работе"
    "RESOLVED" -> "Решена"
    "CLOSED" -> "Закрыта"
    else -> status
}

private fun ticketCategoryRu(category: String): String = when (category) {
    "BUG" -> "Ошибка"
    "BILLING" -> "Оплата"
    "FEATURE" -> "Идея"
    "QUESTION" -> "Вопрос"
    else -> "Другое"
}

private fun formatSupportTime(epochMs: Long): String = runCatching {
    Instant.ofEpochMilli(epochMs)
        .atZone(ZoneId.systemDefault())
        .format(SUPPORT_DT_FMT)
}.getOrDefault("—")
