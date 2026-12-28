package com.petpulse.tracker.feature.pet.wizard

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.CustomMetricDefinition
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetAgeFormatter
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PetModuleGroup
import com.petpulse.tracker.core.model.PetSex
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightUnit
import com.petpulse.tracker.core.preferences.PremiumPolicy
import com.petpulse.tracker.core.ui.components.CollapsibleGlassSection
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.GlassSwitchRow
import com.petpulse.tracker.core.ui.components.PrecisionRulerPicker
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.core.ui.components.StickySheetFooter
import com.petpulse.tracker.core.ui.components.moduleIcon
import com.petpulse.tracker.core.ui.components.speciesIconRes
import com.petpulse.tracker.feature.main.PetDraft
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private enum class BirthInputMode(val labelRu: String) {
    DATE("Точная дата"),
    AGE("По возрасту")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditPetSheet(
    visible: Boolean,
    editingPet: Pet?,
    nextAccentIndex: Int,
    customMetrics: List<CustomMetricDefinition> = emptyList(),
    initialExpandModules: Boolean = false,
    isPremium: Boolean = true,
    onPremiumLocked: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (draft: PetDraft, newPhotoUri: Uri?) -> Unit,
    onArchiveClick: ((Pet) -> Unit)? = null,
    onDeleteClick: ((Pet) -> Unit)? = null,
    onAddCustomMetric: ((Pet) -> Unit)? = null,
    onEditCustomMetric: ((Pet, CustomMetricDefinition) -> Unit)? = null,
    onToggleCustomMetricEnabled: ((CustomMetricDefinition, Boolean) -> Unit)? = null
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val isEditing = editingPet != null
    val today = remember { LocalDate.now() }

    val sessionKey = "${editingPet?.uuid ?: "new"}_$visible"
    val initialSpecies = editingPet?.species ?: PetSpecies.CAT
    val initialPreset = remember(initialSpecies) { SpeciesPresets.forSpecies(initialSpecies) }
    val initialUnit = editingPet?.weightUnit ?: initialPreset.defaultWeightUnit
    val initialWeightConfig = initialPreset.weightConfigFor(initialUnit)
    val initialAccent = editingPet?.accentColorIndex ?: (nextAccentIndex % colors.petAccents.size)
    val initialModules = editingPet?.enabledModules ?: initialPreset.defaultModules
    val initialTempMin = editingPet?.customTempMin ?: initialPreset.tempNormalMin
    val initialTempMax = editingPet?.customTempMax ?: initialPreset.tempNormalMax
    val initialHasCustomTemp = editingPet?.customTempMin != null || editingPet?.customTempMax != null
    val initialWeightDrop = editingPet?.customWeightDropPercent ?: initialPreset.weightDropAlertPercent
    val initialHasCustomWeightDrop = editingPet?.customWeightDropPercent != null
    val initialTargetMinText = remember(sessionKey) {
        editingPet?.targetWeightMinGrams?.let { g ->
            val v = WeightFormatter.fromGrams(g, initialUnit)
            if (initialUnit == WeightUnit.GRAMS) String.format(Locale.US, "%.0f", v)
            else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
        }.orEmpty()
    }
    val initialTargetMaxText = remember(sessionKey) {
        editingPet?.targetWeightMaxGrams?.let { g ->
            val v = WeightFormatter.fromGrams(g, initialUnit)
            if (initialUnit == WeightUnit.GRAMS) String.format(Locale.US, "%.0f", v)
            else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
        }.orEmpty()
    }

    val initialPeriod = remember(sessionKey, editingPet?.birthDateEpochDay) {
        editingPet?.birthDateEpochDay?.let {
            val bd = LocalDate.ofEpochDay(it)
            if (!bd.isAfter(today)) Period.between(bd, today) else null
        }
    }

    var species by remember(sessionKey) { mutableStateOf(initialSpecies) }
    var customSpeciesName by remember(sessionKey) { mutableStateOf(editingPet?.customSpeciesName.orEmpty()) }
    var name by remember(sessionKey) { mutableStateOf(editingPet?.name.orEmpty()) }
    var showNameError by remember(sessionKey) { mutableStateOf(false) }
    var showCustomSpeciesError by remember(sessionKey) { mutableStateOf(false) }
    var accentColorIndex by remember(sessionKey) { mutableIntStateOf(initialAccent) }

    var pickedPhotoUri by remember(sessionKey) { mutableStateOf<Uri?>(null) }
    var removeExistingPhoto by remember(sessionKey) { mutableStateOf(false) }

    var sex by remember(sessionKey) { mutableStateOf(editingPet?.sex ?: PetSex.UNKNOWN) }
    var isNeutered by remember(sessionKey) { mutableStateOf(editingPet?.isNeutered ?: false) }
    var breed by remember(sessionKey) { mutableStateOf(editingPet?.breed.orEmpty()) }

    var birthDateEpochDay by remember(sessionKey) { mutableStateOf(editingPet?.birthDateEpochDay) }
    var isBirthDateApproximate by remember(sessionKey) {
        mutableStateOf(editingPet?.isBirthDateApproximate ?: false)
    }
    var birthInputMode by remember(sessionKey) {
        mutableStateOf(
            if (editingPet?.isBirthDateApproximate == true) BirthInputMode.AGE else BirthInputMode.DATE
        )
    }
    var ageYearsText by remember(sessionKey) {
        mutableStateOf(initialPeriod?.years?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var ageMonthsText by remember(sessionKey) {
        mutableStateOf(initialPeriod?.months?.takeIf { it > 0 }?.toString().orEmpty())
    }

    // Only editable during creation; editing keeps existing weight untouched until user logs a measurement
    var weightUnit by remember(sessionKey) { mutableStateOf(initialUnit) }
    var hasStartWeight by remember(sessionKey) { mutableStateOf(false) }
    var startWeight by remember(sessionKey) { mutableFloatStateOf(initialWeightConfig.defaultValue) }

    var microchipNumber by remember(sessionKey) { mutableStateOf(editingPet?.microchipNumber.orEmpty()) }
    var bloodType by remember(sessionKey) { mutableStateOf(editingPet?.bloodType.orEmpty()) }
    var allergies by remember(sessionKey) { mutableStateOf(editingPet?.allergies.orEmpty()) }
    var chronicConditions by remember(sessionKey) { mutableStateOf(editingPet?.chronicConditions.orEmpty()) }
    var vetNotes by remember(sessionKey) { mutableStateOf(editingPet?.vetNotes.orEmpty()) }

    var customTempMin by remember(sessionKey) { mutableFloatStateOf(initialTempMin) }
    var customTempMax by remember(sessionKey) { mutableFloatStateOf(initialTempMax) }
    var hasCustomTempNorm by remember(sessionKey) { mutableStateOf(initialHasCustomTemp) }
    var customWeightDropPercent by remember(sessionKey) { mutableFloatStateOf(initialWeightDrop) }
    var hasCustomWeightDrop by remember(sessionKey) { mutableStateOf(initialHasCustomWeightDrop) }
    var targetWeightMinText by remember(sessionKey) { mutableStateOf(initialTargetMinText) }
    var targetWeightMaxText by remember(sessionKey) { mutableStateOf(initialTargetMaxText) }
    var showWeightRangeError by remember(sessionKey) { mutableStateOf(false) }
    var enabledModules by remember(sessionKey) { mutableStateOf(initialModules) }

    var passportExpanded by remember(sessionKey) { mutableStateOf(false) }
    var advancedExpanded by remember(sessionKey, initialExpandModules) {
        mutableStateOf(initialSpecies == PetSpecies.CUSTOM || initialExpandModules)
    }
    var otherSpeciesModulesExpanded by remember(sessionKey) { mutableStateOf(false) }
    var showCalendarSheet by remember(sessionKey) { mutableStateOf(false) }
    var showDiscardConfirm by remember(sessionKey) { mutableStateOf(false) }

    val passportFilledCount = remember(microchipNumber, bloodType, allergies, chronicConditions, vetNotes) {
        listOf(microchipNumber, bloodType, allergies, chronicConditions, vetNotes).count { it.isNotBlank() }
    }

    val isDirty = remember(
        editingPet, name, species, customSpeciesName, accentColorIndex,
        pickedPhotoUri, removeExistingPhoto, sex, isNeutered, breed,
        birthDateEpochDay, isBirthDateApproximate, weightUnit, hasStartWeight,
        microchipNumber, bloodType, allergies, chronicConditions, vetNotes,
        customTempMin, customTempMax, hasCustomTempNorm, customWeightDropPercent, hasCustomWeightDrop,
        targetWeightMinText, targetWeightMaxText, enabledModules
    ) {
        if (editingPet == null) {
            name.isNotBlank() ||
                species != PetSpecies.CAT ||
                customSpeciesName.isNotBlank() ||
                pickedPhotoUri != null ||
                sex != PetSex.UNKNOWN ||
                isNeutered ||
                breed.isNotBlank() ||
                birthDateEpochDay != null ||
                hasStartWeight ||
                passportFilledCount > 0 ||
                enabledModules != initialModules
        } else {
            name.trim() != editingPet.name ||
                species != editingPet.species ||
                customSpeciesName.trim() != editingPet.customSpeciesName.orEmpty() ||
                accentColorIndex != editingPet.accentColorIndex ||
                pickedPhotoUri != null ||
                removeExistingPhoto ||
                sex != editingPet.sex ||
                isNeutered != editingPet.isNeutered ||
                breed.trim() != editingPet.breed.orEmpty() ||
                birthDateEpochDay != editingPet.birthDateEpochDay ||
                isBirthDateApproximate != editingPet.isBirthDateApproximate ||
                weightUnit != editingPet.weightUnit ||
                microchipNumber.trim() != editingPet.microchipNumber.orEmpty() ||
                bloodType.trim() != editingPet.bloodType.orEmpty() ||
                allergies.trim() != editingPet.allergies.orEmpty() ||
                chronicConditions.trim() != editingPet.chronicConditions.orEmpty() ||
                vetNotes.trim() != editingPet.vetNotes.orEmpty() ||
                customTempMin != initialTempMin ||
                customTempMax != initialTempMax ||
                hasCustomTempNorm != initialHasCustomTemp ||
                customWeightDropPercent != initialWeightDrop ||
                hasCustomWeightDrop != initialHasCustomWeightDrop ||
                targetWeightMinText.trim() != initialTargetMinText ||
                targetWeightMaxText.trim() != initialTargetMaxText ||
                enabledModules != editingPet.enabledModules
        }
    }

    val requestDismiss: () -> Unit = {
        if (isDirty) {
            haptics.warning()
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
            removeExistingPhoto = false
            haptics.confirm()
        }
    }

    val currentPreset = remember(species) { SpeciesPresets.forSpecies(species) }
    val weightConfig = remember(currentPreset, weightUnit) {
        currentPreset.weightConfigFor(weightUnit)
    }
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("ru"))
    }

    val applySpeciesSelection: (PetSpecies) -> Unit = { newSpecies ->
        if (newSpecies != species) {
            species = newSpecies
            val newPreset = SpeciesPresets.forSpecies(newSpecies)
            if (!isEditing) {
                weightUnit = newPreset.defaultWeightUnit
                startWeight = newPreset.defaultWeight
                enabledModules = newPreset.defaultModules
                if (!hasCustomTempNorm) {
                    customTempMin = newPreset.tempNormalMin
                    customTempMax = newPreset.tempNormalMax
                }
                if (!hasCustomWeightDrop) {
                    customWeightDropPercent = newPreset.weightDropAlertPercent
                }
            } else {
                val cfg = newPreset.weightConfigFor(weightUnit)
                startWeight = startWeight.coerceIn(cfg.min, cfg.max)
                if (!hasCustomTempNorm) {
                    customTempMin = newPreset.tempNormalMin
                    customTempMax = newPreset.tempNormalMax
                }
                if (!hasCustomWeightDrop) {
                    customWeightDropPercent = newPreset.weightDropAlertPercent
                }
            }
            if (newSpecies == PetSpecies.CUSTOM) {
                advancedExpanded = true
            }
            haptics.tick()
        }
    }

    val applyAgeInput: (String, String) -> Unit = { yRaw, mRaw ->
        val years = yRaw.trim().toIntOrNull()?.coerceIn(0, 50)
        val months = mRaw.trim().toIntOrNull()?.coerceIn(0, 11)
        if ((years == null || years == 0) && (months == null || months == 0)) {
            birthDateEpochDay = null
            isBirthDateApproximate = false
        } else {
            val estimated = PetAgeFormatter.estimateBirthDate(
                years = years ?: 0,
                months = months ?: 0,
                today = today
            )
            birthDateEpochDay = estimated.toEpochDay()
            isBirthDateApproximate = true
        }
    }

    val submitPet: () -> Unit = submitPet@{
        if (name.trim().isEmpty()) {
            showNameError = true
            haptics.warning()
            scope.launch { scrollState.animateScrollTo(0) }
            return@submitPet
        }
        if (species == PetSpecies.CUSTOM && customSpeciesName.trim().isEmpty()) {
            showCustomSpeciesError = true
            haptics.warning()
            scope.launch { scrollState.animateScrollTo(0) }
            return@submitPet
        }
        val parsedMinInUnit = targetWeightMinText.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toFloatOrNull()
        val parsedMaxInUnit = targetWeightMaxText.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toFloatOrNull()
        val minBad = targetWeightMinText.isNotBlank() && (parsedMinInUnit == null || parsedMinInUnit <= 0f || !parsedMinInUnit.isFinite())
        val maxBad = targetWeightMaxText.isNotBlank() && (parsedMaxInUnit == null || parsedMaxInUnit <= 0f || !parsedMaxInUnit.isFinite())
        val boundsInverted = parsedMinInUnit != null && parsedMaxInUnit != null && parsedMinInUnit > parsedMaxInUnit
        if (minBad || maxBad || boundsInverted) {
            showWeightRangeError = true
            advancedExpanded = true
            haptics.warning()
            return@submitPet
        }
        val targetMinGrams = parsedMinInUnit?.let { WeightFormatter.toGrams(it, weightUnit) }
        val targetMaxGrams = parsedMaxInUnit?.let { WeightFormatter.toGrams(it, weightUnit) }

        val draft = PetDraft(
            existingPet = editingPet,
            name = name.trim(),
            species = species,
            customSpeciesName = customSpeciesName.trim().takeIf { species == PetSpecies.CUSTOM && it.isNotEmpty() },
            breed = breed.trim().takeIf { it.isNotEmpty() },
            sex = sex,
            isNeutered = isNeutered,
            birthDateEpochDay = birthDateEpochDay,
            isBirthDateApproximate = birthDateEpochDay != null && isBirthDateApproximate,
            accentColorIndex = accentColorIndex,
            microchipNumber = microchipNumber.trim().takeIf { it.isNotEmpty() },
            bloodType = bloodType.trim().takeIf { it.isNotEmpty() },
            allergies = allergies.trim().takeIf { it.isNotEmpty() },
            chronicConditions = chronicConditions.trim().takeIf { it.isNotEmpty() },
            vetNotes = vetNotes.trim().takeIf { it.isNotEmpty() },
            weightUnit = weightUnit,
            startWeightInUnit = if (!isEditing && hasStartWeight) startWeight else null,
            customTempMin = if (hasCustomTempNorm || species == PetSpecies.CUSTOM) customTempMin else null,
            customTempMax = if (hasCustomTempNorm || species == PetSpecies.CUSTOM) customTempMax else null,
            customWeightDropPercent = if (hasCustomWeightDrop) customWeightDropPercent else null,
            targetWeightMinGrams = targetMinGrams,
            targetWeightMaxGrams = targetMaxGrams,
            enabledModules = enabledModules.ifEmpty { currentPreset.defaultModules },
            removeExistingPhoto = removeExistingPhoto
        )
        haptics.confirm()
        onSave(draft, pickedPhotoUri)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible, onDismiss = requestDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 650.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isEditing) "Редактирование" else "Новый питомец",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = if (isEditing) {
                                editingPet?.name.orEmpty()
                            } else {
                                "Достаточно клички и вида — остальное можно позже"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.secondarySurface)
                            .clickable(onClick = requestDismiss),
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

                Spacer(modifier = Modifier.height(12.dp))

                // Single scrollable form body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Photo picker row
                    val accent = colors.accentAt(accentColorIndex)
                    val context = LocalContext.current
                    val existingModel = remember(editingPet?.photoPath, removeExistingPhoto, context) {
                        if (removeExistingPhoto) null
                        else editingPet?.photoPath
                            ?.takeIf { it.isNotBlank() && !it.startsWith("petpulse-file://") }
                            ?.let(::File)
                            ?.takeIf { it.exists() && it.length() > 0L }
                            ?.let { f ->
                                val key = "${f.absolutePath}:${f.length()}:${f.lastModified()}"
                                ImageRequest.Builder(context)
                                    .data(f)
                                    .memoryCacheKey(key)
                                    .diskCacheKey(key)
                                    .crossfade(true)
                                    .build()
                            }
                    }
                    val imageModel: Any? = pickedPhotoUri ?: existingModel

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(accent.badgeBg)
                                .border(2.dp, accent.tint.copy(alpha = 0.65f), CircleShape)
                                .clickable {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (imageModel != null) {
                                AsyncImage(
                                    model = imageModel,
                                    contentDescription = "Фото питомца",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    painter = painterResource(id = speciesIconRes(species)),
                                    contentDescription = null,
                                    tint = accent.badgeText,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Фотография",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SelectablePillChip(
                                    label = if (imageModel != null) "Заменить" else "Выбрать фото",
                                    icon = Icons.Rounded.PhotoCamera,
                                    selected = true,
                                    showSelectedBorder = true,
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                )
                                if (imageModel != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(colors.secondarySurface)
                                            .border(1.dp, colors.glassBorder, CircleShape)
                                            .clickable {
                                                pickedPhotoUri = null
                                                removeExistingPhoto = true
                                                haptics.tick()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Убрать фото",
                                            tint = colors.terracotta,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Required name field
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        GlassInputField(
                            value = name,
                            onValueChange = {
                                name = it
                                if (showNameError && it.isNotBlank()) showNameError = false
                            },
                            label = "Кличка *",
                            placeholder = "Например, Бусинка",
                            isError = showNameError
                        )
                        if (showNameError) {
                            Text(
                                text = "Укажите кличку питомца",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.terracotta
                            )
                        }
                    }

                    // Species 2-column grid
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Вид питомца",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            maxItemsInEachRow = 2
                        ) {
                            PetSpecies.entries.forEach { sp ->
                                val selected = sp == species
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                        .background(
                                            if (selected) colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                                            else colors.secondarySurface
                                        )
                                        .border(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) colors.primary else colors.glassBorder,
                                            shape = RoundedCornerShape(PetPulseRadii.Medium)
                                        )
                                        .clickable { applySpeciesSelection(sp) }
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = speciesIconRes(sp)),
                                        contentDescription = null,
                                        tint = if (selected) colors.primary else colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = sp.labelRu,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (selected) colors.primary else colors.textPrimary,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (species == PetSpecies.CUSTOM) {
                        GlassInputField(
                            value = customSpeciesName,
                            onValueChange = {
                                customSpeciesName = it
                                if (showCustomSpeciesError && it.isNotBlank()) showCustomSpeciesError = false
                            },
                            label = "Название вида",
                            placeholder = "Например, Хомяк, Шиншилла, Хорёк",
                            isError = showCustomSpeciesError
                        )
                        if (showCustomSpeciesError) {
                            Text(
                                text = "Укажите название вида для питомца",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.terracotta
                            )
                        }
                    }

                    // 6 pastel accent color swatches
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Цвет карточки",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            colors.petAccents.forEach { swatch ->
                                val selected = accentColorIndex == swatch.index
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(swatch.tint)
                                        .then(
                                            if (selected) {
                                                Modifier.border(3.dp, colors.textPrimary, CircleShape)
                                            } else {
                                                Modifier.border(1.dp, colors.glassBorder, CircleShape)
                                            }
                                        )
                                        .clickable {
                                            accentColorIndex = swatch.index
                                            haptics.tick()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = swatch.labelRu,
                                            tint = colors.canvas,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Sex segmented chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Пол",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PetSex.entries.forEach { option ->
                                SelectablePillChip(
                                    label = option.labelRu,
                                    selected = sex == option,
                                    onClick = {
                                        sex = option
                                        haptics.tick()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    GlassSwitchRow(
                        title = "Стерилизован / Кастрирован",
                        checked = isNeutered,
                        onCheckedChange = {
                            isNeutered = it
                            haptics.tick()
                        }
                    )

                    GlassInputField(
                        value = breed,
                        onValueChange = { breed = it },
                        label = "Порода (необязательно)",
                        placeholder = "Например, Метис, Дамбо, Корги"
                    )

                    // Birth date / Age switcher
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Возраст / дата рождения",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(colors.secondarySurface)
                                .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                                .padding(3.dp)
                        ) {
                            BirthInputMode.entries.forEach { mode ->
                                val selected = birthInputMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                        .background(if (selected) colors.primary else colors.canvas.copy(alpha = 0f))
                                        .clickable {
                                            haptics.tick()
                                            birthInputMode = mode
                                            if (mode == BirthInputMode.AGE && birthDateEpochDay != null) {
                                                val bd = LocalDate.ofEpochDay(birthDateEpochDay!!)
                                                if (!bd.isAfter(today)) {
                                                    val p = Period.between(bd, today)
                                                    ageYearsText = p.years.takeIf { it > 0 }?.toString().orEmpty()
                                                    ageMonthsText = p.months.takeIf { it > 0 }?.toString().orEmpty()
                                                }
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.labelRu,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (selected) colors.onPrimary else colors.textSecondary
                                    )
                                }
                            }
                        }

                        if (birthInputMode == BirthInputMode.DATE) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                    .background(colors.secondarySurface)
                                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                                    .clickable {
                                        haptics.tick()
                                        showCalendarSheet = true
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = birthDateEpochDay?.let {
                                                LocalDate.ofEpochDay(it).format(dateFormatter)
                                            } ?: "Выбрать дату",
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            color = if (birthDateEpochDay != null) colors.textPrimary else colors.textSecondary
                                        )
                                        if (birthDateEpochDay != null) {
                                            Text(
                                                text = PetAgeFormatter.format(birthDateEpochDay, isBirthDateApproximate),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.primary
                                            )
                                        }
                                    }
                                }
                                if (birthDateEpochDay != null) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(colors.canvas.copy(alpha = 0.6f))
                                            .clickable {
                                                birthDateEpochDay = null
                                                isBirthDateApproximate = false
                                                ageYearsText = ""
                                                ageMonthsText = ""
                                                haptics.tick()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Очистить дату",
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            if (birthDateEpochDay != null) {
                                GlassSwitchRow(
                                    title = "Примерная дата",
                                    subtitle = "Возраст будет помечен знаком «~»",
                                    checked = isBirthDateApproximate,
                                    onCheckedChange = {
                                        isBirthDateApproximate = it
                                        haptics.tick()
                                    }
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlassInputField(
                                    value = ageYearsText,
                                    onValueChange = { raw ->
                                        val cleaned = raw.filter(Char::isDigit).take(2)
                                        ageYearsText = cleaned
                                        applyAgeInput(cleaned, ageMonthsText)
                                    },
                                    label = "Лет",
                                    placeholder = "12",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                                GlassInputField(
                                    value = ageMonthsText,
                                    onValueChange = { raw ->
                                        val cleaned = raw.filter(Char::isDigit).take(2)
                                        ageMonthsText = cleaned
                                        applyAgeInput(ageYearsText, cleaned)
                                    },
                                    label = "Месяцев",
                                    placeholder = "0–11",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (birthDateEpochDay != null) {
                                Text(
                                    text = "Ориентировочная дата: ${LocalDate.ofEpochDay(birthDateEpochDay!!).format(dateFormatter)} · ${PetAgeFormatter.format(birthDateEpochDay, true)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primary
                                )
                            } else {
                                Text(
                                    text = "Укажите возраст — дата рождения посчитается автоматически как примерная",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }

                    // Weight: optional on create, read-only reminder on edit
                    if (!isEditing) {
                        GlassSwitchRow(
                            title = "Указать текущий вес",
                            subtitle = if (hasStartWeight) {
                                "Сохранится как первый замер в истории"
                            } else {
                                "Можно добавить позже в замерах"
                            },
                            checked = hasStartWeight,
                            onCheckedChange = {
                                hasStartWeight = it
                                haptics.tick()
                            }
                        )
                        if (hasStartWeight) {
                            PrecisionRulerPicker(
                                label = "Вес (${weightConfig.unit.symbolRu}) · нажмите на число для ввода",
                                value = startWeight.coerceIn(weightConfig.min, weightConfig.max),
                                minValue = weightConfig.min,
                                maxValue = weightConfig.max,
                                step = weightConfig.step,
                                unit = weightConfig.unit.symbolRu,
                                normalRange = weightConfig.min..weightConfig.max,
                                decimals = if (weightConfig.unit == WeightUnit.GRAMS) 0 else if (weightConfig.step == 0.05f) 2 else 1,
                                showNormalBadge = false,
                                onValueChange = { startWeight = it }
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.secondarySurface.copy(alpha = 0.7f))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MonitorWeight,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Текущий вес: ${editingPet?.formattedLatestWeight ?: "не указан"}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Вес меняется только через замеры в профиле или медкарте",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }

                    // Collapsible section 1: Passport & health
                    CollapsibleGlassSection(
                        title = "Паспорт и здоровье",
                        subtitle = "Чип, группа крови, аллергии, заметки для врача",
                        badgeText = if (passportFilledCount > 0) "$passportFilledCount заполн." else null,
                        expanded = passportExpanded,
                        onToggle = {
                            haptics.tick()
                            passportExpanded = !passportExpanded
                        }
                    ) {
                        GlassInputField(
                            value = microchipNumber,
                            onValueChange = { microchipNumber = it },
                            label = "Номер чипа",
                            placeholder = "15 цифр или код (необязательно)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                        )
                        GlassInputField(
                            value = bloodType,
                            onValueChange = { bloodType = it },
                            label = "Группа крови",
                            placeholder = "Например, A, B, DEA 1.1+"
                        )
                        GlassInputField(
                            value = allergies,
                            onValueChange = { allergies = it },
                            label = "Аллергии и непереносимости",
                            placeholder = "Выделяются красным блоком для врача",
                            singleLine = false,
                            maxLines = 3
                        )
                        GlassInputField(
                            value = chronicConditions,
                            onValueChange = { chronicConditions = it },
                            label = "Хронические состояния",
                            placeholder = "Например, респираторный синдром, ХБП",
                            singleLine = false,
                            maxLines = 3
                        )
                        GlassInputField(
                            value = vetNotes,
                            onValueChange = { vetNotes = it },
                            label = "Заметки для ветеринара",
                            placeholder = "Особенности характера, диеты и т. п.",
                            singleLine = false,
                            maxLines = 3
                        )
                    }

                    // Collapsible section 2: Advanced (modules grouped + custom metrics + custom species norms)
                    val relevantModules = remember(species) { SpeciesPresets.relevantModulesFor(species) }
                    val otherSpeciesModules = remember(species) { SpeciesPresets.otherSpeciesModulesFor(species) }
                    val numericModules = remember(relevantModules) {
                        relevantModules.filter { it.group == PetModuleGroup.NUMERIC_METRICS }
                    }
                    val eventModules = remember(relevantModules) {
                        relevantModules.filter { it.group == PetModuleGroup.EVENTS_AND_SECTIONS }
                    }
                    val enabledCustomCount = remember(customMetrics) { customMetrics.count { it.isEnabled } }
                    val totalActiveModulesCount = enabledModules.size + enabledCustomCount
                    val activeOtherCount = remember(otherSpeciesModules, enabledModules) {
                        otherSpeciesModules.count { it in enabledModules }
                    }

                    val toggleModule: (PetModule) -> Unit = { module ->
                        if (!isPremium && module == PetModule.BREATHING_RR) {
                            onPremiumLocked(PremiumPolicy.MSG_BREATHING_PREMIUM)
                            haptics.warning()
                        } else {
                            val active = module in enabledModules
                            enabledModules = if (active) {
                                if (enabledModules.size > 1) enabledModules - module else enabledModules
                            } else {
                                enabledModules + module
                            }
                            haptics.tick()
                        }
                    }

                    CollapsibleGlassSection(
                        title = "Дополнительно",
                        subtitle = "Включено: $totalActiveModulesCount" +
                            if (species == PetSpecies.CUSTOM) " · нормы вида" else "",
                        badgeText = if (species == PetSpecies.CUSTOM) "Свой вид" else null,
                        expanded = advancedExpanded,
                        onToggle = {
                            haptics.tick()
                            advancedExpanded = !advancedExpanded
                        }
                    ) {
                        if (species == PetSpecies.CUSTOM) {
                            Text(
                                text = "Единицы веса для своего вида",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WeightUnit.entries.forEach { unit ->
                                    SelectablePillChip(
                                        label = unit.labelRu,
                                        selected = weightUnit == unit,
                                        showSelectedBorder = true,
                                        onClick = {
                                            if (weightUnit != unit) {
                                                weightUnit = unit
                                                startWeight = currentPreset.weightConfigFor(unit).defaultValue
                                                haptics.tick()
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        // Individual health norms (Premium)
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .alpha(if (isPremium) 1f else 0.52f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isPremium) "Норма температуры (°C)" else "Норма температуры (°C) · Premium",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textSecondary
                                )
                                if (isPremium && hasCustomTempNorm) {
                                    Text(
                                        text = "Сбросить (${String.format(Locale.US, "%.1f", currentPreset.tempNormalMin)}–${String.format(Locale.US, "%.1f", currentPreset.tempNormalMax)})",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                            .clickable {
                                                customTempMin = currentPreset.tempNormalMin
                                                customTempMax = currentPreset.tempNormalMax
                                                hasCustomTempNorm = false
                                                haptics.tick()
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TempBoundStepper(
                                    label = "Мин",
                                    value = customTempMin,
                                    onDecrement = {
                                        val next = (((customTempMin - 0.1f) * 10f).roundToInt() / 10f).coerceAtLeast(30f)
                                        customTempMin = next
                                        hasCustomTempNorm = true
                                        haptics.tick()
                                    },
                                    onIncrement = {
                                        val next = ((customTempMin + 0.1f) * 10f).roundToInt() / 10f
                                        if (next <= customTempMax) {
                                            customTempMin = next
                                            hasCustomTempNorm = true
                                            haptics.tick()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                TempBoundStepper(
                                    label = "Макс",
                                    value = customTempMax,
                                    onDecrement = {
                                        val next = ((customTempMax - 0.1f) * 10f).roundToInt() / 10f
                                        if (next >= customTempMin) {
                                            customTempMax = next
                                            hasCustomTempNorm = true
                                            haptics.tick()
                                        }
                                    },
                                    onIncrement = {
                                        val next = (((customTempMax + 0.1f) * 10f).roundToInt() / 10f).coerceAtMost(45f)
                                        customTempMax = next
                                        hasCustomTempNorm = true
                                        haptics.tick()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Порог тревоги снижения веса",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textSecondary
                                )
                                if (hasCustomWeightDrop) {
                                    Text(
                                        text = "Сбросить (${String.format(Locale.US, "%.0f", currentPreset.weightDropAlertPercent)}%)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                            .clickable {
                                                customWeightDropPercent = currentPreset.weightDropAlertPercent
                                                hasCustomWeightDrop = false
                                                haptics.tick()
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                    .background(colors.secondarySurface)
                                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(colors.canvas.copy(alpha = 0.7f))
                                        .clickable {
                                            customWeightDropPercent = (customWeightDropPercent - 1f).coerceAtLeast(2f)
                                            hasCustomWeightDrop = true
                                            haptics.tick()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Уменьшить порог", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "${String.format(Locale.US, "%.0f", customWeightDropPercent)}%",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = if (hasCustomWeightDrop) "Индивидуальный порог" else "По умолчанию для вида",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(colors.canvas.copy(alpha = 0.7f))
                                        .clickable {
                                            customWeightDropPercent = (customWeightDropPercent + 1f).coerceAtMost(30f)
                                            hasCustomWeightDrop = true
                                            haptics.tick()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Увеличить порог", tint = colors.textPrimary, modifier = Modifier.size(18.dp))
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Границы нормы веса (${weightUnit.symbolRu})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.textSecondary
                                )
                                if (targetWeightMinText.isNotBlank() || targetWeightMaxText.isNotBlank()) {
                                    Text(
                                        text = "Очистить",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = colors.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                            .clickable {
                                                targetWeightMinText = ""
                                                targetWeightMaxText = ""
                                                showWeightRangeError = false
                                                haptics.tick()
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GlassInputField(
                                    value = targetWeightMinText,
                                    onValueChange = {
                                        targetWeightMinText = it
                                        showWeightRangeError = false
                                    },
                                    label = "Нижний предел",
                                    placeholder = if (weightUnit == WeightUnit.GRAMS) "Напр. 350" else "Напр. 3.8",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    isError = showWeightRangeError,
                                    modifier = Modifier.weight(1f)
                                )
                                GlassInputField(
                                    value = targetWeightMaxText,
                                    onValueChange = {
                                        targetWeightMaxText = it
                                        showWeightRangeError = false
                                    },
                                    label = "Верхний предел",
                                    placeholder = if (weightUnit == WeightUnit.GRAMS) "Напр. 480" else "Напр. 5.2",
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    isError = showWeightRangeError,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(
                                text = if (showWeightRangeError) {
                                    "Укажите положительные числа, где минимум ≤ максимума."
                                } else {
                                    "Если вес при ручном вводе или через ИИ выйдет за пределы — придёт уведомление."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (showWeightRangeError) colors.terracotta else colors.textSecondary
                            )
                            }
                            if (!isPremium) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clickable {
                                            haptics.warning()
                                            onPremiumLocked(PremiumPolicy.MSG_CUSTOM_NORMS_PREMIUM)
                                        }
                                )
                            }
                        }

                        // Group 1: Numeric metrics (shown in Medcard -> Graphs)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Показатели для графиков",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Выводятся в «Медкарта → Графики» и «Таймлайн»",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                numericModules.forEach { module ->
                                    val active = module in enabledModules
                                    SelectablePillChip(
                                        label = module.shortLabelForSpecies(species),
                                        icon = moduleIcon(module),
                                        selected = active,
                                        showSelectedBorder = true,
                                        showCheckWhenSelected = true,
                                        onClick = { toggleModule(module) }
                                    )
                                }
                            }
                        }

                        // Group 2: User custom metrics (only for saved pets)
                        if (isEditing && editingPet != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.75.dp)
                                    .background(colors.glassBorder)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (customMetrics.isEmpty()) {
                                            "Свои показатели"
                                        } else {
                                            "Свои показатели (${customMetrics.size})"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textPrimary
                                    )
                                }

                                if (customMetrics.isEmpty()) {
                                    Text(
                                        text = "Добавьте свои метрики (вода, глюкоза, обхват) — они сразу появятся в «Графиках» и «Таймлайне».",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        customMetrics.forEach { metric ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                                    .background(
                                                        if (metric.isEnabled) {
                                                            colors.primary.copy(alpha = if (colors.isDark) 0.16f else 0.10f)
                                                        } else {
                                                            colors.canvas.copy(alpha = 0.55f)
                                                        }
                                                    )
                                                    .border(
                                                        width = 0.75.dp,
                                                        color = if (metric.isEnabled) {
                                                            colors.primary.copy(alpha = 0.45f)
                                                        } else {
                                                            colors.glassBorder
                                                        },
                                                        shape = RoundedCornerShape(PetPulseRadii.Medium)
                                                    )
                                                    .clickable {
                                                        haptics.tick()
                                                        onEditCustomMetric?.invoke(editingPet, metric)
                                                    }
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Tune,
                                                    contentDescription = null,
                                                    tint = if (metric.isEnabled) colors.primary else colors.textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = metric.name,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = if (metric.isEnabled) colors.textPrimary else colors.textSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val meta = buildString {
                                                        if (metric.unit.isNotBlank()) append(metric.unit)
                                                        metric.effectiveNormalRange?.let { r ->
                                                            if (isNotEmpty()) append(" · ")
                                                            append("норма ${metric.formatAxis(r.start)}–${metric.formatAxis(r.endInclusive)}")
                                                        }
                                                        if (!metric.isEnabled) {
                                                            if (isNotEmpty()) append(" · ")
                                                            append("скрыт")
                                                        }
                                                    }
                                                    if (meta.isNotEmpty()) {
                                                        Text(
                                                            text = meta,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = colors.textSecondary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                if (onToggleCustomMetricEnabled != null) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(30.dp)
                                                            .clip(CircleShape)
                                                            .background(colors.canvas.copy(alpha = 0.7f))
                                                            .clickable {
                                                                haptics.tick()
                                                                onToggleCustomMetricEnabled(metric, !metric.isEnabled)
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            imageVector = if (metric.isEnabled) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                                            contentDescription = if (metric.isEnabled) "Скрыть с графиков" else "Показать на графиках",
                                                            tint = if (metric.isEnabled) colors.primary else colors.textSecondary,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                                Icon(
                                                    imageVector = Icons.Rounded.Edit,
                                                    contentDescription = "Изменить показатель",
                                                    tint = colors.textSecondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (onAddCustomMetric != null) {
                                    GlassSecondaryButton(
                                        text = "Добавить показатель",
                                        leadingIcon = Icons.Rounded.Add,
                                        tintColor = colors.primary,
                                        height = 42.dp,
                                        onClick = {
                                            haptics.tick()
                                            onAddCustomMetric(editingPet)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        // Group 3: Events and care sections (species-relevant)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.75.dp)
                                .background(colors.glassBorder)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Разделы и события",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Отображаются в фильтрах «Таймлайна» и профильных разделах",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                eventModules.forEach { module ->
                                    val active = module in enabledModules
                                    SelectablePillChip(
                                        label = module.titleForSpecies(species),
                                        icon = moduleIcon(module),
                                        selected = active,
                                        showSelectedBorder = true,
                                        showCheckWhenSelected = true,
                                        onClick = { toggleModule(module) }
                                    )
                                }
                            }
                        }

                        // Collapsed group for other species modules
                        if (otherSpeciesModules.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                    .background(colors.canvas.copy(alpha = 0.45f))
                                    .border(0.75.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            haptics.tick()
                                            otherSpeciesModulesExpanded = !otherSpeciesModulesExpanded
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (activeOtherCount > 0) {
                                            "Модули других видов (вкл. $activeOtherCount)"
                                        } else {
                                            "Модули других видов"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary
                                    )
                                    Icon(
                                        imageVector = if (otherSpeciesModulesExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (otherSpeciesModulesExpanded) {
                                    FlowRow(
                                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        otherSpeciesModules.forEach { module ->
                                            val active = module in enabledModules
                                            SelectablePillChip(
                                                label = module.titleForSpecies(species),
                                                icon = moduleIcon(module),
                                                selected = active,
                                                showSelectedBorder = true,
                                                showCheckWhenSelected = true,
                                                onClick = { toggleModule(module) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Danger zone when editing (clearly separated from Save button)
                    if (isEditing && editingPet != null && (onArchiveClick != null || onDeleteClick != null)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.75.dp)
                                    .background(colors.glassBorder)
                            )
                            Text(
                                text = "Управление профилем",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (onArchiveClick != null) {
                                    GlassSecondaryButton(
                                        text = "В архив",
                                        leadingIcon = Icons.Rounded.Archive,
                                        onClick = {
                                            haptics.tick()
                                            onDismiss()
                                            onArchiveClick(editingPet)
                                        },
                                        height = 46.dp,
                                        horizontalPadding = 12.dp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (onDeleteClick != null) {
                                    GlassSecondaryButton(
                                        text = "Удалить",
                                        leadingIcon = Icons.Rounded.Delete,
                                        tintColor = colors.terracotta,
                                        onClick = {
                                            haptics.warning()
                                            onDismiss()
                                            onDeleteClick(editingPet)
                                        },
                                        height = 46.dp,
                                        horizontalPadding = 12.dp,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                StickySheetFooter {
                    GlassPrimaryButton(
                        text = if (isEditing) "Сохранить изменения" else "Сохранить питомца",
                        leadingIcon = Icons.Rounded.Check,
                        onClick = submitPet
                    )
                }
            }
        }

        // Custom calendar sheet overlaid directly on top of form (with Year/Month grid + maxDate)
        GlassCalendarSheet(
            visible = showCalendarSheet,
            initialDate = birthDateEpochDay?.let(LocalDate::ofEpochDay) ?: today,
            title = "Дата рождения",
            maxDate = today,
            onDismiss = { showCalendarSheet = false },
            onConfirm = { picked ->
                birthDateEpochDay = picked.toEpochDay()
                val p = Period.between(picked, today)
                ageYearsText = p.years.takeIf { it > 0 }?.toString().orEmpty()
                ageMonthsText = p.months.takeIf { it > 0 }?.toString().orEmpty()
                showCalendarSheet = false
            }
        )

        // Dirty-state dismiss confirmation overlay
        GlassBottomSheet(
            visible = visible && showDiscardConfirm,
            onDismiss = { showDiscardConfirm = false }
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Несохранённые изменения",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.textPrimary
                )
                Text(
                    text = "Если закрыть форму сейчас, внесённые данные будут потеряны.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassSecondaryButton(
                        text = "Остаться",
                        onClick = { showDiscardConfirm = false },
                        modifier = Modifier.weight(1f)
                    )
                    GlassPrimaryButton(
                        text = "Выйти",
                        containerColor = colors.terracotta,
                        contentColor = colors.onTerracotta,
                        onClick = {
                            haptics.warning()
                            showDiscardConfirm = false
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TempBoundStepper(
    label: String,
    value: Float,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(colors.secondarySurface)
            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.canvas.copy(alpha = 0.7f))
                .clickable(onClick = onDecrement),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = "Уменьшить",
                tint = colors.textPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            Text(
                text = "${String.format(Locale.US, "%.1f", value)}°C",
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                color = colors.textPrimary
            )
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(colors.canvas.copy(alpha = 0.7f))
                .clickable(onClick = onIncrement),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Увеличить",
                tint = colors.textPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
