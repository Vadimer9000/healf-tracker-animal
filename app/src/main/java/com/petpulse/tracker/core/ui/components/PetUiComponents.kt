package com.petpulse.tracker.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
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
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.petpulse.tracker.R
import com.petpulse.tracker.core.designsystem.PetPulseDimens
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.model.Pet
import com.petpulse.tracker.core.model.PetModule
import com.petpulse.tracker.core.model.PetSpecies
import java.io.File
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

fun formatThousandsRu(value: Int): String {
    val symbols = DecimalFormatSymbols(Locale.US).apply { groupingSeparator = '\u00A0' }
    return DecimalFormat("#,###", symbols).format(value)
}

fun formatThousandsRu(value: Float): String = formatThousandsRu(value.toInt())

@DrawableRes
fun speciesIconRes(species: PetSpecies): Int = when (species) {
    PetSpecies.CAT -> R.drawable.ic_species_cat
    PetSpecies.DOG -> R.drawable.ic_species_dog
    PetSpecies.RAT -> R.drawable.ic_species_rat
    PetSpecies.GUINEA_PIG -> R.drawable.ic_species_guinea_pig
    PetSpecies.PARROT -> R.drawable.ic_species_parrot
    PetSpecies.CUSTOM -> R.drawable.ic_species_custom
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
                painter = painterResource(id = speciesIconRes(species)),
                contentDescription = contentDescription,
                tint = accent.badgeText,
                modifier = Modifier.size(size * 0.56f)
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
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val colors = PetPulseTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isError) colors.terracotta else colors.textSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = PetPulseDimens.InputHeight)
                .clip(RoundedCornerShape(PetPulseRadii.Medium))
                .background(colors.surfaceLevel3.copy(alpha = if (colors.isDark) 0.55f else 0.65f))
                .then(
                    if (isError) {
                        Modifier.border(
                            width = 1.dp,
                            color = colors.terracotta,
                            shape = RoundedCornerShape(PetPulseRadii.Medium)
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(start = 14.dp, end = if (trailingContent != null) 6.dp else 14.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
        ) {
            Box(
                modifier = Modifier.weight(1f),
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
            if (trailingContent != null) {
                Spacer(modifier = Modifier.width(4.dp))
                trailingContent()
            }
        }
    }
}

@Composable
fun GlassPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    val colors = PetPulseTheme.colors
    var visible by remember { mutableStateOf(false) }
    GlassInputField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        placeholder = placeholder,
        modifier = modifier,
        isError = isError,
        visualTransformation = if (visible) VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password),
        trailingContent = {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .clickable { visible = !visible },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (visible) "Скрыть пароль" else "Показать пароль",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    )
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
            .background(colors.secondarySurface)
            .semantics(mergeDescendants = true) {}
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 14.dp, vertical = 11.dp),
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
            onCheckedChange = null,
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
    val baseBg = containerColor ?: colors.primary
    val bg = if (enabled) baseBg else colors.surfaceLevel3
    val fg = if (enabled) (contentColor ?: colors.onPrimary) else colors.textSecondary.copy(alpha = 0.78f)
    val shape = RoundedCornerShape(PetPulseRadii.Pill)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(bg)
            .then(
                if (!enabled) {
                    Modifier.border(0.75.dp, colors.glassBorder, shape)
                } else {
                    Modifier
                }
            )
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
            .border(0.75.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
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
    accentText: Color? = null,
    showSelectedBorder: Boolean = false,
    showCheckWhenSelected: Boolean = false
) {
    val colors = PetPulseTheme.colors
    val resolvedAccent = accentTint ?: colors.primary
    val bg = if (selected) {
        accentBg ?: resolvedAccent.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
    } else {
        colors.secondarySurface
    }
    val fg = if (selected) (accentText ?: resolvedAccent) else colors.textSecondary
    val shape = RoundedCornerShape(PetPulseRadii.Pill)
    val borderColor = if (selected && showSelectedBorder) {
        resolvedAccent.copy(alpha = if (colors.isDark) 0.65f else 0.55f)
    } else if (!selected && showSelectedBorder) {
        colors.glassBorder
    } else {
        Color.Transparent
    }

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .then(
                if (borderColor != Color.Transparent) {
                    Modifier.border(
                        width = if (selected) 1.dp else 0.75.dp,
                        color = borderColor,
                        shape = shape
                    )
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (selected && showCheckWhenSelected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
        } else if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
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
fun <T> PetSegmentedControl(
    items: List<T>,
    selectedItem: T,
    labelProvider: (T) -> String,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(colors.secondarySurface)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items.forEach { item ->
            val selected = item == selectedItem
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(if (selected) colors.primary else Color.Transparent)
                    .clickable { onItemSelected(item) }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelProvider(item),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (selected) colors.onPrimary else colors.textSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = PetPulseDimens.IconButtonSize,
    tint: Color? = null,
    containerColor: Color? = null
) {
    val colors = PetPulseTheme.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor ?: colors.secondarySurface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint ?: colors.textPrimary,
            modifier = Modifier.size(size * 0.5f)
        )
    }
}

@Composable
fun HeaderNewButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .background(colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = text,
            tint = colors.primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.primary,
            maxLines = 1
        )
    }
}

@Composable
fun GlassDestructiveTextButton(
    text: String,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(PetPulseRadii.Pill))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.terracotta,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = colors.terracotta,
            maxLines = 1
        )
    }
}

@Composable
fun StickySheetFooter(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = PetPulseTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, colors.glassSurfaceFallback)
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.glassSurfaceFallback)
                .padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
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
            .background(colors.secondarySurface)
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
