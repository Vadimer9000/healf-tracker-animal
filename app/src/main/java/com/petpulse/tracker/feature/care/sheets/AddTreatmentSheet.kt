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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseDimens
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.care.CareFormatting
import com.petpulse.tracker.core.model.MedicationRoute
import com.petpulse.tracker.core.model.MedicationSchedule
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.ReminderPriority
import com.petpulse.tracker.core.model.SchedulePattern
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.ui.components.CollapsibleGlassSection
import com.petpulse.tracker.core.ui.components.DosageUnit
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSwitchRow
import com.petpulse.tracker.core.ui.components.MicroDosageLogic
import com.petpulse.tracker.core.ui.components.MicroDosageStepper
import com.petpulse.tracker.core.ui.components.PetSegmentedControl
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.core.ui.components.StickySheetFooter
import com.petpulse.tracker.core.ui.components.WheelTimePickerSheet
import com.petpulse.tracker.feature.vitals.formatShortDateRu
import java.time.LocalDate
import java.time.LocalTime

private enum class TreatmentDateTarget { START, END }

data class TreatmentSaveRequest(
    val existingEpisodeUuid: String?,
    val newEpisodeTitle: String?,
    val newEpisodeDiagnosis: String?,
    val medicationName: String,
    val dosageDisplay: String,
    val dosageValue: Float,
    val dosageUnitName: String,
    val route: MedicationRoute,
    val pattern: SchedulePattern,
    val timesOfDayMinutes: List<Int>,
    val intervalHours: Int?,
    val intervalDays: Int?,
    val startDateEpochDay: Long,
    val endDateEpochDay: Long?,
    val priority: ReminderPriority,
    val instructions: String?,
    val editingScheduleUuid: String? = null
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddTreatmentSheet(
    visible: Boolean,
    pet: Pet?,
    activeEpisodes: List<TreatmentEpisode>,
    preselectedEpisodeUuid: String? = null,
    editingSchedule: MedicationSchedule? = null,
    onDismiss: () -> Unit,
    onSave: (TreatmentSaveRequest) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    if (pet == null) return

    val isEditing = editingSchedule != null
    val sessionKey = "${pet.uuid}_${preselectedEpisodeUuid}_${editingSchedule?.uuid}_$visible"
    val today = remember { LocalDate.now() }

    var episodeModeNew by remember(visible, sessionKey) {
        mutableStateOf(!isEditing && preselectedEpisodeUuid == null && activeEpisodes.isEmpty())
    }
    var selectedEpisodeUuid by remember(visible, sessionKey) {
        mutableStateOf(editingSchedule?.episodeUuid ?: preselectedEpisodeUuid ?: activeEpisodes.firstOrNull()?.uuid)
    }
    var newEpisodeTitle by remember(visible, sessionKey) { mutableStateOf("") }
    var newEpisodeDiagnosis by remember(visible, sessionKey) { mutableStateOf("") }

    var medicationName by remember(visible, sessionKey) { mutableStateOf(editingSchedule?.medicationName.orEmpty()) }
    var dosageValue by remember(visible, sessionKey) {
        mutableDoubleStateOf(editingSchedule?.dosageValue?.toDouble() ?: 0.05)
    }
    var dosageUnit by remember(visible, sessionKey) {
        mutableStateOf(
            editingSchedule?.dosageUnitName?.let { name ->
                DosageUnit.entries.firstOrNull { it.name == name }
            } ?: DosageUnit.ML
        )
    }
    var route by remember(visible, sessionKey) { mutableStateOf(editingSchedule?.route ?: MedicationRoute.ORAL) }
    var pattern by remember(visible, sessionKey) {
        mutableStateOf(editingSchedule?.pattern ?: SchedulePattern.DAILY_FIXED_TIMES)
    }
    var timesMinutes by remember(visible, sessionKey) {
        mutableStateOf(
            editingSchedule?.timesOfDayMinutes?.takeIf { it.isNotEmpty() } ?: listOf(8 * 60, 20 * 60)
        )
    }
    var intervalHours by remember(visible, sessionKey) { mutableIntStateOf(editingSchedule?.intervalHours ?: 12) }
    var intervalDays by remember(visible, sessionKey) { mutableIntStateOf(editingSchedule?.intervalDays ?: 2) }
    var startDate by remember(visible, sessionKey) {
        mutableStateOf(editingSchedule?.let { LocalDate.ofEpochDay(it.startDateEpochDay) } ?: today)
    }
    var hasEndDate by remember(visible, sessionKey) {
        mutableStateOf(if (editingSchedule != null) editingSchedule.endDateEpochDay != null else true)
    }
    var endDate by remember(visible, sessionKey) {
        mutableStateOf(
            editingSchedule?.endDateEpochDay?.let { LocalDate.ofEpochDay(it) }
                ?: (editingSchedule?.let { LocalDate.ofEpochDay(it.startDateEpochDay).plusDays(9) } ?: today.plusDays(9))
        )
    }
    var isCritical by remember(visible, sessionKey) {
        mutableStateOf(editingSchedule?.priority == ReminderPriority.CRITICAL)
    }
    var instructions by remember(visible, sessionKey) { mutableStateOf(editingSchedule?.instructions.orEmpty()) }
    var extraExpanded by remember(visible, sessionKey) {
        mutableStateOf(
            editingSchedule != null &&
                (editingSchedule.priority == ReminderPriority.CRITICAL || !editingSchedule.instructions.isNullOrBlank())
        )
    }

    val extraBadgeCount = remember(isCritical, instructions, newEpisodeDiagnosis) {
        listOf(isCritical, instructions.isNotBlank(), newEpisodeDiagnosis.isNotBlank()).count { it }
    }

    var datePickerTarget by remember(visible, sessionKey) { mutableStateOf<TreatmentDateTarget?>(null) }
    var showTimePicker by remember(visible, sessionKey) { mutableStateOf(false) }

    val canSave = medicationName.isNotBlank() &&
        (isEditing || !episodeModeNew || newEpisodeTitle.isNotBlank() || preselectedEpisodeUuid != null)

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 650.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = when {
                                isEditing -> "Редактировать препарат"
                                preselectedEpisodeUuid != null -> "Добавить препарат"
                                else -> "Новое лечение"
                            },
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

                // Episode selection (unified segmented control)
                if (!isEditing && preselectedEpisodeUuid == null) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Эпизод лечения",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        PetSegmentedControl(
                            items = listOf(true, false),
                            selectedItem = episodeModeNew,
                            labelProvider = { isNew ->
                                if (isNew) "Новый эпизод"
                                else if (activeEpisodes.isNotEmpty()) "Существующий" else "Без эпизода"
                            },
                            onItemSelected = { isNew ->
                                haptics.tick()
                                episodeModeNew = isNew
                            }
                        )

                        if (episodeModeNew) {
                            GlassInputField(
                                value = newEpisodeTitle,
                                onValueChange = { newEpisodeTitle = it },
                                label = "Название эпизода / болезни",
                                placeholder = "Например: Курс при рините"
                            )
                        } else if (activeEpisodes.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activeEpisodes.forEach { ep ->
                                    SelectablePillChip(
                                        label = ep.title,
                                        selected = selectedEpisodeUuid == ep.uuid,
                                        onClick = {
                                            haptics.tick()
                                            selectedEpisodeUuid = ep.uuid
                                        }
                                    )
                                }
                                SelectablePillChip(
                                    label = "Без эпизода",
                                    selected = selectedEpisodeUuid == null,
                                    onClick = {
                                        haptics.tick()
                                        selectedEpisodeUuid = null
                                    }
                                )
                            }
                        }
                    }
                }

                GlassInputField(
                    value = medicationName,
                    onValueChange = { medicationName = it },
                    label = "Препарат",
                    placeholder = "Энрофлоксацин, Мелоксидил, Инсулин…"
                )

                // Micro-dosage stepper (100% reused from core/ui/components)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Дозировка",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    MicroDosageStepper(
                        value = dosageValue,
                        unit = dosageUnit,
                        onDosageChange = { nextVal, nextUnit ->
                            dosageValue = nextVal
                            dosageUnit = nextUnit
                        }
                    )
                }

                // Route chips — balanced 2-row grid (no orphan "Другое" row)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Способ введения",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        maxItemsInEachRow = 3
                    ) {
                        MedicationRoute.entries.forEach { candidate ->
                            SelectablePillChip(
                                label = candidate.labelRu,
                                selected = route == candidate,
                                onClick = {
                                    haptics.tick()
                                    route = candidate
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Schedule pattern — unified single-row segmented control
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Схема приёма",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    PetSegmentedControl(
                        items = SchedulePattern.entries,
                        selectedItem = pattern,
                        labelProvider = { p ->
                            when (p) {
                                SchedulePattern.DAILY_FIXED_TIMES -> "По времени"
                                SchedulePattern.INTERVAL_HOURS -> "Каждые N ч"
                                SchedulePattern.EVERY_N_DAYS -> "Раз в N дн"
                            }
                        },
                        onItemSelected = { candidate ->
                            haptics.tick()
                            pattern = candidate
                        }
                    )

                    when (pattern) {
                        SchedulePattern.DAILY_FIXED_TIMES, SchedulePattern.EVERY_N_DAYS -> {
                            if (pattern == SchedulePattern.EVERY_N_DAYS) {
                                CompactIntStepperRow(
                                    label = "Повторять каждые",
                                    value = intervalDays,
                                    unitLabel = "дн.",
                                    range = 2..30,
                                    onChange = { intervalDays = it }
                                )
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                timesMinutes.sorted().forEach { minute ->
                                    val label = "%02d:%02d".format(minute / 60, minute % 60)
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                            .background(colors.secondarySurface)
                                            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                                            .clickable {
                                                if (timesMinutes.size > 1) {
                                                    haptics.tick()
                                                    timesMinutes = timesMinutes.filterNot { it == minute }
                                                }
                                            }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            tint = colors.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = colors.textPrimary
                                        )
                                        if (timesMinutes.size > 1) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Удалить время",
                                                tint = colors.textSecondary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f))
                                        .clickable {
                                            haptics.tick()
                                            showTimePicker = true
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Добавить время",
                                        tint = colors.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Время",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primary
                                    )
                                }
                            }
                        }

                        SchedulePattern.INTERVAL_HOURS -> {
                            CompactIntStepperRow(
                                label = "Интервал",
                                value = intervalHours,
                                unitLabel = "ч.",
                                range = 2..48,
                                onChange = { intervalHours = it }
                            )
                            val anchor = timesMinutes.firstOrNull() ?: (8 * 60)
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(colors.secondarySurface)
                                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                                    .clickable {
                                        haptics.tick()
                                        showTimePicker = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Первый приём: %02d:%02d".format(anchor / 60, anchor % 60),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                }

                // Course dates
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DatePickPill(
                        label = "Начало",
                        date = startDate,
                        onClick = { datePickerTarget = TreatmentDateTarget.START },
                        modifier = Modifier.weight(1f)
                    )
                    if (hasEndDate) {
                        DatePickPill(
                            label = "Конец",
                            date = endDate,
                            onClick = { datePickerTarget = TreatmentDateTarget.END },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                GlassSwitchRow(
                    title = "Ограниченный курс",
                    subtitle = if (hasEndDate) {
                        val days = (endDate.toEpochDay() - startDate.toEpochDay() + 1L).coerceAtLeast(1L)
                        "Длительность: ${CareFormatting.durationDays(days)}"
                    } else {
                        "Бессрочно (пожизненный приём)"
                    },
                    checked = hasEndDate,
                    onCheckedChange = { checked ->
                        hasEndDate = checked
                        if (checked && endDate.isBefore(startDate)) {
                            endDate = startDate.plusDays(6)
                        }
                    }
                )

                CollapsibleGlassSection(
                    title = "Дополнительно",
                    subtitle = "Критичность, инструкция" + if (episodeModeNew) ", диагноз" else "",
                    badgeText = if (extraBadgeCount > 0) "$extraBadgeCount" else null,
                    expanded = extraExpanded,
                    onToggle = {
                        haptics.tick()
                        extraExpanded = !extraExpanded
                    }
                ) {
                    if (!isEditing && episodeModeNew) {
                        GlassInputField(
                            value = newEpisodeDiagnosis,
                            onValueChange = { newEpisodeDiagnosis = it },
                            label = "Диагноз / комментарий врача",
                            placeholder = "Необязательно"
                        )
                    }

                    GlassSwitchRow(
                        title = "Критический препарат",
                        subtitle = "Точный будильник, звук и вибрация (антибиотик, инсулин)",
                        checked = isCritical,
                        onCheckedChange = { isCritical = it }
                    )

                    GlassInputField(
                        value = instructions,
                        onValueChange = { instructions = it },
                        label = "Инструкция / примечание",
                        placeholder = "После еды, развести водой…",
                        singleLine = false,
                        maxLines = 2
                    )
                }
                }

                StickySheetFooter {
                GlassPrimaryButton(
                    text = if (isEditing) "Сохранить изменения" else "Сохранить курс",
                    enabled = canSave,
                    onClick = {
                        haptics.confirm()
                        val resolvedExisting = when {
                            isEditing -> editingSchedule?.episodeUuid
                            preselectedEpisodeUuid != null -> preselectedEpisodeUuid
                            !episodeModeNew -> selectedEpisodeUuid
                            else -> null
                        }
                        val resolvedNewTitle = if (!isEditing && preselectedEpisodeUuid == null && episodeModeNew) {
                            newEpisodeTitle.trim().takeIf { it.isNotEmpty() }
                        } else {
                            null
                        }
                        val resolvedEnd = if (hasEndDate) {
                            maxOf(startDate.toEpochDay(), endDate.toEpochDay())
                        } else {
                            null
                        }
                        val resolvedTimes = if (pattern == SchedulePattern.INTERVAL_HOURS) {
                            listOf(timesMinutes.firstOrNull() ?: (8 * 60))
                        } else {
                            timesMinutes.distinct().sorted().ifEmpty { listOf(9 * 60) }
                        }
                        onSave(
                            TreatmentSaveRequest(
                                existingEpisodeUuid = resolvedExisting,
                                newEpisodeTitle = resolvedNewTitle,
                                newEpisodeDiagnosis = newEpisodeDiagnosis.trim().takeIf { it.isNotEmpty() },
                                medicationName = medicationName.trim(),
                                dosageDisplay = MicroDosageLogic.formatWithUnit(dosageValue, dosageUnit),
                                dosageValue = dosageValue.toFloat(),
                                dosageUnitName = dosageUnit.name,
                                route = route,
                                pattern = pattern,
                                timesOfDayMinutes = resolvedTimes,
                                intervalHours = if (pattern == SchedulePattern.INTERVAL_HOURS) intervalHours else null,
                                intervalDays = if (pattern == SchedulePattern.EVERY_N_DAYS) intervalDays else null,
                                startDateEpochDay = startDate.toEpochDay(),
                                endDateEpochDay = resolvedEnd,
                                priority = if (isCritical) ReminderPriority.CRITICAL else ReminderPriority.REGULAR,
                                instructions = instructions.trim().takeIf { it.isNotEmpty() },
                                editingScheduleUuid = editingSchedule?.uuid
                            )
                        )
                    }
                )
                }
            }
        }

        // Sibling overlays ALWAYS rendered on top of GlassBottomSheet
        GlassCalendarSheet(
            visible = datePickerTarget != null,
            initialDate = if (datePickerTarget == TreatmentDateTarget.END) endDate else startDate,
            title = if (datePickerTarget == TreatmentDateTarget.END) "Окончание курса" else "Начало курса",
            onDismiss = { datePickerTarget = null },
            onConfirm = { picked ->
                when (datePickerTarget) {
                    TreatmentDateTarget.START -> {
                        startDate = picked
                        if (endDate.isBefore(picked)) endDate = picked.plusDays(6)
                    }
                    TreatmentDateTarget.END -> endDate = picked
                    null -> Unit
                }
                datePickerTarget = null
            }
        )

        WheelTimePickerSheet(
            visible = showTimePicker,
            initialTime = LocalTime.of(9, 0),
            title = if (pattern == SchedulePattern.INTERVAL_HOURS) "Время первого приёма" else "Добавить время",
            onDismiss = { showTimePicker = false },
            onConfirm = { picked ->
                val minutes = picked.hour * 60 + picked.minute
                timesMinutes = if (pattern == SchedulePattern.INTERVAL_HOURS) {
                    listOf(minutes)
                } else {
                    (timesMinutes + minutes).distinct().sorted()
                }
                showTimePicker = false
            }
        )
    }
}

@Composable
private fun CompactIntStepperRow(
    label: String,
    value: Int,
    unitLabel: String,
    range: IntRange,
    onChange: (Int) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(colors.secondarySurface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textSecondary
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(colors.canvas.copy(alpha = 0.8f))
                    .clickable {
                        if (value > range.first) {
                            haptics.tick()
                            onChange(value - 1)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Меньше", tint = colors.textPrimary, modifier = Modifier.size(16.dp))
            }
            Text(
                text = "$value $unitLabel",
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = colors.textPrimary
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(colors.primary)
                    .clickable {
                        if (value < range.last) {
                            haptics.tick()
                            onChange(value + 1)
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Больше", tint = colors.onPrimary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
internal fun DatePickPill(
    label: String,
    date: LocalDate,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(PetPulseDimens.InputHeight)
                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                .background(colors.surfaceLevel3.copy(alpha = if (colors.isDark) 0.55f else 0.65f))
                .clickable {
                    haptics.tick()
                    onClick()
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = formatShortDateRu(date),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = colors.textPrimary,
                maxLines = 1
            )
        }
    }
}
