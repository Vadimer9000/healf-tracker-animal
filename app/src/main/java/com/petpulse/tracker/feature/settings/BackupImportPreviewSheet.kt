package com.petpulse.tracker.feature.settings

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.export.backup.BackupImportMode
import com.petpulse.tracker.core.export.backup.PetPulseBackupPayload
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun BackupImportPreviewSheet(
    payload: PetPulseBackupPayload?,
    onDismiss: () -> Unit,
    onConfirmImport: (BackupImportMode) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    var selectedMode by remember(payload) { mutableStateOf(BackupImportMode.MERGE_BY_UPDATED_AT) }

    GlassBottomSheet(visible = payload != null, onDismiss = onDismiss) {
        if (payload == null) return@GlassBottomSheet
        val exportedStr = remember(payload.exportedAt) {
            Instant.ofEpochMilli(payload.exportedAt)
                .atZone(ZoneId.systemDefault())
                .toLocalDateTime()
                .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.forLanguageTag("ru")))
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Импорт резервной копии",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                    .background(colors.secondarySurface)
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Найдено питомцев: ${payload.activePetsCount} · Всего записей: ${payload.totalRecordsCount}",
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                Text(
                    text = "Экспорт: $exportedStr · v${payload.appVersion} (схема ${payload.schemaVersion})",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    text = "Приёмов: ${payload.vetVisits.size} · Клиник: ${payload.vetClinics.size} · Врачей: ${payload.vetDoctors.size} · Курсов: ${payload.treatmentEpisodes.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    text = "Вес: ${payload.weightRecords.size} · Темп.: ${payload.temperatureRecords.size} · ЧДД: ${payload.breathingRecords.size} · Симпт.: ${payload.symptomLogs.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    text = "Лекарств: ${payload.medicationSchedules.size} · Профил.: ${payload.preventativeRecords.size} · Кормов: ${payload.foodProfiles.size} · Метрик: ${payload.customMetrics.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    text = "Чатов ИИ: ${payload.aiChatThreads.size} (сообщ.: ${payload.aiChatMessages.size}) · Анализов ИИ: ${payload.aiAnalysisRecords.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Text(
                    text = if (payload.bundledMediaCount > 0) {
                        "Медиафайлов в архиве: ${payload.bundledMediaCount}"
                    } else {
                        "Внимание: в этом файле нет вложенных фото/PDF/аудио."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (payload.bundledMediaCount > 0) colors.primary else colors.honeyText
                )
                if (payload.schemaVersion > PetPulseBackupPayload.CURRENT_SCHEMA_VERSION) {
                    Text(
                        text = "Копия создана в более новой версии приложения (схема ${payload.schemaVersion}). Обновите приложение перед импортом.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.terracotta
                    )
                }
            }

            Text(
                text = "Режим импорта",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textSecondary
            )

            BackupImportMode.entries.forEach { mode ->
                val selected = selectedMode == mode
                val isReplace = mode == BackupImportMode.REPLACE_ALL
                val accentColor = if (isReplace) colors.terracotta else colors.primary
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(
                            if (selected) accentColor.copy(alpha = if (colors.isDark) 0.22f else 0.13f)
                            else colors.secondarySurface
                        )
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accentColor else colors.glassBorder,
                            shape = RoundedCornerShape(PetPulseRadii.Medium)
                        )
                        .clickable {
                            haptics.tick()
                            selectedMode = mode
                        }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = mode.labelRu,
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) accentColor else colors.textPrimary
                    )
                    Text(
                        text = mode.descriptionRu,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassSecondaryButton(
                    text = "Отмена",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                GlassPrimaryButton(
                    text = if (selectedMode == BackupImportMode.REPLACE_ALL) "Заменить" else "Объединить",
                    containerColor = if (selectedMode == BackupImportMode.REPLACE_ALL) colors.terracotta else colors.primary,
                    contentColor = if (selectedMode == BackupImportMode.REPLACE_ALL) colors.onTerracotta else colors.onPrimary,
                    enabled = payload.schemaVersion <= PetPulseBackupPayload.CURRENT_SCHEMA_VERSION,
                    onClick = {
                        haptics.confirm()
                        onConfirmImport(selectedMode)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
