package com.petpulse.tracker.feature.pet.wizard

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetAgeFormatter
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PetSex
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.SpeciesPresets
import com.petpulse.tracker.core.model.WeightFormatter
import com.petpulse.tracker.core.model.WeightUnit
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSecondaryButton
import com.petpulse.tracker.core.ui.components.GlassSwitchRow
import com.petpulse.tracker.core.ui.components.PrecisionRulerPicker
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.core.ui.components.moduleIcon
import com.petpulse.tracker.core.ui.components.speciesIcon
import com.petpulse.tracker.feature.main.PetDraft
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private const val STEP_IDENTITY = 0
private const val STEP_PARAMS = 1
private const val STEP_PASSPORT = 2

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditPetSheet(
    visible: Boolean,
    editingPet: Pet?,
    nextAccentIndex: Int,
    onDismiss: () -> Unit,
    onSave: (draft: PetDraft, newPhotoUri: Uri?) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val isEditing = editingPet != null

    val sessionKey = editingPet?.uuid ?: "new_$visible"
    val initialSpecies = editingPet?.species ?: PetSpecies.CAT
    val initialPreset = remember(initialSpecies) { SpeciesPresets.forSpecies(initialSpecies) }
    val initialUnit = editingPet?.weightUnit ?: initialPreset.defaultWeightUnit
    val initialWeightConfig = initialPreset.weightConfigFor(initialUnit)
    val initialStartWeight = editingPet?.latestWeightGrams
        ?.let { WeightFormatter.fromGrams(it, initialUnit) }
        ?.coerceIn(initialWeightConfig.min, initialWeightConfig.max)
        ?: initialWeightConfig.defaultValue

    var currentStep by remember(visible, sessionKey) { mutableIntStateOf(STEP_IDENTITY) }
    var species by remember(visible, sessionKey) { mutableStateOf(initialSpecies) }
    var customSpeciesName by remember(visible, sessionKey) { mutableStateOf(editingPet?.customSpeciesName.orEmpty()) }
    var name by remember(visible, sessionKey) { mutableStateOf(editingPet?.name.orEmpty()) }
    var showNameError by remember(visible, sessionKey) { mutableStateOf(false) }
    var accentColorIndex by remember(visible, sessionKey) {
        mutableIntStateOf(editingPet?.accentColorIndex ?: (nextAccentIndex % colors.petAccents.size))
    }

    var pickedPhotoUri by remember(visible, sessionKey) { mutableStateOf<Uri?>(null) }
    var removeExistingPhoto by remember(visible, sessionKey) { mutableStateOf(false) }

    var sex by remember(visible, sessionKey) { mutableStateOf(editingPet?.sex ?: PetSex.UNKNOWN) }
    var isNeutered by remember(visible, sessionKey) { mutableStateOf(editingPet?.isNeutered ?: false) }
    var breed by remember(visible, sessionKey) { mutableStateOf(editingPet?.breed.orEmpty()) }
    var birthDateEpochDay by remember(visible, sessionKey) { mutableStateOf(editingPet?.birthDateEpochDay) }
    var isBirthDateApproximate by remember(visible, sessionKey) {
        mutableStateOf(editingPet?.isBirthDateApproximate ?: false)
    }

    var weightUnit by remember(visible, sessionKey) { mutableStateOf(initialUnit) }
    var startWeight by remember(visible, sessionKey) { mutableFloatStateOf(initialStartWeight) }

    var microchipNumber by remember(visible, sessionKey) { mutableStateOf(editingPet?.microchipNumber.orEmpty()) }
    var bloodType by remember(visible, sessionKey) { mutableStateOf(editingPet?.bloodType.orEmpty()) }
    var allergies by remember(visible, sessionKey) { mutableStateOf(editingPet?.allergies.orEmpty()) }
    var chronicConditions by remember(visible, sessionKey) { mutableStateOf(editingPet?.chronicConditions.orEmpty()) }
    var vetNotes by remember(visible, sessionKey) { mutableStateOf(editingPet?.vetNotes.orEmpty()) }

    var customTempMin by remember(visible, sessionKey) {
        mutableFloatStateOf(editingPet?.customTempMin ?: initialPreset.tempNormalMin)
    }
    var customTempMax by remember(visible, sessionKey) {
        mutableFloatStateOf(editingPet?.customTempMax ?: initialPreset.tempNormalMax)
    }
    var enabledModules by remember(visible, sessionKey) {
        mutableStateOf(editingPet?.enabledModules ?: initialPreset.defaultModules)
    }

    var showCalendarSheet by remember(visible, sessionKey) { mutableStateOf(false) }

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
                customTempMin = newPreset.tempNormalMin
                customTempMax = newPreset.tempNormalMax
            } else {
                val cfg = newPreset.weightConfigFor(weightUnit)
                startWeight = startWeight.coerceIn(cfg.min, cfg.max)
            }
            haptics.tick()
        }
    }

    val submitPet: () -> Unit = submitPet@{
        if (name.trim().isEmpty()) {
            showNameError = true
            currentStep = STEP_IDENTITY
            haptics.warning()
            return@submitPet
        }

        val draft = PetDraft(
            existingPet = editingPet,
            name = name.trim(),
            species = species,
            customSpeciesName = customSpeciesName.trim().takeIf { species == PetSpecies.CUSTOM && it.isNotEmpty() },
            breed = breed.trim().takeIf { it.isNotEmpty() },
            sex = sex,
            isNeutered = isNeutered,
            birthDateEpochDay = birthDateEpochDay,
            isBirthDateApproximate = isBirthDateApproximate,
            accentColorIndex = accentColorIndex,
            microchipNumber = microchipNumber.trim().takeIf { it.isNotEmpty() },
            bloodType = bloodType.trim().takeIf { it.isNotEmpty() },
            allergies = allergies.trim().takeIf { it.isNotEmpty() },
            chronicConditions = chronicConditions.trim().takeIf { it.isNotEmpty() },
            vetNotes = vetNotes.trim().takeIf { it.isNotEmpty() },
            weightUnit = weightUnit,
            startWeightInUnit = startWeight,
            customTempMin = if (species == PetSpecies.CUSTOM) customTempMin else editingPet?.customTempMin,
            customTempMax = if (species == PetSpecies.CUSTOM) customTempMax else editingPet?.customTempMax,
            customWeightDropPercent = editingPet?.customWeightDropPercent,
            enabledModules = enabledModules.ifEmpty { currentPreset.defaultModules },
            removeExistingPhoto = removeExistingPhoto
        )
        haptics.confirm()
        onSave(draft, pickedPhotoUri)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
            ) {
                // Header with step back / close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (currentStep > STEP_IDENTITY) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(colors.secondarySurface)
                                    .clickable {
                                        haptics.tick()
                                        currentStep -= 1
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Назад",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = if (isEditing) "Редактирование питомца" else "Новый питомец",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.textPrimary
                            )
                            Text(
                                text = when (currentStep) {
                                    STEP_IDENTITY -> "Шаг 1 из 3 · Кто это?"
                                    STEP_PARAMS -> "Шаг 2 из 3 · Параметры"
                                    else -> "Шаг 3 из 3 · Паспорт и модули"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textSecondary
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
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

                Spacer(modifier = Modifier.height(10.dp))

                // Step progress bars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (step in 0..2) {
                        val filled = step <= currentStep
                        val activeAccent = colors.accentAt(accentColorIndex)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(
                                    if (filled) activeAccent.tint else colors.secondarySurface
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Scrollable step body
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AnimatedContent(
                        targetState = currentStep,
                        transitionSpec = {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                        },
                        label = "wizardStep"
                    ) { step ->
                        when (step) {
                            STEP_IDENTITY -> {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    // Photo picker row
                                    val accent = colors.accentAt(accentColorIndex)
                                    val existingFile = remember(editingPet?.photoPath, removeExistingPhoto) {
                                        if (removeExistingPhoto) null
                                        else editingPet?.photoPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.exists() }
                                    }
                                    val imageModel: Any? = pickedPhotoUri ?: existingFile

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(72.dp)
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
                                                    imageVector = speciesIcon(species),
                                                    contentDescription = null,
                                                    tint = accent.badgeText,
                                                    modifier = Modifier.size(32.dp)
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
                                                    accentTint = accent.tint,
                                                    accentBg = accent.badgeBg,
                                                    accentText = accent.badgeText,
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

                                    // Species 2-column grid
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
                                            val spAccent = colors.accentAt(accentColorIndex)
                                            Row(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                                    .background(
                                                        if (selected) spAccent.badgeBg else colors.secondarySurface
                                                    )
                                                    .border(
                                                        width = if (selected) 1.5.dp else 1.dp,
                                                        color = if (selected) spAccent.tint else colors.glassBorder,
                                                        shape = RoundedCornerShape(PetPulseRadii.Medium)
                                                    )
                                                    .clickable { applySpeciesSelection(sp) }
                                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = speciesIcon(sp),
                                                    contentDescription = null,
                                                    tint = if (selected) spAccent.badgeText else colors.textSecondary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = sp.labelRu,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) spAccent.badgeText else colors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    if (species == PetSpecies.CUSTOM) {
                                        GlassInputField(
                                            value = customSpeciesName,
                                            onValueChange = { customSpeciesName = it },
                                            label = "Название вида",
                                            placeholder = "Например, Хомяк, Шиншилла, Хорёк"
                                        )
                                    }

                                    // 6 pastel accent color swatches
                                    Text(
                                        text = "Цвет карточки питомца",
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
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(PetPulseRadii.Small))
                                                    .clickable {
                                                        accentColorIndex = swatch.index
                                                        haptics.tick()
                                                    }
                                                    .padding(vertical = 4.dp, horizontal = 2.dp)
                                            ) {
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
                                                        ),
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
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Text(
                                                    text = swatch.labelRu.split(" ").last(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (selected) colors.textPrimary else colors.textSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            STEP_PARAMS -> {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    // Sex segmented chips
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

                                    // Neutered toggle
                                    GlassSwitchRow(
                                        title = "Стерилизован / Кастрирован",
                                        subtitle = "Отображается в экстренной карте для врача",
                                        checked = isNeutered,
                                        onCheckedChange = {
                                            isNeutered = it
                                            haptics.tick()
                                        }
                                    )

                                    // Breed optional
                                    GlassInputField(
                                        value = breed,
                                        onValueChange = { breed = it },
                                        label = "Порода (необязательно)",
                                        placeholder = "Например, Метис, Дамбо, Корги"
                                    )

                                    // Birth date -> custom GlassCalendarSheet
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Дата рождения",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textSecondary
                                        )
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
                                    }

                                    // Starting weight using PrecisionRulerPicker
                                    PrecisionRulerPicker(
                                        label = "Стартовый вес (${weightConfig.unit.symbolRu})",
                                        value = startWeight.coerceIn(weightConfig.min, weightConfig.max),
                                        minValue = weightConfig.min,
                                        maxValue = weightConfig.max,
                                        step = weightConfig.step,
                                        unit = weightConfig.unit.symbolRu,
                                        normalRange = weightConfig.min..weightConfig.max,
                                        decimals = if (weightConfig.unit == WeightUnit.GRAMS) 0 else if (weightConfig.step == 0.05f) 2 else 1,
                                        onValueChange = { startWeight = it }
                                    )
                                }
                            }

                            else -> {
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    // Custom species settings (weight unit + temp normal range)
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

                                        Text(
                                            text = "Норма температуры (°C)",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textSecondary
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            TempBoundStepper(
                                                label = "Мин",
                                                value = customTempMin,
                                                onDecrement = {
                                                    customTempMin = ((customTempMin - 0.1f) * 10f).roundToInt() / 10f
                                                    haptics.tick()
                                                },
                                                onIncrement = {
                                                    val next = ((customTempMin + 0.1f) * 10f).roundToInt() / 10f
                                                    if (next <= customTempMax) {
                                                        customTempMin = next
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
                                                        haptics.tick()
                                                    }
                                                },
                                                onIncrement = {
                                                    customTempMax = ((customTempMax + 0.1f) * 10f).roundToInt() / 10f
                                                    haptics.tick()
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }

                                    GlassInputField(
                                        value = microchipNumber,
                                        onValueChange = { microchipNumber = it },
                                        label = "Номер чипа",
                                        placeholder = "15 цифр (необязательно)"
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

                                    // Modules toggle chips
                                    Text(
                                        text = "Активные модули",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textSecondary
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        PetModule.entries.forEach { module ->
                                            val active = module in enabledModules
                                            val accent = colors.accentAt(accentColorIndex)
                                            SelectablePillChip(
                                                label = module.titleRu,
                                                icon = moduleIcon(module),
                                                selected = active,
                                                accentTint = accent.tint,
                                                accentBg = accent.badgeBg,
                                                accentText = accent.badgeText,
                                                onClick = {
                                                    enabledModules = if (active) {
                                                        if (enabledModules.size > 1) enabledModules - module else enabledModules
                                                    } else {
                                                        enabledModules + module
                                                    }
                                                    haptics.tick()
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Thumb-zone footer actions
                when (currentStep) {
                    STEP_IDENTITY -> {
                        GlassPrimaryButton(
                            text = "Далее: параметры",
                            onClick = {
                                if (name.trim().isEmpty()) {
                                    showNameError = true
                                    haptics.warning()
                                } else {
                                    haptics.tick()
                                    currentStep = STEP_PARAMS
                                }
                            }
                        )
                    }

                    STEP_PARAMS -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GlassSecondaryButton(
                                text = "Сохранить",
                                onClick = submitPet,
                                height = 52.dp,
                                horizontalPadding = 16.dp,
                                modifier = Modifier.weight(1f)
                            )
                            GlassPrimaryButton(
                                text = "Далее",
                                onClick = {
                                    haptics.tick()
                                    currentStep = STEP_PASSPORT
                                },
                                height = 52.dp,
                                horizontalPadding = 16.dp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    else -> {
                        GlassPrimaryButton(
                            text = if (isEditing) "Сохранить изменения" else "Сохранить питомца",
                            leadingIcon = Icons.Rounded.Check,
                            onClick = submitPet
                        )
                    }
                }
            }
        }

        // Custom calendar sheet overlaid directly on top of wizard
        GlassCalendarSheet(
            visible = showCalendarSheet,
            initialDate = birthDateEpochDay?.let(LocalDate::ofEpochDay) ?: LocalDate.now(),
            title = "Дата рождения",
            onDismiss = { showCalendarSheet = false },
            onConfirm = { picked ->
                birthDateEpochDay = picked.toEpochDay()
                showCalendarSheet = false
            }
        )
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
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.canvas.copy(alpha = 0.7f))
                .clickable(onClick = onDecrement),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Remove,
                contentDescription = "Уменьшить",
                tint = colors.textPrimary,
                modifier = Modifier.size(16.dp)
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
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.canvas.copy(alpha = 0.7f))
                .clickable(onClick = onIncrement),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Увеличить",
                tint = colors.textPrimary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
