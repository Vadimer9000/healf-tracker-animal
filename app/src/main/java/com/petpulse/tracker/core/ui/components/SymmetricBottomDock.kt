package com.petpulse.tracker.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MedicalInformation
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.petpulse.tracker.core.designsystem.GlassSurface
import com.petpulse.tracker.core.designsystem.PetPulseRadii
import com.petpulse.tracker.core.designsystem.PetPulseTheme
import com.petpulse.tracker.core.designsystem.currentAppHaptics
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

enum class DockTab(val labelRu: String, val icon: ImageVector) {
    TODAY("Сегодня", Icons.Rounded.Today),
    PET("Питомец", Icons.Rounded.Pets),
    MEDCARD("Медкарта", Icons.Rounded.MedicalInformation),
    CARE("Уход", Icons.Rounded.Favorite)
}

enum class RadialQuickAction(val labelRu: String, val icon: ImageVector, val angleDeg: Double) {
    WEIGHT("Вес", Icons.Rounded.MonitorWeight, 162.0),
    TEMPERATURE("Темп.", Icons.Rounded.Thermostat, 126.0),
    AI_CHAT("ИИ-чат", Icons.Rounded.AutoAwesome, 90.0),
    SYMPTOM("Симптом", Icons.Rounded.ReportProblem, 54.0),
    DOSAGE("Доза", Icons.Rounded.Medication, 18.0)
}

