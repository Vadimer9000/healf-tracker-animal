package com.petpulse.tracker.feature.clinics

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.CachedCityClinic
import com.petpulse.tracker.core.model.VetClinic
import com.petpulse.tracker.core.model.VetDoctor
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.GlassToastState
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.feature.vitals.formatDateTimeCompactRu

enum class ClinicsSubTab(val labelRu: String) {
    MY_CLINICS("Мои клиники и врачи"),
    CITY_SEARCH("Поиск по городу")
}

fun LazyListScope.clinicsTabItems(
    state: ClinicsUiState,
    subTab: ClinicsSubTab,
    onSubTabChange: (ClinicsSubTab) -> Unit,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    only24Hours: Boolean,
    onToggleOnly24Hours: () -> Unit,
    onOpenCityPicker: () -> Unit,
    onLoadOsmClinics: (forceRefresh: Boolean) -> Unit,
    onAddClinicClick: () -> Unit,
    onEditClinicClick: (VetClinic) -> Unit,
    onToggleFavoriteClinic: (VetClinic) -> Unit,
    onDeleteClinic: (VetClinic) -> Unit,
    onAddDoctorClick: (clinicUuid: String?) -> Unit,
    onEditDoctorClick: (VetDoctor) -> Unit,
    onDeleteDoctor: (VetDoctor) -> Unit,
    onSaveOsmClinic: (CachedCityClinic) -> Unit,
    toastState: GlassToastState
) {
    // Sub-tab toggle
    item(key = "clinics_subtab_toggle") {
        val colors = PetPulseTheme.colors
        val haptics = currentAppHaptics()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                .background(colors.secondarySurface)
                .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ClinicsSubTab.entries.forEach { tab ->
                val selected = subTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(if (selected) colors.primary else colors.canvas.copy(alpha = 0f))
                        .clickable {
                            haptics.tick()
                            onSubTabChange(tab)
                        }
                        .padding(vertical = 8.dp, horizontal = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.labelRu,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) colors.onPrimary else colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (subTab == ClinicsSubTab.MY_CLINICS) {
        item(key = "my_clinics_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassPrimaryButton(
                    text = "+ Клиника",
                    onClick = onAddClinicClick,
                    modifier = Modifier.weight(1f)
                )
                GlassSecondaryButton(
                    text = "+ Врач",
                    onClick = { onAddDoctorClick(null) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (state.clinics.isEmpty() && state.doctors.isEmpty()) {
            item(key = "clinics_empty") {
                val colors = PetPulseTheme.colors
                GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = PetPulseRadii.Card) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.secondarySurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.LocalHospital, contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
                        }
                        Text("Список клиник пуст", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            text = "Добавьте клинику вручную или найдите ближайшие ветклиники во вкладке «Поиск по городу».",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        items(state.clinics, key = { "clinic_${it.uuid}" }) { clinic ->
            ClinicCard(
                clinic = clinic,
                doctors = state.doctorsForClinic(clinic.uuid),
                onToggleFavorite = { onToggleFavoriteClinic(clinic) },
                onEdit = { onEditClinicClick(clinic) },
                onDelete = { onDeleteClinic(clinic) },
                onAddDoctor = { onAddDoctorClick(clinic.uuid) },
                onEditDoctor = onEditDoctorClick,
                onDeleteDoctor = onDeleteDoctor,
                toastState = toastState
            )
        }

        val unassigned = state.unassignedDoctors
        if (unassigned.isNotEmpty()) {
            item(key = "unassigned_doctors_header") {
                Text(
                    text = "Врачи без привязки к клинике",
                    style = MaterialTheme.typography.titleMedium,
                    color = PetPulseTheme.colors.textPrimary
                )
            }
            items(unassigned, key = { "doc_${it.uuid}" }) { doctor ->
                GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = PetPulseRadii.Card) {
                    DoctorRow(
                        doctor = doctor,
                        onEdit = { onEditDoctorClick(doctor) },
                        onDelete = { onDeleteDoctor(doctor) },
                        toastState = toastState,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    } else {
        // CITY_SEARCH sub-tab (OpenStreetMap / Overpass)
        item(key = "osm_city_bar") {
            val colors = PetPulseTheme.colors
            val haptics = currentAppHaptics()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(PetPulseRadii.Medium))
                            .background(colors.secondarySurface)
                            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                            .clickable {
                                haptics.tick()
                                onOpenCityPicker()
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.LocationCity, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = state.selectedCity.ifBlank { "Выбрать город" },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (state.selectedCity.isBlank()) colors.textSecondary else colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    GlassPrimaryButton(
                        text = if (state.osmState.clinics.isEmpty()) "Загрузить" else "Обновить",
                        leadingIcon = Icons.Rounded.Refresh,
                        enabled = state.selectedCity.isNotBlank() && !state.osmState.isLoading,
                        onClick = { onLoadOsmClinics(true) },
                        modifier = Modifier.weight(0.85f)
                    )
                }

                if (state.osmState.clinics.isNotEmpty()) {
                    GlassInputField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        label = "Поиск по названию или адресу",
                        placeholder = "Например, круглосуточная или улица..."
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SelectablePillChip(
                            label = "Только 24/7",
                            selected = only24Hours,
                            onClick = {
                                haptics.tick()
                                onToggleOnly24Hours()
                            }
                        )
                        val sourceLabel = when {
                            state.osmState.offlineFallback -> "Из локального кэша (офлайн)"
                            state.osmState.fromCache -> "Из локального кэша"
                            else -> "OpenStreetMap"
                        }
                        Text(
                            text = sourceLabel + (state.osmState.fetchedAt?.let { " · ${formatDateTimeCompactRu(it)}" }.orEmpty()),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.osmState.offlineFallback) colors.honeyText else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (state.osmState.isLoading) {
            item(key = "osm_loading") {
                val colors = PetPulseTheme.colors
                GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = PetPulseRadii.Card) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = colors.primary,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.4.dp
                        )
                        Spacer(modifier = Modifier.size(12.dp))
                        Text(
                            text = "Загружаем клиники через OpenStreetMap…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        } else if (!state.osmState.errorMessage.isNullOrBlank()) {
            item(key = "osm_error") {
                val colors = PetPulseTheme.colors
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = PetPulseRadii.Card,
                    borderColor = colors.terracotta.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = state.osmState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.terracotta,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        val filteredOsm = state.osmState.clinics.filter { clinic ->
            val match24 = !only24Hours || clinic.is24Hours
            val q = searchQuery.trim()
            val matchQuery = q.isEmpty() ||
                clinic.name.contains(q, ignoreCase = true) ||
                clinic.address?.contains(q, ignoreCase = true) == true
            match24 && matchQuery
        }

        if (!state.osmState.isLoading && state.osmState.errorMessage == null && filteredOsm.isEmpty()) {
            item(key = "osm_empty") {
                val colors = PetPulseTheme.colors
                GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = PetPulseRadii.Card) {
                    Text(
                        text = if (state.osmState.clinics.isEmpty()) {
                            "Нажмите «Загрузить», чтобы подтянуть список ветклиник OpenStreetMap для выбранного города."
                        } else {
                            "По текущему фильтру клиники не найдены."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(filteredOsm, key = { "osm_${it.osmId}" }) { clinic ->
                OsmClinicCard(
                    clinic = clinic,
                    isSaved = clinic.osmId in state.savedOsmIds,
                    onSaveToMine = { onSaveOsmClinic(clinic) },
                    toastState = toastState
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClinicCard(
    clinic: VetClinic,
    doctors: List<VetDoctor>,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddDoctor: () -> Unit,
    onEditDoctor: (VetDoctor) -> Unit,
    onDeleteDoctor: (VetDoctor) -> Unit,
    toastState: GlassToastState
) {
    val colors = PetPulseTheme.colors
    val context = LocalContext.current
    val haptics = currentAppHaptics()

    GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = PetPulseRadii.Card) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = clinic.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Text(
                        text = listOfNotNull(clinic.city, clinic.address).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    if (!clinic.workingHours.isNullOrBlank()) {
                        Text(
                            text = clinic.workingHours,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (clinic.is24Hours) colors.primary else colors.textSecondary
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        imageVector = if (clinic.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Избранное",
                        tint = if (clinic.isFavorite) colors.honey else colors.textSecondary,
                        modifier = Modifier
                            .size(22.dp)
                            .clickable {
                                haptics.tick()
                                onToggleFavorite()
                            }
                    )
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Редактировать",
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(21.dp)
                            .clickable(onClick = onEdit)
                    )
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Удалить",
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(21.dp)
                            .clickable(onClick = onDelete)
                    )
                }
            }

            if (clinic.is24Hours || clinic.specializations.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (clinic.is24Hours && com.petpulse.tracker.core.model.ClinicSpecialization.EMERGENCY_24_7 !in clinic.specializations) {
                        TagBadge(label = "24/7", highlighted = true)
                    }
                    clinic.specializations.forEach { spec ->
                        TagBadge(
                            label = spec.labelRu,
                            highlighted = spec == com.petpulse.tracker.core.model.ClinicSpecialization.EMERGENCY_24_7
                        )
                    }
                }
            }

            // Quick call & map buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!clinic.phone.isNullOrBlank()) {
                    GlassSecondaryButton(
                        text = "Позвонить",
                        leadingIcon = Icons.Rounded.Phone,
                        tintColor = colors.primary,
                        onClick = { launchDial(context, clinic.phone, toastState) },
                        modifier = Modifier.weight(1f)
                    )
                }
                val hasMapData = (clinic.latitude != null && clinic.longitude != null) || !clinic.address.isNullOrBlank()
                if (hasMapData) {
                    GlassSecondaryButton(
                        text = "Карта",
                        leadingIcon = Icons.Rounded.Map,
                        onClick = {
                            launchGeoMap(
                                context = context,
                                lat = clinic.latitude,
                                lon = clinic.longitude,
                                label = clinic.name,
                                fallbackQuery = "${clinic.city} ${clinic.address ?: clinic.name}",
                                toastState = toastState
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (!clinic.note.isNullOrBlank()) {
                Text(
                    text = clinic.note,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }

            // Nested doctors list
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                    .background(colors.secondarySurface.copy(alpha = 0.72f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Врачи (${doctors.size})",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(colors.canvas.copy(alpha = 0.65f))
                            .clickable(onClick = onAddDoctor)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.primary, modifier = Modifier.size(14.dp))
                        Text("Врач", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.primary)
                    }
                }
                if (doctors.isEmpty()) {
                    Text(
                        text = "Пока нет привязанных врачей",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                } else {
                    doctors.forEach { doc ->
                        DoctorRow(
                            doctor = doc,
                            onEdit = { onEditDoctor(doc) },
                            onDelete = { onDeleteDoctor(doc) },
                            toastState = toastState
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DoctorRow(
    doctor: VetDoctor,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    toastState: GlassToastState,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val context = LocalContext.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(Icons.Rounded.Person, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = doctor.fullName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary
            )
            Text(
                text = listOfNotNull(doctor.specialization, doctor.phone).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
        }
        if (!doctor.phone.isNullOrBlank()) {
            Icon(
                imageVector = Icons.Rounded.Phone,
                contentDescription = "Позвонить врачу",
                tint = colors.primary,
                modifier = Modifier
                    .size(20.dp)
                    .clickable { launchDial(context, doctor.phone, toastState) }
            )
        }
        Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = "Редактировать",
            tint = colors.textSecondary,
            modifier = Modifier
                .size(19.dp)
                .clickable(onClick = onEdit)
        )
        Icon(
            imageVector = Icons.Rounded.DeleteOutline,
            contentDescription = "Удалить",
            tint = colors.textSecondary,
            modifier = Modifier
                .size(19.dp)
                .clickable(onClick = onDelete)
        )
    }
}

@Composable
private fun OsmClinicCard(
    clinic: CachedCityClinic,
    isSaved: Boolean,
    onSaveToMine: () -> Unit,
    toastState: GlassToastState
) {
    val colors = PetPulseTheme.colors
    val context = LocalContext.current

    GlassSurface(modifier = Modifier.fillMaxWidth(), cornerRadius = PetPulseRadii.Card) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = clinic.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    if (!clinic.address.isNullOrBlank()) {
                        Text(
                            text = clinic.address,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    if (!clinic.workingHours.isNullOrBlank()) {
                        Text(
                            text = clinic.workingHours,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (clinic.is24Hours) colors.primary else colors.textSecondary
                        )
                    }
                }
                if (clinic.is24Hours) {
                    TagBadge(label = "24/7", highlighted = true)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!clinic.phone.isNullOrBlank()) {
                    GlassSecondaryButton(
                        text = "Звонок",
                        leadingIcon = Icons.Rounded.Phone,
                        onClick = { launchDial(context, clinic.phone, toastState) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (clinic.latitude != null && clinic.longitude != null) {
                    GlassSecondaryButton(
                        text = "Карта",
                        leadingIcon = Icons.Rounded.Map,
                        onClick = {
                            launchGeoMap(
                                context = context,
                                lat = clinic.latitude,
                                lon = clinic.longitude,
                                label = clinic.name,
                                fallbackQuery = clinic.address ?: clinic.name,
                                toastState = toastState
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (isSaved) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                        .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.12f))
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = "Уже в моих клиниках",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primary
                    )
                }
            } else {
                GlassPrimaryButton(
                    text = "В мои клиники",
                    leadingIcon = Icons.Rounded.BookmarkAdd,
                    onClick = onSaveToMine
                )
            }
        }
    }
}

@Composable
private fun TagBadge(label: String, highlighted: Boolean = false) {
    val colors = PetPulseTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(
                if (highlighted) colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f)
                else colors.secondarySurface
            )
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (highlighted) colors.primary else colors.textSecondary,
            maxLines = 1
        )
    }
}

private fun launchDial(context: Context, phone: String, toastState: GlassToastState) {
    runCatching {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phone.trim()}"))
        context.startActivity(intent)
    }.onFailure {
        toastState.show("Не удалось открыть набор номера")
    }
}

private fun launchGeoMap(
    context: Context,
    lat: Double?,
    lon: Double?,
    label: String,
    fallbackQuery: String,
    toastState: GlassToastState
) {
    val geoUri = if (lat != null && lon != null) {
        Uri.parse("geo:$lat,$lon?q=$lat,$lon(${Uri.encode(label)})")
    } else {
        Uri.parse("geo:0,0?q=${Uri.encode(fallbackQuery)}")
    }
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, geoUri)
        context.startActivity(intent)
    }.onFailure {
        toastState.show("Не найдено приложение карт")
    }
}
