package com.petpulse.tracker.feature.aichat

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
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
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.HeaderNewButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
                GlassIconButton(
                    icon = Icons.Rounded.ArrowBack,
                    contentDescription = "Назад",
                    size = 40.dp,
                    onClick = {
                        haptics.tick()
                        if (state.activeThreadUuid != null) {
                            viewModel.closeActiveThread()
                        } else {
                            onBack()
                        }
                    }
                )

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
                            state.activeThreadUuid != null -> "Ассистент PetPulse"
                            else -> "Диалоги и история изменений"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (state.activeThreadUuid == null) {
                    HeaderNewButton(
                        text = "Новый",
                        icon = Icons.Rounded.Add,
                        onClick = {
                            haptics.confirm()
                            viewModel.startNewDialog()
                        }
                    )
                } else if (state.activeThreadUuid != AiChatViewModel.CHANGE_LOG_THREAD_UUID && state.session.aiQuotaLimit > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.secondarySurface)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "${state.session.aiQuotaRemaining}/${state.session.aiQuotaLimit}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.textSecondary,
                            maxLines = 1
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
                    onStartRecording = { locked -> viewModel.startRecording(locked) },
                    onLockRecording = viewModel::lockRecording,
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
            var menuExpanded by remember(thread.uuid) { mutableStateOf(false) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Card))
                    .background(
                        if (thread.isChangeLog) {
                            colors.primary.copy(alpha = if (colors.isDark) 0.11f else 0.08f)
                        } else {
                            colors.glassSurfaceFallback
                        }
                    )
                    .clickable {
                        haptics.tick()
                        onOpenThread(thread.uuid)
                    }
                    .padding(horizontal = 14.dp, vertical = 13.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                if (thread.isChangeLog) colors.primary.copy(alpha = if (colors.isDark) 0.20f else 0.14f)
                                else colors.secondarySurface
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (thread.isChangeLog) Icons.Rounded.History else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (thread.isChangeLog) colors.primary else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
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
                                    modifier = Modifier.size(13.dp)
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
                            color = colors.textSecondary.copy(alpha = 0.88f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (thread.updatedAt > 0L) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = Instant.ofEpochMilli(thread.updatedAt)
                                    .atZone(ZoneId.systemDefault())
                                    .format(dateFmt),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary.copy(alpha = 0.65f)
                            )
                        }
                    }

                    if (!thread.isPinned) {
                        Box {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Действия",
                                tint = colors.textSecondary.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable { menuExpanded = true }
                                    .padding(4.dp)
                            )
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Удалить диалог", color = colors.terracotta) },
                                    leadingIcon = {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, tint = colors.terracotta)
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        haptics.warning()
                                        onDeleteThread(thread.uuid)
                                    }
                                )
                            }
                        }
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
    onStartRecording: (locked: Boolean) -> Unit,
    onLockRecording: () -> Unit,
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
    LaunchedEffect(state.messages.size, state.isSending) {
        val lastIdx = state.messages.lastIndex + if (state.isSending) 1 else 0
        if (lastIdx >= 0) {
            runCatching { listState.animateScrollToItem(lastIdx) }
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
            onStartRecording(true)
        }
    }

    val density = LocalDensity.current
    val cancelThresholdPx = with(density) { 96.dp.toPx() }
    val lockThresholdPx = with(density) { 64.dp.toPx() }
    var micDragOffsetX by remember { mutableFloatStateOf(0f) }
    var micDragOffsetY by remember { mutableFloatStateOf(0f) }
    val latestIsRecording by rememberUpdatedState(state.isRecording)
    val latestIsLocked by rememberUpdatedState(state.isRecordingLocked)
    val latestIsSending by rememberUpdatedState(state.isSending)
    val latestCanSendTextOrFiles by rememberUpdatedState(
        draftText.isNotBlank() || state.pendingAttachments.isNotEmpty()
    )
    val latestDraftText by rememberUpdatedState(draftText)
    val latestStartRecording by rememberUpdatedState(onStartRecording)
    val latestLockRecording by rememberUpdatedState(onLockRecording)
    val latestCancelRecording by rememberUpdatedState(onCancelRecording)
    val latestStopAndSend by rememberUpdatedState(onStopAndSendRecording)
    val latestSendText by rememberUpdatedState(onSendText)

    LaunchedEffect(state.isRecording) {
        if (!state.isRecording) {
            micDragOffsetX = 0f
            micDragOffsetY = 0f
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
                                text = "Например: «Рекс сегодня весит 18.4 кг, температура 38.6» или прикрепите фото анализов. Удерживайте микрофон для записи, сдвиньте влево для отмены или вверх для фиксации.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                            Text(
                                text = "Ответы носят справочный характер и не заменяют осмотр ветеринара.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }

            items(state.messages, key = { it.uuid }) { msg ->
                Box(modifier = Modifier.animateItem()) {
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
            }

            if (state.isSending) {
                item(key = "ai_typing_indicator") {
                    AiTypingBubble(stageLabel = state.sendingStageLabel)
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
        AnimatedVisibility(
            visible = showAttachMenu,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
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

        // Composer bar with soft gradient fade above so messages never stick to the capsule
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .align(Alignment.TopCenter)
                    .offset(y = (-14).dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, colors.canvas)
                        )
                    )
            )
            // Floating lock indicator above mic while holding (unlocked)
            androidx.compose.animation.AnimatedVisibility(
                visible = state.isRecording && !state.isRecordingLocked,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 18.dp)
                    .offset { IntOffset(0, (-64 + (micDragOffsetY * 0.45f).coerceAtLeast(-28f)).roundToInt()) }
            ) {
                val lockProgress = (-micDragOffsetY / lockThresholdPx).coerceIn(0f, 1f)
                GlassSurface(
                    shape = RoundedCornerShape(PetPulseRadii.Pill),
                    borderColor = if (lockProgress > 0.7f) colors.primary else colors.glassBorder
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Зафиксировать запись",
                            tint = if (lockProgress > 0.7f) colors.primary else colors.textSecondary,
                            modifier = Modifier
                                .size(16.dp)
                                .scale(1f + lockProgress * 0.25f)
                        )
                        Text(
                            text = "↑",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                cornerRadius = PetPulseRadii.Sheet,
                blurRadius = 22.dp,
                tintColor = colors.glassSurfaceFallback,
                borderColor = colors.glassBorder
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Left/middle content swaps smoothly WITHOUT unmounting the right mic/send button
                    Box(modifier = Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = state.isRecording,
                            transitionSpec = {
                                (fadeIn(tween(170)) + slideInVertically { it / 4 }) togetherWith
                                    fadeOut(tween(130))
                            },
                            label = "composerLeftContent"
                        ) { recording ->
                            if (recording) {
                                val pulseTransition = rememberInfiniteTransition(label = "recPulse")
                                val dotAlpha by pulseTransition.animateFloat(
                                    initialValue = 1f,
                                    targetValue = 0.22f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(600, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "recDotAlpha"
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .alpha(dotAlpha)
                                            .clip(CircleShape)
                                            .background(colors.terracotta)
                                    )
                                    Text(
                                        text = formatDurationMmSs(state.recordingElapsedMs),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = colors.textPrimary
                                    )

                                    VoiceWaveformVisualizer(
                                        levels = state.recordingLevels,
                                        color = colors.terracotta,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(28.dp)
                                            .padding(horizontal = 4.dp)
                                            .offset {
                                                IntOffset(
                                                    (micDragOffsetX * 0.25f).coerceAtMost(0f).roundToInt(),
                                                    0
                                                )
                                            }
                                    )

                                    if (state.isRecordingLocked) {
                                        Text(
                                            text = "Отмена",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textSecondary,
                                            modifier = Modifier
                                                .clickable {
                                                    haptics.warning()
                                                    onCancelRecording()
                                                }
                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                        )
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.alpha(
                                                (1f + micDragOffsetX / cancelThresholdPx).coerceIn(0.35f, 1f)
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.KeyboardArrowLeft,
                                                contentDescription = null,
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Отмена",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary
                                            )
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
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
                                }
                            }
                        }
                    }

                    // PERSISTENT action button — stays mounted across recording state changes
                    // so slide-up-to-lock and slide-left-to-cancel gestures NEVER cancel mid-drag!
                    val isRecUnlocked = state.isRecording && !state.isRecordingLocked
                    val pulseTransition = rememberInfiniteTransition(label = "micPulse")
                    val ringScale by pulseTransition.animateFloat(
                        initialValue = 1f,
                        targetValue = 1.55f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(900, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "micRingScale"
                    )
                    val ringAlpha by pulseTransition.animateFloat(
                        initialValue = 0.50f,
                        targetValue = 0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(900, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Restart
                        ),
                        label = "micRingAlpha"
                    )
                    val animatedAmpScale by animateFloatAsState(
                        targetValue = if (state.isRecording) 1f + state.recordingAmplitude * 0.24f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "micAmpScale"
                    )
                    val btnBg = if (isRecUnlocked) colors.terracotta else colors.primary
                    val btnFg = if (isRecUnlocked) colors.onTerracotta else colors.onPrimary
                    val showSendIcon = (draftText.isNotBlank() || state.pendingAttachments.isNotEmpty()) || state.isRecordingLocked

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    if (latestIsSending) return@awaitEachGesture

                                    // Mode 1: locked recording -> tap sends voice immediately
                                    if (latestIsRecording && latestIsLocked) {
                                        val up = waitForUpOrCancellation()
                                        if (up != null) {
                                            up.consume()
                                            haptics.confirm()
                                            latestStopAndSend()
                                        }
                                        return@awaitEachGesture
                                    }

                                    // Mode 2: text/files ready -> tap sends message
                                    if (latestCanSendTextOrFiles && !latestIsRecording) {
                                        val up = waitForUpOrCancellation()
                                        if (up != null) {
                                            up.consume()
                                            haptics.confirm()
                                            val toSend = latestDraftText
                                            draftText = ""
                                            showAttachMenu = false
                                            latestSendText(toSend)
                                        }
                                        return@awaitEachGesture
                                    }

                                    // Mode 3: mic hold / tap-to-lock / slide-up-to-lock / slide-left-to-cancel
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!granted) {
                                        audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        return@awaitEachGesture
                                    }

                                    val downTime = System.currentTimeMillis()
                                    micDragOffsetX = 0f
                                    micDragOffsetY = 0f
                                    haptics.confirm()
                                    latestStartRecording(false)

                                    var cancelled = false
                                    var locked = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) break
                                        change.consume()
                                        val dx = change.position.x - down.position.x
                                        val dy = change.position.y - down.position.y
                                        micDragOffsetX = dx
                                        micDragOffsetY = dy
                                        if (dx < -cancelThresholdPx) {
                                            cancelled = true
                                            haptics.warning()
                                            latestCancelRecording()
                                            break
                                        }
                                        if (dy < -lockThresholdPx) {
                                            locked = true
                                            haptics.confirm()
                                            latestLockRecording()
                                            break
                                        }
                                    }

                                    if (!cancelled && !locked && latestIsRecording && !latestIsLocked) {
                                        val heldMs = System.currentTimeMillis() - downTime
                                        if (heldMs < 350L) {
                                            latestLockRecording()
                                        } else {
                                            haptics.confirm()
                                            latestStopAndSend()
                                        }
                                    }
                                    micDragOffsetX = 0f
                                    micDragOffsetY = 0f
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.isRecording) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .scale(ringScale)
                                    .alpha(ringAlpha)
                                    .clip(CircleShape)
                                    .background(btnBg)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .scale(animatedAmpScale)
                                .clip(CircleShape)
                                .background(btnBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (showSendIcon) Icons.Rounded.Send else Icons.Rounded.Mic,
                                contentDescription = if (showSendIcon) "Отправить" else "Удерживайте для записи",
                                tint = btnFg,
                                modifier = Modifier.size(19.dp)
                            )
                        }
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
        Box(
            modifier = Modifier
                .widthIn(max = if (isUser) 292.dp else 332.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = if (isUser) 20.dp else 6.dp,
                        bottomEnd = if (isUser) 6.dp else 20.dp
                    )
                )
                .background(
                    if (isUser) {
                        colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                    } else {
                        colors.glassSurfaceFallback
                    }
                )
                .padding(13.dp)
        ) {
            Column(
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
                        if (isPlaying) {
                            PlaybackEqualizerBars(color = colors.primary)
                        }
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
                            val opLabel = when (act.operation.uppercase()) {
                                "DELETE" -> "Удалено"
                                "UPDATE" -> "Обновлено"
                                else -> if (act.entityType == "pets") "Создан профиль" else "Добавлено"
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                    .background(colors.secondarySurface)
                                    .padding(11.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                            text = "$opLabel · ${AiChatActionExecutor.entityLabelRu(act.entityType)}${act.targetPetName?.let { " · $it" }.orEmpty()}",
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

@Composable
private fun VoiceWaveformVisualizer(
    levels: List<Float>,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val bars = if (levels.isEmpty()) List(20) { 0.08f } else levels
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally)
    ) {
        bars.takeLast(24).forEachIndexed { idx, level ->
            val targetHeight by animateDpAsState(
                targetValue = (4f + level.coerceIn(0f, 1f) * 22f).dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "waveBar_$idx"
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(targetHeight)
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(color.copy(alpha = 0.35f + level.coerceIn(0f, 1f) * 0.65f))
            )
        }
    }
}

@Composable
private fun AiTypingBubble(stageLabel: String) {
    val colors = PetPulseTheme.colors
    val infinite = rememberInfiniteTransition(label = "aiTyping")
    val iconScale by infinite.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aiIconScale"
    )
    val iconRotation by infinite.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aiIconRot"
    )
    val borderAlpha by infinite.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aiBorderPulse"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        GlassSurface(
            cornerRadius = PetPulseRadii.Card,
            borderColor = colors.primary.copy(alpha = borderAlpha)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .scale(iconScale)
                        .rotate(iconRotation)
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AnimatedContent(
                        targetState = stageLabel,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                        label = "aiStageText"
                    ) { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = colors.textPrimary
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(3) { idx ->
                            val dotOffset by infinite.animateFloat(
                                initialValue = 0f,
                                targetValue = -4.5f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(
                                        durationMillis = 480,
                                        delayMillis = idx * 140,
                                        easing = FastOutSlowInEasing
                                    ),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "typingDot_$idx"
                            )
                            val dotAlpha by infinite.animateFloat(
                                initialValue = 0.35f,
                                targetValue = 1f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(
                                        durationMillis = 480,
                                        delayMillis = idx * 140,
                                        easing = FastOutSlowInEasing
                                    ),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "typingDotAlpha_$idx"
                            )
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(0, dotOffset.dp.roundToPx()) }
                                    .size(6.dp)
                                    .alpha(dotAlpha)
                                    .clip(CircleShape)
                                    .background(colors.primary)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackEqualizerBars(color: androidx.compose.ui.graphics.Color) {
    val infinite = rememberInfiniteTransition(label = "eq")
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.height(14.dp)
    ) {
        listOf(0, 140, 260).forEachIndexed { idx, delayMs ->
            val h by infinite.animateFloat(
                initialValue = 4f,
                targetValue = 13f,
                animationSpec = infiniteRepeatable(
                    animation = tween(360, delayMillis = delayMs, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "eqBar_$idx"
            )
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(h.dp)
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(color)
            )
        }
    }
}
