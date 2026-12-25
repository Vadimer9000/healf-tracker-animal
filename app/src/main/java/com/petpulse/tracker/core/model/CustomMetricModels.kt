package com.petpulse.tracker.core.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import java.util.Locale

@Immutable
@Serializable
data class CustomMetricDefinition(
    val uuid: String,
    val petUuid: String,
    val name: String,
    val unit: String = "",
    val normalMin: Float? = null,
    val normalMax: Float? = null,
    val decimals: Int = 1,
    val isEnabled: Boolean = true,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
) {
    val effectiveNormalRange: ClosedFloatingPointRange<Float>?
        get() = if (normalMin != null && normalMax != null && normalMin <= normalMax) {
            normalMin..normalMax
        } else {
            null
        }

    fun formatValue(value: Float): String = formatCustomMetricNumber(value, decimals) +
        if (unit.isNotBlank()) "\u00A0${unit.trim()}" else ""

    fun formatAxis(value: Float): String = formatCustomMetricNumber(value, decimals)

    fun isOutOfRange(value: Float): Boolean {
        if (normalMin != null && value < normalMin) return true
        if (normalMax != null && value > normalMax) return true
        return false
    }
}

@Immutable
data class CustomMetricPreset(
    val name: String,
    val unit: String,
    val decimals: Int,
    val normalMin: Float? = null,
    val normalMax: Float? = null
)

object CustomMetricPresets {
    private val water = CustomMetricPreset("Вода", "мл", 0)
    private val glucose = CustomMetricPreset("Глюкоза", "ммоль/л", 1, 3.8f, 7.5f)
    private val bloodPressure = CustomMetricPreset("Давление", "мм\u00A0рт.\u00A0ст.", 0, 90f, 140f)
    private val girth = CustomMetricPreset("Обхват", "см", 1)
    private val appetite = CustomMetricPreset("Аппетит", "%", 0, 70f, 100f)
    private val activity = CustomMetricPreset("Активность", "балл", 0, 1f, 5f)
    private val porphyrin = CustomMetricPreset("Порфирин", "балл", 0, 0f, 1f)
    private val vitaminC = CustomMetricPreset("Витамин C", "мг", 0, 10f, 30f)
    private val droppings = CustomMetricPreset("Помёт", "балл", 0, 1f, 5f)

    fun forSpecies(species: PetSpecies): List<CustomMetricPreset> = when (species) {
        PetSpecies.DOG, PetSpecies.CAT -> listOf(
            water,
            glucose,
            bloodPressure,
            girth,
            appetite,
            activity
        )
        PetSpecies.RAT -> listOf(
            water,
            glucose,
            porphyrin,
            appetite,
            activity,
            girth
        )
        PetSpecies.GUINEA_PIG -> listOf(
            water,
            vitaminC,
            appetite,
            activity,
            girth,
            glucose
        )
        PetSpecies.PARROT -> listOf(
            water,
            appetite,
            activity,
            droppings,
            girth
        )
        PetSpecies.CUSTOM -> listOf(
            water,
            glucose,
            bloodPressure,
            girth,
            appetite,
            activity,
            porphyrin
        )
    }
}

@Immutable
@Serializable
data class CustomMetricRecord(
    val uuid: String,
    val petUuid: String,
    val metricUuid: String,
    val value: Float,
    val recordedAt: Long,
    val note: String? = null,
    val createdAt: Long = recordedAt,
    val updatedAt: Long = recordedAt,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY
)

fun formatCustomMetricNumber(value: Float, decimals: Int): String = when (decimals.coerceIn(0, 2)) {
    0 -> String.format(Locale.US, "%.0f", value)
    1 -> String.format(Locale.US, "%.1f", value)
    else -> String.format(Locale.US, "%.2f", value)
}
