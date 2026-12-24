package com.petpulse.tracker.feature.clinics.sheets

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.ClinicSpecialization
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.ui.components.CollapsibleGlassSection
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSwitchRow
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditClinicSheet(
    visible: Boolean,
    editingClinic: VetClinic?,
    defaultCity: String,
    onDismiss: () -> Unit,
    onSave: (VetClinic) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    var name by remember(visible, editingClinic) { mutableStateOf(editingClinic?.name.orEmpty()) }
    var city by remember(visible, editingClinic, defaultCity) {
        mutableStateOf(editingClinic?.city ?: defaultCity)
    }
    var address by remember(visible, editingClinic) { mutableStateOf(editingClinic?.address.orEmpty()) }
    var phone by remember(visible, editingClinic) { mutableStateOf(editingClinic?.phone.orEmpty()) }
    var workingHours by remember(visible, editingClinic) { mutableStateOf(editingClinic?.workingHours.orEmpty()) }
    var is24Hours by remember(visible, editingClinic) { mutableStateOf(editingClinic?.is24Hours == true) }
    var selectedSpecs by remember(visible, editingClinic) {
        mutableStateOf(editingClinic?.specializations.orEmpty())
    }
    var note by remember(visible, editingClinic) { mutableStateOf(editingClinic?.note.orEmpty()) }
    var extraExpanded by remember(visible, editingClinic) { mutableStateOf(false) }

    val extraCount = remember(workingHours, is24Hours, selectedSpecs, note) {
        listOf(workingHours.isNotBlank(), is24Hours, selectedSpecs.isNotEmpty(), note.isNotBlank()).count { it }
    }

    val canSave = name.isNotBlank() && city.isNotBlank()

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingClinic == null) "Новая клиника" else "Редактировать клинику",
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

            GlassInputField(
                value = name,
                onValueChange = { name = it },
                label = "Название *",
                placeholder = "Например, ВетКлиника Сотникова"
            )
            GlassInputField(
                value = city,
                onValueChange = { city = it },
                label = "Город *",
                placeholder = "Санкт-Петербург"
            )
            GlassInputField(
                value = address,
                onValueChange = { address = it },
                label = "Адрес",
                placeholder = "ул. Репищева, 13к1"
            )
            GlassInputField(
                value = phone,
                onValueChange = { phone = it },
                label = "Телефон",
                placeholder = "+7 (999) 000-00-00",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
            )

            CollapsibleGlassSection(
                title = "График, специализации и заметка",
                subtitle = "Часы работы, 24/7, профиль клиники",
                badgeText = if (extraCount > 0) "$extraCount" else null,
                expanded = extraExpanded,
                onToggle = {
                    haptics.tick()
                    extraExpanded = !extraExpanded
                }
            ) {
                GlassInputField(
                    value = workingHours,
                    onValueChange = { workingHours = it },
                    label = "Часы работы",
                    placeholder = "09:00–22:00 или 24/7"
                )

                GlassSwitchRow(
                    title = "Круглосуточно (24/7)",
                    subtitle = "Пометить как доступную в любое время",
                    checked = is24Hours,
                    onCheckedChange = { checked ->
                        is24Hours = checked
                        selectedSpecs = if (checked) {
                            selectedSpecs + ClinicSpecialization.EMERGENCY_24_7
                        } else {
                            selectedSpecs - ClinicSpecialization.EMERGENCY_24_7
                        }
                    }
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Специализации",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ClinicSpecialization.entries.forEach { spec ->
                            val selected = spec in selectedSpecs
                            SelectablePillChip(
                                label = spec.labelRu,
                                selected = selected,
                                onClick = {
                                    haptics.tick()
                                    selectedSpecs = if (selected) selectedSpecs - spec else selectedSpecs + spec
                                    if (spec == ClinicSpecialization.EMERGENCY_24_7) {
                                        is24Hours = !selected
                                    }
                                }
                            )
                        }
                    }
                }

                GlassInputField(
                    value = note,
                    onValueChange = { note = it },
                    label = "Заметка",
                    placeholder = "Парковка, вход со двора, рекомендуемые врачи",
                    singleLine = false,
                    maxLines = 4
                )
            }

            GlassPrimaryButton(
                text = "Сохранить клинику",
                enabled = canSave,
                onClick = {
                    haptics.confirm()
                    onSave(
                        VetClinic(
                            uuid = editingClinic?.uuid ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            city = city.trim(),
                            address = address.trim().takeIf { it.isNotEmpty() },
                            phone = phone.trim().takeIf { it.isNotEmpty() },
                            workingHours = workingHours.trim().takeIf { it.isNotEmpty() }
                                ?: if (is24Hours) "24/7" else null,
                            is24Hours = is24Hours,
                            specializations = selectedSpecs,
                            osmId = editingClinic?.osmId,
                            latitude = editingClinic?.latitude,
                            longitude = editingClinic?.longitude,
                            isFavorite = editingClinic?.isFavorite ?: false,
                            note = note.trim().takeIf { it.isNotEmpty() },
                            createdAt = editingClinic?.createdAt ?: 0L,
                            updatedAt = 0L
                        )
                    )
                }
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
