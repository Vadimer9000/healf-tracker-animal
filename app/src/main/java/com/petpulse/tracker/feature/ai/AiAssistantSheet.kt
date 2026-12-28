package com.petpulse.tracker.feature.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.network.api.AnamnesisResponseDto
import com.petpulse.tracker.core.network.api.AnalyzeDocumentResponseDto
import com.petpulse.tracker.core.network.api.ProposedMedicationDraftDto
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAssistantSheet(
    visible: Boolean,
    pet: Pet?,
    initialSegment: AiSegment = AiSegment.DOCUMENT,
    viewModel: AiAssistantViewModel,
    onDismiss: () -> Unit,
    onOpenAccount: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val context = LocalContext.current

    var ownerQuestion by remember(visible) { mutableStateOf("") }

    LaunchedEffect(visible, pet?.uuid, initialSegment) {
        if (visible) {
            viewModel.setActivePet(pet?.uuid)
            viewModel.selectSegment(initialSegment)
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(AiAssistantViewModel.MAX_FILES)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addImageUris(uris)
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addPdfUris(uris)
        }
    }

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            .background(colors.honeyBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.honeyText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "ИИ-Ассистент",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = pet?.name?.let { "Питомец: $it" } ?: "Разбор документов и анамнез",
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

            // Segments: Документ | Анамнез | История
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(colors.secondarySurface)
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                    .padding(4.dp)
            ) {
                AiSegment.entries.forEach { seg ->
                    val selected = state.segment == seg
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(if (selected) colors.primary else colors.canvas.copy(alpha = 0f))
                            .clickable {
                                haptics.tick()
                                viewModel.selectSegment(seg)
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = seg.labelRu,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (selected) colors.onPrimary else colors.textSecondary
                        )
                    }
                }
            }

            if (state.segment == AiSegment.HISTORY) {
                AiHistoryContent(
                    records = state.history,
                    onOpen = { record ->
                        haptics.tick()
                        viewModel.openHistoryRecord(record)
                    },
                    onDelete = { uuid ->
                        haptics.warning()
                        viewModel.deleteHistoryRecord(uuid)
                    }
                )
            } else if (pet == null) {
                Text(
                    text = "Сначала добавьте питомца, чтобы ИИ учёл вид, возраст и нормы.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Card))
                        .background(colors.secondarySurface)
                        .padding(16.dp)
                )
            } else if (state.isPremiumLocked && state.documentResult == null && state.anamnesisResult == null) {
                // Premium gate
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Card))
                        .background(colors.secondarySurface)
                        .border(1.dp, colors.honey.copy(alpha = 0.55f), RoundedCornerShape(PetPulseRadii.Card))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = colors.honeyText,
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = "Доступно с Premium",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (state.segment == AiSegment.DOCUMENT) {
                            "Разбор фото анализов и назначений доступен в Premium. В бесплатном тарифе доступны 3 текстовых пробных запроса в ИИ-чате и анамнезе."
                        } else {
                            "Бесплатные пробные запросы к ИИ закончились (${state.session.aiTrialLimit}/${state.session.aiTrialLimit}). С Premium вы получаете месячный лимит на всю семью из 2 человек, разбор фото/PDF и голосовые сообщения."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    GlassPrimaryButton(
                        text = "Открыть аккаунт / Проверить Premium",
                        onClick = {
                            haptics.tick()
                            onDismiss()
                            onOpenAccount()
                        }
                    )
                }
            } else {
                // Error banner
                if (!state.errorMessage.isNullOrBlank()) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.terracotta,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(colors.terracotta.copy(alpha = if (colors.isDark) 0.22f else 0.12f))
                            .padding(12.dp)
                    )
                }

                // Quota line
                if (state.session.aiQuotaLimit > 0) {
                    Text(
                        text = "Осталось ${state.session.aiQuotaRemaining} из ${state.session.aiQuotaLimit} ИИ-запросов в этом месяце",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }

                if (state.segment == AiSegment.DOCUMENT) {
                    val docResult = state.documentResult
                    if (docResult != null) {
                        AiDocumentResultContent(
                            result = docResult,
                            onReset = { viewModel.clearDocumentResult() },
                            onCopyQuestions = { text ->
                                copyText(context, "Вопросы врачу", text)
                                haptics.confirm()
                                onShowToast("Вопросы скопированы")
                            },
                            onApplyMedications = { selected ->
                                viewModel.applyProposedMedications(
                                    pet = pet,
                                    diagnosisTitle = docResult.diagnosis,
                                    summary = docResult.summary,
                                    selectedDrafts = selected
                                ) { count ->
                                    haptics.confirm()
                                    onShowToast("Курс добавлен в расписание ($count преп.)")
                                }
                            }
                        )
                    } else {
                        // Upload controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GlassSecondaryButton(
                                text = "Фото",
                                leadingIcon = Icons.Rounded.Image,
                                tintColor = colors.primary,
                                onClick = {
                                    haptics.tick()
                                    imagePickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                            GlassSecondaryButton(
                                text = "PDF",
                                leadingIcon = Icons.Rounded.PictureAsPdf,
                                tintColor = colors.primary,
                                onClick = {
                                    haptics.tick()
                                    pdfPickerLauncher.launch(arrayOf("application/pdf"))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (state.attachedFiles.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.attachedFiles.forEach { file ->
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                            .background(colors.secondarySurface)
                                            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                                            .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (file.isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.Image,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "${file.displayName} · ${formatFileSize(file.sizeBytes)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 200.dp)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(colors.canvas.copy(alpha = 0.6f))
                                                .clickable { viewModel.removeFile(file.id) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Удалить",
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = "Прикрепите 1–5 фото анализов, бланков назначений или PDF-выписки. Контекст питомца (${pet.displaySpecies}, вес, аллергии, текущие препараты) подставится автоматически.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }

                        if (state.isLoading) {
                            AiLoadingRow("Анализируем документ...")
                        } else {
                            GlassPrimaryButton(
                                text = "Анализировать",
                                leadingIcon = Icons.Rounded.AutoAwesome,
                                enabled = state.attachedFiles.isNotEmpty(),
                                onClick = {
                                    haptics.confirm()
                                    viewModel.analyzeDocuments(pet)
                                }
                            )
                        }
                    }
                } else {
                    // ANAMNESIS segment
                    val anamResult = state.anamnesisResult
                    if (anamResult != null) {
                        AiAnamnesisResultContent(
                            result = anamResult,
                            onReset = { viewModel.clearAnamnesisResult() },
                            onCopy = { text ->
                                copyText(context, "ИИ-анамнез", text)
                                haptics.confirm()
                                onShowToast("Анамнез скопирован")
                            },
                            onShare = { text ->
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                runCatching { context.startActivity(Intent.createChooser(shareIntent, "Поделиться анамнезом")) }
                            }
                        )
                    } else {
                        Text(
                            text = "Период анализа",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(14, 30, 90).forEach { days ->
                                SelectablePillChip(
                                    label = "$days дн",
                                    selected = state.anamnesisPeriodDays == days,
                                    onClick = {
                                        haptics.tick()
                                        viewModel.setAnamnesisPeriod(days)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        GlassInputField(
                            value = ownerQuestion,
                            onValueChange = { ownerQuestion = it },
                            label = "Вопрос врачу (необязательно)",
                            placeholder = "Например, нужно ли менять дозировку?",
                            singleLine = false,
                            maxLines = 3
                        )

                        if (state.isLoading) {
                            AiLoadingRow("Собираем анамнез...")
                        } else {
                            GlassPrimaryButton(
                                text = "Собрать анамнез",
                                leadingIcon = Icons.Rounded.Description,
                                onClick = {
                                    haptics.confirm()
                                    viewModel.generateAnamnesis(pet, ownerQuestion)
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun AiDocumentResultContent(
    result: AnalyzeDocumentResponseDto,
    onReset: () -> Unit,
    onCopyQuestions: (String) -> Unit,
    onApplyMedications: (List<ProposedMedicationDraftDto>) -> Unit
) {
    val colors = PetPulseTheme.colors
    val selectedState = remember(result) {
        mutableStateMapOf<Int, Boolean>().apply {
            result.proposedMedications.indices.forEach { put(it, true) }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 1. Disclaimer
        AiDisclaimerBanner(result.disclaimer)

        // 2. Summary & diagnosis
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PetPulseRadii.Card))
                .background(colors.secondarySurface)
                .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Card))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = documentTypeLabelRu(result.documentType),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.primary
            )
            Text(
                text = result.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary
            )
            if (!result.diagnosis.isNullOrBlank()) {
                Text(
                    text = "Диагноз: ${result.diagnosis}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
            }
        }

        // 3. Species risks
        if (result.speciesRisks.isNotEmpty()) {
            Text(
                text = "Видовые риски и конфликты",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary
            )
            result.speciesRisks.forEach { risk ->
                val isCritical = risk.severity.equals("CRITICAL", ignoreCase = true)
                val isWarning = risk.severity.equals("WARNING", ignoreCase = true)
                val bg = when {
                    isCritical -> colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
                    isWarning -> colors.honeyBg
                    else -> colors.secondarySurface
                }
                val fg = when {
                    isCritical -> colors.terracotta
                    isWarning -> colors.honeyText
                    else -> colors.primary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(bg)
                        .border(1.dp, fg.copy(alpha = 0.45f), RoundedCornerShape(PetPulseRadii.Medium))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Warning,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = risk.title,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = fg
                        )
                        Text(
                            text = risk.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textPrimary
                        )
                    }
                }
            }
        }

        // 4. Lab parameters
        if (result.labParameters.isNotEmpty()) {
            Text(
                text = "Показатели анализов",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary
            )
            result.labParameters.forEach { param ->
                val (badgeBg, badgeFg, badgeText) = when (param.status.uppercase()) {
                    "NORMAL" -> Triple(colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f), colors.primary, "Норма")
                    "LOW", "HIGH" -> Triple(colors.honeyBg, colors.honeyText, if (param.status == "LOW") "Ниже" else "Выше")
                    "CRITICAL" -> Triple(colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f), colors.terracotta, "Критично")
                    else -> Triple(colors.canvas.copy(alpha = 0.6f), colors.textSecondary, "Н/д")
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(colors.secondarySurface)
                        .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = param.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(badgeBg)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = badgeFg
                            )
                        }
                    }
                    val valueLine = buildString {
                        append(param.value)
                        if (!param.unit.isNullOrBlank()) append(" ${param.unit}")
                        if (!param.referenceRange.isNullOrBlank()) append(" (реф: ${param.referenceRange})")
                    }
                    Text(
                        text = valueLine,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.textSecondary
                    )
                    if (!param.comment.isNullOrBlank()) {
                        Text(
                            text = param.comment,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // 5. Proposed medications (1-tap to schedule)
        if (result.proposedMedications.isNotEmpty()) {
            Text(
                text = "Назначенное лечение",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary
            )
            result.proposedMedications.forEachIndexed { idx, draft ->
                val checked = selectedState[idx] ?: true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(colors.secondarySurface)
                        .border(
                            1.dp,
                            if (checked) colors.primary.copy(alpha = 0.55f) else colors.glassBorder,
                            RoundedCornerShape(PetPulseRadii.Medium)
                        )
                        .clickable { selectedState[idx] = !checked }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (checked) colors.primary else colors.canvas.copy(alpha = 0.5f))
                            .border(1.dp, if (checked) colors.primary else colors.glassBorder, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (checked) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${draft.medicationName} · ${draft.dosageDisplay}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        val routeLabel = AiDraftMapper.mapRoute(draft.route).labelRu
                        val freqLabel = when {
                            draft.intervalHours != null -> "каждые ${draft.intervalHours} ч"
                            draft.intervalDays != null -> "раз в ${draft.intervalDays} дн"
                            draft.timesOfDayMinutes.isNotEmpty() ->
                                "${draft.timesOfDayMinutes.size} р/д (" +
                                    draft.timesOfDayMinutes.joinToString(", ") { "%02d:%02d".format(it / 60, it % 60) } + ")"
                            else -> "ежедневно"
                        }
                        val durLabel = draft.durationDays?.let { " · $it дн" }.orEmpty()
                        Text(
                            text = "$routeLabel · $freqLabel$durLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                        if (!draft.instructions.isNullOrBlank()) {
                            Text(
                                text = draft.instructions,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            val chosen = result.proposedMedications.filterIndexed { idx, _ -> selectedState[idx] == true }
            GlassPrimaryButton(
                text = "Добавить выбранные в расписание (${chosen.size})",
                leadingIcon = Icons.Rounded.Medication,
                enabled = chosen.isNotEmpty(),
                onClick = { onApplyMedications(chosen) }
            )
        }

        // 6. Watch for 48h & Questions for vet
        if (result.watchFor48h.isNotEmpty()) {
            AiBulletCard("На что смотреть в первые 48 часов", result.watchFor48h)
        }
        if (result.questionsForVet.isNotEmpty()) {
            AiBulletCard(
                title = "Вопросы врачу",
                items = result.questionsForVet,
                onCopy = { onCopyQuestions(result.questionsForVet.joinToString("\n• ", prefix = "• ")) }
            )
        }

        GlassSecondaryButton(
            text = "Новый разбор",
            onClick = onReset,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AiAnamnesisResultContent(
    result: AnamnesisResponseDto,
    onReset: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit
) {
    val colors = PetPulseTheme.colors
    val fullShareText = remember(result) {
        buildString {
            appendLine(result.clinicalSummary)
            if (result.keyTrends.isNotEmpty()) {
                appendLine()
                appendLine("Ключевые тренды:")
                result.keyTrends.forEach { appendLine("• $it") }
            }
            if (result.redFlags.isNotEmpty()) {
                appendLine()
                appendLine("Тревожные признаки:")
                result.redFlags.forEach { appendLine("• $it") }
            }
            if (result.questionsForVet.isNotEmpty()) {
                appendLine()
                appendLine("Вопросы врачу:")
                result.questionsForVet.forEach { appendLine("• $it") }
            }
        }.trim()
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AiDisclaimerBanner(result.disclaimer)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PetPulseRadii.Card))
                .background(colors.secondarySurface)
                .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Card))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Краткая выжимка для врача",
                style = MaterialTheme.typography.labelLarge,
                color = colors.primary
            )
            Text(
                text = result.clinicalSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassSecondaryButton(
                    text = "Копировать",
                    leadingIcon = Icons.Rounded.ContentCopy,
                    onClick = { onCopy(fullShareText) },
                    modifier = Modifier.weight(1f)
                )
                GlassSecondaryButton(
                    text = "Поделиться",
                    leadingIcon = Icons.Rounded.Share,
                    tintColor = colors.primary,
                    onClick = { onShare(fullShareText) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (result.keyTrends.isNotEmpty()) {
            AiBulletCard("Ключевые тренды", result.keyTrends)
        }
        if (result.redFlags.isNotEmpty()) {
            AiBulletCard("Красные флаги", result.redFlags, isAlert = true)
        }
        if (result.questionsForVet.isNotEmpty()) {
            AiBulletCard("Вопросы врачу", result.questionsForVet)
        }

        GlassSecondaryButton(
            text = "Собрать заново",
            onClick = onReset,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AiHistoryContent(
    records: List<com.petpulse.tracker.core.database.AiAnalysisRecordEntity>,
    onOpen: (com.petpulse.tracker.core.database.AiAnalysisRecordEntity) -> Unit,
    onDelete: (String) -> Unit
) {
    val colors = PetPulseTheme.colors
    val dateFmt = remember { DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru")) }

    if (records.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PetPulseRadii.Card))
                .background(colors.secondarySurface)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = "История разборов пуста",
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary
            )
            Text(
                text = "Сохранённые ИИ-разборы и анамнезы будут доступны здесь даже без интернета.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        records.forEach { rec ->
            val dateText = remember(rec.createdAt) {
                Instant.ofEpochMilli(rec.createdAt).atZone(ZoneId.systemDefault()).format(dateFmt)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Card))
                    .background(colors.secondarySurface)
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Card))
                    .clickable { onOpen(rec) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(PetPulseRadii.Small))
                        .background(colors.honeyBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (rec.kind == AiAssistantViewModel.KIND_DOCUMENT) Icons.Rounded.AutoAwesome else Icons.Rounded.Description,
                        contentDescription = null,
                        tint = colors.honeyText,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = rec.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = rec.summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary.copy(alpha = 0.8f)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { onDelete(rec.uuid) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Удалить",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AiDisclaimerBanner(text: String) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(colors.honeyBg)
            .border(1.dp, colors.honey.copy(alpha = 0.45f), RoundedCornerShape(PetPulseRadii.Medium))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = colors.honeyText,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = colors.honeyText
        )
    }
}

@Composable
private fun AiBulletCard(
    title: String,
    items: List<String>,
    isAlert: Boolean = false,
    onCopy: (() -> Unit)? = null
) {
    val colors = PetPulseTheme.colors
    val fg = if (isAlert) colors.terracotta else colors.textPrimary
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Card))
            .background(
                if (isAlert) colors.terracotta.copy(alpha = if (colors.isDark) 0.18f else 0.10f)
                else colors.secondarySurface
            )
            .border(
                1.dp,
                if (isAlert) colors.terracotta.copy(alpha = 0.4f) else colors.glassBorder,
                RoundedCornerShape(PetPulseRadii.Card)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = fg
            )
            if (onCopy != null) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Копировать",
                    tint = colors.primary,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable(onClick = onCopy)
                )
            }
        }
        items.forEach { line ->
            Text(
                text = "• $line",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textPrimary
            )
        }
    }
}

@Composable
private fun AiLoadingRow(label: String) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(colors.primary.copy(alpha = 0.18f)),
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
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = colors.primary
        )
    }
}

private fun copyText(context: android.content.Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java)
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun formatFileSize(bytes: Long): String = when {
    bytes <= 0L -> "0 КБ"
    bytes < 1024L * 1024L -> "${((bytes + 1023L) / 1024L).coerceAtLeast(1L)} КБ"
    else -> String.format(Locale.US, "%.1f МБ", bytes / (1024.0 * 1024.0))
}
