package com.petpulse.tracker.feature.aichat

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.OrganicMeshBackground
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.AiChangeLogEntry
import com.petpulse.tracker.core.model.AiChangeOperation
import com.petpulse.tracker.core.model.AiChatMessage
import com.petpulse.tracker.core.model.AiChatRole
import com.petpulse.tracker.core.model.AiChatThread
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.network.api.ApiJson
import com.petpulse.tracker.core.network.api.ProposedChatActionDto
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import kotlinx.serialization.json.JsonObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun AiChatScreen(
    onBack: () -> Unit,
    activePetUuid: String? = null,
    viewModel: AiChatViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    BackHandler {
        if (state.activeThreadUuid != null) {
            viewModel.closeActiveThread()
        } else {
            onBack()
        }
    }

    OrganicMeshBackground(accentColorIndex = null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassSurface(
                    modifier = Modifier
                        .size(42.dp)
                        .clickable {
                            haptics.tick()
                            if (state.activeThreadUuid != null) {
                                viewModel.closeActiveThread()
                            } else {
                                onBack()
                            }
                        },
                    shape = CircleShape,
                    blurRadius = 18.dp
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowBack,
                            contentDescription = "Назад",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.activeThread?.title ?: "ИИ-чат",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            state.activeThreadUuid == AiChatViewModel.CHANGE_LOG_THREAD_UUID -> "Семейная история изменений"
                            state.activeThreadUuid != null -> "Квота: ${state.session.aiQuotaRemaining} из ${state.session.aiQuotaLimit}"
                            else -> "Диалоги и история изменений семьи"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }

                if (state.activeThreadUuid == null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.primary)
                            .clickable {
                                haptics.confirm()
                                viewModel.startNewDialog()
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Новый диалог",
                            tint = colors.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Новый",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onPrimary
                        )
                    }
                }
            }

            // Status banners
            state.errorMessage?.let { err ->
                BannerStrip(
                    text = err,
                    isError = true,
                    onDismiss = viewModel::clearMessages
                )
            }
            state.infoMessage?.let { info ->
                BannerStrip(
                    text = info,
                    isError = false,
                    onDismiss = viewModel::clearMessages
                )
            }

            when (state.activeThreadUuid) {
                null -> ThreadListView(
                    threads = state.threads,
                    isCloudActive = state.session.canUseCloudFeatures,
                    onOpenThread = viewModel::openThread,
                    onStartNew = viewModel::startNewDialog,
                    onDeleteThread = viewModel::deleteThread
                )

                AiChatViewModel.CHANGE_LOG_THREAD_UUID -> ChangeLogTimelineView(
                    entries = state.changeLogs,
                    onRevert = viewModel::revertChangeLog
                )

                else -> DialogConversationView(
                    state = state,
                    activePetUuid = activePetUuid,
                    onSendText = { txt -> viewModel.sendMessage(text = txt, activePetUuid = activePetUuid) },
                    onAddImages = viewModel::addImages,
                    onAddPdfs = viewModel::addPdfs,
                    onRemoveAttachment = viewModel::removeAttachment,
                    onStartRecording = viewModel::startRecording,
                    onCancelRecording = viewModel::cancelRecording,
                    onStopAndSendRecording = { viewModel.stopRecordingAndSend(activePetUuid) },
                    onToggleAudio = { path -> viewModel.voicePlayer.toggle(path) },
                    onUpdateAction = viewModel::updateProposedAction,
                    onApplyActions = viewModel::applySelectedActions
                )
            }
        }
    }
}