@Composable
fun SymmetricBottomDock(
    selectedTab: DockTab,
    onTabSelected: (DockTab) -> Unit,
    onQuickAddClick: () -> Unit,
    onRadialAction: (RadialQuickAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val haptics = currentAppHaptics()
    val density = LocalDensity.current

    val arcRadiusDp = 104.dp
    val arcButtonSizeDp = 52.dp
    val arcRadiusPx = with(density) { arcRadiusDp.toPx() }
    val hitRadiusPx = with(density) { 42.dp.toPx() }
    val plusSizePx = with(density) { 56.dp.toPx() }
    // Radial icon circles sit ~44.dp above the center '+' button (36.dp bottom pad + ~24.dp label + 26.dp radius - 42.dp '+' center)
    val radialOriginLiftPx = with(density) { 44.dp.toPx() }
    val plusCenterOffset = Offset(plusSizePx / 2f, plusSizePx / 2f)

    var isRadialOpen by remember { mutableStateOf(false) }
    var hoveredIndex by remember { mutableIntStateOf(-1) }

    val radialProgress by animateFloatAsState(
        targetValue = if (isRadialOpen) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "radialProgress"
    )
    val plusRotation by animateFloatAsState(
        targetValue = if (isRadialOpen) 45f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "plusRotation"
    )

    val actions = remember { RadialQuickAction.entries }
    val arcOffsetsPx = remember(arcRadiusPx) {
        actions.map { action ->
            val rad = action.angleDeg * PI / 180.0
            Offset(
                x = (cos(rad) * arcRadiusPx).toFloat(),
                y = -(sin(rad) * arcRadiusPx).toFloat()
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Radial Arc Menu positioned above the central + button
        if (radialProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .padding(bottom = 36.dp)
                    .size(width = 280.dp, height = 160.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                actions.forEachIndexed { index, action ->
                    val target = arcOffsetsPx[index]
                    val isHovered = hoveredIndex == index
                    val itemScale by animateFloatAsState(
                        targetValue = when {
                            isHovered -> 1.18f
                            isRadialOpen -> 1f
                            else -> 0.5f
                        },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "radialItemScale_$index"
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .offset {
                                IntOffset(
                                    x = (target.x * radialProgress).roundToInt(),
                                    y = (target.y * radialProgress).roundToInt()
                                )
                            }
                            .scale(itemScale)
                    ) {
                        val chipTint = if (isHovered) {
                            colors.primary
                        } else {
                            colors.glassSurfaceFallback.copy(alpha = if (colors.isDark) 0.90f else 0.92f)
                        }
                        val chipBorder = if (isHovered) colors.primary else colors.glassBorder
                        val iconTint = if (isHovered) colors.onPrimary else colors.textPrimary

                        GlassSurface(
                            modifier = Modifier
                                .size(arcButtonSizeDp)
                                .shadow(
                                    elevation = if (isHovered) 10.dp else 6.dp,
                                    shape = CircleShape,
                                    ambientColor = colors.dockShadow,
                                    spotColor = colors.dockShadow
                                ),
                            shape = CircleShape,
                            tintColor = chipTint,
                            borderColor = chipBorder,
                            blurRadius = 20.dp
                        ) {
                            Box(
                                modifier = Modifier.size(arcButtonSizeDp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = action.icon,
                                    contentDescription = action.labelRu,
                                    tint = iconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                                .background(
                                    if (isHovered) colors.primary else colors.secondarySurface.copy(alpha = 0.92f)
                                )
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = action.labelRu,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isHovered) colors.onPrimary else colors.textPrimary
                            )
                        }
                    }
                }
            }
        }

        // Floating capsule dock with high opacity so scrolled timeline text never bleeds through
        val dockShape = RoundedCornerShape(PetPulseRadii.Pill)
        val dockTint = colors.glassSurfaceFallback.copy(alpha = if (colors.isDark) 0.96f else 0.97f)
        GlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .shadow(
                    elevation = 16.dp,
                    shape = dockShape,
                    ambientColor = colors.dockShadow,
                    spotColor = colors.dockShadow
                ),
            shape = dockShape,
            hazeState = null,
            tintColor = dockTint,
            borderColor = colors.glassBorder.copy(alpha = if (colors.isDark) 0.16f else 0.14f),
            borderWidth = 1.dp,
            blurRadius = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DockTabItem(
                    tab = DockTab.TODAY,
                    selected = selectedTab == DockTab.TODAY,
                    onClick = {
                        haptics.tick()
                        onTabSelected(DockTab.TODAY)
                    },
                    modifier = Modifier.weight(1f)
                )
                DockTabItem(
                    tab = DockTab.PET,
                    selected = selectedTab == DockTab.PET,
                    onClick = {
                        haptics.tick()
                        onTabSelected(DockTab.PET)
                    },
                    modifier = Modifier.weight(1f)
                )

                // Space reserved for the elevated center + button
                Spacer(modifier = Modifier.width(64.dp))

                DockTabItem(
                    tab = DockTab.MEDCARD,
                    selected = selectedTab == DockTab.MEDCARD,
                    onClick = {
                        haptics.tick()
                        onTabSelected(DockTab.MEDCARD)
                    },
                    modifier = Modifier.weight(1f)
                )
                DockTabItem(
                    tab = DockTab.CARE,
                    selected = selectedTab == DockTab.CARE,
                    onClick = {
                        haptics.tick()
                        onTabSelected(DockTab.CARE)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Center accent + button with press-hold-drag radial gesture
        Box(
            modifier = Modifier
                .padding(bottom = 14.dp)
                .size(56.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = CircleShape,
                    ambientColor = colors.primary.copy(alpha = 0.4f),
                    spotColor = colors.primary.copy(alpha = 0.4f)
                )
                .clip(CircleShape)
                .background(if (isRadialOpen) colors.textPrimary else colors.primary)
                .border(
                    width = 2.dp,
                    color = colors.canvas.copy(alpha = 0.72f),
                    shape = CircleShape
                )
                .pointerInput(actions, arcOffsetsPx, hitRadiusPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
                        var released = false
                        var cancelled = false
                        val startTime = System.currentTimeMillis()
                        while (System.currentTimeMillis() - startTime < longPressTimeoutMs) {
                            val event = withTimeoutOrNull(
                                (longPressTimeoutMs - (System.currentTimeMillis() - startTime)).coerceAtLeast(1L)
                            ) {
                                awaitPointerEvent()
                            } ?: break
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                cancelled = true
                                break
                            }
                            if (change.isConsumed) {
                                cancelled = true
                                break
                            }
                            if (!change.pressed) {
                                released = true
                                break
                            }
                        }

                        if (cancelled) return@awaitEachGesture
                        if (released) {
                            haptics.tick()
                            onQuickAddClick()
                            return@awaitEachGesture
                        }

                        // Genuine long press -> open radial menu and track finger
                        isRadialOpen = true
                        hoveredIndex = -1
                        haptics.heavyAction()

                        while (true) {
                            val event = awaitPointerEvent()
                            val pointer = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break

                            val rel = pointer.position - plusCenterOffset + Offset(0f, radialOriginLiftPx)
                            val nearestIdx = arcOffsetsPx.withIndex()
                                .minByOrNull { (_, target) ->
                                    hypot(rel.x - target.x, rel.y - target.y)
                                }
                                ?.takeIf { (_, target) ->
                                    hypot(rel.x - target.x, rel.y - target.y) <= hitRadiusPx
                                }
                                ?.index ?: -1

                            if (nearestIdx != hoveredIndex) {
                                hoveredIndex = nearestIdx
                                if (nearestIdx != -1) {
                                    haptics.tick()
                                }
                            }

                            pointer.consume()

                            if (!pointer.pressed) {
                                val chosen = hoveredIndex
                                isRadialOpen = false
                                hoveredIndex = -1
                                if (chosen in actions.indices) {
                                    haptics.confirm()
                                    onRadialAction(actions[chosen])
                                }
                                break
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isRadialOpen) Icons.Rounded.Close else Icons.Rounded.Add,
                contentDescription = "Быстрое добавление",
                tint = if (isRadialOpen) colors.canvas else colors.onPrimary,
                modifier = Modifier
                    .size(28.dp)
                    .rotate(if (isRadialOpen) 0f else plusRotation)
            )
        }

        // Subtle label hint when radial menu is open with nothing selected
        AnimatedVisibility(
            visible = isRadialOpen && hoveredIndex == -1,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 182.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(PetPulseRadii.Pill))
                    .background(colors.secondarySurface.copy(alpha = 0.94f))
                    .border(1.dp, colors.glassBorder, RoundedCornerShape(PetPulseRadii.Pill))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "Потяните к действию",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun DockTabItem(
    tab: DockTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PetPulseTheme.colors
    val tint = if (selected) colors.primary else colors.textSecondary

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(PetPulseRadii.Medium))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(46.dp)
                .height(28.dp)
                .clip(RoundedCornerShape(PetPulseRadii.Pill))
                .background(
                    if (selected) colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.14f)
                    else androidx.compose.ui.graphics.Color.Transparent
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = tab.icon,
                contentDescription = tab.labelRu,
                tint = tint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tab.labelRu,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = tint,
            maxLines = 1
        )
    }
}
