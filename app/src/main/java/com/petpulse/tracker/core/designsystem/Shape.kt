package com.petpulse.tracker.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object PetPulseRadii {
    val Small = 12.dp
    val Medium = 16.dp
    val Card = 20.dp
    val Sheet = 28.dp
    val Pill = 999.dp
}

val PetPulseShapes = Shapes(
    small = RoundedCornerShape(PetPulseRadii.Small),
    medium = RoundedCornerShape(PetPulseRadii.Medium),
    large = RoundedCornerShape(PetPulseRadii.Card),
    extraLarge = RoundedCornerShape(PetPulseRadii.Sheet)
)