@Composable
private fun BannerStrip(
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
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(PetPulseRadii.Medium))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = tint,
            modifier = Modifier.weight(1f)
        )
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
private fun ThreadListView(
    threads: List<AiChatThread>,
    isCloudActive: Boolean,
    onOpenThread: (String) -> Unit,
    onStartNew: () -> Unit,
    onDeleteThread: (String) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val dateFmt = remember { DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.forLanguageTag("ru")) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!isCloudActive) {
            item {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = PetPulseRadii.Card,
                    borderColor = colors.honey.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = "Для отправки сообщений ИИ и семейной синхронизации войдите в аккаунт с Premium. Локальная история уже доступна.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        items(threads, key = { it.uuid }) { thread ->
            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptics.tick()
                        onOpenThread(thread.uuid)
                    },
                cornerRadius = PetPulseRadii.Card,
                borderColor = if (thread.isPinned) colors.primary.copy(alpha = 0.55f) else colors.glassBorder
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (thread.isChangeLog) colors.primary.copy(alpha = 0.16f)
                                else colors.secondarySurface
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (thread.isChangeLog) Icons.Rounded.History else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (thread.isChangeLog) colors.primary else colors.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (thread.isPinned) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = "Закреплено",
                                    tint = colors.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = thread.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = thread.lastMessagePreview ?: "Начните диалог текстом, голосом или фото",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (thread.updatedAt > 0L) {
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = Instant.ofEpochMilli(thread.updatedAt)
                                    .atZone(ZoneId.systemDefault())
                                    .format(dateFmt),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary.copy(alpha = 0.8f)
                            )
                        }
                    }

                    if (!thread.isPinned) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Удалить диалог",
                            tint = colors.textSecondary.copy(alpha = 0.7f),
                            modifier = Modifier
                                .size(20.dp)
                                .clickable {
                                    haptics.warning()
                                    onDeleteThread(thread.uuid)
                                }
                        )
                    }
                }
            }
        }

        if (threads.size <= 1) {
            item {
                Spacer(modifier = Modifier.height(8.dp))
                GlassPrimaryButton(
                    text = "Начать новый диалог",
                    leadingIcon = Icons.Rounded.Add,
                    onClick = onStartNew
                )
            }
        }
    }
}

