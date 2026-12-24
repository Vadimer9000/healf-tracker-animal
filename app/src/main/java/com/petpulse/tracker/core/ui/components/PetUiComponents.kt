package com.petpulse.tracker.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.CrueltyFree
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FlutterDash
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Nature
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Vaccines
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.petpulse.tracker.core.designsystem.PetPulseDimens
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PetSpecies
import java.io.File

fun speciesIcon(species: PetSpecies): ImageVector = when (species) {
    PetSpecies.CAT -> Icons.Rounded.Pets
    PetSpecies.DOG -> Icons.Rounded.Pets
    PetSpecies.RAT -> Icons.Rounded.CrueltyFree
    PetSpecies.GUINEA_PIG -> Icons.Rounded.Spa
    PetSpecies.PARROT -> Icons.Rounded.FlutterDash
    PetSpecies.CUSTOM -> Icons.Rounded.AutoAwesome
}

fun moduleIcon(module: PetModule): ImageVector = when (module) {
    PetModule.WEIGHT -> Icons.Rounded.MonitorWeight
    PetModule.TEMPERATURE -> Icons.Rounded.Thermostat
    PetModule.BREATHING_RR -> Icons.Rounded.Air
    PetModule.SYMPTOMS -> Icons.Rounded.ReportProblem
    PetModule.MEDICATIONS -> Icons.Rounded.Medication
    PetModule.VACCINATIONS -> Icons.Rounded.Vaccines
    PetModule.ANTIPARASITIC -> Icons.Rounded.BugReport
    PetModule.FOOD -> Icons.Rounded.Restaurant
    PetModule.VITAMIN_C -> Icons.Rounded.Spa
    PetModule.CAGE_CLEANING -> Icons.Rounded.CleaningServices
    PetModule.MOLTING_DROPPINGS -> Icons.Rounded.Nature
    PetModule.TEETH_CLAWS_BEAK -> Icons.Rounded.ContentCut
    PetModule.VET_VISITS -> Icons.Rounded.LocalHospital
}

@Composable
fun PetAvatar(
    species: PetSpecies,
    accentColorIndex: Int,
    modifier: Modifier = Modifier,
    photoPath: String? = null,
    contentDescription: String? = null,
    size: Dp = 64.dp,
    borderWidth: Dp = 2.dp
) {
    val colors = PetPulseTheme.colors
    val context = LocalContext.current
    val accent = colors.accentAt(accentColorIndex)
    val photoRequest = remember(photoPath, context) {
        val file = photoPath
            ?.takeIf { it.isNotBlank() && !it.startsWith("petpulse-file://") }
            ?.let(::File)
            ?.takeIf { it.exists() && it.length() > 0L }
        file?.let {
            val cacheKey = "${it.absolutePath}:${it.length()}:${it.lastModified()}"
            ImageRequest.Builder(context)
                .data(it)
                .memoryCacheKey(cacheKey)
                .diskCacheKey(cacheKey)
                .crossfade(true)
                .build()
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(accent.badgeBg)
            .border(borderWidth, accent.tint.copy(alpha = 0.55f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (photoRequest != null) {
            AsyncImage(
                model = photoRequest,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = speciesIcon(species),
                contentDescription = contentDescription,
                tint = accent.badgeText,
                modifier = Modifier.size(size * 0.48f)
            )
        }
    }
}

@Composable
fun PetAvatar(
    pet: Pet,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp,
    borderWidth: Dp = 2.dp
) {
    PetAvatar(
        species = pet.species,
        accentColorIndex = pet.accentColorIndex,
        photoPath = pet.photoPath,
        contentDescription = pet.name,
        size = size,
        borderWidth = borderWidth,
        modifier = modifier
    )
}

@Composable
fun GlassInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 3,
    isError: Boolean = false,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    val colors = PetPulseTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (isError) colors.terracotta else colors.textSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = PetPulseDimens.InputHeight)
                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                .background(colors.secondarySurface)
                .border(
                    width = 1.dp,
                    color = if (isError) colors.terracotta else colors.glassBorder,
                    shape = RoundedCornerShape(PetPulseRadii.Medium)
                )
                .padding(horizontal = 14.dp, vertical = 12.dp),
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                singleLine = singleLine,
                maxLines = maxLines,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun GlassSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(colors.secondarySurface.copy(alpha = 0.7f))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = colors.primary,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.canvas,
                uncheckedBorderColor = colors.glassBorder
            )
        )
    }
}

@Composable
fun GlassPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color? = null,
    contentColor: Color? = null,
    leadingIcon: ImageVector? = null,
    height: Dp = PetPulseDimens.ButtonHeight,
    horizontalPadding: Dp = 20.dp
) {
    val colors = PetPulseTheme.colors
    val bg = (containerColor ?: colors.primary).copy(alpha = if (enabled) 1f else 0.45f)
    val fg = contentColor ?: colors.onPrimary

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GlassSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tintColor: Color? = null,
    leadingIcon: ImageVector? = null,
    height: Dp = PetPulseDimens.SecondaryButtonHeight,
    horizontalPadding: Dp = 16.dp
) {
    val colors = PetPulseTheme.colors
    val fg = tintColor ?: colors.textPrimary

    Row(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(colors.secondarySurface)
            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SelectablePillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentTint: Color? = null,
    accentBg: Color? = null,
    accentText: Color? = null
) {
    val colors = PetPulseTheme.colors
    val bg = if (selected) (accentBg ?: colors.primary.copy(alpha = if (colors.isDark) 0.24f else 0.14f)) else colors.secondarySurface
    val borderColor = if (selected) (accentTint ?: colors.primary) else colors.glassBorder
    val fg = if (selected) (accentText ?: colors.primary) else colors.textSecondary

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(PetPulseRadii.Pill))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
        } else if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CollapsibleGlassSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badgeText: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = PetPulseTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .background(colors.secondarySurface.copy(alpha = 0.65f))
            .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Medium))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary
                    )
                    if (!badgeText.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.12f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Свернуть" else "Развернуть",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}
