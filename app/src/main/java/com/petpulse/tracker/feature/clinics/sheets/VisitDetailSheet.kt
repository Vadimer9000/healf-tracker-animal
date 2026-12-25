package com.petpulse.tracker.feature.clinics.sheets

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.domain.care.CareFormatting
import com.petpulse.tracker.core.domain.clinics.DoctorSuggestionHelper
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.model.VetVisit
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassDestructiveTextButton
import com.petpulse.tracker.core.ui.components.GlassIconButton
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.StickySheetFooter
import com.petpulse.tracker.core.ui.components.formatThousandsRu
import com.petpulse.tracker.feature.medcard.ChartAxisMath
import com.petpulse.tracker.feature.vitals.epochMillisToLocalDateTime
import com.petpulse.tracker.feature.vitals.formatShortDateRu
import com.petpulse.tracker.feature.vitals.formatTimeRu
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VisitDetailSheet(
    visible: Boolean,
    visit: VetVisit?,
    pet: Pet?,
    clinicsById: Map<String, VetClinic>,
    doctorsById: Map<String, VetDoctor>,
    linkedEpisode: TreatmentEpisode? = null,
    onDismiss: () -> Unit,
    onEditClick: (VetVisit) -> Unit,
    onDeleteClick: (VetVisit) -> Unit,
    onPhotoClick: (String) -> Unit,
    onOpenPdf: (String) -> Unit,
    onOpenEpisode: ((TreatmentEpisode) -> Unit)? = null
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val context = LocalContext.current

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible && visit != null, onDismiss = onDismiss) {
            val item = visit ?: return@GlassBottomSheet
            val dt = remember(item.visitedAt) { epochMillisToLocalDateTime(item.visitedAt) }
            val dateTimeLabel = remember(dt) { "${formatShortDateRu(dt.toLocalDate())}, ${formatTimeRu(dt.toLocalTime())}" }
            val clinicName = remember(item, clinicsById) {
                DoctorSuggestionHelper.resolveVisitClinicName(item, clinicsById)
            }
            val doctorInfo = remember(item, doctorsById) {
                DoctorSuggestionHelper.resolveVisitDoctor(item, doctorsById)
            }
            val doctorComment = remember(item.note, doctorInfo.extractedComment) {
                listOfNotNull(doctorInfo.extractedComment?.trim(), item.note?.trim())
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .joinToString("\n")
                    .takeIf { it.isNotEmpty() }
            }
            val photoAttachments = remember(item.attachmentPaths) {
                item.attachmentPaths.filterNot { it.endsWith(".pdf", ignoreCase = true) }
            }
            val pdfAttachments = remember(item.attachmentPaths) {
                item.attachmentPaths.filter { it.endsWith(".pdf", ignoreCase = true) }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 650.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(PetPulseRadii.Small))
                            .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalHospital,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = CareFormatting.withNbspUnits(item.reason),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = dateTimeLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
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
                    // Compact «Врач и клиника» block
                    val hasClinicOrDoctor = clinicName != null ||
                        doctorInfo.fullName != null ||
                        doctorInfo.schedule != null ||
                        doctorInfo.phone != null ||
                        doctorComment != null
                    if (hasClinicOrDoctor) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.secondarySurface)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Врач и клиника",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            if (clinicName != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalHospital,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = clinicName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = colors.textPrimary
                                    )
                                }
                            }
                            if (doctorInfo.fullName != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = doctorInfo.fullName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                            if (doctorInfo.schedule != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = doctorInfo.schedule,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                            if (doctorInfo.phone != null) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.11f))
                                        .clickable {
                                            haptics.tick()
                                            runCatching {
                                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${doctorInfo.phone}"))
                                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                context.startActivity(intent)
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = "Позвонить",
                                        tint = colors.primary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = doctorInfo.phone,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = colors.primary
                                    )
                                }
                            }
                            if (doctorComment != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(PetPulseRadii.Small))
                                        .background(colors.canvas.copy(alpha = 0.65f))
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Комментарий врача",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                    Text(
                                        text = CareFormatting.withNbspUnits(doctorComment),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Key vitals / cost chips
                    val metaBadges = buildList {
                        if (item.weightGramsAtVisit != null && pet != null) {
                            add("Вес: ${WeightFormatter.formatFromGrams(item.weightGramsAtVisit, pet.weightUnit)}")
                        }
                        item.tempCelsiusAtVisit?.let { add("t: ${ChartAxisMath.formatClean(it, 1)}\u00A0°C") }
                        item.costAmount?.let { add("${formatThousandsRu(it)}\u00A0₽") }
                    }
                    if (metaBadges.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            metaBadges.forEach { badge ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(colors.secondarySurface)
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Linked treatment episode
                    if (linkedEpisode != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.16f else 0.10f))
                                .clickable(enabled = onOpenEpisode != null) {
                                    haptics.tick()
                                    onOpenEpisode?.invoke(linkedEpisode)
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Medication,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Привязанный курс лечения",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = linkedEpisode.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primary
                                )
                            }
                            if (onOpenEpisode != null) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Diagnosis & prescriptions
                    if (!item.diagnosis.isNullOrBlank() || !item.prescriptionSummary.isNullOrBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.secondarySurface)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!item.diagnosis.isNullOrBlank()) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "Диагноз",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                    Text(
                                        text = CareFormatting.withNbspUnits(item.diagnosis),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = colors.textPrimary
                                    )
                                }
                            }
                            if (!item.prescriptionSummary.isNullOrBlank()) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "Назначения",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                    Text(
                                        text = CareFormatting.withNbspUnits(item.prescriptionSummary),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Attachments (photos & PDFs)
                    if (photoAttachments.isNotEmpty() || pdfAttachments.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.secondarySurface)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Документы и фото",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            if (photoAttachments.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    photoAttachments.forEach { path ->
                                        val file = remember(path) { File(path) }
                                        if (file.exists()) {
                                            AsyncImage(
                                                model = file,
                                                contentDescription = "Фото приёма",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(84.dp)
                                                    .clip(RoundedCornerShape(PetPulseRadii.Small))
                                                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Small))
                                                    .clickable { onPhotoClick(path) }
                                            )
                                        }
                                    }
                                }
                            }
                            if (pdfAttachments.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    pdfAttachments.forEach { path ->
                                        val fileName = remember(path) { File(path).name.take(26) }
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                                .background(colors.canvas.copy(alpha = 0.7f))
                                                .clickable { onOpenPdf(path) }
                                                .padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PictureAsPdf,
                                                contentDescription = null,
                                                tint = colors.terracotta,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = fileName,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                color = colors.textPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GlassPrimaryButton(
                        text = "Редактировать",
                        leadingIcon = Icons.Rounded.Edit,
                        onClick = {
                            haptics.tick()
                            onEditClick(item)
                        }
                    )
                }

                StickySheetFooter {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        GlassDestructiveTextButton(
                            text = "Удалить приём",
                            icon = Icons.Rounded.DeleteOutline,
                            onClick = {
                                haptics.warning()
                                onDeleteClick(item)
                            }
                        )
                    }
                }
            }
        }
    }
}
