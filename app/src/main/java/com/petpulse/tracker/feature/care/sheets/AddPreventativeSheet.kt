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
import com.petpulse.tracker.core.domain.care.CareFormatting
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PreventativeRecord
import com.petpulse.tracker.core.model.PreventativeType
import com.petpulse.tracker.core.ui.components.CollapsibleGlassSection
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassDestructiveTextButton
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSwitchRow
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.core.ui.components.StickySheetFooter
import java.io.File
import java.time.Instant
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
    val reminderLeadDaysCsv: String? = null,
    val clinicBookingEnabled: Boolean = true,
    val stickerPhotoUri: Uri?,
    val note: String?,
    val editingUuid: String? = null,
    val removeExistingStickerPhoto: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddPreventativeSheet(
    visible: Boolean,
    pet: Pet?,
    initialType: PreventativeType? = null,
    editingRecord: PreventativeRecord? = null,
    onDismiss: () -> Unit,
    onSave: (PreventativeSaveRequest) -> Unit,
    onDeleteClick: ((PreventativeRecord) -> Unit)? = null
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    if (pet == null) return

    val isEditing = editingRecord != null
    val orderedTypes = remember(pet.species) { PreventativeType.orderedForSpecies(pet.species) }
    val sessionKey = "${pet.uuid}_${initialType}_${editingRecord?.uuid}_$visible"
    val today = remember { LocalDate.now() }

    val initialAdminDate = remember(visible, sessionKey) {
        editingRecord?.let {
            Instant.ofEpochMilli(it.administeredAt).atZone(ZoneId.systemDefault()).toLocalDate()
        } ?: today
    }
    val initialResolvedType = remember(visible, sessionKey) {
        editingRecord?.type ?: initialType ?: orderedTypes.first()
    }
    val initialCustomTitle = remember(visible, sessionKey) {
        editingRecord?.let { rec ->
            val t = rec.title.trim()
            if (t.isNotEmpty() && t != rec.brandOrVaccine?.trim() && t != rec.type.labelRu) t else ""
        }.orEmpty()
    }
    val initialExistingStickerPath = remember(visible, sessionKey) {
        editingRecord?.stickerPhotoPath
            ?.takeIf { it.isNotBlank() && !it.startsWith("petpulse-file://") }
            ?.takeIf { File(it).exists() }
    }

    var type by remember(visible, sessionKey) { mutableStateOf(initialResolvedType) }
    var title by remember(visible, sessionKey) { mutableStateOf(initialCustomTitle) }
    var brandOrVaccine by remember(visible, sessionKey) { mutableStateOf(editingRecord?.brandOrVaccine.orEmpty()) }
    var batchNumber by remember(visible, sessionKey) { mutableStateOf(editingRecord?.batchNumber.orEmpty()) }
    var isRabies by remember(visible, sessionKey) { mutableStateOf(editingRecord?.isRabies == true) }
    var administeredDate by remember(visible, sessionKey) { mutableStateOf(initialAdminDate) }
    var hasNextDue by remember(visible, sessionKey) {
        mutableStateOf(if (editingRecord != null) editingRecord.nextDueDateEpochDay != null else true)
    }
    var nextDueDate by remember(visible, sessionKey) {
        mutableStateOf(
            editingRecord?.nextDueDateEpochDay?.let { LocalDate.ofEpochDay(it) }
                ?: defaultNextDueForType(initialResolvedType, initialAdminDate)
        )
    }
    var autoDeworming by remember(visible, sessionKey) {
        mutableStateOf(
            if (editingRecord != null) editingRecord.autoDewormingDaysBefore != null
            else initialResolvedType == PreventativeType.VACCINATION
        )
    }
    var dewormingDaysBefore by remember(visible, sessionKey) {
        mutableIntStateOf(editingRecord?.autoDewormingDaysBefore ?: 14)
    }
    var clinicBookingEnabled by remember(visible, sessionKey) {
        mutableStateOf(editingRecord?.clinicBookingEnabled ?: true)
    }
    var useCustomReminder by remember(visible, sessionKey) {
        mutableStateOf(editingRecord?.reminderLeadDaysCsv != null)
    }
    var customLeadDays by remember(visible, sessionKey) {
        mutableStateOf(
            com.petpulse.tracker.core.preferences.ReminderLeadDaysCodec.parse(editingRecord?.reminderLeadDaysCsv).toSet()
        )
    }
    var stickerUri by remember(visible, sessionKey) { mutableStateOf<Uri?>(null) }
    var existingStickerPath by remember(visible, sessionKey) { mutableStateOf(initialExistingStickerPath) }
    var removeExistingSticker by remember(visible, sessionKey) { mutableStateOf(false) }
    var note by remember(visible, sessionKey) { mutableStateOf(editingRecord?.note.orEmpty()) }
    var extraExpanded by remember(visible, sessionKey) {
        mutableStateOf(
            editingRecord != null && (
                initialCustomTitle.isNotBlank() ||
                    !editingRecord.batchNumber.isNullOrBlank() ||
                    initialExistingStickerPath != null ||
                    !editingRecord.note.isNullOrBlank()
                )
        )
    }
    var dateTarget by remember(visible, sessionKey) { mutableStateOf<PrevDateTarget?>(null) }

    val hasStickerPreview = stickerUri != null || existingStickerPath != null
    val extraBadgeCount = remember(title, batchNumber, hasStickerPreview, note, type, hasNextDue, autoDeworming) {
        var count = 0
        if (title.isNotBlank()) count += 1
        if (batchNumber.isNotBlank()) count += 1
        if (hasStickerPreview) count += 1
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
            removeExistingSticker = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEditing) "Редактировать запись" else "Прививка или уход",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${pet.name} · ${pet.displaySpecies}",
                            style = MaterialTheme.typography.labelSmall,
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
                                val typeChanged = type != candidate
                                type = candidate
                                if (typeChanged && !isEditing) {
                                    nextDueDate = defaultNextDueForType(candidate, administeredDate)
                                }
                                if (typeChanged) {
                                    autoDeworming = candidate == PreventativeType.VACCINATION
                                }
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
                    subtitle = if (hasNextDue) "Напоминание появится в «Сегодня»" else "Разовая запись без повтора",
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
                            title = "Напоминать записаться в клинику",
                            subtitle = "Отдельное уведомление перед прививкой",
                            checked = clinicBookingEnabled,
                            onCheckedChange = { clinicBookingEnabled = it }
                        )
                        GlassSwitchRow(
                            title = "Авто-напоминание о глистогонке",
                            subtitle = "За ${CareFormatting.durationDays(dewormingDaysBefore.toLong())}",
                            checked = autoDeworming,
                            onCheckedChange = { autoDeworming = it }
                        )
                        if (autoDeworming) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(10, 14).forEach { days ->
                                    SelectablePillChip(
                                        label = "За $days\u00A0дней",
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

                    if (hasNextDue) {
                        GlassSwitchRow(
                            title = "Свои сроки напоминания",
                            subtitle = if (useCustomReminder) {
                                com.petpulse.tracker.core.preferences.ReminderLeadDaysCodec.labelRu(customLeadDays)
                            } else {
                                "Используется шаблон из Настроек"
                            },
                            checked = useCustomReminder,
                            onCheckedChange = {
                                haptics.tick()
                                useCustomReminder = it
                                if (it && customLeadDays.isEmpty()) {
                                    customLeadDays = if (type == PreventativeType.VACCINATION) setOf(14, 7, 1) else setOf(3, 1)
                                }
                            }
                        )
                        if (useCustomReminder) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(30, 14, 7, 3, 1, 0).forEach { d ->
                                    val selected = d in customLeadDays
                                    SelectablePillChip(
                                        label = if (d == 0) "В день" else "за $d дн.",
                                        selected = selected,
                                        onClick = {
                                            haptics.tick()
                                            customLeadDays = if (selected) customLeadDays - d else customLeadDays + d
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Balanced horizontal sticker photo picker row
                    if (type == PreventativeType.VACCINATION || type == PreventativeType.DEWORMING || type == PreventativeType.FLEA_TICK) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.surfaceLevel3.copy(alpha = if (colors.isDark) 0.55f else 0.65f))
                                .clickable {
                                    haptics.tick()
                                    stickerPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Фото наклейки из ветпаспорта",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = if (hasStickerPreview) "Нажмите, чтобы заменить" else "Необязательно · JPG, PNG, HEIC",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            val previewModel: Any? = stickerUri ?: existingStickerPath?.let(::File)
                            if (previewModel != null) {
                                Box(modifier = Modifier.size(48.dp)) {
                                    AsyncImage(
                                        model = previewModel,
                                        contentDescription = "Фото наклейки",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(PetPulseRadii.Small))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(2.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(colors.textPrimary.copy(alpha = 0.85f))
                                            .clickable {
                                                stickerUri = null
                                                if (existingStickerPath != null) {
                                                    existingStickerPath = null
                                                    removeExistingSticker = true
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Убрать фото",
                                            tint = colors.canvas,
                                            modifier = Modifier.size(11.dp)
                                        )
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
                }

                StickySheetFooter {
                    GlassPrimaryButton(
                        text = if (isEditing) "Сохранить изменения" else "Сохранить запись",
                        onClick = {
                            haptics.confirm()
                            val administeredMillis = administeredDate
                                .atTime(LocalTime.NOON)
                                .atZone(ZoneId.systemDefault())
                                .toInstant()
                                .toEpochMilli()
                            val resolvedBrand = brandOrVaccine.trim().takeIf { it.isNotEmpty() }
                            val resolvedTitle = title.trim().ifBlank { resolvedBrand ?: type.labelRu }
                            val safeNextDue = if (hasNextDue) {
                                if (nextDueDate.isBefore(administeredDate)) administeredDate else nextDueDate
                            } else null
                            val resolvedLeadCsv = if (hasNextDue && useCustomReminder) {
                                if (customLeadDays.isEmpty()) com.petpulse.tracker.core.preferences.ReminderLeadDaysCodec.DISABLED_TOKEN
                                else com.petpulse.tracker.core.preferences.ReminderLeadDaysCodec.format(customLeadDays)
                            } else {
                                null
                            }
                            onSave(
                                PreventativeSaveRequest(
                                    type = type,
                                    title = resolvedTitle,
                                    brandOrVaccine = resolvedBrand,
                                    batchNumber = batchNumber.trim().takeIf { it.isNotEmpty() },
                                    isRabies = type == PreventativeType.VACCINATION && isRabies,
                                    administeredAtMillis = administeredMillis,
                                    nextDueDateEpochDay = safeNextDue?.toEpochDay(),
                                    autoDewormingDaysBefore = if (type == PreventativeType.VACCINATION && safeNextDue != null && autoDeworming) {
                                        dewormingDaysBefore
                                    } else {
                                        null
                                    },
                                    reminderLeadDaysCsv = resolvedLeadCsv,
                                    clinicBookingEnabled = clinicBookingEnabled,
                                    stickerPhotoUri = stickerUri,
                                    note = note.trim().takeIf { it.isNotEmpty() },
                                    editingUuid = editingRecord?.uuid,
                                    removeExistingStickerPhoto = removeExistingSticker && stickerUri == null
                                )
                            )
                        }
                    )
                    if (isEditing && editingRecord != null && onDeleteClick != null) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            GlassDestructiveTextButton(
                                text = "Удалить запись",
                                onClick = {
                                    haptics.warning()
                                    onDeleteClick(editingRecord)
                                }
                            )
                        }
                    }
                }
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
    PreventativeType.GROOMING_BATH -> base.plusMonths(1)
    PreventativeType.EAR_CLEANING -> base.plusWeeks(2)
    PreventativeType.TEETH_CLEANING -> base.plusWeeks(1)
    PreventativeType.ANAL_GLANDS -> base.plusMonths(3)
    PreventativeType.CHECKUP -> base.plusMonths(6)
    PreventativeType.CLAWS_BEAK_TEETH -> base.plusWeeks(3)
    PreventativeType.CAGE_CLEANING -> base.plusDays(4)
    PreventativeType.VITAMIN_C -> base.plusDays(1)
    PreventativeType.OTHER -> base.plusMonths(1)
}
