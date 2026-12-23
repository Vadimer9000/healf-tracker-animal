package com.petpulse.tracker.feature.today

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetAgeFormatter
import com.petpulse.tracker.core.ui.components.GlassPrimaryButton
import com.petpulse.tracker.core.ui.components.PetAvatar
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayScreen(
    pets: List<Pet>,
    selectedFilterPetUuid: String?,
    onOpenSettings: () -> Unit,
    onAddPetClick: () -> Unit,
    onPetCardClick: (Pet) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val today = remember { LocalDate.now() }
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("ru"))
    }
    val formattedDate = remember(today) {
        today.format(dateFormatter).replaceFirstChar { it.titlecase(Locale.forLanguageTag("ru")) }
    }

    val visiblePets = remember(pets, selectedFilterPetUuid) {
        if (selectedFilterPetUuid == null) pets else pets.filter { it.uuid == selectedFilterPetUuid }
    }

    val bottomPadding = if (pets.isNotEmpty()) 174.dp else 118.dp

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 14.dp,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Сегодня",
                        style = MaterialTheme.typography.displaySmall,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }

                GlassSurface(
                    modifier = Modifier
                        .size(44.dp)
                        .clickable(onClick = onOpenSettings),
                    shape = CircleShape,
                    blurRadius = 20.dp
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Настройки",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }

        if (pets.isEmpty()) {
            item {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = PetPulseRadii.Sheet
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.13f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pets,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(30.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = "Добавьте первого питомца",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "PetPulse автоматически подберёт нормы температуры, веса, ЧДД и нужные модули ухода под вид вашего питомца.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        GlassPrimaryButton(
                            text = "Создать профиль питомца",
                            leadingIcon = Icons.Rounded.Add,
                            onClick = onAddPetClick
                        )
                    }
                }
            }
        } else {
            item {
                Text(
                    text = if (selectedFilterPetUuid == null) "Сводка питомцев" else "Выбранный питомец",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(visiblePets, key = { it.uuid }) { pet ->
                TodayPetSummaryCard(
                    pet = pet,
                    onClick = { onPetCardClick(pet) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Лента задач на день",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
            }

            item {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = PetPulseRadii.Card
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                                .background(colors.secondarySurface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircleOutline,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Пока задач нет",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Напоминания о приёме лекарств, прививках и уходе появятся на Этапе 4.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayPetSummaryCard(
    pet: Pet,
    onClick: () -> Unit
) {
    val colors = PetPulseTheme.colors
    val accent = colors.accentAt(pet.accentColorIndex)
    val ageText = remember(pet.birthDateEpochDay, pet.isBirthDateApproximate) {
        PetAgeFormatter.format(pet.birthDateEpochDay, pet.isBirthDateApproximate)
    }

    GlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        cornerRadius = PetPulseRadii.Card,
        borderColor = accent.tint.copy(alpha = if (colors.isDark) 0.35f else 0.42f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PetAvatar(pet = pet, size = 54.dp)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = pet.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PetPulseRadii.Pill))
                            .background(accent.badgeBg)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = pet.displaySpecies,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent.badgeText,
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = buildString {
                        append(ageText)
                        pet.formattedLatestWeight?.let {
                            append(" · ")
                            append(it)
                        }
                        pet.formattedLatestTemp?.let {
                            append(" · ")
                            append(it)
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary
            )
        }
    }
}

/**
 * Floating thumb-zone pill filter placed directly above SymmetricBottomDock on the Today tab.
 * Supports both tap selection and horizontal swipe switching between pets.
 */
@Composable
fun PetFilterPillBar(
    pets: List<Pet>,
    selectedFilterPetUuid: String?,
    onSelectFilter: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (pets.isEmpty()) return

    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 42.dp.toPx() }
    val scrollState = rememberScrollState()
    var accumulatedDrag by remember { mutableFloatStateOf(0f) }

    val options = remember(pets) { listOf<String?>(null) + pets.map { it.uuid } }
    val shape = RoundedCornerShape(PetPulseRadii.Pill)

    GlassSurface(
        modifier = modifier
            .padding(horizontal = 20.dp)
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = colors.dockShadow,
                spotColor = colors.dockShadow
            )
            .pointerInput(options, selectedFilterPetUuid) {
                detectHorizontalDragGestures(
                    onDragStart = { accumulatedDrag = 0f },
                    onDragCancel = { accumulatedDrag = 0f },
                    onDragEnd = {
                        val currentIndex = options.indexOf(selectedFilterPetUuid).coerceAtLeast(0)
                        if (accumulatedDrag <= -swipeThresholdPx && currentIndex < options.lastIndex) {
                            haptics.tick()
                            onSelectFilter(options[currentIndex + 1])
                        } else if (accumulatedDrag >= swipeThresholdPx && currentIndex > 0) {
                            haptics.tick()
                            onSelectFilter(options[currentIndex - 1])
                        }
                        accumulatedDrag = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        accumulatedDrag += dragAmount
                    }
                )
            },
        shape = shape,
        blurRadius = 22.dp
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val allSelected = selectedFilterPetUuid == null
            val allBg by animateColorAsState(
                targetValue = if (allSelected) colors.primary else colors.canvas.copy(alpha = 0f),
                label = "filterAllBg"
            )

            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(allBg)
                    .clickable {
                        if (!allSelected) {
                            haptics.tick()
                            onSelectFilter(null)
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Все",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (allSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (allSelected) colors.onPrimary else colors.textSecondary,
                    maxLines = 1
                )
            }

            pets.forEach { pet ->
                val selected = selectedFilterPetUuid == pet.uuid
                val accent = colors.accentAt(pet.accentColorIndex)
                val chipBg by animateColorAsState(
                    targetValue = if (selected) accent.badgeBg else colors.canvas.copy(alpha = 0f),
                    label = "filterPetBg_${pet.uuid}"
                )

                Row(
                    modifier = Modifier
                        .clip(shape)
                        .background(chipBg)
                        .then(
                            if (selected) {
                                Modifier.border(1.dp, accent.tint.copy(alpha = 0.6f), shape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable {
                            if (!selected) {
                                haptics.tick()
                                onSelectFilter(pet.uuid)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent.tint)
                    )
                    Text(
                        text = pet.name,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (selected) accent.badgeText else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
