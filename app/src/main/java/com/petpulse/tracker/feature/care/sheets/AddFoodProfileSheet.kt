package com.petpulse.tracker.feature.care.sheets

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.PetPulseDimens
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.FoodAmountUnit
import com.petpulse.tracker.core.model.FoodProfile
import com.petpulse.tracker.core.model.FoodReaction
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetSpecies
import com.petpulse.tracker.core.model.TreatmentEpisode
import com.petpulse.tracker.core.ui.components.CollapsibleGlassSection
import com.petpulse.tracker.core.ui.components.GlassBottomSheet
import com.petpulse.tracker.core.ui.components.GlassCalendarSheet
import com.petpulse.tracker.core.ui.components.GlassInputField
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.GlassSwitchRow
import com.petpulse.tracker.core.ui.components.SelectablePillChip
import com.petpulse.tracker.core.ui.components.WheelTimePickerSheet
import java.time.LocalDate
import java.time.LocalTime

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddFoodProfileSheet(
    visible: Boolean,
    pet: Pet?,
    editingProfile: FoodProfile? = null,
    mainFoods: List<FoodProfile> = emptyList(),
    activeEpisodes: List<TreatmentEpisode> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (FoodProfile) -> Unit
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()

    if (pet == null) return

    val sessionKey = "${pet.uuid}_${editingProfile?.uuid}_$visible"

    val defaultDailyForSpecies = remember(pet.species) {
        when (pet.species) {
            PetSpecies.DOG -> "200"
            PetSpecies.CAT -> "60"
            PetSpecies.RAT, PetSpecies.GUINEA_PIG -> "25"
            PetSpecies.PARROT -> "15"
            PetSpecies.CUSTOM -> "60"
        }
    }
    var brandName by remember(visible, sessionKey) { mutableStateOf(editingProfile?.brandName.orEmpty()) }
    var flavor by remember(visible, sessionKey) { mutableStateOf(editingProfile?.flavorOrType.orEmpty()) }
    var dailyAmountText by remember(visible, sessionKey) {
        mutableStateOf(editingProfile?.dailyAmount?.toString()?.removeSuffix(".0") ?: defaultDailyForSpecies)
    }
    var amountUnit by remember(visible, sessionKey) {
        mutableStateOf(editingProfile?.amountUnit ?: FoodAmountUnit.GRAMS)
    }
    var feedingTimes by remember(visible, sessionKey) {
        mutableStateOf(editingProfile?.feedingTimesMinutes?.ifEmpty { listOf(8 * 60, 20 * 60) } ?: listOf(8 * 60, 20 * 60))
    }
    var packWeightText by remember(visible, sessionKey) {
        mutableStateOf(editingProfile?.packWeightGrams?.toString()?.removeSuffix(".0").orEmpty())
    }
    var remainingGramsText by remember(visible, sessionKey) {
        mutableStateOf(editingProfile?.remainingGrams?.toString()?.removeSuffix(".0").orEmpty())
    }
    var alertDaysText by remember(visible, sessionKey) {
        mutableStateOf((editingProfile?.lowStockAlertDays ?: 5).toString())
    }
    var reaction by remember(visible, sessionKey) {
        mutableStateOf(editingProfile?.reaction ?: FoodReaction.GOOD)
    }
    var forbiddenFoods by remember(visible, sessionKey) {
        mutableStateOf(editingProfile?.forbiddenFoodsNote.orEmpty())
    }
    var isCurrent by remember(visible, sessionKey) {
        mutableStateOf(editingProfile?.isCurrent ?: true)
    }
    var isTemporary by remember(visible, sessionKey) {
        mutableStateOf(editingProfile?.isTemporary ?: false)
    }
    var overridesFoodUuid by remember(visible, sessionKey) {
        mutableStateOf(
            editingProfile?.overridesFoodUuid
                ?: mainFoods.singleOrNull()?.uuid
                ?: mainFoods.firstOrNull { it.isCurrent }?.uuid
        )
    }
    var hasEndDate by remember(visible, sessionKey) {
        mutableStateOf(editingProfile?.endDateEpochDay != null)
    }
    var endDate by remember(visible, sessionKey) {
        mutableStateOf(
            editingProfile?.endDateEpochDay?.let(LocalDate::ofEpochDay)
                ?: LocalDate.now().plusDays(14)
        )
    }
    var selectedEpisodeUuid by remember(visible, sessionKey) {
        mutableStateOf(editingProfile?.episodeUuid)
    }
    var autoDeductEnabled by remember(visible, sessionKey) {
        mutableStateOf(editingProfile?.autoDeductEnabled ?: true)
    }
    var note by remember(visible, sessionKey) { mutableStateOf(editingProfile?.note.orEmpty()) }
    var extraExpanded by remember(visible, sessionKey) { mutableStateOf(false) }
    var showTimePicker by remember(visible, sessionKey) { mutableStateOf(false) }
    var showEndCalendar by remember(visible, sessionKey) { mutableStateOf(false) }

    val extraBadgeCount = remember(packWeightText, remainingGramsText, forbiddenFoods, note, reaction) {
        listOf(
            packWeightText.isNotBlank(),
            remainingGramsText.isNotBlank(),
            forbiddenFoods.isNotBlank(),
            note.isNotBlank(),
            reaction != FoodReaction.GOOD
        ).count { it }
    }

    val parsedDaily = dailyAmountText.trim().replace(',', '.').toFloatOrNull()
    val canSave = brandName.isNotBlank() && parsedDaily != null && parsedDaily > 0f

    Box(modifier = Modifier.fillMaxSize()) {
        GlassBottomSheet(visible = visible, onDismiss = onDismiss) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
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
                            text = if (editingProfile == null) "Новый корм" else "Редактировать корм",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        Text(
                            text = pet.name,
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

                // Food type: Main vs Temporary (overrides main)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Тип корма",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SelectablePillChip(
                            label = "Основной",
                            selected = !isTemporary,
                            onClick = {
                                haptics.tick()
                                isTemporary = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                        SelectablePillChip(
                            label = "Временный",
                            selected = isTemporary,
                            accentTint = colors.honey,
                            accentBg = colors.honeyBg,
                            accentText = colors.honeyText,
                            onClick = {
                                haptics.tick()
                                isTemporary = true
                                if (overridesFoodUuid == null) {
                                    overridesFoodUuid = mainFoods.firstOrNull { it.isCurrent }?.uuid
                                        ?: mainFoods.firstOrNull()?.uuid
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (isTemporary) {
                        Text(
                            text = "Временный (лечебный) корм ставит основной на паузу — задачи и списания идут только по нему.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.honeyText
                        )
                    }
                }

                if (isTemporary) {
                    val candidateMains = mainFoods.filter { it.uuid != editingProfile?.uuid }
                    if (candidateMains.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Перекрывает основной корм",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                candidateMains.forEach { main ->
                                    SelectablePillChip(
                                        label = main.brandName,
                                        selected = overridesFoodUuid == main.uuid,
                                        onClick = {
                                            haptics.tick()
                                            overridesFoodUuid = main.uuid
                                        }
                                    )
                                }
                            }
                        }
                    }

                    GlassSwitchRow(
                        title = "Есть дата окончания",
                        subtitle = if (hasEndDate) "После даты вернётся основной корм" else "До ручного завершения",
                        checked = hasEndDate,
                        onCheckedChange = { hasEndDate = it }
                    )
                    if (hasEndDate) {
                        DatePickPill(
                            label = "Дата окончания",
                            date = endDate,
                            onClick = { showEndCalendar = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (activeEpisodes.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Привязка к курсу лечения (необяз.)",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SelectablePillChip(
                                    label = "Без привязки",
                                    selected = selectedEpisodeUuid == null,
                                    onClick = {
                                        haptics.tick()
                                        selectedEpisodeUuid = null
                                    }
                                )
                                activeEpisodes.forEach { ep ->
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

                GlassInputField(
                    value = brandName,
                    onValueChange = { brandName = it },
                    label = "Название / бренд корма",
                    placeholder = "Royal Canin, Farmina, Beaphar…"
                )
                GlassInputField(
                    value = flavor,
                    onValueChange = { flavor = it },
                    label = "Вкус / тип",
                    placeholder = "Курица, для стерилизованных, гранулы…"
                )

                GlassInputField(
                    value = dailyAmountText,
                    onValueChange = { dailyAmountText = it },
                    label = "Суточная норма",
                    placeholder = defaultDailyForSpecies,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FoodAmountUnit.entries.forEach { unit ->
                        SelectablePillChip(
                            label = unit.labelRu,
                            selected = amountUnit == unit,
                            onClick = {
                                haptics.tick()
                                amountUnit = unit
                            }
                        )
                    }
                }

                // Feeding times chips
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Время кормлений",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        feedingTimes.sorted().forEach { minute ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                    .background(colors.secondarySurface)
                                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                                    .clickable {
                                        haptics.tick()
                                        feedingTimes = feedingTimes.filterNot { it == minute }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = colors.primary, modifier = Modifier.size(14.dp))
                                Text(
                                    text = "%02d:%02d".format(minute / 60, minute % 60),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.textPrimary
                                )
                                Icon(Icons.Rounded.Close, contentDescription = "Убрать", tint = colors.textSecondary, modifier = Modifier.size(13.dp))
                            }
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f))
                                .clickable {
                                    haptics.tick()
                                    showTimePicker = true
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.primary, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Время",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary
                            )
                        }
                    }
                }

                GlassSwitchRow(
                    title = if (isTemporary) "Активировать временный корм" else "Текущий основной рацион",
                    subtitle = "Задачи кормления будут в ленте «Сегодня»",
                    checked = isCurrent,
                    onCheckedChange = { isCurrent = it }
                )

                CollapsibleGlassSection(
                    title = "Запас, реакция и заметки",
                    subtitle = "Пачка, остаток, алерт, аллергены, автосписание",
                    badgeText = if (extraBadgeCount > 0) "$extraBadgeCount" else null,
                    expanded = extraExpanded,
                    onToggle = {
                        haptics.tick()
                        extraExpanded = !extraExpanded
                    }
                ) {
                    // Stock tracking (grams)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassInputField(
                            value = packWeightText,
                            onValueChange = { packWeightText = it },
                            label = "Вес пачки (г)",
                            placeholder = "2000",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        GlassInputField(
                            value = remainingGramsText,
                            onValueChange = { remainingGramsText = it },
                            label = "Остаток (г)",
                            placeholder = "1200",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    GlassInputField(
                        value = alertDaysText,
                        onValueChange = { raw -> alertDaysText = raw.filter(Char::isDigit).take(2) },
                        label = "Алерт запаса (дн.)",
                        placeholder = "5",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    // Reaction chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Реакция на корм",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FoodReaction.entries.forEach { item ->
                                val isBad = item == FoodReaction.ALLERGY_AVOID
                                SelectablePillChip(
                                    label = item.labelRu,
                                    selected = reaction == item,
                                    accentTint = if (isBad) colors.terracotta else colors.primary,
                                    accentBg = if (isBad) colors.terracotta.copy(alpha = if (colors.isDark) 0.24f else 0.14f) else null,
                                    accentText = if (isBad) colors.terracotta else colors.primary,
                                    onClick = {
                                        haptics.tick()
                                        reaction = item
                                    }
                                )
                            }
                        }
                    }

                    GlassInputField(
                        value = forbiddenFoods,
                        onValueChange = { forbiddenFoods = it },
                        label = "Запрещённые продукты / аллергены",
                        placeholder = "Например: курица, цитрусы, лук",
                        singleLine = false,
                        maxLines = 2
                    )

                    GlassSwitchRow(
                        title = "Автосписание по графику",
                        subtitle = "Если день прошёл без отметок, списывается норма (потом можно поправить на 1/3, 2/3 или 0)",
                        checked = autoDeductEnabled,
                        onCheckedChange = { autoDeductEnabled = it }
                    )

                    GlassInputField(
                        value = note,
                        onValueChange = { note = it },
                        label = "Заметка",
                        placeholder = "Необязательно",
                        singleLine = false,
                        maxLines = 2
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                GlassPrimaryButton(
                    text = "Сохранить корм",
                    height = PetPulseDimens.ButtonHeight,
                    enabled = canSave,
                    onClick = {
                        haptics.confirm()
                        val daily = parsedDaily ?: return@GlassPrimaryButton
                        val pack = packWeightText.trim().replace(',', '.').toFloatOrNull()?.takeIf { it > 0f }
                        val remaining = remainingGramsText.trim().replace(',', '.').toFloatOrNull()?.takeIf { it >= 0f }
                            ?: pack
                        val alertDays = alertDaysText.trim().toIntOrNull()?.coerceIn(1, 30) ?: 5
                        onSave(
                            FoodProfile(
                                uuid = editingProfile?.uuid.orEmpty(),
                                petUuid = pet.uuid,
                                brandName = brandName.trim(),
                                flavorOrType = flavor.trim().takeIf { it.isNotEmpty() },
                                dailyAmount = daily,
                                amountUnit = amountUnit,
                                feedingsPerDay = feedingTimes.size.coerceAtLeast(1),
                                feedingTimesMinutes = feedingTimes.distinct().sorted(),
                                isCurrent = isCurrent,
                                packWeightGrams = pack,
                                remainingGrams = remaining,
                                lowStockAlertDays = alertDays,
                                reaction = reaction,
                                forbiddenFoodsNote = forbiddenFoods.trim().takeIf { it.isNotEmpty() },
                                note = note.trim().takeIf { it.isNotEmpty() },
                                isTemporary = isTemporary,
                                overridesFoodUuid = if (isTemporary) overridesFoodUuid else null,
                                endDateEpochDay = if (isTemporary && hasEndDate) endDate.toEpochDay() else null,
                                episodeUuid = if (isTemporary) selectedEpisodeUuid else null,
                                autoDeductEnabled = autoDeductEnabled,
                                autoDeductBufferMinutes = editingProfile?.autoDeductBufferMinutes ?: 60,
                                createdAt = editingProfile?.createdAt ?: 0L
                            )
                        )
                    }
                )
            }
        }

        WheelTimePickerSheet(
            visible = showTimePicker,
            initialTime = LocalTime.of(8, 0),
            title = "Время кормления",
            onDismiss = { showTimePicker = false },
            onConfirm = { picked ->
                val minutes = picked.hour * 60 + picked.minute
                feedingTimes = (feedingTimes + minutes).distinct().sorted()
                showTimePicker = false
            }
        )

        GlassCalendarSheet(
            visible = showEndCalendar,
            initialDate = endDate,
            title = "Окончание временного корма",
            onDismiss = { showEndCalendar = false },
            onConfirm = { picked ->
                endDate = picked
                showEndCalendar = false
            }
        )
    }
}
