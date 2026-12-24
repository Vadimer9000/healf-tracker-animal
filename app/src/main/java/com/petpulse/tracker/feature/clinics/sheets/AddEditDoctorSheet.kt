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
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import java.util.UUID

private val QuickDoctorSpecializations = listOf(
    "Терапевт",
    "Ратолог",
    "Орнитолог",
    "Хирург",
    "Дерматолог",
    "Кардиолог"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditDoctorSheet(
    visible: Boolean,
    editingDoctor: VetDoctor?,
    preselectedClinicUuid: String?,
    clinics: List<VetClinic>,
    onDismiss: () -> Unit,
    onSave: (VetDoctor) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    var fullName by remember(visible, editingDoctor) { mutableStateOf(editingDoctor?.fullName.orEmpty()) }
    var specialization by remember(visible, editingDoctor) {
        mutableStateOf(editingDoctor?.specialization ?: "Терапевт")
    }
    var selectedClinicUuid by remember(visible, editingDoctor, preselectedClinicUuid) {
        mutableStateOf(editingDoctor?.clinicUuid ?: preselectedClinicUuid)
    }
    var phone by remember(visible, editingDoctor) { mutableStateOf(editingDoctor?.phone.orEmpty()) }
    var note by remember(visible, editingDoctor) { mutableStateOf(editingDoctor?.note.orEmpty()) }

    val canSave = fullName.isNotBlank() && specialization.isNotBlank()

    GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 540.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingDoctor == null) "Новый врач" else "Редактировать врача",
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
                value = fullName,
                onValueChange = { fullName = it },
                label = "ФИО врача *",
                placeholder = "Например, Иванова Мария Сергеевна"
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Специализация",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickDoctorSpecializations.forEach { spec ->
                        SelectablePillChip(
                            label = spec,
                            selected = specialization.equals(spec, ignoreCase = true),
                            onClick = {
                                haptics.tick()
                                specialization = spec
                            }
                        )
                    }
                }
                GlassInputField(
                    value = specialization,
                    onValueChange = { specialization = it },
                    label = "Свой вариант",
                    placeholder = "Офтальмолог, невролог..."
                )
            }

            if (clinics.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Клиника",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SelectablePillChip(
                            label = "Без привязки",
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

            GlassInputField(
                value = phone,
                onValueChange = { phone = it },
                label = "Телефон / контакт",
                placeholder = "+7 (999) 000-00-00",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
            )

            GlassInputField(
                value = note,
                onValueChange = { note = it },
                label = "Заметка",
                placeholder = "График приёма, опыт с грызунами/птицами",
                singleLine = false,
                maxLines = 4
            )

            GlassPrimaryButton(
                text = "Сохранить врача",
                enabled = canSave,
                onClick = {
                    haptics.confirm()
                    onSave(
                        VetDoctor(
                            uuid = editingDoctor?.uuid ?: UUID.randomUUID().toString(),
                            clinicUuid = selectedClinicUuid,
                            fullName = fullName.trim(),
                            specialization = specialization.trim(),
                            phone = phone.trim().takeIf { it.isNotEmpty() },
                            note = note.trim().takeIf { it.isNotEmpty() },
                            createdAt = editingDoctor?.createdAt ?: 0L,
                            updatedAt = 0L
                        )
                    )
                }
            )
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