@Composable
private fun ChangeLogTimelineView(
    entries: List<AiChangeLogEntry>,
    onRevert: (AiChangeLogEntry) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val timeFmt = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("ru")) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ru")) }
    val today = remember { LocalDate.now() }

    if (entries.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Здесь будут появляться все подтверждённые вами и семьёй добавления, изменения и удаления через ИИ-чат.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
        return
    }

    val grouped = remember(entries) {
        entries.groupBy {
            Instant.ofEpochMilli(it.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
        }.toSortedMap(compareByDescending { it })
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        grouped.forEach { (date, dayEntries) ->
            item(key = "hdr_$date") {
                val label = when (date) {
                    today -> "Сегодня"
                    today.minusDays(1) -> "Вчера"
                    else -> date.format(dateFmt)
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                )
            }
            items(dayEntries, key = { it.uuid }) { entry ->
                val badgeTint = when {
                    entry.isReverted -> colors.textSecondary
                    entry.operation == AiChangeOperation.DELETE -> colors.terracotta
                    entry.operation == AiChangeOperation.UPDATE -> colors.honey
                    else -> colors.primary
                }
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = PetPulseRadii.Card
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(badgeTint.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (entry.isReverted) "Отменено" else entry.operation.labelRu,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = badgeTint
                                    )
                                }
                                Text(
                                    text = AiChatActionExecutor.entityLabelRu(entry.entityType),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            Text(
                                text = Instant.ofEpochMilli(entry.createdAt).atZone(ZoneId.systemDefault()).format(timeFmt),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        if (entry.summary.isNotBlank()) {
                            Text(
                                text = entry.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildString {
                                    if (!entry.petName.isNullOrBlank()) append(entry.petName)
                                    if (!entry.authorName.isNullOrBlank()) {
                                        if (isNotEmpty()) append(" · ")
                                        append(entry.authorName)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                            if (!entry.isReverted) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(colors.secondarySurface)
                                        .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                                        .clickable {
                                            haptics.warning()
                                            onRevert(entry)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Undo,
                                        contentDescription = "Отменить",
                                        tint = colors.terracotta,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (entry.operation == AiChangeOperation.CREATE) "Удалить" else "Отменить",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.terracotta
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DialogConversationView(
    state: AiChatUiState,
    activePetUuid: String?,
    onSendText: (String) -> Unit,
    onAddImages: (List<android.net.Uri>) -> Unit,
    onAddPdfs: (List<android.net.Uri>) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onStartRecording: () -> Unit,
    onCancelRecording: () -> Unit,
    onStopAndSendRecording: () -> Unit,
    onToggleAudio: (String) -> Unit,
    onUpdateAction: (AiChatMessage, ProposedChatActionDto) -> Unit,
    onApplyActions: (AiChatMessage, List<ProposedChatActionDto>) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val context = LocalContext.current
    var draftText by remember { mutableStateOf("") }
    var showAttachMenu by remember { mutableStateOf(false) }
    var editingTarget by remember { mutableStateOf<Pair<AiChatMessage, ProposedChatActionDto>?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(AiChatViewModel.MAX_FILES)
    ) { uris -> if (uris.isNotEmpty()) onAddImages(uris) }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> if (uris.isNotEmpty()) onAddPdfs(uris) }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            haptics.confirm()
            onStartRecording()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.messages.isEmpty()) {
                item {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = PetPulseRadii.Card
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Расскажите или запишите голосом",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Например: «Рекс сегодня весит 18.4 кг, температура 38.6» или прикрепите фото анализов / назначений. ИИ проверит данные, покажет карточки и добавит только после вашего подтверждения.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            items(state.messages, key = { it.uuid }) { msg ->
                ChatMessageBubble(
                    message = msg,
                    pets = state.pets,
                    playbackState = state.playbackState,
                    isApplying = state.isApplying,
                    onToggleAudio = onToggleAudio,
                    onEditAction = { act -> editingTarget = msg to act },
                    onUpdateAction = { act -> onUpdateAction(msg, act) },
                    onApplyActions = { selected -> onApplyActions(msg, selected) }
                )
            }

            if (state.isSending) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start
                    ) {
                        GlassSurface(cornerRadius = PetPulseRadii.Card) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.primary
                                )
                                Text(
                                    text = "Проверяю данные...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pending attachments bar
        if (state.pendingAttachments.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                state.pendingAttachments.forEach { att ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.secondarySurface)
                            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (att.isPdf) Icons.Rounded.Description else Icons.Rounded.Image,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = att.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 120.dp)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Убрать",
                            tint = colors.textSecondary,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { onRemoveAttachment(att.id) }
                        )
                    }
                }
            }
        }

        // Quick attachment picker strip
        if (showAttachMenu) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectablePillChip(
                    label = "Фото",
                    icon = Icons.Rounded.Image,
                    selected = false,
                    onClick = {
                        showAttachMenu = false
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                )
                SelectablePillChip(
                    label = "PDF / Документ",
                    icon = Icons.Rounded.Description,
                    selected = false,
                    onClick = {
                        showAttachMenu = false
                        pdfPicker.launch(arrayOf("application/pdf"))
                    }
                )
            }
        }

        // Composer bar
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            cornerRadius = PetPulseRadii.Sheet,
            blurRadius = 22.dp
        ) {
            if (state.isRecording) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(colors.terracotta)
                    )
                    Text(
                        text = "Запись ${formatDurationMmSs(state.recordingElapsedMs)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Отмена",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .clickable {
                                haptics.tick()
                                onCancelRecording()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.primary)
                            .clickable {
                                haptics.confirm()
                                onStopAndSendRecording()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = "Отправить голосовое",
                            tint = colors.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.secondarySurface)
                            .clickable {
                                haptics.tick()
                                showAttachMenu = !showAttachMenu
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AttachFile,
                            contentDescription = "Прикрепить",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(colors.secondarySurface)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (draftText.isEmpty()) {
                            Text(
                                text = "Сообщение или правка...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary.copy(alpha = 0.7f)
                            )
                        }
                        BasicTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                            maxLines = 4,
                            cursorBrush = SolidColor(colors.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    val canSendTextOrFiles = draftText.isNotBlank() || state.pendingAttachments.isNotEmpty()
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(colors.primary)
                            .clickable(enabled = !state.isSending) {
                                haptics.confirm()
                                if (canSendTextOrFiles) {
                                    val toSend = draftText
                                    draftText = ""
                                    showAttachMenu = false
                                    onSendText(toSend)
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        onStartRecording()
                                    } else {
                                        audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (canSendTextOrFiles) Icons.Rounded.Send else Icons.Rounded.Mic,
                            contentDescription = if (canSendTextOrFiles) "Отправить" else "Голосовое сообщение",
                            tint = colors.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    editingTarget?.let { (msg, act) ->
        EditProposedActionDialog(
            action = act,
            pets = state.pets,
            onDismiss = { editingTarget = null },
            onSave = { updated ->
                onUpdateAction(msg, updated)
                editingTarget = null
            }
        )
    }
}

@Composable
private fun ChatMessageBubble(
    message: AiChatMessage,
    pets: List<Pet>,
    playbackState: VoicePlaybackState,
    isApplying: Boolean,
    onToggleAudio: (String) -> Unit,
    onEditAction: (ProposedChatActionDto) -> Unit,
    onUpdateAction: (ProposedChatActionDto) -> Unit,
    onApplyActions: (List<ProposedChatActionDto>) -> Unit
) {
    val colors = PetPulseTheme.colors
    val isUser = message.role == AiChatRole.USER
    val actions = remember(message.proposedActionsJson) { AiChatViewModel.decodeActions(message.proposedActionsJson) }
    val appliedIds = remember(message.appliedActionIdsJson) { AiChatViewModel.decodeAppliedIds(message.appliedActionIdsJson) }
    val warnings = remember(message.warningsJson) { AiChatViewModel.decodeWarnings(message.warningsJson) }
    val questions = remember(message.questionsJson) { AiChatViewModel.decodeQuestions(message.questionsJson) }
    val selectedMap = remember(message.uuid, actions.size) {
        mutableStateMapOf<String, Boolean>().apply {
            actions.forEach { put(it.actionId, it.actionId !in appliedIds) }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
    ) {
        GlassSurface(
            modifier = Modifier.widthIn(max = 330.dp),
            cornerRadius = PetPulseRadii.Card,
            borderColor = if (isUser) colors.primary.copy(alpha = 0.45f) else colors.glassBorder
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!message.authorName.isNullOrBlank()) {
                    Text(
                        text = message.authorName,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isUser) colors.primary else colors.textSecondary
                    )
                }

                // Voice player
                if (!message.audioPath.isNullOrBlank()) {
                    val isCurrent = playbackState.activePath == message.audioPath
                    val isPlaying = isCurrent && playbackState.isPlaying
                    val progress = if (isCurrent && playbackState.durationMs > 0) {
                        playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()
                    } else 0f
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(colors.secondarySurface)
                            .clickable { onToggleAudio(message.audioPath) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Воспроизвести",
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            color = colors.primary,
                            trackColor = colors.canvas,
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        )
                        Text(
                            text = formatDurationMmSs(message.audioDurationMs ?: playbackState.durationMs.toLong()),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }

                if (!message.transcript.isNullOrBlank()) {
                    Text(
                        text = "«${message.transcript}»",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }

                if (message.attachmentNames.isNotEmpty()) {
                    Text(
                        text = "Вложения: ${message.attachmentNames.joinToString(", ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }

                if (message.text.isNotBlank()) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary
                    )
                }

                warnings.forEach { w ->
                    val wt = if (w.severity == "CRITICAL") colors.terracotta else colors.honey
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Small))
                            .background(wt.copy(alpha = 0.14f))
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = wt,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${w.title}: ${w.detail}",
                            style = MaterialTheme.typography.labelSmall,
                            color = wt
                        )
                    }
                }

                if (questions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Уточните, пожалуйста:",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primary
                        )
                        questions.forEach { q ->
                            Text(
                                text = "• $q",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textPrimary
                            )
                        }
                    }
                }

                // Proposed action draft cards
                if (actions.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        actions.forEach { act ->
                            val isApplied = act.actionId in appliedIds
                            val isChecked = selectedMap[act.actionId] == true && !isApplied
                            val opColor = when (act.operation.uppercase()) {
                                "DELETE" -> colors.terracotta
                                "UPDATE" -> colors.honey
                                else -> colors.primary
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                    .background(colors.secondarySurface)
                                    .border(
                                        width = 1.dp,
                                        color = if (isApplied) colors.primary.copy(alpha = 0.4f) else opColor.copy(alpha = 0.4f),
                                        shape = RoundedCornerShape(PetPulseRadii.Medium)
                                    )
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isApplied) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Добавлено",
                                            tint = colors.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { selectedMap[act.actionId] = it },
                                            colors = CheckboxDefaults.colors(checkedColor = colors.primary),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = act.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "${AiChatActionExecutor.entityLabelRu(act.entityType)} · ${act.operation}${act.targetPetName?.let { " · $it" }.orEmpty()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = opColor
                                        )
                                    }
                                    if (!isApplied) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Изменить",
                                            tint = colors.textSecondary,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { onEditAction(act) }
                                        )
                                    }
                                }

                                if (act.summary.isNotBlank()) {
                                    Text(
                                        text = act.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }

                                // Quick pet selector chips when pet resolution is uncertain
                                if (!isApplied && pets.size > 1 && act.petResolutionConfidence in setOf("LOW", "AMBIGUOUS")) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        pets.forEach { p ->
                                            SelectablePillChip(
                                                label = p.name,
                                                selected = act.targetPetUuid == p.uuid,
                                                onClick = {
                                                    onUpdateAction(
                                                        act.copy(
                                                            targetPetUuid = p.uuid,
                                                            targetPetName = p.name,
                                                            petResolutionConfidence = "HIGH"
                                                        )
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }

                                act.warnings.forEach { w ->
                                    Text(
                                        text = "⚠ ${w.title}: ${w.detail}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (w.severity == "CRITICAL") colors.terracotta else colors.honey
                                    )
                                }
                                if (act.missingFields.isNotEmpty()) {
                                    Text(
                                        text = "Не хватает: ${act.missingFields.joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.honey
                                    )
                                }
                            }
                        }

                        val toApply = actions.filter { it.actionId !in appliedIds && selectedMap[it.actionId] == true }
                        if (toApply.isNotEmpty()) {
                            GlassPrimaryButton(
                                text = if (isApplying) "Применяю..." else "Применить выбранное (${toApply.size})",
                                enabled = !isApplying,
                                onClick = { onApplyActions(toApply) }
                            )
                        }
                    }
                }

                if (!message.disclaimer.isNullOrBlank()) {
                    Text(
                        text = message.disclaimer,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }
}

@Composable
private fun EditProposedActionDialog(
    action: ProposedChatActionDto,
    pets: List<Pet>,
    onDismiss: () -> Unit,
    onSave: (ProposedChatActionDto) -> Unit
) {
    val colors = PetPulseTheme.colors
    var title by remember(action.actionId) { mutableStateOf(action.title) }
    var summary by remember(action.actionId) { mutableStateOf(action.summary) }
    var selectedPetUuid by remember(action.actionId) { mutableStateOf(action.targetPetUuid) }
    var selectedPetName by remember(action.actionId) { mutableStateOf(action.targetPetName) }
    var dataJson by remember(action.actionId) {
        mutableStateOf(ApiJson.instance.encodeToString(JsonObject.serializer(), action.data))
    }
    var jsonError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Правка черновика") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassInputField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Заголовок",
                    placeholder = "Например, Вес: 4.2 кг"
                )
                GlassInputField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = "Описание",
                    placeholder = "Что именно изменить",
                    singleLine = false,
                    maxLines = 3
                )
                if (pets.isNotEmpty() && action.entityType !in setOf("vetClinics", "vetDoctors")) {
                    Text(
                        text = "Питомец",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pets.forEach { p ->
                            SelectablePillChip(
                                label = p.name,
                                selected = selectedPetUuid == p.uuid,
                                onClick = {
                                    selectedPetUuid = p.uuid
                                    selectedPetName = p.name
                                }
                            )
                        }
                    }
                }
                GlassInputField(
                    value = dataJson,
                    onValueChange = {
                        dataJson = it
                        jsonError = null
                    },
                    label = "Поля записи (JSON)",
                    placeholder = "{}",
                    singleLine = false,
                    maxLines = 6,
                    isError = jsonError != null
                )
                jsonError?.let {
                    Text(text = it, style = MaterialTheme.typography.labelSmall, color = colors.terracotta)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = runCatching {
                        ApiJson.instance.decodeFromString(JsonObject.serializer(), dataJson)
                    }.getOrNull()
                    if (parsed == null) {
                        jsonError = "Некорректный JSON"
                    } else {
                        onSave(
                            action.copy(
                                title = title.trim().ifBlank { action.title },
                                summary = summary.trim(),
                                targetPetUuid = selectedPetUuid,
                                targetPetName = selectedPetName,
                                petResolutionConfidence = "HIGH",
                                data = parsed
                            )
                        )
                    }
                }
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}
