package com.petpulse.tracker.feature.clinics.sheets

import android.net.Uri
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.PictureAsPdf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.clinics.DoctorSuggestionHelper
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.ui.components.CollapsibleGlassSection
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.core.ui.components.WheelTimePickerSheet
import com.petpulse.tracker.feature.clinics.VisitSaveRequest
import com.petpulse.tracker.feature.vitals.DateTimeChipRow
import com.petpulse.tracker.feature.vitals.epochMillisToLocalDateTime
import com.petpulse.tracker.feature.vitals.formatShortDateRu
import com.petpulse.tracker.feature.vitals.localDateTimeToEpochMillis
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditVisitSheet(
    visible: Boolean,
    pet: Pet?,
    editingVisit: VetVisit?,
    clinics: List<VetClinic>,
    doctors: List<VetDoctor>,
    allVisits: List<VetVisit> = emptyList(),
    episodes: List<TreatmentEpisode>,
    onDismiss: () -> Unit,
    onSave: (VisitSaveRequest) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    val clinicsById = remember(clinics) { clinics.associateBy { it.uuid } }
    val doctorsById = remember(doctors) { doctors.associateBy { it.uuid } }

    val initialDateTime = remember(visible, editingVisit) {
        editingVisit?.let { epochMillisToLocalDateTime(it.visitedAt) } ?: LocalDateTime.now()
    }
    var selectedDate by remember(visible, editingVisit) { mutableStateOf(initialDateTime.toLocalDate()) }
    var selectedTime by remember(visible, editingVisit) { mutableStateOf(initialDateTime.toLocalTime()) }
    var showCalendarOverlay by remember(visible) { mutableStateOf(false) }
    var showTimeOverlay by remember(visible) { mutableStateOf(false) }
    var detailsExpanded by remember(visible, editingVisit) { mutableStateOf(false) }
    var episodeExpanded by remember(visible, editingVisit) { mutableStateOf(editingVisit?.episodeUuid != null) }

    val resolvedInitialClinic = remember(visible, editingVisit, clinicsById) {
        editingVisit?.let { DoctorSuggestionHelper.resolveVisitClinicName(it, clinicsById) }.orEmpty()
    }
    val resolvedInitialDoctor = remember(visible, editingVisit, doctorsById) {
        editingVisit?.let { DoctorSuggestionHelper.resolveVisitDoctor(it, doctorsById) }
    }

    var clinicNameText by remember(visible, editingVisit) { mutableStateOf(resolvedInitialClinic) }
    var selectedClinicUuid by remember(visible, editingVisit) { mutableStateOf(editingVisit?.clinicUuid) }

    var doctorNameText by remember(visible, editingVisit) {
        mutableStateOf(resolvedInitialDoctor?.fullName.orEmpty())
    }
    var selectedDoctorUuid by remember(visible, editingVisit) { mutableStateOf(editingVisit?.doctorUuid) }
    var doctorScheduleText by remember(visible, editingVisit) {
        mutableStateOf(resolvedInitialDoctor?.schedule.orEmpty())
    }
    var doctorPhoneText by remember(visible, editingVisit) {
        mutableStateOf(resolvedInitialDoctor?.phone.orEmpty())
    }

    var selectedEpisodeUuid by remember(visible, editingVisit) { mutableStateOf(editingVisit?.episodeUuid) }

    var reason by remember(visible, editingVisit) { mutableStateOf(editingVisit?.reason.orEmpty()) }
    var diagnosis by remember(visible, editingVisit) { mutableStateOf(editingVisit?.diagnosis.orEmpty()) }
    var prescription by remember(visible, editingVisit) { mutableStateOf(editingVisit?.prescriptionSummary.orEmpty()) }
    var weightText by remember(visible, editingVisit, pet?.weightUnit) {
        val w = editingVisit?.weightGramsAtVisit
        mutableStateOf(
            if (w != null && pet != null) {
                val converted = WeightFormatter.fromGrams(w, pet.weightUnit)
                if (converted == converted.toInt().toFloat()) converted.toInt().toString()
                else String.format(Locale.US, "%.2f", converted)
            } else {
                ""
            }
        )
    }
    var tempText by remember(visible, editingVisit) {
        mutableStateOf(
            editingVisit?.tempCelsiusAtVisit?.let { String.format(Locale.US, "%.1f", it) }.orEmpty()
        )
    }
    var costText by remember(visible, editingVisit) {
        mutableStateOf(
            editingVisit?.costAmount?.let {
                if (it == it.toInt().toFloat()) it.toInt().toString()
                else String.format(Locale.US, "%.0f", it)
            }.orEmpty()
        )
    }
    var note by remember(visible, editingVisit) {
        val baseNote = editingVisit?.note.orEmpty().trim()
        val extracted = resolvedInitialDoctor?.extractedComment.orEmpty().trim()
        val combined = listOf(extracted, baseNote).filter { it.isNotEmpty() }.distinct().joinToString("\n")
        mutableStateOf(combined)
    }

    var keptAttachmentPaths by remember(visible, editingVisit) {
        mutableStateOf(editingVisit?.attachmentPaths.orEmpty())
    }
    var newPhotoUris by remember(visible, editingVisit) { mutableStateOf<List<Uri>>(emptyList()) }
    var newPdfUris by remember(visible, editingVisit) { mutableStateOf<List<Uri>>(emptyList()) }
    var syncVitalsToMedcard by remember(visible, editingVisit) { mutableStateOf(editingVisit == null) }
    var useCustomReminder by remember(visible, editingVisit) {
        mutableStateOf(editingVisit?.reminderLeadDaysCsv != null)
    }
    var customLeadDays by remember(visible, editingVisit) {
        mutableStateOf(
            com.petpulse.tracker.core.preferences.ReminderLeadDaysCodec.parse(editingVisit?.reminderLeadDaysCsv).toSet()
        )
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(5)
    ) { uris ->
        if (uris.isNotEmpty()) {
            newPhotoUris = (newPhotoUris + uris).distinct().take(10)
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            newPdfUris = (newPdfUris + uris).distinct().take(10)
        }
    }

    val clinicSuggestions = remember(allVisits, clinics, pet?.uuid) {
        DoctorSuggestionHelper.suggestClinics(
            visits = allVisits,
            clinics = clinics,
            currentPetUuid = pet?.uuid
        )
    }

    val filteredClinicSuggestions = remember(clinicSuggestions, clinicNameText) {
        val q = DoctorSuggestionHelper.normalizeKey(clinicNameText)
        if (q.isEmpty()) clinicSuggestions.take(10)
        else {
            val matching = clinicSuggestions.filter { DoctorSuggestionHelper.normalizeKey(it).contains(q) }
            if (matching.size == 1 && DoctorSuggestionHelper.normalizeKey(matching.first()) == q) emptyList()
            else matching.take(8)
        }
    }

    val doctorSuggestions = remember(clinicNameText, selectedClinicUuid, allVisits, clinics, doctors, pet?.uuid) {
        DoctorSuggestionHelper.suggestDoctors(
            selectedClinicName = clinicNameText,
            selectedClinicUuid = selectedClinicUuid,
            visits = allVisits,
            clinics = clinics,
            doctors = doctors,
            currentPetUuid = pet?.uuid
        )
    }

    // Sibling overlays pattern: root Box holds GlassBottomSheet + sibling Calendar/Time pickers
    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible && pet != null, onDismiss = onDismiss) {
            if (pet == null) return@GlassBottomSheet
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (editingVisit == null) "Новый приём врача" else "Редактировать приём",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.secondarySurface)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                    }
                }

                DateTimeChipRow(
                    date = selectedDate,
                    time = selectedTime,
                    isNow = editingVisit == null && selectedDate == LocalDate.now(),
                    onDateClick = { showCalendarOverlay = true },
                    onTimeClick = { showTimeOverlay = true }
                )

                GlassInputField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = "Причина визита *",
                    placeholder = "Плановый осмотр, прививка, чихание..."
                )

                // Dedicated «Клиника и врач» block
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                        .background(colors.secondarySurface)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalHospital,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Клиника и врач",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                    }

                    GlassInputField(
                        value = clinicNameText,
                        onValueChange = { next ->
                            clinicNameText = next
                            val matched = clinics.firstOrNull {
                                DoctorSuggestionHelper.normalizeKey(it.name) == DoctorSuggestionHelper.normalizeKey(next)
                            }
                            selectedClinicUuid = matched?.uuid
                        },
                        label = "Клиника",
                        placeholder = "Название клиники или участка",
                        trailingContent = if (clinicNameText.isNotEmpty()) {
                            {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            clinicNameText = ""
                                            selectedClinicUuid = null
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Очистить",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        } else null
                    )

                    if (filteredClinicSuggestions.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filteredClinicSuggestions.forEach { suggestion ->
                                SelectablePillChip(
                                    label = suggestion,
                                    selected = DoctorSuggestionHelper.normalizeKey(clinicNameText) ==
                                        DoctorSuggestionHelper.normalizeKey(suggestion),
                                    onClick = {
                                        haptics.tick()
                                        clinicNameText = suggestion
                                        selectedClinicUuid = clinics.firstOrNull {
                                            DoctorSuggestionHelper.normalizeKey(it.name) ==
                                                DoctorSuggestionHelper.normalizeKey(suggestion)
                                        }?.uuid
                                    }
                                )
                            }
                        }
                    }

                    GlassInputField(
                        value = doctorNameText,
                        onValueChange = { next ->
                            doctorNameText = next
                            val match = doctors.firstOrNull {
                                DoctorSuggestionHelper.normalizeKey(it.fullName) == DoctorSuggestionHelper.normalizeKey(next)
                            }
                            selectedDoctorUuid = match?.uuid
                        },
                        label = "Врач",
                        placeholder = "ФИО врача",
                        trailingContent = if (doctorNameText.isNotEmpty()) {
                            {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            doctorNameText = ""
                                            selectedDoctorUuid = null
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Очистить",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        } else null
                    )

                    val onPickDoctor: (DoctorSuggestionHelper.DoctorSuggestion) -> Unit = { doc ->
                        haptics.tick()
                        doctorNameText = doc.fullName
                        selectedDoctorUuid = doc.doctorUuid
                        doctorScheduleText = doc.schedule.orEmpty()
                        doctorPhoneText = doc.phone.orEmpty()
                    }

                    if (doctorSuggestions.inClinic.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Были в этой клинике",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                doctorSuggestions.inClinic.forEach { doc ->
                                    val dateSuffix = doc.lastVisitedAt?.let { millis ->
                                        val d = epochMillisToLocalDateTime(millis).toLocalDate()
                                        " · ${formatShortDateRu(d)}"
                                    }.orEmpty()
                                    val isSelected = DoctorSuggestionHelper.normalizeKey(doctorNameText) ==
                                        DoctorSuggestionHelper.normalizeKey(doc.fullName)
                                    SelectablePillChip(
                                        label = doc.shortName + dateSuffix,
                                        selected = isSelected,
                                        showSelectedBorder = true,
                                        onClick = { onPickDoctor(doc) }
                                    )
                                }
                            }
                        }
                    } else if (doctorSuggestions.fromOtherClinics.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val sectionLabel = if (clinicNameText.isBlank()) {
                                "Ранее обращались"
                            } else {
                                "Ранее из других клиник"
                            }
                            Text(
                                text = sectionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                doctorSuggestions.fromOtherClinics.forEach { doc ->
                                    val dateSuffix = doc.lastVisitedAt?.let { millis ->
                                        val d = epochMillisToLocalDateTime(millis).toLocalDate()
                                        " · ${formatShortDateRu(d)}"
                                    }.orEmpty()
                                    val isSelected = DoctorSuggestionHelper.normalizeKey(doctorNameText) ==
                                        DoctorSuggestionHelper.normalizeKey(doc.fullName)
                                    SelectablePillChip(
                                        label = doc.shortName + dateSuffix,
                                        selected = isSelected,
                                        showSelectedBorder = true,
                                        onClick = { onPickDoctor(doc) }
                                    )
                                }
                            }
                        }
                    }

                    GlassInputField(
                        value = doctorScheduleText,
                        onValueChange = { doctorScheduleText = it },
                        label = "График работы врача",
                        placeholder = "Например: Вт/Чт 10:00–20:00, 2/2"
                    )

                    GlassInputField(
                        value = doctorPhoneText,
                        onValueChange = { doctorPhoneText = it },
                        label = "Телефон / контакт врача",
                        placeholder = "+7 (999) 000-00-00",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                }

                GlassInputField(
                    value = diagnosis,
                    onValueChange = { diagnosis = it },
                    label = "Диагноз / заключение",
                    placeholder = "Если поставлен",
                    singleLine = false,
                    maxLines = 4
                )

                GlassInputField(
                    value = prescription,
                    onValueChange = { prescription = it },
                    label = "Назначения",
                    placeholder = "Препараты, дозировки, повторный осмотр",
                    singleLine = false,
                    maxLines = 4
                )

                GlassInputField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Комментарий врача / заметка",
                    placeholder = "Рекомендации, контроль анализов, вопросы",
                    singleLine = false,
                    maxLines = 4
                )

                if (episodes.isNotEmpty()) {
                    CollapsibleGlassSection(
                        title = "Курс лечения",
                        subtitle = episodes.firstOrNull { it.uuid == selectedEpisodeUuid }?.title
                            ?: "Без привязки к курсу",
                        badgeText = if (selectedEpisodeUuid != null) "1" else null,
                        expanded = episodeExpanded,
                        onToggle = {
                            haptics.tick()
                            episodeExpanded = !episodeExpanded
                        }
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SelectablePillChip(
                                label = "Без привязки",
                                selected = selectedEpisodeUuid == null,
                                onClick = {
                                    haptics.tick()
                                    selectedEpisodeUuid = null
                                }
                            )
                            episodes.forEach { ep ->
                                SelectablePillChip(
                                    label = ep.title,
                                    selected = selectedEpisodeUuid == ep.uuid,
                                    onClick = {
                                        haptics.tick()
                                        selectedEpisodeUuid = ep.uuid
                                    }
                                )
                            }
                        }
                    }
                }

                val detailsCount = remember(weightText, tempText, costText, keptAttachmentPaths, newPhotoUris, newPdfUris) {
                    listOf(weightText, tempText, costText).count { it.isNotBlank() } +
                        keptAttachmentPaths.size + newPhotoUris.size + newPdfUris.size
                }
                CollapsibleGlassSection(
                    title = "Замеры, цена и вложения",
                    subtitle = "Вес, температура, стоимость, фото/PDF",
                    badgeText = if (detailsCount > 0) "$detailsCount" else null,
                    expanded = detailsExpanded,
                    onToggle = {
                        haptics.tick()
                        detailsExpanded = !detailsExpanded
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassInputField(
                            value = weightText,
                            onValueChange = { weightText = it },
                            label = "Вес (${pet.weightUnit.symbolRu})",
                            placeholder = "—",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        GlassInputField(
                            value = tempText,
                            onValueChange = { tempText = it },
                            label = "Темп. (°C)",
                            placeholder = "—",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        GlassInputField(
                            value = costText,
                            onValueChange = { costText = it },
                            label = "Цена (₽)",
                            placeholder = "—",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Attachments: Photo & PDF
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Вложения (фото анализов, PDF-выписки)", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassSecondaryButton(
                                text = "Фото",
                                leadingIcon = Icons.Rounded.AddPhotoAlternate,
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                            GlassSecondaryButton(
                                text = "PDF",
                                leadingIcon = Icons.Rounded.PictureAsPdf,
                                onClick = {
                                    pdfPicker.launch(arrayOf("application/pdf"))
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val hasAttachments = keptAttachmentPaths.isNotEmpty() || newPhotoUris.isNotEmpty() || newPdfUris.isNotEmpty()
                        if (hasAttachments) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                keptAttachmentPaths.forEach { path ->
                                    val isPdf = path.endsWith(".pdf", ignoreCase = true)
                                    AttachmentChip(
                                        label = File(path).name.take(18),
                                        isPdf = isPdf,
                                        onRemove = { keptAttachmentPaths = keptAttachmentPaths - path }
                                    )
                                }
                                newPhotoUris.forEachIndexed { idx, uri ->
                                    AttachmentChip(
                                        label = "Новое фото ${idx + 1}",
                                        isPdf = false,
                                        onRemove = { newPhotoUris = newPhotoUris.filterNot { it == uri } }
                                    )
                                }
                                newPdfUris.forEachIndexed { idx, uri ->
                                    AttachmentChip(
                                        label = "Новый PDF ${idx + 1}",
                                        isPdf = true,
                                        onRemove = { newPdfUris = newPdfUris.filterNot { it == uri } }
                                    )
                                }
                            }
                        }
                    }
                }

                if (weightText.isNotBlank() || tempText.isNotBlank()) {
                    com.petpulse.tracker.core.ui.components.GlassSwitchRow(
                        title = "Записать замеры в медкарту",
                        subtitle = "Добавить вес и/или температуру в графики питомца",
                        checked = syncVitalsToMedcard,
                        onCheckedChange = { syncVitalsToMedcard = it }
                    )
                }

                if (!selectedDate.isBefore(LocalDate.now())) {
                    com.petpulse.tracker.core.ui.components.GlassSwitchRow(
                        title = "Свои сроки напоминания о визите",
                        subtitle = if (useCustomReminder) {
                            com.petpulse.tracker.core.preferences.ReminderLeadDaysCodec.labelRu(customLeadDays)
                        } else {
                            "Используется шаблон из Настроек"
                        },
                        checked = useCustomReminder,
                        onCheckedChange = {
                            haptics.tick()
                            useCustomReminder = it
                            if (it && customLeadDays.isEmpty()) customLeadDays = setOf(7, 1)
                        }
                    )
                    if (useCustomReminder) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(14, 7, 3, 1, 0).forEach { d ->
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

                if (reason.isBlank()) {
                    Text(
                        text = "Укажите причину визита, чтобы сохранить",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }

                GlassPrimaryButton(
                    text = if (editingVisit == null) "Сохранить приём" else "Обновить приём",
                    enabled = reason.isNotBlank(),
                    onClick = {
                        haptics.confirm()
                        val parsedWeight = weightText.replace(',', '.').toFloatOrNull()
                            ?.takeIf { it.isFinite() && it > 0f }
                            ?.let { WeightFormatter.toGrams(it, pet.weightUnit) }
                        val parsedTemp = tempText.replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() && it in 25f..45f }
                        val parsedCost = costText.replace(',', '.').toFloatOrNull()?.takeIf { it.isFinite() && it >= 0f }
                        val visitedAt = localDateTimeToEpochMillis(LocalDateTime.of(selectedDate, selectedTime))
                        val resolvedLeadCsv = if (!selectedDate.isBefore(LocalDate.now()) && useCustomReminder) {
                            if (customLeadDays.isEmpty()) com.petpulse.tracker.core.preferences.ReminderLeadDaysCodec.DISABLED_TOKEN
                            else com.petpulse.tracker.core.preferences.ReminderLeadDaysCodec.format(customLeadDays)
                        } else {
                            null
                        }

                        // Keep doctor name cleanly separated from any accidental trailing comment
                        val (cleanDocName, extraDocComment) = DoctorSuggestionHelper.splitDoctorNameAndComment(doctorNameText)
                        val mergedNote = listOf(extraDocComment.orEmpty().trim(), note.trim())
                            .filter { it.isNotEmpty() }
                            .distinct()
                            .joinToString("\n")
                            .takeIf { it.isNotEmpty() }

                        onSave(
                            VisitSaveRequest(
                                existingVisit = editingVisit,
                                petUuid = pet.uuid,
                                episodeUuid = selectedEpisodeUuid,
                                clinicUuid = selectedClinicUuid,
                                doctorUuid = selectedDoctorUuid,
                                clinicName = clinicNameText.trim().takeIf { it.isNotEmpty() },
                                doctorName = cleanDocName.trim().takeIf { it.isNotEmpty() },
                                doctorSchedule = doctorScheduleText.trim().takeIf { it.isNotEmpty() },
                                doctorPhone = doctorPhoneText.trim().takeIf { it.isNotEmpty() },
                                visitedAt = visitedAt,
                                reason = reason.trim(),
                                diagnosis = diagnosis.trim().takeIf { it.isNotEmpty() },
                                prescriptionSummary = prescription.trim().takeIf { it.isNotEmpty() },
                                weightGramsAtVisit = parsedWeight,
                                tempCelsiusAtVisit = parsedTemp,
                                costAmount = parsedCost,
                                keptAttachmentPaths = keptAttachmentPaths,
                                newPhotoUris = newPhotoUris,
                                newPdfUris = newPdfUris,
                                reminderLeadDaysCsv = resolvedLeadCsv,
                                syncVitalsToMedcard = syncVitalsToMedcard && (parsedWeight != null || parsedTemp != null),
                                note = mergedNote
                            )
                        )
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        // Sibling overlays over GlassBottomSheet (never nested inside!)
        GlassCalendarSheet(
            visible = visible && showCalendarOverlay,
            initialDate = selectedDate,
            title = "Дата приёма",
            onDismiss = { showCalendarOverlay = false },
            onConfirm = { picked ->
                selectedDate = picked
                showCalendarOverlay = false
            }
        )

        WheelTimePickerSheet(
            visible = visible && showTimeOverlay,
            initialTime = selectedTime,
            title = "Время приёма",
            onDismiss = { showTimeOverlay = false },
            onConfirm = { picked ->
                selectedTime = picked
                showTimeOverlay = false
            }
        )
    }
}

@Composable
private fun AttachmentChip(
    label: String,
    isPdf: Boolean,
    onRemove: () -> Unit
) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(colors.secondarySurface)
            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = if (isPdf) Icons.Rounded.PictureAsPdf else Icons.Rounded.Description,
            contentDescription = null,
            tint = if (isPdf) colors.terracotta else colors.primary,
            modifier = Modifier.size(14.dp)
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.textPrimary)
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Удалить вложение",
            tint = colors.textSecondary,
            modifier = Modifier
                .size(14.dp)
                .clickable(onClick = onRemove)
        )
    }
}
