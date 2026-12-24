package com.petpulse.tracker.feature.vitals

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.SymptomSeverity
import com.petpulse.tracker.core.model.SymptomTag
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.core.ui.components.WheelTimePickerSheet
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private const val MAX_SYMPTOM_PHOTOS = 3

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddSymptomSheet(
    visible: Boolean,
    pet: Pet?,
    onDismiss: () -> Unit,
    onSave: (
        tags: Set<SymptomTag>,
        severity: SymptomSeverity,
        description: String?,
        photoUris: List<Uri>,
        recordedAt: Long
    ) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    if (pet == null) return

    val sessionKey = "${pet.uuid}_$visible"
    val allTags = remember(pet.species) { SymptomTag.orderedForSpecies(pet.species) }
    val primaryTags = remember(pet.species) { SymptomTag.primaryForSpecies(pet.species) }
    var showAllTags by remember(visible, sessionKey) { mutableStateOf(false) }
    val visibleTags = if (showAllTags) allTags else primaryTags

    var selectedTags by remember(visible, sessionKey) { mutableStateOf<Set<SymptomTag>>(linkedSetOf()) }
    var severity by remember(visible, sessionKey) { mutableStateOf(SymptomSeverity.MILD) }
    var description by remember(visible, sessionKey) { mutableStateOf("") }
    var selectedPhotos by remember(visible, sessionKey) { mutableStateOf<List<Uri>>(emptyList()) }
    var selectedDate by remember(visible, sessionKey) { mutableStateOf(LocalDate.now()) }
    var selectedTime by remember(visible, sessionKey) { mutableStateOf(LocalTime.now()) }
    var isNow by remember(visible, sessionKey) { mutableStateOf(true) }
    var showCalendar by remember(visible, sessionKey) { mutableStateOf(false) }
    var showTimePicker by remember(visible, sessionKey) { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(MAX_SYMPTOM_PHOTOS)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val remaining = MAX_SYMPTOM_PHOTOS - selectedPhotos.size
            if (remaining > 0) {
                val added = uris.filterNot { it in selectedPhotos }.take(remaining)
                if (added.isNotEmpty()) {
                    haptics.confirm()
                    selectedPhotos = selectedPhotos + added
                }
            }
        }
    }

    val canSave = selectedTags.isNotEmpty() || description.isNotBlank()

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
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
                    Column {
                        Text(
                            text = "Записать симптом",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${pet.name} · приоритет для вида «${pet.displaySpecies}»",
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

                // Multi-select species-ordered symptom tags
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Что заметили?",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        visibleTags.forEach { tag ->
                            val isSelected = tag in selectedTags
                            SelectablePillChip(
                                label = tag.labelRu,
                                selected = isSelected,
                                accentTint = severityColor(severity, colors),
                                accentBg = severityBg(severity, colors),
                                accentText = severityText(severity, colors),
                                onClick = {
                                    haptics.tick()
                                    selectedTags = if (isSelected) {
                                        selectedTags - tag
                                    } else {
                                        linkedSetOf<SymptomTag>().apply {
                                            addAll(selectedTags)
                                            add(tag)
                                        }
                                    }
                                }
                            )
                        }
                        if (primaryTags.size < allTags.size) {
                            SelectablePillChip(
                                label = if (showAllTags) "Только частые" else "Ещё теги",
                                selected = false,
                                onClick = {
                                    haptics.tick()
                                    showAllTags = !showAllTags
                                }
                            )
                        }
                    }
                }

                // Severity segment
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Тяжесть",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SymptomSeverity.entries.forEach { item ->
                            val isSelected = severity == item
                            val accent = severityColor(item, colors)
                            val bg = if (isSelected) severityBg(item, colors) else colors.secondarySurface
                            val textCol = if (isSelected) severityText(item, colors) else colors.textSecondary
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(bg)
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) accent else colors.glassBorder,
                                        shape = RoundedCornerShape(PetPulseRadii.Pill)
                                    )
                                    .clickable {
                                        haptics.tick()
                                        severity = item
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = item.labelRu,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = textCol
                                )
                            }
                        }
                    }
                }

                // Photos (up to 3)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Фото (${selectedPhotos.size}/$MAX_SYMPTOM_PHOTOS)",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        selectedPhotos.forEachIndexed { idx, uri ->
                            Box(modifier = Modifier.size(72.dp)) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Фото симптома ${idx + 1}",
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
                                        .background(colors.textPrimary.copy(alpha = 0.78f))
                                        .clickable {
                                            haptics.tick()
                                            selectedPhotos = selectedPhotos.filterIndexed { i, _ -> i != idx }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Удалить фото",
                                        tint = colors.canvas,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }

                        if (selectedPhotos.size < MAX_SYMPTOM_PHOTOS) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                    .background(colors.secondarySurface)
                                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                                    .clickable {
                                        haptics.tick()
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.AddPhotoAlternate,
                                        contentDescription = "Добавить фото",
                                        tint = colors.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Text(
                                        text = "Фото",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }

                DateTimeChipRow(
                    date = selectedDate,
                    time = selectedTime,
                    isNow = isNow,
                    onDateClick = { showCalendar = true },
                    onTimeClick = { showTimePicker = true }
                )

                GlassInputField(
                    value = description,
                    onValueChange = { description = it },
                    label = "Описание",
                    placeholder = "Когда началось, как себя ведёт…",
                    singleLine = false,
                    maxLines = 3
                )

                Spacer(modifier = Modifier.height(4.dp))

                GlassPrimaryButton(
                    text = "Сохранить симптом",
                    enabled = canSave,
                    containerColor = if (canSave) severityColor(severity, colors) else null,
                    contentColor = if (severity == SymptomSeverity.MODERATE) colors.honeyText
                        else if (severity == SymptomSeverity.SEVERE) colors.onTerracotta
                        else colors.onPrimary,
                    onClick = {
                        haptics.confirm()
                        val finalTimestamp = if (isNow) {
                            System.currentTimeMillis()
                        } else {
                            localDateTimeToEpochMillis(LocalDateTime.of(selectedDate, selectedTime))
                        }
                        val resolvedTags = if (selectedTags.isEmpty()) setOf(SymptomTag.OTHER) else selectedTags
                        onSave(
                            resolvedTags,
                            severity,
                            description.trim().takeIf { it.isNotEmpty() },
                            selectedPhotos,
                            finalTimestamp
                        )
                    }
                )
            }
        }

        GlassCalendarSheet(
            visible = showCalendar,
            initialDate = selectedDate,
            title = "Дата симптома",
            onDismiss = { showCalendar = false },
            onConfirm = { picked ->
                selectedDate = picked
                isNow = false
                showCalendar = false
            }
        )

        WheelTimePickerSheet(
            visible = showTimePicker,
            initialTime = selectedTime,
            title = "Время симптома",
            onDismiss = { showTimePicker = false },
            onConfirm = { picked ->
                selectedTime = picked
                isNow = false
                showTimePicker = false
            }
        )
    }
}
