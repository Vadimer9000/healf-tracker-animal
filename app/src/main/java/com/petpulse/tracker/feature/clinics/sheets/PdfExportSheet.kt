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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.export.pdf.PdfReportPeriod
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.SelectablePillChip

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PdfExportSheet(
    visible: Boolean,
    pet: Pet?,
    isGenerating: Boolean,
    onDismiss: () -> Unit,
    onExport: (PdfReportPeriod) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    var selectedPeriod by remember(visible) { mutableStateOf(PdfReportPeriod.DAYS_30) }

    GlassBottomSheet(visible = visible && pet != null, onDismiss = onDismiss) {
        if (pet == null) return@GlassBottomSheet
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "PDF для врача",
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                }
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

            Text(
                text = "Сформирует компактный A4-анамнез для ${pet.name}: паспорт, аллергии, динамика веса и температуры, активные курсы, прививки, симптомы и визиты к врачам.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Период отчёта",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PdfReportPeriod.entries.forEach { period ->
                        SelectablePillChip(
                            label = period.labelRu,
                            selected = selectedPeriod == period,
                            onClick = {
                                haptics.tick()
                                selectedPeriod = period
                            }
                        )
                    }
                }
            }

            if (isGenerating) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        color = colors.primary,
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.4.dp
                    )
                }
            } else {
                GlassPrimaryButton(
                    text = "Сформировать и поделиться",
                    leadingIcon = Icons.Rounded.PictureAsPdf,
                    onClick = {
                        haptics.confirm()
                        onExport(selectedPeriod)
                    }
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
