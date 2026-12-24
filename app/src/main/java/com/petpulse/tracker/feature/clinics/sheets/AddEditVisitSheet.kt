package com.petpulse.tracker.feature.clinics.sheets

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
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
import com.petpulse.tracker.feature.vitals.localDateTimeToEpochMillis
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditVisitSheet(
    visible: Boolean,
    pet: Pet?,
    editingVisit: VetVisit?,
    clinics: List<VetClinic>,
    doctors: List<VetDoctor>,
    episodes: List<TreatmentEpisode>,
    onDismiss: () -> Unit,
    onSave: (VisitSaveRequest) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    val initialDateTime = remember(visible, editingVisit) {
        editingVisit?.let { epochMillisToLocalDateTime(it.visitedAt) } ?: LocalDateTime.now()
    }
    var selectedDate by remember(visible, editingVisit) { mutableStateOf(initialDateTime.toLocalDate()) }
    var selectedTime by remember(visible, editingVisit) { mutableStateOf(initialDateTime.toLocalTime()) }
    var showCalendarOverlay by remember(visible) { mutableStateOf(false) }
    var showTimeOverlay by remember(visible) { mutableStateOf(false) }
    var linkingExpanded by remember(visible, editingVisit) { mutableStateOf(false) }
    var detailsExpanded by remember(visible, editingVisit) { mutableStateOf(false) }

    var selectedClinicUuid by remember(visible, editingVisit) { mutableStateOf(editingVisit?.clinicUuid) }
    var selectedDoctorUuid by remember(visible, editingVisit) { mutableStateOf(editingVisit?.doctorUuid) }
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
    var note by remember(visible, editingVisit) { mutableStateOf(editingVisit?.note.orEmpty()) }

    var keptAttachmentPaths by remember(visible, editingVisit) {
        mutableStateOf(editingVisit?.attachmentPaths.orEmpty())
    }
    var newPhotoUris by remember(visible, editingVisit) { mutableStateOf<List<Uri>>(emptyList()) }
    var newPdfUris by remember(visible, editingVisit) { mutableStateOf<List<Uri>>(emptyList()) }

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

    val availableDoctors = remember(doctors, selectedClinicUuid) {
        if (selectedClinicUuid == null) doctors
        else doctors.filter { it.clinicUuid == null || it.clinicUuid == selectedClinicUuid }
    }

    // Sibling overlays pattern: root Box holds GlassBottomSheet + sibling Calendar/Time pickers
    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible && pet != null, onDismiss = onDismiss) {
            if (pet == null) return@GlassBottomSheet
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 580.dp)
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

                val hasLinkingOptions = clinics.isNotEmpty() || availableDoctors.isNotEmpty() || episodes.isNotEmpty()
                if (hasLinkingOptions) {
                    val linkedCount = listOf(selectedClinicUuid, selectedDoctorUuid, selectedEpisodeUuid).count { it != null }
                    CollapsibleGlassSection(
                        title = "Клиника, врач и курс",
                        subtitle = buildList {
                            clinics.firstOrNull { it.uuid == selectedClinicUuid }?.let { add(it.name) }
                            doctors.firstOrNull { it.uuid == selectedDoctorUuid }?.let { add(it.fullName) }
                            episodes.firstOrNull { it.uuid == selectedEpisodeUuid }?.let { add(it.title) }
                        }.joinToString(" · ").ifBlank { "Необязательная привязка" },
                        badgeText = if (linkedCount > 0) "$linkedCount" else null,
                        expanded = linkingExpanded,
                        onToggle = {
                            haptics.tick()
                            linkingExpanded = !linkingExpanded
                        }
                    ) {
                        if (clinics.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Клиника", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SelectablePillChip(
                                        label = "Не выбрана",
                                        selected = selectedClinicUuid == null,
                                        onClick = {
                                            haptics.tick()
                                            selectedClinicUuid = null
                                        }
                                    )
                                    clinics.forEach { clinic ->
                                        SelectablePillChip(
                                            label = clinic.name,
                                            selected = selectedClinicUuid == clinic.uuid,
                                            onClick = {
                                                haptics.tick()
                                                selectedClinicUuid = clinic.uuid
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (availableDoctors.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Врач", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SelectablePillChip(
                                        label = "Не выбран",
                                        selected = selectedDoctorUuid == null,
                                        onClick = {
                                            haptics.tick()
                                            selectedDoctorUuid = null
                                        }
                                    )
                                    availableDoctors.forEach { doc ->
                                        SelectablePillChip(
                                            label = doc.fullName,
                                            selected = selectedDoctorUuid == doc.uuid,
                                            onClick = {
                                                haptics.tick()
                                                selectedDoctorUuid = doc.uuid
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (episodes.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Курс лечения", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary)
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
                    }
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

                val detailsCount = remember(weightText, tempText, costText, note, keptAttachmentPaths, newPhotoUris, newPdfUris) {
                    listOf(weightText, tempText, costText, note).count { it.isNotBlank() } +
                        keptAttachmentPaths.size + newPhotoUris.size + newPdfUris.size
                }
                CollapsibleGlassSection(
                    title = "Замеры, цена и вложения",
                    subtitle = "Вес, температура, стоимость, фото/PDF, заметка",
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

                    GlassInputField(
                        value = note,
                        onValueChange = { note = it },
                        label = "Заметка",
                        placeholder = "Вопросы к следующему визиту",
                        singleLine = false,
                        maxLines = 4
                    )
                }

                GlassPrimaryButton(
                    text = if (editingVisit == null) "Сохранить приём" else "Обновить приём",
                    enabled = reason.isNotBlank(),
                    onClick = {
                        haptics.confirm()
                        val parsedWeight = weightText.replace(',', '.').toFloatOrNull()
                            ?.takeIf { it > 0f }
                            ?.let { WeightFormatter.toGrams(it, pet.weightUnit) }
                        val parsedTemp = tempText.replace(',', '.').toFloatOrNull()?.takeIf { it in 25f..45f }
                        val parsedCost = costText.replace(',', '.').toFloatOrNull()?.takeIf { it >= 0f }
                        val visitedAt = localDateTimeToEpochMillis(LocalDateTime.of(selectedDate, selectedTime))

                        onSave(
                            VisitSaveRequest(
                                existingVisit = editingVisit,
                                petUuid = pet.uuid,
                                episodeUuid = selectedEpisodeUuid,
                                clinicUuid = selectedClinicUuid,
                                doctorUuid = selectedDoctorUuid,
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
                                note = note.trim().takeIf { it.isNotEmpty() }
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
