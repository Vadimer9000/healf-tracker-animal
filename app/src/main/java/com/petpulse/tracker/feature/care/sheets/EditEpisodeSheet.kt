package com.petpulse.tracker.feature.care.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalHospital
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
import com.petpulse.tracker.core.domain.clinics.DoctorSuggestionHelper
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.feature.vitals.epochMillisToLocalDateTime
import com.petpulse.tracker.feature.vitals.formatShortDateRu

@Composable
fun EditEpisodeSheet(
    visible: Boolean,
    episode: TreatmentEpisode?,
    onDismiss: () -> Unit,
    onSave: (TreatmentEpisode) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    var title by remember(visible, episode?.uuid) { mutableStateOf(episode?.title.orEmpty()) }
    var diagnosisNote by remember(visible, episode?.uuid) { mutableStateOf(episode?.diagnosisNote.orEmpty()) }

    GlassBottomSheet(visible = visible && episode != null, onDismiss = onDismiss) {
        val ep = episode ?: return@GlassBottomSheet
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Редактировать эпизод",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Закрыть",
                    onClick = onDismiss
                )
            }

            GlassInputField(
                value = title,
                onValueChange = { title = it },
                label = "Название эпизода *",
                placeholder = "Например: Гастроэнтерит"
            )

            GlassInputField(
                value = diagnosisNote,
                onValueChange = { diagnosisNote = it },
                label = "Примечание / диагноз",
                placeholder = "Необязательное описание",
                singleLine = false,
                maxLines = 4
            )

            GlassPrimaryButton(
                text = "Сохранить",
                enabled = title.isNotBlank(),
                onClick = {
                    haptics.confirm()
                    onSave(
                        ep.copy(
                            title = title.trim(),
                            diagnosisNote = diagnosisNote.trim().takeIf { it.isNotEmpty() }
                        )
                    )
                }
            )
        }
    }
}

@Composable
fun LinkVisitToEpisodeSheet(
    visible: Boolean,
    episode: TreatmentEpisode?,
    visits: List<VetVisit>,
    clinicsById: Map<String, VetClinic>,
    onDismiss: () -> Unit,
    onToggleLink: (VetVisit, Boolean) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    GlassBottomSheet(visible = visible && episode != null, onDismiss = onDismiss) {
        val ep = episode ?: return@GlassBottomSheet
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Привязать приём",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = ep.title,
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

            if (visits.isEmpty()) {
                Text(
                    text = "У питомца пока нет записей о приёмах.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    visits.forEach { visit ->
                        val isLinked = visit.episodeUuid == ep.uuid
                        val clinicName = DoctorSuggestionHelper.resolveVisitClinicName(visit, clinicsById)
                        val dateText = formatShortDateRu(epochMillisToLocalDateTime(visit.visitedAt).toLocalDate())
                        val meta = listOfNotNull(dateText, clinicName).joinToString(" · ")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(
                                    if (isLinked) colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.11f)
                                    else colors.secondarySurface
                                )
                                .clickable {
                                    haptics.tick()
                                    onToggleLink(visit, !isLinked)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (isLinked) Icons.Rounded.CheckCircle else Icons.Rounded.LocalHospital,
                                contentDescription = null,
                                tint = if (isLinked) colors.primary else colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = visit.reason,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary,
                                    maxLines = 2
                                )
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
