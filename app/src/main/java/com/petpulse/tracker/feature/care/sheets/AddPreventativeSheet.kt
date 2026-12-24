package com.petpulse.tracker.feature.care.sheets

import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.ui.components.CollapsibleGlassSection
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSwitchRow
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

private enum class PrevDateTarget { ADMINISTERED, NEXT_DUE }

data class PreventativeSaveRequest(
    val type: PreventativeType,
    val title: String,
    val brandOrVaccine: String?,
    val batchNumber: String?,
    val isRabies: Boolean,
    val administeredAtMillis: Long,
    val nextDueDateEpochDay: Long?,
    val autoDewormingDaysBefore: Int?,
    val stickerPhotoUri: Uri?,
    val note: String?
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddPreventativeSheet(
    visible: Boolean,
    pet: Pet?,
    initialType: PreventativeType? = null,
    onDismiss: () -> Unit,
    onSave: (PreventativeSaveRequest) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    if (pet == null) return

    val orderedTypes = remember(pet.species) { PreventativeType.orderedForSpecies(pet.species) }
    val sessionKey = "${pet.uuid}_${initialType}_$visible"
    val today = remember { LocalDate.now() }

    var type by remember(visible, sessionKey) {
        mutableStateOf(initialType ?: orderedTypes.first())
    }
    var title by remember(visible, sessionKey) { mutableStateOf("") }
    var brandOrVaccine by remember(visible, sessionKey) { mutableStateOf("") }
    var batchNumber by remember(visible, sessionKey) { mutableStateOf("") }
    var isRabies by remember(visible, sessionKey) { mutableStateOf(false) }
    var administeredDate by remember(visible, sessionKey) { mutableStateOf(today) }
    var hasNextDue by remember(visible, sessionKey) { mutableStateOf(true) }
    var nextDueDate by remember(visible, sessionKey) {
        mutableStateOf(defaultNextDueForType(type, today))
    }
    var autoDeworming by remember(visible, sessionKey) {
        mutableStateOf(type == PreventativeType.VACCINATION)
    }
    var dewormingDaysBefore by remember(visible, sessionKey) { mutableIntStateOf(14) }
    var stickerUri by remember(visible, sessionKey) { mutableStateOf<Uri?>(null) }
    var note by remember(visible, sessionKey) { mutableStateOf("") }
    var extraExpanded by remember(visible, sessionKey) { mutableStateOf(false) }
    var dateTarget by remember(visible, sessionKey) { mutableStateOf<PrevDateTarget?>(null) }

    val extraBadgeCount = remember(batchNumber, stickerUri, note, type, hasNextDue, autoDeworming) {
        var count = 0
        if (batchNumber.isNotBlank()) count += 1
        if (stickerUri != null) count += 1
        if (note.isNotBlank()) count += 1
        if (type == PreventativeType.VACCINATION && hasNextDue && autoDeworming) count += 1
        count
    }

    val stickerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            haptics.confirm()
            stickerUri = uri
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
                    Column {
                        Text(
                            text = "Прививка или уход",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${pet.name} · ${pet.displaySpecies}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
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

                // Species-prioritized type chips
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    orderedTypes.forEach { candidate ->
                        SelectablePillChip(
                            label = candidate.labelRu,
                            selected = type == candidate,
                            onClick = {
                                haptics.tick()
                                type = candidate
                                nextDueDate = defaultNextDueForType(candidate, administeredDate)
                                autoDeworming = candidate == PreventativeType.VACCINATION
                            }
                        )
                    }
                }

                // Single primary name/vaccine field (avoids duplicate Title + Brand clutter)
                GlassInputField(
                    value = brandOrVaccine,
                    onValueChange = { brandOrVaccine = it },
                    label = if (type == PreventativeType.VACCINATION) "Вакцина / марка" else "Название / препарат",
                    placeholder = if (type == PreventativeType.VACCINATION) {
                        "Nobivac, Eurican, Мультифел…"
                    } else {
                        "Например: ${type.labelRu}"
                    }
                )

                if (type == PreventativeType.VACCINATION) {
                    GlassSwitchRow(
                        title = "Прививка от бешенства",
                        subtitle = "Выделяется отдельным бейджем в ветпаспорте",
                        checked = isRabies,
                        onCheckedChange = { isRabies = it }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    DatePickPill(
                        label = "Дата проведения",
                        date = administeredDate,
                        onClick = { dateTarget = PrevDateTarget.ADMINISTERED },
                        modifier = Modifier.weight(1f)
                    )
                    if (hasNextDue) {
                        DatePickPill(
                            label = "Следующий раз",
                            date = nextDueDate,
                            onClick = { dateTarget = PrevDateTarget.NEXT_DUE },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                GlassSwitchRow(
                    title = "Запланировать повтор",
                    subtitle = if (hasNextDue) "Напоминание появится в ленте «Сегодня»" else "Разовая запись без повтора",
                    checked = hasNextDue,
                    onCheckedChange = { hasNextDue = it }
                )

                CollapsibleGlassSection(
                    title = "Дополнительно",
                    subtitle = if (type == PreventativeType.VACCINATION) {
                        "Серия, авто-глистогонка, наклейка, заметка"
                    } else {
                        "Своё название, фото, заметка"
                    },
                    badgeText = if (extraBadgeCount > 0) "$extraBadgeCount" else null,
                    expanded = extraExpanded,
                    onToggle = {
                        haptics.tick()
                        extraExpanded = !extraExpanded
                    }
                ) {
                    GlassInputField(
                        value = title,
                        onValueChange = { title = it },
                        label = "Свой заголовок (необязательно)",
                        placeholder = "По умолчанию: ${type.labelRu}"
                    )

                    if (type == PreventativeType.VACCINATION) {
                        GlassInputField(
                            value = batchNumber,
                            onValueChange = { batchNumber = it },
                            label = "Серия / номер партии",
                            placeholder = "Например: A12345"
                        )
                    }

                    if (type == PreventativeType.VACCINATION && hasNextDue) {
                        GlassSwitchRow(
                            title = "Авто-напоминание о глистогонке",
                            subtitle = "За $dewormingDaysBefore дн. + запись в клинику за 7 дн.",
                            checked = autoDeworming,
                            onCheckedChange = { autoDeworming = it }
                        )
                        if (autoDeworming) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(10, 14).forEach { days ->
                                    SelectablePillChip(
                                        label = "За $days дней",
                                        selected = dewormingDaysBefore == days,
                                        onClick = {
                                            haptics.tick()
                                            dewormingDaysBefore = days
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Sticker photo picker
                    if (type == PreventativeType.VACCINATION || type == PreventativeType.DEWORMING || type == PreventativeType.FLEA_TICK) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Фото наклейки из ветпаспорта",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (stickerUri != null) {
                                    Box(modifier = Modifier.size(76.dp)) {
                                        AsyncImage(
                                            model = stickerUri,
                                            contentDescription = "Фото наклейки",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                                .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .background(colors.textPrimary.copy(alpha = 0.8f))
                                                .clickable { stickerUri = null },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Убрать фото",
                                                tint = colors.canvas,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(76.dp)
                                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                            .background(colors.secondarySurface)
                                            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                                            .clickable {
                                                haptics.tick()
                                                stickerPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                                contentDescription = "Прикрепить фото",
                                                tint = colors.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Text(
                                                text = "Наклейка",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GlassInputField(
                        value = note,
                        onValueChange = { note = it },
                        label = "Заметка",
                        placeholder = "Реакция, клиника, дозировка…",
                        singleLine = false,
                        maxLines = 2
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                GlassPrimaryButton(
                    text = "Сохранить запись",
                    onClick = {
                        haptics.confirm()
                        val administeredMillis = administeredDate
                            .atTime(LocalTime.NOON)
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                        val resolvedBrand = brandOrVaccine.trim().takeIf { it.isNotEmpty() }
                        val resolvedTitle = title.trim().ifBlank { resolvedBrand ?: type.labelRu }
                        onSave(
                            PreventativeSaveRequest(
                                type = type,
                                title = resolvedTitle,
                                brandOrVaccine = resolvedBrand,
                                batchNumber = batchNumber.trim().takeIf { it.isNotEmpty() },
                                isRabies = type == PreventativeType.VACCINATION && isRabies,
                                administeredAtMillis = administeredMillis,
                                nextDueDateEpochDay = if (hasNextDue) nextDueDate.toEpochDay() else null,
                                autoDewormingDaysBefore = if (type == PreventativeType.VACCINATION && hasNextDue && autoDeworming) {
                                    dewormingDaysBefore
                                } else {
                                    null
                                },
                                stickerPhotoUri = stickerUri,
                                note = note.trim().takeIf { it.isNotEmpty() }
                            )
                        )
                    }
                )
            }
        }

        GlassCalendarSheet(
            visible = dateTarget != null,
            initialDate = if (dateTarget == PrevDateTarget.NEXT_DUE) nextDueDate else administeredDate,
            title = if (dateTarget == PrevDateTarget.NEXT_DUE) "Дата следующего раза" else "Дата проведения",
            onDismiss = { dateTarget = null },
            onConfirm = { picked ->
                when (dateTarget) {
                    PrevDateTarget.ADMINISTERED -> administeredDate = picked
                    PrevDateTarget.NEXT_DUE -> nextDueDate = picked
                    null -> Unit
                }
                dateTarget = null
            }
        )
    }
}

private fun defaultNextDueForType(type: PreventativeType, base: LocalDate): LocalDate = when (type) {
    PreventativeType.VACCINATION -> base.plusYears(1)
    PreventativeType.DEWORMING -> base.plusMonths(3)
    PreventativeType.FLEA_TICK -> base.plusMonths(1)
    PreventativeType.CLAWS_BEAK_TEETH -> base.plusWeeks(3)
    PreventativeType.CAGE_CLEANING -> base.plusDays(4)
    PreventativeType.VITAMIN_C -> base.plusDays(1)
    PreventativeType.OTHER -> base.plusMonths(1)
}
