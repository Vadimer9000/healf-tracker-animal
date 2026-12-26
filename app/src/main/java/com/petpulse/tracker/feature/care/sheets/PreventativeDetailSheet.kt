package com.petpulse.tracker.feature.care.sheets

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.care.CareFormatting
import com.petpulse.tracker.core.domain.care.VaccinationReminderPlanner
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassDestructiveTextButton
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.StickySheetFooter
import com.petpulse.tracker.feature.vitals.formatShortDateRu
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun preventativeCategoryIcon(type: PreventativeType): ImageVector = when (type) {
    PreventativeType.VACCINATION -> Icons.Rounded.Vaccines
    PreventativeType.DEWORMING, PreventativeType.FLEA_TICK -> Icons.Rounded.BugReport
    PreventativeType.GROOMING_BATH, PreventativeType.EAR_CLEANING,
    PreventativeType.TEETH_CLEANING, PreventativeType.ANAL_GLANDS -> Icons.Rounded.Spa
    PreventativeType.CHECKUP -> Icons.Rounded.MedicalServices
    PreventativeType.CLAWS_BEAK_TEETH -> Icons.Rounded.ContentCut
    PreventativeType.CAGE_CLEANING -> Icons.Rounded.CleaningServices
    PreventativeType.VITAMIN_C -> Icons.Rounded.Spa
    PreventativeType.OTHER -> Icons.Rounded.MedicalServices
}

/**
 * Splits "Внесено из ветпаспорта" out of note text so list cards stay clean
 * while the detail sheet displays the source explicitly.
 */
fun splitPreventativeSourceAndNote(rawNote: String?): Pair<String?, String?> {
    val text = rawNote?.trim()?.takeIf { it.isNotEmpty() } ?: return null to null
    val passportRegex = Regex("внесено из ветпаспорта[\\s.,;:-]*", RegexOption.IGNORE_CASE)
    return if (passportRegex.containsMatchIn(text)) {
        val cleaned = passportRegex.replace(text, "").trim().takeIf { it.isNotEmpty() }
        "Внесено из ветпаспорта" to cleaned
    } else {
        null to text
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PreventativeDetailSheet(
    visible: Boolean,
    record: PreventativeRecord?,
    onDismiss: () -> Unit,
    onEditClick: (PreventativeRecord) -> Unit,
    onRepeatClick: (PreventativeRecord) -> Unit,
    onDeleteClick: (PreventativeRecord) -> Unit,
    onViewPhoto: (String) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible && record != null, onDismiss = onDismiss) {
            val item = record ?: return@GlassBottomSheet
            val adminDate = remember(item.administeredAt) {
                Instant.ofEpochMilli(item.administeredAt).atZone(ZoneId.systemDefault()).toLocalDate()
            }
            val nextDate = remember(item.nextDueDateEpochDay) {
                item.nextDueDateEpochDay?.let { LocalDate.ofEpochDay(it) }
            }
            val plan = remember(item) { VaccinationReminderPlanner.plan(item) }
            val stickerFile = remember(item.stickerPhotoPath) {
                item.stickerPhotoPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
            }
            val (sourceText, cleanNote) = remember(item.note) {
                splitPreventativeSourceAndNote(item.note)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 650.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Small))
                            .background(colors.secondarySurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = preventativeCategoryIcon(item.type),
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = CareFormatting.withNbspUnits(item.title),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = item.type.labelRu,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                    }
                    GlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        onClick = onDismiss
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (stickerFile != null) {
                        AsyncImage(
                            model = stickerFile,
                            contentDescription = "Наклейка вакцины",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                                .clickable {
                                    haptics.tick()
                                    onViewPhoto(stickerFile.absolutePath)
                                }
                        )
                    }

                    // Key details card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(colors.secondarySurface)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!item.brandOrVaccine.isNullOrBlank() && item.brandOrVaccine != item.title) {
                            PrevDetailRow("Препарат", CareFormatting.withNbspUnits(item.brandOrVaccine))
                        }
                        if (!item.batchNumber.isNullOrBlank()) {
                            PrevDetailRow("Серия", CareFormatting.withNbspUnits("№ ${item.batchNumber.removePrefix("№").trim()}"))
                        }
                        PrevDetailRow("Дата", formatShortDateRu(adminDate))
                        if (nextDate != null) {
                            PrevDetailRow("Следующая дата", formatShortDateRu(nextDate))
                        }
                        if (item.isRabies || plan?.dewormingEpochDay != null) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (item.isRabies) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                            .background(colors.surfaceLevel3)
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Бешенство",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.textPrimary
                                        )
                                    }
                                }
                                if (plan?.dewormingEpochDay != null) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                            .background(colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.11f))
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = "Глистогонка за ${CareFormatting.durationDays(item.autoDewormingDaysBefore?.toLong() ?: 10L)}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.primary
                                        )
                                    }
                                }
                            }
                        }
                        if (sourceText != null) {
                            PrevDetailRow("Источник", sourceText)
                        }
                        if (!cleanNote.isNullOrBlank()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(PetPulseRadii.Small))
                                    .background(colors.canvas.copy(alpha = 0.65f))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Заметка",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = CareFormatting.withNbspUnits(cleanNote),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassPrimaryButton(
                            text = "Редактировать",
                            leadingIcon = Icons.Rounded.Edit,
                            onClick = {
                                haptics.tick()
                                onEditClick(item)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        GlassSecondaryButton(
                            text = "Повторить",
                            leadingIcon = Icons.Rounded.Refresh,
                            height = 48.dp,
                            onClick = {
                                haptics.tick()
                                onRepeatClick(item)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                StickySheetFooter {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassDestructiveTextButton(
                            text = "Удалить запись",
                            icon = Icons.Rounded.DeleteOutline,
                            onClick = {
                                haptics.warning()
                                onDeleteClick(item)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrevDetailRow(label: String, value: String) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.weight(0.38f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = colors.textPrimary,
            modifier = Modifier.weight(0.62f)
        )
    }
}
